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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ArtistGroup
import com.example.data.model.Song
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.SongRowItem
import com.example.ui.components.formatDuration
import com.example.ui.components.glassCircle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistDetailScreen(
    artist: ArtistGroup,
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
    val totalDurationMs = remember(artist.songs) { artist.songs.sumOf { it.durationMs } }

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
                        .testTag("artist_detail_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to artists",
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
        )

        if (artist.songs.isEmpty()) {
            ArtistHeader(
                artist = artist,
                totalDurationMs = totalDurationMs,
                onPlayAll = onPlayAll,
                onShuffleAll = onShuffleAll,
            )
            EmptyLibraryState(
                icon = Icons.Rounded.Person,
                title = "No songs by artist",
                subtitle = "No audio tracks were found for this artist.",
            )
        } else {
            val currentSongIdState = rememberUpdatedState(currentSongId)
            val isPlayingState = rememberUpdatedState(isPlaying)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    bottom = bottomContentPadding.calculateBottomPadding() + 16.dp,
                ),
            ) {
                item(key = "artist_header") {
                    ArtistHeader(
                        artist = artist,
                        totalDurationMs = totalDurationMs,
                        onPlayAll = onPlayAll,
                        onShuffleAll = onShuffleAll,
                    )
                }
                items(artist.songs, key = { it.id }) { song ->
                    val isActive by remember(song.id) {
                        derivedStateOf { currentSongIdState.value == song.id }
                    }
                    val isRowPlaying by remember(song.id) {
                        derivedStateOf { currentSongIdState.value == song.id && isPlayingState.value }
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
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistHeader(
    artist: ArtistGroup,
    totalDurationMs: Long,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AlbumArtwork(
            song = artist.coverSong,
            modifier = Modifier.size(136.dp),
            shape = CircleShape,
            iconSize = 48.dp,
            artworkSize = 272.dp,
            crossfade = false,
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = artist.name,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${artist.songs.size} song${if (artist.songs.size == 1) "" else "s"} · ${formatDuration(totalDurationMs)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onPlayAll,
                enabled = artist.songs.isNotEmpty(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("artist_play_all_button"),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Play", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
            Button(
                onClick = onShuffleAll,
                enabled = artist.songs.isNotEmpty(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("artist_shuffle_button"),
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Shuffle", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}
