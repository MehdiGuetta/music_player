package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.data.model.AlbumCandidate
import com.example.data.model.AlbumInfo
import com.example.data.model.AlbumInfoSearchState
import com.example.data.model.AlbumTrackInfo
import com.example.data.model.formattedReleaseDate
import com.example.data.model.label
import com.example.data.model.missingTracks
import com.example.data.model.releaseYear
import com.example.ui.components.AlbumInfoSearchSheet
import com.example.data.model.AlbumGroup
import com.example.data.model.Song
import com.example.data.model.genres
import com.example.data.model.organizeAlbumDiscs
import com.example.data.model.songFolderKey
import com.example.data.model.totalDurationMs
import com.example.data.model.year
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.SongRowItem
import com.example.ui.components.formatDuration
import com.example.ui.components.formatLongDuration
import com.example.ui.components.glassCircle
import com.example.ui.components.rememberArtworkColor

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
    moreByArtist: List<AlbumGroup> = emptyList(),
    onOpenAlbum: (AlbumGroup) -> Unit = {},
    onOpenArtist: (() -> Unit)? = null,
    onQueueAll: (() -> Unit)? = null,
    onPlayAllNext: (() -> Unit)? = null,
    albumInfo: AlbumInfo? = null,
    albumInfoSearch: AlbumInfoSearchState = AlbumInfoSearchState(),
    onSearchAlbumInfo: ((String) -> Unit)? = null,
    onChooseAlbumInfo: ((AlbumCandidate) -> Unit)? = null,
    onClearAlbumInfo: (() -> Unit)? = null,
    onCloseAlbumInfoSearch: () -> Unit = {},
) {
    val totalDurationMs = remember(album.songs) { album.totalDurationMs }
    val tagYear = remember(album.songs) { album.year }
    val tagGenres = remember(album.songs) { album.genres }
    // Fetched details win over the file tags (which are often wrong, like "1970")
    val year = albumInfo?.releaseYear ?: tagYear
    val genres = remember(tagGenres, albumInfo?.genre) {
        val fetched = albumInfo?.genre
        if (fetched != null && tagGenres.none { it.equals(fetched, ignoreCase = true) }) listOf(fetched) + tagGenres else tagGenres
    }
    val missingTracks = remember(albumInfo, album.songs) { albumInfo?.missingTracks(album.songs).orEmpty() }
    var showInfoSheet by rememberSaveable { mutableStateOf(false) }
    // Close the picker once the chosen album's details have been saved
    LaunchedEffect(albumInfo?.fetchedAt) { showInfoSheet = false }
    val openInfoSheet: (() -> Unit)? = if (onSearchAlbumInfo != null && onChooseAlbumInfo != null) {
        { showInfoSheet = true }
    } else {
        null
    }
    val discGroups = remember(album.songs, album.discGroups) {
        album.discGroups.ifEmpty { organizeAlbumDiscs(album.songs).discGroups }
    }
    val showDiscHeaders = discGroups.size > 1
    val currentSongIdState = rememberUpdatedState(currentSongId)
    val isPlayingState = rememberUpdatedState(isPlaying)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("album_detail_song_list"),
        contentPadding = PaddingValues(bottom = bottomContentPadding.calculateBottomPadding() + 24.dp),
    ) {
        item(key = "album_header") {
            AlbumHero(
                album = album,
                year = year,
                genres = genres,
                totalDurationMs = totalDurationMs,
                discCount = discGroups.size,
                onBack = onBack,
                onPlayAll = onPlayAll,
                onShuffleAll = onShuffleAll,
                onOpenArtist = onOpenArtist,
                onQueueAll = onQueueAll,
                onPlayAllNext = onPlayAllNext,
            )
        }

        if (album.songs.isEmpty()) {
            item(key = "album_empty") {
                Text(
                    "No audio tracks were found for this album.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
        }

        discGroups.forEachIndexed { groupIndex, discGroup ->
            if (showDiscHeaders) {
                item(key = "disc_header_${discGroup.discNumber}") {
                    DiscSectionHeader(
                        discNumber = discGroup.discNumber,
                        songCount = discGroup.songs.size,
                        durationMs = discGroup.songs.sumOf { it.durationMs },
                        isFirst = groupIndex == 0,
                    )
                }
            }

            itemsIndexed(
                items = discGroup.songs,
                key = { _, song -> song.id },
            ) { _, song ->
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
                    showArtwork = false,
                    showTrackNumber = true,
                    showArtist = showRowArtist,
                    trailingText = formatDuration(song.durationMs),
                )
            }
        }

        if (album.songs.isNotEmpty()) {
            item(key = "album_about") {
                AlbumAboutCard(
                    album = album,
                    year = year,
                    genres = genres,
                    totalDurationMs = totalDurationMs,
                    discCount = discGroups.size,
                    albumInfo = albumInfo,
                    onFetchInfo = openInfoSheet,
                )
            }
        }

        if (missingTracks.isNotEmpty()) {
            item(key = "album_missing_tracks") {
                MissingTracksCard(tracks = missingTracks, showDiscs = (albumInfo?.discCount ?: 1) > 1)
            }
        }

        val others = moreByArtist.filter { it.key != album.key }
        if (others.isNotEmpty()) {
            item(key = "more_by_artist") {
                Column(modifier = Modifier.padding(top = 24.dp)) {
                    Text(
                        "More by ${album.artist}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(others, key = { it.key }) { other ->
                            Column(
                                modifier = Modifier
                                    .width(140.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onOpenAlbum(other) }
                                    .testTag("more_by_artist_${other.key}"),
                            ) {
                                AlbumArtwork(
                                    song = other.coverSong,
                                    modifier = Modifier.size(140.dp),
                                    shape = RoundedCornerShape(20.dp),
                                    iconSize = 40.dp,
                                    artworkSize = 280.dp,
                                    crossfade = false,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    other.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    listOfNotNull(other.year?.toString(), "${other.songs.size} songs").joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInfoSheet && onSearchAlbumInfo != null && onChooseAlbumInfo != null) {
        AlbumInfoSearchSheet(
            state = albumInfoSearch,
            initialQuery = defaultAlbumQuery(album),
            hasInfo = albumInfo != null,
            onSearch = onSearchAlbumInfo,
            onChoose = onChooseAlbumInfo,
            onRemoveInfo = onClearAlbumInfo?.let { clear ->
                {
                    clear()
                    showInfoSheet = false
                }
            },
            onDismiss = {
                showInfoSheet = false
                onCloseAlbumInfoSearch()
            },
        )
    }
}

@Composable
private fun AlbumHero(
    album: AlbumGroup,
    year: Int?,
    genres: List<String>,
    totalDurationMs: Long,
    discCount: Int,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onOpenArtist: (() -> Unit)?,
    onQueueAll: (() -> Unit)?,
    onPlayAllNext: (() -> Unit)?,
) {
    val coverColor = rememberArtworkColor(album.coverSong)
    val tint by animateColorAsState(
        targetValue = coverColor?.copy(alpha = 0.55f) ?: Color.Transparent,
        animationSpec = tween(600),
        label = "album_hero_tint",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(tint, Color.Transparent))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(42.dp)
                        .glassCircle()
                        .testTag("album_detail_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            }

            AlbumArtwork(
                song = album.coverSong,
                modifier = Modifier
                    .size(230.dp)
                    .shadow(elevation = 24.dp, shape = RoundedCornerShape(26.dp), clip = false),
                shape = RoundedCornerShape(26.dp),
                iconSize = 64.dp,
                artworkSize = 460.dp,
                crossfade = false,
            )

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = album.name,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = album.artist,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = onOpenArtist != null) { onOpenArtist?.invoke() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("album_artist_link"),
            )
            Spacer(modifier = Modifier.height(6.dp))
            val meta = listOfNotNull(
                if (discCount > 1) "$discCount-disc album" else "Album",
                year?.toString(),
                "${album.songs.size} song${if (album.songs.size == 1) "" else "s"}",
                if (totalDurationMs > 0) formatLongDuration(totalDurationMs) else null,
            ).joinToString(" · ")
            Text(
                text = meta,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("album_meta"),
            )

            if (genres.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    genres.take(3).forEach { genre ->
                        Text(
                            genre,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Actions: add to queue · shuffle · PLAY · play next
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(end = 48.dp + 14.dp), // keeps PLAY centred despite the queue icon
            ) {
                IconButton(
                    onClick = { onQueueAll?.invoke() },
                    enabled = onQueueAll != null && album.songs.isNotEmpty(),
                    modifier = Modifier.testTag("album_queue_all_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Add album to queue",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = onShuffleAll,
                    enabled = album.songs.isNotEmpty(),
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .testTag("album_shuffle_button"),
                ) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle album",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = onPlayAll,
                    enabled = album.songs.isNotEmpty(),
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .testTag("album_play_all_button"),
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "Play album",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(38.dp),
                    )
                }
                IconButton(
                    onClick = { onPlayAllNext?.invoke() },
                    enabled = onPlayAllNext != null && album.songs.isNotEmpty(),
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .testTag("album_play_next_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.PlaylistPlay,
                        contentDescription = "Play album next",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscSectionHeader(
    discNumber: Int,
    songCount: Int,
    durationMs: Long,
    isFirst: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = if (isFirst) 12.dp else 24.dp, bottom = 8.dp)
            .testTag("album_disc_header_$discNumber"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 14.dp, vertical = 8.dp),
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
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "$songCount song${if (songCount == 1) "" else "s"} · ${formatLongDuration(durationMs)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AlbumAboutCard(
    album: AlbumGroup,
    year: Int?,
    genres: List<String>,
    totalDurationMs: Long,
    discCount: Int,
    albumInfo: AlbumInfo? = null,
    onFetchInfo: (() -> Unit)? = null,
) {
    val albumArtists = remember(album.songs) {
        album.songs.mapNotNull { it.albumArtist }.distinct()
    }
    val trackArtists = remember(album.songs) {
        album.songs.map { it.artist }.distinct()
    }
    val folders = remember(album.songs) { album.songs.map(::songFolderKey).distinct() }
    val addedSec = remember(album.songs) { album.songs.minOfOrNull { it.dateAddedSec } ?: 0L }
    val addedText = remember(addedSec) {
        if (addedSec <= 0L) {
            null
        } else {
            java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(addedSec * 1000))
        }
    }
    val rows = buildList {
        val released = albumInfo?.formattedReleaseDate() ?: year?.toString()
        released?.let { add("Released" to it) }
        if (albumInfo != null && albumInfo.trackCount > 0) {
            add("Songs" to "${album.songs.size} of ${albumInfo.trackCount} in your library")
            val fullLength = albumInfo.tracks.sumOf { it.durationMs }
            add(
                "Length" to if (fullLength > 0L && album.songs.size < albumInfo.trackCount) {
                    "${formatLongDuration(totalDurationMs)} (full album ${formatLongDuration(fullLength)})"
                } else {
                    formatLongDuration(totalDurationMs)
                },
            )
        } else {
            add("Songs" to album.songs.size.toString())
            add("Length" to formatLongDuration(totalDurationMs))
        }
        val discs = maxOf(discCount, albumInfo?.discCount ?: 1)
        if (discs > 1) add("Discs" to discs.toString())
        albumInfo?.label?.let { add("Label" to it) }
        if (albumInfo?.explicit == true) add("Content" to "Explicit")
        if (genres.isNotEmpty()) add("Genre" to genres.joinToString(", "))
        if (albumArtists.isNotEmpty()) add("Album artist" to albumArtists.joinToString(", "))
        if (trackArtists.size > 1) add("Artists" to trackArtists.take(6).joinToString(", ") + if (trackArtists.size > 6) "…" else "")
        addedText?.let { add("Added" to it) }
        if (folders.size == 1) add("Folder" to folders.first())
    }
    Column(
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 24.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(20.dp)
            .testTag("album_about_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "About this album",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                modifier = Modifier.weight(1f),
            )
            if (onFetchInfo != null && albumInfo != null) {
                Text(
                    "Change",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onFetchInfo)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("album_info_change_button"),
                )
            }
        }
        rows.forEach { (label, value) ->
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(110.dp),
                )
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (albumInfo != null) {
            Text(
                "Details from Apple Music",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (onFetchInfo != null) {
            // Tags are often wrong or missing: offer to look the album up
            Row(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .clickable(onClick = onFetchInfo)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("album_fetch_info_button"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.CloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Fetch album details",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "Exact release date, genre, label and the full track list",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Songs of the fetched album that aren't on the phone. */
@Composable
private fun MissingTracksCard(tracks: List<AlbumTrackInfo>, showDiscs: Boolean) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shown = if (expanded) tracks else tracks.take(5)
    Column(
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(vertical = 16.dp)
            .testTag("album_missing_tracks"),
    ) {
        Text(
            "Not in your library · ${tracks.size}",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(modifier = Modifier.height(6.dp))
        shown.forEach { track ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (showDiscs) "${track.disc}.${track.number}" else track.number.takeIf { it > 0 }?.toString().orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(36.dp),
                )
                Text(
                    track.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (track.durationMs > 0L) {
                    Text(
                        formatDuration(track.durationMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (tracks.size > 5) {
            Text(
                if (expanded) "Show less" else "Show all ${tracks.size}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(start = 12.dp, top = 4.dp)
                    .clip(CircleShape)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

/** "Artist Album" for the search box, leaving out placeholders like "Unknown Artist", "Various Artists" or "Single". */
private fun defaultAlbumQuery(album: AlbumGroup): String =
    listOf(album.artist, album.name)
        .map { it.trim() }
        .filter {
            it.isNotBlank() &&
                !it.startsWith("Unknown", ignoreCase = true) &&
                !it.equals("Single", ignoreCase = true) &&
                !it.equals("Various Artists", ignoreCase = true)
        }
        .joinToString(" ")
