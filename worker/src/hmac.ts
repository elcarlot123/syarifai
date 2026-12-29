const PREFIX_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const MAX_CLOCK_SKEW_SECONDS = 300;

/**
 * Decode supported secret representations.
 *
 * 64-character hex: exactly 32 key bytes.
 * base64:<value>: decoded Base64 bytes.
 * utf8:<value>: explicit UTF-8 key bytes.
 * Otherwise: legacy UTF-8 compatibility.
 */
function decodeSecret(secret: string): Uint8Array {
  if (!secret) {
    throw new Error("HMAC_MASTER_SECRET is not configured");
  }

  if (/^[a-fA-F0-9]{64}$/.test(secret)) {
    const bytes = new Uint8Array(32);
    for (let i = 0; i < 32; i++) {
      bytes[i] = Number.parseInt(secret.slice(i * 2, i * 2 + 2), 16);
    }
    return bytes;
  }

  if (secret.startsWith("base64:")) {
    const encoded = secret.slice("base64:".length);
    if (
      encoded.length === 0 ||
      encoded.length % 4 !== 0 ||
      !/^(?:[A-Za-z0-9+/]{4})*(?:[A-Za-z0-9+/]{2}==|[A-Za-z0-9+/]{3}=)?$/.test(encoded)
    ) {
      throw new Error("HMAC_MASTER_SECRET has invalid Base64 encoding");
    }

    const binary = atob(encoded);
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i++) {
      bytes[i] = binary.charCodeAt(i);
    }
    if (bytes.length < 32) {
      throw new Error("Base64 HMAC secret must decode to at least 32 bytes");
    }
    return bytes;
  }

  const utf8Value = secret.startsWith("utf8:")
    ? secret.slice("utf8:".length)
    : secret;

  const bytes = new TextEncoder().encode(utf8Value);
  if (bytes.length === 0) {
    throw new Error("HMAC_MASTER_SECRET must not be empty");
  }
  // Unprefixed UTF-8 preserves compatibility with the original Worker.
  // Prefer a random 32-byte secret for new deployments.
  return bytes;
}

/** Convert an even-length hexadecimal string to bytes; reject malformed input. */
export function hexToBytes(hex: string): Uint8Array | null {
  if (
    typeof hex !== "string" ||
    hex.length === 0 ||
    hex.length % 2 !== 0 ||
    !/^[0-9a-fA-F]+$/.test(hex)
  ) {
    return null;
  }

  const bytes = new Uint8Array(hex.length / 2);
  for (let i = 0; i < bytes.length; i++) {
    const byte = Number.parseInt(hex.slice(i * 2, i * 2 + 2), 16);
    if (!Number.isFinite(byte)) return null;
    bytes[i] = byte;
  }
  return bytes;
}

/** Constant-work comparison for equal-length byte arrays. */
export function timingSafeEqual(a: Uint8Array, b: Uint8Array): boolean {
  if (a.length !== b.length) return false;

  let difference = 0;
  for (let i = 0; i < a.length; i++) {
    difference |= a[i] ^ b[i];
  }
  return difference === 0;
}

/**
 * Verify HMAC-SHA256 over the existing challenge:nonce payload.
 * Timestamp is checked independently and is deliberately not a device binding.
 */
export async function verifyChallengeNonceHmac(
  secret: string,
  challenge: string,
  nonce: string,
  providedSignatureHex: string,
  timestamp: string
): Promise<boolean> {
  try {
    if (
      !secret ||
      typeof challenge !== "string" ||
      typeof nonce !== "string" ||
      typeof providedSignatureHex !== "string" ||
      typeof timestamp !== "string"
    ) {
      return false;
    }

    const normalizedChallenge = challenge.trim();
    const normalizedNonce = nonce.trim();
    const normalizedSignature = providedSignatureHex.trim();

    if (
      normalizedChallenge.length === 0 ||
      normalizedChallenge.length > 256 ||
      normalizedNonce.length === 0 ||
      normalizedNonce.length > 256
    ) {
      return false;
    }

    if (!/^[0-9]{10}$/.test(timestamp)) return false;

    const timestampSeconds = Number(timestamp);
    const nowSeconds = Math.floor(Date.now() / 1000);
    if (
      !Number.isSafeInteger(timestampSeconds) ||
      Math.abs(nowSeconds - timestampSeconds) > MAX_CLOCK_SKEW_SECONDS
    ) {
      return false;
    }

    const providedBytes = hexToBytes(normalizedSignature);
    if (!providedBytes || providedBytes.length !== 32) return false;

    const key = await crypto.subtle.importKey(
      "raw",
      decodeSecret(secret),
      { name: "HMAC", hash: "SHA-256" },
      false,
      ["sign"]
    );

    // Preserve the Android client's established challenge:nonce contract.
    const payload = `${normalizedChallenge}:${normalizedNonce}`;
    const signatureBuffer = await crypto.subtle.sign(
      "HMAC",
      key,
      new TextEncoder().encode(payload)
    );

    const expectedBytes = new Uint8Array(signatureBuffer);
    return timingSafeEqual(expectedBytes, providedBytes);
  } catch (error) {
    console.error(
      "HMAC verification failed:",
      error instanceof Error ? error.message : "Unknown error"
    );
    return false;
  }
}

/** Generate a seller prefix using cryptographically secure random bytes. */
export function generateSellerPrefix4(): string {
  const random = new Uint8Array(4);
  crypto.getRandomValues(random);

  let result = "";
  for (let i = 0; i < 4; i++) {
    result += PREFIX_ALPHABET[random[i] % PREFIX_ALPHABET.length];
  }
  return result;
}
