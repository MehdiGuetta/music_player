package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AlbumGroup
import com.example.data.model.ArtistGroup
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.LocalOpenSongMenu
import com.example.ui.components.SongRowItem
import com.example.ui.theme.SurfaceOutlineSolid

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

private sealed interface BestMatch {
    val score: Int

    data class Track(val song: Song, override val score: Int) : BestMatch
    data class Album(val album: AlbumGroup, override val score: Int) : BestMatch
    data class Artist(val artist: ArtistGroup, override val score: Int) : BestMatch
}

private val GenreCardPalettes = listOf(
    Color(0xFF3E2960) to Color(0xFF211538),
    Color(0xFF1F4B3C) to Color(0xFF102A21),
    Color(0xFF563218) to Color(0xFF2C190B),
    Color(0xFF1D3E5E) to Color(0xFF0E2033),
    Color(0xFF5A2338) to Color(0xFF2E101C),
    Color(0xFF3A441D) to Color(0xFF1E240D),
)

private val whitespaceRegex = Regex("\\s+")

private fun scoreTextMatch(primary: String, secondary: String, fullQuery: String, terms: List<String>): Int? {
    val p = primary.lowercase()
    val s = secondary.lowercase()
    val combined = "$p $s"
    if (!terms.all { combined.contains(it) }) return null
    return when {
        p == fullQuery -> 120
        p.startsWith(fullQuery) -> 95
        p.contains(fullQuery) -> 75
        s == fullQuery -> 65
        s.startsWith(fullQuery) -> 55
        s.contains(fullQuery) -> 45
        terms.all { p.contains(it) } -> 35
        else -> 20
    }
}

