import test from "node:test";
import assert from "node:assert/strict";
import { authorizeAdminRequest, createAdminSession, sha256Hex } from "../src/admin-session";
import type { Env } from "../src/voucher";

function fakeEnv(rows: Map<string, any>): Env {
  const db = {
    prepare(sql: string) {
      return {
        bind(...values: any[]) {
          return {
            async run() {
              if (sql.includes("INSERT INTO admin_sessions")) {
                rows.set(values[0], { seller_id: values[1], seller_prefix: values[2],
                  created_at: values[3], expires_at: values[4], revoked_at: null });
                return { success: true, meta: { changes: 1 } };
              }
              return { success: true, meta: { changes: 1 } };
            },
            async first() { return rows.get(values[0]) ?? null; }
          };
        }
      };
    }
  };
  return { DB: db as any, HMAC_MASTER_SECRET: "test-secret" };
}

test("admin voucher authorization rejects missing token with 401", async () => {
  const env = fakeEnv(new Map());
  const result = await authorizeAdminRequest(new Request("https://worker.test/admin/vouchers/generate", {
    method: "POST"
  }), env, "ABCD");
  assert.equal(result.status, 401);
});

test("admin voucher authorization rejects a mismatched seller prefix with 403", async () => {
  const rows = new Map<string, any>();
  const env = fakeEnv(rows);
  const created = await createAdminSession(env, "seller-1", "ABCD", 1_700_000_000_000);
  const result = await authorizeAdminRequest(new Request("https://worker.test/admin/vouchers/generate", {
    method: "POST", headers: { Authorization: "Bearer " + created.sessionToken }
  }), env, "WXYZ", 1_700_000_000_001);
  assert.equal(result.status, 403);
});

test("admin voucher authorization accepts a valid session and matching seller prefix", async () => {
  const rows = new Map<string, any>();
  const env = fakeEnv(rows);
  const created = await createAdminSession(env, "seller-1", "ABCD", 1_700_000_000_000);
  assert.equal(await sha256Hex(created.sessionToken).then(hash => rows.has(hash)), true);
  const result = await authorizeAdminRequest(new Request("https://worker.test/admin/vouchers/generate", {
    method: "POST", headers: { Authorization: "Bearer " + created.sessionToken }
  }), env, "abcd", 1_700_000_000_001);
  assert.equal(result.status, 200);
  assert.equal(result.session?.sellerId, "seller-1");
});
