package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AlbumGroup
import com.example.data.model.Song
import com.example.data.model.organizeAlbumDiscs
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.SongRowItem
import com.example.ui.components.formatDuration
import com.example.ui.components.glassCircle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    album: AlbumGroup,
    currentSongId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    bottomContentPadding: PaddingValues,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onSongClick: (Song) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalDurationMs = remember(album.songs) { album.songs.sumOf { it.durationMs } }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(42.dp)
                        .glassCircle()
                        .testTag("album_detail_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to albums",
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
        )

        if (album.songs.isEmpty()) {
            AlbumHeader(
                album = album,
                totalDurationMs = totalDurationMs,
                onPlayAll = onPlayAll,
                onShuffleAll = onShuffleAll,
            )
            EmptyLibraryState(
                icon = Icons.Rounded.Album,
                title = "No songs in album",
                subtitle = "No audio tracks were found for this album.",
            )
        } else {
            val discGroups = remember(album.songs, album.discGroups) {
                album.discGroups.ifEmpty { organizeAlbumDiscs(album.songs).discGroups }
            }
            val showDiscHeaders = discGroups.size > 1
            val currentSongIdState = rememberUpdatedState(currentSongId)
            val isPlayingState = rememberUpdatedState(isPlaying)
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("album_detail_song_list"),
                contentPadding = PaddingValues(
                    bottom = bottomContentPadding.calculateBottomPadding() + 16.dp,
                ),
            ) {
                item(key = "album_header") {
                    AlbumHeader(
                        album = album,
                        totalDurationMs = totalDurationMs,
                        onPlayAll = onPlayAll,
                        onShuffleAll = onShuffleAll,
                    )
                }

                discGroups.forEachIndexed { groupIndex, discGroup ->
                    if (showDiscHeaders) {
                        item(key = "disc_header_${discGroup.discNumber}") {
                            DiscSectionHeader(
                                discNumber = discGroup.discNumber,
                                isFirst = groupIndex == 0,
                            )
                        }
                    }

                    itemsIndexed(
                        items = discGroup.songs,
                        key = { _, song -> song.id },
                    ) { songIndex, song ->
                        val isActive by remember(song.id) {
                            derivedStateOf { currentSongIdState.value == song.id }
                        }
                        val isRowPlaying by remember(song.id) {
                            derivedStateOf { currentSongIdState.value == song.id && isPlayingState.value }
                        }
                        val showRowArtist = remember(song.artist, album.artist) {
                            val normalizedSongArtist = song.artist.trim().ifEmpty { "Unknown Artist" }
                            !normalizedSongArtist.equals(album.artist.trim(), ignoreCase = true)
                        }
                        SongRowItem(
                            song = song,
                            isActive = isActive,
                            isPlaying = isRowPlaying,
                            isFavorite = favoriteIds.contains(song.id),
                            onClick = onSongClick,
                            onToggleFavorite = onToggleFavorite,
                            onPlayNext = onPlayNext,
                            onAddToQueue = onAddToQueue,
                            onAddToPlaylist = onAddToPlaylist,
                            showDivider = songIndex < discGroup.songs.lastIndex,
                            showArtwork = false,
                            showTrackNumber = true,
                            showArtist = showRowArtist,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumHeader(
    album: AlbumGroup,
    totalDurationMs: Long,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumArtwork(
                song = album.coverSong,
                modifier = Modifier.size(84.dp),
                shape = RoundedCornerShape(16.dp),
                iconSize = 36.dp,
                artworkSize = 180.dp,
                crossfade = false,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.name,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = album.artist,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${album.songs.size} song${if (album.songs.size == 1) "" else "s"} · ${formatDuration(totalDurationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onPlayAll,
                enabled = album.songs.isNotEmpty(),
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("album_play_all_button"),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Play", fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = onShuffleAll,
                enabled = album.songs.isNotEmpty(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("album_shuffle_button"),
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Shuffle", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun DiscSectionHeader(
    discNumber: Int,
    isFirst: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = if (isFirst) 6.dp else 12.dp, bottom = 4.dp)
            .testTag("album_disc_header_$discNumber"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Album,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Disc $discNumber",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
