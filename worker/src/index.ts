import { generateSellerPrefix4, verifyChallengeNonceHmac } from "./hmac";
import { createBoundVoucher, Env, redeemBoundVoucher } from "./voucher";

function json(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "access-control-allow-origin": "*",
      "access-control-allow-methods": "GET,POST,OPTIONS",
      "access-control-allow-headers": "content-type,authorization",
    },
  });
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === "OPTIONS") return json({ ok: true });

    const url = new URL(request.url);
    const path = url.pathname;

    try {
      // 1. Health check
      if (path === "/health" && request.method === "GET") {
        return json({ ok: true, service: "syarif-ai-provisioning" });
      }

      // 2. Verifikasi Admin HMAC (challenge:nonce tanpa ikat device_id) -> terbitkan prefix 4 karakter penjual
      if (path === "/admin/verify-hmac" && request.method === "POST") {
        const body = await request.json<any>();
        const { challenge, nonce, signature, adminLabel } = body;

        const valid = await verifyChallengeNonceHmac(
          env.HMAC_MASTER_SECRET,
          challenge,
          nonce,
          signature
        );

        if (!valid) {
          return json({ ok: false, error: "Signature HMAC challenge:nonce tidak valid." }, 401);
        }

        const existingNonce = await env.DB
          .prepare(`SELECT nonce FROM hmac_challenges WHERE nonce = ?`)
          .bind(nonce)
          .first();

        if (existingNonce) {
          return json({ ok: false, error: "Nonce sudah pernah digunakan (replay rejected)." }, 409);
        }

        const now = Date.now();
        await env.DB
          .prepare(`INSERT INTO hmac_challenges (nonce, challenge, used_at) VALUES (?, ?, ?)`)
          .bind(nonce, challenge, now)
          .run();

        // Generate prefix unik 4 karakter penjual
        let prefix = generateSellerPrefix4();
        for (let i = 0; i < 8; i++) {
          const exists = await env.DB
            .prepare(`SELECT seller_prefix FROM sellers WHERE seller_prefix = ?`)
            .bind(prefix)
            .first();
          if (!exists) break;
          prefix = generateSellerPrefix4();
        }

        const sellerId = crypto.randomUUID();
        await env.DB
          .prepare(
            `INSERT INTO sellers (id, admin_label, seller_prefix, hmac_verified_at, created_at)
             VALUES (?, ?, ?, ?, ?)`
          )
          .bind(sellerId, adminLabel || "Admin", prefix, now, now)
          .run();

        return json({
          ok: true,
          sellerId,
          sellerPrefix: prefix,
          canManagePackages: true,
          canManageTokens: true,
          verifiedAt: now,
        });
      }

      // 3. List paket voucher aktif
      if (path === "/packages" && request.method === "GET") {
        const rows = await env.DB
          .prepare(`SELECT * FROM voucher_packages WHERE active = 1 ORDER BY price_idr ASC`)
          .all();
        return json({ ok: true, packages: rows.results || [] });
      }

      // 4. Generate voucher terkunci username + device_id
      if (path === "/admin/vouchers/generate" && request.method === "POST") {
        const body = await request.json<any>();
        const voucher = await createBoundVoucher(env.DB, {
          sellerPrefix: body.sellerPrefix,
          packageId: body.packageId,
          boundUsername: body.boundUsername,
          boundDeviceId: body.boundDeviceId,
          durationDays: Number(body.durationDays),
          tokenQuota: Number(body.tokenQuota),
        });
        return json({ ok: true, voucher });
      }

      // 5. Aktivasi / redeem voucher user
      if (path === "/vouchers/redeem" && request.method === "POST") {
        const body = await request.json<any>();
        const result = await redeemBoundVoucher(
          env.DB,
          body.code,
          body.username,
          body.deviceId,
          Number(body.currentExpiresAtMs || 0)
        );
        return json(result, result.ok ? 200 : 400);
      }

      return json({ ok: false, error: "Endpoint tidak ditemukan." }, 404);
    } catch (err: any) {
      return json({ ok: false, error: err?.message || "Internal server error" }, 500);
    }
  },
};