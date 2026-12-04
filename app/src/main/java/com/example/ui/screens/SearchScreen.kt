package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AlbumGroup
import com.example.data.model.ArtistGroup
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.SongRowItem
import com.example.ui.components.glassSurface

enum class SearchTab(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    ALBUM_ARTISTS("Album artists"),
    GENRES("Genres"),
    PLAYLISTS("Playlists"),
}

private data class NamedGroup(val name: String, val songs: List<Song>)

@Composable
fun SearchScreen(
    initialQuery: String,
    initialTab: SearchTab,
    allSongs: List<Song>,
    albums: List<AlbumGroup>,
    artists: List<ArtistGroup>,
    playlists: List<Playlist>,
    recentSearches: List<String>,
    currentSongId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    bottomContentPadding: PaddingValues,
    onBack: () -> Unit,
    onPlaySong: (song: Song, queue: List<Song>) -> Unit,
    onOpenAlbum: (AlbumGroup) -> Unit,
    onOpenArtist: (ArtistGroup) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onSaveRecentSearch: (String) -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var openGroupName by rememberSaveable { mutableStateOf<String?>(null) }
    var openGroupIsGenre by rememberSaveable { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        if (initialQuery.isBlank()) runCatching { focusRequester.requestFocus() }
    }

    val q = query.trim().lowercase()
    val songResults = remember(q, allSongs) {
        if (q.isEmpty()) emptyList() else allSongs.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q)
        }
    }
    val albumResults = remember(q, albums) {
        if (q.isEmpty()) emptyList() else albums.filter { it.name.lowercase().contains(q) || it.artist.lowercase().contains(q) }
    }
    val artistResults = remember(q, artists) {
        if (q.isEmpty()) emptyList() else artists.filter { it.name.lowercase().contains(q) }
    }
    val albumArtistGroups = remember(allSongs) {
        allSongs.groupBy { it.albumArtist ?: it.artist }
            .map { NamedGroup(it.key, it.value) }
            .sortedBy { it.name.lowercase() }
    }
    val genreGroups = remember(allSongs) {
        allSongs.groupBy { it.genre ?: "Unknown genre" }
            .map { NamedGroup(it.key, it.value) }
            .sortedBy { it.name.lowercase() }
    }
    val albumArtistResults = remember(q, albumArtistGroups) {
        if (q.isEmpty()) emptyList() else albumArtistGroups.filter { it.name.lowercase().contains(q) }
    }
    val genreResults = remember(q, genreGroups) {
        if (q.isEmpty()) emptyList() else genreGroups.filter { it.name.lowercase().contains(q) }
    }
    val playlistResults = remember(q, playlists) {
        if (q.isEmpty()) emptyList() else playlists.filter { it.name.lowercase().contains(q) }
    }
    val openGroup = remember(openGroupName, openGroupIsGenre, albumArtistGroups, genreGroups) {
        openGroupName?.let { name ->
            (if (openGroupIsGenre) genreGroups else albumArtistGroups).firstOrNull { it.name == name }
        }
    }

    fun saveRecent(text: String) {
        if (text.isNotBlank()) onSaveRecentSearch(text)
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Search field
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("search_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .glassSurface(RoundedCornerShape(percent = 50))
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            "Songs, albums, artists, genres…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            openGroupName = null
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            saveRecent(query)
                            focusManager.clearFocus()
                        }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("search_field"),
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable {
                                query = ""
                                openGroupName = null
                            },
                    )
                }
            }
        }

        // Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(SearchTab.entries.toList(), key = { it.name }) { item ->
                val selected = item == tab
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        )
                        .clickable {
                            tab = item
                            openGroupName = null
                        }
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                        .testTag("search_tab_${item.name.lowercase()}"),
                ) {
                    Text(
                        item.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        val listPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding.calculateBottomPadding() + 16.dp)

        when {
            // Recent searches when nothing is typed
            q.isEmpty() && openGroup == null -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = listPadding,
            ) {
                if (recentSearches.isEmpty()) {
                    item {
                        Text(
                            "Search your music. Recent searches show up here.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Recent searches",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "Clear",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onClearRecentSearches)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("search_clear_recent"),
                            )
                        }
                    }
                    items(recentSearches, key = { "recent_$it" }) { recent ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { query = recent }
                                .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(recent, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onRemoveRecentSearch(recent) }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Remove",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Songs of an opened album artist / genre
            openGroup != null -> LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = listPadding) {
                item(key = "group_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openGroupName = null }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to results",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            openGroup.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.weight(1f),
                        )
                        Text("${openGroup.songs.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                songItems(openGroup.songs, currentSongId, isPlaying, favoriteIds, onPlaySong, onToggleFavorite, onPlayNext, onAddToQueue, onAddToPlaylist)
            }

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("search_results"),
                contentPadding = listPadding,
            ) {
                val showAll = tab == SearchTab.ALL
                val limit = if (showAll) 4 else Int.MAX_VALUE
                val nothingFound = songResults.isEmpty() && albumResults.isEmpty() && artistResults.isEmpty() &&
                    albumArtistResults.isEmpty() && genreResults.isEmpty() && playlistResults.isEmpty()

                if (nothingFound) {
                    item {
                        Text(
                            "Nothing found for \"$query\"",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                }

                if ((showAll || tab == SearchTab.SONGS) && songResults.isNotEmpty()) {
                    if (showAll) item(key = "h_songs") { ResultHeader("Songs", songResults.size) { tab = SearchTab.SONGS } }
                    songItems(
                        songResults.take(limit),
                        currentSongId,
                        isPlaying,
                        favoriteIds,
                        { song, _ ->
                            saveRecent(query)
                            onPlaySong(song, songResults)
                        },
                        onToggleFavorite,
                        onPlayNext,
                        onAddToQueue,
                        onAddToPlaylist,
                    )
                }
                if ((showAll || tab == SearchTab.ALBUMS) && albumResults.isNotEmpty()) {
                    if (showAll) item(key = "h_albums") { ResultHeader("Albums", albumResults.size) { tab = SearchTab.ALBUMS } }
                    items(albumResults.take(limit), key = { "album_${it.key}" }) { album ->
                        ResultRow(
                            title = album.name,
                            subtitle = "Album · ${album.artist} · ${album.songs.size} songs",
                            song = album.coverSong,
                            roundArtwork = false,
                        ) {
                            saveRecent(query)
                            onOpenAlbum(album)
                        }
                    }
                }
                if ((showAll || tab == SearchTab.ARTISTS) && artistResults.isNotEmpty()) {
                    if (showAll) item(key = "h_artists") { ResultHeader("Artists", artistResults.size) { tab = SearchTab.ARTISTS } }
                    items(artistResults.take(limit), key = { "artist_${it.key}" }) { artist ->
                        ResultRow(
                            title = artist.name,
                            subtitle = "Artist · ${artist.songs.size} songs",
                            song = artist.coverSong,
                            roundArtwork = true,
                        ) {
                            saveRecent(query)
                            onOpenArtist(artist)
                        }
                    }
                }
                if ((showAll || tab == SearchTab.ALBUM_ARTISTS) && albumArtistResults.isNotEmpty()) {
                    if (showAll) {
                        item(key = "h_album_artists") {
                            ResultHeader("Album artists", albumArtistResults.size) { tab = SearchTab.ALBUM_ARTISTS }
                        }
                    }
                    items(albumArtistResults.take(limit), key = { "aa_${it.name}" }) { group ->
                        IconResultRow(group.name, "Album artist · ${group.songs.size} songs", Icons.Rounded.PersonPin) {
                            saveRecent(query)
                            openGroupIsGenre = false
                            openGroupName = group.name
                        }
                    }
                }
                if ((showAll || tab == SearchTab.GENRES) && genreResults.isNotEmpty()) {
                    if (showAll) item(key = "h_genres") { ResultHeader("Genres", genreResults.size) { tab = SearchTab.GENRES } }
                    items(genreResults.take(limit), key = { "genre_${it.name}" }) { group ->
                        IconResultRow(group.name, "Genre · ${group.songs.size} songs", Icons.Rounded.Category) {
                            saveRecent(query)
                            openGroupIsGenre = true
                            openGroupName = group.name
                        }
                    }
                }
                if ((showAll || tab == SearchTab.PLAYLISTS) && playlistResults.isNotEmpty()) {
                    if (showAll) {
                        item(key = "h_playlists") { ResultHeader("Playlists", playlistResults.size) { tab = SearchTab.PLAYLISTS } }
                    }
                    items(playlistResults.take(limit), key = { "pl_${it.id}" }) { playlist ->
                        IconResultRow(
                            playlist.name,
                            "Playlist · ${playlist.songIds.size} songs",
                            Icons.AutoMirrored.Rounded.QueueMusic,
                        ) {
                            saveRecent(query)
                            onOpenPlaylist(playlist)
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.songItems(
    songs: List<Song>,
    currentSongId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
) {
    items(songs, key = { "song_${it.id}" }) { song ->
        SongRowItem(
            song = song,
            isActive = song.id == currentSongId,
            isPlaying = song.id == currentSongId && isPlaying,
            isFavorite = song.id in favoriteIds,
            onClick = { onPlaySong(it, songs) },
            onToggleFavorite = onToggleFavorite,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
        )
    }
}

@Composable
private fun ResultHeader(title: String, count: Int, onSeeAll: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            modifier = Modifier.weight(1f),
        )
        if (count > 4) {
            Text(
                "See all $count",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onSeeAll)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun ResultRow(
    title: String,
    subtitle: String,
    song: Song,
    roundArtwork: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArtwork(
            song = song,
            modifier = Modifier.size(52.dp),
            shape = if (roundArtwork) CircleShape else RoundedCornerShape(14.dp),
            iconSize = 22.dp,
            artworkSize = 52.dp,
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun IconResultRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
