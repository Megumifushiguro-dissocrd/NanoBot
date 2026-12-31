package com.nanobot.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Nano Bot palette: black + blue = dark blue.
 * Everything in the app is built from these tokens.
 */
val NanoBackground = Color(0xFF04070D)   // near-black
val NanoSurface = Color(0xFF0A1120)      // card surface
val NanoSurfaceHigh = Color(0xFF101B33)  // raised surface / input fields
val NanoPrimary = Color(0xFF3B82F6)      // electric blue
val NanoPrimaryDark = Color(0xFF1D4ED8)  // deep blue
val NanoPrimaryGlow = Color(0xFF60A5FA)  // light blue accent
val NanoText = Color(0xFFE6EDF7)         // primary text
val NanoTextDim = Color(0xFF8CA0B8)      // secondary text
val NanoDanger = Color(0xFFEF4444)       // red warnings
val NanoSuccess = Color(0xFF34D399)      // green confirmations
val NanoBorder = Color(0xFF1E2A44)       // subtle outlines

/** Signature background shader: black fading into dark blue. */
val NanoBackgroundBrush = Brush.verticalGradient(
    colors = listOf(NanoBackground, Color(0xFF060B18), Color(0xFF0A1428))
)

/** Glow shader used on pills, buttons and hero elements. */
val NanoGlowBrush = Brush.horizontalGradient(
    colors = listOf(NanoPrimaryDark, NanoPrimary, NanoPrimaryGlow)
)