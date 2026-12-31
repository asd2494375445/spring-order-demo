INSERT OR IGNORE INTO orders (id, customer_name, subtotal_cents, discount_percent, coupon_cents, payable_cents, status, created_at)
VALUES (1, 'Alice', 10000, 10, 500, 8500, 'CREATED', '2026-01-01T00:00:00Z');

INSERT OR IGNORE INTO orders (id, customer_name, subtotal_cents, discount_percent, coupon_cents, payable_cents, status, created_at)
VALUES (2, 'Bob', 5000, 0, 0, 5000, 'PAID', '2026-01-01T00:01:00Z');
