-- Tenants / Penjual terdaftar setelah verifikasi HMAC challenge:nonce
CREATE TABLE IF NOT EXISTS sellers (
    id TEXT PRIMARY KEY,
    admin_label TEXT NOT NULL,
    seller_prefix TEXT NOT NULL UNIQUE,
    hmac_verified_at INTEGER NOT NULL,
    can_manage_packages INTEGER NOT NULL DEFAULT 1,
    can_manage_tokens INTEGER NOT NULL DEFAULT 1,
    created_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS voucher_packages (
    id TEXT PRIMARY KEY,
    seller_prefix TEXT NOT NULL,
    name TEXT NOT NULL,
    duration_days INTEGER NOT NULL,
    token_quota INTEGER NOT NULL,
    price_idr INTEGER NOT NULL,
    qris_payload TEXT NOT NULL,
    seller_whatsapp TEXT NOT NULL,
    active INTEGER NOT NULL DEFAULT 1,
    created_at INTEGER NOT NULL,
    FOREIGN KEY (seller_prefix) REFERENCES sellers(seller_prefix)
);

CREATE TABLE IF NOT EXISTS vouchers (
    code TEXT PRIMARY KEY,
    seller_prefix TEXT NOT NULL,
    package_id TEXT NOT NULL,
    bound_username TEXT NOT NULL,
    bound_device_id TEXT NOT NULL,
    duration_days INTEGER NOT NULL,
    token_quota INTEGER NOT NULL,
    status TEXT NOT NULL DEFAULT 'UNUSED',
    redeemed_at INTEGER,
    expires_at INTEGER,
    created_at INTEGER NOT NULL,
    FOREIGN KEY (seller_prefix) REFERENCES sellers(seller_prefix),
    FOREIGN KEY (package_id) REFERENCES voucher_packages(id)
);

CREATE TABLE IF NOT EXISTS hmac_challenges (
    nonce TEXT PRIMARY KEY,
    challenge TEXT NOT NULL,
    used_at INTEGER NOT NULL
);

-- Only SHA-256 token digests are persisted; raw bearer tokens stay on clients.
CREATE TABLE IF NOT EXISTS admin_sessions (
    token_hash TEXT PRIMARY KEY,
    seller_id TEXT NOT NULL,
    seller_prefix TEXT NOT NULL,
    created_at INTEGER NOT NULL,
    expires_at INTEGER NOT NULL,
    revoked_at INTEGER,
    FOREIGN KEY (seller_id) REFERENCES sellers(id),
    FOREIGN KEY (seller_prefix) REFERENCES sellers(seller_prefix)
);

CREATE INDEX IF NOT EXISTS idx_vouchers_device ON vouchers(bound_device_id);
CREATE INDEX IF NOT EXISTS idx_vouchers_seller ON vouchers(seller_prefix);
CREATE INDEX IF NOT EXISTS idx_admin_sessions_seller ON admin_sessions(seller_id);
CREATE INDEX IF NOT EXISTS idx_admin_sessions_expiry ON admin_sessions(expires_at);
