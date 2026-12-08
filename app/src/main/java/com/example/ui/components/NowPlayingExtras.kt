package com.example.ui.components

import android.media.MediaMetadataRetriever
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonPin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.LrcParser
import com.example.data.model.LyricLine
import com.example.data.model.Song
import com.example.playback.PlaybackPositionState
import com.example.ui.LyricsUiState
import com.example.ui.Motion
import com.example.ui.theme.TimecodeTextStyle
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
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

private val LRC_TAG_INLINE_REGEX = Regex("""\[(?:(\d{1,2}):)?(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

internal fun formatLrcTimestamp(positionMs: Long): String {
    val clamped = positionMs.coerceAtLeast(0L)
    val totalSeconds = clamped / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val centiseconds = (clamped % 1000L) / 10L
    return String.format(Locale.US, "[%02d:%02d.%02d]", minutes, seconds, centiseconds)
}

internal fun shiftLrcTimestamps(raw: String, deltaMs: Long): String =
    LRC_TAG_INLINE_REGEX.replace(raw) { match ->
        val hours = match.groupValues[1].toLongOrNull() ?: 0L
        val minutes = match.groupValues[2].toLongOrNull() ?: 0L
        val seconds = match.groupValues[3].toLongOrNull() ?: 0L
        val fractionRaw = match.groupValues[4]
        val millis = when (fractionRaw.length) {
            0 -> 0L
            1 -> (fractionRaw.toLongOrNull() ?: 0L) * 100L
            2 -> (fractionRaw.toLongOrNull() ?: 0L) * 10L
            else -> fractionRaw.take(3).toLongOrNull() ?: 0L
        }
        val shifted = ((hours * 3_600_000L) + (minutes * 60_000L) + (seconds * 1_000L) + millis + deltaMs)
            .coerceAtLeast(0L)
        formatLrcTimestamp(shifted)
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditLyricsSheet(
    song: Song,
    initialText: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    currentPositionMs: (() -> Long)? = null,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var fieldValue by remember(song.id, initialText) {
        mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
    }
    var undoText by remember(song.id) { mutableStateOf<String?>(null) }

    val parsedCount by remember(fieldValue.text) {
        derivedStateOf { LrcParser.parse(fieldValue.text).size }
    }
    val nonBlankCount by remember(fieldValue.text) {
        derivedStateOf { fieldValue.text.lineSequence().count { it.isNotBlank() } }
    }
    val statusBadge = when {
        fieldValue.text.isBlank() -> "Empty · clears custom lyrics"
        parsedCount > 0 -> "Synced LRC · $parsedCount lines"
        else -> "Plain text · $nonBlankCount lines"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .testTag("edit_lyrics_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Edit lyrics",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                )
                Text(
                    text = statusBadge,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (parsedCount > 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (parsedCount > 0) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("edit_lyrics_status_badge"),
                )
            }
            Text(
                "${song.title} — ${song.artist}",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            // Quick LRC & Clipboard Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorActionChip(
                    label = if (currentPositionMs != null) "+ Sync tag" else "+ [00:00.00]",
                    icon = Icons.Rounded.Schedule,
                    testTag = "edit_lyrics_stamp_chip",
                ) {
                    val stamp = formatLrcTimestamp(currentPositionMs?.invoke() ?: 0L) + " "
                    val current = fieldValue.text
                    val selStart = fieldValue.selection.start.coerceIn(0, current.length)
                    val selEnd = fieldValue.selection.end.coerceIn(0, current.length)
                    val prefixNewline = if (selStart > 0 && current[selStart - 1] != '\n') "\n" else ""
                    val inserted = prefixNewline + stamp
                    val updated = current.replaceRange(selStart, selEnd, inserted)
                    val cursor = selStart + inserted.length
                    fieldValue = TextFieldValue(updated, TextRange(cursor))
                    undoText = null
                }

                if (parsedCount > 0) {
                    EditorActionChip(
                        label = "-0.5s",
                        icon = null,
                        testTag = "edit_lyrics_shift_earlier",
                    ) {
                        val shifted = shiftLrcTimestamps(fieldValue.text, -500L)
                        fieldValue = fieldValue.copy(text = shifted)
                    }
                    EditorActionChip(
                        label = "+0.5s",
                        icon = null,
                        testTag = "edit_lyrics_shift_later",
                    ) {
                        val shifted = shiftLrcTimestamps(fieldValue.text, 500L)
                        fieldValue = fieldValue.copy(text = shifted)
                    }
                }

                EditorActionChip(
                    label = "Paste",
                    icon = Icons.Rounded.ContentPaste,
                    testTag = "edit_lyrics_paste_chip",
                ) {
                    val clip = clipboard.getText()?.text
                    if (clip.isNullOrBlank()) {
                        Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                    } else {
                        fieldValue = TextFieldValue(clip, TextRange(clip.length))
                        undoText = null
                    }
                }

                if (fieldValue.text.isNotEmpty()) {
                    EditorActionChip(
                        label = "Clear",
                        icon = Icons.Rounded.ClearAll,
                        testTag = "edit_lyrics_clear_chip",
                    ) {
                        undoText = fieldValue.text
                        fieldValue = TextFieldValue("")
                    }
                } else if (undoText != null) {
                    EditorActionChip(
                        label = "Undo clear",
                        icon = null,
                        testTag = "edit_lyrics_undo_chip",
                    ) {
                        val restored = undoText.orEmpty()
                        fieldValue = TextFieldValue(restored, TextRange(restored.length))
                        undoText = null
                    }
                }
            }

            OutlinedTextField(
                value = fieldValue,
                onValueChange = {
                    fieldValue = it
                    if (it.text.isNotEmpty()) undoText = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 210.dp, max = 380.dp)
                    .testTag("edit_lyrics_input"),
                shape = RoundedCornerShape(18.dp),
                placeholder = { Text("[00:12.00] First line…\nTap + Sync tag to stamp while listening") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
            )

            Button(
                onClick = {
                    onSave(fieldValue.text)
                    onDismiss()
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("edit_lyrics_save_button"),
            ) {
                Text("Save lyrics", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun EditorActionChip(
    label: String,
    icon: ImageVector?,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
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
    lyricsOffsetMs: Long = 0L,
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
    val plainLines = lyricsState.plainLines
    val activeIndex by remember(lines) {
        derivedStateOf { LrcParser.findActiveLineIndex(lines, positionState.currentPositionMs) }
    }
    val listState = rememberLazyListState()
    val plainListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val clipboard = LocalClipboardManager.current

    var manualScrollActive by remember(song.id) { mutableStateOf(false) }
    var manualScrollSeq by remember(song.id) { mutableIntStateOf(0) }

    // Pinch-to-zoom & toolbar text size + alignment preferences (remembered across sessions)
    val context = LocalContext.current
    val lyricsPrefs = remember { context.getSharedPreferences("lyrics_display", android.content.Context.MODE_PRIVATE) }
    var fontScale by remember { mutableFloatStateOf(lyricsPrefs.getFloat("font_scale", 1f).coerceIn(MIN_LYRICS_SCALE, MAX_LYRICS_SCALE)) }
    var centeredAlign by remember { mutableStateOf(lyricsPrefs.getBoolean("center_align", false)) }
    var showSearchBar by remember(song.id) { mutableStateOf(false) }
    var searchQuery by remember(song.id) { mutableStateOf("") }
    var activeMatchCursor by remember(song.id) { mutableIntStateOf(0) }
    var showTextSizeBar by remember { mutableStateOf(false) }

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

    fun updateFontScale(nextScale: Float) {
        fontScale = nextScale.coerceIn(MIN_LYRICS_SCALE, MAX_LYRICS_SCALE)
        lyricsPrefs.edit().putFloat("font_scale", fontScale).apply()
        scaleHintSeq++
    }

    fun toggleAlignment() {
        centeredAlign = !centeredAlign
        lyricsPrefs.edit().putBoolean("center_align", centeredAlign).apply()
    }

    // How the sung line lights up, chosen per song: whole line, word by word, or a smooth sweep
    var lyricMode by remember(song.id) {
        mutableIntStateOf(
            lyricsPrefs.getInt("mode_${song.id}", lyricsPrefs.getInt("mode_default", LYRIC_MODE_SWEEP))
                .coerceIn(LYRIC_MODE_LINE, LYRIC_MODE_SWEEP),
        )
    }
    var modeHintSeq by remember { mutableIntStateOf(0) }
    var showModeHint by remember { mutableStateOf(false) }
    LaunchedEffect(modeHintSeq) {
        if (modeHintSeq > 0) {
            showModeHint = true
            delay(1_100L)
            showModeHint = false
        }
    }
    fun cycleLyricMode() {
        lyricMode = (lyricMode + 1) % 3
        lyricsPrefs.edit()
            .putInt("mode_${song.id}", lyricMode)
            .putInt("mode_default", lyricMode)
            .apply()
        modeHintSeq++
    }

    // Search match calculation across whichever mode is active
    val searchMatches by remember(searchQuery, lines, plainLines) {
        derivedStateOf {
            val q = searchQuery.trim()
            if (q.isEmpty()) {
                emptyList()
            } else if (lines.isNotEmpty()) {
                lines.mapIndexedNotNull { idx, line ->
                    if (line.text.contains(q, ignoreCase = true)) idx else null
                }
            } else {
                plainLines.mapIndexedNotNull { idx, line ->
                    if (line.contains(q, ignoreCase = true)) idx else null
                }
            }
        }
    }
    LaunchedEffect(searchQuery, searchMatches) {
        activeMatchCursor = 0
        val firstMatch = searchMatches.firstOrNull()
        if (firstMatch != null) {
            manualScrollActive = true
            manualScrollSeq++
            if (lines.isNotEmpty()) {
                listState.glideToLine(firstMatch)
            } else {
                plainListState.glideToLine(firstMatch)
            }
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
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = if (shouldClose) Spring.StiffnessMedium else Spring.StiffnessMediumLow,
                ),
            ) { value, _ -> closeOffset = value }
            if (shouldClose) latestOnClose()
        }
    }

    // Long-press a line (or tap Share pill) to pick up to 6 lines and share them as a card or copy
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
    fun selectedQuoteTexts(): List<String> = selectedLines.sorted().mapNotNull { i ->
        if (lines.isNotEmpty()) lines.getOrNull(i)?.text else plainLines.getOrNull(i)
    }.filter { it.isNotBlank() }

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
        plainListState.scrollToItem(0)
    }

    LaunchedEffect(manualScrollSeq, showSearchBar) {
        if (manualScrollActive && !showSearchBar) {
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
        when {
            selectionMode -> exitSelection()
            showSearchBar -> {
                showSearchBar = false
                searchQuery = ""
            }
            showTextSizeBar -> showTextSizeBar = false
            else -> onClose()
        }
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
            // Header: frosted close pill, crisp square artwork, bold track info, Mode, Edit & Tools actions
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
                    .padding(horizontal = 12.dp, vertical = 8.dp)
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

                // Line / Word / Sweep: how the sung line lights up (saved for this song)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 2.dp)
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable { cycleLyricMode() }
                        .padding(horizontal = 12.dp)
                        .semantics { contentDescription = "Highlight style: ${lyricModeName(lyricMode)}. Tap to change" }
                        .testTag("lyrics_mode_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = lyricMode,
                        transitionSpec = {
                            (fadeIn(tween(180)) + slideInVertically(tween(220, easing = Motion.EmphasizedDecelerate)) { it / 2 })
                                .togetherWith(fadeOut(tween(110)) + slideOutVertically(tween(160)) { -it / 2 })
                        },
                        label = "lyric_mode_label",
                    ) { mode ->
                        Text(
                            text = when (mode) {
                                LYRIC_MODE_LINE -> "Line"
                                LYRIC_MODE_WORD -> "Word"
                                else -> "Sweep"
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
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

            // Secondary slim frosted utility strip: Find, Text size, Align, Share quote, Copy, Timing offset
            if (!lyricsState.isLoading && lyricsState.hasLyrics) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("lyrics_quick_actions"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LyricsQuickChip(
                        label = "Find",
                        icon = Icons.Rounded.Search,
                        active = showSearchBar,
                        testTag = "lyrics_find_button",
                    ) {
                        showSearchBar = !showSearchBar
                        if (!showSearchBar) searchQuery = "" else showTextSizeBar = false
                    }
                    LyricsQuickChip(
                        label = "${(fontScale * 100).roundToInt()}%",
                        icon = Icons.Rounded.FormatSize,
                        active = showTextSizeBar,
                        testTag = "lyrics_text_size_button",
                    ) {
                        showTextSizeBar = !showTextSizeBar
                        if (showTextSizeBar) showSearchBar = false
                    }
                    LyricsQuickChip(
                        label = if (centeredAlign) "Centered" else "Left",
                        icon = if (centeredAlign) {
                            Icons.Rounded.FormatAlignCenter
                        } else {
                            Icons.AutoMirrored.Rounded.FormatAlignLeft
                        },
                        active = centeredAlign,
                        testTag = "lyrics_align_button",
                    ) { toggleAlignment() }
                    LyricsQuickChip(
                        label = "Share quote",
                        icon = Icons.Rounded.Share,
                        active = selectionMode,
                        testTag = "lyrics_quick_share_button",
                    ) {
                        if (selectionMode) {
                            exitSelection()
                        } else {
                            val defaultIdx = when {
                                lines.isNotEmpty() -> {
                                    val candidate = activeIndex.takeIf { it in lines.indices && lines[it].text.isNotBlank() }
                                        ?: lines.indexOfFirst { it.text.isNotBlank() }
                                    candidate
                                }
                                else -> plainLines.indexOfFirst { it.isNotBlank() }
                            }
                            if (defaultIdx >= 0) startSelection(defaultIdx)
                        }
                    }
                    LyricsQuickChip(
                        label = "Copy all",
                        icon = Icons.Rounded.ContentCopy,
                        active = false,
                        testTag = "lyrics_copy_all_button",
                    ) {
                        val body = if (lines.isNotEmpty()) {
                            lines.map { it.text }.filter { it.isNotBlank() }.joinToString("\n")
                        } else {
                            plainLines.filter { it.isNotBlank() }.joinToString("\n")
                        }
                        if (body.isNotBlank()) {
                            clipboard.setText(AnnotatedString("${song.title} — ${song.artist}\n\n$body"))
                            Toast.makeText(context, "Lyrics copied", Toast.LENGTH_SHORT).show()
                        }
                    }
                    if (lyricsOffsetMs != 0L) {
                        val sec = lyricsOffsetMs / 1000.0
                        val sign = if (lyricsOffsetMs > 0) "+" else ""
                        LyricsQuickChip(
                            label = "Timing ${sign}${"%.1f".format(sec)}s",
                            icon = Icons.Rounded.Schedule,
                            active = true,
                            testTag = "lyrics_offset_chip",
                            onClick = onOpenLyricsTools,
                        )
                    }
                }
            }

            // Expandable inline search-within-lyrics bar
            AnimatedVisibility(
                visible = showSearchBar,
                enter = expandVertically(tween(220, easing = Motion.EmphasizedDecelerate)) + fadeIn(),
                exit = shrinkVertically(tween(180)) + fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                        .testTag("lyrics_search_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Find word or phrase…",
                                color = Color.White.copy(alpha = 0.55f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                            cursorBrush = SolidColor(Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lyrics_search_input"),
                        )
                    }
                    if (searchQuery.isNotBlank()) {
                        Text(
                            text = if (searchMatches.isEmpty()) {
                                "0"
                            } else {
                                "${activeMatchCursor + 1}/${searchMatches.size}"
                            },
                            color = Color.White.copy(alpha = 0.78f),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                        if (searchMatches.size > 1) {
                            IconButton(
                                onClick = {
                                    activeMatchCursor = (activeMatchCursor - 1 + searchMatches.size) % searchMatches.size
                                    val target = searchMatches[activeMatchCursor]
                                    manualScrollActive = true
                                    manualScrollSeq++
                                    scope.launch {
                                        if (lines.isNotEmpty()) listState.glideToLine(target) else plainListState.glideToLine(target)
                                    }
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match", tint = Color.White)
                            }
                            IconButton(
                                onClick = {
                                    activeMatchCursor = (activeMatchCursor + 1) % searchMatches.size
                                    val target = searchMatches[activeMatchCursor]
                                    manualScrollActive = true
                                    manualScrollSeq++
                                    scope.launch {
                                        if (lines.isNotEmpty()) listState.glideToLine(target) else plainListState.glideToLine(target)
                                    }
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match", tint = Color.White)
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            if (searchQuery.isNotEmpty()) {
                                searchQuery = ""
                            } else {
                                showSearchBar = false
                            }
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close search", tint = Color.White)
                    }
                }
            }

            // Expandable one-handed text size adjustment bar
            AnimatedVisibility(
                visible = showTextSizeBar,
                enter = expandVertically(tween(220, easing = Motion.EmphasizedDecelerate)) + fadeIn(),
                exit = shrinkVertically(tween(180)) + fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("lyrics_font_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Text size",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { updateFontScale(fontScale - 0.1f) },
                        enabled = fontScale > MIN_LYRICS_SCALE + 0.01f,
                        modifier = Modifier.size(36.dp).testTag("lyrics_font_decrease"),
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Smaller lyrics", tint = Color.White)
                    }
                    Text(
                        text = "${(fontScale * 100).roundToInt()}%",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    IconButton(
                        onClick = { updateFontScale(fontScale + 0.1f) },
                        enabled = fontScale < MAX_LYRICS_SCALE - 0.01f,
                        modifier = Modifier.size(36.dp).testTag("lyrics_font_increase"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Larger lyrics", tint = Color.White)
                    }
                    if (abs(fontScale - 1f) > 0.03f) {
                        Text(
                            text = "Reset",
                            color = Color.Black,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable { updateFontScale(1f) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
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
                        IconButton(
                            onClick = {
                                val texts = selectedQuoteTexts()
                                if (texts.isNotEmpty()) {
                                    val formatted = texts.joinToString("\n") + "\n— ${song.title}, ${song.artist}"
                                    clipboard.setText(AnnotatedString(formatted))
                                    Toast.makeText(context, "Quote copied", Toast.LENGTH_SHORT).show()
                                    exitSelection()
                                }
                            },
                            enabled = selectedLines.isNotEmpty(),
                            modifier = Modifier.testTag("lyrics_selection_copy_button"),
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "Copy selected lines",
                                tint = Color.White,
                            )
                        }
                        Button(
                            onClick = {
                                val texts = selectedQuoteTexts()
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
                    visible = showModeHint && !showScaleHint,
                    enter = fadeIn(tween(160)) + slideInVertically(tween(260, easing = Motion.EmphasizedDecelerate)) { -it },
                    exit = fadeOut(tween(200)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .zIndex(2f),
                ) {
                    Text(
                        lyricModeName(lyricMode),
                        color = Color.Black,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.95f))
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    )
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
                    plainLines.isNotEmpty() -> 2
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
                                val firstTimestampMs = lines.firstOrNull()?.timestampMs
                                val isIntro = activeIndex == -1 && firstTimestampMs != null && firstTimestampMs > 1_500L && !selectionMode
                                val queryTrimmed = searchQuery.trim()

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
                                        top = 34.dp,
                                        bottom = 220.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(22.dp),
                                ) {
                                    if (isIntro) {
                                        item(key = "lyrics_intro_interlude") {
                                            val firstTs = (lines.firstOrNull()?.timestampMs ?: 1L).coerceAtLeast(1L)
                                            val introProgress = (positionState.currentPositionMs.toFloat() / firstTs.toFloat()).coerceIn(0f, 1f)
                                            val remainingMs = (firstTs - positionState.currentPositionMs).coerceAtLeast(0L)
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(Color.White.copy(alpha = 0.08f))
                                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                                    .testTag("lyrics_intro_banner"),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = "•  •  •  Instrumental intro",
                                                        color = Color.White.copy(alpha = instrumentalPulse),
                                                        fontFamily = LyricsFont,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.sp,
                                                    )
                                                    Text(
                                                        text = "Starts in ${formatDuration(remainingMs)}",
                                                        color = Color.White.copy(alpha = 0.72f),
                                                        style = TimecodeTextStyle,
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(3.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White.copy(alpha = 0.16f)),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth(introProgress)
                                                            .fillMaxHeight()
                                                            .clip(CircleShape)
                                                            .background(Color.White.copy(alpha = 0.88f)),
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    itemsIndexed(
                                        lines,
                                        key = { index, line -> "${index}_${line.timestampMs}" },
                                    ) { index, line ->
                                        val isActive = index == activeIndex
                                        val distance = if (activeIndex >= 0) index - activeIndex else index + 1
                                        val isBlankInstrumental = line.text.isBlank()
                                        val isSearchHit = queryTrimmed.isNotEmpty() && line.text.contains(queryTrimmed, ignoreCase = true)
                                        val isCurrentHit = isSearchHit && searchMatches.getOrNull(activeMatchCursor) == index

                                        val isSelected = index in selectedLines
                                        val baseAlpha = when {
                                            selectionMode -> if (isSelected) 1f else 0.42f
                                            queryTrimmed.isNotEmpty() -> when {
                                                isCurrentHit -> 1f
                                                isSearchHit -> 0.85f
                                                else -> 0.28f
                                            }
                                            isActive -> if (isBlankInstrumental) instrumentalPulse else 1f
                                            manualScrollActive -> 0.82f
                                            distance == 1 -> 0.48f
                                            distance == 2 -> 0.40f
                                            distance > 2 -> 0.33f
                                            distance == -1 -> 0.34f
                                            else -> 0.26f
                                        }
                                        val animatedTextColor by animateColorAsState(
                                            targetValue = Color.White.copy(alpha = baseAlpha),
                                            animationSpec = tween(durationMillis = 450, easing = Motion.Standard),
                                            label = "fs_lyric_color_$index",
                                        )
                                        val scale by animateFloatAsState(
                                            targetValue = if (isActive && !selectionMode) 1f else INACTIVE_LINE_SCALE,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessLow,
                                            ),
                                            label = "fs_lyric_scale_$index",
                                        )

                                        val karaoke = isActive && !selectionMode && !isBlankInstrumental && lyricMode != LYRIC_MODE_LINE
                                        val wordByWord = lyricMode == LYRIC_MODE_WORD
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
                                            val span = ((end - start) * 0.9f).coerceAtLeast(400f)
                                            positionStateFlow.collectLatest { pos ->
                                                val target = ((pos.currentPositionMs - start) / span).coerceIn(0f, 1f)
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
                                        val pivotX = when {
                                            centeredAlign -> 0.5f
                                            isRtlText(line.text) -> 1f
                                            else -> 0f
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    transformOrigin = TransformOrigin(pivotX, 0.5f)
                                                    scaleX = scale
                                                    scaleY = scale
                                                }
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    when {
                                                        selectionMode && isSelected -> Color.White.copy(alpha = 0.16f)
                                                        isCurrentHit -> Color.White.copy(alpha = 0.14f)
                                                        else -> Color.Transparent
                                                    },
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
                                                .padding(
                                                    horizontal = if (selectionMode || isCurrentHit) 10.dp else 0.dp,
                                                    vertical = 3.dp,
                                                )
                                                .testTag(if (isActive) "full_screen_lyric_active" else "full_screen_lyric_$index"),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = if (isBlankInstrumental) "•  •  •" else line.text,
                                                fontFamily = LyricsFont,
                                                color = animatedTextColor,
                                                fontSize = (LYRIC_FONT_SIZE * fontScale).sp,
                                                lineHeight = (LYRIC_LINE_HEIGHT * fontScale).sp,
                                                letterSpacing = (-0.5).sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                textAlign = if (centeredAlign) TextAlign.Center else TextAlign.Start,
                                                onTextLayout = { layoutHolder.value = it },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .drawWithContent {
                                                        val layout = layoutHolder.value
                                                        if (karaoke && layout != null) {
                                                            if (wordByWord) {
                                                                drawWordByWord(layout, layoutHolder.words(layout), fill.value, featherPx)
                                                            } else {
                                                                drawKaraokeLine(layout, fill.value, featherPx)
                                                            }
                                                        } else {
                                                            drawContent()
                                                        }
                                                    },
                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                    shadow = if (isActive && !selectionMode) {
                                                        Shadow(
                                                            color = Color.White.copy(alpha = 0.24f),
                                                            offset = Offset.Zero,
                                                            blurRadius = 16f,
                                                        )
                                                    } else {
                                                        Shadow(
                                                            color = Color.Black.copy(alpha = 0.30f),
                                                            offset = Offset(0f, 2f),
                                                            blurRadius = 8f,
                                                        )
                                                    },
                                                ),
                                            )

                                            // Timestamp pill reveals gently during manual browsing for accurate tap-to-seek
                                            AnimatedVisibility(
                                                visible = manualScrollActive && !selectionMode && !centeredAlign,
                                                enter = fadeIn(tween(180)),
                                                exit = fadeOut(tween(220)),
                                            ) {
                                                Text(
                                                    text = formatDuration(line.timestampMs),
                                                    color = Color.White.copy(alpha = 0.56f),
                                                    style = TimecodeTextStyle,
                                                    modifier = Modifier.padding(start = 10.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                // Floating "Sync with track" pill when manually scrolled
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = manualScrollActive && activeIndex >= 0 && !selectionMode,
                                    enter = fadeIn(),
                                    exit = fadeOut(),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 14.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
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
                                            "Sync with track · ${formatDuration(positionState.currentPositionMs)}",
                                            color = Color.Black,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        )
                                    }
                                }
                            }

                            2 -> {
                                val queryTrimmed = searchQuery.trim()
                                LazyColumn(
                                    state = plainListState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .nestedScroll(scrollConnection)
                                        .verticalEdgeFadeMask()
                                        .testTag("full_screen_plain_lyrics_list"),
                                    contentPadding = PaddingValues(
                                        start = 24.dp,
                                        end = 24.dp,
                                        top = 36.dp,
                                        bottom = 140.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(18.dp),
                                ) {
                                    itemsIndexed(
                                        plainLines,
                                        key = { index, _ -> "plain_$index" },
                                    ) { index, text ->
                                        if (text.isBlank()) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                        } else {
                                            val isSelected = index in selectedLines
                                            val isSearchHit = queryTrimmed.isNotEmpty() && text.contains(queryTrimmed, ignoreCase = true)
                                            val isCurrentHit = isSearchHit && searchMatches.getOrNull(activeMatchCursor) == index
                                            val alpha = when {
                                                selectionMode -> if (isSelected) 1f else 0.45f
                                                queryTrimmed.isNotEmpty() -> when {
                                                    isCurrentHit -> 1f
                                                    isSearchHit -> 0.90f
                                                    else -> 0.30f
                                                }
                                                else -> 0.94f
                                            }
                                            Text(
                                                text = text,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(
                                                        when {
                                                            selectionMode && isSelected -> Color.White.copy(alpha = 0.16f)
                                                            isCurrentHit -> Color.White.copy(alpha = 0.14f)
                                                            else -> Color.Transparent
                                                        },
                                                    )
                                                    .combinedClickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null,
                                                        onLongClick = { startSelection(index) },
                                                        onClick = { if (selectionMode) toggleLine(index) },
                                                    )
                                                    .padding(
                                                        horizontal = if (selectionMode || isCurrentHit) 10.dp else 0.dp,
                                                        vertical = 2.dp,
                                                    ),
                                                fontFamily = LyricsFont,
                                                color = Color.White.copy(alpha = alpha),
                                                fontSize = (LYRIC_FONT_SIZE * INACTIVE_LINE_SCALE * fontScale).sp,
                                                lineHeight = (LYRIC_LINE_HEIGHT * INACTIVE_LINE_SCALE * fontScale).sp,
                                                letterSpacing = (-0.5).sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                textAlign = if (centeredAlign) TextAlign.Center else TextAlign.Start,
                                            )
                                        }
                                    }

                                    item(key = "plain_synced_prompt") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 12.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(Color.White.copy(alpha = 0.10f))
                                                .clickable(onClick = onOpenLyricsTools)
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Search,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "Unsynced plain lyrics",
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                )
                                                Text(
                                                    "Tap to search LRCLIB for time-synced lyrics",
                                                    color = Color.White.copy(alpha = 0.72f),
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                            }
                                        }
                                    }
                                }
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
                                        modifier = Modifier.height(48.dp),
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
                                            modifier = Modifier.height(48.dp),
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

            // Playback controls: full, one slim row, or tucked away. Drag anywhere on it, or tap the handle.
            LyricsControlsDock(
                positionStateFlow = positionStateFlow,
                syncedLines = lines,
                isPlaying = isPlaying,
                isFavorite = isFavorite,
                onSeekTo = onSeekTo,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onSkipPrevious = onSkipPrevious,
                onToggleFavorite = onToggleFavorite,
                onOpenLyricsTools = onOpenLyricsTools,
            )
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

@Composable
private fun LyricsQuickChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(
                if (active) Color.White else Color.White.copy(alpha = 0.11f),
            )
            .border(
                width = 1.dp,
                color = if (active) Color.White else Color.White.copy(alpha = 0.14f),
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) Color.Black else Color.White,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            color = if (active) Color.Black else Color.White,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
    }
}

private const val DOCK_FULL = 0
private const val DOCK_MINI = 1
private const val DOCK_HIDDEN = 2

/**
 * Playback controls under the lyrics, in three sizes: full, one slim row, or tucked away with
 * only the handle left. Drag anywhere on the panel (it follows the finger) or tap the handle.
 * Sizes change with one spring and the contents crossfade, so nothing is re-sized every frame.
 */
@Composable
private fun LyricsControlsDock(
    positionStateFlow: StateFlow<PlaybackPositionState>,
    syncedLines: List<LyricLine>,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenLyricsTools: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    // Opens as the slim row; drag up or tap the handle for the full controls
    var dockMode by rememberSaveable { mutableIntStateOf(DOCK_MINI) }
    val dragOffset = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }
    val switchDistancePx = with(density) { 40.dp.toPx() }

    fun settle(velocityY: Float) {
        val drag = dragOffset.value
        dockMode = when {
            drag > switchDistancePx || velocityY > 1100f -> (dockMode + 1).coerceAtMost(DOCK_HIDDEN)
            drag < -switchDistancePx || velocityY < -1100f -> (dockMode - 1).coerceAtLeast(DOCK_FULL)
            else -> dockMode
        }
        scope.launch {
            dragOffset.animateTo(
                targetValue = 0f,
                initialVelocity = velocityY,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    val positionState by positionStateFlow.collectAsStateWithLifecycle()
    val durationMs = positionState.durationMs.coerceAtLeast(1L)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    val liveFraction = (positionState.currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val sliderValue = if (isScrubbing) scrubFraction else liveFraction
    val displayPositionMs = if (isScrubbing) (scrubFraction * durationMs).toLong() else positionState.currentPositionMs
    val onScrub: (Float) -> Unit = { fraction ->
        isScrubbing = true
        scrubFraction = fraction
    }
    val onScrubEnd: () -> Unit = {
        onSeekTo((scrubFraction * durationMs).toLong())
        isScrubbing = false
    }

    val hidden = dockMode == DOCK_HIDDEN
    val panelShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val panelColor by animateColorAsState(
        targetValue = if (hidden) Color.Transparent else Color(0xFF0A0A0E).copy(alpha = 0.88f),
        animationSpec = tween(durationMillis = 280, easing = Motion.Standard),
        label = "dock_panel_color",
    )
    val panelBorder by animateColorAsState(
        targetValue = if (hidden) Color.Transparent else Color.White.copy(alpha = 0.12f),
        animationSpec = tween(durationMillis = 280, easing = Motion.Standard),
        label = "dock_panel_border",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            // Outside the moving layer, so the finger position is not affected by the movement
            .pointerInput(Unit) {
                val tracker = VelocityTracker()
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        dragging = true
                        total = dragOffset.value
                        tracker.resetTracking()
                    },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        total += amount
                        val next = total
                        scope.launch { dragOffset.snapTo(next) }
                    },
                    onDragEnd = {
                        dragging = false
                        settle(tracker.calculateVelocity().y)
                    },
                    onDragCancel = {
                        dragging = false
                        settle(0f)
                    },
                )
            }
            .graphicsLayer {
                // Follows the finger down; resists a little going up
                val d = dragOffset.value
                translationY = if (d >= 0f) d * 0.7f else d * 0.3f
            }
            .clip(panelShape)
            .background(panelColor)
            .border(width = 0.75.dp, color = panelBorder, shape = panelShape)
            .padding(horizontal = 20.dp)
            .testTag("lyrics_playback_dock"),
    ) {
        // Floating preview pill showing timestamp + target lyric line while dragging the seekbar
        AnimatedVisibility(
            visible = isScrubbing,
            enter = fadeIn(tween(120)) + expandVertically(tween(140)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(140)),
        ) {
            val scrubTargetLine = remember(displayPositionMs, syncedLines) {
                if (syncedLines.isEmpty()) {
                    null
                } else {
                    val idx = LrcParser.findActiveLineIndex(syncedLines, displayPositionMs)
                    if (idx >= 0) syncedLines.getOrNull(idx)?.text?.takeIf { it.isNotBlank() } else "Intro"
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("lyrics_scrub_preview"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = formatDuration(displayPositionMs),
                    color = Color.White,
                    style = TimecodeTextStyle.copy(fontWeight = FontWeight.Bold),
                )
                if (scrubTargetLine != null) {
                    Text(
                        text = scrubTargetLine,
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Big handle: the whole top strip is the touch target
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    // Tap switches slim <-> full (drag down to hide); when hidden, tap brings back the slim row
                    dockMode = when (dockMode) {
                        DOCK_MINI -> DOCK_FULL
                        else -> DOCK_MINI
                    }
                }
                .semantics {
                    contentDescription = when (dockMode) {
                        DOCK_FULL -> "Playback controls, full. Tap or drag down to make them smaller"
                        DOCK_MINI -> "Playback controls, small. Tap or drag up to enlarge, drag down to hide"
                        else -> "Show playback controls"
                    }
                }
                .testTag("lyrics_controls_resizer"),
            contentAlignment = Alignment.Center,
        ) {
            val pillWidth by animateDpAsState(
                targetValue = if (dragging) 64.dp else 44.dp,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                label = "dock_handle_width",
            )
            val pillAlpha by animateFloatAsState(
                targetValue = when {
                    dragging -> 0.85f
                    hidden -> 0.72f
                    else -> 0.4f
                },
                animationSpec = tween(180),
                label = "dock_handle_alpha",
            )
            if (hidden) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF0A0A0E).copy(alpha = 0.75f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("lyrics_dock_hidden_hint"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Controls",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .width(pillWidth)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = pillAlpha)),
                )
            }
        }

        AnimatedContent(
            targetState = dockMode,
            transitionSpec = {
                (
                    fadeIn(tween(durationMillis = 220, delayMillis = 60)) +
                        slideInVertically(tween(durationMillis = 340, easing = Motion.EmphasizedDecelerate)) { it / 8 }
                    )
                    .togetherWith(fadeOut(tween(durationMillis = 110)))
                    .using(
                        SizeTransform(clip = true) { _, _ ->
                            spring<IntSize>(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            )
                        },
                    )
            },
            contentAlignment = Alignment.TopCenter,
            label = "lyrics_dock_mode",
        ) { mode ->
            when (mode) {
                DOCK_FULL -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 18.dp),
                ) {
                    LyricsSeekBar(
                        progress = sliderValue,
                        onProgressChange = onScrub,
                        onProgressChangeFinished = onScrubEnd,
                        trackHeight = 5.dp,
                        thumbRadius = 7.dp,
                        touchHeight = 30.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(formatDuration(displayPositionMs), color = Color.White.copy(alpha = 0.78f), style = TimecodeTextStyle)
                        Text(formatDuration(positionState.durationMs), color = Color.White.copy(alpha = 0.78f), style = TimecodeTextStyle)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                                tint = if (isFavorite) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        IconButton(
                            onClick = onSkipPrevious,
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("lyrics_previous_button"),
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track", tint = Color.White, modifier = Modifier.size(32.dp))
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
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("lyrics_next_button"),
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                        IconButton(onClick = onOpenLyricsTools, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.Rounded.Tune,
                                contentDescription = "Lyrics sync & search",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                DOCK_MINI -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Play/pause sits at the side, away from the handle, so it is not hit by accident
                    Box(
                        modifier = Modifier
                            .size(48.dp)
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
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        LyricsSeekBar(
                            progress = sliderValue,
                            onProgressChange = onScrub,
                            onProgressChangeFinished = onScrubEnd,
                            trackHeight = 4.dp,
                            thumbRadius = 6.dp,
                            touchHeight = 26.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(formatDuration(displayPositionMs), color = Color.White.copy(alpha = 0.7f), style = TimecodeTextStyle)
                            Text(formatDuration(positionState.durationMs), color = Color.White.copy(alpha = 0.7f), style = TimecodeTextStyle)
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("lyrics_next_button"),
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }

                else -> Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                )
            }
        }
    }
}

private const val MIN_LYRICS_SCALE = 0.7f
private const val MAX_LYRICS_SCALE = 1.7f

/** Real font size of every synced line (sp, before the pinch size is applied). */
private const val LYRIC_FONT_SIZE = 30f
private const val LYRIC_LINE_HEIGHT = 38f

/** Lines other than the one being sung are drawn this much smaller. */
private const val INACTIVE_LINE_SCALE = 0.92f

/** How bright the not-yet-sung part of the active line is. */
private const val UNSUNG_ALPHA = 0.46f

/**
 * Heavy, rounded geometric sans like Musixmatch's lyrics view (Plus Jakarta Sans, static bold
 * files so the weight is really heavy instead of a faked bold).
 */
internal val LyricsFont = FontFamily(
    Font(R.font.jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.jakarta_bold, FontWeight.Bold),
    Font(R.font.jakarta_extrabold, FontWeight.ExtraBold),
)

private const val LYRIC_MODE_LINE = 0
private const val LYRIC_MODE_WORD = 1
private const val LYRIC_MODE_SWEEP = 2

private fun lyricModeName(mode: Int): String = when (mode) {
    LYRIC_MODE_LINE -> "Line by line"
    LYRIC_MODE_WORD -> "Word by word"
    else -> "Smooth sweep"
}

/** Holds a line's text layout for drawing, without causing recomposition. */
private class LyricLayoutHolder {
    var value: TextLayoutResult? = null
    private var wordsFor: TextLayoutResult? = null
    private var cachedWords: LyricWords? = null

    /** Where each word sits, worked out once per layout (not every frame). */
    fun words(layout: TextLayoutResult): LyricWords {
        val cached = cachedWords
        if (cached != null && wordsFor === layout) return cached
        return LyricWords.from(layout).also {
            cachedWords = it
            wordsFor = layout
        }
    }
}

/**
 * The words of one lyric line: their boxes and where each starts in reading order, measured
 * in pixels across all wrapped lines (so timing follows how long each word looks).
 */
private class LyricWords(
    val total: Float,
    val starts: FloatArray,
    val rects: List<Rect>,
    val lines: IntArray,
) {
    companion object {
        fun from(layout: TextLayoutResult): LyricWords {
            val text = layout.layoutInput.text.text
            val lineCount = layout.lineCount
            val lineStartPos = FloatArray(lineCount)
            var acc = 0f
            for (i in 0 until lineCount) {
                lineStartPos[i] = acc
                acc += (layout.getLineRight(i) - layout.getLineLeft(i)).coerceAtLeast(0f)
            }
            val starts = ArrayList<Float>()
            val rects = ArrayList<Rect>()
            val lines = ArrayList<Int>()
            var i = 0
            while (i < text.length) {
                if (text[i].isWhitespace()) {
                    i++
                    continue
                }
                var j = i
                while (j < text.length && !text[j].isWhitespace()) j++
                // A very long word can be split over two lines; measure each part on its own line
                var segStart = i
                while (segStart < j) {
                    val line = layout.getLineForOffset(segStart)
                    val lineEnd = layout.getLineEnd(line, visibleEnd = true)
                    val segEnd = if (lineEnd in (segStart + 1) until j) lineEnd else j
                    val first = layout.getBoundingBox(segStart)
                    val last = layout.getBoundingBox(segEnd - 1)
                    val left = minOf(first.left, last.left)
                    val right = maxOf(first.right, last.right)
                    val rtl = layout.getParagraphDirection(segStart) == ResolvedTextDirection.Rtl
                    val offsetInLine = if (rtl) layout.getLineRight(line) - right else left - layout.getLineLeft(line)
                    starts += lineStartPos[line] + offsetInLine.coerceAtLeast(0f)
                    rects += Rect(left, layout.getLineTop(line), right, layout.getLineBottom(line))
                    lines += line
                    segStart = segEnd
                }
                i = j
            }
            return LyricWords(acc, starts.toFloatArray(), rects, lines.toIntArray())
        }
    }
}

/**
 * Word by word: each word lights up (with a quick fade) as soon as the sung position reaches
 * it, instead of a sweep cutting through the middle of words.
 */
private fun androidx.compose.ui.graphics.drawscope.ContentDrawScope.drawWordByWord(
    layout: TextLayoutResult,
    words: LyricWords,
    fill: Float,
    fadePx: Float,
) {
    val pad = 28f
    val bounds = Rect(Offset.Zero, size).inflate(pad)
    val canvas = drawContext.canvas

    canvas.saveLayer(bounds, Paint().apply { alpha = UNSUNG_ALPHA })
    drawContent()
    canvas.restore()
    if (fill <= 0f || words.starts.isEmpty()) return

    val position = fill * words.total
    val lastLine = layout.lineCount - 1
    for (k in words.starts.indices) {
        val amount = ((position - words.starts[k]) / fadePx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        if (amount <= 0f) continue
        val rect = words.rects[k]
        val line = words.lines[k]
        canvas.save()
        canvas.clipRect(
            left = rect.left - 8f,
            top = if (line == 0) -pad else rect.top,
            right = rect.right + 8f,
            bottom = if (line == lastLine) size.height + pad else rect.bottom,
        )
        if (amount >= 1f) {
            drawContent()
        } else {
            canvas.saveLayer(bounds, Paint().apply { alpha = amount })
            drawContent()
            canvas.restore()
        }
        canvas.restore()
    }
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
 * Glides the list so [index] sits near the upper focus zone (~18% from top of the lyrics
 * canvas, leaving ~1 past line above and generous room for upcoming lines below).
 * Falls back to a jump when the line is off screen.
 */
private suspend fun LazyListState.glideToLine(index: Int) {
    if (index < 0) return
    val info = layoutInfo
    val viewport = info.viewportSize.height
    val anchor = if (viewport > 0) (viewport * 0.18f).roundToInt() else 130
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

