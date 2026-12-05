package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Small animated equalizer bars shown on the song that is playing. Static when paused. */
@Composable
fun PlayingBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 16.dp,
) {
    val transition = rememberInfiniteTransition(label = "playing_bars")
    val durations = listOf(520, 380, 640)
    val heights = durations.mapIndexed { index, duration ->
        transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = duration, delayMillis = index * 90),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "bar_$index",
        )
    }
    val pausedHeights = listOf(0.45f, 0.8f, 0.6f)
    Row(
        modifier = modifier.size(size),
        horizontalArrangement = Arrangement.spacedBy(size / 8),
        verticalAlignment = Alignment.Bottom,
    ) {
        heights.forEachIndexed { index, animated ->
            val fraction by animated
            Box(
                modifier = Modifier
                    .width(size / 4)
                    .fillMaxHeight(if (isPlaying) fraction else pausedHeights[index])
                    .clip(RoundedCornerShape(2.dp))
                    .background(color),
            )
        }
    }
}
