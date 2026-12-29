export interface Env {
  DB: D1Database;
  HMAC_MASTER_SECRET: string;
}

export interface GenerateVoucherInput {
  sellerPrefix: string;
  packageId: string;
  boundUsername: string;
  boundDeviceId: string;
  durationDays: number;
  tokenQuota: number;
}

const DAY_MS = 24 * 60 * 60 * 1000;
const PREFIX_PATTERN = /^[A-HJ-NP-Z2-9]{4}$/;
const USERNAME_PATTERN = /^[A-Za-z0-9_.-]{3,64}$/;

function randomCodePart(length: number): string {
  const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  const bytes = new Uint8Array(length);
  crypto.getRandomValues(bytes);
  let out = "";
  for (let i = 0; i < length; i++) out += chars[bytes[i] % chars.length];
  return out;
}

function requiredText(value: unknown, max: number): string {
  return typeof value === "string" ? value.trim().slice(0, max) : "";
}

export async function createBoundVoucher(db: D1Database, input: GenerateVoucherInput) {
  const sellerPrefix = requiredText(input.sellerPrefix, 4).toUpperCase();
  const packageId = requiredText(input.packageId, 128);
  const boundUsername = requiredText(input.boundUsername, 64);
  const boundDeviceId = requiredText(input.boundDeviceId, 256);

  if (!PREFIX_PATTERN.test(sellerPrefix)) throw new Error("Seller prefix tidak valid.");
  if (!packageId) throw new Error("Paket voucher wajib dipilih.");
  if (!USERNAME_PATTERN.test(boundUsername)) throw new Error("Username tidak valid.");
  if (!boundDeviceId || boundDeviceId.length < 8) throw new Error("Device ID tidak valid.");

  const pkg = await db.prepare(
    `SELECT duration_days, token_quota
       FROM voucher_packages
      WHERE id = ? AND seller_prefix = ? AND active = 1`
  ).bind(packageId, sellerPrefix).first<{duration_days:number;token_quota:number}>();

  if (!pkg) throw new Error("Paket tidak aktif atau bukan milik seller ini.");
  if (!Number.isInteger(pkg.duration_days) || pkg.duration_days < 1 || pkg.duration_days > 3650 ||
      !Number.isInteger(pkg.token_quota) || pkg.token_quota < 1 || pkg.token_quota > 1000000) {
    throw new Error("Konfigurasi paket tidak valid.");
  }

  // Package values are authoritative; client-supplied duration/quota are ignored.
  const durationDays = pkg.duration_days;
  const tokenQuota = pkg.token_quota;
  const now = Date.now();
  const expiresAt = now + durationDays * DAY_MS;
  const code = `${sellerPrefix}-${randomCodePart(4)}-${randomCodePart(4)}`;

  const inserted = await db.prepare(
    `INSERT INTO vouchers (
      code, seller_prefix, package_id, bound_username, bound_device_id,
      duration_days, token_quota, status, created_at, expires_at
    ) VALUES (?, ?, ?, ?, ?, ?, ?, 'UNUSED', ?, ?)`
  ).bind(code, sellerPrefix, packageId, boundUsername, boundDeviceId,
    durationDays, tokenQuota, now, expiresAt).run();

  if (!inserted.success || inserted.meta.changes !== 1) {
    throw new Error("Voucher gagal dibuat.");
  }

  return { code, sellerPrefix, boundUsername, boundDeviceId, durationDays,
    tokenQuota, status: "UNUSED", createdAt: now, expiresAt };
}

