package com.syarifai.app.t3_feature.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.syarifai.app.t4_domain.model.ChatAttachment

@Composable
fun AttachmentBar(
    attachments: List<ChatAttachment>,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (attachments.isEmpty()) return

    LazyRow(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(attachments, key = { it.id }) { attachment ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (attachment.mimeType.startsWith("image/")) {
                    AsyncImage(
                        model = attachment.uriString,
                        contentDescription = "Preview ${attachment.name}",
                        modifier = Modifier.size(88.dp)
                    )
                } else {
                    AssistChip(
                        onClick = {},
                        label = { Text(attachment.name.take(22)) },
                        leadingIcon = {
                            Icon(Icons.Default.AttachFile, contentDescription = null)
                        }
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(attachment.name.take(18), maxLines = 1)
                    IconButton(onClick = { onRemove(attachment.id) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Hapus lampiran")
                    }
                }
            }
        }
    }
}
