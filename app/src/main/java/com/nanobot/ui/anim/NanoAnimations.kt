package com.nanobot.ui.anim

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import com.nanobot.ui.theme.NanoBackground
import com.nanobot.ui.theme.NanoPrimary
import com.nanobot.ui.theme.NanoPrimaryDark

/**
 * Slowly "breathing" dark-blue gradient for the auth screens: the shader
 * gently shifts between pure black and deep blue. Black + blue = dark blue.
 */
@Composable
fun nanoShimmerBrush(): Brush {
    val t by rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5200), RepeatMode.Reverse),
        label = "t"
    )
    return Brush.verticalGradient(
        listOf(
            NanoBackground,
            lerp(NanoBackground, NanoPrimaryDark, 0.10f + 0.30f * t),
            lerp(NanoBackground, NanoPrimary, 0.04f + 0.14f * t)
        )
    )
}

/** Pulsing alpha (1.0 → 0.45 → 1.0) for glow lines and accents. */
@Composable
fun glowPulseAlpha(durationMs: Int = 1100): Float {
    val alpha by rememberInfiniteTransition(label = "glow").animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(durationMs), RepeatMode.Reverse),
        label = "alpha"
    )
    return alpha
}