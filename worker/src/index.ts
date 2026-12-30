import { generateSellerPrefix4, verifyChallengeNonceHmac } from "./hmac";
import { authorizeAdminRequest, createAdminSession, requireAdminSession, revokeAdminSession } from "./admin-session";
import { createBoundVoucher, Env, redeemBoundVoucher } from "./voucher";

function json(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
      "access-control-allow-origin": "*",
      "access-control-allow-methods": "GET,POST,OPTIONS",
      "access-control-allow-headers": "content-type,authorization,x-hmac-timestamp",
    },
  });
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === "OPTIONS") return json({ ok: true });
    const url = new URL(request.url);
    const path = url.pathname;

    try {
      if (path === "/health" && request.method === "GET") {
        return json({ ok: true, service: "syarif-ai-provisioning" });
      }

      if (path === "/admin/verify-hmac" && request.method === "POST") {
        const body = await request.json<any>();
        const { challenge, nonce, signature, adminLabel } = body;
        const timestamp = request.headers.get("X-HMAC-Timestamp") || "";
        const valid = await verifyChallengeNonceHmac(
          env.HMAC_MASTER_SECRET, challenge, nonce, signature, timestamp
        );
        if (!valid) return json({
          ok: false,
          error: "Signature HMAC challenge:nonce tidak valid atau timestamp kedaluwarsa."
        }, 401);

        const now = Date.now();
        const nonceKey = String(nonce).trim();
        const reservation = await env.DB.prepare(
          `INSERT OR IGNORE INTO hmac_challenges (nonce, challenge, used_at)
           VALUES (?, ?, ?)`
        ).bind(nonceKey, String(challenge).trim(), now).run();
        if (!reservation.success) return json({
          ok: false, error: "Database verifikasi HMAC tidak tersedia."
        }, 503);
        if (reservation.meta.changes !== 1) return json({
          ok: false, error: "Nonce sudah pernah digunakan (replay rejected)."
        }, 409);

        let prefix = generateSellerPrefix4();
        let uniquePrefixFound = false;
        for (let i = 0; i < 8; i++) {
          const exists = await env.DB.prepare(
            "SELECT seller_prefix FROM sellers WHERE seller_prefix = ?"
          ).bind(prefix).first();
          if (!exists) { uniquePrefixFound = true; break; }
          prefix = generateSellerPrefix4();
        }
        if (!uniquePrefixFound) return json({
          ok: false, error: "Tidak dapat menghasilkan seller prefix unik."
        }, 503);

        const sellerId = crypto.randomUUID();
        const sellerInsert = await env.DB.prepare(
          `INSERT INTO sellers
            (id, admin_label, seller_prefix, hmac_verified_at, created_at)
           VALUES (?, ?, ?, ?, ?)`
        ).bind(
          sellerId,
          typeof adminLabel === "string" && adminLabel.trim() ? adminLabel.trim().slice(0, 80) : "Admin",
          prefix, now, now
        ).run();
        if (!sellerInsert.success || sellerInsert.meta.changes !== 1) {
          return json({ ok: false, error: "Pembuatan identitas admin gagal." }, 503);
        }

        const session = await createAdminSession(env, sellerId, prefix, now);
        return json({
          ok: true, sellerId, sellerPrefix: prefix,
          canManagePackages: true, canManageTokens: true,
          verifiedAt: now, sessionToken: session.sessionToken, expiresAt: session.expiresAt
        });
      }

      if (path === "/admin/logout" && request.method === "POST") {
        const session = await requireAdminSession(request, env);
        if (!session) return json({ ok: false, error: "Sesi admin tidak valid atau kedaluwarsa." }, 401);
        const revoked = await revokeAdminSession(request, env);
        return revoked
          ? json({ ok: true, revoked: true })
          : json({ ok: false, error: "Sesi admin gagal dicabut." }, 503);
      }

      // Every other /admin/* endpoint is authenticated before its handler.
      let adminSession: Awaited<ReturnType<typeof requireAdminSession>> = null;
      if (path.startsWith("/admin/")) {
        adminSession = await requireAdminSession(request, env);
        if (!adminSession) return json({
          ok: false, error: "Sesi admin tidak valid, dicabut, atau kedaluwarsa. Silakan verifikasi HMAC kembali."
        }, 401);
      }

      if (path === "/packages" && request.method === "GET") {
        const rows = await env.DB.prepare(
          `SELECT * FROM voucher_packages WHERE active = 1 ORDER BY price_idr ASC`
        ).all();
        return json({ ok: true, packages: rows.results || [] });
      }

      if (path === "/admin/vouchers/generate" && request.method === "POST") {
        const body = await request.json<any>();
        const authorization = await authorizeAdminRequest(request, env, body.sellerPrefix);
        if (authorization.status !== 200 || !authorization.session) {
          return json({ ok: false, error: authorization.status === 401
            ? "Sesi admin tidak valid atau kedaluwarsa."
            : "Seller prefix tidak cocok dengan sesi admin." }, authorization.status);
        }
        const voucher = await createBoundVoucher(env.DB, {
          sellerPrefix: authorization.session.sellerPrefix,
          packageId: body.packageId,
          boundUsername: body.boundUsername,
          boundDeviceId: body.boundDeviceId,
          durationDays: Number(body.durationDays),
          tokenQuota: Number(body.tokenQuota),
        });
        return json({ ok: true, voucher });
      }

      if (path === "/vouchers/redeem" && request.method === "POST") {
        const body = await request.json<any>();
        const result = await redeemBoundVoucher(
          env.DB, body.code, body.username, body.deviceId, Number(body.currentExpiresAtMs || 0)
        );
        return json(result, result.ok ? 200 : 400);
      }

      return json({ ok: false, error: "Endpoint tidak ditemukan." }, 404);
    } catch (err: any) {
      console.error("Worker request failed:", err?.message || "Unknown error");
      return json({ ok: false, error: "Internal server error." }, 500);
    }
  },
};
