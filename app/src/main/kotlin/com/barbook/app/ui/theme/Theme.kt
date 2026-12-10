package com.barbook.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.barbook.app.model.ThemeMode

val LocalBarbookColors = staticCompositionLocalOf { DarkBarbookColors }

object BarbookTheme {
    val colors: BarbookColors
        @Composable get() = LocalBarbookColors.current
}

@Composable
fun BarbookTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (useDark) DarkBarbookColors else LightBarbookColors
    val materialScheme = if (useDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.accentInk,
            primaryContainer = palette.accentWash,
            onPrimaryContainer = palette.ink,
            background = palette.canvas,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceRaised,
            onSurfaceVariant = palette.inkMuted,
            outline = palette.border,
            outlineVariant = palette.border
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.accentInk,
            primaryContainer = palette.accentWash,
            onPrimaryContainer = palette.ink,
            background = palette.canvas,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceRaised,
            onSurfaceVariant = palette.inkMuted,
            outline = palette.border,
            outlineVariant = palette.border
        )
    }

    CompositionLocalProvider(LocalBarbookColors provides palette) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = BarbookTypography,
            content = content
        )
    }
}
