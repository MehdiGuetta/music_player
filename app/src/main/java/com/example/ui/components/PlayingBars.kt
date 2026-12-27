package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Small animated equalizer bars shown on the song that is playing. Static when paused.
 * The bars are only re-drawn on each frame (never re-laid out), and nothing runs while paused.
 */
@Composable
fun PlayingBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 16.dp,
) {
    if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "playing_bars")
        val first = transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 520), RepeatMode.Reverse),
            label = "bar_0",
        )
        val second = transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 380, delayMillis = 90), RepeatMode.Reverse),
            label = "bar_1",
        )
        val third = transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 640, delayMillis = 180), RepeatMode.Reverse),
            label = "bar_2",
        )
        Canvas(modifier = modifier.size(size)) {
            drawBar(0, first.value, color)
            drawBar(1, second.value, color)
            drawBar(2, third.value, color)
        }
    } else {
        Canvas(modifier = modifier.size(size)) {
            drawBar(0, 0.45f, color)
            drawBar(1, 0.8f, color)
            drawBar(2, 0.6f, color)
        }
    }
}

private fun DrawScope.drawBar(index: Int, fraction: Float, color: Color) {
    val barWidth = size.width / 4f
    val gap = size.width / 8f
    val barHeight = size.height * fraction
    drawRoundRect(
        color = color,
        topLeft = Offset(index * (barWidth + gap), size.height - barHeight),
        size = Size(barWidth, barHeight),
        cornerRadius = CornerRadius(2.dp.toPx()),
    )
}
