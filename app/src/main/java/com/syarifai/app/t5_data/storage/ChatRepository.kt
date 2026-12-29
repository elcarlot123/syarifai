package com.syarifai.app.t5_data.storage

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.syarifai.app.t4_domain.model.ChatSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.chatDataStore by preferencesDataStore(name = "syarif_chat_history")

class ChatRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val sessionsKey = stringPreferencesKey("chat_sessions_json")

    val sessionsFlow: Flow<List<ChatSession>> = context.chatDataStore.data.map { prefs ->
        val raw = prefs[sessionsKey] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<ChatSession>>(raw) }
            .getOrDefault(emptyList())
            .filterNot { it.isTemporary }
            .sortedWith(compareByDescending<ChatSession> { it.isPinned }.thenByDescending { it.updatedAtMs })
    }

    suspend fun saveSession(session: ChatSession) {
        if (session.isTemporary) return
        context.chatDataStore.edit { prefs ->
            val current = prefs[sessionsKey]
                ?.let { runCatching { json.decodeFromString<List<ChatSession>>(it) }.getOrNull() }
                .orEmpty()
                .toMutableList()

            val index = current.indexOfFirst { it.id == session.id }
            if (index >= 0) current[index] = session else current.add(0, session)
            prefs[sessionsKey] = json.encodeToString(current)
        }
    }

    suspend fun togglePin(sessionId: String) {
        context.chatDataStore.edit { prefs ->
            val current = prefs[sessionsKey]
                ?.let { runCatching { json.decodeFromString<List<ChatSession>>(it) }.getOrNull() }
                .orEmpty()
                .map { if (it.id == sessionId) it.copy(isPinned = !it.isPinned) else it }
            prefs[sessionsKey] = json.encodeToString(current)
        }
    }

    suspend fun toggleArchive(sessionId: String) {
        context.chatDataStore.edit { prefs ->
            val current = prefs[sessionsKey]
                ?.let { runCatching { json.decodeFromString<List<ChatSession>>(it) }.getOrNull() }
                .orEmpty()
                .map { if (it.id == sessionId) it.copy(isArchived = !it.isArchived) else it }
            prefs[sessionsKey] = json.encodeToString(current)
        }
    }

    fun exportSessionAsText(session: ChatSession): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        return buildString {
            appendLine("# ${session.title}")
            appendLine("Model: ${session.modelId}")
            appendLine("---")
            session.messages.forEach { msg ->
                appendLine("[${sdf.format(Date(msg.timestampMs))}] ${msg.role.name}:")
                appendLine(msg.content)
                if (msg.attachments.isNotEmpty()) {
                    appendLine("Lampiran: ${msg.attachments.joinToString { it.name }}")
                }
                appendLine()
            }
        }
    }
}