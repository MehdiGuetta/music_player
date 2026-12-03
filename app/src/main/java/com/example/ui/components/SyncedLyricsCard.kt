package com.example.ui.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LrcParser
import com.example.data.model.LyricLine
import com.example.playback.PlaybackPositionState
import com.example.ui.LyricsUiState
import kotlinx.coroutines.flow.StateFlow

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
            .testTag("now_playing_lyrics_card"),
    ) {
        when {
            lyricsState.isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp),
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
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp),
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
                SyncedLyricsList(
                    songId = lyricsState.songId,
                    syncedLines = syncedLines,
                    positionStateFlow = positionStateFlow,
                    onSeekTo = onSeekTo,
                )
            }
            else -> {
                val plainListState = rememberLazyListState()
                LaunchedEffect(lyricsState.songId) {
                    plainListState.scrollToItem(0)
                }

                LazyColumn(
                    state = plainListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("now_playing_plain_lyrics_list"),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(
                        items = plainLines,
                        key = { index, _ -> "plain_$index" },
                    ) { index, line ->
                        if (line.isBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                        } else {
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.Normal,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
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

    LaunchedEffect(songId) {
        listState.scrollToItem(0)
    }

    LaunchedEffect(activeLineIndex, songId) {
        if (activeLineIndex >= 0 && syncedLines.isNotEmpty() && !listState.isScrollInProgress) {
            val viewportHeight = listState.layoutInfo.viewportSize.height
            val centerOffset = if (viewportHeight > 0) -(viewportHeight / 3) else -160
            listState.animateScrollToItem(
                index = activeLineIndex,
                scrollOffset = centerOffset,
            )
        }
    }

    val activeTextColor = MaterialTheme.colorScheme.primary
    val inactiveTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val activeTextStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium)
    val inactiveTextStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Normal)

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("now_playing_lyrics_list"),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        itemsIndexed(
            items = syncedLines,
            key = { index, line -> "${index}_${line.timestampMs}" },
        ) { index, line ->
            val isActive = index == activeLineIndex
            Text(
                text = line.text,
                style = if (isActive) activeTextStyle else inactiveTextStyle,
                color = if (isActive) activeTextColor else inactiveTextColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSeekTo(line.timestampMs) }
                    .padding(vertical = 4.dp)
                    .testTag("lyric_line_$index"),
            )
        }
    }
}
