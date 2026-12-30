package com.syarifai.app.t3_feature.chat

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.syarifai.app.t3_feature.drawer.DrawerContent
import com.syarifai.app.t3_feature.drawer.VoucherSheet
import com.syarifai.app.t3_feature.settings.AdminUnlockGate
import com.syarifai.app.t4_domain.model.ChatAttachment
import com.syarifai.app.t4_domain.policy.ChatLockState
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    onNavigateToSettings: () -> Unit,
    vm: ChatViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val listState = rememberLazyListState()

    val session by vm.currentSession.collectAsState()
    val sessions by vm.sessions.collectAsState()
    val models by vm.models.collectAsState()
    val attachments by vm.pendingAttachments.collectAsState()
    val lockState by vm.lockState.collectAsState()
    val activationStatus by vm.activationStatus.collectAsState()

    var input by remember { mutableStateOf("") }
    var showModelMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showVoucherSheet by remember { mutableStateOf(false) }
    var showAdminGate by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.addAttachment(
                ChatAttachment(
                    id = UUID.randomUUID().toString(),
                    name = uri.lastPathSegment ?: "lampiran",
                    mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream",
                    uriString = uri.toString()
                )
            )
        }
    }

    LaunchedEffect(session.messages.size) {
        if (session.messages.isNotEmpty()) {
            listState.animateScrollToItem(session.messages.lastIndex)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DrawerContent(
                sessions = sessions,
                activationStatus = activationStatus,
                onNewChat = {
                    vm.startNewChat(temporary = false)
                    scope.launch { drawerState.close() }
                },
                onSelectSession = { id ->
                    vm.openSession(id)
                    scope.launch { drawerState.close() }
                },
                onOpenPackages = { showVoucherSheet = true },
                onActivateVoucher = { u, c -> vm.activateVoucher(u, c) },
                onStealthAdminTriggered = { showAdminGate = true }
            )
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu")
                        }
                    },
                    title = {
                        Box {
                            TextButton(onClick = {
                                vm.refreshModels()
                                showModelMenu = true
                            }) {
                                Text(session.modelId)
                            }
                            DropdownMenu(
                                expanded = showModelMenu,
                                onDismissRequest = { showModelMenu = false }
                            ) {
                                models.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(m.displayName) },
                                        onClick = {
                                            vm.selectModel(m.id)
                                            showModelMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { vm.startNewChat(temporary = true) }) {
                            Icon(Icons.Default.Bolt, contentDescription = "Chat Sementara")
                        }
                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Menu lain")
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Export") },
                                    onClick = {
                                        showMoreMenu = false
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, vm.exportCurrentAsText())
                                        }
                                        context.startActivity(Intent.createChooser(share, "Export Chat"))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Arsipkan") },
                                    onClick = {
                                        showMoreMenu = false
                                        vm.toggleArchiveCurrent()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (session.isPinned) "Lepas Sematan" else "Sematkan") },
                                    onClick = {
                                        showMoreMenu = false
                                        vm.togglePinCurrent()
                                    }
                                )
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (lockState is ChatLockState.Locked) {
                    Text(
                        text = (lockState as ChatLockState.Locked).reason,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(session.messages, key = { it.id }) { msg ->
                        ChatMessageItem(
                            message = msg,
                            onShare = { text ->
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(intent, "Bagikan"))
                            },
                            onBranch = {
                                vm.startNewChat(temporary = false)
                            },
                            onRetry = vm::retryMessage
                        )
                    }
                }

                AttachmentBar(
                    attachments = attachments,
                    onRemove = vm::removeAttachment
                )

                val isUnlocked = lockState is ChatLockState.Unlocked
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { filePicker.launch(arrayOf("*/*")) },
                        enabled = isUnlocked
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = "Lampirkan file")
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = {
                            Text(if (isUnlocked) "Tulis pesan..." else "Aktifkan voucher untuk chat")
                        },
                        enabled = isUnlocked,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            val toSend = input
                            vm.sendMessage(toSend)
                            input = ""
                        },
                        enabled = isUnlocked && (input.isNotBlank() || attachments.isNotEmpty())
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim")
                    }
                }
            }
        }
    }

    if (showVoucherSheet) {
        VoucherSheet(packages = emptyList(), onDismiss = { showVoucherSheet = false })
    }

    if (showAdminGate) {
        AdminUnlockGate(
            onUnlocked = {
                showAdminGate = false
                onNavigateToSettings()
            },
            onDismiss = { showAdminGate = false }
        )
    }
}