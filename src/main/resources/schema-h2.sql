CREATE TABLE IF NOT EXISTS orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_name VARCHAR(255) NOT NULL,
    subtotal_cents INT NOT NULL,
    discount_percent INT NOT NULL,
    coupon_cents INT NOT NULL,
    payable_cents INT NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at VARCHAR(64) NOT NULL
);
