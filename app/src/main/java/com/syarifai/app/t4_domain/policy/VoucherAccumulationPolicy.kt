package com.syarifai.app.t4_domain.policy

import com.syarifai.app.t4_domain.model.ActiveEntitlement
import com.syarifai.app.t4_domain.model.VoucherRecord
import com.syarifai.app.t4_domain.model.VoucherStatus

sealed interface VoucherRedeemResult {
    data class Success(val updatedEntitlement: ActiveEntitlement) : VoucherRedeemResult
    data class Rejected(val reason: String) : VoucherRedeemResult
}

/**
 * Policy domain murni:
 * 1. Voucher belum pernah dipakai.
 * 2. 1 voucher = 1 device_id.
 * 3. Username harus cocok.
 * 4. Akumulasi masa aktif & kuota token saat voucher berbeda yang valid diinput.
 */
object VoucherAccumulationPolicy {

    private const val MS_PER_DAY = 24L * 60L * 60L * 1000L

    fun applyVoucher(
        current: ActiveEntitlement,
        voucher: VoucherRecord,
        inputUsername: String,
        currentDeviceId: String,
        nowMs: Long = System.currentTimeMillis()
    ): VoucherRedeemResult {
        val normalizedCode = voucher.code.trim().uppercase()

        if (voucher.status != VoucherStatus.UNUSED) {
            return VoucherRedeemResult.Rejected("Voucher sudah pernah dipakai atau tidak aktif.")
        }

        if (current.redeemedVoucherCodes.contains(normalizedCode)) {
            return VoucherRedeemResult.Rejected("Voucher ini sudah pernah diaktifkan di perangkat ini.")
        }

        if (voucher.boundDeviceId.trim() != currentDeviceId.trim()) {
            return VoucherRedeemResult.Rejected("Voucher terkunci untuk device_id lain (1 voucher = 1 perangkat).")
        }

        if (!voucher.boundUsername.trim().equals(inputUsername.trim(), ignoreCase = true)) {
            return VoucherRedeemResult.Rejected("Username tidak cocok dengan pemilik voucher.")
        }

        val baseExpiry = if (current.expiresAtMs > nowMs && !current.isRevoked) {
            current.expiresAtMs
        } else {
            nowMs
        }

        val accumulatedExpiry = baseExpiry + (voucher.durationDays * MS_PER_DAY)
        val accumulatedTokens = if (current.isActive(nowMs)) {
            current.remainingTokens + voucher.tokenQuota
        } else {
            voucher.tokenQuota
        }

        return VoucherRedeemResult.Success(
            updatedEntitlement = current.copy(
                username = inputUsername.trim(),
                deviceId = currentDeviceId.trim(),
                sellerPrefix = voucher.sellerPrefix,
                expiresAtMs = accumulatedExpiry,
                remainingTokens = accumulatedTokens,
                redeemedVoucherCodes = current.redeemedVoucherCodes + normalizedCode,
                isRevoked = false
            )
        )
    }
}