package com.syarifai.app.t3_feature.settings

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/**
 * Local password is intentionally not used: an APK-embedded password is extractable.
 * This gate routes the administrator to server-backed HMAC verification in Settings.
 */
@Composable
fun AdminUnlockGate(
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verifikasi Admin") },
        text = {
            Text("Akses admin harus diverifikasi melalui challenge HMAC server. Lanjutkan ke halaman verifikasi.")
        },
        confirmButton = {
            Button(onClick = onUnlocked) { Text("Lanjutkan ke HMAC") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
