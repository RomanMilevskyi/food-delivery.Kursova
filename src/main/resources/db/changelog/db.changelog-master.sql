--liquibase formatted sql

--changeset roman:1
CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    loyalty_points INTEGER DEFAULT 0
);

--changeset roman:1b-create-orders
CREATE TABLE IF NOT EXISTS orders (
    id SERIAL PRIMARY KEY,
    username VARCHAR(100),
    address VARCHAR(255),
    payment_method VARCHAR(50),
    total_price DOUBLE PRECISION,
    status VARCHAR(50) DEFAULT 'Готується',
    created_at TIMESTAMP
);

--changeset roman:2-add-location-to-orders
ALTER TABLE orders ADD COLUMN IF NOT EXISTS latitude DOUBLE PRECISION;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS longitude DOUBLE PRECISION;

--changeset roman:3-create-categories-and-products
CREATE TABLE IF NOT EXISTS categories (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS products (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255),
    price DOUBLE PRECISION,
    description VARCHAR(255),
    category_id BIGINT,
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories(id)
);

--changeset roman:4-create-order-items
CREATE TABLE IF NOT EXISTS order_items (
    id BIGSERIAL PRIMARY KEY,
    order_id INTEGER NOT NULL,
    product_id BIGINT,
    product_name VARCHAR(255) NOT NULL,
    unit_price DOUBLE PRECISION NOT NULL,
    quantity INTEGER NOT NULL,
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE
);

--changeset roman:5-alter-orders-id-to-bigint
ALTER TABLE order_items DROP CONSTRAINT IF EXISTS fk_order_items_order;
ALTER TABLE orders ALTER COLUMN id TYPE BIGINT;
ALTER TABLE order_items ALTER COLUMN order_id TYPE BIGINT;
ALTER TABLE order_items
    ADD CONSTRAINT fk_order_items_order
    FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE;

--changeset roman:6-add-dish-type-and-cuisines
ALTER TABLE products ADD COLUMN IF NOT EXISTS dish_type VARCHAR(100);

INSERT INTO categories (id, name) VALUES
    (1, 'Італійська'),
    (2, 'Французька'),
    (3, 'Німецька'),
    (4, 'Польська'),
    (5, 'Американська'),
    (6, 'Японська'),
    (7, 'Українська')
ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name;

--changeset roman:7-create-user-analytics-snapshots
CREATE TABLE IF NOT EXISTS user_analytics_snapshots (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(100) NOT NULL,
    orders_analyzed INT NOT NULL,
    top_dishes_summary TEXT NOT NULL,
    top_cuisines_summary TEXT NOT NULL,
    total_spent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_user_analytics_snapshots_username_created
    ON user_analytics_snapshots (username, created_at DESC);

--changeset roman:8-add-role-and-order-comments
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS role VARCHAR(20) NOT NULL DEFAULT 'USER';

ALTER TABLE orders
    ADD COLUMN IF NOT EXISTS user_comment TEXT,
    ADD COLUMN IF NOT EXISTS admin_comment TEXT,
    ADD COLUMN IF NOT EXISTS admin_reviewed BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS spent_points INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS compensated_points INTEGER NOT NULL DEFAULT 0;

INSERT INTO users (username, password, loyalty_points, role)
VALUES ('admin', 'Admin', 0, 'ADMIN')
ON CONFLICT (username) DO UPDATE
SET password = EXCLUDED.password,
    role = 'ADMIN';