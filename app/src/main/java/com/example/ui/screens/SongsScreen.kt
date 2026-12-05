package com.example.ui.screens

import com.example.ui.components.formatLongDuration
import com.example.ui.components.formatDuration
import com.example.ui.components.indexLetterOf
import com.example.ui.components.AlphabetScroller
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.foundation.lazy.LazyRow
import com.example.ui.theme.OnLavenderCard
import com.example.ui.theme.LavenderCard
import com.example.ui.components.glassCircle
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.LibrarySortPreferences
import com.example.data.model.PlayedSongItem
import com.example.data.model.Song
import com.example.data.model.songFolderKey
import com.example.data.model.SortOption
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
    onOpenRecentlyPlayed: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    modifier: Modifier = Modifier,
    onPlayMostPlayed: (() -> Unit)? = null,
    onOpenMoreSettings: (() -> Unit)? = null,
    onOpenSearch: (() -> Unit)? = null,
    pendingFolder: String? = null,
    onPendingFolderConsumed: () -> Unit = {},
) {
    var selectedFilter by rememberSaveable { mutableStateOf(HomeFilter.ALL) }
    var selectedGroup by rememberSaveable { mutableStateOf<String?>(null) }
    // "Go to folder" from the song menu opens that folder here
    LaunchedEffect(pendingFolder) {
        if (pendingFolder != null) {
            selectedFilter = HomeFilter.FOLDERS
            selectedGroup = pendingFolder
            onPendingFolderConsumed()
        }
    }
    // Only built when the Folders / Genres chip is open (they walk the whole library)
    val folderGroups = remember(songs, selectedFilter) {
        if (selectedFilter == HomeFilter.FOLDERS) groupSongsByFolder(songs) else emptyMap()
    }
    val genreGroups = remember(songs, selectedFilter) {
        if (selectedFilter == HomeFilter.GENRES) songs.groupBy { it.genre ?: "Unknown genre" }.entries.sortedBy { it.key.lowercase() }.associate { it.key to it.value } else emptyMap()
    }
    val visibleSongs: List<Song> = remember(songs, selectedFilter, selectedGroup, mostPlayed, favoriteIds, folderGroups, genreGroups) {
        when (selectedFilter) {
            HomeFilter.ALL -> songs
            HomeFilter.RECENTLY_ADDED -> songs.sortedByDescending { it.dateAddedSec }.take(200)
            HomeFilter.MOST_PLAYED -> mostPlayed.map { it.song }
            HomeFilter.FAVORITES -> songs.filter { it.id in favoriteIds }
            HomeFilter.FOLDERS -> selectedGroup?.let { folderGroups[it] }.orEmpty()
            HomeFilter.GENRES -> selectedGroup?.let { genreGroups[it] }.orEmpty()
        }
    }
    val showingGroupList = (selectedFilter == HomeFilter.FOLDERS || selectedFilter == HomeFilter.GENRES) &&
        selectedGroup == null

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var isSearchExpanded by rememberSaveable { mutableStateOf(searchQuery.isNotEmpty()) }
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isNotEmpty()) {
            isSearchExpanded = true
        }
    }

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    BackHandler(enabled = selectedGroup != null) {
        selectedGroup = null
    }

    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        // Large title "Songs" + track count + Search, Sort, Overflow icons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Songs",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("songs_title"),
                )
                Spacer(modifier = Modifier.height(2.dp))
                val libraryDurationMs = remember(songs) { songs.sumOf { it.durationMs } }
                val subtitleText = buildString {
                    append("$totalLibraryCount song")
                    if (totalLibraryCount != 1) append("s")
                    if (libraryDurationMs > 0L) append(" · ${formatLongDuration(libraryDurationMs)}")
                    if (isUsingSampleTracks) append(" · Sample")
                }
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = {
                        if (onOpenSearch != null) {
                            onOpenSearch()
                        } else if (isSearchExpanded) {
                            onSearchQueryChange("")
                            isSearchExpanded = false
                        } else {
                            isSearchExpanded = true
                        }
                    },
                    modifier = Modifier
                        .size(42.dp)
                        .glassCircle()
                        .testTag("songs_search_toggle_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = if (isSearchExpanded) "Close search" else "Search songs",
                        tint = if (isSearchExpanded) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }

                Box {
                    IconButton(
                        onClick = { showSortMenu = true },
                        modifier = Modifier
                            .size(42.dp)
                            .glassCircle()
                            .testTag("songs_sort_menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort songs",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                    ) {
                        SortOption.entries.forEach { option ->
                            val selected = sortPreferences.sortOption == option
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                        ),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                },
                                trailingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = if (sortPreferences.sortAscending) {
                                                Icons.Rounded.ArrowUpward
                                            } else {
                                                Icons.Rounded.ArrowDownward
                                            },
                                            contentDescription = if (sortPreferences.sortAscending) {
                                                "Ascending"
                                            } else {
                                                "Descending"
                                            },
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                                onClick = {
                                    onSelectSortOption(option)
                                    showSortMenu = false
                                },
                                modifier = Modifier.testTag("sort_option_${option.name.lowercase()}"),
                            )
                        }
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (sortPreferences.sortAscending) "Ascending" else "Descending",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = if (sortPreferences.sortAscending) {
                                        Icons.Rounded.ArrowUpward
                                    } else {
                                        Icons.Rounded.ArrowDownward
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            onClick = {
                                onToggleSortDirection()
                                showSortMenu = false
                            },
                            modifier = Modifier.testTag("sort_direction_button"),
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier
                            .size(42.dp)
                            .glassCircle()
                            .testTag("songs_overflow_menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Library options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                    ) {
                        DropdownMenuItem(
                            text = { Text("Rescan library") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                onRefreshLibrary()
                            },
                            modifier = Modifier.testTag("refresh_library_button"),
                        )
                        DropdownMenuItem(
                            text = { Text("Settings") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                showSettingsSheet = true
                            },
                            modifier = Modifier.testTag("library_settings_button"),
                        )
                        if (onOpenMoreSettings != null) {
                            DropdownMenuItem(
                                text = { Text("More settings") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenMoreSettings()
                                },
                                modifier = Modifier.testTag("more_settings_button"),
                            )
                        }
                    }
                }
            }
        }

        // Expandable search field
        AnimatedVisibility(
            visible = isSearchExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Filter songs, artists, albums",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocusRequester)
                            .testTag("songs_search_input"),
                    )
                }
                IconButton(
                    onClick = {
                        onSearchQueryChange("")
                        isSearchExpanded = false
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clear_search_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear and close search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Pill buttons under the header: Play (lime) and Shuffle (glass)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onPlayAll,
                enabled = songs.isNotEmpty(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("songs_play_all_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Play",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
            }
            Button(
                onClick = onShuffleAll,
                enabled = songs.isNotEmpty(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("songs_shuffle_all_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Shuffle",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
            }
        }

        // Filter chips: All / Recently added / Most played / Favorites / Folders / Genres
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(HomeFilter.entries.toList(), key = { it.name }) { filter ->
                val selected = filter == selectedFilter
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        )
                        .clickable {
                            selectedFilter = filter
                            selectedGroup = null
                        }
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                        .testTag("home_filter_${filter.name.lowercase()}"),
                ) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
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
                            CircularProgressIndicator(strokeWidth = 2.dp)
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
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = bottomContentPadding,
                    ) {
                        item {
                            Box(modifier = Modifier.fillParentMaxSize()) {
                                EmptyLibraryState(
                                    icon = Icons.Rounded.MusicOff,
                                    title = "No matching tracks",
                                    subtitle = "No songs matched \"$searchQuery\". Try another title or artist.",
                                    actionLabel = "Clear Search",
                                    onAction = {
                                        onSearchQueryChange("")
                                        isSearchExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }
                songs.isEmpty() && hiddenShortAudioCount > 0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = bottomContentPadding,
                    ) {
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
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = bottomContentPadding,
                    ) {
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
                    val showRecentlyPlayedEntry = searchQuery.isBlank() &&
                        (recentlyPlayed.isNotEmpty() || mostPlayed.isNotEmpty())
                    val currentSongIdState = rememberUpdatedState(currentSongId)
                    val isPlayingState = rememberUpdatedState(isPlaying)
                    val songListState = rememberLazyListState()
                    val listScope = rememberCoroutineScope()

                    // A–Z jump strip for long lists sorted by title or artist
                    val byArtist = sortPreferences.sortOption == SortOption.ARTIST
                    val showAlphabet = !showingGroupList && visibleSongs.size > 30 &&
                        sortPreferences.sortOption != SortOption.DATE_ADDED &&
                        selectedFilter == HomeFilter.ALL
                    val alphabet = remember(visibleSongs, byArtist, showAlphabet) {
                        if (!showAlphabet) emptyList() else visibleSongs
                            .map { indexLetterOf(if (byArtist) it.artist else it.title) }
                            .distinct()
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = songListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            bottom = bottomContentPadding.calculateBottomPadding() + 16.dp,
                        ),
                    ) {
                        if (selectedGroup != null) {
                            item(key = "group_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedGroup = null }
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = selectedGroup?.substringAfterLast('/')?.ifBlank { selectedGroup } ?: "",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${visibleSongs.size}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (showingGroupList) {
                            val groups: List<Pair<String, Int>> = if (selectedFilter == HomeFilter.FOLDERS) {
                                folderGroups.map { it.key to it.value.size }
                            } else {
                                genreGroups.map { it.key to it.value.size }
                            }
                            items(groups, key = { "group_${it.first}" }) { (name, count) ->
                                GroupRow(
                                    name = name,
                                    count = count,
                                    isFolder = selectedFilter == HomeFilter.FOLDERS,
                                    onClick = { selectedGroup = name },
                                )
                            }
                        }

                        if (selectedFilter == HomeFilter.ALL && searchQuery.isBlank() && mostPlayed.isNotEmpty() && onPlayMostPlayed != null) {
                            item(key = "card_on_repeat") {
                                OnRepeatCard(
                                    songCount = mostPlayed.size,
                                    topTitle = mostPlayed.first().song.title,
                                    onClick = onPlayMostPlayed,
                                )
                            }
                        }

                        if (showRecentlyPlayedEntry && selectedFilter == HomeFilter.ALL) {
                            item(key = "entry_recently_played") {
                                RecentlyPlayedEntryRow(
                                    count = recentlyPlayed.size,
                                    latestTitle = recentlyPlayed.firstOrNull()?.song?.title,
                                    onClick = onOpenRecentlyPlayed,
                                )
                            }
                        }

                        items(if (showingGroupList) emptyList() else visibleSongs, key = { it.id }) { song ->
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
                                trailingText = formatDuration(song.durationMs),
                                modifier = Modifier.padding(end = if (showAlphabet) 18.dp else 0.dp),
                            )
                        }
                    }

                    if (showAlphabet) {
                        AlphabetScroller(
                            letters = alphabet,
                            onLetterSelected = { letter ->
                                val target = visibleSongs.indexOfFirst {
                                    indexLetterOf(if (byArtist) it.artist else it.title) == letter
                                }
                                if (target >= 0) {
                                    // Items above the songs (cards, headers) shift the index
                                    val visible = songListState.layoutInfo.visibleItemsInfo
                                    val songIndexById = visibleSongs.withIndex().associate { it.value.id to it.index }
                                    val prefix = visible.firstNotNullOfOrNull { info ->
                                        (info.key as? String)?.let { songIndexById[it] }?.let { info.index - it }
                                    } ?: 0
                                    listScope.launch { songListState.scrollToItem(target + prefix) }
                                }
                            },
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 2.dp, bottom = bottomContentPadding.calculateBottomPadding() / 2),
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

@Composable
private fun OnRepeatCard(
    songCount: Int,
    topTitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(LavenderCard)
            .clickable(onClick = onClick)
            .padding(20.dp)
            .testTag("on_repeat_card"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "On repeat",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = OnLavenderCard,
            )
            Text(
                text = "Your $songCount most played · starting with $topTitle",
                style = MaterialTheme.typography.bodySmall,
                color = OnLavenderCard.copy(alpha = 0.7f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(OnLavenderCard),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Play most played",
                tint = LavenderCard,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun RecentlyPlayedEntryRow(
    count: Int,
    latestTitle: String?,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("recently_played_entry"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Recently played",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val subtitle = when {
                    latestTitle != null && count > 1 -> "$latestTitle · $count tracks"
                    latestTitle != null -> latestTitle
                    else -> "View listening history"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open recently played",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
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
        containerColor = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(
                    text = "Library Settings",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Customize your library, lyrics sources, and history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(top = 8.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleHideShortAudio(!hideShortAudio) }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hide short audio",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Hide tracks shorter than 60 seconds such as voice notes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (hiddenShortAudioCount > 0) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$hiddenShortAudioCount short track${if (hiddenShortAudioCount == 1) "" else "s"} hidden",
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

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleFetchLyricsOnline(!fetchLyricsOnline) }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Fetch lyrics online",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Look up synced or plain lyrics from LRCLIB and cache offline.",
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

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val initialUri = lyricsFolderUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
                        lyricsFolderLauncher.launch(initialUri)
                    }
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .testTag("choose_lyrics_folder_setting"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Choose lyrics folder",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Check .lrc files in this folder first before local or online lookup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (folderDisplayLabel != null) {
                        Spacer(modifier = Modifier.height(2.dp))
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

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = hasPlayHistory) { showClearHistoryDialog = true }
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .testTag("clear_history_setting"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Clear history",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = if (hasPlayHistory) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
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
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = MaterialTheme.colorScheme.background,
            tonalElevation = 0.dp,
            title = { Text("Clear history?") },
            text = {
                Text("This removes all tracks from Recently played and Most played. Your songs and playlists will remain untouched.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryDialog = false
                        onClearHistory()
                    },
                    modifier = Modifier.testTag("confirm_clear_history_button"),
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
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
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

private enum class HomeFilter(val label: String) {
    ALL("All"),
    RECENTLY_ADDED("Recently added"),
    MOST_PLAYED("Most played"),
    FAVORITES("Favorites"),
    FOLDERS("Folders"),
    GENRES("Genres"),
}

/** Groups songs by the folder they are stored in (e.g. "Music/Ed Sheeran"). */
private fun groupSongsByFolder(songs: List<Song>): Map<String, List<Song>> {
    return songs.groupBy(::songFolderKey).entries.sortedBy { it.key.lowercase() }.associate { it.key to it.value }
}

@Composable
private fun GroupRow(
    name: String,
    count: Int,
    isFolder: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isFolder) Icons.Rounded.Folder else Icons.Rounded.Category,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name.substringAfterLast('/').ifBlank { name },
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (isFolder) "$name · $count songs" else "$count songs",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
