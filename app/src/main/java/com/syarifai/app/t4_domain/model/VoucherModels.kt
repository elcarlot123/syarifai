package com.syarifai.app.t4_domain.model

import kotlinx.serialization.Serializable

enum class VoucherStatus {
    UNUSED,
    USED,
    REVOKED,
    EXPIRED
}

@Serializable
data class VoucherPackage(
    val id: String,
    val sellerPrefix: String,
    val name: String,
    val durationDays: Int,
    val tokenQuota: Int,
    val priceIdr: Long,
    val qrisPayload: String,
    val sellerWhatsapp: String
)

@Serializable
data class VoucherRecord(
    val code: String,
    val sellerPrefix: String,
    val boundUsername: String,
    val boundDeviceId: String,
    val durationDays: Int,
    val tokenQuota: Int,
    val status: VoucherStatus = VoucherStatus.UNUSED,
    val redeemedAtMs: Long? = null
)

@Serializable
data class ActiveEntitlement(
    val username: String = "",
    val deviceId: String = "",
    val sellerPrefix: String = "",
    val expiresAtMs: Long = 0L,
    val remainingTokens: Int = 0,
    val redeemedVoucherCodes: Set<String> = emptySet(),
    val isRevoked: Boolean = false
) {
    fun isActive(nowMs: Long = System.currentTimeMillis()): Boolean {
        return !isRevoked && expiresAtMs > nowMs && remainingTokens > 0
    }
}