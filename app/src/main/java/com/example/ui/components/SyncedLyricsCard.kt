package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.LrcParser
import com.example.ui.LyricsUiState

@Composable
fun SyncedLyricsCard(
    lyricsState: LyricsUiState,
    currentPositionMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val syncedLines = lyricsState.syncedLines
    val plainLines = lyricsState.plainLines
    val activeLineIndex = remember(syncedLines, currentPositionMs) {
        LrcParser.findActiveLineIndex(syncedLines, currentPositionMs)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(lyricsState.songId, syncedLines.isNotEmpty(), plainLines.isNotEmpty()) {
        listState.scrollToItem(0)
    }

    LaunchedEffect(activeLineIndex, lyricsState.songId) {
        if (activeLineIndex >= 0 && syncedLines.isNotEmpty() && !listState.isScrollInProgress) {
            val viewportHeight = listState.layoutInfo.viewportSize.height
            val centerOffset = if (viewportHeight > 0) -(viewportHeight / 3) else -160
            listState.animateScrollToItem(
                index = activeLineIndex,
                scrollOffset = centerOffset,
            )
        }
    }

    val cardColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f)

    Surface(
        modifier = modifier.testTag("now_playing_lyrics_card"),
        shape = RoundedCornerShape(26.dp),
        color = cardColor,
        tonalElevation = 4.dp,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                lyricsState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
                !lyricsState.hasLyrics -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                            .testTag("now_playing_no_lyrics"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No lyrics",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "No matching lyrics found for this track.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                syncedLines.isNotEmpty() -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("now_playing_lyrics_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 48.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(
                            items = syncedLines,
                            key = { index, line -> "${index}_${line.timestampMs}" },
                        ) { index, line ->
                            val isActive = index == activeLineIndex
                            val textColor by animateColorAsState(
                                targetValue = if (isActive) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.44f)
                                },
                                animationSpec = tween(durationMillis = 220),
                                label = "lyricLineTextColor",
                            )
                            val rowBg by animateColorAsState(
                                targetValue = if (isActive) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    Color.Transparent
                                },
                                animationSpec = tween(durationMillis = 220),
                                label = "lyricLineBg",
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(rowBg)
                                    .clickable { onSeekTo(line.timestampMs) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("lyric_line_$index"),
                            ) {
                                Text(
                                    text = line.text,
                                    style = if (isActive) {
                                        MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                    } else {
                                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium)
                                    },
                                    color = textColor,
                                )
                            }
                        }
                    }

                    LyricsEdgeGradients(cardColor = cardColor)
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("now_playing_plain_lyrics_list"),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 48.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("plain_lyric_line_$index"),
                                )
                            }
                        }
                    }

                    LyricsEdgeGradients(cardColor = cardColor)
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.LyricsEdgeGradients(
    cardColor: Color,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .align(Alignment.TopCenter)
            .background(
                Brush.verticalGradient(
                    colors = listOf(cardColor, Color.Transparent),
                ),
            ),
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .align(Alignment.BottomCenter)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, cardColor),
                ),
            ),
    )
}
