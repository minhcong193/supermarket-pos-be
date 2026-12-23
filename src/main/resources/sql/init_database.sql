BEGIN;

-- ============================================================================
-- SUPERMARKET POS — CONSOLIDATED SCHEMA & SEED SCRIPT
-- Chạy 1 lần duy nhất (idempotent — có thể chạy lại an toàn)
-- ============================================================================

-- ============================================================================
-- 0. SCHEMA KEYCLOAK
-- ============================================================================

CREATE SCHEMA IF NOT EXISTS keycloak;


-- ============================================================================
-- 1. PHÂN QUYỀN & NHẬT KÝ THAO TÁC (M1 — HT-02, HT-03)
-- ============================================================================

CREATE SEQUENCE IF NOT EXISTS roles_id_seq
    AS BIGINT START WITH 1 INCREMENT BY 50 MINVALUE 1 CACHE 20;

CREATE SEQUENCE IF NOT EXISTS employees_id_seq
    AS BIGINT START WITH 1 INCREMENT BY 50 MINVALUE 1 CACHE 20;

CREATE SEQUENCE IF NOT EXISTS functions_id_seq
    AS BIGINT START WITH 1 INCREMENT BY 50 MINVALUE 1 CACHE 20;

CREATE SEQUENCE IF NOT EXISTS actions_id_seq
    AS BIGINT START WITH 1 INCREMENT BY 50 MINVALUE 1 CACHE 20;

CREATE SEQUENCE IF NOT EXISTS roles_permissions_id_seq
    AS BIGINT START WITH 1 INCREMENT BY 50 MINVALUE 1 CACHE 20;

CREATE TABLE IF NOT EXISTS roles (
    id          BIGINT       NOT NULL DEFAULT nextval('roles_id_seq'),
    name        VARCHAR(50)  NOT NULL,
    description VARCHAR(255),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,

    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(255),
    updated_by  VARCHAR(255),

    CONSTRAINT pk_roles PRIMARY KEY (id),
    CONSTRAINT ck_roles_name_length CHECK (char_length(trim(name)) BETWEEN 2 AND 50)
);

ALTER SEQUENCE roles_id_seq OWNED BY roles.id;

CREATE UNIQUE INDEX IF NOT EXISTS uk_roles_normalized_name
    ON roles (LOWER(TRIM(name)));

CREATE TABLE IF NOT EXISTS employees (
    id          BIGINT       NOT NULL DEFAULT nextval('employees_id_seq'),
    name        VARCHAR(100) NOT NULL,
    username    VARCHAR(50)  NOT NULL,
    role_id     BIGINT       NOT NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'active',

    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(255),
    updated_by  VARCHAR(255),

    CONSTRAINT pk_employees PRIMARY KEY (id),
    CONSTRAINT uk_employees_username UNIQUE (username),
    CONSTRAINT fk_employees_role
        FOREIGN KEY (role_id) REFERENCES roles (id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT ck_employees_name_length CHECK (char_length(trim(name)) BETWEEN 2 AND 100),
    CONSTRAINT ck_employees_status CHECK (status IN ('invited', 'active', 'locked', 'offboarded'))
);

ALTER SEQUENCE employees_id_seq OWNED BY employees.id;

-- Đồng bộ nếu DB cũ đang đặt tên cột employee_id
DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = 'public'
          AND table_name = 'employees'
          AND column_name = 'employee_id'
    ) THEN
        ALTER TABLE employees RENAME COLUMN employee_id TO username;
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_employees_role_id ON employees (role_id);
CREATE INDEX IF NOT EXISTS idx_employees_status  ON employees (status);

CREATE TABLE IF NOT EXISTS functions (
    id          BIGINT       NOT NULL DEFAULT nextval('functions_id_seq'),
    code        VARCHAR(50)  NOT NULL,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(255),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,

    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(255),
    updated_by  VARCHAR(255),

    CONSTRAINT pk_functions PRIMARY KEY (id),
    CONSTRAINT uk_functions_code UNIQUE (code),
    CONSTRAINT ck_functions_code_format CHECK (code ~ '^[a-z][a-z0-9_]*$')
);

ALTER SEQUENCE functions_id_seq OWNED BY functions.id;

CREATE UNIQUE INDEX IF NOT EXISTS uk_functions_normalized_name
    ON functions (LOWER(TRIM(name)));

CREATE TABLE IF NOT EXISTS actions (
    id          BIGINT       NOT NULL DEFAULT nextval('actions_id_seq'),
    code        VARCHAR(20)  NOT NULL,
    name        VARCHAR(50)  NOT NULL,
    description VARCHAR(255),

    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(255),
    updated_by  VARCHAR(255),

    CONSTRAINT pk_actions PRIMARY KEY (id),
    CONSTRAINT uk_actions_code UNIQUE (code),
    CONSTRAINT ck_actions_code CHECK (code IN ('view', 'create', 'update', 'delete', 'import', 'export'))
);

ALTER SEQUENCE actions_id_seq OWNED BY actions.id;

