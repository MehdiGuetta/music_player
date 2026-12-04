package com.example.ui.components

import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonPin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LrcParser
import com.example.data.model.Song
import com.example.playback.PlaybackPositionState
import com.example.ui.LyricsUiState
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

// ---------- Song menu (grouped like Oto Music) ----------

/** Everything the "more" menu of Now Playing can do. Null hides an entry. */
class SongMenuActions(
    val onEqualizer: (() -> Unit)? = null,
    val onSpeedAndPitch: (() -> Unit)? = null,
    val onSaveQueue: (() -> Unit)? = null,
    val onClearQueue: (() -> Unit)? = null,
    val onGoToAlbum: (() -> Unit)? = null,
    val onGoToArtist: (() -> Unit)? = null,
    val onGoToAlbumArtist: (() -> Unit)? = null,
    val onGoToFolder: (() -> Unit)? = null,
    val onAddToPlaylist: (() -> Unit)? = null,
    val onTagEditor: (() -> Unit)? = null,
    val onEditLyrics: (() -> Unit)? = null,
    val onLyricsTools: (() -> Unit)? = null,
    val onAudioSettings: (() -> Unit)? = null,
    val onDetails: (() -> Unit)? = null,
    val onShare: (() -> Unit)? = null,
    val onDelete: (() -> Unit)? = null,
)

