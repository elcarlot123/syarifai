package com.syarifai.app.t5_data.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.syarifai.app.t4_domain.model.ThemePreset

data class ThemePalette(
    val colorScheme: ColorScheme,
    val glassSurface: Color,
    val glassBorder: Color,
    val gradientStart: Color,
    val gradientEnd: Color
)

object ThemePresets {
    fun paletteOf(preset: ThemePreset): ThemePalette = when (preset) {
        ThemePreset.OBSIDIAN_GLOW -> ThemePalette(
            colorScheme = darkColorScheme(
                primary = Color(0xFF8AB4F8),
                background = Color(0xFF0B0E14),
                surface = Color(0xFF141923),
                onBackground = Color(0xFFE8EAED),
                onSurface = Color(0xFFE8EAED)
            ),
            glassSurface = Color(0xFF1E2636).copy(alpha = 0.62f),
            glassBorder = Color.White.copy(alpha = 0.14f),
            gradientStart = Color(0xFF0B0E14),
            gradientEnd = Color(0xFF192236)
        )
        ThemePreset.CYBER_HORIZON -> ThemePalette(
            colorScheme = darkColorScheme(
                primary = Color(0xFF00E5FF),
                background = Color(0xFF070B19),
                surface = Color(0xFF101933)
            ),
            glassSurface = Color(0xFF122142).copy(alpha = 0.60f),
            glassBorder = Color(0xFF00E5FF).copy(alpha = 0.25f),
            gradientStart = Color(0xFF070B19),
            gradientEnd = Color(0xFF14284B)
        )
        ThemePreset.NEBULA_PULSE -> ThemePalette(
            colorScheme = darkColorScheme(
                primary = Color(0xFFC084FC),
                background = Color(0xFF0E0818),
                surface = Color(0xFF1C1030)
            ),
            glassSurface = Color(0xFF281642).copy(alpha = 0.60f),
            glassBorder = Color(0xFFC084FC).copy(alpha = 0.24f),
            gradientStart = Color(0xFF0E0818),
            gradientEnd = Color(0xFF2A144D)
        )
        ThemePreset.PURE_ALABASTER -> ThemePalette(
            colorScheme = lightColorScheme(
                primary = Color(0xFF1A73E8),
                background = Color(0xFFFAFAFC),
                surface = Color(0xFFFFFFFF)
            ),
            glassSurface = Color.White.copy(alpha = 0.72f),
            glassBorder = Color.Black.copy(alpha = 0.08f),
            gradientStart = Color(0xFFFAFAFC),
            gradientEnd = Color(0xFFECEFF6)
        )
        ThemePreset.NORDIC_FROST -> ThemePalette(
            colorScheme = lightColorScheme(
                primary = Color(0xFF3B82F6),
                background = Color(0xFFF0F5FA),
                surface = Color(0xFFFFFFFF)
            ),
            glassSurface = Color(0xFFF8FBFF).copy(alpha = 0.70f),
            glassBorder = Color(0xFF93C5FD).copy(alpha = 0.35f),
            gradientStart = Color(0xFFF0F5FA),
            gradientEnd = Color(0xFFDCEAFE)
        )
        ThemePreset.PAPER_MINIMAL -> ThemePalette(
            colorScheme = lightColorScheme(
                primary = Color(0xFF374151),
                background = Color(0xFFF7F4EE),
                surface = Color(0xFFFFFDF9)
            ),
            glassSurface = Color(0xFFFFFDF9).copy(alpha = 0.78f),
            glassBorder = Color(0xFF9CA3AF).copy(alpha = 0.20f),
            gradientStart = Color(0xFFF7F4EE),
            gradientEnd = Color(0xFFEDE8DC)
        )
        ThemePreset.SUNSET_AMBER -> ThemePalette(
            colorScheme = darkColorScheme(
                primary = Color(0xFFF59E0B),
                background = Color(0xFF180E0A),
                surface = Color(0xFF2A1811)
            ),
            glassSurface = Color(0xFF3B2117).copy(alpha = 0.62f),
            glassBorder = Color(0xFFF59E0B).copy(alpha = 0.25f),
            gradientStart = Color(0xFF180E0A),
            gradientEnd = Color(0xFF3B1D13)
        )
        ThemePreset.MATCHA_ZEN -> ThemePalette(
            colorScheme = lightColorScheme(
                primary = Color(0xFF3F6212),
                background = Color(0xFFF3F7EE),
                surface = Color(0xFFFAFDF6)
            ),
            glassSurface = Color(0xFFFAFDF6).copy(alpha = 0.74f),
            glassBorder = Color(0xFF84CC16).copy(alpha = 0.22f),
            gradientStart = Color(0xFFF3F7EE),
            gradientEnd = Color(0xFFE3EED6)
        )
        ThemePreset.FROSTED_GLASS -> ThemePalette(
            colorScheme = darkColorScheme(
                primary = Color(0xFFE2E8F0),
                background = Color(0xFF111827),
                surface = Color(0xFF1F2937)
            ),
            glassSurface = Color.White.copy(alpha = 0.10f),
            glassBorder = Color.White.copy(alpha = 0.22f),
            gradientStart = Color(0xFF111827),
            gradientEnd = Color(0xFF1E293B)
        )
        ThemePreset.LIQUID_AURORA -> ThemePalette(
            colorScheme = darkColorScheme(
                primary = Color(0xFF34D399),
                background = Color(0xFF061519),
                surface = Color(0xFF0D2830)
            ),
            glassSurface = Color(0xFF0E333D).copy(alpha = 0.58f),
            glassBorder = Color(0xFF34D399).copy(alpha = 0.26f),
            gradientStart = Color(0xFF061519),
            gradientEnd = Color(0xFF163B45)
        )
    }
}