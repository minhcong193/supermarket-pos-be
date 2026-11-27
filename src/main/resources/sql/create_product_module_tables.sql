BEGIN;

-- =========================================================
-- SEQUENCES
-- =========================================================

CREATE SEQUENCE product_group_id_seq
    START WITH 1
    INCREMENT BY 1;

CREATE SEQUENCE product_id_seq
    START WITH 1
    INCREMENT BY 1;

CREATE SEQUENCE unit_id_seq
    START WITH 1
    INCREMENT BY 1;

CREATE SEQUENCE product_unit_id_seq
    START WITH 1
    INCREMENT BY 1;

CREATE SEQUENCE product_inventory_id_seq
    START WITH 1
    INCREMENT BY 1;


-- =========================================================
-- PRODUCT GROUP
-- =========================================================

CREATE TABLE product_group (
                               id BIGINT NOT NULL
                                                             DEFAULT nextval('product_group_id_seq'),

                               parent_id BIGINT,

                               name VARCHAR(200) NOT NULL,
                               code VARCHAR(50) NOT NULL,
                               description TEXT,

                               version BIGINT NOT NULL DEFAULT 0,
                               active BOOLEAN NOT NULL DEFAULT TRUE,

                               updated_by VARCHAR(100),
                               updated_at TIMESTAMP,

                               created_by VARCHAR(100) NOT NULL,
                               created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                               CONSTRAINT pk_product_group
                                   PRIMARY KEY (id),

                               CONSTRAINT fk_product_group_parent
                                   FOREIGN KEY (parent_id)
                                       REFERENCES product_group(id)
                                       ON DELETE RESTRICT,

                               CONSTRAINT chk_product_group_name
                                   CHECK (BTRIM(name) <> ''),

                               CONSTRAINT chk_product_group_code
                                   CHECK (BTRIM(code) <> ''),

                               CONSTRAINT chk_product_group_not_self_parent
                                   CHECK (parent_id IS NULL OR parent_id <> id)
);

ALTER SEQUENCE product_group_id_seq
    OWNED BY product_group.id;

CREATE UNIQUE INDEX uq_product_group_code
    ON product_group (LOWER(BTRIM(code)));

CREATE INDEX idx_product_group_parent
    ON product_group (parent_id);


-- =========================================================
-- PRODUCT
-- =========================================================

CREATE TABLE product (
                         id BIGINT NOT NULL
                                                                DEFAULT nextval('product_id_seq'),

                         name VARCHAR(200) NOT NULL,
                         normalized_name VARCHAR(200) NOT NULL,

                         sku VARCHAR(50) NOT NULL,

                         description TEXT,
                         image_storage_key VARCHAR(500),

                         allow_fractional_sale BOOLEAN NOT NULL DEFAULT FALSE,
                         track_inventory BOOLEAN NOT NULL DEFAULT TRUE,

                         group_id BIGINT,

                         version BIGINT NOT NULL DEFAULT 0,
                         active BOOLEAN NOT NULL DEFAULT TRUE,

                         updated_by VARCHAR(100),
                         updated_at TIMESTAMP,

                         created_by VARCHAR(100) NOT NULL,
                         created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                         CONSTRAINT pk_product
                             PRIMARY KEY (id),

                         CONSTRAINT fk_product_group
                             FOREIGN KEY (group_id)
                                 REFERENCES product_group(id)
                                 ON DELETE RESTRICT,

                         CONSTRAINT chk_product_name_length
                             CHECK (
                                 CHAR_LENGTH(BTRIM(name)) BETWEEN 3 AND 200
                                 ),

                         CONSTRAINT chk_product_normalized_name
                             CHECK (BTRIM(normalized_name) <> ''),

                         CONSTRAINT chk_product_sku
                             CHECK (BTRIM(sku) <> '')
);

ALTER SEQUENCE product_id_seq
    OWNED BY product.id;

-- SKU không được tái sử dụng, kể cả sản phẩm đã ngừng kinh doanh.
CREATE UNIQUE INDEX uq_product_sku
    ON product (LOWER(BTRIM(sku)));

