-- Tenants / Penjual terdaftar setelah verifikasi HMAC challenge:nonce
CREATE TABLE IF NOT EXISTS sellers (
    id TEXT PRIMARY KEY,
    admin_label TEXT NOT NULL,
    seller_prefix TEXT NOT NULL UNIQUE, -- 4 karakter unik penjual
    hmac_verified_at INTEGER NOT NULL,
    can_manage_packages INTEGER NOT NULL DEFAULT 1,
    can_manage_tokens INTEGER NOT NULL DEFAULT 1,
    created_at INTEGER NOT NULL
);

-- Paket voucher manual admin (QRIS + WA penjual)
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

-- Voucher terikat username + device_id (1 voucher = 1 device_id)
CREATE TABLE IF NOT EXISTS vouchers (
    code TEXT PRIMARY KEY,
    seller_prefix TEXT NOT NULL,
    package_id TEXT NOT NULL,
    bound_username TEXT NOT NULL,
    bound_device_id TEXT NOT NULL,
    duration_days INTEGER NOT NULL,
    token_quota INTEGER NOT NULL,
    status TEXT NOT NULL DEFAULT 'UNUSED', -- UNUSED | USED | REVOKED | EXPIRED
    redeemed_at INTEGER,
    expires_at INTEGER,
    created_at INTEGER NOT NULL,
    FOREIGN KEY (seller_prefix) REFERENCES sellers(seller_prefix),
    FOREIGN KEY (package_id) REFERENCES voucher_packages(id)
);

-- Audit log challenge:nonce agar tidak bisa di-replay
CREATE TABLE IF NOT EXISTS hmac_challenges (
    nonce TEXT PRIMARY KEY,
    challenge TEXT NOT NULL,
    used_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_vouchers_device ON vouchers(bound_device_id);
CREATE INDEX IF NOT EXISTS idx_vouchers_seller ON vouchers(seller_prefix);