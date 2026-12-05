package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.style.ResolvedTextDirection
import com.example.R
import com.example.ui.Motion
import kotlin.math.abs
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.core.animate
import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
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

// ---------- Full-screen lyrics (Enhanced Unboxed Bold Canvas + Resizable Dock) ----------

/**
 * Full-screen atmospheric lyrics canvas tinted by album artwork. Renders crisp bold unboxed
 * typography directly over multi-stop ambient lighting, highlights the current line with
 * distance-graduated focus, supports tap-to-seek and manual scroll with instant re-sync,
 * and includes an interactive resizer to collapse or expand the Play/Pause playback dock.
 */
@OptIn(ExperimentalFoundationApi::class)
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
    // Kept fairly dark so white lyrics stay readable even on bright covers
    val topColor = remember(accent) {
        accent.copy(alpha = 0.40f).compositeOver(Color(0xFF0B0B10))
    }
    val midColor = remember(accent) {
        accent.copy(alpha = 0.18f).compositeOver(Color(0xFF08080C))
    }
    val bottomColor = Color(0xFF060609)

    val positionState by positionStateFlow.collectAsStateWithLifecycle()
    val lines = lyricsState.syncedLines
    val activeIndex by remember(lines) {
        derivedStateOf { LrcParser.findActiveLineIndex(lines, positionState.currentPositionMs) }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var manualScrollActive by remember(song.id) { mutableStateOf(false) }
    var manualScrollSeq by remember(song.id) { mutableIntStateOf(0) }

    // Pinch-to-zoom lyrics text size (remembered between sessions, like Spotify)
    val context = LocalContext.current
    val lyricsPrefs = remember { context.getSharedPreferences("lyrics_display", android.content.Context.MODE_PRIVATE) }
    var fontScale by remember { mutableFloatStateOf(lyricsPrefs.getFloat("font_scale", 1f).coerceIn(MIN_LYRICS_SCALE, MAX_LYRICS_SCALE)) }
    // While two fingers are down the text is only zoomed on the GPU (no re-wrapping every frame,
    // which is what made pinching stutter). The real size is applied once when the fingers lift.
    var pinchZoom by remember { mutableFloatStateOf(1f) }
    var pinchPivot by remember { mutableStateOf(TransformOrigin(0f, 0f)) }
    var isPinching by remember { mutableStateOf(false) }
    var scaleHintSeq by remember { mutableIntStateOf(0) }
    var showScaleHint by remember { mutableStateOf(false) }
    LaunchedEffect(scaleHintSeq, isPinching) {
        if (isPinching) {
            showScaleHint = true
        } else if (scaleHintSeq > 0) {
            delay(700L)
            showScaleHint = false
            lyricsPrefs.edit().putFloat("font_scale", fontScale).apply()
        }
    }

    // Swipe down on the header (or pull down at the top of the lyrics) to close
    var closeOffset by remember { mutableFloatStateOf(0f) }
    val closeThresholdPx = with(density) { 110.dp.toPx() }
    val latestOnClose by rememberUpdatedState(onClose)
    val closeDistancePx = with(density) { 900.dp.toPx() }
    fun settleClose(velocityY: Float) {
        val shouldClose = closeOffset > closeThresholdPx || velocityY > 1500f
        scope.launch {
            animate(
                initialValue = closeOffset,
                targetValue = if (shouldClose) closeDistancePx else 0f,
                initialVelocity = velocityY,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                    stiffness = if (shouldClose) {
                        androidx.compose.animation.core.Spring.StiffnessMedium
                    } else {
                        androidx.compose.animation.core.Spring.StiffnessMediumLow
                    },
                ),
            ) { value, _ -> closeOffset = value }
            if (shouldClose) latestOnClose()
        }
    }

    // Play/Pause dock expansion: 1f = Full, 0.5f = Compact, 0f = Mini Bar; dockHidden = fully closed
    val dockExpansion = remember { Animatable(1f) }
    var dockHidden by rememberSaveable { mutableStateOf(false) }
    // How far the controls have been pulled down below the mini bar; they follow the finger
    // and then glide away (or spring back) instead of disappearing in one jump.
    val dockDrop = remember { Animatable(0f) }
    var dockHeightPx by remember { mutableIntStateOf(0) }
    fun settleDock(velocityY: Float, forceClose: Boolean = false) {
        val height = dockHeightPx.toFloat().coerceAtLeast(1f)
        val shouldClose = forceClose || dockDrop.value > height * 0.35f || (dockDrop.value > 0f && velocityY > 1200f)
        scope.launch {
            if (shouldClose) {
                dockDrop.animateTo(
                    targetValue = height,
                    animationSpec = tween(
                        durationMillis = (220 * (1f - dockDrop.value / height)).roundToInt().coerceIn(90, 220),
                        easing = Motion.EmphasizedAccelerate,
                    ),
                )
                dockHidden = true
            } else if (dockDrop.value > 0f) {
                dockDrop.animateTo(
                    targetValue = 0f,
                    initialVelocity = velocityY,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                )
            }
        }
    }
    LaunchedEffect(dockHidden) {
        // Reset the pull when the controls come back, so they appear in their normal place
        if (!dockHidden) dockDrop.snapTo(0f)
    }

    // Long-press a line to pick up to 6 lines and share them as a card (like Spotify)
    var selectionMode by remember(song.id) { mutableStateOf(false) }
    val selectedLines = remember(song.id) { mutableStateListOf<Int>() }
    var shareLines by remember { mutableStateOf<List<String>?>(null) }
    fun toggleLine(index: Int) {
        when {
            index in selectedLines -> {
                selectedLines.remove(index)
                if (selectedLines.isEmpty()) selectionMode = false
            }
            selectedLines.size < MAX_SHARED_LYRIC_LINES -> selectedLines.add(index)
            else -> Toast.makeText(context, "Up to $MAX_SHARED_LYRIC_LINES lines", Toast.LENGTH_SHORT).show()
        }
    }
    fun startSelection(index: Int) {
        selectionMode = true
        if (index !in selectedLines) toggleLine(index)
    }
    fun exitSelection() {
        selectionMode = false
        selectedLines.clear()
    }
    var isResizingDock by remember { mutableStateOf(false) }
    val dragRangePx = with(density) { 130.dp.toPx().coerceAtLeast(1f) }

    val scrollConnection = remember(song.id) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Pushing back up while the screen is pulled down moves the screen first
                if (available.y < 0f && closeOffset > 0f) {
                    val consumed = maxOf(available.y, -closeOffset)
                    closeOffset += consumed
                    return Offset(0f, consumed)
                }
                if (source == NestedScrollSource.UserInput && available.y != 0f) {
                    manualScrollActive = true
                    manualScrollSeq++
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Already at the top and still pulling down: drag the lyrics screen down.
                // Consumed here so the Now Playing card behind does not move.
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    closeOffset += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (closeOffset <= 0f) return Velocity.Zero
                settleClose(available.y)
                return available
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
        }
    }

    LaunchedEffect(song.id) {
        manualScrollActive = false
        closeOffset = 0f
        listState.scrollToItem(0)
    }

    LaunchedEffect(manualScrollSeq) {
        if (manualScrollActive) {
            delay(4_000L)
            manualScrollActive = false
        }
    }

    LaunchedEffect(activeIndex, manualScrollActive, selectionMode, song.id, fontScale) {
        if (!manualScrollActive && !selectionMode && activeIndex >= 0 && lines.isNotEmpty()) {
            listState.glideToLine(activeIndex)
        }
    }

    BackHandler {
        if (selectionMode) exitSelection() else onClose()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, closeOffset.roundToInt()) }
            .background(Brush.verticalGradient(listOf(topColor, midColor, bottomColor)))
            .drawBehind {
                // Soft upper-left atmospheric aura and lower-right warm/cool ambient depth
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.24f),
                            accent.copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.18f, size.height * 0.14f),
                        radius = size.maxDimension * 0.56f,
                    ),
                    radius = size.maxDimension * 0.56f,
                    center = Offset(size.width * 0.18f, size.height * 0.14f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.62f),
                        radius = size.maxDimension * 0.48f,
                    ),
                    radius = size.maxDimension * 0.48f,
                    center = Offset(size.width * 0.88f, size.height * 0.62f),
                )
            }
            .pointerInput(Unit) { detectTapGestures {} }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("full_screen_lyrics"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header: frosted close pill, crisp square artwork, bold track info, Edit & Tools actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        val tracker = VelocityTracker()
                        detectVerticalDragGestures(
                            onDragStart = { tracker.resetTracking() },
                            onDragEnd = { settleClose(tracker.calculateVelocity().y) },
                            onDragCancel = { settleClose(0f) },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                tracker.addPosition(change.uptimeMillis, change.position)
                                closeOffset = (closeOffset + dragAmount).coerceAtLeast(0f)
                            },
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("lyrics_header"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("lyrics_close_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Close lyrics",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))
                AlbumArtwork(
                    song = song,
                    modifier = Modifier
                        .size(42.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp)),
                    shape = RoundedCornerShape(10.dp),
                    iconSize = 18.dp,
                    artworkSize = 84.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        song.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.2).sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        song.artist,
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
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
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.EditNote,
                                contentDescription = "Edit lyrics",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onOpenLyricsTools,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("lyrics_tools_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Tune,
                            contentDescription = "Lyrics timing & search",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Lyrics canvas (floats directly over backdrop — no per-line cards/boxes).
            // Two-finger pinch changes the text size; one finger still scrolls.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clipToBounds()
                    .pointerInput(Unit) {
                        fun commitPinch() {
                            if (!isPinching) return
                            fontScale = (fontScale * pinchZoom).coerceIn(MIN_LYRICS_SCALE, MAX_LYRICS_SCALE)
                            pinchZoom = 1f
                            isPinching = false
                            scaleHintSeq++
                        }
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    if (!isPinching) {
                                        isPinching = true
                                        val centre = event.calculateCentroid(useCurrent = true)
                                        if (centre.isSpecified && size.width > 0 && size.height > 0) {
                                            pinchPivot = TransformOrigin(
                                                (centre.x / size.width).coerceIn(0f, 1f),
                                                (centre.y / size.height).coerceIn(0f, 1f),
                                            )
                                        }
                                    }
                                    val zoom = event.calculateZoom()
                                    if (zoom != 1f) {
                                        pinchZoom = (pinchZoom * zoom)
                                            .coerceIn(MIN_LYRICS_SCALE / fontScale, MAX_LYRICS_SCALE / fontScale)
                                    }
                                    // Stop the list from scrolling while pinching
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                } else {
                                    commitPinch()
                                }
                            } while (event.changes.any { it.pressed })
                            commitPinch()
                        }
                    }
                    .testTag("lyrics_pinch_area"),
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = selectionMode,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .zIndex(3f),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(Color(0xFF1C1C21).copy(alpha = 0.96f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                            .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                            .testTag("lyrics_selection_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { exitSelection() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel selection", tint = Color.White)
                        }
                        Text(
                            "${selectedLines.size} of $MAX_SHARED_LYRIC_LINES lines",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                val texts = selectedLines.sorted().mapNotNull { i ->
                                    if (lines.isNotEmpty()) lines.getOrNull(i)?.text else lyricsState.plainLines.getOrNull(i)
                                }.filter { it.isNotBlank() }
                                if (texts.isNotEmpty()) shareLines = texts
                            },
                            enabled = selectedLines.isNotEmpty(),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.testTag("lyrics_share_button"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showScaleHint,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .zIndex(2f),
                ) {
                    Text(
                        "Text size ${(fontScale * pinchZoom * 100).roundToInt()}%",
                        color = Color.Black,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.95f))
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
                val contentKind = when {
                    lyricsState.isLoading -> 0
                    lines.isNotEmpty() -> 1
                    lyricsState.plainLines.isNotEmpty() -> 2
                    else -> 3
                }
                // Loading -> lyrics -> "no lyrics" fade into each other instead of popping
                Crossfade(
                    targetState = contentKind,
                    animationSpec = tween(durationMillis = 320, easing = Motion.Standard),
                    label = "lyrics_content",
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = pinchZoom
                            scaleY = pinchZoom
                            transformOrigin = pinchPivot
                        },
                ) { kind ->
                Box(modifier = Modifier.fillMaxSize()) {
                when (kind) {
                    0 -> CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center),
                    )

                    1 -> {
                        val pulseTransition = rememberInfiniteTransition(label = "instrumental_pulse")
                        val instrumentalPulse by pulseTransition.animateFloat(
                            initialValue = 0.55f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(900),
                                repeatMode = RepeatMode.Reverse,
                            ),
                            label = "instrumental_dots_alpha",
                        )

                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(scrollConnection)
                                .verticalEdgeFadeMask()
                                .testTag("full_screen_lyrics_list"),
                            contentPadding = PaddingValues(
                                start = 24.dp,
                                end = 24.dp,
                                top = 64.dp,
                                bottom = 156.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(22.dp),
                        ) {
                            itemsIndexed(
                                lines,
                                key = { index, line -> "${index}_${line.timestampMs}" },
                            ) { index, line ->
                                val isActive = index == activeIndex
                                val distance = if (activeIndex >= 0) index - activeIndex else index + 1
                                val isBlankInstrumental = line.text.isBlank()

                                // Upcoming lines stay clearly readable; sung lines fade a little more
                                val isSelected = index in selectedLines
                                val baseAlpha = when {
                                    selectionMode -> if (isSelected) 1f else 0.45f
                                    isActive -> if (isBlankInstrumental) instrumentalPulse else 1f
                                    manualScrollActive -> 0.86f
                                    distance == 1 -> 0.80f
                                    distance == 2 -> 0.68f
                                    distance > 2 -> 0.58f
                                    distance == -1 -> 0.55f
                                    else -> 0.42f
                                }
                                val animatedTextColor by animateColorAsState(
                                    targetValue = Color.White.copy(alpha = baseAlpha),
                                    animationSpec = tween(durationMillis = 450, easing = Motion.Standard),
                                    label = "fs_lyric_color_$index",
                                )
                                // Every line has the same real font size; the active one is only drawn
                                // larger. Changing the real size re-wrapped the text on each line change,
                                // which made the list jump.
                                val scale by animateFloatAsState(
                                    targetValue = if (isActive && !selectionMode) 1f else INACTIVE_LINE_SCALE,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessLow,
                                    ),
                                    label = "fs_lyric_scale_$index",
                                )

                                // Musixmatch-style sweep: the active line fills with white as it is sung
                                val karaoke = isActive && !selectionMode && !isBlankInstrumental
                                val fill = remember { Animatable(0f) }
                                LaunchedEffect(karaoke, isPlaying, line.timestampMs) {
                                    if (!karaoke) {
                                        fill.snapTo(0f)
                                        return@LaunchedEffect
                                    }
                                    val start = line.timestampMs
                                    val songEnd = positionStateFlow.value.durationMs
                                    val end = lines.getOrNull(index + 1)?.timestampMs
                                        ?: if (songEnd > start) minOf(songEnd, start + 6_000L) else start + 6_000L
                                    // Finish a little before the next line starts
                                    val span = ((end - start) * 0.9f).coerceAtLeast(400f)
                                    positionStateFlow.collectLatest { pos ->
                                        val target = ((pos.currentPositionMs - start) / span).coerceIn(0f, 1f)
                                        // Only jump on a real seek; small drift is absorbed by the glide
                                        if (abs(target - fill.value) > 0.06f) fill.snapTo(target)
                                        if (isPlaying && fill.value < 1f) {
                                            fill.animateTo(
                                                targetValue = 1f,
                                                animationSpec = tween(
                                                    durationMillis = ((1f - fill.value) * span).roundToInt().coerceAtLeast(1),
                                                    easing = LinearEasing,
                                                ),
                                            )
                                        }
                                    }
                                }
                                val layoutHolder = remember { LyricLayoutHolder() }
                                val featherPx = with(density) { 18.dp.toPx() }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            transformOrigin = TransformOrigin(if (isRtlText(line.text)) 1f else 0f, 0.5f)
                                            scaleX = scale
                                            scaleY = scale
                                        }
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selectionMode && isSelected) Color.White.copy(alpha = 0.14f) else Color.Transparent,
                                        )
                                        .combinedClickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onLongClick = { if (!isBlankInstrumental) startSelection(index) },
                                            onClick = {
                                                if (selectionMode) {
                                                    if (!isBlankInstrumental) toggleLine(index)
                                                } else {
                                                    manualScrollActive = false
                                                    onSeekTo(line.timestampMs)
                                                }
                                            },
                                        )
                                        .padding(horizontal = if (selectionMode) 8.dp else 0.dp, vertical = 2.dp)
                                        .testTag(if (isActive) "full_screen_lyric_active" else "full_screen_lyric_$index"),
                                ) {
                                    Text(
                                        text = if (isBlankInstrumental) "•  •  •" else line.text,
                                        fontFamily = LyricsFont,
                                        color = animatedTextColor,
                                        fontSize = (LYRIC_FONT_SIZE * fontScale).sp,
                                        lineHeight = (LYRIC_LINE_HEIGHT * fontScale).sp,
                                        letterSpacing = (-0.5).sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        onTextLayout = { layoutHolder.value = it },
                                        modifier = Modifier.drawWithContent {
                                            val layout = layoutHolder.value
                                            if (karaoke && layout != null) {
                                                drawKaraokeLine(layout, fill.value, featherPx)
                                            } else {
                                                drawContent()
                                            }
                                        },
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            // Soft dark shadow keeps text sharp on any cover color
                                            shadow = Shadow(
                                                color = Color.Black.copy(alpha = 0.38f),
                                                offset = Offset(0f, 2f),
                                                blurRadius = 10f,
                                            ),
                                        ),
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
                                .padding(bottom = 14.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.95f))
                                    .clickable {
                                        manualScrollActive = false
                                        scope.launch { listState.glideToLine(activeIndex) }
                                    }
                                    .padding(horizontal = 18.dp, vertical = 10.dp)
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

                    2 -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalEdgeFadeMask()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        lyricsState.plainLines.forEachIndexed { index, text ->
                            val isSelected = index in selectedLines
                            Text(
                                text = text,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selectionMode && isSelected) Color.White.copy(alpha = 0.14f) else Color.Transparent,
                                    )
                                    .combinedClickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onLongClick = { if (text.isNotBlank()) startSelection(index) },
                                        onClick = { if (selectionMode && text.isNotBlank()) toggleLine(index) },
                                    )
                                    .padding(horizontal = if (selectionMode) 8.dp else 0.dp),
                                fontFamily = LyricsFont,
                                color = Color.White.copy(alpha = if (selectionMode && !isSelected) 0.45f else 0.94f),
                                fontSize = (LYRIC_FONT_SIZE * INACTIVE_LINE_SCALE * fontScale).sp,
                                lineHeight = (LYRIC_LINE_HEIGHT * INACTIVE_LINE_SCALE * fontScale).sp,
                                letterSpacing = (-0.5).sp,
                                fontWeight = FontWeight.ExtraBold,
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
                            fontFamily = LyricsFont,
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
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
                }
            }

            // Resizable Play/Pause dock with interactive drag/tap handle bar
            val expansion = dockExpansion.value.coerceIn(0f, 1f)
            val durationMs = positionState.durationMs.coerceAtLeast(1L)
            var isScrubbing by remember { mutableStateOf(false) }
            var scrubFraction by remember { mutableFloatStateOf(0f) }
            val liveFraction = (positionState.currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            val sliderValue = if (isScrubbing) scrubFraction else liveFraction
            val displayPositionMs = if (isScrubbing) (scrubFraction * durationMs).toLong() else positionState.currentPositionMs

            val isMiniDock = expansion <= 0.18f

            // When the controls are fully closed only a small handle is left to bring them back
            androidx.compose.animation.AnimatedVisibility(
                visible = dockHidden,
                enter = fadeIn(tween(durationMillis = 220, delayMillis = 140)),
                exit = fadeOut(tween(90)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            dockHidden = false
                            scope.launch { dockExpansion.snapTo(0.5f) }
                        }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures { change, dragAmount ->
                                if (dragAmount < -6f) {
                                    change.consume()
                                    dockHidden = false
                                    scope.launch { dockExpansion.snapTo(0.5f) }
                                }
                            }
                        }
                        .semantics { contentDescription = "Show playback controls" }
                        .testTag("lyrics_controls_show_handle"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.4f)),
                    )
                }
            }

            // Coming back: the space opens and the controls rise into it. Leaving: by the time this
            // runs the controls have already slid out of sight, so only the empty space closes.
            androidx.compose.animation.AnimatedVisibility(
                visible = !dockHidden,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 380, easing = Motion.EmphasizedDecelerate),
                    expandFrom = Alignment.Top,
                ) + slideInVertically(
                    animationSpec = tween(durationMillis = 380, easing = Motion.EmphasizedDecelerate),
                    initialOffsetY = { it / 2 },
                ) + fadeIn(tween(durationMillis = 200)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 260, easing = Motion.Standard),
                    shrinkTowards = Alignment.Top,
                ) + fadeOut(tween(durationMillis = 120)),
            ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { dockHeightPx = it.height }
                    .graphicsLayer {
                        val drop = dockDrop.value
                        translationY = drop
                        alpha = if (dockHeightPx > 0) (1f - drop / dockHeightPx).coerceIn(0f, 1f) else 1f
                    }
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(Color(0xFF0A0A0E).copy(alpha = 0.84f))
                    .border(
                        width = 0.75.dp,
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    )
                    .padding(horizontal = 20.dp)
                    .padding(bottom = if (isMiniDock) 10.dp else lerp(10.dp, 18.dp, expansion))
                    .testTag("lyrics_playback_dock"),
            ) {
                // Interactive resizer handle: drag vertically or tap to cycle Full -> Compact -> Mini
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (dockExpansion.value <= 0.2f) {
                                // Mini bar -> fully closed, gliding down out of sight
                                settleDock(velocityY = 0f, forceClose = true)
                                return@clickable
                            }
                            val nextTarget = if (dockExpansion.value > 0.75f) 0.5f else 0f
                            scope.launch {
                                dockExpansion.animateTo(
                                    targetValue = nextTarget,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            }
                        }
                        .pointerInput(dragRangePx) {
                            val tracker = VelocityTracker()
                            var liveExpansion = 1f
                            detectVerticalDragGestures(
                                onDragStart = {
                                    isResizingDock = true
                                    tracker.resetTracking()
                                    liveExpansion = dockExpansion.value
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    val drop = dockDrop.value
                                    when {
                                        // Pulling back up while the controls are pulled down: raise them first
                                        drop > 0f && dragAmount < 0f -> {
                                            val next = (drop + dragAmount).coerceAtLeast(0f)
                                            scope.launch { dockDrop.snapTo(next) }
                                        }
                                        // Already at the mini bar and still pulling down: the controls follow the finger
                                        liveExpansion <= 0.001f && dragAmount > 0f -> {
                                            val next = (drop + dragAmount).coerceAtMost(dockHeightPx.toFloat().coerceAtLeast(1f))
                                            scope.launch { dockDrop.snapTo(next) }
                                        }
                                        else -> {
                                            liveExpansion = (liveExpansion - (dragAmount / dragRangePx)).coerceIn(0f, 1f)
                                            val next = liveExpansion
                                            scope.launch { dockExpansion.snapTo(next) }
                                        }
                                    }
                                },
                                onDragEnd = {
                                    isResizingDock = false
                                    val velocityY = tracker.calculateVelocity().y
                                    if (dockDrop.value > 0f) {
                                        settleDock(velocityY)
                                        return@detectVerticalDragGestures
                                    }
                                    // Snap to the nearest size, nudged by the fling direction
                                    val v = liveExpansion - velocityY / 6000f
                                    val snapped = when {
                                        v < 0.25f -> 0f
                                        v < 0.72f -> 0.5f
                                        else -> 1f
                                    }
                                    scope.launch {
                                        dockExpansion.animateTo(
                                            targetValue = snapped,
                                            initialVelocity = -velocityY / dragRangePx,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow,
                                            ),
                                        )
                                    }
                                },
                                onDragCancel = {
                                    isResizingDock = false
                                    settleDock(0f)
                                },
                            )
                        }
                        .semantics {
                            contentDescription = when {
                                isMiniDock -> "Resize controls bar, currently compact mini, tap to expand"
                                expansion < 0.72f -> "Resize controls bar, currently medium, tap to minimize"
                                else -> "Resize controls bar, currently full, tap to shrink"
                            }
                        }
                        .testTag("lyrics_controls_resizer"),
                    contentAlignment = Alignment.Center,
                ) {
                    val pillWidth by animateDpAsState(
                        targetValue = if (isResizingDock) 56.dp else 40.dp,
                        animationSpec = tween(150),
                        label = "resizer_pill_width",
                    )
                    val pillColor by animateColorAsState(
                        targetValue = Color.White.copy(alpha = if (isResizingDock) 0.72f else 0.34f),
                        animationSpec = tween(150),
                        label = "resizer_pill_color",
                    )
                    Box(
                        modifier = Modifier
                            .width(pillWidth)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(pillColor),
                    )
                }

                if (isMiniDock) {
                    // Sleek single-row Mini Bar mode
                    LyricsSeekBar(
                        progress = sliderValue,
                        onProgressChange = { fraction ->
                            isScrubbing = true
                            scrubFraction = fraction
                        },
                        onProgressChangeFinished = {
                            onSeekTo((scrubFraction * durationMs).toLong())
                            isScrubbing = false
                        },
                        trackHeight = 3.5.dp,
                        thumbRadius = 5.dp,
                        touchHeight = 20.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                                tint = if (isFavorite) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = onSkipPrevious,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous track",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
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
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        IconButton(
                            onClick = onSkipNext,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next track",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Text(
                            formatDuration(displayPositionMs),
                            color = Color.White.copy(alpha = 0.78f),
                            style = TimecodeTextStyle,
                            modifier = Modifier.padding(end = 6.dp),
                        )
                    }
                } else {
                    // Fluidly scaled Compact <-> Full dock
                    val normalized = ((expansion - 0.18f) / 0.82f).coerceIn(0f, 1f)
                    val playPauseSize = lerp(46.dp, 64.dp, normalized)
                    val playPauseIconSize = lerp(25.dp, 34.dp, normalized)
                    val skipIconSize = lerp(26.dp, 32.dp, normalized)
                    val actionButtonSize = lerp(42.dp, 48.dp, normalized)
                    val controlsSpacing = lerp(2.dp, 8.dp, normalized)

                    LyricsSeekBar(
                        progress = sliderValue,
                        onProgressChange = { fraction ->
                            isScrubbing = true
                            scrubFraction = fraction
                        },
                        onProgressChangeFinished = {
                            onSeekTo((scrubFraction * durationMs).toLong())
                            isScrubbing = false
                        },
                        trackHeight = lerp(3.5.dp, 5.dp, normalized),
                        thumbRadius = lerp(5.5.dp, 7.dp, normalized),
                        touchHeight = lerp(24.dp, 30.dp, normalized),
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

                    Spacer(modifier = Modifier.height(controlsSpacing))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.size(actionButtonSize),
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                                tint = if (isFavorite) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(lerp(20.dp, 24.dp, normalized)),
                            )
                        }
                        IconButton(
                            onClick = onSkipPrevious,
                            modifier = Modifier.size(actionButtonSize),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous track",
                                tint = Color.White,
                                modifier = Modifier.size(skipIconSize),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(playPauseSize)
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
                                modifier = Modifier.size(playPauseIconSize),
                            )
                        }
                        IconButton(
                            onClick = onSkipNext,
                            modifier = Modifier.size(actionButtonSize),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next track",
                                tint = Color.White,
                                modifier = Modifier.size(skipIconSize),
                            )
                        }
                        IconButton(
                            onClick = onOpenLyricsTools,
                            modifier = Modifier.size(actionButtonSize),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Lyrics sync & search",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(lerp(20.dp, 22.dp, normalized)),
                            )
                        }
                    }
                }
            }
            }
        }
    }

    shareLines?.let { chosen ->
        LyricsShareSheet(
            song = song,
            lines = chosen,
            coverColor = backgroundColor,
            onDismiss = {
                shareLines = null
                exitSelection()
            },
        )
    }
}

