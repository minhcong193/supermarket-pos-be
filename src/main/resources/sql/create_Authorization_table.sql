-- =========================================================
-- 1. SEQUENCES
-- =========================================================

CREATE SEQUENCE roles_id_seq
    AS BIGINT
    START WITH 1
    INCREMENT BY 50
    MINVALUE 1
    CACHE 20;

CREATE SEQUENCE employees_id_seq
    AS BIGINT
    START WITH 1
    INCREMENT BY 50
    MINVALUE 1
    CACHE 20;

CREATE SEQUENCE functions_id_seq
    AS BIGINT
    START WITH 1
    INCREMENT BY 50
    MINVALUE 1
    CACHE 20;

CREATE SEQUENCE actions_id_seq
    AS BIGINT
    START WITH 1
    INCREMENT BY 50
    MINVALUE 1
    CACHE 20;

CREATE SEQUENCE roles_permissions_id_seq
    AS BIGINT
    START WITH 1
    INCREMENT BY 50
    MINVALUE 1
    CACHE 20;


-- =========================================================
-- 2. ROLES
-- =========================================================

CREATE TABLE roles (
    id          BIGINT       NOT NULL
                    DEFAULT nextval('roles_id_seq'),

    name        VARCHAR(50)  NOT NULL,
    description VARCHAR(255),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,

    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(255),
    updated_by  VARCHAR(255),

    CONSTRAINT pk_roles PRIMARY KEY (id),

    CONSTRAINT ck_roles_name_length
        CHECK (char_length(trim(name)) BETWEEN 2 AND 50)
);

ALTER SEQUENCE roles_id_seq
    OWNED BY roles.id;

-- Không phân biệt chữ hoa/thường và khoảng trắng đầu cuối.
CREATE UNIQUE INDEX uk_roles_normalized_name
    ON roles (LOWER(TRIM(name)));


-- =========================================================
-- 3. EMPLOYEES
-- Một employee chỉ có một role
-- =========================================================

CREATE TABLE employees (
    id          BIGINT       NOT NULL
                    DEFAULT nextval('employees_id_seq'),

    name        VARCHAR(100) NOT NULL,
    employee_id VARCHAR(50)  NOT NULL,
    role_id     BIGINT       NOT NULL,

    status      VARCHAR(20)  NOT NULL DEFAULT 'active',

    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(255),
    updated_by  VARCHAR(255),

    CONSTRAINT pk_employees PRIMARY KEY (id),

    CONSTRAINT uk_employees_employee_id
        UNIQUE (employee_id),

    CONSTRAINT fk_employees_role
        FOREIGN KEY (role_id)
            REFERENCES roles (id)
            ON UPDATE CASCADE
            ON DELETE RESTRICT,

    CONSTRAINT ck_employees_name_length
        CHECK (char_length(trim(name)) BETWEEN 2 AND 100),

    CONSTRAINT ck_employees_status
        CHECK (status IN (
            'invited',
            'active',
            'locked',
            'offboarded'
        ))
);

ALTER SEQUENCE employees_id_seq
    OWNED BY employees.id;

CREATE INDEX idx_employees_role_id
    ON employees (role_id);

CREATE INDEX idx_employees_status
    ON employees (status);


-- =========================================================
-- 4. FUNCTIONS
-- Ví dụ: staff, role, product, order, report_sales
-- =========================================================

CREATE TABLE functions (
    id          BIGINT       NOT NULL
                    DEFAULT nextval('functions_id_seq'),

    code        VARCHAR(50)  NOT NULL,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(255),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,

    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(255),
    updated_by  VARCHAR(255),

    CONSTRAINT pk_functions PRIMARY KEY (id),

    CONSTRAINT uk_functions_code
        UNIQUE (code),

    CONSTRAINT ck_functions_code_format
        CHECK (code ~ '^[a-z][a-z0-9_]*$')
);

ALTER SEQUENCE functions_id_seq
    OWNED BY functions.id;

CREATE UNIQUE INDEX uk_functions_normalized_name
    ON functions (LOWER(TRIM(name)));


-- =========================================================
-- 5. ACTIONS
-- Chỉ cho phép sáu action cố định
-- =========================================================

CREATE TABLE actions (
    id          BIGINT       NOT NULL
                    DEFAULT nextval('actions_id_seq'),

    code        VARCHAR(20)  NOT NULL,
    name        VARCHAR(50)  NOT NULL,
    description VARCHAR(255),

    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(255),
    updated_by  VARCHAR(255),

    CONSTRAINT pk_actions PRIMARY KEY (id),

    CONSTRAINT uk_actions_code
        UNIQUE (code),

    CONSTRAINT ck_actions_code
        CHECK (code IN (
            'view',
            'create',
            'update',
            'delete',
            'import',
            'export'
        ))
);

ALTER SEQUENCE actions_id_seq
    OWNED BY actions.id;


-- =========================================================
-- 6. ROLES_PERMISSIONS
-- Một quyền là role + function + action
-- =========================================================

CREATE TABLE roles_permissions (
    id          BIGINT      NOT NULL
                    DEFAULT nextval('roles_permissions_id_seq'),

    role_id     BIGINT      NOT NULL,
    function_id BIGINT      NOT NULL,
    action_id   BIGINT      NOT NULL,

    created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(255),
    updated_by  VARCHAR(255),

    CONSTRAINT pk_roles_permissions PRIMARY KEY (id),

    CONSTRAINT fk_roles_permissions_role
        FOREIGN KEY (role_id)
            REFERENCES roles (id)
            ON UPDATE CASCADE
            ON DELETE CASCADE,

    CONSTRAINT fk_roles_permissions_function
        FOREIGN KEY (function_id)
            REFERENCES functions (id)
            ON UPDATE CASCADE
            ON DELETE RESTRICT,

    CONSTRAINT fk_roles_permissions_action
        FOREIGN KEY (action_id)
            REFERENCES actions (id)
            ON UPDATE CASCADE
            ON DELETE RESTRICT,

    -- Không cho phép gán trùng một quyền cho cùng role.
    CONSTRAINT uk_roles_permissions
        UNIQUE (role_id, function_id, action_id)
);

ALTER SEQUENCE roles_permissions_id_seq
    OWNED BY roles_permissions.id;

CREATE INDEX idx_roles_permissions_role_id
    ON roles_permissions (role_id);

CREATE INDEX idx_roles_permissions_function_id
    ON roles_permissions (function_id);

CREATE INDEX idx_roles_permissions_action_id
    ON roles_permissions (action_id);