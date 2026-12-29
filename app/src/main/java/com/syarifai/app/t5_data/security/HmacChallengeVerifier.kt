package com.syarifai.app.t5_data.security

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Helper HMAC SHA-256 untuk payload `challenge:nonce` tanpa mengikat device_id.
 */
object HmacChallengeVerifier {

    private const val ALGORITHM = "HmacSHA256"

    fun computeSignatureHex(secret: String, challenge: String, nonce: String): String {
        val payload = "${challenge.trim()}:${nonce.trim()}"
        val mac = Mac.getInstance(ALGORITHM)
        val keySpec = SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), ALGORITHM)
        mac.init(keySpec)
        val raw = mac.doFinal(payload.toByteArray(StandardCharsets.UTF_8))
        return raw.joinToString("") { "%02x".format(it) }
    }

    fun verifySignatureHex(
        secret: String,
        challenge: String,
        nonce: String,
        providedHex: String
    ): Boolean {
        if (secret.isBlank() || challenge.isBlank() || nonce.isBlank() || providedHex.isBlank()) {
            return false
        }
        val expected = computeSignatureHex(secret, challenge, nonce)
            .toByteArray(StandardCharsets.UTF_8)
        val provided = providedHex.trim().lowercase()
            .toByteArray(StandardCharsets.UTF_8)
        return MessageDigest.isEqual(expected, provided)
    }
}