private const val MIN_LYRICS_SCALE = 0.7f
private const val MAX_LYRICS_SCALE = 1.7f

/** Real font size of every synced line (sp, before the pinch size is applied). */
private const val LYRIC_FONT_SIZE = 30f
private const val LYRIC_LINE_HEIGHT = 38f

/** Lines other than the one being sung are drawn this much smaller. */
private const val INACTIVE_LINE_SCALE = 0.93f

/** How bright the not-yet-sung part of the active line is. */
private const val UNSUNG_ALPHA = 0.38f

/**
 * Heavy, rounded geometric sans like Musixmatch's lyrics view (Plus Jakarta Sans, static bold
 * files so the weight is really heavy instead of a faked bold).
 */
private val LyricsFont = FontFamily(
    Font(R.font.jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.jakarta_bold, FontWeight.Bold),
    Font(R.font.jakarta_extrabold, FontWeight.ExtraBold),
)

/** Holds a line's text layout for drawing, without causing recomposition. */
private class LyricLayoutHolder {
    var value: TextLayoutResult? = null
}

/** True when the first letter of [text] is from a right-to-left script (Arabic, Hebrew...). */
private fun isRtlText(text: String): Boolean {
    for (ch in text) {
        when (Character.getDirectionality(ch)) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return true
            Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return false
        }
    }
    return false
}

