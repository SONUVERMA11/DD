package com.sonu.dd.core.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Root theme composable for DD app.
 * Applies the selected DDTheme via CompositionLocalProvider and keeps the system bar
 * icons readable (dark icons on the light theme, light icons on dark ones).
 */
@Composable
fun DDAppTheme(
    theme: DDTheme = DDTheme.MIDNIGHT_DARK,
    followSystem: Boolean = false,
    content: @Composable () -> Unit
) {
    val resolvedTheme = if (followSystem) {
        if (isSystemInDarkTheme()) DDTheme.MIDNIGHT_DARK else DDTheme.SOFT_LIGHT
    } else {
        theme
    }

    val ddColors = remember(resolvedTheme) { resolvedTheme.toColorScheme() }

    // Animate color transitions for smooth theme switching
    val animatedBackground by animateColorAsState(ddColors.materialScheme.background, tween(350), label = "bg_anim")
    val animatedSurface by animateColorAsState(ddColors.materialScheme.surface, tween(350), label = "surface_anim")
    val animatedSurfaceVariant by animateColorAsState(ddColors.materialScheme.surfaceVariant, tween(350), label = "sv_anim")
    val animatedPrimary by animateColorAsState(ddColors.materialScheme.primary, tween(350), label = "primary_anim")
    val animatedOnBackground by animateColorAsState(ddColors.materialScheme.onBackground, tween(350), label = "onBg_anim")
    val animatedOnSurface by animateColorAsState(ddColors.materialScheme.onSurface, tween(350), label = "onSurface_anim")
    val animatedAccent by animateColorAsState(ddColors.accent, tween(350), label = "accent_anim")

    val animatedScheme = ddColors.materialScheme.copy(
        background = animatedBackground,
        surface = animatedSurface,
        surfaceVariant = animatedSurfaceVariant,
        surfaceContainer = animatedSurface,
        primary = animatedPrimary,
        onBackground = animatedOnBackground,
        onSurface = animatedOnSurface,
    )

    val animatedDDColors = ddColors.copy(
        materialScheme = animatedScheme,
        accent = animatedAccent
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !ddColors.isDark
            controller.isAppearanceLightNavigationBars = !ddColors.isDark
        }
    }

    CompositionLocalProvider(LocalDDColors provides animatedDDColors) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = DDTypography,
            shapes = DDMaterialShapes,
            content = content
        )
    }
}

/**
 * Convenience accessor for DD extended colors anywhere in the composition tree.
 */
object DDThemeColors {
    val current: DDColorScheme
        @Composable
        get() = LocalDDColors.current
}