-- Chỉ cấm trùng tên giữa các sản phẩm đang kinh doanh.
CREATE UNIQUE INDEX uq_product_active_normalized_name
    ON product (normalized_name)
    WHERE active = TRUE;

CREATE INDEX idx_product_group_id
    ON product (group_id);


-- =========================================================
-- UNIT
-- =========================================================

CREATE TABLE unit (
                      id BIGINT NOT NULL
                                                    DEFAULT nextval('unit_id_seq'),

                      name VARCHAR(100) NOT NULL,
                      code VARCHAR(30) NOT NULL,
                      description TEXT,

                      version BIGINT NOT NULL DEFAULT 0,
                      active BOOLEAN NOT NULL DEFAULT TRUE,

                      updated_by VARCHAR(100),
                      updated_at TIMESTAMP,

                      created_by VARCHAR(100) NOT NULL,
                      created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                      CONSTRAINT pk_unit
                          PRIMARY KEY (id),

                      CONSTRAINT chk_unit_name
                          CHECK (BTRIM(name) <> ''),

                      CONSTRAINT chk_unit_code
                          CHECK (BTRIM(code) <> '')
);

ALTER SEQUENCE unit_id_seq
    OWNED BY unit.id;

CREATE UNIQUE INDEX uq_unit_name
    ON unit (LOWER(BTRIM(name)));

CREATE UNIQUE INDEX uq_unit_code
    ON unit (LOWER(BTRIM(code)));


-- =========================================================
-- PRODUCT UNIT
-- =========================================================

CREATE TABLE product_unit (
                              id BIGINT NOT NULL
                                                                        DEFAULT nextval('product_unit_id_seq'),

                              product_id BIGINT NOT NULL,
                              unit_id BIGINT NOT NULL,

                              sale_price BIGINT NOT NULL,
                              barcode VARCHAR(100),

                              conversion_rate INTEGER NOT NULL,

                              is_base_unit BOOLEAN NOT NULL DEFAULT FALSE,
                              is_default_sale BOOLEAN NOT NULL DEFAULT FALSE,
                              is_default_stock_in_unit BOOLEAN NOT NULL DEFAULT FALSE,

                              version BIGINT NOT NULL DEFAULT 0,
                              active BOOLEAN NOT NULL DEFAULT TRUE,

                              updated_by VARCHAR(100),
                              updated_at TIMESTAMP,

                              created_by VARCHAR(100) NOT NULL,
                              created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                              CONSTRAINT pk_product_unit
                                  PRIMARY KEY (id),

                              CONSTRAINT fk_product_unit_product
                                  FOREIGN KEY (product_id)
                                      REFERENCES product(id)
                                      ON DELETE CASCADE,

                              CONSTRAINT fk_product_unit_unit
                                  FOREIGN KEY (unit_id)
                                      REFERENCES unit(id)
                                      ON DELETE RESTRICT,

                              CONSTRAINT chk_product_unit_sale_price
                                  CHECK (sale_price > 0),

                              CONSTRAINT chk_product_unit_barcode
                                  CHECK (
                                      barcode IS NULL
                                          OR BTRIM(barcode) <> ''
                                      ),

                              CONSTRAINT chk_product_unit_conversion_rate
                                  CHECK (
                                      (
                                          is_base_unit = TRUE
                                              AND conversion_rate = 1
                                          )
                                          OR
                                      (
                                          is_base_unit = FALSE
                                              AND conversion_rate BETWEEN 2 AND 10000
                                          )
                                      )
);

ALTER SEQUENCE product_unit_id_seq
    OWNED BY product_unit.id;

-- Một đơn vị chỉ được hoạt động một lần trong sản phẩm.
-- Bản ghi cũ inactive vẫn được giữ để bảo toàn lịch sử.
CREATE UNIQUE INDEX uq_product_unit_active
    ON product_unit (product_id, unit_id)
    WHERE active = TRUE;

-- Không trùng tỷ lệ giữa các đơn vị đang hoạt động.
CREATE UNIQUE INDEX uq_product_unit_active_conversion_rate
    ON product_unit (product_id, conversion_rate)
    WHERE active = TRUE;

