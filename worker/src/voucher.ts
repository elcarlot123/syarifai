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

function randomCodePart(length: number): string {
  const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  const bytes = new Uint8Array(length);
  crypto.getRandomValues(bytes);
  let out = "";
  for (let i = 0; i < length; i++) {
    out += chars[bytes[i] % chars.length];
  }
  return out;
}

export async function createBoundVoucher(
  db: D1Database,
  input: GenerateVoucherInput
) {
  const now = Date.now();
  const code = `${input.sellerPrefix.toUpperCase()}-${randomCodePart(4)}-${randomCodePart(4)}`;

  await db
    .prepare(
      `INSERT INTO vouchers (
        code, seller_prefix, package_id, bound_username, bound_device_id,
        duration_days, token_quota, status, created_at
      ) VALUES (?, ?, ?, ?, ?, ?, ?, 'UNUSED', ?)`
    )
    .bind(
      code,
      input.sellerPrefix.toUpperCase(),
      input.packageId,
      input.boundUsername.trim(),
      input.boundDeviceId.trim(),
      input.durationDays,
      input.tokenQuota,
      now
    )
    .run();

  return {
    code,
    sellerPrefix: input.sellerPrefix.toUpperCase(),
    boundUsername: input.boundUsername.trim(),
    boundDeviceId: input.boundDeviceId.trim(),
    durationDays: input.durationDays,
    tokenQuota: input.tokenQuota,
    status: "UNUSED",
    createdAt: now,
  };
}

export async function redeemBoundVoucher(
  db: D1Database,
  code: string,
  username: string,
  deviceId: string,
  currentExpiresAtMs: number
) {
  const normalizedCode = code.trim().toUpperCase();
  const row = await db
    .prepare(`SELECT * FROM vouchers WHERE code = ?`)
    .bind(normalizedCode)
    .first<any>();

  if (!row) {
    return { ok: false, error: "Voucher tidak ditemukan." };
  }
  if (row.status !== "UNUSED") {
    return { ok: false, error: "Voucher sudah pernah digunakan atau tidak aktif." };
  }
  if (row.bound_device_id !== deviceId.trim()) {
    return { ok: false, error: "Voucher ini terkunci untuk device_id lain." };
  }
  if (row.bound_username.toLowerCase() !== username.trim().toLowerCase()) {
    return { ok: false, error: "Username tidak sesuai dengan pemilik voucher." };
  }

  const now = Date.now();
  const baseExpiry = currentExpiresAtMs > now ? currentExpiresAtMs : now;
  const newExpiresAt = baseExpiry + row.duration_days * 24 * 60 * 60 * 1000;

  await db
    .prepare(
      `UPDATE vouchers SET status = 'USED', redeemed_at = ?, expires_at = ? WHERE code = ? AND status = 'UNUSED'`
    )
    .bind(now, newExpiresAt, normalizedCode)
    .run();

  return {
    ok: true,
    code: normalizedCode,
    sellerPrefix: row.seller_prefix,
    durationDaysAdded: row.duration_days,
    tokenQuotaAdded: row.token_quota,
    redeemedAt: now,
    newExpiresAt,
  };
}