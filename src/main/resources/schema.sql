-- 账号与登录会话：密码保存 PBKDF2 摘要，会话表只保存随机令牌的 SHA-256 摘要。
CREATE TABLE IF NOT EXISTS app_users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(40) NOT NULL,
    password_hash VARCHAR(128) NOT NULL,
    password_salt VARCHAR(64) NOT NULL,
    display_name VARCHAR(60) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'OPERATOR',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_app_users_username (username),
    CONSTRAINT ck_app_users_role CHECK (role IN ('ADMIN', 'OPERATOR'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 一个用户可同时拥有多个设备会话；过期会话由 AuthService 在登录时清理。
CREATE TABLE IF NOT EXISTS user_sessions (
    token_hash VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (token_hash),
    KEY idx_user_sessions_user (user_id),
    KEY idx_user_sessions_expires (expires_at),
    CONSTRAINT fk_user_sessions_user FOREIGN KEY (user_id) REFERENCES app_users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 商品档案：current_stock 与 unit_cost 只能通过 Product 领域方法和库存业务更新。
CREATE TABLE IF NOT EXISTS products (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(100) NOT NULL,
    specification VARCHAR(150) NOT NULL,
    unit VARCHAR(20) NOT NULL,
    safety_stock DECIMAL(18, 3) NOT NULL DEFAULT 0,
    current_stock DECIMAL(18, 3) NOT NULL DEFAULT 0,
    unit_cost DECIMAL(18, 4) NOT NULL DEFAULT 0,
    active TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_products_code (code),
    KEY idx_products_active_name (active, name),
    CONSTRAINT ck_products_safety_stock CHECK (safety_stock >= 0),
    CONSTRAINT ck_products_current_stock CHECK (current_stock >= 0),
    CONSTRAINT ck_products_unit_cost CHECK (unit_cost >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 入库单采用“主表 + 明细表”，状态机为 DRAFT -> APPROVED -> CANCELLED。
CREATE TABLE IF NOT EXISTS inbound_orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_no VARCHAR(40) NOT NULL,
    supplier VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    remark VARCHAR(500),
    created_by VARCHAR(50) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    audited_by VARCHAR(50),
    audited_at DATETIME(6),
    cancelled_by VARCHAR(50),
    cancelled_at DATETIME(6),
    cancel_reason VARCHAR(500),
    PRIMARY KEY (id),
    UNIQUE KEY uk_inbound_orders_order_no (order_no),
    KEY idx_inbound_status_created (status, created_at),
    CONSTRAINT ck_inbound_status CHECK (status IN ('DRAFT', 'APPROVED', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 同一入库单不允许重复选择同一商品，避免审核时出现同商品多行更新歧义。
CREATE TABLE IF NOT EXISTS inbound_order_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity DECIMAL(18, 3) NOT NULL,
    unit_cost DECIMAL(18, 4) NOT NULL,
    amount DECIMAL(18, 2) NOT NULL,
    remark VARCHAR(300),
    PRIMARY KEY (id),
    UNIQUE KEY uq_inbound_product (order_id, product_id),
    KEY idx_inbound_items_product (product_id),
    CONSTRAINT fk_inbound_items_order FOREIGN KEY (order_id) REFERENCES inbound_orders (id),
    CONSTRAINT fk_inbound_items_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT ck_inbound_item_qty CHECK (quantity > 0),
    CONSTRAINT ck_inbound_item_cost CHECK (unit_cost >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 出库单与入库单结构对称；审核时明细按 product_id 排序后再锁定商品行。
CREATE TABLE IF NOT EXISTS outbound_orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_no VARCHAR(40) NOT NULL,
    recipient VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    remark VARCHAR(500),
    created_by VARCHAR(50) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    audited_by VARCHAR(50),
    audited_at DATETIME(6),
    cancelled_by VARCHAR(50),
    cancelled_at DATETIME(6),
    cancel_reason VARCHAR(500),
    PRIMARY KEY (id),
    UNIQUE KEY uk_outbound_orders_order_no (order_no),
    KEY idx_outbound_status_created (status, created_at),
    CONSTRAINT ck_outbound_status CHECK (status IN ('DRAFT', 'APPROVED', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 出库明细的 unit_price 是销售单价；库存金额仍按商品移动平均成本核算。
CREATE TABLE IF NOT EXISTS outbound_order_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity DECIMAL(18, 3) NOT NULL,
    unit_price DECIMAL(18, 4) NOT NULL,
    amount DECIMAL(18, 2) NOT NULL,
    remark VARCHAR(300),
    PRIMARY KEY (id),
    UNIQUE KEY uq_outbound_product (order_id, product_id),
    KEY idx_outbound_items_product (product_id),
    CONSTRAINT fk_outbound_items_order FOREIGN KEY (order_id) REFERENCES outbound_orders (id),
    CONSTRAINT fk_outbound_items_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT ck_outbound_item_qty CHECK (quantity > 0),
    CONSTRAINT ck_outbound_item_price CHECK (unit_price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 盘点单：创建时记录账面快照，审核时按最新账面库存重新计算差异。
CREATE TABLE IF NOT EXISTS stocktake_orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_no VARCHAR(40) NOT NULL,
    count_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    remark VARCHAR(500),
    created_by VARCHAR(50) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    audited_by VARCHAR(50),
    audited_at DATETIME(6),
    cancelled_by VARCHAR(50),
    cancelled_at DATETIME(6),
    cancel_reason VARCHAR(500),
    PRIMARY KEY (id),
    UNIQUE KEY uk_stocktake_orders_order_no (order_no),
    KEY idx_stocktake_status_created (status, created_at),
    CONSTRAINT ck_stocktake_status CHECK (status IN ('DRAFT', 'APPROVED', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- difference_quantity = actual_quantity - book_quantity，正数盘盈、负数盘亏。
CREATE TABLE IF NOT EXISTS stocktake_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    stocktake_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    book_quantity DECIMAL(18, 3) NOT NULL,
    actual_quantity DECIMAL(18, 3) NOT NULL,
    difference_quantity DECIMAL(18, 3) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_stocktake_product (stocktake_id, product_id),
    KEY idx_stocktake_items_product (product_id),
    CONSTRAINT fk_stocktake_items_order FOREIGN KEY (stocktake_id) REFERENCES stocktake_orders (id),
    CONSTRAINT fk_stocktake_items_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT ck_stocktake_book_qty CHECK (book_quantity >= 0),
    CONSTRAINT ck_stocktake_actual_qty CHECK (actual_quantity >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 库存流水是不可变账本：记录每次变动的方向、前后库存、成本、金额和来源单据。
CREATE TABLE IF NOT EXISTS stock_movements (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    business_type VARCHAR(30) NOT NULL,
    direction VARCHAR(3) NOT NULL,
    quantity DECIMAL(18, 3) NOT NULL,
    before_stock DECIMAL(18, 3) NOT NULL,
    after_stock DECIMAL(18, 3) NOT NULL,
    unit_cost DECIMAL(18, 4) NOT NULL,
    amount DECIMAL(18, 2) NOT NULL,
    reference_type VARCHAR(30) NOT NULL,
    reference_no VARCHAR(50),
    occurred_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    remark VARCHAR(500),
    PRIMARY KEY (id),
    KEY idx_movements_product_time (product_id, occurred_at),
    KEY idx_movements_type_time (business_type, occurred_at),
    KEY idx_movements_reference (reference_type, reference_no),
    CONSTRAINT fk_movements_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT ck_movements_direction CHECK (direction IN ('IN', 'OUT')),
    CONSTRAINT ck_movements_quantity CHECK (quantity > 0),
    CONSTRAINT ck_movements_stock CHECK (before_stock >= 0 AND after_stock >= 0),
    CONSTRAINT ck_movements_cost CHECK (unit_cost >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 每个商品最多一条预警记录，在 OPEN 与 RESOLVED 之间复用。
CREATE TABLE IF NOT EXISTS inventory_alerts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    current_stock DECIMAL(18, 3) NOT NULL,
    safety_stock DECIMAL(18, 3) NOT NULL,
    shortage_quantity DECIMAL(18, 3) NOT NULL,
    suggested_quantity DECIMAL(18, 3) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    resolved_at DATETIME(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_inventory_alerts_product (product_id),
    KEY idx_alerts_status (status, updated_at),
    CONSTRAINT fk_alerts_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT ck_alerts_status CHECK (status IN ('OPEN', 'RESOLVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
