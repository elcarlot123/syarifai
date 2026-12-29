const PREFIX_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

function timingSafeEqual(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

function bytesToHex(bytes: ArrayBuffer): string {
  return [...new Uint8Array(bytes)]
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

/**
 * Verifikasi HMAC SHA-256 mencocokkan payload `challenge:nonce`
 * TANPA mengikat device_id.
 */
export async function verifyChallengeNonceHmac(
  secret: string,
  challenge: string,
  nonce: string,
  providedSignatureHex: string
): Promise<boolean> {
  if (!secret || !challenge || !nonce || !providedSignatureHex) return false;

  const encoder = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    encoder.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );

  const payload = `${challenge}:${nonce}`;
  const signatureBuffer = await crypto.subtle.sign("HMAC", key, encoder.encode(payload));
  const expectedHex = bytesToHex(signatureBuffer).toLowerCase();
  const providedNormalized = providedSignatureHex.trim().toLowerCase();

  return timingSafeEqual(expectedHex, providedNormalized);
}

/**
 * Generate prefix unik 4 karakter penjual saat verifikasi admin HMAC berhasil.
 */
export function generateSellerPrefix4(): string {
  const random = new Uint8Array(4);
  crypto.getRandomValues(random);
  let result = "";
  for (let i = 0; i < 4; i++) {
    result += PREFIX_ALPHABET[random[i] % PREFIX_ALPHABET.length];
  }
  return result;
}