private data class MenuEntry(val label: String, val icon: ImageVector, val onClick: (() -> Unit)?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongMenuSheet(
    song: Song,
    actions: SongMenuActions,
    onDismiss: () -> Unit,
) {
    val groups = listOf(
        listOf(
            MenuEntry("Equalizer", Icons.Rounded.Equalizer, actions.onEqualizer),
            MenuEntry("Speed & Pitch", Icons.Rounded.Speed, actions.onSpeedAndPitch),
            MenuEntry("Fade & volume", Icons.Rounded.Equalizer, actions.onAudioSettings),
            MenuEntry("Save playing queue", Icons.Rounded.Save, actions.onSaveQueue),
            MenuEntry("Clear playing queue", Icons.Rounded.ClearAll, actions.onClearQueue),
        ),
        listOf(
            MenuEntry("Go to album", Icons.Rounded.Album, actions.onGoToAlbum),
            MenuEntry("Go to artist", Icons.Rounded.Person, actions.onGoToArtist),
            MenuEntry("Go to album artist", Icons.Rounded.PersonPin, actions.onGoToAlbumArtist),
            MenuEntry("Go to folder", Icons.Rounded.FolderOpen, actions.onGoToFolder),
        ),
        listOf(
            MenuEntry("Add to playlist", Icons.AutoMirrored.Rounded.PlaylistAdd, actions.onAddToPlaylist),
            MenuEntry("Tag editor", Icons.Rounded.Edit, actions.onTagEditor),
            MenuEntry("Edit lyrics", Icons.Rounded.EditNote, actions.onEditLyrics),
            MenuEntry("Lyrics timing & matches", Icons.AutoMirrored.Rounded.QueueMusic, actions.onLyricsTools),
        ),
        listOf(
            MenuEntry("Details", Icons.Rounded.Info, actions.onDetails),
            MenuEntry("Share", Icons.Rounded.Share, actions.onShare),
            MenuEntry("Delete from device", Icons.Rounded.DeleteOutline, actions.onDelete),
        ),
    ).map { group -> group.filter { it.onClick != null } }.filter { it.isNotEmpty() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Song header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                AlbumArtwork(
                    song = song,
                    modifier = Modifier.size(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    iconSize = 22.dp,
                    artworkSize = 52.dp,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        song.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${song.artist} · ${song.album}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            groups.forEach { group ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    group.forEachIndexed { index, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    entry.onClick?.invoke()
                                }
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                                .testTag("song_menu_${entry.label.lowercase().replace(' ', '_')}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = entry.icon,
                                contentDescription = null,
                                tint = if (entry.label.startsWith("Delete")) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                            Text(
                                entry.label,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (entry.label.startsWith("Delete")) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                        if (index < group.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------- Speed & Pitch ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedPitchSheet(
    speed: Float,
    pitch: Float,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    var speedValue by remember(speed) { mutableFloatStateOf(speed) }
    var pitchValue by remember(pitch) { mutableFloatStateOf(pitch) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("Speed & Pitch", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
            LabeledSlider(
                label = "Speed",
                valueText = "${"%.2f".format(speedValue)}×",
                value = speedValue,
                onValueChange = { speedValue = (it * 20).roundToInt() / 20f },
                onValueChangeFinished = { onSpeedChange(speedValue) },
            )
            LabeledSlider(
                label = "Pitch",
                valueText = "${"%.2f".format(pitchValue)}×",
                value = pitchValue,
                onValueChange = { pitchValue = (it * 20).roundToInt() / 20f },
                onValueChangeFinished = { onPitchChange(pitchValue) },
            )
            TextButton(
                onClick = {
                    speedValue = 1f
                    pitchValue = 1f
                    onSpeedChange(1f)
                    onPitchChange(1f)
                },
            ) { Text("Reset to normal") }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f),
            )
            Text(valueText, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = 0.5f..2f,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}

// ---------- Edit lyrics ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditLyricsSheet(
    song: Song,
    initialText: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(song.id, initialText) { mutableStateOf(initialText) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Edit lyrics", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
            Text(
                "Paste plain text, or LRC lines like [01:23.45] for synced lyrics. Leave empty to remove your edit.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 220.dp, max = 420.dp),
                shape = RoundedCornerShape(18.dp),
                placeholder = { Text("[00:12.00] First line…") },
            )
            Button(
                onClick = {
                    onSave(text)
                    onDismiss()
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save lyrics", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

// ---------- Save queue ----------

@Composable
fun SaveQueueDialog(
    songCount: Int,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save queue as playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("$songCount songs", color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Playlist name") },
                    shape = RoundedCornerShape(16.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(name.trim())
                    onDismiss()
                },
                enabled = name.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

// ---------- Details ----------

@Composable
fun SongDetailsDialog(
    song: Song,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var technical by remember(song.id) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(song.id) {
        technical = withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, song.uri)
                    buildList {
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                            ?.let { add("Format" to it.substringAfter('/').uppercase()) }
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                            ?.toLongOrNull()?.let { add("Bitrate" to "${it / 1000} kb/s") }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                                ?.toLongOrNull()?.let { add("Sample rate" to "%.1f kHz".format(it / 1000.0)) }
                        }
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                            ?.let { add("Year" to it) }
                    }
                } finally {
                    retriever.release()
                }
            }.getOrDefault(emptyList())
        }
    }
    val fileSize = remember(song.filePath) {
        song.filePath?.let { path -> File(path).takeIf { it.exists() }?.length() }
            ?.let { "%.1f MB".format(it / (1024.0 * 1024.0)) }
    }
    val rows = buildList {
        add("Title" to song.title)
        add("Artist" to song.artist)
        song.albumArtist?.let { add("Album artist" to it) }
        add("Album" to song.album)
        song.genre?.let { add("Genre" to it) }
        song.discNumber?.let { add("Disc" to it.toString()) }
        song.trackNumber?.let { add("Track" to it.toString()) }
        add("Duration" to formatDuration(song.durationMs))
        addAll(technical)
        fileSize?.let { add("Size" to it) }
        song.filePath?.let { add("Path" to it) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Details") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rows.forEach { (label, value) ->
                    Column {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(value, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

// ---------- Full-screen lyrics (Spotify style) ----------

/**
 * Big, bold lyrics on the cover's color. The current line is bright, sung lines fade, upcoming
 * lines are dark. Tap a line to jump there. The list follows the song automatically.
 */
@Composable
fun FullScreenLyrics(
    song: Song,
    lyricsState: LyricsUiState,
    positionStateFlow: StateFlow<PlaybackPositionState>,
    isPlaying: Boolean,
    backgroundColor: Color?,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    onOpenLyricsTools: () -> Unit,
) {
    val base = MaterialTheme.colorScheme.background
    // Darken the cover color a bit so white text always reads well
    val bg = remember(backgroundColor, base) {
        backgroundColor?.copy(alpha = 0.72f)?.compositeOver(Color(0xFF121214)) ?: Color(0xFF2A2A30)
    }
    val positionState by positionStateFlow.collectAsStateWithLifecycle()
    val lines = lyricsState.syncedLines
    val activeIndex by remember(lines) {
        derivedStateOf { LrcParser.findActiveLineIndex(lines, positionState.currentPositionMs) }
    }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var userScrolledAt by remember { mutableStateOf(0L) }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) userScrolledAt = System.currentTimeMillis()
    }
    LaunchedEffect(activeIndex) {
        // Keep the current line about a third from the top, unless the user just scrolled
        if (activeIndex >= 0 && System.currentTimeMillis() - userScrolledAt > 3_000L) {
            val offset = with(density) { -140.dp.roundToPx() }
            listState.animateScrollToItem(activeIndex, offset)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header: close, song, lyrics tools
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("lyrics_close_button")) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Close lyrics",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        song.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        song.artist,
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onOpenLyricsTools) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Lyrics options", tint = Color.White)
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when {
                    lyricsState.isLoading -> CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center),
                    )
                    lines.isNotEmpty() -> LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalEdgeFadeMask(),
                        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 120.dp, bottom = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        itemsIndexed(lines, key = { index, line -> "${index}_${line.timestampMs}" }) { index, line ->
                            val isActive = index == activeIndex
                            val color = when {
                                isActive -> Color.White
                                index < activeIndex -> Color.White.copy(alpha = 0.55f)
                                else -> Color.Black.copy(alpha = 0.55f)
                            }
                            val scale by animateFloatAsState(
                                targetValue = if (isActive) 1f else 0.97f,
                                animationSpec = tween(250),
                                label = "lyric_scale",
                            )
                            Text(
                                text = line.text.ifBlank { "♪" },
                                color = color,
                                fontSize = (30 * scale).sp,
                                lineHeight = 38.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { onSeekTo(line.timestampMs) },
                            )
                        }
                    }
                    lyricsState.plainLines.isNotEmpty() -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        lyricsState.plainLines.forEach { text ->
                            Text(
                                text,
                                color = Color.White,
                                fontSize = 26.sp,
                                lineHeight = 34.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Spacer(modifier = Modifier.height(120.dp))
                    }
                    else -> Text(
                        "No lyrics for this song yet.\nUse ⋮ to search or paste them.",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                    )
                }
            }

            // Bottom: thin progress + play/pause
            val progress = if (positionState.durationMs > 0L) {
                (positionState.currentPositionMs.toFloat() / positionState.durationMs).coerceIn(0f, 1f)
            } else {
                0f
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .height(4.dp)
                                .background(Color.White),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row {
                        Text(
                            formatDuration(positionState.currentPositionMs),
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            formatDuration(positionState.durationMs),
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }
    }
}
