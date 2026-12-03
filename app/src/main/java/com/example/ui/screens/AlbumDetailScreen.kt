package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AlbumGroup
import com.example.data.model.Song
import com.example.data.model.organizeAlbumDiscs
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.SongRowItem
import com.example.ui.components.formatDuration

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
                        .minimumInteractiveComponentSize()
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

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AlbumArtwork(
                    song = album.coverSong,
                    modifier = Modifier.size(80.dp),
                    shape = RoundedCornerShape(4.dp),
                    iconSize = 32.dp,
                    artworkSize = 80.dp,
                    crossfade = false,
                )

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = album.artist,
                        style = MaterialTheme.typography.bodyMedium,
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

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onPlayAll,
                    enabled = album.songs.isNotEmpty(),
                    modifier = Modifier.testTag("album_play_all_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Play")
                }
                TextButton(
                    onClick = onShuffleAll,
                    enabled = album.songs.isNotEmpty(),
                    modifier = Modifier.testTag("album_shuffle_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Shuffle")
                }
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )

        if (album.songs.isEmpty()) {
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
private fun DiscSectionHeader(
    discNumber: Int,
    isFirst: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isFirst) 12.dp else 20.dp)
            .testTag("album_disc_header_$discNumber"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Album,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Disc $discNumber",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
    }
}