export async function redeemBoundVoucher(
  db: D1Database,
  code: string,
  username: string,
  deviceId: string,
  currentExpiresAtMs: number
) {
  const normalizedCode = requiredText(code, 64).toUpperCase();
  const normalizedUsername = requiredText(username, 64);
  const normalizedDeviceId = requiredText(deviceId, 256);
  if (!normalizedCode || !normalizedUsername || !normalizedDeviceId) {
    return { ok: false, error: "Kode voucher, username, dan device ID wajib diisi." };
  }

  // Read receipt first: retries must return the exact expiry originally granted.
  const receipt = await db.prepare(
    `SELECT code, seller_prefix, bound_username, bound_device_id,
            duration_days, token_quota, redeemed_at, expires_at
       FROM vouchers WHERE code = ? AND status = 'USED'`
  ).bind(normalizedCode).first<any>();

  if (receipt) {
    if (receipt.bound_device_id !== normalizedDeviceId ||
        receipt.bound_username.toLowerCase() !== normalizedUsername.toLowerCase()) {
      return { ok: false, error: "Voucher sudah digunakan oleh pemilik/perangkat lain." };
    }
    return {
      ok: true, code: normalizedCode, sellerPrefix: receipt.seller_prefix,
      durationDaysAdded: receipt.duration_days, tokenQuotaAdded: receipt.token_quota,
      redeemedAt: receipt.redeemed_at, newExpiresAt: receipt.expires_at, replay: true
    };
  }

  const row = await db.prepare(
    `SELECT * FROM vouchers WHERE code = ?`
  ).bind(normalizedCode).first<any>();

  if (!row) return { ok: false, error: "Voucher tidak ditemukan." };
  if (row.status !== "UNUSED") return { ok: false, error: "Voucher sudah pernah digunakan atau tidak aktif." };
  if (row.bound_device_id !== normalizedDeviceId) {
    return { ok: false, error: "Voucher ini terkunci untuk device_id lain." };
  }
  if (row.bound_username.toLowerCase() !== normalizedUsername.toLowerCase()) {
    return { ok: false, error: "Username tidak sesuai dengan pemilik voucher." };
  }

  const now = Date.now();
  // Voucher lifetime starts at creation, not at first redemption.
  if (!Number.isFinite(row.expires_at) || row.expires_at <= now) {
    await db.prepare(
      `UPDATE vouchers SET status = 'EXPIRED' WHERE code = ? AND status = 'UNUSED'`
    ).bind(normalizedCode).run();
    return { ok: false, error: "Masa berlaku voucher telah berakhir." };
  }

  const currentExpiry = Number.isFinite(currentExpiresAtMs) ? currentExpiresAtMs : 0;
  const baseExpiry = currentExpiry > now ? currentExpiry : now;
  const newExpiresAt = baseExpiry + row.duration_days * DAY_MS;

  const claimed = await db.prepare(
    `UPDATE vouchers SET status = 'USED', redeemed_at = ?
      WHERE code = ? AND status = 'UNUSED' AND expires_at > ?`
  ).bind(now, normalizedCode, now).run();

  if (!claimed.success || claimed.meta.changes !== 1) {
    // Another request may have won the atomic claim; replay through receipt.
    const replay = await db.prepare(
      `SELECT * FROM vouchers WHERE code = ? AND status = 'USED'`
    ).bind(normalizedCode).first<any>();
    if (!replay || replay.bound_device_id !== normalizedDeviceId ||
        replay.bound_username.toLowerCase() !== normalizedUsername.toLowerCase()) {
      return { ok: false, error: "Voucher sudah digunakan atau kedaluwarsa." };
    }
    return {
      ok: true, code: normalizedCode, sellerPrefix: replay.seller_prefix,
      durationDaysAdded: replay.duration_days, tokenQuotaAdded: replay.token_quota,
      redeemedAt: replay.redeemed_at, newExpiresAt: replay.expires_at, replay: true
    };
  }

  // Persist the granted expiry in the receipt for deterministic retries.
  const saved = await db.prepare(
    `UPDATE vouchers SET expires_at = ? WHERE code = ? AND status = 'USED'`
  ).bind(newExpiresAt, normalizedCode).run();

  if (!saved.success || saved.meta.changes !== 1) {
    return { ok: false, error: "Voucher berhasil diklaim tetapi receipt gagal disimpan; perlu rekonsiliasi." };
  }

  return {
    ok: true, code: normalizedCode, sellerPrefix: row.seller_prefix,
    durationDaysAdded: row.duration_days, tokenQuotaAdded: row.token_quota,
    redeemedAt: now, newExpiresAt, replay: false
  };
}
