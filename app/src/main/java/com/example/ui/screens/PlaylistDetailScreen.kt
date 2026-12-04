package com.example.ui.screens

import androidx.compose.material.icons.rounded.IosShare
import com.example.ui.LocalExportPlaylist
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.DeletePlaylistDialog
import com.example.ui.components.PickSongsForPlaylistSheet
import com.example.ui.components.PlaylistNameDialog
import com.example.ui.components.SongRowItem
import com.example.ui.components.formatDuration
import com.example.ui.components.glassCircle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlist: Playlist,
    playlistSongs: List<Song>,
    allLibrarySongs: List<Song>,
    currentSongId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    bottomContentPadding: PaddingValues,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onSongClick: (Song) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddSongs: (List<String>) -> Unit,
    onRemoveSong: (String) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onAddToOtherPlaylist: (Song) -> Unit,
    onRenamePlaylist: (String) -> Unit,
    onDeletePlaylist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showAddSongsSheet by remember { mutableStateOf(false) }

    val totalDurationMs = remember(playlistSongs) { playlistSongs.sumOf { it.durationMs } }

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
                        .testTag("playlist_detail_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to playlists",
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = { showAddSongsSheet = true },
                    modifier = Modifier
                        .size(42.dp)
                        .glassCircle()
                        .testTag("playlist_add_songs_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add tracks to playlist",
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.padding(end = 8.dp)) {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(42.dp)
                            .glassCircle(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Playlist options",
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                    ) {
                        DropdownMenuItem(
                            text = { Text("Rename playlist") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                showRenameDialog = true
                            },
                        )
                        val exportPlaylist = LocalExportPlaylist.current
                        if (exportPlaylist != null) {
                            DropdownMenuItem(
                                text = { Text("Export as .m3u") },
                                leadingIcon = { Icon(Icons.Rounded.IosShare, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    exportPlaylist(playlist)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Delete playlist") },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                showDeleteDialog = true
                            },
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
        )

        if (playlistSongs.isEmpty()) {
            PlaylistHeader(
                playlist = playlist,
                playlistSongs = playlistSongs,
                totalDurationMs = totalDurationMs,
                onPlayAll = onPlayAll,
                onShuffleAll = onShuffleAll,
            )
            EmptyLibraryState(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = "Playlist is empty",
                subtitle = "Tap Add to pick tracks from your library.",
                actionLabel = "Add Songs",
                onAction = { showAddSongsSheet = true },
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
                item(key = "playlist_header") {
                    PlaylistHeader(
                        playlist = playlist,
                        playlistSongs = playlistSongs,
                        totalDurationMs = totalDurationMs,
                        onPlayAll = onPlayAll,
                        onShuffleAll = onShuffleAll,
                    )
                }
                items(playlistSongs, key = { it.id }) { song ->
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
                        onAddToPlaylist = onAddToOtherPlaylist,
                        onRemoveFromPlaylist = onRemoveSong,
                    )
                }
            }
        }
    }

    if (showRenameDialog) {
        PlaylistNameDialog(
            title = "Rename playlist",
            confirmLabel = "Save",
            initialName = playlist.name,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                onRenamePlaylist(newName)
                showRenameDialog = false
            },
        )
    }

    if (showDeleteDialog) {
        DeletePlaylistDialog(
            playlistName = playlist.name,
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                onDeletePlaylist()
            },
        )
    }

    if (showAddSongsSheet) {
        PickSongsForPlaylistSheet(
            availableSongs = allLibrarySongs,
            existingSongIds = playlist.songIds.toSet(),
            onDismiss = { showAddSongsSheet = false },
            onAddSelected = onAddSongs,
        )
    }
}

@Composable
private fun PlaylistHeader(
    playlist: Playlist,
    playlistSongs: List<Song>,
    totalDurationMs: Long,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
) {
    val coverSong = playlistSongs.firstOrNull()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AlbumArtwork(
            song = coverSong,
            modifier = Modifier.size(120.dp),
            shape = RoundedCornerShape(22.dp),
            iconSize = 48.dp,
            artworkSize = 280.dp,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = playlist.name,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${playlistSongs.size} songs • ${formatDuration(totalDurationMs)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (playlistSongs.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onPlayAll,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("playlist_play_all_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onShuffleAll,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("playlist_shuffle_button"),
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Shuffle", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

