INSERT OR IGNORE INTO coupons (code, min_subtotal_cents, discount_cents, max_uses, used_count, active, version, created_at, updated_at)
VALUES ('WELCOME500', 3000, 500, 100, 0, 1, 0, '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z');
INSERT OR IGNORE INTO coupons (code, min_subtotal_cents, discount_cents, max_uses, used_count, active, version, created_at, updated_at)
VALUES ('VIP2000', 10000, 2000, 1, 0, 1, 0, '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z');
INSERT OR IGNORE INTO coupons (code, min_subtotal_cents, discount_cents, max_uses, used_count, active, version, created_at, updated_at)
VALUES ('EXPIRED100', 0, 100, 10, 0, 0, 0, '2026-01-01T00:00:00Z', '2026-01-01T00:00:00Z');
