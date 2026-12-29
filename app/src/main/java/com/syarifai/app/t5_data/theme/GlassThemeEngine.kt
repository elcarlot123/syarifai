package com.syarifai.app.t5_data.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.syarifai.app.t4_domain.model.ThemePreset

val LocalGlassPalette = staticCompositionLocalOf {
    ThemePresets.paletteOf(ThemePreset.OBSIDIAN_GLOW)
}

@Composable
fun SyarifGlassTheme(
    preset: ThemePreset,
    content: @Composable () -> Unit
) {
    val palette = ThemePresets.paletteOf(preset)
    CompositionLocalProvider(LocalGlassPalette provides palette) {
        MaterialTheme(
            colorScheme = palette.colorScheme,
            content = content
        )
    }
}

fun Modifier.glassCard(
    palette: ThemePalette,
    cornerRadius: Dp = 18.dp
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .clip(shape)
        .background(palette.glassSurface, shape)
        .border(1.dp, palette.glassBorder, shape)
}

fun Modifier.auroraBackground(palette: ThemePalette): Modifier = this.background(
    Brush.verticalGradient(
        colors = listOf(palette.gradientStart, palette.gradientEnd)
    )
)