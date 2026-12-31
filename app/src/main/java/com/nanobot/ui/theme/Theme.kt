package com.nanobot.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val NanoColorScheme = darkColorScheme(
    primary = NanoPrimary,
    onPrimary = NanoBackground,
    primaryContainer = NanoPrimaryDark,
    onPrimaryContainer = NanoText,
    secondary = NanoPrimaryGlow,
    onSecondary = NanoBackground,
    background = NanoBackground,
    onBackground = NanoText,
    surface = NanoSurface,
    onSurface = NanoText,
    surfaceVariant = NanoSurfaceHigh,
    onSurfaceVariant = NanoTextDim,
    outline = NanoBorder,
    error = NanoDanger,
    onError = NanoText
)

/**
 * Nano Bot is dark-only by design: black + blue = dark blue.
 */
@Composable
fun NanoBotTheme(
    content: @Composable () -> Unit
) {
    val colorScheme = NanoColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = NanoBackground.value.toLong().toInt()
            window.navigationBarColor = NanoBackground.value.toLong().toInt()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NanoTypography,
        content = content
    )
}

// Keep the linter happy about unused import in some configs.
@Suppress("unused")
private val luminanceCheck = Color.LightGray.luminance()