package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class EmpleoExtendedColors(
    val background: Color,
    val card: Color,
    val control: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val emerald: Color,
    val emeraldSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val glassPill: Color,
    val isDark: Boolean
)

val LocalEmpleoColors = staticCompositionLocalOf {
    EmpleoExtendedColors(
        background = EmpleoColors.DarkBackground,
        card = EmpleoColors.DarkCard,
        control = EmpleoColors.DarkControl,
        border = EmpleoColors.DarkBorder,
        textPrimary = EmpleoColors.DarkTextPrimary,
        textSecondary = EmpleoColors.DarkTextSecondary,
        emerald = EmpleoColors.Emerald,
        emeraldSoft = EmpleoColors.EmeraldSoft,
        danger = EmpleoColors.Danger,
        dangerSoft = EmpleoColors.DangerSoft,
        glassPill = EmpleoColors.DarkGlassPill,
        isDark = true
    )
}

private val DarkMaterialScheme = darkColorScheme(
    primary = EmpleoColors.Emerald,
    onPrimary = Color.White,
    primaryContainer = EmpleoColors.EmeraldSoft,
    onPrimaryContainer = EmpleoColors.Emerald,
    background = EmpleoColors.DarkBackground,
    onBackground = EmpleoColors.DarkTextPrimary,
    surface = EmpleoColors.DarkCard,
    onSurface = EmpleoColors.DarkTextPrimary,
    surfaceVariant = EmpleoColors.DarkControl,
    onSurfaceVariant = EmpleoColors.DarkTextSecondary,
    outline = EmpleoColors.DarkBorder,
    error = EmpleoColors.Danger,
    onError = Color.White
)

private val LightMaterialScheme = lightColorScheme(
    primary = EmpleoColors.Emerald,
    onPrimary = Color.White,
    primaryContainer = EmpleoColors.EmeraldSoft,
    onPrimaryContainer = EmpleoColors.Emerald,
    background = EmpleoColors.LightBackground,
    onBackground = EmpleoColors.LightTextPrimary,
    surface = EmpleoColors.LightCard,
    onSurface = EmpleoColors.LightTextPrimary,
    surfaceVariant = EmpleoColors.LightControl,
    onSurfaceVariant = EmpleoColors.LightTextSecondary,
    outline = EmpleoColors.LightBorder,
    error = EmpleoColors.Danger,
    onError = Color.White
)

@Composable
fun EmpleoEcTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val extended = if (darkTheme) {
        EmpleoExtendedColors(
            background = EmpleoColors.DarkBackground,
            card = EmpleoColors.DarkCard,
            control = EmpleoColors.DarkControl,
            border = EmpleoColors.DarkBorder,
            textPrimary = EmpleoColors.DarkTextPrimary,
            textSecondary = EmpleoColors.DarkTextSecondary,
            emerald = EmpleoColors.Emerald,
            emeraldSoft = EmpleoColors.EmeraldSoft,
            danger = EmpleoColors.Danger,
            dangerSoft = EmpleoColors.DangerSoft,
            glassPill = EmpleoColors.DarkGlassPill,
            isDark = true
        )
    } else {
        EmpleoExtendedColors(
            background = EmpleoColors.LightBackground,
            card = EmpleoColors.LightCard,
            control = EmpleoColors.LightControl,
            border = EmpleoColors.LightBorder,
            textPrimary = EmpleoColors.LightTextPrimary,
            textSecondary = EmpleoColors.LightTextSecondary,
            emerald = EmpleoColors.Emerald,
            emeraldSoft = EmpleoColors.EmeraldSoft,
            danger = EmpleoColors.Danger,
            dangerSoft = EmpleoColors.DangerSoft,
            glassPill = EmpleoColors.LightGlassPill,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalEmpleoColors provides extended) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkMaterialScheme else LightMaterialScheme,
            typography = EmpleoTypography,
            content = content
        )
    }
}