CREATE TABLE IF NOT EXISTS roles_permissions (
    id          BIGINT      NOT NULL DEFAULT nextval('roles_permissions_id_seq'),
    role_id     BIGINT      NOT NULL,
    function_id BIGINT      NOT NULL,
    action_id   BIGINT      NOT NULL,

    created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(255),
    updated_by  VARCHAR(255),

    CONSTRAINT pk_roles_permissions PRIMARY KEY (id),
    CONSTRAINT fk_roles_permissions_role
        FOREIGN KEY (role_id) REFERENCES roles (id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_roles_permissions_function
        FOREIGN KEY (function_id) REFERENCES functions (id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_roles_permissions_action
        FOREIGN KEY (action_id) REFERENCES actions (id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT uk_roles_permissions UNIQUE (role_id, function_id, action_id)
);

ALTER SEQUENCE roles_permissions_id_seq OWNED BY roles_permissions.id;

CREATE INDEX IF NOT EXISTS idx_roles_permissions_role_id     ON roles_permissions (role_id);
CREATE INDEX IF NOT EXISTS idx_roles_permissions_function_id ON roles_permissions (function_id);
CREATE INDEX IF NOT EXISTS idx_roles_permissions_action_id   ON roles_permissions (action_id);

CREATE TABLE IF NOT EXISTS audit_log (
    id          BIGSERIAL    PRIMARY KEY,
    action      VARCHAR(30)  NOT NULL,
    entity_type VARCHAR(100) NOT NULL,
    entity_id   VARCHAR(100),
    reason      TEXT,
    old_data    JSONB,
    new_data    JSONB,
    changes     JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(255),
    updated_by  VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_audit_log_entity     ON audit_log (entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_audit_log_created_at ON audit_log (created_at DESC);


-- ============================================================================
-- 2. CẤU HÌNH CỬA HÀNG, CHI NHÁNH & KHO (M1 — HT-04)
-- ============================================================================

CREATE SEQUENCE IF NOT EXISTS store_config_id_seq    START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS branch_id_seq          START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS branch_code_seq        START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS warehouse_id_seq       START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS employee_branch_id_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE IF NOT EXISTS store_config (
    id                       BIGINT       NOT NULL DEFAULT nextval('store_config_id_seq'),
    name                     VARCHAR(200) NOT NULL,
    phone                    VARCHAR(20),
    province                 VARCHAR(100),
    ward                     VARCHAR(100),
    address_detail           VARCHAR(255),
    tax_code                 VARCHAR(20),
    logo_storage_key         VARCHAR(500),
    business_type            VARCHAR(50),

    rounding_unit            INTEGER      NOT NULL DEFAULT 100,
    allow_negative_stock     BOOLEAN      NOT NULL DEFAULT FALSE,
    vat_mode                 VARCHAR(30)  NOT NULL DEFAULT 'NOT_APPLICABLE',
    require_shift_open       BOOLEAN      NOT NULL DEFAULT TRUE,
    paper_size               VARCHAR(20)  NOT NULL DEFAULT 'K80',
    auto_print_after_payment BOOLEAN      NOT NULL DEFAULT TRUE,
    pos_auto_lock_minutes    INTEGER      NOT NULL DEFAULT 10,
    max_active_branches      INTEGER      NOT NULL DEFAULT 1,

    setup_step               INTEGER      NOT NULL DEFAULT 0,
    setup_completed          BOOLEAN      NOT NULL DEFAULT FALSE,
    setup_skipped            BOOLEAN      NOT NULL DEFAULT FALSE,

    version                  BIGINT       NOT NULL DEFAULT 0,
    updated_by               VARCHAR(100),
    updated_at               TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by               VARCHAR(100) NOT NULL,
    created_at               TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_store_config PRIMARY KEY (id),
    CONSTRAINT chk_store_config_name CHECK (BTRIM(name) <> ''),
    CONSTRAINT chk_store_config_rounding_unit CHECK (rounding_unit IN (0, 100, 500, 1000)),
    CONSTRAINT chk_store_config_vat_mode CHECK (vat_mode IN ('NOT_APPLICABLE', 'INCLUDED', 'EXCLUDED')),
    CONSTRAINT chk_store_config_paper_size CHECK (paper_size IN ('K58', 'K80', 'A4', 'A5')),
    CONSTRAINT chk_store_config_pos_auto_lock CHECK (pos_auto_lock_minutes >= 0),
    CONSTRAINT chk_store_config_max_branches CHECK (max_active_branches >= 1),
    CONSTRAINT chk_store_config_tax_code CHECK (
        tax_code IS NULL
        OR tax_code ~ '^[0-9]{10}(-[0-9]{3})?$'
        OR tax_code ~ '^[0-9]{12}$'
    )
);

ALTER SEQUENCE store_config_id_seq OWNED BY store_config.id;

CREATE TABLE IF NOT EXISTS branch (
    id             BIGINT       NOT NULL DEFAULT nextval('branch_id_seq'),
    code           VARCHAR(20)  NOT NULL,
    name           VARCHAR(200) NOT NULL,
    phone          VARCHAR(20),
    province       VARCHAR(100),
    ward           VARCHAR(100),
    address_detail VARCHAR(255),
    is_default     BOOLEAN      NOT NULL DEFAULT FALSE,
    active         BOOLEAN      NOT NULL DEFAULT TRUE,

    version        BIGINT       NOT NULL DEFAULT 0,
    updated_by     VARCHAR(100),
    updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by     VARCHAR(100) NOT NULL,
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_branch PRIMARY KEY (id),
    CONSTRAINT chk_branch_code CHECK (BTRIM(code) <> ''),
    CONSTRAINT chk_branch_name CHECK (BTRIM(name) <> '')
);

ALTER SEQUENCE branch_id_seq OWNED BY branch.id;

CREATE UNIQUE INDEX IF NOT EXISTS uq_branch_code    ON branch (LOWER(BTRIM(code)));
CREATE UNIQUE INDEX IF NOT EXISTS uq_branch_name    ON branch (LOWER(BTRIM(name)));
CREATE UNIQUE INDEX IF NOT EXISTS uq_branch_default ON branch (is_default) WHERE is_default = TRUE;

CREATE TABLE IF NOT EXISTS warehouse (
    id         BIGINT       NOT NULL DEFAULT nextval('warehouse_id_seq'),
    branch_id  BIGINT       NOT NULL,
    code       VARCHAR(30)  NOT NULL,
    name       VARCHAR(200) NOT NULL,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,

    version    BIGINT       NOT NULL DEFAULT 0,
    updated_by VARCHAR(100),
    updated_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_warehouse PRIMARY KEY (id),
    CONSTRAINT fk_warehouse_branch FOREIGN KEY (branch_id) REFERENCES branch (id) ON DELETE RESTRICT,
    CONSTRAINT uq_warehouse_branch UNIQUE (branch_id),
    CONSTRAINT chk_warehouse_code CHECK (BTRIM(code) <> ''),
    CONSTRAINT chk_warehouse_name CHECK (BTRIM(name) <> '')
);

ALTER SEQUENCE warehouse_id_seq OWNED BY warehouse.id;

CREATE UNIQUE INDEX IF NOT EXISTS uq_warehouse_code ON warehouse (LOWER(BTRIM(code)));

CREATE TABLE IF NOT EXISTS employee_branch (
    id          BIGINT       NOT NULL DEFAULT nextval('employee_branch_id_seq'),
    employee_id BIGINT       NOT NULL,
    branch_id   BIGINT       NOT NULL,
    is_primary  BOOLEAN      NOT NULL DEFAULT FALSE,

    updated_by  VARCHAR(100),
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(100) NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_employee_branch PRIMARY KEY (id),
    CONSTRAINT fk_employee_branch_employee FOREIGN KEY (employee_id) REFERENCES employees (id) ON DELETE CASCADE,
    CONSTRAINT fk_employee_branch_branch   FOREIGN KEY (branch_id)   REFERENCES branch (id)    ON DELETE RESTRICT,
    CONSTRAINT uq_employee_branch UNIQUE (employee_id, branch_id)
);

ALTER SEQUENCE employee_branch_id_seq OWNED BY employee_branch.id;

CREATE INDEX IF NOT EXISTS idx_employee_branch_employee ON employee_branch (employee_id);
CREATE INDEX IF NOT EXISTS idx_employee_branch_branch   ON employee_branch (branch_id);


-- ============================================================================
-- 3. HÀNG HÓA, ĐƠN VỊ TÍNH, TỒN KHO & THẺ KHO (M2 — HH-01, HH-03)
-- ============================================================================

CREATE SEQUENCE IF NOT EXISTS product_group_id_seq          START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS product_id_seq                START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS product_sku_seq               START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS unit_id_seq                   START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS product_unit_id_seq           START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS product_inventory_id_seq      START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS product_unit_inventory_id_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS inventory_movement_id_seq     START WITH 1 INCREMENT BY 1;

CREATE TABLE IF NOT EXISTS product_group (
    id          BIGINT       NOT NULL DEFAULT nextval('product_group_id_seq'),
    parent_id   BIGINT,
    name        VARCHAR(200) NOT NULL,
    code        VARCHAR(50)  NOT NULL,
    description TEXT,

    version     BIGINT       NOT NULL DEFAULT 0,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    updated_by  VARCHAR(100),
    updated_at  TIMESTAMP,
    created_by  VARCHAR(100) NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_product_group PRIMARY KEY (id),
    CONSTRAINT fk_product_group_parent FOREIGN KEY (parent_id) REFERENCES product_group (id) ON DELETE RESTRICT,
    CONSTRAINT chk_product_group_name CHECK (BTRIM(name) <> ''),
    CONSTRAINT chk_product_group_code CHECK (BTRIM(code) <> ''),
    CONSTRAINT chk_product_group_not_self_parent CHECK (parent_id IS NULL OR parent_id <> id)
);

ALTER SEQUENCE product_group_id_seq OWNED BY product_group.id;

CREATE UNIQUE INDEX IF NOT EXISTS uq_product_group_code ON product_group (LOWER(BTRIM(code)));
CREATE INDEX IF NOT EXISTS idx_product_group_parent     ON product_group (parent_id);

CREATE TABLE IF NOT EXISTS product (
    id                    BIGINT       NOT NULL DEFAULT nextval('product_id_seq'),
    name                  VARCHAR(200) NOT NULL,
    normalized_name       VARCHAR(200) NOT NULL,
    sku                   VARCHAR(50)  NOT NULL,
    description           TEXT,
    image_storage_key     VARCHAR(500),
    allow_fractional_sale BOOLEAN      NOT NULL DEFAULT FALSE,
    track_inventory       BOOLEAN      NOT NULL DEFAULT TRUE,
    group_id              BIGINT,

    version               BIGINT       NOT NULL DEFAULT 0,
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    updated_by            VARCHAR(100),
    updated_at            TIMESTAMP,
    created_by            VARCHAR(100) NOT NULL,
    created_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_product PRIMARY KEY (id),
    CONSTRAINT fk_product_group FOREIGN KEY (group_id) REFERENCES product_group (id) ON DELETE RESTRICT,
    CONSTRAINT chk_product_name_length CHECK (CHAR_LENGTH(BTRIM(name)) BETWEEN 3 AND 200),
    CONSTRAINT chk_product_normalized_name CHECK (BTRIM(normalized_name) <> ''),
    CONSTRAINT chk_product_sku CHECK (BTRIM(sku) <> '')
);

ALTER SEQUENCE product_id_seq OWNED BY product.id;

CREATE UNIQUE INDEX IF NOT EXISTS uq_product_sku                   ON product (LOWER(BTRIM(sku)));
CREATE UNIQUE INDEX IF NOT EXISTS uq_product_active_normalized_name ON product (normalized_name) WHERE active = TRUE;
CREATE INDEX IF NOT EXISTS idx_product_group_id                     ON product (group_id);

CREATE TABLE IF NOT EXISTS unit (
    id          BIGINT       NOT NULL DEFAULT nextval('unit_id_seq'),
    name        VARCHAR(100) NOT NULL,
    code        VARCHAR(30)  NOT NULL,
    description TEXT,

    version     BIGINT       NOT NULL DEFAULT 0,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    updated_by  VARCHAR(100),
    updated_at  TIMESTAMP,
    created_by  VARCHAR(100) NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_unit PRIMARY KEY (id),
    CONSTRAINT chk_unit_name CHECK (BTRIM(name) <> ''),
    CONSTRAINT chk_unit_code CHECK (BTRIM(code) <> '')
);

ALTER SEQUENCE unit_id_seq OWNED BY unit.id;

CREATE UNIQUE INDEX IF NOT EXISTS uq_unit_name ON unit (LOWER(BTRIM(name)));
CREATE UNIQUE INDEX IF NOT EXISTS uq_unit_code ON unit (LOWER(BTRIM(code)));

CREATE TABLE IF NOT EXISTS product_unit (
    id                       BIGINT       NOT NULL DEFAULT nextval('product_unit_id_seq'),
    product_id               BIGINT       NOT NULL,
    unit_id                  BIGINT       NOT NULL,
    sale_price               BIGINT       NOT NULL,
    barcode                  VARCHAR(100),
    conversion_rate          INTEGER      NOT NULL,
    is_base_unit             BOOLEAN      NOT NULL DEFAULT FALSE,
    is_default_sale          BOOLEAN      NOT NULL DEFAULT FALSE,
    is_default_stock_in_unit BOOLEAN      NOT NULL DEFAULT FALSE,

    version                  BIGINT       NOT NULL DEFAULT 0,
    active                   BOOLEAN      NOT NULL DEFAULT TRUE,
    updated_by               VARCHAR(100),
    updated_at               TIMESTAMP,
    created_by               VARCHAR(100) NOT NULL,
    created_at               TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_product_unit PRIMARY KEY (id),
    CONSTRAINT fk_product_unit_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE CASCADE,
    CONSTRAINT fk_product_unit_unit    FOREIGN KEY (unit_id)    REFERENCES unit (id)    ON DELETE RESTRICT,
    CONSTRAINT chk_product_unit_sale_price CHECK (sale_price > 0),
    CONSTRAINT chk_product_unit_barcode CHECK (barcode IS NULL OR BTRIM(barcode) <> ''),
    CONSTRAINT chk_product_unit_conversion_rate CHECK (
        (is_base_unit = TRUE  AND conversion_rate = 1)
        OR (is_base_unit = FALSE AND conversion_rate BETWEEN 2 AND 10000)
    )
);

ALTER SEQUENCE product_unit_id_seq OWNED BY product_unit.id;

CREATE UNIQUE INDEX IF NOT EXISTS uq_product_unit_active                 ON product_unit (product_id, unit_id)         WHERE active = TRUE;
CREATE UNIQUE INDEX IF NOT EXISTS uq_product_unit_active_conversion_rate ON product_unit (product_id, conversion_rate) WHERE active = TRUE;
CREATE UNIQUE INDEX IF NOT EXISTS uq_product_unit_barcode                ON product_unit (barcode)                     WHERE barcode IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_product_unit_base                   ON product_unit (product_id)                  WHERE is_base_unit = TRUE AND active = TRUE;
CREATE UNIQUE INDEX IF NOT EXISTS uq_product_unit_default_sale           ON product_unit (product_id)                  WHERE is_default_sale = TRUE AND active = TRUE;
CREATE UNIQUE INDEX IF NOT EXISTS uq_product_unit_default_stock_in       ON product_unit (product_id)                  WHERE is_default_stock_in_unit = TRUE AND active = TRUE;
CREATE INDEX IF NOT EXISTS idx_product_unit_product                      ON product_unit (product_id);
CREATE INDEX IF NOT EXISTS idx_product_unit_unit                         ON product_unit (unit_id);

CREATE TABLE IF NOT EXISTS product_inventory (
    id                  BIGINT         NOT NULL DEFAULT nextval('product_inventory_id_seq'),
    product_id          BIGINT         NOT NULL,
    branch_id           BIGINT         NOT NULL,
    quantity_on_hand    NUMERIC(19, 3) NOT NULL DEFAULT 0,
    low_stock_threshold NUMERIC(19, 3),
    average_cost        NUMERIC(19, 4) NOT NULL DEFAULT 0,

    version             BIGINT         NOT NULL DEFAULT 0,
    updated_by          VARCHAR(100),
    updated_at          TIMESTAMP,
    created_by          VARCHAR(100)   NOT NULL,
    created_at          TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_product_inventory PRIMARY KEY (id),
    CONSTRAINT fk_product_inventory_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE CASCADE,
    CONSTRAINT fk_product_inventory_branch  FOREIGN KEY (branch_id)  REFERENCES branch (id)  ON DELETE RESTRICT,
    CONSTRAINT uq_product_inventory_product_branch UNIQUE (product_id, branch_id),
    CONSTRAINT chk_product_inventory_values CHECK (
        average_cost >= 0
        AND (low_stock_threshold IS NULL OR low_stock_threshold >= 0)
    )
);

ALTER SEQUENCE product_inventory_id_seq OWNED BY product_inventory.id;

CREATE INDEX IF NOT EXISTS idx_product_inventory_quantity ON product_inventory (quantity_on_hand);
CREATE INDEX IF NOT EXISTS idx_product_inventory_branch   ON product_inventory (branch_id);

CREATE TABLE IF NOT EXISTS product_unit_inventory (
    id               BIGINT         NOT NULL DEFAULT nextval('product_unit_inventory_id_seq'),
    product_unit_id  BIGINT         NOT NULL,
    quantity_on_hand NUMERIC(19, 3) NOT NULL DEFAULT 0,

    version          BIGINT         NOT NULL DEFAULT 0,
    updated_by       VARCHAR(100),
    updated_at       TIMESTAMP,
    created_by       VARCHAR(100)   NOT NULL,
    created_at       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_product_unit_inventory PRIMARY KEY (id),
    CONSTRAINT fk_product_unit_inventory_unit FOREIGN KEY (product_unit_id) REFERENCES product_unit (id) ON DELETE CASCADE,
    CONSTRAINT uq_product_unit_inventory_unit UNIQUE (product_unit_id),
    CONSTRAINT chk_product_unit_inventory_quantity CHECK (quantity_on_hand >= 0)
);

ALTER SEQUENCE product_unit_inventory_id_seq OWNED BY product_unit_inventory.id;

CREATE TABLE IF NOT EXISTS inventory_movement (
    id              BIGINT         NOT NULL DEFAULT nextval('inventory_movement_id_seq'),
    product_id      BIGINT         NOT NULL,
    product_unit_id BIGINT,
    branch_id       BIGINT         NOT NULL,

    movement_type   VARCHAR(30)    NOT NULL,
    reference_type  VARCHAR(30)    NOT NULL,
    reference_id    VARCHAR(100),

    unit_quantity   NUMERIC(19, 3) NOT NULL,
    conversion_rate INTEGER        NOT NULL DEFAULT 1,
    base_quantity   NUMERIC(19, 3) NOT NULL,
    unit_cost       NUMERIC(19, 4),
    base_unit_cost  NUMERIC(19, 4),
    balance_after   NUMERIC(19, 3) NOT NULL,
    note            TEXT,

    updated_by      VARCHAR(100),
    updated_at      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by      VARCHAR(100)   NOT NULL,
    created_at      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_inventory_movement PRIMARY KEY (id),
    CONSTRAINT fk_inventory_movement_product      FOREIGN KEY (product_id)      REFERENCES product (id)      ON DELETE RESTRICT,
    CONSTRAINT fk_inventory_movement_product_unit FOREIGN KEY (product_unit_id) REFERENCES product_unit (id) ON DELETE RESTRICT,
    CONSTRAINT fk_inventory_movement_branch       FOREIGN KEY (branch_id)       REFERENCES branch (id)       ON DELETE RESTRICT
);

ALTER SEQUENCE inventory_movement_id_seq OWNED BY inventory_movement.id;

CREATE INDEX IF NOT EXISTS idx_inventory_movement_product      ON inventory_movement (product_id);
CREATE INDEX IF NOT EXISTS idx_inventory_movement_product_unit ON inventory_movement (product_unit_id);
CREATE INDEX IF NOT EXISTS idx_inventory_movement_branch       ON inventory_movement (branch_id);


-- ============================================================================
-- 4. NGHIỆP VỤ BÁN HÀNG, KHO & ĐỐI TÁC (M3, M5, M6 — SRS-LG-PQ v1.0)
-- ============================================================================

CREATE SEQUENCE IF NOT EXISTS document_sequence_id_seq     START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS idempotency_record_id_seq    START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS customer_id_seq              START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS supplier_id_seq              START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS work_shift_id_seq            START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS sale_order_id_seq            START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS sale_order_item_id_seq       START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS sale_order_payment_id_seq    START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS return_order_id_seq          START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS return_order_item_id_seq     START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS purchase_receipt_id_seq      START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS purchase_receipt_item_id_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS stocktake_id_seq             START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS stocktake_item_id_seq        START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS disposal_note_id_seq         START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS disposal_note_item_id_seq    START WITH 1 INCREMENT BY 1;

CREATE TABLE IF NOT EXISTS document_sequence (
    id          BIGINT      NOT NULL DEFAULT nextval('document_sequence_id_seq'),
    branch_id   BIGINT      NOT NULL,
    doc_type    VARCHAR(10) NOT NULL,
    last_number BIGINT      NOT NULL DEFAULT 0,
    updated_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_document_sequence PRIMARY KEY (id),
    CONSTRAINT fk_document_sequence_branch FOREIGN KEY (branch_id) REFERENCES branch (id) ON DELETE RESTRICT,
    CONSTRAINT uq_document_sequence_branch_type UNIQUE (branch_id, doc_type)
);

CREATE TABLE IF NOT EXISTS idempotency_record (
    id              BIGINT       NOT NULL DEFAULT nextval('idempotency_record_id_seq'),
    idempotency_key VARCHAR(100) NOT NULL,
    endpoint        VARCHAR(120) NOT NULL,
    resource_id     VARCHAR(100),
    response_body   TEXT         NOT NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at      TIMESTAMP    NOT NULL,

    CONSTRAINT pk_idempotency_record PRIMARY KEY (id),
    CONSTRAINT uq_idempotency_key_endpoint UNIQUE (idempotency_key, endpoint)
);

CREATE INDEX IF NOT EXISTS idx_idempotency_expires_at ON idempotency_record (expires_at);

CREATE TABLE IF NOT EXISTS customer (
    id          BIGINT       NOT NULL DEFAULT nextval('customer_id_seq'),
    code        VARCHAR(30)  NOT NULL,
    name        VARCHAR(200) NOT NULL,
    phone       VARCHAR(20),
    email       VARCHAR(150),
    address     VARCHAR(500),
    note        TEXT,
    anonymized  BOOLEAN      NOT NULL DEFAULT FALSE,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,

    version     BIGINT       NOT NULL DEFAULT 0,
    created_by  VARCHAR(100) NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by  VARCHAR(100),
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_customer PRIMARY KEY (id),
    CONSTRAINT uq_customer_code UNIQUE (code)
);

CREATE INDEX IF NOT EXISTS idx_customer_phone ON customer (phone);

CREATE TABLE IF NOT EXISTS supplier (
    id             BIGINT       NOT NULL DEFAULT nextval('supplier_id_seq'),
    code           VARCHAR(30)  NOT NULL,
    name           VARCHAR(200) NOT NULL,
    phone          VARCHAR(20),
    email          VARCHAR(150),
    tax_code       VARCHAR(20),
    address        VARCHAR(500),
    contact_person VARCHAR(150),
    note           TEXT,
    active         BOOLEAN      NOT NULL DEFAULT TRUE,

    version        BIGINT       NOT NULL DEFAULT 0,
    created_by     VARCHAR(100) NOT NULL,
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by     VARCHAR(100),
    updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_supplier PRIMARY KEY (id),
    CONSTRAINT uq_supplier_code UNIQUE (code)
);

CREATE TABLE IF NOT EXISTS work_shift (
    id               BIGINT       NOT NULL DEFAULT nextval('work_shift_id_seq'),
    branch_id        BIGINT       NOT NULL,
    employee_id      BIGINT       NOT NULL,
    opened_by        VARCHAR(100) NOT NULL,
    closed_by        VARCHAR(100),
    status           VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
    opening_cash     BIGINT       NOT NULL DEFAULT 0,
    cash_sales_net   BIGINT       NOT NULL DEFAULT 0,
    cash_refunds     BIGINT       NOT NULL DEFAULT 0,
    expected_cash    BIGINT       NOT NULL DEFAULT 0,
    actual_cash      BIGINT,
    cash_difference  BIGINT,
    close_note       TEXT,
    opened_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    closed_at        TIMESTAMP,

    version          BIGINT       NOT NULL DEFAULT 0,
    created_by       VARCHAR(100) NOT NULL,
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by       VARCHAR(100),
    updated_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_work_shift PRIMARY KEY (id),
    CONSTRAINT fk_work_shift_branch   FOREIGN KEY (branch_id)   REFERENCES branch (id)    ON DELETE RESTRICT,
    CONSTRAINT fk_work_shift_employee FOREIGN KEY (employee_id) REFERENCES employees (id) ON DELETE RESTRICT,
    CONSTRAINT chk_work_shift_status CHECK (status IN ('OPEN', 'CLOSED')),
    CONSTRAINT chk_work_shift_opening_cash CHECK (opening_cash >= 0)
);

CREATE INDEX IF NOT EXISTS idx_work_shift_employee_status ON work_shift (employee_id, status);
CREATE INDEX IF NOT EXISTS idx_work_shift_branch_status   ON work_shift (branch_id, status);

CREATE TABLE IF NOT EXISTS sale_order (
    id                    BIGINT       NOT NULL DEFAULT nextval('sale_order_id_seq'),
    code                  VARCHAR(30)  NOT NULL,
    branch_id             BIGINT       NOT NULL,
    shift_id              BIGINT,
    customer_id           BIGINT,
    status                VARCHAR(30)  NOT NULL DEFAULT 'COMPLETED',

    subtotal              BIGINT       NOT NULL DEFAULT 0,
    order_discount_type   VARCHAR(20),
    order_discount_value  BIGINT       NOT NULL DEFAULT 0,
    order_discount_amount BIGINT       NOT NULL DEFAULT 0,
    vat_mode              VARCHAR(30)  NOT NULL DEFAULT 'NOT_APPLICABLE',
    total_tax             BIGINT       NOT NULL DEFAULT 0,
    total_before_rounding BIGINT       NOT NULL DEFAULT 0,
    rounding_unit         INTEGER      NOT NULL DEFAULT 0,
    rounding_amount       BIGINT       NOT NULL DEFAULT 0,
    rounding_label        VARCHAR(100),
    total_payable         BIGINT       NOT NULL DEFAULT 0,
    total_paid            BIGINT       NOT NULL DEFAULT 0,
    change_amount         BIGINT       NOT NULL DEFAULT 0,
    cash_net_received     BIGINT       NOT NULL DEFAULT 0,
    total_refunded        BIGINT       NOT NULL DEFAULT 0,

    store_config_snapshot TEXT,
    offline_sold_at       TIMESTAMP,
    sold_offline          BOOLEAN      NOT NULL DEFAULT FALSE,
    sold_at               TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cancel_reason         TEXT,
    cancelled_at          TIMESTAMP,
    cancelled_by          VARCHAR(100),
    note                  TEXT,

    version               BIGINT       NOT NULL DEFAULT 0,
    created_by            VARCHAR(100) NOT NULL,
    created_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by            VARCHAR(100),
    updated_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_sale_order PRIMARY KEY (id),
    CONSTRAINT fk_sale_order_branch   FOREIGN KEY (branch_id)   REFERENCES branch (id)     ON DELETE RESTRICT,
    CONSTRAINT fk_sale_order_shift    FOREIGN KEY (shift_id)    REFERENCES work_shift (id) ON DELETE RESTRICT,
    CONSTRAINT fk_sale_order_customer FOREIGN KEY (customer_id) REFERENCES customer (id)   ON DELETE RESTRICT,
    CONSTRAINT uq_sale_order_branch_code UNIQUE (branch_id, code),
    CONSTRAINT chk_sale_order_status CHECK (status IN ('COMPLETED', 'PARTIALLY_RETURNED', 'FULLY_RETURNED', 'CANCELLED'))
);

CREATE INDEX IF NOT EXISTS idx_sale_order_branch_sold_at ON sale_order (branch_id, sold_at);
CREATE INDEX IF NOT EXISTS idx_sale_order_code           ON sale_order (code);

CREATE TABLE IF NOT EXISTS sale_order_item (
    id                       BIGINT         NOT NULL DEFAULT nextval('sale_order_item_id_seq'),
    order_id                 BIGINT         NOT NULL,
    product_id               BIGINT         NOT NULL,
    product_unit_id          BIGINT         NOT NULL,
    product_name             VARCHAR(200)   NOT NULL,
    product_sku              VARCHAR(50),
    unit_name                VARCHAR(100)   NOT NULL,
    conversion_rate          INTEGER        NOT NULL DEFAULT 1,

    quantity                 NUMERIC(19, 3) NOT NULL,
    base_quantity            NUMERIC(19, 3) NOT NULL,
    returned_quantity        NUMERIC(19, 3) NOT NULL DEFAULT 0,
    refunded_amount          BIGINT         NOT NULL DEFAULT 0,

    unit_price               BIGINT         NOT NULL,
    price_overridden         BOOLEAN        NOT NULL DEFAULT FALSE,
    line_gross               BIGINT         NOT NULL,
    discount_type            VARCHAR(20),
    discount_value           BIGINT         NOT NULL DEFAULT 0,
    line_discount_amount     BIGINT         NOT NULL DEFAULT 0,
    line_net_before_order_d  BIGINT         NOT NULL,
    allocated_order_discount BIGINT         NOT NULL DEFAULT 0,
    line_after_allocation    BIGINT         NOT NULL,
    tax_rate                 INTEGER        NOT NULL DEFAULT 0,
    tax_amount               BIGINT         NOT NULL DEFAULT 0,
    line_refundable_total    BIGINT         NOT NULL,

    base_unit_cost           BIGINT         NOT NULL DEFAULT 0,
    invoice_line_label       VARCHAR(255),

    CONSTRAINT pk_sale_order_item PRIMARY KEY (id),
    CONSTRAINT fk_sale_order_item_order   FOREIGN KEY (order_id)        REFERENCES sale_order (id)   ON DELETE CASCADE,
    CONSTRAINT fk_sale_order_item_product FOREIGN KEY (product_id)      REFERENCES product (id)      ON DELETE RESTRICT,
    CONSTRAINT fk_sale_order_item_unit    FOREIGN KEY (product_unit_id) REFERENCES product_unit (id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_sale_order_item_order ON sale_order_item (order_id);

CREATE TABLE IF NOT EXISTS sale_order_payment (
    id        BIGINT      NOT NULL DEFAULT nextval('sale_order_payment_id_seq'),
    order_id  BIGINT      NOT NULL,
    method    VARCHAR(30) NOT NULL,
    amount    BIGINT      NOT NULL,
    reference VARCHAR(100),

    CONSTRAINT pk_sale_order_payment PRIMARY KEY (id),
    CONSTRAINT fk_sale_order_payment_order FOREIGN KEY (order_id) REFERENCES sale_order (id) ON DELETE CASCADE,
    CONSTRAINT chk_sale_order_payment_method CHECK (method IN ('CASH', 'BANK_TRANSFER', 'CARD', 'EWALLET'))
);

CREATE SEQUENCE IF NOT EXISTS sepay_payment_intent_id_seq
    AS BIGINT START WITH 1 INCREMENT BY 1 MINVALUE 1;

CREATE TABLE IF NOT EXISTS sepay_payment_intent (
    id                   BIGINT       NOT NULL DEFAULT nextval('sepay_payment_intent_id_seq'),
    payment_code         VARCHAR(32)  NOT NULL,
    idempotency_key      VARCHAR(100) NOT NULL,
    branch_id            BIGINT       NOT NULL,
    shift_id             BIGINT,
    created_by_username  VARCHAR(100) NOT NULL,
    expected_amount      BIGINT       NOT NULL,
    amount_in            BIGINT,
    status               VARCHAR(24)  NOT NULL DEFAULT 'PENDING',
    qr_url               TEXT         NOT NULL,
    order_payload_json   TEXT         NOT NULL,
    sepay_transaction_id BIGINT,
    reference_code       VARCHAR(100),
    order_id             BIGINT,
    error_message        TEXT,
    expires_at           TIMESTAMP    NOT NULL,
    paid_at              TIMESTAMP,
    version              BIGINT       NOT NULL DEFAULT 0,
    created_by           VARCHAR(100) NOT NULL,
    created_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by           VARCHAR(100),
    updated_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_sepay_payment_intent PRIMARY KEY (id),
    CONSTRAINT fk_sepay_intent_branch FOREIGN KEY (branch_id) REFERENCES branch (id) ON DELETE RESTRICT,
    CONSTRAINT uq_sepay_intent_payment_code UNIQUE (payment_code),
    CONSTRAINT uq_sepay_intent_idempotency_key UNIQUE (idempotency_key),
    CONSTRAINT uq_sepay_intent_tx_id UNIQUE (sepay_transaction_id),
    CONSTRAINT chk_sepay_intent_status CHECK (status IN ('PENDING', 'PROCESSING', 'PAID', 'FAILED', 'EXPIRED', 'CANCELLED'))
);

CREATE INDEX IF NOT EXISTS idx_sepay_intent_status_expires ON sepay_payment_intent (status, expires_at);

CREATE TABLE IF NOT EXISTS return_order (
    id                     BIGINT       NOT NULL DEFAULT nextval('return_order_id_seq'),
    code                   VARCHAR(30)  NOT NULL,
    branch_id              BIGINT       NOT NULL,
    original_order_id      BIGINT       NOT NULL,
    shift_id               BIGINT,
    exchange_order_id      BIGINT,
    auto_disposal_note_id  BIGINT,

    items_refund_total     BIGINT       NOT NULL DEFAULT 0,
    rounding_refund_amount BIGINT       NOT NULL DEFAULT 0,
    total_refund           BIGINT       NOT NULL DEFAULT 0,
    reason                 TEXT,

    version                BIGINT       NOT NULL DEFAULT 0,
    created_by             VARCHAR(100) NOT NULL,
    created_at             TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by             VARCHAR(100),
    updated_at             TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_return_order PRIMARY KEY (id),
    CONSTRAINT fk_return_order_branch   FOREIGN KEY (branch_id)         REFERENCES branch (id)     ON DELETE RESTRICT,
    CONSTRAINT fk_return_order_original FOREIGN KEY (original_order_id) REFERENCES sale_order (id) ON DELETE RESTRICT,
    CONSTRAINT fk_return_order_shift    FOREIGN KEY (shift_id)          REFERENCES work_shift (id) ON DELETE RESTRICT,
    CONSTRAINT uq_return_order_branch_code UNIQUE (branch_id, code)
);

CREATE TABLE IF NOT EXISTS return_order_item (
    id                     BIGINT         NOT NULL DEFAULT nextval('return_order_item_id_seq'),
    return_order_id        BIGINT         NOT NULL,
    original_order_item_id BIGINT         NOT NULL,
    product_id             BIGINT         NOT NULL,
    product_unit_id        BIGINT         NOT NULL,
    product_name           VARCHAR(200)   NOT NULL,
    unit_name              VARCHAR(100)   NOT NULL,
    conversion_rate        INTEGER        NOT NULL DEFAULT 1,
    quantity               NUMERIC(19, 3) NOT NULL,
    base_quantity          NUMERIC(19, 3) NOT NULL,
    refund_amount          BIGINT         NOT NULL,
    base_unit_cost         BIGINT         NOT NULL DEFAULT 0,
    defective              BOOLEAN        NOT NULL DEFAULT FALSE,

    CONSTRAINT pk_return_order_item PRIMARY KEY (id),
    CONSTRAINT fk_return_order_item_parent FOREIGN KEY (return_order_id)        REFERENCES return_order (id)    ON DELETE CASCADE,
    CONSTRAINT fk_return_order_item_orig   FOREIGN KEY (original_order_item_id) REFERENCES sale_order_item (id) ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS purchase_receipt (
    id              BIGINT       NOT NULL DEFAULT nextval('purchase_receipt_id_seq'),
    code            VARCHAR(30)  NOT NULL,
    branch_id       BIGINT       NOT NULL,
    supplier_id     BIGINT       NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',

    subtotal        BIGINT       NOT NULL DEFAULT 0,
    discount_type   VARCHAR(20),
    discount_value  BIGINT       NOT NULL DEFAULT 0,
    discount_amount BIGINT       NOT NULL DEFAULT 0,
    total_amount    BIGINT       NOT NULL DEFAULT 0,

    note            TEXT,
    completed_at    TIMESTAMP,
    completed_by    VARCHAR(100),
    cancel_reason   TEXT,
    cancelled_at    TIMESTAMP,
    cancelled_by    VARCHAR(100),

    version         BIGINT       NOT NULL DEFAULT 0,
    created_by      VARCHAR(100) NOT NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by      VARCHAR(100),
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_purchase_receipt PRIMARY KEY (id),
    CONSTRAINT fk_purchase_receipt_branch   FOREIGN KEY (branch_id)   REFERENCES branch (id)   ON DELETE RESTRICT,
    CONSTRAINT fk_purchase_receipt_supplier FOREIGN KEY (supplier_id) REFERENCES supplier (id) ON DELETE RESTRICT,
    CONSTRAINT uq_purchase_receipt_branch_code UNIQUE (branch_id, code),
    CONSTRAINT chk_purchase_receipt_status CHECK (status IN ('DRAFT', 'COMPLETED', 'CANCELLED'))
);

CREATE TABLE IF NOT EXISTS purchase_receipt_item (
    id                       BIGINT         NOT NULL DEFAULT nextval('purchase_receipt_item_id_seq'),
    receipt_id               BIGINT         NOT NULL,
    product_id               BIGINT         NOT NULL,
    product_unit_id          BIGINT         NOT NULL,
    product_name             VARCHAR(200)   NOT NULL,
    unit_name                VARCHAR(100)   NOT NULL,
    conversion_rate          INTEGER        NOT NULL DEFAULT 1,

    quantity                 NUMERIC(19, 3) NOT NULL,
    base_quantity            NUMERIC(19, 3) NOT NULL,
    unit_price               BIGINT         NOT NULL,
    line_gross               BIGINT         NOT NULL,
    discount_type            VARCHAR(20),
    discount_value           BIGINT         NOT NULL DEFAULT 0,
    line_discount_amount     BIGINT         NOT NULL DEFAULT 0,
    allocated_receipt_disc   BIGINT         NOT NULL DEFAULT 0,
    line_net_amount          BIGINT         NOT NULL,
    effective_base_unit_cost NUMERIC(19, 4) NOT NULL,

    CONSTRAINT pk_purchase_receipt_item PRIMARY KEY (id),
    CONSTRAINT fk_purchase_receipt_item_parent FOREIGN KEY (receipt_id) REFERENCES purchase_receipt (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS stocktake (
    id           BIGINT       NOT NULL DEFAULT nextval('stocktake_id_seq'),
    code         VARCHAR(30)  NOT NULL,
    branch_id    BIGINT       NOT NULL,
    status       VARCHAR(20)  NOT NULL DEFAULT 'COUNTING',
    note         TEXT,
    approved_by  VARCHAR(100),
    approved_at  TIMESTAMP,
    cancelled_by VARCHAR(100),
    cancelled_at TIMESTAMP,

    version      BIGINT       NOT NULL DEFAULT 0,
    created_by   VARCHAR(100) NOT NULL,
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by   VARCHAR(100),
    updated_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_stocktake PRIMARY KEY (id),
    CONSTRAINT fk_stocktake_branch FOREIGN KEY (branch_id) REFERENCES branch (id) ON DELETE RESTRICT,
    CONSTRAINT uq_stocktake_branch_code UNIQUE (branch_id, code),
    CONSTRAINT chk_stocktake_status CHECK (status IN ('COUNTING', 'BALANCED', 'CANCELLED'))
);

CREATE TABLE IF NOT EXISTS stocktake_item (
    id                     BIGINT         NOT NULL DEFAULT nextval('stocktake_item_id_seq'),
    stocktake_id           BIGINT         NOT NULL,
    product_id             BIGINT         NOT NULL,
    product_name           VARCHAR(200)   NOT NULL,
    counted_base_quantity  NUMERIC(19, 3) NOT NULL,
    system_base_quantity   NUMERIC(19, 3),
    variance_base_quantity NUMERIC(19, 3),
    unit_cost_at_approval  BIGINT,

    CONSTRAINT pk_stocktake_item PRIMARY KEY (id),
    CONSTRAINT fk_stocktake_item_parent FOREIGN KEY (stocktake_id) REFERENCES stocktake (id) ON DELETE CASCADE,
    CONSTRAINT uq_stocktake_item_product UNIQUE (stocktake_id, product_id)
);

CREATE TABLE IF NOT EXISTS disposal_note (
    id               BIGINT       NOT NULL DEFAULT nextval('disposal_note_id_seq'),
    code             VARCHAR(30)  NOT NULL,
    branch_id        BIGINT       NOT NULL,
    status           VARCHAR(30)  NOT NULL DEFAULT 'DRAFT',
    reason           TEXT         NOT NULL,
    source_return_id BIGINT,
    approved_by      VARCHAR(100),
    approved_at      TIMESTAMP,
    rejected_by      VARCHAR(100),
    rejected_at      TIMESTAMP,
    reject_reason    TEXT,

    version          BIGINT       NOT NULL DEFAULT 0,
    created_by       VARCHAR(100) NOT NULL,
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by       VARCHAR(100),
    updated_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_disposal_note PRIMARY KEY (id),
    CONSTRAINT fk_disposal_note_branch FOREIGN KEY (branch_id) REFERENCES branch (id) ON DELETE RESTRICT,
    CONSTRAINT uq_disposal_note_branch_code UNIQUE (branch_id, code),
    CONSTRAINT chk_disposal_note_status CHECK (status IN ('DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'REJECTED'))
);

CREATE TABLE IF NOT EXISTS disposal_note_item (
    id                    BIGINT         NOT NULL DEFAULT nextval('disposal_note_item_id_seq'),
    disposal_note_id      BIGINT         NOT NULL,
    product_id            BIGINT         NOT NULL,
    product_unit_id       BIGINT         NOT NULL,
    product_name          VARCHAR(200)   NOT NULL,
    unit_name             VARCHAR(100)   NOT NULL,
    conversion_rate       INTEGER        NOT NULL DEFAULT 1,
    quantity              NUMERIC(19, 3) NOT NULL,
    base_quantity         NUMERIC(19, 3) NOT NULL,
    unit_cost_at_approval BIGINT,

    CONSTRAINT pk_disposal_note_item PRIMARY KEY (id),
    CONSTRAINT fk_disposal_note_item_parent FOREIGN KEY (disposal_note_id) REFERENCES disposal_note (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_disposal_note_branch_status ON disposal_note (branch_id, status);


-- ============================================================================
-- 5. INIT DATA (CHI NHÁNH MẶC ĐỊNH, PHÂN QUYỀN 4 ROLE, ADMIN, ĐƠN VỊ TÍNH)
-- ============================================================================

-- 5.1 Chi nhánh mặc định CN01 & kho KHO-CN01
INSERT INTO branch (code, name, is_default, active, created_by)
SELECT 'CN' || LPAD(nextval('branch_code_seq')::TEXT, 2, '0'),
       'Chi nhánh mặc định',
       TRUE,
       TRUE,
       'SYSTEM'
WHERE NOT EXISTS (SELECT 1 FROM branch);

INSERT INTO warehouse (branch_id, code, name, active, created_by)
SELECT b.id,
       'KHO-' || b.code,
       'Kho ' || b.name,
       TRUE,
       'SYSTEM'
FROM branch b
WHERE NOT EXISTS (SELECT 1 FROM warehouse w WHERE w.branch_id = b.id);

-- 5.2 6 Actions chuẩn
INSERT INTO actions (code, name, description, created_by)
VALUES
    ('view',   'Xem',       'Xem danh sách hoặc thông tin chi tiết', 'SYSTEM'),
    ('create', 'Tạo',       'Tạo mới dữ liệu',                       'SYSTEM'),
    ('update', 'Cập nhật',  'Thay đổi dữ liệu hoặc trạng thái',      'SYSTEM'),
    ('delete', 'Xóa',       'Xóa, hủy hoặc ngừng sử dụng',           'SYSTEM'),
    ('import', 'Nhập file', 'Nhập dữ liệu từ Excel hoặc CSV',        'SYSTEM'),
    ('export', 'Xuất file', 'Xuất dữ liệu ra Excel hoặc CSV',        'SYSTEM')
ON CONFLICT (code) DO NOTHING;

-- 5.3 4 Roles mặc định: ADMIN, MANAGER, WAREHOUSE_STAFF, CASHIER
INSERT INTO roles (name, description, active, created_by)
SELECT v.name, v.description, TRUE, 'SYSTEM'
FROM (VALUES
    ('ADMIN',           'Toàn quyền hệ thống, quản lý nhân viên, vai trò và cấu hình cửa hàng'),
    ('MANAGER',         'Quản lý vận hành chi nhánh, nhân viên, hàng hóa, kho và báo cáo'),
    ('WAREHOUSE_STAFF', 'Nhập hàng, kiểm kê, quản lý tồn kho và lập phiếu xuất hủy'),
    ('CASHIER',         'Bán hàng tại quầy, quản lý ca, đơn hàng, trả hàng và khách hàng')
) AS v(name, description)
WHERE NOT EXISTS (
    SELECT 1 FROM roles r WHERE LOWER(TRIM(r.name)) = LOWER(TRIM(v.name))
);

-- 5.4 22 Functions theo SRS-LG-PQ v1.0
INSERT INTO functions (code, name, description, active, created_by)
VALUES
    ('staff',              'Quản lý nhân viên',     'Quản lý tài khoản và phân công nhân viên (HT-02)',               TRUE, 'SYSTEM'),
    ('role',               'Quản lý vai trò',       'Quản lý vai trò và phân quyền (HT-02)',                          TRUE, 'SYSTEM'),
    ('branch',             'Quản lý chi nhánh',     'Xem, tạo, sửa, ngừng hoạt động chi nhánh (HT-04)',               TRUE, 'SYSTEM'),
    ('store',              'Cấu hình cửa hàng',     'Xem và cập nhật thông tin, thông số cửa hàng (HT-04)',           TRUE, 'SYSTEM'),
    ('audit',              'Nhật ký thao tác',      'Tra cứu và xuất nhật ký thao tác (HT-03)',                       TRUE, 'SYSTEM'),
    ('product',            'Quản lý sản phẩm',      'Quản lý sản phẩm, nhóm hàng và đơn vị quy đổi (HH-01, HH-03)',   TRUE, 'SYSTEM'),
    ('product_cost',       'Giá vốn sản phẩm',      'Xem và điều chỉnh giá vốn sản phẩm (HH-01)',                     TRUE, 'SYSTEM'),
    ('price_book',         'Bảng giá',              'Quản lý bảng giá theo nhóm khách hàng (HH-04)',                  TRUE, 'SYSTEM'),
    ('shift',              'Ca làm việc',           'Mở và đóng ca làm việc tại quầy (BH-08)',                        TRUE, 'SYSTEM'),
    ('order',              'Bán hàng',              'Tạo và xử lý đơn bán hàng tại POS (BH-01..BH-06)',               TRUE, 'SYSTEM'),
    ('return',             'Phiếu trả hàng',        'Nhận trả hàng và đổi hàng tại POS (BH-07)',                      TRUE, 'SYSTEM'),
    ('purchase',           'Nhập hàng',             'Tạo và xử lý phiếu nhập hàng (KH-01)',                           TRUE, 'SYSTEM'),
    ('stock',              'Tồn kho, thẻ kho',      'Xem tồn kho khả dụng và thẻ kho (KH-02)',                        TRUE, 'SYSTEM'),
    ('stocktake',          'Phiếu kiểm kê',         'Lập và đếm phiếu kiểm kê kho (KH-03)',                           TRUE, 'SYSTEM'),
    ('stocktake_approval', 'Duyệt kiểm kê',         'Duyệt cân bằng phiếu kiểm kê kho (KH-03)',                       TRUE, 'SYSTEM'),
    ('disposal',           'Phiếu xuất hủy',        'Lập và gửi duyệt phiếu xuất hủy (KH-04)',                        TRUE, 'SYSTEM'),
    ('disposal_approval',  'Duyệt xuất hủy',        'Duyệt hoặc từ chối phiếu xuất hủy (KH-04)',                      TRUE, 'SYSTEM'),
    ('customer',           'Khách hàng',            'Quản lý thông tin khách hàng (KH-C01)',                          TRUE, 'SYSTEM'),
    ('supplier',           'Nhà cung cấp',          'Quản lý thông tin nhà cung cấp (KH-01)',                         TRUE, 'SYSTEM'),
    ('dashboard',          'Tổng quan trong ngày',  'Xem tổng quan hoạt động trong ngày (BC-01)',                     TRUE, 'SYSTEM'),
    ('report_sales',       'Báo cáo doanh thu',     'Xem và xuất báo cáo doanh thu, bán chạy (BC-02, BC-03)',         TRUE, 'SYSTEM'),
    ('report_stock',       'Báo cáo tồn kho',       'Xem và xuất báo cáo xuất nhập tồn (BC-04)',                      TRUE, 'SYSTEM')
ON CONFLICT (code) DO NOTHING;

-- 5.5 Ma trận phân quyền chuẩn SRS-LG-PQ v1.0 (ADMIN: 68 | MANAGER: 55 | WAREHOUSE_STAFF: 17 | CASHIER: 13)
WITH permission_matrix(role_name, function_code, action_code) AS (
    VALUES
        -- ADMIN (68 cặp quyền — toàn quyền)
        ('ADMIN', 'staff',              'view'),
        ('ADMIN', 'staff',              'create'),
        ('ADMIN', 'staff',              'update'),
        ('ADMIN', 'staff',              'delete'),
        ('ADMIN', 'role',               'view'),
        ('ADMIN', 'role',               'create'),
        ('ADMIN', 'role',               'update'),
        ('ADMIN', 'role',               'delete'),
        ('ADMIN', 'branch',             'view'),
        ('ADMIN', 'branch',             'create'),
        ('ADMIN', 'branch',             'update'),
        ('ADMIN', 'branch',             'delete'),
        ('ADMIN', 'store',              'view'),
        ('ADMIN', 'store',              'update'),
        ('ADMIN', 'audit',              'view'),
        ('ADMIN', 'audit',              'export'),
        ('ADMIN', 'product',            'view'),
        ('ADMIN', 'product',            'create'),
        ('ADMIN', 'product',            'update'),
        ('ADMIN', 'product',            'delete'),
        ('ADMIN', 'product',            'import'),
        ('ADMIN', 'product',            'export'),
        ('ADMIN', 'product_cost',       'view'),
        ('ADMIN', 'product_cost',       'update'),
        ('ADMIN', 'price_book',         'view'),
        ('ADMIN', 'price_book',         'create'),
        ('ADMIN', 'price_book',         'update'),
        ('ADMIN', 'price_book',         'delete'),
        ('ADMIN', 'shift',              'view'),
        ('ADMIN', 'shift',              'create'),
        ('ADMIN', 'shift',              'update'),
        ('ADMIN', 'order',              'view'),
        ('ADMIN', 'order',              'create'),
        ('ADMIN', 'order',              'update'),
        ('ADMIN', 'order',              'delete'),
        ('ADMIN', 'order',              'export'),
        ('ADMIN', 'return',             'view'),
        ('ADMIN', 'return',             'create'),
        ('ADMIN', 'return',             'export'),
        ('ADMIN', 'purchase',           'view'),
        ('ADMIN', 'purchase',           'create'),
        ('ADMIN', 'purchase',           'update'),
        ('ADMIN', 'purchase',           'delete'),
        ('ADMIN', 'purchase',           'export'),
        ('ADMIN', 'stock',              'view'),
        ('ADMIN', 'stock',              'export'),
        ('ADMIN', 'stocktake',          'view'),
        ('ADMIN', 'stocktake',          'create'),
        ('ADMIN', 'stocktake',          'update'),
        ('ADMIN', 'stocktake_approval', 'update'),
        ('ADMIN', 'disposal',           'view'),
        ('ADMIN', 'disposal',           'create'),
        ('ADMIN', 'disposal',           'update'),
        ('ADMIN', 'disposal_approval',  'update'),
        ('ADMIN', 'customer',           'view'),
        ('ADMIN', 'customer',           'create'),
        ('ADMIN', 'customer',           'update'),
        ('ADMIN', 'customer',           'delete'),
        ('ADMIN', 'customer',           'export'),
        ('ADMIN', 'supplier',           'view'),
        ('ADMIN', 'supplier',           'create'),
        ('ADMIN', 'supplier',           'update'),
        ('ADMIN', 'supplier',           'delete'),
        ('ADMIN', 'dashboard',          'view'),
        ('ADMIN', 'report_sales',       'view'),
        ('ADMIN', 'report_sales',       'export'),
        ('ADMIN', 'report_stock',       'view'),
        ('ADMIN', 'report_stock',       'export'),

        -- MANAGER (55 cặp quyền)
        ('MANAGER', 'staff',              'view'),
        ('MANAGER', 'staff',              'create'),
        ('MANAGER', 'staff',              'update'),
        ('MANAGER', 'role',               'view'),
        ('MANAGER', 'branch',             'view'),
        ('MANAGER', 'store',              'view'),
        ('MANAGER', 'audit',              'view'),
        ('MANAGER', 'product',            'view'),
        ('MANAGER', 'product',            'create'),
        ('MANAGER', 'product',            'update'),
        ('MANAGER', 'product',            'delete'),
        ('MANAGER', 'product',            'import'),
        ('MANAGER', 'product',            'export'),
        ('MANAGER', 'product_cost',       'view'),
        ('MANAGER', 'price_book',         'view'),
        ('MANAGER', 'price_book',         'create'),
        ('MANAGER', 'price_book',         'update'),
        ('MANAGER', 'price_book',         'delete'),
        ('MANAGER', 'shift',              'view'),
        ('MANAGER', 'shift',              'create'),
        ('MANAGER', 'shift',              'update'),
        ('MANAGER', 'order',              'view'),
        ('MANAGER', 'order',              'create'),
        ('MANAGER', 'order',              'update'),
        ('MANAGER', 'order',              'delete'),
        ('MANAGER', 'order',              'export'),
        ('MANAGER', 'return',             'view'),
        ('MANAGER', 'return',             'create'),
        ('MANAGER', 'return',             'export'),
        ('MANAGER', 'purchase',           'view'),
        ('MANAGER', 'purchase',           'create'),
        ('MANAGER', 'purchase',           'update'),
        ('MANAGER', 'purchase',           'export'),
        ('MANAGER', 'stock',              'view'),
        ('MANAGER', 'stock',              'export'),
        ('MANAGER', 'stocktake',          'view'),
        ('MANAGER', 'stocktake',          'create'),
        ('MANAGER', 'stocktake',          'update'),
        ('MANAGER', 'stocktake_approval', 'update'),
        ('MANAGER', 'disposal',           'view'),
        ('MANAGER', 'disposal',           'create'),
        ('MANAGER', 'disposal',           'update'),
        ('MANAGER', 'disposal_approval',  'update'),
        ('MANAGER', 'customer',           'view'),
        ('MANAGER', 'customer',           'create'),
        ('MANAGER', 'customer',           'update'),
        ('MANAGER', 'customer',           'export'),
        ('MANAGER', 'supplier',           'view'),
        ('MANAGER', 'supplier',           'create'),
        ('MANAGER', 'supplier',           'update'),
        ('MANAGER', 'dashboard',          'view'),
        ('MANAGER', 'report_sales',       'view'),
        ('MANAGER', 'report_sales',       'export'),
        ('MANAGER', 'report_stock',       'view'),
        ('MANAGER', 'report_stock',       'export'),

        -- WAREHOUSE_STAFF (17 cặp quyền)
        ('WAREHOUSE_STAFF', 'branch',       'view'),
        ('WAREHOUSE_STAFF', 'product',      'view'),
        ('WAREHOUSE_STAFF', 'product_cost', 'view'),
        ('WAREHOUSE_STAFF', 'purchase',     'view'),
        ('WAREHOUSE_STAFF', 'purchase',     'create'),
        ('WAREHOUSE_STAFF', 'purchase',     'update'),
        ('WAREHOUSE_STAFF', 'stock',        'view'),
        ('WAREHOUSE_STAFF', 'stock',        'export'),
        ('WAREHOUSE_STAFF', 'stocktake',    'view'),
        ('WAREHOUSE_STAFF', 'stocktake',    'create'),
        ('WAREHOUSE_STAFF', 'stocktake',    'update'),
        ('WAREHOUSE_STAFF', 'disposal',     'view'),
        ('WAREHOUSE_STAFF', 'disposal',     'create'),
        ('WAREHOUSE_STAFF', 'disposal',     'update'),
        ('WAREHOUSE_STAFF', 'supplier',     'view'),
        ('WAREHOUSE_STAFF', 'report_stock', 'view'),
        ('WAREHOUSE_STAFF', 'report_stock', 'export'),

        -- CASHIER (13 cặp quyền)
        ('CASHIER', 'branch',   'view'),
        ('CASHIER', 'product',  'view'),
        ('CASHIER', 'shift',    'view'),
        ('CASHIER', 'shift',    'create'),
        ('CASHIER', 'shift',    'update'),
        ('CASHIER', 'order',    'view'),
        ('CASHIER', 'order',    'create'),
        ('CASHIER', 'return',   'view'),
        ('CASHIER', 'return',   'create'),
        ('CASHIER', 'stock',    'view'),
        ('CASHIER', 'customer', 'view'),
        ('CASHIER', 'customer', 'create'),
        ('CASHIER', 'customer', 'update')
)
INSERT INTO roles_permissions (role_id, function_id, action_id, created_by)
SELECT r.id, f.id, a.id, 'SYSTEM'
FROM permission_matrix pm
JOIN roles r     ON LOWER(TRIM(r.name)) = LOWER(TRIM(pm.role_name))
JOIN functions f ON f.code = pm.function_code
JOIN actions a   ON a.code = pm.action_code
ON CONFLICT (role_id, function_id, action_id) DO NOTHING;

-- 5.6 Tài khoản admin ứng dụng POS (username 'pos_admin' khác với 'admin' của Keycloak Master Realm) & gán chi nhánh CN01
INSERT INTO employees (name, username, role_id, status, created_by)
SELECT 'Quản trị hệ thống', 'pos_admin', r.id, 'active', 'SYSTEM'
FROM roles r
WHERE LOWER(TRIM(r.name)) = 'admin'
  AND NOT EXISTS (SELECT 1 FROM employees WHERE username = 'pos_admin');

INSERT INTO employee_branch (employee_id, branch_id, is_primary, created_by)
SELECT e.id, b.id, TRUE, 'SYSTEM'
FROM employees e
CROSS JOIN branch b
WHERE e.username = 'pos_admin'
  AND b.is_default = TRUE
ON CONFLICT (employee_id, branch_id) DO NOTHING;

-- 5.7 Đơn vị tính cơ bản
INSERT INTO unit (code, name, description, active, created_by)
SELECT v.code, v.name, v.description, TRUE, 'SYSTEM'
FROM (VALUES
    ('CAI',   'Cái',   'Đơn vị tính lẻ theo cái'),
    ('HOP',   'Hộp',   'Đơn vị tính theo hộp'),
    ('THUNG', 'Thùng', 'Đơn vị tính theo thùng'),
    ('CHAI',  'Chai',  'Đơn vị tính theo chai'),
    ('GOI',   'Gói',   'Đơn vị tính theo gói'),
    ('KG',    'Kg',    'Đơn vị tính theo khối lượng (kg)')
) AS v(code, name, description)
WHERE NOT EXISTS (
    SELECT 1 FROM unit u WHERE LOWER(BTRIM(u.code)) = LOWER(BTRIM(v.code))
);

COMMIT;
