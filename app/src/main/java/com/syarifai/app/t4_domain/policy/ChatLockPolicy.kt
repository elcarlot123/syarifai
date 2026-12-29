package com.syarifai.app.t4_domain.policy

import com.syarifai.app.t4_domain.model.ActiveEntitlement

sealed interface ChatLockState {
    data object Unlocked : ChatLockState
    data class Locked(val reason: String) : ChatLockState
}

/**
 * Policy domain untuk mengunci tombol/input chat sebelum voucher aktif, hangus, atau expired.
 */
object ChatLockPolicy {
    fun evaluate(
        entitlement: ActiveEntitlement,
        nowMs: Long = System.currentTimeMillis()
    ): ChatLockState {
        return when {
            entitlement.redeemedVoucherCodes.isEmpty() && entitlement.expiresAtMs == 0L ->
                ChatLockState.Locked("Belum ada voucher aktif. Silakan aktivasi voucher di menu samping.")
            entitlement.isRevoked ->
                ChatLockState.Locked("Voucher Anda telah hangus / dicabut oleh admin.")
            entitlement.expiresAtMs <= nowMs ->
                ChatLockState.Locked("Masa aktif voucher telah berakhir. Masukkan voucher baru untuk melanjutkan.")
            entitlement.remainingTokens <= 0 ->
                ChatLockState.Locked("Kuota token telah habis. Tambahkan voucher baru untuk melanjutkan.")
            else -> ChatLockState.Unlocked
        }
    }
}