/**
 * Draws the active line in two passes: dim, then bright with a soft-edged mask that sweeps
 * through the wrapped lines in reading order (right to left for Arabic).
 * Runs only in the draw phase, so the sweep never recomposes or re-measures anything.
 */
private fun androidx.compose.ui.graphics.drawscope.ContentDrawScope.drawKaraokeLine(
    layout: TextLayoutResult,
    fill: Float,
    featherPx: Float,
) {
    val pad = 28f
    val bounds = Rect(Offset.Zero, size).inflate(pad)
    val canvas = drawContext.canvas

    canvas.saveLayer(bounds, Paint().apply { alpha = UNSUNG_ALPHA })
    drawContent()
    canvas.restore()
    if (fill <= 0f) return

    canvas.saveLayer(bounds, Paint())
    drawContent()
    val lineCount = layout.lineCount
    var total = 0f
    for (i in 0 until lineCount) total += (layout.getLineRight(i) - layout.getLineLeft(i)).coerceAtLeast(0f)
    var remaining = fill * total
    for (i in 0 until lineCount) {
        val left = layout.getLineLeft(i)
        val right = layout.getLineRight(i)
        val width = (right - left).coerceAtLeast(0f)
        val top = if (i == 0) -pad else layout.getLineTop(i)
        val bottom = if (i == lineCount - 1) size.height + pad else layout.getLineBottom(i)
        val bandTopLeft = Offset(-pad, top)
        val bandSize = Size(size.width + pad * 2, (bottom - top).coerceAtLeast(0f))
        val sung = remaining.coerceIn(0f, width)
        remaining -= width
        when {
            sung >= width -> drawRect(Color.Black, bandTopLeft, bandSize, blendMode = BlendMode.DstIn)
            sung <= 0f -> drawRect(Color.Transparent, bandTopLeft, bandSize, blendMode = BlendMode.DstIn)
            else -> {
                val rtl = layout.getParagraphDirection(layout.getLineStart(i)) == ResolvedTextDirection.Rtl
                val brush = if (rtl) {
                    val edge = right - sung
                    Brush.horizontalGradient(
                        0f to Color.Transparent,
                        1f to Color.Black,
                        startX = edge - featherPx,
                        endX = edge,
                    )
                } else {
                    val edge = left + sung
                    Brush.horizontalGradient(
                        0f to Color.Black,
                        1f to Color.Transparent,
                        startX = edge,
                        endX = edge + featherPx,
                    )
                }
                drawRect(brush, bandTopLeft, bandSize, blendMode = BlendMode.DstIn)
            }
        }
    }
    canvas.restore()
}