private fun scoreSongMatch(song: Song, fullQuery: String, terms: List<String>): Int? {
    val title = song.title.lowercase()
    val artist = song.artist.lowercase()
    val album = song.album.lowercase()
    val albumArtist = song.albumArtist?.lowercase().orEmpty()
    val genre = song.genre?.lowercase().orEmpty()
    val haystack = "$title $artist $album $albumArtist $genre"
    if (!terms.all { haystack.contains(it) }) return null
    return when {
        title == fullQuery -> 120
        title.startsWith(fullQuery) -> 95
        title.contains(fullQuery) -> 75
        artist == fullQuery || album == fullQuery -> 62
        artist.startsWith(fullQuery) || album.startsWith(fullQuery) -> 52
        artist.contains(fullQuery) || album.contains(fullQuery) || albumArtist.contains(fullQuery) -> 40
        genre.contains(fullQuery) -> 30
        terms.all { title.contains(it) } -> 35
        else -> 18
    }
}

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
    val openSongMenu = LocalOpenSongMenu.current

    BackHandler(enabled = openGroupName != null) {
        openGroupName = null
    }

    LaunchedEffect(Unit) {
        if (initialQuery.isBlank()) runCatching { focusRequester.requestFocus() }
    }

    val songsById = remember(allSongs) { allSongs.associateBy { it.id } }
    val q = query.trim().lowercase()
    val terms = remember(q) { q.split(whitespaceRegex).filter { it.isNotBlank() } }

    val scoredSongs = remember(q, terms, allSongs) {
        if (q.isEmpty()) {
            allSongs.map { it to 0 }
        } else {
            allSongs.mapNotNull { song ->
                scoreSongMatch(song, q, terms)?.let { song to it }
            }.sortedWith(compareByDescending<Pair<Song, Int>> { it.second }.thenBy { it.first.title.lowercase() })
        }
    }
    val songResults = remember(scoredSongs) { scoredSongs.map { it.first } }

    val scoredAlbums = remember(q, terms, albums) {
        if (q.isEmpty()) {
            albums.map { it to 0 }
        } else {
            albums.mapNotNull { album ->
                scoreTextMatch(album.name, album.artist, q, terms)?.let { album to it }
            }.sortedWith(compareByDescending<Pair<AlbumGroup, Int>> { it.second }.thenBy { it.first.name.lowercase() })
        }
    }
    val albumResults = remember(scoredAlbums) { scoredAlbums.map { it.first } }

    val scoredArtists = remember(q, terms, artists) {
        if (q.isEmpty()) {
            artists.map { it to 0 }
        } else {
            artists.mapNotNull { artist ->
                scoreTextMatch(artist.name, "", q, terms)?.let { artist to it }
            }.sortedWith(compareByDescending<Pair<ArtistGroup, Int>> { it.second }.thenBy { it.first.name.lowercase() })
        }
    }
    val artistResults = remember(scoredArtists) { scoredArtists.map { it.first } }

    val albumArtistGroups = remember(allSongs) {
        allSongs.groupBy { it.albumArtist?.takeIf { aa -> aa.isNotBlank() } ?: it.artist }
            .map { NamedGroup(it.key, it.value) }
            .sortedBy { it.name.lowercase() }
    }
    val genreGroups = remember(allSongs) {
        allSongs.groupBy { it.genre?.takeIf { g -> g.isNotBlank() } ?: "Unknown genre" }
            .map { NamedGroup(it.key, it.value) }
            .sortedBy { it.name.lowercase() }
    }
    val albumArtistResults = remember(q, terms, albumArtistGroups) {
        if (q.isEmpty()) {
            albumArtistGroups
        } else {
            albumArtistGroups.mapNotNull { g ->
                scoreTextMatch(g.name, "", q, terms)?.let { g to it }
            }.sortedWith(compareByDescending<Pair<NamedGroup, Int>> { it.second }.thenBy { it.first.name.lowercase() })
                .map { it.first }
        }
    }
    val genreResults = remember(q, terms, genreGroups) {
        if (q.isEmpty()) {
            genreGroups
        } else {
            genreGroups.mapNotNull { g ->
                scoreTextMatch(g.name, "", q, terms)?.let { g to it }
            }.sortedWith(compareByDescending<Pair<NamedGroup, Int>> { it.second }.thenBy { it.first.name.lowercase() })
                .map { it.first }
        }
    }
    val playlistResults = remember(q, terms, playlists) {
        if (q.isEmpty()) {
            playlists
        } else {
            playlists.mapNotNull { p ->
                scoreTextMatch(p.name, "", q, terms)?.let { p to it }
            }.sortedWith(compareByDescending<Pair<Playlist, Int>> { it.second }.thenBy { it.first.name.lowercase() })
                .map { it.first }
        }
    }

    val bestMatch = remember(q, scoredSongs, scoredAlbums, scoredArtists) {
        if (q.isEmpty()) {
            null
        } else {
            val candidates = buildList<BestMatch> {
                scoredSongs.firstOrNull()?.let { add(BestMatch.Track(it.first, it.second)) }
                scoredArtists.firstOrNull()?.let { add(BestMatch.Artist(it.first, it.second + 1)) }
                scoredAlbums.firstOrNull()?.let { add(BestMatch.Album(it.first, it.second)) }
            }
            candidates.maxByOrNull { it.score }
        }
    }

    val openGroup = remember(openGroupName, openGroupIsGenre, albumArtistGroups, genreGroups) {
        openGroupName?.let { name ->
            (if (openGroupIsGenre) genreGroups else albumArtistGroups).firstOrNull { it.name == name }
        }
    }

    fun saveRecent(text: String) {
        if (text.isNotBlank()) onSaveRecentSearch(text.trim())
    }

    fun tabCount(item: SearchTab): Int? = if (q.isEmpty()) {
        null
    } else {
        when (item) {
            SearchTab.ALL -> null
            SearchTab.SONGS -> songResults.size
            SearchTab.ALBUMS -> albumResults.size
            SearchTab.ARTISTS -> artistResults.size
            SearchTab.ALBUM_ARTISTS -> albumArtistResults.size
            SearchTab.GENRES -> genreResults.size
            SearchTab.PLAYLISTS -> playlistResults.size
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        // Solid, modern search header (no liquid glass)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (openGroupName != null) openGroupName = null else onBack()
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("search_back_button"),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(
                        BorderStroke(
                            width = 1.dp,
                            color = if (q.isNotEmpty()) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else SurfaceOutlineSolid,
                        ),
                        shape = RoundedCornerShape(percent = 50),
                    )
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            "Search songs, albums, artists…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            openGroupName = null
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium,
                        ),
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
                    IconButton(
                        onClick = {
                            query = ""
                            openGroupName = null
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("search_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Scrollable category tabs with optional live match counts
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(SearchTab.entries.toList(), key = { it.name }) { item ->
                val selected = item == tab
                val count = tabCount(item)
                val label = if (count != null && count > 0) "${item.label} · $count" else item.label
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        )
                        .border(
                            BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else SurfaceOutlineSolid,
                            ),
                            CircleShape,
                        )
                        .clickable {
                            tab = item
                            openGroupName = null
                        }
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                        .testTag("search_tab_${item.name.lowercase()}"),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        val listPadding = PaddingValues(
            top = 6.dp,
            bottom = bottomContentPadding.calculateBottomPadding() + 24.dp,
        )

        when {
            // Songs of an opened album artist / genre
            openGroup != null -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("search_group_songs"),
                contentPadding = listPadding,
            ) {
                item(key = "group_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openGroupName = null }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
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
                        Text(
                            "${openGroup.songs.size} song${if (openGroup.songs.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                songItems(
                    songs = openGroup.songs,
                    currentSongId = currentSongId,
                    isPlaying = isPlaying,
                    favoriteIds = favoriteIds,
                    onPlaySong = onPlaySong,
                    onToggleFavorite = onToggleFavorite,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylist = onAddToPlaylist,
                )
            }

            // Recent searches + rich 2-column Browse genres grid when query is empty on All tab
            q.isEmpty() && tab == SearchTab.ALL -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("search_home"),
                contentPadding = listPadding,
            ) {
                if (recentSearches.isNotEmpty()) {
                    item(key = "recent_header") {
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
                                "Clear all",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onClearRecentSearches)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("search_clear_recent"),
                            )
                        }
                    }
                    items(recentSearches, key = { "recent_$it" }) { recent ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    query = recent
                                    saveRecent(recent)
                                    focusManager.clearFocus()
                                }
                                .padding(start = 20.dp, end = 8.dp, top = 2.dp, bottom = 2.dp)
                                .testTag("recent_search_item"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = recent,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onRemoveRecentSearch(recent) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Remove recent search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                } else {
                    item(key = "search_prompt") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .border(BorderStroke(1.dp, SurfaceOutlineSolid), RoundedCornerShape(20.dp))
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Find music in your library",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    "Search by song, artist, album, or genre. Tap and hold any song for options.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (genreGroups.isNotEmpty()) {
                    item(key = "browse_genres_header") {
                        Text(
                            "Browse genres",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
                        )
                    }
                    val genreRows = genreGroups.chunked(2)
                    items(genreRows, key = { pair -> pair.joinToString("_") { it.name } }) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEachIndexed { idx, genre ->
                                val globalIdx = genreGroups.indexOf(genre).coerceAtLeast(idx)
                                val palette = GenreCardPalettes[globalIdx % GenreCardPalettes.size]
                                GenreTileCard(
                                    genre = genre,
                                    colors = palette,
                                    onClick = {
                                        tab = SearchTab.GENRES
                                        openGroupIsGenre = true
                                        openGroupName = genre.name
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("search_results"),
                contentPadding = listPadding,
            ) {
                val showAll = tab == SearchTab.ALL && q.isNotEmpty()
                val limit = if (showAll) 5 else Int.MAX_VALUE
                val nothingFound = when (tab) {
                    SearchTab.ALL -> q.isNotEmpty() &&
                        songResults.isEmpty() &&
                        albumResults.isEmpty() &&
                        artistResults.isEmpty() &&
                        albumArtistResults.isEmpty() &&
                        genreResults.isEmpty() &&
                        playlistResults.isEmpty()
                    SearchTab.SONGS -> songResults.isEmpty()
                    SearchTab.ALBUMS -> albumResults.isEmpty()
                    SearchTab.ARTISTS -> artistResults.isEmpty()
                    SearchTab.ALBUM_ARTISTS -> albumArtistResults.isEmpty()
                    SearchTab.GENRES -> genreResults.isEmpty()
                    SearchTab.PLAYLISTS -> playlistResults.isEmpty()
                }

                if (nothingFound) {
                    item(key = "nothing_found") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 56.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Text(
                                text = if (q.isNotEmpty()) "No matches for \"$query\"" else "Nothing in ${tab.label.lowercase()}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Try a shorter keyword, artist name, or switch category tabs above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            if (q.isNotEmpty()) {
                                Button(
                                    onClick = { query = "" },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                ) {
                                    Text("Clear search", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Best match highlight in All tab (Song, Artist, or Album)
                if (showAll && bestMatch != null) {
                    item(key = "top_result") {
                        BestMatchCard(
                            match = bestMatch,
                            onPlaySong = { song ->
                                saveRecent(query)
                                onPlaySong(song, songResults)
                            },
                            onLongPressSong = openSongMenu?.let { cb -> { song -> cb(song, null) } },
                            onOpenAlbum = { album ->
                                saveRecent(query)
                                onOpenAlbum(album)
                            },
                            onOpenArtist = { artist ->
                                saveRecent(query)
                                onOpenArtist(artist)
                            },
                        )
                    }
                }

                if ((showAll || tab == SearchTab.SONGS) && songResults.isNotEmpty()) {
                    if (showAll) {
                        item(key = "h_songs") { ResultHeader("Songs", songResults.size) { tab = SearchTab.SONGS } }
                    }
                    songItems(
                        songs = songResults.take(limit),
                        currentSongId = currentSongId,
                        isPlaying = isPlaying,
                        favoriteIds = favoriteIds,
                        onPlaySong = { song, _ ->
                            saveRecent(query)
                            onPlaySong(song, songResults)
                        },
                        onToggleFavorite = onToggleFavorite,
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        onAddToPlaylist = onAddToPlaylist,
                    )
                }

                if ((showAll || tab == SearchTab.ALBUMS) && albumResults.isNotEmpty()) {
                    if (showAll) {
                        item(key = "h_albums") { ResultHeader("Albums", albumResults.size) { tab = SearchTab.ALBUMS } }
                    }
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
                    if (showAll) {
                        item(key = "h_artists") { ResultHeader("Artists", artistResults.size) { tab = SearchTab.ARTISTS } }
                    }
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
                        ResultRow(
                            title = group.name,
                            subtitle = "Album artist · ${group.songs.size} songs",
                            song = group.songs.first(),
                            roundArtwork = true,
                        ) {
                            saveRecent(query)
                            openGroupIsGenre = false
                            openGroupName = group.name
                        }
                    }
                }

                if ((showAll || tab == SearchTab.GENRES) && genreResults.isNotEmpty()) {
                    if (showAll) {
                        item(key = "h_genres") { ResultHeader("Genres", genreResults.size) { tab = SearchTab.GENRES } }
                    }
                    items(genreResults.take(limit), key = { "genre_${it.name}" }) { group ->
                        ResultRow(
                            title = group.name,
                            subtitle = "Genre · ${group.songs.size} songs",
                            song = group.songs.first(),
                            roundArtwork = false,
                        ) {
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
                        val cover = playlist.songIds.firstNotNullOfOrNull { songsById[it] }
                        if (cover != null) {
                            ResultRow(
                                title = playlist.name,
                                subtitle = "Playlist · ${playlist.songIds.size} songs",
                                song = cover,
                                roundArtwork = false,
                            ) {
                                saveRecent(query)
                                onOpenPlaylist(playlist)
                            }
                        } else {
                            IconResultRow(
                                title = playlist.name,
                                subtitle = "Playlist · ${playlist.songIds.size} songs",
                                icon = Icons.AutoMirrored.Rounded.QueueMusic,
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
}

@Composable
private fun GenreTileCard(
    genre: NamedGroup,
    colors: Pair<Color, Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(82.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(colors.first, colors.second)))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("search_genre_chip_${genre.name.lowercase().replace(' ', '_')}"),
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.14f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(42.dp),
        )
        Column(modifier = Modifier.align(Alignment.TopStart)) {
            Text(
                text = genre.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${genre.songs.size} track${if (genre.songs.size == 1) "" else "s"}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BestMatchCard(
    match: BestMatch,
    onPlaySong: (Song) -> Unit,
    onLongPressSong: ((Song) -> Unit)?,
    onOpenAlbum: (AlbumGroup) -> Unit,
    onOpenArtist: (ArtistGroup) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val (coverSong, title, subtitle, badgeLabel, isCircle) = when (match) {
        is BestMatch.Track -> Tuple5(match.song, match.song.title, "${match.song.artist} · ${match.song.album}", "TOP SONG", false)
        is BestMatch.Artist -> Tuple5(match.artist.coverSong, match.artist.name, "${match.artist.songs.size} tracks", "TOP ARTIST", true)
        is BestMatch.Album -> Tuple5(match.album.coverSong, match.album.name, "${match.album.artist} · ${match.album.songs.size} tracks", "TOP ALBUM", false)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "Top result",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(BorderStroke(1.dp, SurfaceOutlineSolid), RoundedCornerShape(22.dp))
                .combinedClickable(
                    onClick = {
                        when (match) {
                            is BestMatch.Track -> onPlaySong(match.song)
                            is BestMatch.Artist -> onOpenArtist(match.artist)
                            is BestMatch.Album -> onOpenAlbum(match.album)
                        }
                    },
                    onLongClick = if (match is BestMatch.Track && onLongPressSong != null) {
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPressSong(match.song)
                        }
                    } else {
                        null
                    },
                )
                .padding(14.dp)
                .testTag("search_top_result"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumArtwork(
                song = coverSong,
                modifier = Modifier.size(64.dp),
                shape = if (isCircle) CircleShape else RoundedCornerShape(14.dp),
                iconSize = 26.dp,
                artworkSize = 128.dp,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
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
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (match is BestMatch.Album) Icons.Rounded.Album else Icons.Rounded.PlayArrow,
                    contentDescription = "Open top result",
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

private data class Tuple5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)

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
        if (count > 5) {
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
            artworkSize = 104.dp,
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
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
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
