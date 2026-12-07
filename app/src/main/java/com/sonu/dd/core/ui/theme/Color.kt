package com.sonu.dd.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Five hand-tuned palettes. Values follow the iOS system palette (grouped backgrounds,
 * elevated cells, a single saturated accent) so the app reads as calm and premium.
 */

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Theme 1: Midnight (DEFAULT) — deep blue-black with iOS blue
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
object MidnightColors {
    val Background = Color(0xFF0B0D14)
    val Surface = Color(0xFF151824)
    val SurfaceVariant = Color(0xFF1E2231)
    val SurfaceElevated = Color(0xFF1B1F2D)
    val Accent = Color(0xFF0A84FF)
    val AccentVariant = Color(0xFF0066D6)
    val AccentSecondary = Color(0xFFBF5AF2)
    val Text = Color(0xFFF5F6FA)
    val TextSecondary = Color(0xFF9BA1B4)
    val TextTertiary = Color(0xFF646B80)
    val OnAccent = Color(0xFFFFFFFF)
    val Error = Color(0xFFFF453A)
    val Success = Color(0xFF30D158)
    val Warning = Color(0xFFFFD60A)
    val Outline = Color(0xFF262B3B)
    val CardBorder = Color(0xFF1F2433)
    val Separator = Color(0xFF22273A)
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Theme 2: Contrast (AMOLED) — true black, monochrome accent
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
object ContrastColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF111113)
    val SurfaceVariant = Color(0xFF1C1C1E)
    val SurfaceElevated = Color(0xFF161618)
    val Accent = Color(0xFFFFFFFF)
    val AccentVariant = Color(0xFFD1D1D6)
    val AccentSecondary = Color(0xFF8E8E93)
    val Text = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFA1A1A6)
    val TextTertiary = Color(0xFF636366)
    val OnAccent = Color(0xFF000000)
    val Error = Color(0xFFFF453A)
    val Success = Color(0xFF30D158)
    val Warning = Color(0xFFFFD60A)
    val Outline = Color(0xFF2C2C2E)
    val CardBorder = Color(0xFF1F1F21)
    val Separator = Color(0xFF26262A)
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Theme 3: Soft Light — iOS grouped light
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
object SoftLightColors {
    val Background = Color(0xFFF2F2F7)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceVariant = Color(0xFFE9E9EE)
    val SurfaceElevated = Color(0xFFFFFFFF)
    val Accent = Color(0xFF007AFF)
    val AccentVariant = Color(0xFF0062CC)
    val AccentSecondary = Color(0xFFAF52DE)
    val Text = Color(0xFF0B0D14)
    val TextSecondary = Color(0xFF5F6372)
    val TextTertiary = Color(0xFF9A9DA8)
    val OnAccent = Color(0xFFFFFFFF)
    val Error = Color(0xFFFF3B30)
    val Success = Color(0xFF34C759)
    val Warning = Color(0xFFFF9F0A)
    val Outline = Color(0xFFE3E3E8)
    val CardBorder = Color(0xFFECECF1)
    val Separator = Color(0xFFE5E5EA)
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Theme 4: Warm Sepia — paper & amber
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
object SepiaColors {
    val Background = Color(0xFF16110D)
    val Surface = Color(0xFF221A14)
    val SurfaceVariant = Color(0xFF2E241C)
    val SurfaceElevated = Color(0xFF281E17)
    val Accent = Color(0xFFF0A64A)
    val AccentVariant = Color(0xFFD08A2E)
    val AccentSecondary = Color(0xFFE0785A)
    val Text = Color(0xFFF7EEDC)
    val TextSecondary = Color(0xFFBDB09A)
    val TextTertiary = Color(0xFF86795F)
    val OnAccent = Color(0xFF1A130E)
    val Error = Color(0xFFFF6B5A)
    val Success = Color(0xFF9BCB5A)
    val Warning = Color(0xFFFFC94D)
    val Outline = Color(0xFF3A2E23)
    val CardBorder = Color(0xFF32281F)
    val Separator = Color(0xFF362A20)
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Theme 5: Forest — deep green with mint
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
object ForestColors {
    val Background = Color(0xFF0A1712)
    val Surface = Color(0xFF122219)
    val SurfaceVariant = Color(0xFF1A2E23)
    val SurfaceElevated = Color(0xFF16281E)
    val Accent = Color(0xFF30D158)
    val AccentVariant = Color(0xFF22A845)
    val AccentSecondary = Color(0xFF64D2FF)
    val Text = Color(0xFFEAF6EE)
    val TextSecondary = Color(0xFFA2C2AF)
    val TextTertiary = Color(0xFF668A78)
    val OnAccent = Color(0xFF06130C)
    val Error = Color(0xFFFF6B5A)
    val Success = Color(0xFF30D158)
    val Warning = Color(0xFFFFD60A)
    val Outline = Color(0xFF213A2D)
    val CardBorder = Color(0xFF1C3327)
    val Separator = Color(0xFF203829)
}

/** Speed-graph gradient stops (shared by every theme). */
object SpeedColors {
    val Blue = Color(0xFF0A84FF)
    val Green = Color(0xFF30D158)
    val Yellow = Color(0xFFFFD60A)
    val Orange = Color(0xFFFF9F0A)
    val Red = Color(0xFFFF453A)
}

/** iOS-style tints for icon tiles and category cards. */
object TileColors {
    val Blue = Color(0xFF0A84FF)
    val Indigo = Color(0xFF5E5CE6)
    val Purple = Color(0xFFBF5AF2)
    val Pink = Color(0xFFFF375F)
    val Red = Color(0xFFFF453A)
    val Orange = Color(0xFFFF9F0A)
    val Yellow = Color(0xFFFFD60A)
    val Green = Color(0xFF30D158)
    val Mint = Color(0xFF63E6E2)
    val Teal = Color(0xFF40C8E0)
    val Cyan = Color(0xFF64D2FF)
    val Gray = Color(0xFF8E8E93)
    val Brown = Color(0xFFAC8E68)
}
