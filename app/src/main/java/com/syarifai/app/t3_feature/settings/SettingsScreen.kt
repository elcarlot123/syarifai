package com.syarifai.app.t3_feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.syarifai.app.t5_data.security.ProviderFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    vm: SettingsViewModel = viewModel()
) {
    val state by vm.sessionState.collectAsState()
    val status by vm.statusMessage.collectAsState()

    var baseUrl by remember(state.baseUrl) { mutableStateOf(state.baseUrl) }
    var apiKey by remember(state.apiKey) { mutableStateOf(state.apiKey) }
    var tokenLimit by remember(state.tokenLimit) { mutableStateOf(state.tokenLimit.toString()) }

    var challenge by remember { mutableStateOf("") }
    var nonce by remember { mutableStateOf("") }
    var signature by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pengaturan Admin") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Prefix Penjual (4 Char): ${state.sellerPrefix.ifBlank { "Belum diverifikasi HMAC" }}",
                style = MaterialTheme.typography.titleMedium
            )

            HorizontalDivider()
            Text("Konfigurasi Client-Direct BYOK", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("Base URL Provider") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("API Key") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = tokenLimit,
                onValueChange = { tokenLimit = it.filter(Char::isDigit) },
                label = { Text("Batas Max Token") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    vm.saveProviderConfig(baseUrl, apiKey, tokenLimit.toIntOrNull() ?: 4096)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Simpan Konfigurasi Provider")
            }

            HorizontalDivider()
            Text("Format & Capability Model Aktif", style = MaterialTheme.typography.titleSmall)
            var formatMenu by remember { mutableStateOf(false) }
            androidx.compose.material3.OutlinedButton(onClick = { formatMenu = true }, modifier = Modifier.fillMaxWidth()) { Text("Format: ${state.providerFormat.name}") }
            DropdownMenu(expanded = formatMenu, onDismissRequest = { formatMenu = false }) {
                ProviderFormat.values().forEach { format -> DropdownMenuItem(text = { Text(format.name) }, onClick = { vm.saveModelCapabilities(format, state.supportsImages, state.supportsDocuments); formatMenu = false }) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Model mendukung gambar / vision"); Switch(checked = state.supportsImages, onCheckedChange = { vm.saveModelCapabilities(state.providerFormat, it, state.supportsDocuments) }) }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Model mendukung dokumen"); Switch(checked = state.supportsDocuments, onCheckedChange = { vm.saveModelCapabilities(state.providerFormat, state.supportsImages, it) }) }
            HorizontalDivider()
            Text("Verifikasi HMAC (challenge:nonce)", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = challenge,
                onValueChange = { challenge = it },
                label = { Text("Challenge") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = nonce,
                onValueChange = { nonce = it },
                label = { Text("Nonce") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = signature,
                onValueChange = { signature = it },
                label = { Text("Signature HMAC SHA-256 (Hex)") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { vm.verifyHmacChallenge(challenge, nonce, signature) },
                enabled = challenge.isNotBlank() && nonce.isNotBlank() && signature.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Verifikasi HMAC & Terbitkan Prefix")
            }

            if (status.isNotBlank()) {
                Text(status, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}