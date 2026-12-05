package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AlbumGroup
import com.example.data.model.latestDateAddedSec
import com.example.data.model.totalDurationMs
import com.example.data.model.year
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.formatLongDuration
import com.example.ui.components.glassCircle

private enum class AlbumSort(val label: String) {
    NAME("A–Z"),
    ARTIST("Artist"),
    YEAR("Year"),
    RECENT("Recently added"),
    SIZE("Most songs"),
}

@Composable
fun AlbumsScreen(
    albums: List<AlbumGroup>,
    bottomContentPadding: PaddingValues,
    onOpenAlbum: (AlbumGroup) -> Unit,
    modifier: Modifier = Modifier,
    onPlayAlbum: ((AlbumGroup) -> Unit)? = null,
) {
    var sort by rememberSaveable { mutableStateOf(AlbumSort.NAME) }
    var gridView by rememberSaveable { mutableStateOf(true) }
    // Years computed once per library change (each lookup walks the album's songs)
    val years = remember(albums) { albums.associate { it.key to it.year } }
    val sorted = remember(albums, sort, years) {
        when (sort) {
            AlbumSort.NAME -> albums.sortedBy { it.name.lowercase() }
            AlbumSort.ARTIST -> albums.sortedWith(compareBy({ it.artist.lowercase() }, { years[it.key] ?: 0 }, { it.name.lowercase() }))
            AlbumSort.YEAR -> albums.sortedWith(compareByDescending<AlbumGroup> { years[it.key] ?: 0 }.thenBy { it.name.lowercase() })
            AlbumSort.RECENT -> albums.sortedByDescending { it.latestDateAddedSec }
            AlbumSort.SIZE -> albums.sortedByDescending { it.songs.size }
        }
    }
    val totalSongs = remember(albums) { albums.sumOf { it.songs.size } }

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Albums",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${albums.size} album${if (albums.size == 1) "" else "s"} · $totalSongs songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = { gridView = !gridView },
                modifier = Modifier
                    .size(42.dp)
                    .glassCircle()
                    .testTag("albums_view_toggle"),
            ) {
                Icon(
                    imageVector = if (gridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = if (gridView) "Show as list" else "Show as grid",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // Sort chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(AlbumSort.entries.toList(), key = { it.name }) { option ->
                val selected = option == sort
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        )
                        .clickable { sort = option }
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                        .testTag("albums_sort_${option.name.lowercase()}"),
                ) {
                    Text(
                        option.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        val contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 8.dp,
            bottom = bottomContentPadding.calculateBottomPadding() + 16.dp,
        )

        when {
            albums.isEmpty() -> EmptyLibraryState(
                icon = Icons.Rounded.Album,
                title = "No albums yet",
                subtitle = "Albums grouped from your music library will appear here.",
            )
            gridView -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                items(sorted, key = { it.key }) { album ->
                    AlbumGridItem(album = album, year = years[album.key], onClick = onOpenAlbum, onPlay = onPlayAlbum)
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 4.dp,
                    bottom = bottomContentPadding.calculateBottomPadding() + 16.dp,
                ),
            ) {
                items(sorted, key = { it.key }) { album ->
                    AlbumListItem(album = album, year = years[album.key], onClick = onOpenAlbum, onPlay = onPlayAlbum)
                }
            }
        }
    }
}

private fun albumSubtitle(album: AlbumGroup, year: Int?): String =
    listOfNotNull(album.artist, year?.toString()).joinToString(" · ")

@Composable
private fun AlbumGridItem(
    album: AlbumGroup,
    year: Int?,
    onClick: (AlbumGroup) -> Unit,
    onPlay: ((AlbumGroup) -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick(album) }
            .testTag("album_card_${album.key}"),
    ) {
        Box {
            AlbumArtwork(
                song = album.coverSong,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
                shape = RoundedCornerShape(20.dp),
                iconSize = 40.dp,
                artworkSize = 320.dp,
                crossfade = false,
            )
            if (onPlay != null) {
                // Quick play button on the cover
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable { onPlay(album) }
                        .testTag("album_quick_play_${album.key}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "Play ${album.name}",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            if (album.songs.size > 1) {
                Text(
                    "${album.songs.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = albumSubtitle(album, year),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AlbumListItem(
    album: AlbumGroup,
    year: Int?,
    onClick: (AlbumGroup) -> Unit,
    onPlay: ((AlbumGroup) -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick(album) }
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag("album_row_${album.key}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArtwork(
            song = album.coverSong,
            modifier = Modifier.size(64.dp),
            shape = RoundedCornerShape(14.dp),
            iconSize = 26.dp,
            artworkSize = 128.dp,
            crossfade = false,
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                album.name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                albumSubtitle(album, year),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${album.songs.size} song${if (album.songs.size == 1) "" else "s"} · ${formatLongDuration(album.totalDurationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (onPlay != null) {
            IconButton(onClick = { onPlay(album) }) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "Play ${album.name}",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