-- Barcode duy nhất trên toàn hệ thống, kể cả đơn vị đã ngừng dùng.
CREATE UNIQUE INDEX uq_product_unit_barcode
    ON product_unit (barcode)
    WHERE barcode IS NOT NULL;

-- Tối đa một đơn vị cơ bản đang hoạt động.
CREATE UNIQUE INDEX uq_product_unit_base
    ON product_unit (product_id)
    WHERE is_base_unit = TRUE
        AND active = TRUE;

-- Tối đa một đơn vị bán mặc định đang hoạt động.
CREATE UNIQUE INDEX uq_product_unit_default_sale
    ON product_unit (product_id)
    WHERE is_default_sale = TRUE
        AND active = TRUE;

-- Tối đa một đơn vị nhập mặc định đang hoạt động.
CREATE UNIQUE INDEX uq_product_unit_default_stock_in
    ON product_unit (product_id)
    WHERE is_default_stock_in_unit = TRUE
        AND active = TRUE;

CREATE INDEX idx_product_unit_product
    ON product_unit (product_id);

CREATE INDEX idx_product_unit_unit
    ON product_unit (unit_id);


-- =========================================================
-- PRODUCT INVENTORY
-- =========================================================

CREATE TABLE product_inventory (
                                   id BIGINT NOT NULL
                                                                            DEFAULT nextval('product_inventory_id_seq'),

                                   product_id BIGINT NOT NULL,

                                   quantity_on_hand NUMERIC(19, 3) NOT NULL DEFAULT 0,
                                   low_stock_threshold NUMERIC(19, 3),
                                   average_cost NUMERIC(19, 4) NOT NULL DEFAULT 0,

                                   version BIGINT NOT NULL DEFAULT 0,

                                   updated_by VARCHAR(100),
                                   updated_at TIMESTAMP,

                                   created_by VARCHAR(100) NOT NULL,
                                   created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                   CONSTRAINT pk_product_inventory
                                       PRIMARY KEY (id),

                                   CONSTRAINT fk_product_inventory_product
                                       FOREIGN KEY (product_id)
                                           REFERENCES product(id)
                                           ON DELETE CASCADE,

                                   CONSTRAINT uq_product_inventory_product
                                       UNIQUE (product_id),

                                   CONSTRAINT chk_product_inventory_values
                                       CHECK (
                                           average_cost >= 0
                                               AND (
                                               low_stock_threshold IS NULL
                                                   OR low_stock_threshold >= 0
                                               )
                                           )
);

ALTER SEQUENCE product_inventory_id_seq
    OWNED BY product_inventory.id;

CREATE INDEX idx_product_inventory_quantity
    ON product_inventory (quantity_on_hand);

CREATE SEQUENCE product_sku_seq
    START WITH 1
    INCREMENT BY 1;

CREATE SEQUENCE product_unit_inventory_id_seq
    START WITH 1
    INCREMENT BY 1;

CREATE TABLE product_unit_inventory (
                                        id BIGINT NOT NULL
                                                                DEFAULT nextval('product_unit_inventory_id_seq'),

                                        product_unit_id BIGINT NOT NULL,

                                        quantity_on_hand NUMERIC(19, 3)
                                            NOT NULL DEFAULT 0,

                                        version BIGINT NOT NULL DEFAULT 0,

                                        updated_by VARCHAR(100),
                                        updated_at TIMESTAMP,

                                        created_by VARCHAR(100) NOT NULL,
                                        created_at TIMESTAMP NOT NULL
                                                                DEFAULT CURRENT_TIMESTAMP,

                                        CONSTRAINT pk_product_unit_inventory
                                            PRIMARY KEY (id),

                                        CONSTRAINT fk_product_unit_inventory_unit
                                            FOREIGN KEY (product_unit_id)
                                                REFERENCES product_unit(id)
                                                ON DELETE CASCADE,

                                        CONSTRAINT uq_product_unit_inventory_unit
                                            UNIQUE (product_unit_id),

                                        CONSTRAINT chk_product_unit_inventory_quantity
                                            CHECK (quantity_on_hand >= 0)
);

ALTER SEQUENCE product_unit_inventory_id_seq
    OWNED BY product_unit_inventory.id;

COMMIT;