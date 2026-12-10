package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.model.Song
import com.example.playback.QueueSongItem
import com.example.data.model.RepeatModeOption
import com.example.ui.theme.TimecodeTextStyle

/**
 * The queue, laid out like Spotify: "Now playing", then "Next up" in the real play order
 * (shuffle included), then songs already played (folded away). Tap a song to play it, swipe
 * it away to remove it, drag the handle to reorder (when shuffle is off).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    queueItems: List<QueueSongItem>,
    currentQueueIndex: Int,
    isPlaying: Boolean,
    onDismiss: () -> Unit,
    onJumpToIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    upNextIndices: List<Int> = defaultUpNext(queueItems.size, currentQueueIndex),
    shuffleEnabled: Boolean = false,
    repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    onToggleShuffle: (() -> Unit)? = null,
    onCycleRepeat: (() -> Unit)? = null,
    onClearUpcoming: (() -> Unit)? = null,
    onSaveQueue: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    var showPlayed by rememberSaveable { mutableStateOf(false) }

    val current = queueItems.getOrNull(currentQueueIndex)
    val upNext = remember(upNextIndices, queueItems) {
        upNextIndices.mapNotNull { idx -> queueItems.getOrNull(idx)?.let { idx to it } }
    }
    val played = remember(upNextIndices, queueItems, currentQueueIndex) {
        val upcoming = upNextIndices.toHashSet()
        queueItems.indices
            .filter { it != currentQueueIndex && it !in upcoming }
            .map { it to queueItems[it] }
    }
    val upNextDurationMs = remember(upNext) { upNext.sumOf { it.second.song.durationMs.coerceAtLeast(0L) } }
    val canReorder = !shuffleEnabled

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .testTag("queue_sheet"),
        ) {
            // Header: title + save / clear
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Queue",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${queueItems.size} song${if (queueItems.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onSaveQueue != null && queueItems.isNotEmpty()) {
                    IconButton(onClick = onSaveQueue, modifier = Modifier.testTag("queue_save_button")) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Save queue as playlist")
                    }
                }
                if (onClearUpcoming != null && upNext.isNotEmpty()) {
                    IconButton(onClick = onClearUpcoming, modifier = Modifier.testTag("queue_clear_upcoming_button")) {
                        Icon(Icons.Rounded.ClearAll, contentDescription = "Clear up next")
                    }
                }
            }

            // Shuffle / repeat right here, since they decide what "Next up" is
            if (onToggleShuffle != null || onCycleRepeat != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (onToggleShuffle != null) {
                        QueueChip(
                            icon = Icons.Rounded.Shuffle,
                            label = if (shuffleEnabled) "Shuffle on" else "Shuffle",
                            active = shuffleEnabled,
                            onClick = onToggleShuffle,
                            testTag = "queue_shuffle_chip",
                        )
                    }
                    if (onCycleRepeat != null) {
                        QueueChip(
                            icon = if (repeatMode == RepeatModeOption.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            label = when (repeatMode) {
                                RepeatModeOption.OFF -> "Repeat"
                                RepeatModeOption.ALL -> "Repeat all"
                                RepeatModeOption.ONE -> "Repeat one"
                            },
                            active = repeatMode != RepeatModeOption.OFF,
                            onClick = onCycleRepeat,
                            testTag = "queue_repeat_chip",
                        )
                    }
                }
            }

            if (queueItems.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Queue is empty", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Play a song, or use \"Play next\" and \"Add to queue\" from any song's menu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                return@Column
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("queue_list"),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                if (current != null) {
                    item(key = "header_now") { SectionLabel("Now playing") }
                    item(key = "now_${current.uid}") {
                        NowPlayingQueueCard(
                            song = current.song,
                            isPlaying = isPlaying,
                            modifier = Modifier.animateItem(),
                        )
                    }
                }

                item(key = "header_next") {
                    SectionLabel(
                        text = "Next up",
                        detail = if (upNext.isEmpty()) {
                            null
                        } else {
                            "${upNext.size} song${if (upNext.size == 1) "" else "s"} · ${formatLongDuration(upNextDurationMs)}"
                        },
                        hint = when {
                            upNext.isEmpty() -> null
                            canReorder -> "Drag to reorder · swipe to remove"
                            else -> "Shuffled order · turn shuffle off to reorder"
                        },
                    )
                }

                if (upNext.isEmpty()) {
                    item(key = "next_empty") {
                        Text(
                            text = if (repeatMode == RepeatModeOption.ALL && queueItems.size > 1) {
                                "End of the queue. Repeat all will start it again."
                            } else {
                                "Nothing up next. Add songs with \"Play next\" or \"Add to queue\"."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        )
                    }
                } else {
                    upNextItems(
                        upNext = upNext,
                        listState = listState,
                        canReorder = canReorder,
                        onJumpToIndex = onJumpToIndex,
                        onMoveItem = onMoveItem,
                        onRemoveItem = onRemoveItem,
                    )
                }

                if (played.isNotEmpty()) {
                    item(key = "header_played") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .clickable { showPlayed = !showPlayed }
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                                .testTag("queue_played_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Played earlier · ${played.size}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = if (showPlayed) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showPlayed) "Hide played songs" else "Show played songs",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (showPlayed) {
                        itemsIndexed(played, key = { _, pair -> "played_${pair.second.uid}" }) { _, (queueIndex, item) ->
                            QueueSongRow(
                                song = item.song,
                                dimmed = true,
                                onClick = { onJumpToIndex(queueIndex) },
                                modifier = Modifier
                                    .animateItem()
                                    .testTag("queue_played_$queueIndex"),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The "Next up" rows: swipe to remove, drag the handle to reorder, smooth placement animations. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
private fun androidx.compose.foundation.lazy.LazyListScope.upNextItems(
    upNext: List<Pair<Int, QueueSongItem>>,
    listState: LazyListState,
    canReorder: Boolean,
    onJumpToIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
) {
    itemsIndexed(upNext, key = { _, pair -> pair.second.uid }) { position, (queueIndex, item) ->
        val latestUpNext by rememberUpdatedState(upNext)
        val latestQueueIndex by rememberUpdatedState(queueIndex)
        val latestOnMove by rememberUpdatedState(onMoveItem)
        val latestOnRemove by rememberUpdatedState(onRemoveItem)
        var dragging by remember { mutableStateOf(false) }
        var dragOffsetY by remember { mutableFloatStateOf(0f) }

        val dismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                if (!dragging && value != SwipeToDismissBoxValue.Settled) {
                    latestOnRemove(latestQueueIndex)
                    true
                } else {
                    false
                }
            },
        )

        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromStartToEnd = !dragging,
            enableDismissFromEndToStart = !dragging,
            modifier = Modifier
                .zIndex(if (dragging) 1f else 0f)
                // The dragged row follows the finger; the others glide out of its way
                .then(
                    if (dragging) {
                        Modifier
                    } else {
                        Modifier.animateItem(
                            placementSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        )
                    },
                )
                .graphicsLayer {
                    translationY = if (dragging) dragOffsetY else 0f
                    val lift = if (dragging) 1.02f else 1f
                    scaleX = lift
                    scaleY = lift
                },
            backgroundContent = {
                val active = dismissState.targetValue != SwipeToDismissBoxValue.Settled
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (active) MaterialTheme.colorScheme.errorContainer else Color.Transparent)
                        .padding(horizontal = 24.dp),
                    contentAlignment = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                        Alignment.CenterStart
                    } else {
                        Alignment.CenterEnd
                    },
                ) {
                    if (active) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove from queue",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            },
        ) {
            QueueSongRow(
                song = item.song,
                lifted = dragging,
                onClick = { onJumpToIndex(latestQueueIndex) },
                // Opaque so the red "remove" background only shows where the row has moved away
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.background)
                    .testTag("queue_item_${position}_${item.song.id}"),
                trailing = if (canReorder) {
                    {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .pointerInput(item.uid) {
                                    detectDragGestures(
                                        onDragStart = {
                                            dragging = true
                                            dragOffsetY = 0f
                                        },
                                        onDragEnd = {
                                            dragging = false
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            dragging = false
                                            dragOffsetY = 0f
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragOffsetY += amount.y
                                            val list = latestUpNext
                                            val pos = list.indexOfFirst { it.second.uid == item.uid }
                                            if (pos == -1) return@detectDragGestures
                                            val visible = listState.layoutInfo.visibleItemsInfo
                                            val me = visible.firstOrNull { it.key == item.uid } ?: return@detectDragGestures
                                            val myCenter = me.offset + me.size / 2f + dragOffsetY
                                            if (dragOffsetY > 0f && pos < list.lastIndex) {
                                                val below = visible.firstOrNull { it.key == list[pos + 1].second.uid }
                                                if (below != null && myCenter > below.offset + below.size / 2f) {
                                                    latestOnMove(list[pos].first, list[pos + 1].first)
                                                    dragOffsetY -= below.size
                                                }
                                            } else if (dragOffsetY < 0f && pos > 0) {
                                                val above = visible.firstOrNull { it.key == list[pos - 1].second.uid }
                                                if (above != null && myCenter < above.offset + above.size / 2f) {
                                                    latestOnMove(list[pos].first, list[pos - 1].first)
                                                    dragOffsetY += above.size
                                                }
                                            }
                                        },
                                    )
                                }
                                .testTag("queue_drag_handle_$position"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = "Reorder ${item.song.title}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String, detail: String? = null, hint: String? = null) {
    Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (detail != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (hint != null) {
            Text(
                text = hint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun NowPlayingQueueCard(song: Song, isPlaying: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            .padding(12.dp)
            .testTag("queue_now_playing"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArtwork(
            song = song,
            modifier = Modifier.size(54.dp),
            shape = RoundedCornerShape(8.dp),
            iconSize = 22.dp,
            artworkSize = 96.dp,
            crossfade = false,
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        PlayingBars(isPlaying = isPlaying, size = 18.dp)
    }
}

@Composable
private fun QueueSongRow(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    lifted: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val rowColor by animateColorAsState(
        targetValue = if (lifted) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
        animationSpec = tween(150),
        label = "queue_row_color",
    )
    val contentAlpha = if (dimmed) 0.55f else 1f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(rowColor)
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = if (trailing != null) 4.dp else 20.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArtwork(
            song = song,
            modifier = Modifier
                .size(46.dp)
                .graphicsLayer { alpha = contentAlpha },
            shape = RoundedCornerShape(6.dp),
            iconSize = 20.dp,
            artworkSize = 96.dp,
            crossfade = false,
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = formatDuration(song.durationMs),
            style = TimecodeTextStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
            modifier = Modifier.padding(start = 8.dp),
        )
        if (trailing != null) trailing()
    }
}

@Composable
private fun QueueChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bg by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(180),
        label = "queue_chip_bg",
    )
    val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, if (active) Color.Transparent else MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, color = fg, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * "Next in queue" card for the Now Playing page: the next few songs and a button that opens
 * the full queue.
 */
@Composable
fun UpNextCard(
    queueItems: List<QueueSongItem>,
    upNextIndices: List<Int>,
    onOpenQueue: () -> Unit,
    onJumpToIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val next = remember(upNextIndices, queueItems) {
        upNextIndices.take(3).mapNotNull { idx -> queueItems.getOrNull(idx)?.let { idx to it } }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
            .padding(top = 18.dp, bottom = 12.dp)
            .testTag("up_next_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Next in queue",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Open queue",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onOpenQueue)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("up_next_open_queue"),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        if (next.isEmpty()) {
            Text(
                text = "Nothing up next.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
        } else {
            next.forEach { (queueIndex, item) ->
                QueueSongRow(
                    song = item.song,
                    onClick = { onJumpToIndex(queueIndex) },
                    modifier = Modifier.testTag("up_next_item_$queueIndex"),
                )
            }
        }
    }
}

/** Without shuffle info, everything after the current song plays next. */
private fun defaultUpNext(size: Int, currentIndex: Int): List<Int> =
    if (currentIndex in 0 until size) ((currentIndex + 1) until size).toList() else emptyList()
