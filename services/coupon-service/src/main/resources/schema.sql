CREATE TABLE IF NOT EXISTS coupons (
    code TEXT PRIMARY KEY,
    min_subtotal_cents INTEGER NOT NULL,
    discount_cents INTEGER NOT NULL,
    max_uses INTEGER NOT NULL,
    used_count INTEGER NOT NULL DEFAULT 0,
    active INTEGER NOT NULL DEFAULT 1,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);
