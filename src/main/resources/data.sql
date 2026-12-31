INSERT OR IGNORE INTO orders (id, customer_name, subtotal_cents, discount_percent, coupon_cents, coupon_code, payable_cents, status, version, created_at, updated_at)
VALUES (1, 'Alice', 10000, 10, 500, NULL, 8500, 'CREATED', 0, '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z');

INSERT OR IGNORE INTO orders (id, customer_name, subtotal_cents, discount_percent, coupon_cents, coupon_code, payable_cents, status, version, created_at, updated_at, paid_at)
VALUES (2, 'Bob', 5000, 0, 0, NULL, 5000, 'PAID', 1, '2026-01-01T00:01:00Z', '2026-01-01T00:02:00Z', '2026-01-01T00:02:00Z');

INSERT OR IGNORE INTO inventory (sku, name, stock, unit_price_cents, version, created_at, updated_at)
VALUES ('SKU-BOOK', 'Spring Boot 实战', 10, 5000, 0, '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z');
INSERT OR IGNORE INTO inventory (sku, name, stock, unit_price_cents, version, created_at, updated_at)
VALUES ('SKU-MUG', 'Gate Vault 马克杯', 3, 2000, 0, '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z');
INSERT OR IGNORE INTO inventory (sku, name, stock, unit_price_cents, version, created_at, updated_at)
VALUES ('SKU-KEY', '限量机械键盘', 1, 30000, 0, '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z');

INSERT OR IGNORE INTO coupons (code, min_subtotal_cents, discount_cents, max_uses, used_count, active, version, created_at, updated_at)
VALUES ('WELCOME500', 3000, 500, 100, 0, 1, 0, '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z');
INSERT OR IGNORE INTO coupons (code, min_subtotal_cents, discount_cents, max_uses, used_count, active, version, created_at, updated_at)
VALUES ('VIP2000', 10000, 2000, 1, 0, 1, 0, '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z');
INSERT OR IGNORE INTO coupons (code, min_subtotal_cents, discount_cents, max_uses, used_count, active, version, created_at, updated_at)
VALUES ('EXPIRED100', 0, 100, 10, 0, 0, 0, '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z');

INSERT OR IGNORE INTO order_events (id, order_id, event_type, from_status, to_status, note, version, created_at, updated_at)
VALUES (1, 1, 'CREATED', NULL, 'CREATED', 'seed order #1', 0, '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z');
INSERT OR IGNORE INTO order_events (id, order_id, event_type, from_status, to_status, note, version, created_at, updated_at)
VALUES (2, 2, 'CREATED', NULL, 'CREATED', 'seed order #2', 0, '2026-01-01T00:01:00Z', '2026-01-01T00:01:00Z');
INSERT OR IGNORE INTO order_events (id, order_id, event_type, from_status, to_status, note, version, created_at, updated_at)
VALUES (3, 2, 'PAID', 'CREATED', 'PAID', 'seed payment', 0, '2026-01-01T00:02:00Z', '2026-01-01T00:02:00Z');
