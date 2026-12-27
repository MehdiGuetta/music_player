package com.example.ui.components

import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
 * Tinted with the cover color; synced lyrics follow the song with crisp readable contrast,
 * quick expand/tools actions, and optional direct edit access.
 */
@Composable
fun LyricsPreviewCard(
    lyricsState: LyricsUiState,
    positionStateFlow: StateFlow<PlaybackPositionState>,
    coverColor: Color?,
    onShowLyrics: () -> Unit,
    onFindLyrics: () -> Unit,
    modifier: Modifier = Modifier,
    lyricsOffsetMs: Long = 0L,
    onEditLyrics: (() -> Unit)? = null,
    /** False while the card is out of sight: it then jumps to the sung line instead of gliding. */
    animateFollow: () -> Boolean = { true },
) {
    val base = remember(coverColor) { lyricsSurfaceColor(coverColor) }
    val animatedBase = animateColorAsState(
        targetValue = base,
        animationSpec = tween(durationMillis = 600, easing = Motion.Standard),
        label = "lyrics_preview_color",
    )
    val hasLyrics = lyricsState.hasLyrics

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .drawBehind {
                val top = animatedBase.value
                drawRect(Brush.verticalGradient(listOf(top, Color.Black.copy(alpha = 0.34f).compositeOver(top))))
            }
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
            .clickable(enabled = hasLyrics, onClick = onShowLyrics)
            .padding(start = 22.dp, end = 16.dp, top = 14.dp, bottom = 20.dp)
            .testTag("lyrics_preview_card"),
    ) {
        // Header row: Title + status badge + quick Tools / Expand actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Lyrics preview",
                    color = Color.White,
                    fontFamily = LyricsFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                )
                if (!lyricsState.isLoading && hasLyrics) {
                    val statusLabel = when {
                        lyricsState.syncedLines.isNotEmpty() && lyricsOffsetMs != 0L -> {
                            val sec = lyricsOffsetMs / 1000.0
                            val sign = if (lyricsOffsetMs > 0) "+" else ""
                            "Synced ${sign}${"%.1f".format(sec)}s"
                        }
                        lyricsState.syncedLines.isNotEmpty() -> "Synced"
                        else -> "Plain"
                    }
                    Text(
                        text = statusLabel,
                        color = Color.White.copy(alpha = 0.9f),
                        fontFamily = LyricsFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            if (hasLyrics) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(onClick = onFindLyrics)
                        .padding(8.dp)
                        .testTag("lyrics_preview_tools_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Lyrics timing & search",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(onClick = onShowLyrics)
                        .padding(8.dp)
                        .testTag("lyrics_preview_expand_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Expand full-screen lyrics",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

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
            modifier = Modifier.padding(end = 6.dp),
        ) { k ->
            when (k) {
                0 -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                    )
                }

                1 -> SyncedPreview(
                    lyricsState = lyricsState,
                    positionStateFlow = positionStateFlow,
                    animateFollow = animateFollow,
                )

                2 -> {
                    val nonBlank = remember(lyricsState.plainLines) {
                        lyricsState.plainLines.filter { it.isNotBlank() }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalEdgeFadeMask(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                nonBlank.take(6).forEach { line ->
                                    PreviewLine(text = line, color = Color.White.copy(alpha = 0.92f))
                                }
                            }
                        }
                        if (nonBlank.size > 6) {
                            Text(
                                text = "${nonBlank.size} lines · Tap to read full lyrics",
                                color = Color.White.copy(alpha = 0.68f),
                                fontFamily = LyricsFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }

                else -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lyrics,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "No lyrics for this song yet",
                            color = Color.White,
                            fontFamily = LyricsFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                        Text(
                            "Search LRCLIB for synced lyrics or paste your own.",
                            color = Color.White.copy(alpha = 0.78f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(onClick = if (hasLyrics) onShowLyrics else onFindLyrics)
                    .padding(horizontal = 20.dp, vertical = 11.dp)
                    .testTag("lyrics_preview_button"),
            ) {
                if (!hasLyrics) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = if (hasLyrics) "Show lyrics" else "Find lyrics",
                    color = Color.Black,
                    fontFamily = LyricsFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }

            if (onEditLyrics != null && !lyricsState.isLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                        .clickable(onClick = onEditLyrics)
                        .padding(horizontal = 16.dp, vertical = 11.dp)
                        .testTag("lyrics_preview_edit_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = if (hasLyrics) "Edit" else "Write lyrics",
                        color = Color.White,
                        fontFamily = LyricsFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncedPreview(
    lyricsState: LyricsUiState,
    positionStateFlow: StateFlow<PlaybackPositionState>,
    animateFollow: () -> Boolean,
) {
    val lines = lyricsState.syncedLines
    val positionState by positionStateFlow.collectAsStateWithLifecycle()
    // Only changes when the sung line changes, so the card does not redraw on every tick
    val activeIndex by remember(lines) {
        derivedStateOf { LrcParser.findActiveLineIndex(lines, positionState.currentPositionMs) }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex, lines) {
        if (activeIndex in lines.indices) {
            if (animateFollow()) listState.glideTo(activeIndex) else listState.scrollToItem(activeIndex)
        }
    }

    val firstTimestampMs = lines.firstOrNull()?.timestampMs
    val isIntro = activeIndex == -1 && firstTimestampMs != null && firstTimestampMs > 1_500L
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isIntro) {
            val pulse by rememberInfiniteTransition(label = "preview_intro_pulse").animateFloat(
                initialValue = 0.45f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
                label = "preview_intro_alpha",
            )
            val remainingMs = (firstTimestampMs - positionState.currentPositionMs).coerceAtLeast(0L)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "•  •  •",
                    color = Color.White.copy(alpha = pulse),
                    fontFamily = LyricsFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                )
                Text(
                    text = "Intro · ${formatDuration(remainingMs)}",
                    color = Color.White.copy(alpha = 0.78f),
                    fontFamily = LyricsFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                )
            }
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
                        isIntro && index == 0 -> Color.White.copy(alpha = 0.62f)
                        activeIndex >= 0 && index < activeIndex -> Color.White.copy(alpha = 0.36f)
                        else -> Color.White.copy(alpha = 0.44f)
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

private val PREVIEW_HEIGHT = 264.dp
private val PREVIEW_ANCHOR = 88.dp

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

/**
 * The cover color with its hue kept, set deep enough for white text (like Spotify's card).
 * Shared by the lyrics preview card and the full lyrics screen so both look the same.
 */
internal fun lyricsSurfaceColor(cover: Color?): Color {
    if (cover == null) return Color(0xFF3A3A44)
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(cover.toArgb(), hsl)
    if (hsl[1] > 0.12f) hsl[1] = hsl[1].coerceIn(0.35f, 0.85f)
    hsl[2] = hsl[2].coerceIn(0.24f, 0.38f)
    return Color(ColorUtils.HSLToColor(hsl))
}
