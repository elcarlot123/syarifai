package com.syarifai.app.t3_feature.drawer

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.syarifai.app.t4_domain.model.VoucherPackage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoucherSheet(
    packages: List<VoucherPackage>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Paket Voucher Manual", style = MaterialTheme.typography.titleLarge)
            if (packages.isEmpty()) {
                Text(
                    "Belum ada paket tersedia. Hubungi penjual untuk aktivasi manual.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                packages.forEach { pkg ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(pkg.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${pkg.durationDays} hari • ${pkg.tokenQuota} token • Rp${pkg.priceIdr}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Icon(Icons.Default.QrCode2, contentDescription = "QRIS")
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "QRIS: ${pkg.qrisPayload.take(40)}...",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = {
                                val waUrl = "https://wa.me/${pkg.sellerWhatsapp}?text=Halo%20Admin,%20saya%20ingin%20beli%20${Uri.encode(pkg.name)}"
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.SupportAgent, contentDescription = null)
                            Text("  Hubungi WA Penjual")
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}