/**
 * Glides the list so [index] sits about a third of the way down, with one smooth eased scroll
 * (instead of the default spring jump). Falls back to a jump when the line is off screen.
 */
private suspend fun LazyListState.glideToLine(index: Int) {
    val info = layoutInfo
    val viewport = info.viewportSize.height
    val anchor = if (viewport > 0) viewport / 3 else 220
    val item = info.visibleItemsInfo.firstOrNull { it.index == index }
    if (item == null) {
        animateScrollToItem(index, -anchor)
        return
    }
    val delta = (item.offset - anchor).toFloat()
    if (abs(delta) < 1f) return
    animateScrollBy(
        value = delta,
        animationSpec = tween(durationMillis = 650, easing = Motion.Standard),
    )
}

@Composable
private fun LyricsSeekBar(
    progress: Float,
    onProgressChange: (Float) -> Unit,
    onProgressChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    trackHeight: Dp = 4.5.dp,
    thumbRadius: Dp = 6.5.dp,
    touchHeight: Dp = 28.dp,
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    var isPressed by remember { mutableStateOf(false) }
    val activeTrackHeight by animateDpAsState(
        targetValue = if (isPressed) trackHeight + 2.dp else trackHeight,
        animationSpec = tween(120),
        label = "seekbar_track_height",
    )
    val activeThumbRadius by animateDpAsState(
        targetValue = if (isPressed) thumbRadius + 2.5.dp else thumbRadius,
        animationSpec = tween(120),
        label = "seekbar_thumb_radius",
    )

    BoxWithConstraints(
        modifier = modifier
            .height(touchHeight)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(clampedProgress, 0f..1f)
                setProgress { target ->
                    val clamped = target.coerceIn(0f, 1f)
                    onProgressChange(clamped)
                    onProgressChangeFinished()
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    onProgressChange((offset.x / width).coerceIn(0f, 1f))
                    onProgressChangeFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isPressed = true
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        onProgressChange((offset.x / width).coerceIn(0f, 1f))
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        onProgressChange((change.position.x / width).coerceIn(0f, 1f))
                    },
                    onDragEnd = {
                        isPressed = false
                        onProgressChangeFinished()
                    },
                    onDragCancel = {
                        isPressed = false
                        onProgressChangeFinished()
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackPx = activeTrackHeight.toPx()
            val radiusPx = activeThumbRadius.toPx()
            val centerY = size.height / 2f
            val cornerRadius = CornerRadius(trackPx / 2f, trackPx / 2f)
            val playableWidth = (size.width - radiusPx * 2f).coerceAtLeast(1f)
            val thumbCenterX = radiusPx + playableWidth * clampedProgress

            // Inactive track
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(radiusPx, centerY - trackPx / 2f),
                size = Size(playableWidth, trackPx),
                cornerRadius = cornerRadius,
            )
            // Active fill
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(radiusPx, centerY - trackPx / 2f),
                size = Size((thumbCenterX - radiusPx).coerceAtLeast(0f), trackPx),
                cornerRadius = cornerRadius,
            )
            // Soft outer halo while dragging + solid circular thumb
            if (isPressed) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.24f),
                    radius = radiusPx * 1.65f,
                    center = Offset(thumbCenterX, centerY),
                )
            }
            drawCircle(
                color = Color.White,
                radius = radiusPx,
                center = Offset(thumbCenterX, centerY),
            )
        }
    }
}

