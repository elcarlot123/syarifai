package com.syarifai.app.t4_domain.model

enum class ThemePreset(val displayName: String, val isDark: Boolean) {
    OBSIDIAN_GLOW("Obsidian Glow", true),
    CYBER_HORIZON("Cyber Horizon", true),
    NEBULA_PULSE("Nebula Pulse", true),
    PURE_ALABASTER("Pure Alabaster", false),
    NORDIC_FROST("Nordic Frost", false),
    PAPER_MINIMAL("Paper Minimal", false),
    SUNSET_AMBER("Sunset Amber", true),
    MATCHA_ZEN("Matcha Zen", false),
    FROSTED_GLASS("Frosted Glass", true),
    LIQUID_AURORA("Liquid Aurora", true)
}