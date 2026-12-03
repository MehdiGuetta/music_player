package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PlayedSongItem
import com.example.data.model.Song
import com.example.ui.theme.TimecodeTextStyle

@Composable
fun PlayHistoryHorizontalSection(
    title: String,
    icon: ImageVector,
    items: List<PlayedSongItem>,
    currentSongId: String?,
    isPlaying: Boolean,
    showPlayCountBadge: Boolean,
    sectionTestTag: String,
    cardTestTagPrefix: String,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp)
            .testTag(sectionTestTag),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        val currentSongIdState = rememberUpdatedState(currentSongId)
        val isPlayingState = rememberUpdatedState(isPlaying)

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = items,
                key = { "${cardTestTagPrefix}_${it.song.id}" },
            ) { entry ->
                val isActive by remember(entry.song.id) {
                    derivedStateOf { currentSongIdState.value == entry.song.id }
                }
                val isRowPlaying by remember(entry.song.id) {
                    derivedStateOf { currentSongIdState.value == entry.song.id && isPlayingState.value }
                }
                HistorySongCard(
                    item = entry,
                    isActive = isActive,
                    isPlaying = isRowPlaying,
                    showPlayCountBadge = showPlayCountBadge,
                    onClick = onSongClick,
                    modifier = Modifier.testTag("${cardTestTagPrefix}_${entry.song.id}"),
                )
            }
        }
    }
}

@Composable
private fun HistorySongCard(
    item: PlayedSongItem,
    isActive: Boolean,
    isPlaying: Boolean,
    showPlayCountBadge: Boolean,
    onClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(132.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick(item.song) }
            .padding(4.dp),
    ) {
        Box(modifier = Modifier.size(124.dp)) {
            AlbumArtwork(
                song = item.song,
                modifier = Modifier.size(124.dp),
                shape = RoundedCornerShape(16.dp),
                iconSize = 36.dp,
                artworkSize = 124.dp,
                crossfade = false,
            )

            if (isActive) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.42f)),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayingEqualizerBars(
                        isPlaying = isPlaying,
                        color = Color.White,
                    )
                }
            }

            if (showPlayCountBadge) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                ) {
                    Text(
                        text = "${item.playCount}×",
                        style = TimecodeTextStyle,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = item.song.title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = if (isActive) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = item.song.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
