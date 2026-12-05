package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LrcParser
import com.example.playback.PlaybackPositionState
import com.example.ui.LyricsUiState
import com.example.ui.Motion
import kotlin.math.abs
import kotlinx.coroutines.flow.StateFlow

/**
 * Spotify-style "Lyrics preview" card shown when scrolling down on the Now Playing page.
 * Tinted with the cover color; synced lyrics follow the song, with the sung line in white.
 */
@Composable
fun LyricsPreviewCard(
    lyricsState: LyricsUiState,
    positionStateFlow: StateFlow<PlaybackPositionState>,
    coverColor: Color?,
    onShowLyrics: () -> Unit,
    onFindLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val base = remember(coverColor) { previewCardColor(coverColor) }
    val animatedBase by animateColorAsState(
        targetValue = base,
        animationSpec = tween(durationMillis = 600, easing = Motion.Standard),
        label = "lyrics_preview_color",
    )
    val deep = Color.Black.copy(alpha = 0.28f).compositeOver(animatedBase)
    val hasLyrics = lyricsState.hasLyrics

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(animatedBase, deep)))
            .clickable(enabled = hasLyrics, onClick = onShowLyrics)
            .padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 22.dp)
            .testTag("lyrics_preview_card"),
    ) {
        Text(
            "Lyrics preview",
            color = Color.White,
            fontFamily = LyricsFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 17.sp,
        )
        Spacer(modifier = Modifier.height(14.dp))

        val kind = when {
            lyricsState.isLoading -> 0
            lyricsState.syncedLines.isNotEmpty() -> 1
            lyricsState.plainLines.isNotEmpty() -> 2
            else -> 3
        }
        Crossfade(
            targetState = kind,
            animationSpec = tween(durationMillis = 300, easing = Motion.Standard),
            label = "lyrics_preview_content",
        ) { k ->
            when (k) {
                0 -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                }

                1 -> SyncedPreview(lyricsState = lyricsState, positionStateFlow = positionStateFlow)

                2 -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    lyricsState.plainLines.filter { it.isNotBlank() }.take(6).forEach { line ->
                        PreviewLine(text = line, color = Color.White.copy(alpha = 0.92f))
                    }
                }

                else -> Text(
                    "No lyrics for this song yet. Search LRCLIB or paste your own.",
                    color = Color.White.copy(alpha = 0.82f),
                    fontFamily = LyricsFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = if (hasLyrics) "Show lyrics" else "Find lyrics",
            color = Color.Black,
            fontFamily = LyricsFont,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White)
                .clickable(onClick = if (hasLyrics) onShowLyrics else onFindLyrics)
                .padding(horizontal = 20.dp, vertical = 11.dp)
                .testTag("lyrics_preview_button"),
        )
    }
}

@Composable
private fun SyncedPreview(
    lyricsState: LyricsUiState,
    positionStateFlow: StateFlow<PlaybackPositionState>,
) {
    val lines = lyricsState.syncedLines
    val positionState by positionStateFlow.collectAsStateWithLifecycle()
    // Only changes when the sung line changes, so the card does not redraw on every tick
    val activeIndex by remember(lines) {
        derivedStateOf { LrcParser.findActiveLineIndex(lines, positionState.currentPositionMs) }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex, lines) {
        if (activeIndex >= 0) listState.glideTo(activeIndex)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(PREVIEW_HEIGHT)
            .verticalEdgeFadeMask(),
    ) {
        LazyColumn(
            state = listState,
            userScrollEnabled = false,
            modifier = Modifier.fillMaxSize(),
            // The sung line rests a little above the middle, with the previous line still
            // visible above it (instead of being stuck at the very top)
            contentPadding = PaddingValues(top = PREVIEW_ANCHOR, bottom = PREVIEW_HEIGHT - PREVIEW_ANCHOR),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(lines, key = { index, line -> "${index}_${line.timestampMs}" }) { index, line ->
                val target = when {
                    index == activeIndex -> Color.White
                    activeIndex >= 0 && index < activeIndex -> Color.White.copy(alpha = 0.55f)
                    else -> Color.Black.copy(alpha = 0.62f)
                }
                val color by animateColorAsState(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 400, easing = Motion.Standard),
                    label = "lyrics_preview_line_$index",
                )
                PreviewLine(text = line.text.ifBlank { "•  •  •" }, color = color)
            }
        }
    }
}

@Composable
private fun PreviewLine(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontFamily = LyricsFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
}

private val PREVIEW_HEIGHT = 280.dp
private val PREVIEW_ANCHOR = 96.dp

/** Moves the sung line to its resting place in the card with one smooth scroll. */
private suspend fun LazyListState.glideTo(index: Int) {
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    if (item == null) {
        animateScrollToItem(index)
        return
    }
    val delta = item.offset.toFloat()
    if (abs(delta) < 1f) return
    animateScrollBy(delta, tween(durationMillis = 600, easing = Motion.Standard))
}

/** The cover color with its hue kept, set deep enough for white text (like Spotify's card). */
private fun previewCardColor(cover: Color?): Color {
    if (cover == null) return Color(0xFF3A3A44)
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(cover.toArgb(), hsl)
    if (hsl[1] > 0.12f) hsl[1] = hsl[1].coerceIn(0.35f, 0.85f)
    hsl[2] = hsl[2].coerceIn(0.28f, 0.42f)
    return Color(ColorUtils.HSLToColor(hsl))
}
