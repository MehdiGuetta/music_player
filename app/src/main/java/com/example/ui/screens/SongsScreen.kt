package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.LibrarySortPreferences
import com.example.data.model.PlayedSongItem
import com.example.data.model.Song
import com.example.data.model.SortOption
import com.example.ui.components.PlayHistoryHorizontalSection
import com.example.ui.components.SongRowItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongsScreen(
    songs: List<Song>,
    recentlyPlayed: List<PlayedSongItem>,
    mostPlayed: List<PlayedSongItem>,
    totalLibraryCount: Int,
    isScanning: Boolean,
    isRefreshing: Boolean,
    isUsingSampleTracks: Boolean,
    hideShortAudio: Boolean,
    hiddenShortAudioCount: Int,
    fetchLyricsOnline: Boolean,
    lyricsFolderUri: String?,
    searchQuery: String,
    sortPreferences: LibrarySortPreferences,
    currentSongId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    bottomContentPadding: PaddingValues,
    onSearchQueryChange: (String) -> Unit,
    onSelectSortOption: (SortOption) -> Unit,
    onToggleSortDirection: () -> Unit,
    onToggleHideShortAudio: (Boolean) -> Unit,
    onToggleFetchLyricsOnline: (Boolean) -> Unit,
    onSelectLyricsFolderUri: (String?) -> Unit,
    onClearHistory: () -> Unit,
    onRefreshLibrary: () -> Unit,
    onSongClick: (Song) -> Unit,
    onHistorySongClick: (Song, List<Song>) -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSettingsSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "Resonance",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "$totalLibraryCount track${if (totalLibraryCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (isUsingSampleTracks) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = "Sample Library",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onRefreshLibrary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("refresh_library_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Rescan device audio",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { showSettingsSheet = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("library_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Library settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            placeholder = { Text("Search songs, artists, albums") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.testTag("clear_search_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                        )
                    }
                }
            },
            shape = RoundedCornerShape(28.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("songs_search_input"),
        )

        // Sort controls + Quick Play/Shuffle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SortOption.entries) { option ->
                    val selected = sortPreferences.sortOption == option
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectSortOption(option) },
                        label = { Text(option.label) },
                        modifier = Modifier.testTag("sort_chip_${option.name.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            IconButton(
                onClick = onToggleSortDirection,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("sort_direction_button"),
            ) {
                Icon(
                    imageVector = if (sortPreferences.sortAscending) {
                        Icons.Rounded.ArrowUpward
                    } else {
                        Icons.Rounded.ArrowDownward
                    },
                    contentDescription = if (sortPreferences.sortAscending) "Sort ascending" else "Sort descending",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (songs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onPlayAll,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("songs_play_all_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play All")
                }
                FilledTonalButton(
                    onClick = onShuffleAll,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("songs_shuffle_all_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Shuffle")
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefreshLibrary,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("songs_pull_to_refresh"),
        ) {
            when {
                isScanning && songs.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Scanning device audio...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                songs.isEmpty() && searchQuery.isNotBlank() -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            Box(modifier = Modifier.fillParentMaxSize()) {
                                EmptyLibraryState(
                                    icon = Icons.Rounded.MusicOff,
                                    title = "No matching tracks",
                                    subtitle = "No songs matched \"$searchQuery\". Try another title or artist.",
                                    actionLabel = "Clear Search",
                                    onAction = { onSearchQueryChange("") },
                                )
                            }
                        }
                    }
                }
                songs.isEmpty() && hiddenShortAudioCount > 0 -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            Box(modifier = Modifier.fillParentMaxSize()) {
                                EmptyLibraryState(
                                    icon = Icons.Rounded.GraphicEq,
                                    title = "No songs over 60 seconds",
                                    subtitle = "$hiddenShortAudioCount short audio file${if (hiddenShortAudioCount == 1) " is" else "s are"} hidden by your short audio filter.",
                                    actionLabel = "Show Short Audio",
                                    onAction = { onToggleHideShortAudio(false) },
                                )
                            }
                        }
                    }
                }
                songs.isEmpty() -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            Box(modifier = Modifier.fillParentMaxSize()) {
                                EmptyLibraryState(
                                    icon = Icons.Rounded.GraphicEq,
                                    title = "No songs found",
                                    subtitle = "Add audio files to your device's Music folder and pull down to refresh.",
                                    actionLabel = "Rescan Library",
                                    onAction = onRefreshLibrary,
                                )
                            }
                        }
                    }
                }
                else -> {
                    val showHistorySections = searchQuery.isBlank() &&
                        (recentlyPlayed.isNotEmpty() || mostPlayed.isNotEmpty())
                    val currentSongIdState = rememberUpdatedState(currentSongId)
                    val isPlayingState = rememberUpdatedState(isPlaying)
                    val recentSongs = remember(recentlyPlayed) {
                        recentlyPlayed.map { it.song }
                    }
                    val mostSongs = remember(mostPlayed) {
                        mostPlayed.map { it.song }
                    }
                    val onRecentSongClick = remember(recentSongs, onHistorySongClick) {
                        { song: Song -> onHistorySongClick(song, recentSongs) }
                    }
                    val onMostSongClick = remember(mostSongs, onHistorySongClick) {
                        { song: Song -> onHistorySongClick(song, mostSongs) }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 4.dp,
                            bottom = bottomContentPadding.calculateBottomPadding() + 16.dp,
                        ),
                    ) {
                        if (searchQuery.isBlank() && recentlyPlayed.isNotEmpty()) {
                            item(key = "section_recently_played") {
                                PlayHistoryHorizontalSection(
                                    title = "Recently played",
                                    icon = Icons.Rounded.History,
                                    items = recentlyPlayed,
                                    currentSongId = currentSongId,
                                    isPlaying = isPlaying,
                                    showPlayCountBadge = false,
                                    sectionTestTag = "recently_played_section",
                                    cardTestTagPrefix = "recently_played_card",
                                    onSongClick = onRecentSongClick,
                                )
                            }
                        }

                        if (searchQuery.isBlank() && mostPlayed.isNotEmpty()) {
                            item(key = "section_most_played") {
                                PlayHistoryHorizontalSection(
                                    title = "Most played",
                                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                                    items = mostPlayed,
                                    currentSongId = currentSongId,
                                    isPlaying = isPlaying,
                                    showPlayCountBadge = true,
                                    sectionTestTag = "most_played_section",
                                    cardTestTagPrefix = "most_played_card",
                                    onSongClick = onMostSongClick,
                                )
                            }
                        }

                        if (showHistorySections) {
                            item(key = "section_all_songs_header") {
                                Text(
                                    text = "All songs",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(
                                        start = 20.dp,
                                        end = 20.dp,
                                        top = 12.dp,
                                        bottom = 4.dp,
                                    ),
                                )
                            }
                        }

                        items(songs, key = { it.id }) { song ->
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
    }

    if (showSettingsSheet) {
        LibrarySettingsSheet(
            hideShortAudio = hideShortAudio,
            hiddenShortAudioCount = hiddenShortAudioCount,
            fetchLyricsOnline = fetchLyricsOnline,
            lyricsFolderUri = lyricsFolderUri,
            hasPlayHistory = recentlyPlayed.isNotEmpty() || mostPlayed.isNotEmpty(),
            onToggleHideShortAudio = onToggleHideShortAudio,
            onToggleFetchLyricsOnline = onToggleFetchLyricsOnline,
            onSelectLyricsFolderUri = onSelectLyricsFolderUri,
            onClearHistory = onClearHistory,
            onDismiss = { showSettingsSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibrarySettingsSheet(
    hideShortAudio: Boolean,
    hiddenShortAudioCount: Int,
    fetchLyricsOnline: Boolean,
    lyricsFolderUri: String?,
    hasPlayHistory: Boolean,
    onToggleHideShortAudio: (Boolean) -> Unit,
    onToggleFetchLyricsOnline: (Boolean) -> Unit,
    onSelectLyricsFolderUri: (String?) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val lyricsFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { pickedUri ->
        if (pickedUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    pickedUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            if (!lyricsFolderUri.isNullOrBlank() && lyricsFolderUri != pickedUri.toString()) {
                runCatching {
                    context.contentResolver.releasePersistableUriPermission(
                        Uri.parse(lyricsFolderUri),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
            }
            onSelectLyricsFolderUri(pickedUri.toString())
        }
    }

    val folderDisplayLabel = remember(lyricsFolderUri) {
        lyricsFolderUri?.let(::formatLyricsFolderLabel)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "Library Settings",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Customize your library, lyrics sources, and history.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onToggleHideShortAudio(!hideShortAudio) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hide short audio",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Hide tracks shorter than 60 seconds such as voice notes and clips.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (hiddenShortAudioCount > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$hiddenShortAudioCount short track${if (hiddenShortAudioCount == 1) "" else "s"} currently hidden",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Switch(
                        checked = hideShortAudio,
                        onCheckedChange = onToggleHideShortAudio,
                        modifier = Modifier.testTag("hide_short_audio_switch"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onToggleFetchLyricsOnline(!fetchLyricsOnline) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fetch lyrics online",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Automatically look up synced or plain lyrics from LRCLIB and cache them offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Switch(
                        checked = fetchLyricsOnline,
                        onCheckedChange = onToggleFetchLyricsOnline,
                        modifier = Modifier.testTag("fetch_lyrics_online_switch"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        val initialUri = lyricsFolderUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                        lyricsFolderLauncher.launch(initialUri)
                    }
                    .testTag("choose_lyrics_folder_setting"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Choose lyrics folder",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Check .lrc files in this folder first before local or online lookup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (folderDisplayLabel != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Selected: $folderDisplayLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (lyricsFolderUri != null) {
                        IconButton(
                            onClick = {
                                runCatching {
                                    context.contentResolver.releasePersistableUriPermission(
                                        Uri.parse(lyricsFolderUri),
                                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                    )
                                }
                                onSelectLyricsFolderUri(null)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_lyrics_folder_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear lyrics folder",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = "Choose lyrics folder",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(enabled = hasPlayHistory) { showClearHistoryDialog = true }
                    .testTag("clear_history_setting"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Clear history",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (hasPlayHistory) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            },
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (hasPlayHistory) {
                                "Reset Recently played and Most played history."
                            } else {
                                "Your play history is currently empty."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Clear play history",
                        tint = if (hasPlayHistory) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        },
                    )
                }
            }
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear history?") },
            text = {
                Text("This removes all tracks from Recently played and Most played. Your songs and playlists will remain untouched.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearHistoryDialog = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("confirm_clear_history_button"),
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

private fun formatLyricsFolderLabel(uriString: String): String {
    return runCatching {
        val uri = Uri.parse(uriString)
        val treeDocId = DocumentsContract.getTreeDocumentId(uri)
        val afterColon = treeDocId.substringAfter(':', treeDocId)
        afterColon.ifBlank { treeDocId }
    }.getOrElse {
        Uri.decode(uriString).substringAfterLast('/').ifBlank { uriString }
    }
}

@Composable
fun EmptyLibraryState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}
