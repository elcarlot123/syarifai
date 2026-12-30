import type { Env } from "./voucher";

const SESSION_TTL_MS = 30 * 24 * 60 * 60 * 1000;

export interface AdminSession {
  sellerId: string;
  sellerPrefix: string;
  expiresAt: number;
}

function toHex(bytes: Uint8Array): string {
  return Array.from(bytes, (value) => value.toString(16).padStart(2, "0")).join("");
}

export async function sha256Hex(value: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return toHex(new Uint8Array(digest));
}

export function createSessionToken(): string {
  const bytes = new Uint8Array(32);
  crypto.getRandomValues(bytes);
  return toHex(bytes);
}

export async function createAdminSession(
  env: Env,
  sellerId: string,
  sellerPrefix: string,
  now = Date.now()
): Promise<{ sessionToken: string; expiresAt: number }> {
  const sessionToken = createSessionToken();
  const expiresAt = now + SESSION_TTL_MS;
  const tokenHash = await sha256Hex(sessionToken);
  const result = await env.DB.prepare(
    `INSERT INTO admin_sessions
      (token_hash, seller_id, seller_prefix, created_at, expires_at, revoked_at)
     VALUES (?, ?, ?, ?, ?, NULL)`
  ).bind(tokenHash, sellerId, sellerPrefix, now, expiresAt).run();
  if (!result.success || result.meta.changes !== 1) {
    throw new Error("Admin session could not be persisted.");
  }
  return { sessionToken, expiresAt };
}

export async function requireAdminSession(
  request: Request,
  env: Env,
  now = Date.now()
): Promise<AdminSession | null> {
  const authorization = request.headers.get("Authorization") || "";
  const match = /^Bearer ([a-fA-F0-9]{64})$/.exec(authorization);
  if (!match) return null;

  const tokenHash = await sha256Hex(match[1]);
  const row = await env.DB.prepare(
    `SELECT seller_id, seller_prefix, expires_at, revoked_at
       FROM admin_sessions WHERE token_hash = ? LIMIT 1`
  ).bind(tokenHash).first<{
    seller_id: string;
    seller_prefix: string;
    expires_at: number;
    revoked_at: number | null;
  }>();

  if (!row || row.revoked_at !== null || row.expires_at <= now) return null;
  return {
    sellerId: row.seller_id,
    sellerPrefix: row.seller_prefix,
    expiresAt: row.expires_at
  };
}

export async function revokeAdminSession(
  request: Request,
  env: Env,
  now = Date.now()
): Promise<boolean> {
  const authorization = request.headers.get("Authorization") || "";
  const match = /^Bearer ([a-fA-F0-9]{64})$/.exec(authorization);
  if (!match) return false;
  const tokenHash = await sha256Hex(match[1]);
  const result = await env.DB.prepare(
    `UPDATE admin_sessions SET revoked_at = ?
      WHERE token_hash = ? AND revoked_at IS NULL`
  ).bind(now, tokenHash).run();
  return result.success && result.meta.changes === 1;
}

export function sellerPrefixMatches(
  requestedPrefix: unknown,
  session: AdminSession
): boolean {
  return typeof requestedPrefix === "string" &&
    requestedPrefix.trim().toUpperCase() === session.sellerPrefix.toUpperCase();
}

export async function authorizeAdminRequest(
  request: Request,
  env: Env,
  requestedPrefix?: unknown,
  now = Date.now()
): Promise<{ status: 200 | 401 | 403; session: AdminSession | null }> {
  const session = await requireAdminSession(request, env, now);
  if (!session) return { status: 401, session: null };
  if (requestedPrefix !== undefined && !sellerPrefixMatches(requestedPrefix, session)) {
    return { status: 403, session: null };
  }
  return { status: 200, session };
}
