package com.sonu.dd.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Extended color scheme that provides DD-specific semantic colors
 * beyond what Material3 offers by default.
 */
@Immutable
data class DDColorScheme(
    val materialScheme: ColorScheme,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentVariant: Color,
    /** A second brand hue used in gradients and highlights. */
    val accentSecondary: Color,
    val onAccent: Color,
    val success: Color,
    val warning: Color,
    val cardBorder: Color,
    /** Thin line between rows inside a grouped list. */
    val separator: Color,
    /** Cards that sit on top of other surfaces (sheets, popovers). */
    val surfaceElevated: Color,
    val isDark: Boolean,
) {
    val background get() = materialScheme.background
    val surface get() = materialScheme.surface
    val surfaceVariant get() = materialScheme.surfaceVariant
    val onBackground get() = materialScheme.onBackground
    val onSurface get() = materialScheme.onSurface
    val error get() = materialScheme.error

    /** Translucent surface for floating bars; reads as frosted glass over content. */
    val glass: Color get() = surface.copy(alpha = if (isDark) 0.82f else 0.9f)

    /** Soft fill behind icons or chips (accent at low alpha). */
    val accentSoft: Color get() = accent.copy(alpha = if (isDark) 0.16f else 0.12f)

    val accentGradient: List<Color> get() = listOf(accent, accentSecondary)
}

val LocalDDColors = staticCompositionLocalOf<DDColorScheme> {
    error("No DDColorScheme provided")
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Theme enum
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
enum class DDTheme(val displayName: String) {
    MIDNIGHT_DARK("Midnight"),
    CONTRAST_DARK("Pure Black"),
    SOFT_LIGHT("Light"),
    WARM_SEPIA("Sepia"),
    FOREST_GREEN("Forest");

    companion object {
        fun fromOrdinal(ordinal: Int): DDTheme =
            entries.getOrElse(ordinal) { MIDNIGHT_DARK }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Color scheme builders
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

private fun darkScheme(
    background: Color, surface: Color, surfaceVariant: Color, surfaceElevated: Color,
    accent: Color, accentVariant: Color, accentSecondary: Color, onAccent: Color,
    text: Color, textSecondary: Color, textTertiary: Color,
    error: Color, success: Color, warning: Color, outline: Color, cardBorder: Color, separator: Color,
    onError: Color = Color.White,
) = DDColorScheme(
    materialScheme = darkColorScheme(
        primary = accent, onPrimary = onAccent, primaryContainer = accentVariant, onPrimaryContainer = onAccent,
        secondary = accentSecondary, onSecondary = onAccent, tertiary = success,
        background = background, onBackground = text,
        surface = surface, onSurface = text,
        surfaceVariant = surfaceVariant, onSurfaceVariant = textSecondary,
        surfaceContainer = surface, surfaceContainerHigh = surfaceVariant, surfaceContainerHighest = surfaceVariant,
        surfaceContainerLow = surface, surfaceContainerLowest = background,
        outline = outline, outlineVariant = separator,
        error = error, onError = onError,
    ),
    textSecondary = textSecondary, textTertiary = textTertiary,
    accent = accent, accentVariant = accentVariant, accentSecondary = accentSecondary, onAccent = onAccent,
    success = success, warning = warning, cardBorder = cardBorder, separator = separator,
    surfaceElevated = surfaceElevated, isDark = true,
)

fun midnightDarkScheme(): DDColorScheme = with(MidnightColors) {
    darkScheme(
        Background, Surface, SurfaceVariant, SurfaceElevated, Accent, AccentVariant, AccentSecondary, OnAccent,
        Text, TextSecondary, TextTertiary, Error, Success, Warning, Outline, CardBorder, Separator,
    )
}

fun contrastDarkScheme(): DDColorScheme = with(ContrastColors) {
    darkScheme(
        Background, Surface, SurfaceVariant, SurfaceElevated, Accent, AccentVariant, AccentSecondary, OnAccent,
        Text, TextSecondary, TextTertiary, Error, Success, Warning, Outline, CardBorder, Separator,
    )
}

fun softLightScheme(): DDColorScheme = with(SoftLightColors) {
    DDColorScheme(
        materialScheme = lightColorScheme(
            primary = Accent, onPrimary = OnAccent, primaryContainer = AccentVariant, onPrimaryContainer = OnAccent,
            secondary = AccentSecondary, onSecondary = OnAccent, tertiary = Success,
            background = Background, onBackground = Text,
            surface = Surface, onSurface = Text,
            surfaceVariant = SurfaceVariant, onSurfaceVariant = TextSecondary,
            surfaceContainer = Surface, surfaceContainerHigh = SurfaceVariant, surfaceContainerHighest = SurfaceVariant,
            surfaceContainerLow = Surface, surfaceContainerLowest = Surface,
            outline = Outline, outlineVariant = Separator,
            error = Error, onError = Color.White,
        ),
        textSecondary = TextSecondary, textTertiary = TextTertiary,
        accent = Accent, accentVariant = AccentVariant, accentSecondary = AccentSecondary, onAccent = OnAccent,
        success = Success, warning = Warning, cardBorder = CardBorder, separator = Separator,
        surfaceElevated = SurfaceElevated, isDark = false,
    )
}

fun warmSepiaScheme(): DDColorScheme = with(SepiaColors) {
    darkScheme(
        Background, Surface, SurfaceVariant, SurfaceElevated, Accent, AccentVariant, AccentSecondary, OnAccent,
        Text, TextSecondary, TextTertiary, Error, Success, Warning, Outline, CardBorder, Separator,
    )
}

fun forestGreenScheme(): DDColorScheme = with(ForestColors) {
    darkScheme(
        Background, Surface, SurfaceVariant, SurfaceElevated, Accent, AccentVariant, AccentSecondary, OnAccent,
        Text, TextSecondary, TextTertiary, Error, Success, Warning, Outline, CardBorder, Separator,
    )
}

fun DDTheme.toColorScheme(): DDColorScheme = when (this) {
    DDTheme.MIDNIGHT_DARK -> midnightDarkScheme()
    DDTheme.CONTRAST_DARK -> contrastDarkScheme()
    DDTheme.SOFT_LIGHT -> softLightScheme()
    DDTheme.WARM_SEPIA -> warmSepiaScheme()
    DDTheme.FOREST_GREEN -> forestGreenScheme()
}
