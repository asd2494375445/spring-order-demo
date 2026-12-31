CREATE TABLE IF NOT EXISTS orders (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    customer_name TEXT NOT NULL,
    subtotal_cents INTEGER NOT NULL,
    discount_percent INTEGER NOT NULL,
    coupon_cents INTEGER NOT NULL,
    payable_cents INTEGER NOT NULL,
    status TEXT NOT NULL,
    created_at TEXT NOT NULL
);
