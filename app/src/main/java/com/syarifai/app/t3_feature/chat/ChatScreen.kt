package com.syarifai.app.t3_feature.chat

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import android.content.pm.PackageManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.syarifai.app.t3_feature.drawer.DrawerContent
import com.syarifai.app.t3_feature.drawer.VoucherSheet
import com.syarifai.app.t3_feature.settings.AdminUnlockGate
import com.syarifai.app.t4_domain.model.ChatAttachment
import com.syarifai.app.t4_domain.policy.ChatLockState
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    sessionId: String? = null,
    isTemporary: Boolean = false,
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

    LaunchedEffect(sessionId, isTemporary) {
        when {
            !sessionId.isNullOrBlank() -> vm.openSession(sessionId)
            isTemporary -> vm.startNewChat(temporary = true)
        }
    }

    var input by remember { mutableStateOf("") }
    var showModelMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showVoucherSheet by remember { mutableStateOf(false) }
    var showAdminGate by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var cameraOutputUri by remember { mutableStateOf<Uri?>(null) }
    var isListening by remember { mutableStateOf(false) }
    var voiceError by remember { mutableStateOf<String?>(null) }

    val voiceHelper = remember(context) {
        VoiceInputHelper(
            context = context,
            onResult = { text -> input = text; voiceError = null },
            onPartial = { text -> input = text },
            onListeningChanged = { isListening = it },
            onError = { message -> voiceError = message }
        )
    }
    DisposableEffect(voiceHelper) {
        onDispose { voiceHelper.destroy() }
    }
    val microphonePermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) voiceHelper.startListening()
        else voiceError = "Izin mikrofon diperlukan untuk input suara."
    }

    val importPickedUri: (Uri, String) -> Unit = { uri, fallbackName ->
        vm.addAttachment(
            ChatAttachment(
                id = UUID.randomUUID().toString(),
                name = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                    ?: fallbackName,
                mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream",
                uriString = uri.toString()
            )
        )
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) importPickedUri(uri, "gambar")
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) importPickedUri(uri, "dokumen")
    }

    val cameraPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = cameraOutputUri
        if (saved && uri != null) importPickedUri(uri, "kamera.jpg")
        else uri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
        cameraOutputUri = null
    }

    val cameraPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runCatching {
                val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
                val photo = File.createTempFile("chat-camera-", ".jpg", cameraDir)
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    photo
                )
            }.onSuccess { uri ->
                cameraOutputUri = uri
                cameraPicker.launch(uri)
            }.onFailure {
                cameraOutputUri = null
            }
        }
    }

    LaunchedEffect(session.messages.size) {
        if (session.messages.isNotEmpty()) listState.animateScrollToItem(session.messages.lastIndex)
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
                            }) { Text(session.modelId) }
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
            Column(Modifier.fillMaxSize().padding(innerPadding)) {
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
                            onBranch = { vm.startNewChat(temporary = false) },
                            onRetry = vm::retryMessage
                        )
                    }
                }
                AttachmentBar(attachments = attachments, onRemove = vm::removeAttachment)
                val isUnlocked = lockState is ChatLockState.Unlocked
                if (voiceError != null) {
                    Text(voiceError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showAttachmentSheet = true },
                        enabled = isUnlocked
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = "Pilih lampiran")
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
                            if (isListening) {
                                voiceHelper.stopListening()
                            } else if (!voiceHelper.isAvailable()) {
                                voiceError = "Layanan pengenalan suara tidak tersedia di perangkat ini."
                            } else if (androidx.core.content.ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                            ) {
                                voiceError = null
                                voiceHelper.startListening()
                            } else {
                                microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        enabled = isUnlocked
                    ) {
                        Icon(
                            if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = if (isListening) "Hentikan input suara" else "Mulai input suara"
                        )
                    }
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

    if (showAttachmentSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachmentSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Tambahkan lampiran", style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = {
                        showAttachmentSheet = false
                        cameraPermission.launch(Manifest.permission.CAMERA)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null)
                    Text("  Kamera")
                }
                TextButton(
                    onClick = {
                        showAttachmentSheet = false
                        galleryPicker.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Collections, contentDescription = null)
                    Text("  Galeri")
                }
                TextButton(
                    onClick = {
                        showAttachmentSheet = false
                        documentPicker.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "text/plain"
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Description, contentDescription = null)
                    Text("  Dokumen (PDF, DOCX, TXT)")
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
