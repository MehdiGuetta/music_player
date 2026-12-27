package com.example.ui.components

import androidx.compose.ui.draw.drawWithCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LrcParser
import com.example.data.model.LyricLine
import com.example.playback.PlaybackPositionState
import com.example.ui.LyricsUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

private val LyricsLineTextStyle = TextStyle(
    fontFamily = LyricsFont,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 27.sp,
    lineHeight = 35.sp,
    letterSpacing = (-0.5).sp,
)

@Composable
fun SyncedLyricsCard(
    lyricsState: LyricsUiState,
    positionStateFlow: StateFlow<PlaybackPositionState>,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val syncedLines = lyricsState.syncedLines
    val plainLines = lyricsState.plainLines

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalEdgeFadeMask()
            .testTag("now_playing_lyrics_card"),
    ) {
        when {
            syncedLines.isNotEmpty() -> {
                SyncedLyricsList(
                    songId = lyricsState.songId,
                    syncedLines = syncedLines,
                    positionStateFlow = positionStateFlow,
                    onSeekTo = onSeekTo,
                )
            }
            plainLines.isNotEmpty() -> {
                val plainListState = rememberLazyListState()
                LaunchedEffect(lyricsState.songId) {
                    plainListState.scrollToItem(0)
                }

                LazyColumn(
                    state = plainListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("now_playing_plain_lyrics_list"),
                    contentPadding = PaddingValues(top = 28.dp, bottom = 56.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    itemsIndexed(
                        items = plainLines,
                        key = { index, _ -> "plain_$index" },
                    ) { index, line ->
                        if (line.isBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                        } else {
                            Text(
                                text = line,
                                style = LyricsLineTextStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Start,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("plain_lyric_line_$index"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncedLyricsList(
    songId: String?,
    syncedLines: List<LyricLine>,
    positionStateFlow: StateFlow<PlaybackPositionState>,
    onSeekTo: (Long) -> Unit,
) {
    val positionState by positionStateFlow.collectAsStateWithLifecycle()
    val activeLineIndex by remember(syncedLines) {
        derivedStateOf {
            LrcParser.findActiveLineIndex(syncedLines, positionState.currentPositionMs)
        }
    }
    val listState = rememberLazyListState()

    var manualScrollActive by remember(songId) { mutableStateOf(false) }
    var manualScrollSequence by remember(songId) { mutableIntStateOf(0) }

    val nestedScrollConnection = remember(songId) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) {
                    manualScrollActive = true
                    manualScrollSequence++
                }
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(songId) {
        listState.scrollToItem(0)
    }

    LaunchedEffect(manualScrollSequence) {
        if (manualScrollActive) {
            delay(3_000L)
            manualScrollActive = false
        }
    }

    LaunchedEffect(activeLineIndex, songId, manualScrollActive) {
        if (!manualScrollActive && activeLineIndex >= 0 && syncedLines.isNotEmpty()) {
            val viewportHeight = listState.layoutInfo.viewportSize.height
            val oneThirdOffset = if (viewportHeight > 0) -(viewportHeight / 3) else -120
            listState.animateScrollToItem(
                index = activeLineIndex,
                scrollOffset = oneThirdOffset,
            )
        }
    }

    val activeColor = MaterialTheme.colorScheme.onSurface

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection)
            .testTag("now_playing_lyrics_list"),
        contentPadding = PaddingValues(top = 28.dp, bottom = 56.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        itemsIndexed(
            items = syncedLines,
            key = { index, line -> "${index}_${line.timestampMs}" },
        ) { index, line ->
            val isActive = index == activeLineIndex
            val distance = if (activeLineIndex >= 0) index - activeLineIndex else index + 1
            val targetAlpha = when {
                isActive -> 1f
                manualScrollActive -> 0.72f
                distance == 1 -> 0.60f
                distance == 2 -> 0.44f
                distance > 2 -> 0.32f
                distance == -1 -> 0.30f
                else -> 0.22f
            }
            val animatedColor by animateColorAsState(
                targetValue = activeColor.copy(alpha = targetAlpha),
                animationSpec = tween(durationMillis = 220),
                label = "lyric_color_$index",
            )
            val scale by animateFloatAsState(
                targetValue = if (isActive) 1.03f else 0.98f,
                animationSpec = tween(durationMillis = 220),
                label = "lyric_scale_$index",
            )
            val interactionSource = remember { MutableInteractionSource() }
            Text(
                text = line.text.ifBlank { "•  •  •" },
                style = LyricsLineTextStyle.copy(
                    fontWeight = if (isActive) FontWeight.Black else FontWeight.ExtraBold,
                ),
                color = animatedColor,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        scaleX = scale
                        scaleY = scale
                    }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                    ) {
                        manualScrollActive = false
                        onSeekTo(line.timestampMs)
                    }
                    .padding(vertical = 2.dp)
                    .testTag("lyric_line_$index"),
            )
        }
    }
}

internal fun Modifier.verticalEdgeFadeMask(): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithCache {
        val fadeHeightPx = 36.dp.toPx().coerceAtMost(size.height / 4f)
        val mask = if (size.height > 0f && fadeHeightPx > 0f) {
            val topStop = (fadeHeightPx / size.height).coerceIn(0f, 0.45f)
            val bottomStop = (1f - fadeHeightPx / size.height).coerceIn(0.55f, 1f)
            Brush.verticalGradient(
                0f to Color.Transparent,
                topStop to Color.Black,
                bottomStop to Color.Black,
                1f to Color.Transparent,
            )
        } else {
            null
        }
        onDrawWithContent {
            drawContent()
            if (mask != null) drawRect(brush = mask, blendMode = BlendMode.DstIn)
        }
    }
