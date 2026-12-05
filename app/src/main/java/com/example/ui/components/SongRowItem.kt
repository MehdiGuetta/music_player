package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Song
import com.example.ui.theme.TimecodeTextStyle

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongRowItem(
    song: Song,
    isActive: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: (Song) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true,
    showArtwork: Boolean = true,
    showTrackNumber: Boolean = false,
    showArtist: Boolean = true,
    badgeText: String? = null,
    onRemoveFromPlaylist: ((String) -> Unit)? = null,
    /** Shown at the end of the row, e.g. the song length. */
    trailingText: String? = null,
) {
    var showFallbackSheet by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val openSongMenu = LocalOpenSongMenu.current
    val editSongInfo = LocalEditSongInfo.current

    Box(
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = { onClick(song) },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (openSongMenu != null) {
                            openSongMenu(song, onRemoveFromPlaylist)
                        } else {
                            showFallbackSheet = true
                        }
                    },
                )
                .testTag("song_row_${song.id}"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (isActive) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
                    )
                    .defaultMinSize(minHeight = 60.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showTrackNumber) {
                    Box(
                        modifier = Modifier.width(28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isActive) {
                            PlayingBars(isPlaying = isPlaying, size = 14.dp)
                        } else {
                            Text(
                                text = song.trackNumber?.takeIf { it > 0 }?.toString() ?: "–",
                                style = TimecodeTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.testTag("song_track_number_${song.id}"),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                }

                if (showArtwork) {
                    Box(modifier = Modifier.size(48.dp)) {
                        AlbumArtwork(
                            song = song,
                            modifier = Modifier.size(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            iconSize = 20.dp,
                            artworkSize = 48.dp,
                            crossfade = false,
                        )
                        if (isActive) {
                            // Now-playing bars over a dark scrim on the cover
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                PlayingBars(isPlaying = isPlaying, size = 18.dp)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showArtist) {
                        Text(
                            text = song.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (!trailingText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = trailingText,
                        style = TimecodeTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                if (!badgeText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = badgeText,
                        style = TimecodeTextStyle,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }

    if (showFallbackSheet) {
        SongMenuSheet(
            song = song,
            actions = SongMenuActions(
                onPlayNext = { onPlayNext(song) },
                onAddToQueue = { onAddToQueue(song) },
                isFavorite = isFavorite,
                onToggleFavorite = { onToggleFavorite(song.id) },
                onAddToPlaylist = { onAddToPlaylist(song) },
                onRemoveFromPlaylist = onRemoveFromPlaylist?.let { cb -> { cb(song.id) } },
                onTagEditor = editSongInfo?.let { { it(song) } },
            ),
            onDismiss = { showFallbackSheet = false },
        )
    }
}
