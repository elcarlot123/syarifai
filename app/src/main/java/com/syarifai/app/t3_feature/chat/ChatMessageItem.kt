package com.syarifai.app.t3_feature.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.syarifai.app.t4_domain.model.ChatMessage
import com.syarifai.app.t4_domain.model.MessageRole
import com.syarifai.app.t4_domain.model.MessageDeliveryStatus
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatMessageItem(
    message: ChatMessage,
    onShare: (String) -> Unit,
    onBranch: (ChatMessage) -> Unit,
    onRetry: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val isUser = message.role == MessageRole.USER
    val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestampMs))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (message.attachments.isNotEmpty()) {
                    message.attachments.forEach { attachment ->
                        if (attachment.mimeType.startsWith("image/")) {
                            AsyncImage(
                                model = attachment.uriString,
                                contentDescription = "Lampiran ${attachment.name}",
                                modifier = Modifier.fillMaxWidth().height(180.dp)
                            )
                        } else {
                            Text(
                                text = "Dokumen: ${attachment.name} (${attachment.mimeType})",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                // SelectionContainer hanya membungkus isi pesan agar timestamp tidak ikut ter-copy.
                SelectionContainer {
                    MathTextView(text = message.content)
                }
                if (isUser && message.deliveryStatus == MessageDeliveryStatus.FAILED) {
                    Text(
                        text = "Gagal dikirim: ${message.deliveryError ?: "Periksa koneksi lalu coba lagi."}",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else if (isUser && message.deliveryStatus == MessageDeliveryStatus.SENDING) {
                    Text("Mengirim…", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Timestamp & aksi dipisahkan di luar SelectionContainer.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isUser && message.deliveryStatus != MessageDeliveryStatus.SENT) {
                IconButton(onClick = { onRetry(message.id) }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Retry pesan yang sama")
                }
            }
            IconButton(onClick = { clipboard.setText(AnnotatedString(message.content)) }) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Salin")
            }
            IconButton(onClick = { onShare(message.content) }) {
                Icon(Icons.Default.Share, contentDescription = "Bagikan")
            }
            IconButton(onClick = { onBranch(message) }) {
                Icon(Icons.Default.CallSplit, contentDescription = "Cabang sesi baru")
            }
        }
    }
}