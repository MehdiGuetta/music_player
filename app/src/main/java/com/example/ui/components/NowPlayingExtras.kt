package com.example.ui.components

import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonPin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LrcParser
import com.example.data.model.Song
import com.example.playback.PlaybackPositionState
import com.example.ui.LyricsUiState
import com.example.ui.theme.TimecodeTextStyle
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------- Song menu (grouped like Oto Music) ----------

/** Everything the "more" menu of Now Playing can do. Null hides an entry. */
class SongMenuActions(
    val onPlayNext: (() -> Unit)? = null,
    val onAddToQueue: (() -> Unit)? = null,
    val isFavorite: Boolean = false,
    val onToggleFavorite: (() -> Unit)? = null,
    val onEqualizer: (() -> Unit)? = null,
    val onSpeedAndPitch: (() -> Unit)? = null,
    val onSaveQueue: (() -> Unit)? = null,
    val onClearQueue: (() -> Unit)? = null,
    val onGoToAlbum: (() -> Unit)? = null,
    val onGoToArtist: (() -> Unit)? = null,
    val onGoToAlbumArtist: (() -> Unit)? = null,
    val onGoToFolder: (() -> Unit)? = null,
    val onAddToPlaylist: (() -> Unit)? = null,
    val onRemoveFromPlaylist: (() -> Unit)? = null,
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
    val favoriteLabel = if (actions.isFavorite) "Remove from favorites" else "Add to favorites"
    val favoriteIcon = if (actions.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
    val groups = listOf(
        listOf(
            MenuEntry("Play next", Icons.Rounded.PlayArrow, actions.onPlayNext),
            MenuEntry("Add to queue", Icons.AutoMirrored.Rounded.QueueMusic, actions.onAddToQueue),
            MenuEntry(favoriteLabel, favoriteIcon, actions.onToggleFavorite),
        ),
        listOf(
            MenuEntry("Equalizer", Icons.Rounded.Equalizer, actions.onEqualizer),
            MenuEntry("Speed & Pitch", Icons.Rounded.Speed, actions.onSpeedAndPitch),
            MenuEntry("Fade & volume", Icons.Rounded.Tune, actions.onAudioSettings),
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
            MenuEntry("Remove from playlist", Icons.Rounded.ClearAll, actions.onRemoveFromPlaylist),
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
                .padding(bottom = 24.dp)
                .testTag("song_menu_sheet"),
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
                        val isDelete = entry.label.startsWith("Delete")
                        val isActiveFav = actions.isFavorite && entry.label == favoriteLabel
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
                                tint = when {
                                    isDelete -> MaterialTheme.colorScheme.error
                                    isActiveFav -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                            Text(
                                entry.label,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = when {
                                    isDelete -> MaterialTheme.colorScheme.error
                                    isActiveFav -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurface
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

// ---------- Full-screen lyrics (Grand Spotify style) ----------

/**
 * Grand Spotify-style lyrics canvas tinted by album artwork. Highlights the currently sung line
 * with an illuminated pill and bold display typography, keeps past and upcoming lines readable,
 * allows tap-to-seek and manual scroll with instant re-sync, and includes full playback controls.
 */
@Composable
fun FullScreenLyrics(
    song: Song,
    lyricsState: LyricsUiState,
    positionStateFlow: StateFlow<PlaybackPositionState>,
    isPlaying: Boolean,
    isFavorite: Boolean,
    backgroundColor: Color?,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleFavorite: () -> Unit,
    onClose: () -> Unit,
    onOpenLyricsTools: () -> Unit,
    onEditLyrics: (() -> Unit)? = null,
) {
    val accent = backgroundColor ?: MaterialTheme.colorScheme.primary
    val topColor = remember(accent) {
        accent.copy(alpha = 0.78f).compositeOver(Color(0xFF141418))
    }
    val midColor = remember(accent) {
        accent.copy(alpha = 0.44f).compositeOver(Color(0xFF0E0E12))
    }
    val bottomColor = Color(0xFF09090C)

    val positionState by positionStateFlow.collectAsStateWithLifecycle()
    val lines = lyricsState.syncedLines
    val activeIndex by remember(lines) {
        derivedStateOf { LrcParser.findActiveLineIndex(lines, positionState.currentPositionMs) }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var manualScrollActive by remember(song.id) { mutableStateOf(false) }
    var manualScrollSeq by remember(song.id) { mutableIntStateOf(0) }

    val scrollConnection = remember(song.id) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) {
                    manualScrollActive = true
                    manualScrollSeq++
                }
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(song.id) {
        manualScrollActive = false
        listState.scrollToItem(0)
    }

    LaunchedEffect(manualScrollSeq) {
        if (manualScrollActive) {
            delay(4_000L)
            manualScrollActive = false
        }
    }

    LaunchedEffect(activeIndex, manualScrollActive, song.id) {
        if (!manualScrollActive && activeIndex >= 0 && lines.isNotEmpty()) {
            val viewport = listState.layoutInfo.viewportSize.height
            val anchorOffset = if (viewport > 0) -(viewport / 3) else -220
            listState.animateScrollToItem(activeIndex, anchorOffset)
        }
    }

    BackHandler(onBack = onClose)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topColor, midColor, bottomColor)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("full_screen_lyrics"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header: close button, square mini artwork + song title/artist, Edit & Tools actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("lyrics_close_button"),
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Close lyrics",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))
                AlbumArtwork(
                    song = song,
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    iconSize = 18.dp,
                    artworkSize = 80.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        song.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        song.artist,
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (onEditLyrics != null) {
                    IconButton(
                        onClick = onEditLyrics,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("lyrics_edit_button"),
                    ) {
                        Icon(
                            Icons.Rounded.EditNote,
                            contentDescription = "Edit lyrics",
                            tint = Color.White,
                        )
                    }
                }
                IconButton(
                    onClick = onOpenLyricsTools,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("lyrics_tools_button"),
                ) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = "Lyrics timing & search",
                        tint = Color.White,
                    )
                }
            }

            // Lyrics canvas
            Box(modifier = Modifier.weight(1f)) {
                when {
                    lyricsState.isLoading -> CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center),
                    )

                    lines.isNotEmpty() -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(scrollConnection)
                                .verticalEdgeFadeMask()
                                .testTag("full_screen_lyrics_list"),
                            contentPadding = PaddingValues(
                                start = 18.dp,
                                end = 18.dp,
                                top = 88.dp,
                                bottom = 220.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            itemsIndexed(
                                lines,
                                key = { index, line -> "${index}_${line.timestampMs}" },
                            ) { index, line ->
                                val isActive = index == activeIndex
                                val isPast = activeIndex >= 0 && index < activeIndex
                                val targetTextColor = when {
                                    isActive -> Color.White
                                    isPast -> Color.White.copy(alpha = 0.36f)
                                    else -> Color.White.copy(alpha = 0.70f)
                                }
                                val animatedTextColor by animateColorAsState(
                                    targetValue = targetTextColor,
                                    animationSpec = tween(220),
                                    label = "fs_lyric_color_$index",
                                )
                                val animatedBgColor by animateColorAsState(
                                    targetValue = if (isActive) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                                    animationSpec = tween(240),
                                    label = "fs_lyric_bg_$index",
                                )
                                val animatedBorderColor by animateColorAsState(
                                    targetValue = if (isActive) Color.White.copy(alpha = 0.28f) else Color.Transparent,
                                    animationSpec = tween(240),
                                    label = "fs_lyric_border_$index",
                                )
                                val scale by animateFloatAsState(
                                    targetValue = if (isActive) 1.03f else 0.98f,
                                    animationSpec = tween(240),
                                    label = "fs_lyric_scale_$index",
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                            scaleX = scale
                                            scaleY = scale
                                        }
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(animatedBgColor)
                                        .border(1.dp, animatedBorderColor, RoundedCornerShape(20.dp))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                        ) {
                                            manualScrollActive = false
                                            onSeekTo(line.timestampMs)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                        .testTag(if (isActive) "full_screen_lyric_active" else "full_screen_lyric_$index"),
                                ) {
                                    Text(
                                        text = line.text.ifBlank { "♪ ♪ ♪" },
                                        fontFamily = FontFamily.SansSerif,
                                        color = animatedTextColor,
                                        fontSize = if (isActive) 30.sp else 27.sp,
                                        lineHeight = if (isActive) 38.sp else 35.sp,
                                        letterSpacing = (-0.5).sp,
                                        fontWeight = if (isActive) FontWeight.Black else FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        // Floating "Sync with track" pill when manually scrolled
                        androidx.compose.animation.AnimatedVisibility(
                            visible = manualScrollActive && activeIndex >= 0,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.94f))
                                    .clickable {
                                        manualScrollActive = false
                                        scope.launch {
                                            val viewport = listState.layoutInfo.viewportSize.height
                                            val anchorOffset = if (viewport > 0) -(viewport / 3) else -220
                                            listState.animateScrollToItem(activeIndex, anchorOffset)
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                                    .testTag("lyrics_sync_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Sync,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    "Sync with track",
                                    color = Color.Black,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }

                    lyricsState.plainLines.isNotEmpty() -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalEdgeFadeMask()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        lyricsState.plainLines.forEach { text ->
                            Text(
                                text = text,
                                fontFamily = FontFamily.SansSerif,
                                color = Color.White.copy(alpha = 0.94f),
                                fontSize = 26.sp,
                                lineHeight = 35.sp,
                                letterSpacing = (-0.3).sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.height(100.dp))
                    }

                    else -> Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.Lyrics,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        Text(
                            "No lyrics available yet",
                            fontFamily = FontFamily.SansSerif,
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            "Search online matches on LRCLIB or paste your own LRC / plain lyrics.",
                            color = Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = onOpenLyricsTools,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color.Black,
                                ),
                                modifier = Modifier.height(44.dp),
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Search lyrics", fontWeight = FontWeight.Bold)
                            }
                            if (onEditLyrics != null) {
                                OutlinedButton(
                                    onClick = onEditLyrics,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    modifier = Modifier.height(44.dp),
                                ) {
                                    Text("Write lyrics", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            // Bottom playback bar: interactive Slider + Timecode + Transport controls
            val durationMs = positionState.durationMs.coerceAtLeast(1L)
            var isScrubbing by remember { mutableStateOf(false) }
            var scrubFraction by remember { mutableFloatStateOf(0f) }
            val liveFraction = (positionState.currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            val sliderValue = if (isScrubbing) scrubFraction else liveFraction
            val displayPositionMs = if (isScrubbing) (scrubFraction * durationMs).toLong() else positionState.currentPositionMs

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 6.dp, bottom = 18.dp),
            ) {
                Slider(
                    value = sliderValue,
                    onValueChange = { fraction ->
                        isScrubbing = true
                        scrubFraction = fraction.coerceIn(0f, 1f)
                    },
                    onValueChangeFinished = {
                        onSeekTo((scrubFraction * durationMs).toLong())
                        isScrubbing = false
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        formatDuration(displayPositionMs),
                        color = Color.White.copy(alpha = 0.78f),
                        style = TimecodeTextStyle,
                    )
                    Text(
                        formatDuration(positionState.durationMs),
                        color = Color.White.copy(alpha = 0.78f),
                        style = TimecodeTextStyle,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    IconButton(
                        onClick = onSkipPrevious,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous track",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("lyrics_play_pause_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.Black,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next track",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenLyricsTools,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Lyrics sync & search",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
