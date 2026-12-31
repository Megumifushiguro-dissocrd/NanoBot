package com.nanobot.ui.island

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nanobot.island.IslandManager
import com.nanobot.ui.theme.NanoGlowBrush
import com.nanobot.ui.theme.NanoPrimary
import com.nanobot.ui.theme.NanoPrimaryGlow
import com.nanobot.ui.theme.NanoText
import com.nanobot.ui.theme.NanoTextDim
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

private val CLOCK_FORMAT = DateTimeFormatter.ofPattern("HH:mm")

/**
 * The pill itself: black glass with a blue glow border.
 *
 * - Collapsed, no event: tiny pill with a pulsing blue dot
 * - Collapsed, event: dot + short title
 * - Collapsed, no event, ALL_TIMES: dot + live clock (the pill always shows time)
 * - Expanded + event: "{bot} wants to ask you" style card (tap to open the chat)
 * - Expanded, no event, ALL_TIMES: the big clock (disappears when a bot asks)
 */
@Composable
fun IslandPill(
    event: IslandManager.IslandEvent?,
    allTimesMode: Boolean,
    expanded: Boolean,
    onTap: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    val collapsedBrush = Brush.horizontalGradient(
        listOf(Color(0xFF1E3A8A), NanoPrimary, NanoPrimaryGlow)
    )
    val now = rememberNow()

    if (!expanded) {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(Color(0xF204070D))
                .border(1.4.dp, collapsedBrush, shape)
                .clickable(onClick = onTap)
                .animateContentSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PulsingDot()
            val collapsedLabel = when {
                event != null -> event.title
                allTimesMode -> now.format(CLOCK_FORMAT)
                else -> null
            }
            if (collapsedLabel != null) {
                Text(
                    text = collapsedLabel,
                    color = NanoText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .widthIn(max = 320.dp)
            .clip(shape)
            .background(Color(0xF204070D))
            .border(1.4.dp, NanoGlowBrush, shape)
            .clickable(onClick = onTap)
            .animateContentSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        when {
            event != null -> {
                Text(
                    text = when (event.kind) {
                        IslandManager.Kind.QUESTION -> "ASKING YOU"
                        IslandManager.Kind.TASK_DONE -> "TASK DONE"
                        IslandManager.Kind.INFO -> "NANO BOT"
                    },
                    color = if (event.kind == IslandManager.Kind.QUESTION) NanoPrimaryGlow else NanoTextDim,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = event.title,
                    color = NanoText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (event.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = event.subtitle,
                        color = NanoTextDim,
                        fontSize = 12.sp,
                        maxLines = 4
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "tap to open",
                    color = NanoPrimary,
                    fontSize = 10.sp
                )
            }

            allTimesMode -> IslandClock(now)

            else -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PulsingDot()
                    Text(
                        "Nano Bot",
                        color = NanoText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberNow(): LocalTime {
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(1_000)
        }
    }
    return now
}

@Composable
private fun IslandClock(now: LocalTime) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = now.format(CLOCK_FORMAT),
            color = NanoText,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = now.format(DateTimeFormatter.ofPattern("EEEE d MMMM")),
            color = NanoTextDim,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun PulsingDot() {
    val transition = rememberInfiniteTransition(label = "pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(animation = tween(850), repeatMode = RepeatMode.Reverse),
        label = "alpha"
    )
    Box(
        modifier = Modifier
            .size(9.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(NanoGlowBrush)
    )
}
