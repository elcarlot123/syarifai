package com.syarifai.app.t3_feature.drawer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.syarifai.app.t3_feature.settings.StealthAdminTrigger
import com.syarifai.app.t4_domain.model.ChatSession

@Composable
fun DrawerContent(
    sessions: List<ChatSession>,
    activationStatus: String,
    onNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onOpenPackages: () -> Unit,
    onActivateVoucher: (String, String) -> Unit,
    onStealthAdminTriggered: () -> Unit
) {
    val pinned = sessions.filter { it.isPinned && !it.isArchived }
    val regular = sessions.filter { !it.isPinned && !it.isArchived }

    ModalDrawerSheet(modifier = Modifier.width(310.dp)) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Syarif Ai", style = MaterialTheme.typography.headlineSmall)
            Button(onClick = onNewChat, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("  Chat Baru")
            }
            OutlinedButton(onClick = onOpenPackages, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.ConfirmationNumber, contentDescription = null)
                Text("  Paket Voucher")
            }
            HorizontalDivider()

            LazyColumn(modifier = Modifier.weight(1f)) {
                if (pinned.isNotEmpty()) {
                    item {
                        Text(
                            "Disematkan",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    items(pinned, key = { it.id }) { s ->
                        NavigationDrawerItem(
                            label = { Text(s.title, maxLines = 1) },
                            icon = { Icon(Icons.Default.PushPin, contentDescription = null) },
                            selected = false,
                            onClick = { onSelectSession(s.id) }
                        )
                    }
                }
                item {
                    Text(
                        "Riwayat",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                items(regular, key = { it.id }) { s ->
                    NavigationDrawerItem(
                        label = { Text(s.title, maxLines = 1) },
                        selected = false,
                        onClick = { onSelectSession(s.id) }
                    )
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                StealthAdminTrigger(onTriggered = onStealthAdminTriggered)
                Spacer(Modifier.width(4.dp))
                ActivationSection(
                    statusMessage = activationStatus,
                    onActivate = onActivateVoucher,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}