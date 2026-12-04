package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AlbumGroup
import com.example.data.model.PlayedSongItem
import com.example.data.model.Song
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.LocalOpenSongMenu
import com.example.ui.components.glassSurface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import com.example.ui.components.glassCircle
import com.example.ui.theme.LavenderCard
import com.example.ui.theme.OnLavenderCard

/** Home tab: search, quick actions, mixes and recently played / added / albums rows. */
@Composable
fun HomeScreen(
    allSongs: List<Song>,
    recentlyPlayed: List<PlayedSongItem>,
    mostPlayed: List<PlayedSongItem>,
    albums: List<AlbumGroup>,
    bottomContentPadding: PaddingValues,
    onOpenSearch: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenMoreSettings: () -> Unit,
    onPlayQueue: (songs: List<Song>, shuffle: Boolean) -> Unit,
    onPlaySong: (song: Song, queue: List<Song>) -> Unit,
    onOpenAlbum: (AlbumGroup) -> Unit,
    modifier: Modifier = Modifier,
) {
    val greeting = remember {
        when (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val recentSongs = remember(recentlyPlayed) { recentlyPlayed.map { it.song }.distinctBy { it.id }.take(20) }
    val mostPlayedSongs = remember(mostPlayed) { mostPlayed.map { it.song } }
    val recentlyAdded = remember(allSongs) { allSongs.sortedByDescending { it.dateAddedSec }.take(20) }
    val albumRow = remember(albums) { albums.take(20) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = bottomContentPadding.calculateBottomPadding() + 16.dp),
    ) {
        // Header
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${allSongs.size} track${if (allSongs.size == 1) "" else "s"} · ${albums.size} album${if (albums.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onOpenMoreSettings,
                    modifier = Modifier
                        .size(44.dp)
                        .glassCircle()
                        .testTag("home_settings_button"),
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        // Search bar
        item(key = "search") {
            Row(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .fillMaxWidth()
                    .height(54.dp)
                    .glassSurface(RoundedCornerShape(percent = 50))
                    .clickable(onClick = onOpenSearch)
                    .padding(horizontal = 18.dp)
                    .testTag("home_search_bar"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    "Search songs, albums, artists, genres",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Quick actions
        item(key = "quick_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                QuickAction("History", Icons.Rounded.History, Color(0xFF26324D), Color(0xFF9DB8FF), onOpenHistory)
                QuickAction("Favorites", Icons.Rounded.Favorite, Color(0xFF4A2340), Color(0xFFFFA8D9), onOpenFavorites)
                QuickAction(
                    "Most played",
                    Icons.AutoMirrored.Rounded.TrendingUp,
                    Color(0xFF473513),
                    Color(0xFFFFCF70),
                ) { if (mostPlayedSongs.isNotEmpty()) onPlayQueue(mostPlayedSongs, false) else onOpenHistory() }
                QuickAction(
                    "Shuffle",
                    Icons.Rounded.Shuffle,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                    MaterialTheme.colorScheme.primary,
                ) { if (allSongs.isNotEmpty()) onPlayQueue(allSongs, true) }
            }
        }

        // Mix cards
        item(key = "mixes") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "mix_on_repeat") {
                    MixCard(
                        label = "YOUR TOP SONGS",
                        title = "On Repeat",
                        subtitle = mostPlayedSongs.firstOrNull()?.let { "${it.title} and more" } ?: "Play songs to fill this mix",
                        coverSong = mostPlayedSongs.firstOrNull(),
                        brush = Brush.linearGradient(listOf(LavenderCard, Color(0xFF8F6BD1))),
                        textColor = OnLavenderCard,
                        enabled = mostPlayedSongs.isNotEmpty(),
                        onPlay = { onPlayQueue(mostPlayedSongs, false) },
                    )
                }
                item(key = "mix_fresh") {
                    MixCard(
                        label = "NEW IN YOUR LIBRARY",
                        title = "Fresh Adds",
                        subtitle = recentlyAdded.firstOrNull()?.let { "${it.title} and more" } ?: "Add music to your phone",
                        coverSong = recentlyAdded.firstOrNull(),
                        brush = Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, Color(0xFF6E9B2E))),
                        textColor = MaterialTheme.colorScheme.onPrimary,
                        enabled = recentlyAdded.isNotEmpty(),
                        onPlay = { onPlayQueue(recentlyAdded, false) },
                    )
                }
                item(key = "mix_discovery") {
                    MixCard(
                        label = "SHUFFLED FOR YOU",
                        title = "Daily Mix",
                        subtitle = "${allSongs.size} songs, random order",
                        coverSong = allSongs.firstOrNull(),
                        brush = Brush.linearGradient(listOf(Color(0xFF2B4C7E), Color(0xFF16233B))),
                        textColor = Color.White,
                        enabled = allSongs.isNotEmpty(),
                        onPlay = { onPlayQueue(allSongs, true) },
                    )
                }
            }
        }

        item(key = "recent_title") {
            SectionTitle("Recently played", actionLabel = "See all", onAction = onOpenHistory)
        }
        if (recentSongs.isNotEmpty()) {
            item(key = "recent_row") {
                CoverRow(songs = recentSongs) { song -> onPlaySong(song, recentSongs) }
            }
        } else {
            item(key = "recent_empty") {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClick = onOpenHistory)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "No listening history yet",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "Songs you listen to will appear right here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (recentlyAdded.isNotEmpty()) {
            item(key = "added_title") { SectionTitle("Recently added") }
            item(key = "added_row") {
                CoverRow(songs = recentlyAdded) { song -> onPlaySong(song, recentlyAdded) }
            }
        }

        if (albumRow.isNotEmpty()) {
            item(key = "albums_title") { SectionTitle("Your albums") }
            item(key = "albums_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(albumRow, key = { it.key }) { album ->
                        CoverTile(
                            song = album.coverSong,
                            title = album.name,
                            subtitle = album.artist,
                            onClick = { onOpenAlbum(album) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAction(
    label: String,
    icon: ImageVector,
    background: Color,
    tint: Color,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(6.dp)
            .testTag("home_quick_${label.lowercase().replace(' ', '_')}"),
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(background)
                .border(BorderStroke(1.dp, tint.copy(alpha = 0.22f)), RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MixCard(
    label: String,
    title: String,
    subtitle: String,
    coverSong: Song?,
    brush: Brush,
    textColor: Color,
    enabled: Boolean,
    onPlay: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(248.dp)
            .height(268.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(brush)
            .clickable(enabled = enabled, onClick = onPlay)
            .padding(20.dp),
    ) {
        // Decorative rings
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(126.dp)
                .clip(CircleShape)
                .background(textColor.copy(alpha = 0.08f)),
        )
        if (coverSong != null) {
            AlbumArtwork(
                song = coverSong,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(72.dp),
                shape = RoundedCornerShape(16.dp),
                iconSize = 28.dp,
                artworkSize = 144.dp,
                crossfade = false,
            )
        }
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold),
                color = textColor.copy(alpha = 0.78f),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = textColor,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = textColor.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(textColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "Play $title",
                        tint = if (textColor == Color.White) Color.Black else Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            Text(
                actionLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun CoverRow(songs: List<Song>, onClick: (Song) -> Unit) {
    val openSongMenu = LocalOpenSongMenu.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(songs, key = { it.id }) { song ->
            CoverTile(
                song = song,
                title = song.title,
                subtitle = song.artist,
                onClick = { onClick(song) },
                onLongClick = openSongMenu?.let { cb -> { cb(song, null) } },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CoverTile(
    song: Song,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .width(140.dp)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick?.let { cb ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        cb()
                    }
                },
            ),
    ) {
        AlbumArtwork(
            song = song,
            modifier = Modifier.size(140.dp),
            shape = RoundedCornerShape(22.dp),
            iconSize = 40.dp,
            artworkSize = 280.dp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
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
