package com.syarifai.app.t5_data.storage

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.syarifai.app.t4_domain.model.ThemePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore(name = "syarif_theme_prefs")

class ThemeStore(private val context: Context) {
    private val presetKey = stringPreferencesKey("active_theme_preset")

    val presetFlow: Flow<ThemePreset> = context.themeDataStore.data.map { prefs ->
        val raw = prefs[presetKey] ?: ThemePreset.OBSIDIAN_GLOW.name
        runCatching { ThemePreset.valueOf(raw) }.getOrDefault(ThemePreset.OBSIDIAN_GLOW)
    }

    suspend fun savePreset(preset: ThemePreset) {
        context.themeDataStore.edit { it[presetKey] = preset.name }
    }
}