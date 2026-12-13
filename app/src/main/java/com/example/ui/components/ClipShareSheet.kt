package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.model.LrcParser
import com.example.data.model.LyricLine
import com.example.data.model.Song
import com.example.playback.ClipExporter
import com.example.playback.StoryPainter
import com.example.playback.StoryStyle
import com.example.ui.theme.TimecodeTextStyle
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val INSTAGRAM_APP = "com.instagram.android"
private const val WHATSAPP_APP = "com.whatsapp"

/** Clip lengths offered (seconds). Instagram Stories support up to 60 s per segment. */
private val CLIP_LENGTHS = listOf(10, 15, 30, 45, 60)

/**
 * Enhanced "Share a clip" studio sheet:
 * - Live 9:16 story preview in Card, Full Canvas, or Vinyl sleeve styles with adaptive cover colors
 * - Real song energy waveform scrubber, +/-1s fine nudge, and snap-to-lyric-line navigation
 * - Seamless looping audio preview synced with animated lyrics and clip progress
 * - Direct export & share to Instagram Story, WhatsApp, Device Storage (Movies), Audio (.m4a), or System Share
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClipShareSheet(
    song: Song,
    durationMs: Long,
    startHintMs: Long,
    coverColor: Color?,
    lyricLineAt: (Long) -> String?,
    onPauseMain: () -> Unit,
    /** Synced lyrics, so the story video can change line by line with the song. */
    syncedLines: List<LyricLine> = emptyList(),
    /** Optional unsynced lyrics excerpt shown when synced lyrics are unavailable. */
    plainLines: List<String> = emptyList(),
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val songLength = durationMs.coerceAtLeast(1_000L)

    var lengthSec by remember { mutableIntStateOf(30) }
    val lengthMs = minOf(lengthSec * 1000L, songLength)
    val maxStart = (songLength - lengthMs).coerceAtLeast(0L)
    var startMs by remember { mutableLongStateOf(startHintMs.coerceIn(0L, maxStart)) }
    LaunchedEffect(maxStart) { startMs = startMs.coerceIn(0L, maxStart) }

    // Story customization: artwork palette swatches + obsidian dark + warm paper
    val swatches = rememberArtworkSwatches(song)
    val palette = remember(swatches, coverColor) {
        val baseSwatches = swatches.ifEmpty { listOfNotNull(coverColor) }
        (baseSwatches + listOf(Color(0xFF141418), Color(0xFFF3EFE7))).distinct()
    }
    var selectedColor by remember(palette) { mutableStateOf(palette.first()) }
    var storyStyle by remember { mutableStateOf(StoryStyle.CLASSIC) }
    val hasLyricsAvailable = syncedLines.isNotEmpty() || plainLines.any { it.isNotBlank() }
    var showLyrics by remember(song.id) { mutableStateOf(true) }

    val cardColor = selectedColor.toArgb()
    val storyColor = Color(StoryPainter.cardColorOf(cardColor))

    // ----- Real waveform sampling -----
    val waveform by produceState(
        initialValue = remember(song.id) { ClipExporter.fallbackWaveform(song.id.hashCode(), buckets = 64) },
        song.id,
        songLength,
    ) {
        value = ClipExporter.extractWaveform(context, song, songLength, buckets = 64)
    }

    // ----- Preview player (looping clip playback, separate from main player) -----
    val preview = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }
    var previewing by remember { mutableStateOf(false) }
    var previewProgress by remember { mutableFloatStateOf(0f) }
    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) previewing = false
            }
        }
        preview.addListener(listener)
        onDispose {
            preview.removeListener(listener)
            preview.release()
        }
    }
    fun stopPreview() {
        preview.stop()
        previewing = false
        previewProgress = 0f
    }
    fun startPreview() {
        onPauseMain()
        preview.setMediaItem(
            MediaItem.Builder()
                .setUri(song.uri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(startMs)
                        .setEndPositionMs(startMs + lengthMs)
                        .build(),
                )
                .build(),
        )
        preview.prepare()
        preview.play()
        previewing = true
    }
    LaunchedEffect(previewing, lengthMs) {
        while (previewing) {
            previewProgress = (preview.currentPosition.toFloat() / lengthMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
            delay(80L)
        }
    }

    // ----- Live story preview: identical StoryPainter used for export -----
    val cover by produceState<Bitmap?>(null, song.id) { value = ClipExporter.loadCover(context, song, 320) }
    var painter by remember { mutableStateOf<StoryPainter?>(null) }
    DisposableEffect(painter) {
        val currentPainter = painter
        onDispose { currentPainter?.release() }
    }
    LaunchedEffect(cover, cardColor, startMs, lengthMs, syncedLines, plainLines, storyStyle, showLyrics) {
        delay(90L)
        val created = withContext(Dispatchers.Default) {
            StoryPainter(
                context = context,
                song = song,
                seedColor = cardColor,
                cover = cover,
                lines = if (showLyrics) syncedLines else emptyList(),
                startMs = startMs,
                lengthMs = lengthMs,
                scale = 0.36f,
                storyStyle = storyStyle,
                showLyrics = showLyrics,
                plainLines = plainLines,
            )
        }
        painter = created
    }

    val previewPositionMs = startMs + if (previewing) (previewProgress * lengthMs).toLong() else 0L
    val liveLyric = remember(previewPositionMs, syncedLines, showLyrics) {
        val fromSynced = if (syncedLines.isNotEmpty()) {
            LrcParser.findActiveLineIndex(syncedLines, previewPositionMs + 300L)
                .takeIf { it >= 0 }
                ?.let { syncedLines[it].text }
        } else {
            lyricLineAt(previewPositionMs)
        }
        fromSynced?.takeIf { it.isNotBlank() }
    }
    val previewActive = remember(syncedLines, previewPositionMs, showLyrics) {
        if (!showLyrics || syncedLines.isEmpty()) -1 else LrcParser.findActiveLineIndex(syncedLines, previewPositionMs)
    }
    var storyImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var shownActive by remember { mutableIntStateOf(Int.MIN_VALUE) }
    val previewTickBucket = if (previewing) (previewProgress * 20f).roundToInt() else 0
    LaunchedEffect(painter, previewActive, previewTickBucket) {
        val current = painter ?: return@LaunchedEffect
        val clipFrac = if (previewing) previewProgress else 0.15f
        if (previewing && previewActive == shownActive + 1 && previewActive >= 1) {
            for (step in 1..4) {
                storyImage = withContext(Dispatchers.Default) {
                    current.frame(previewActive, step / 5f, clipFrac).asImageBitmap()
                }
                delay(40L)
            }
        }
        storyImage = withContext(Dispatchers.Default) {
            current.frame(previewActive, 1f, clipFrac).asImageBitmap()
        }
        shownActive = previewActive
    }

    fun snapToLyricOffset(direction: Int) {
        if (syncedLines.isEmpty()) return
        val nonBlankIndices = syncedLines.mapIndexedNotNull { idx, l -> if (l.text.isNotBlank()) idx else null }
        if (nonBlankIndices.isEmpty()) return
        val currentIdx = LrcParser.findActiveLineIndex(syncedLines, startMs + 200L)
        val posInNonBlank = nonBlankIndices.indexOfLast { it <= currentIdx }
        val targetListPos = when {
            direction > 0 -> (posInNonBlank + 1).coerceAtMost(nonBlankIndices.lastIndex)
            posInNonBlank >= 0 -> {
                val curTs = syncedLines[nonBlankIndices[posInNonBlank]].timestampMs
                if (startMs - curTs > 800L) posInNonBlank else (posInNonBlank - 1).coerceAtLeast(0)
            }
            else -> 0
        }
        val targetLine = syncedLines[nonBlankIndices[targetListPos]]
        if (previewing) stopPreview()
        startMs = targetLine.timestampMs.coerceIn(0L, maxStart)
    }

    // ----- Export & Save -----
    var exportJob by remember { mutableStateOf<Job?>(null) }
    var exportLabel by remember { mutableStateOf<String?>(null) }
    var exportProgress by remember { mutableIntStateOf(0) }
    var madeVideo by remember { mutableStateOf<Pair<String, File>?>(null) }
    var madeAudio by remember { mutableStateOf<Pair<String, File>?>(null) }
    val partKey = "${song.id}_${startMs}_${lengthMs}_${cardColor}_${storyStyle.name}_$showLyrics"

    fun runExport(asVideo: Boolean, then: suspend (File) -> Unit) {
        if (exportJob?.isActive == true) return
        stopPreview()
        val ready = if (asVideo) madeVideo else madeAudio
        if (ready != null && ready.first == partKey && ready.second.exists()) {
            exportJob = scope.launch {
                then(ready.second)
            }
            return
        }
        exportJob = scope.launch {
            exportLabel = if (asVideo) "Rendering ${storyStyle.label} story…" else "Cutting audio clip…"
            exportProgress = 0
            try {
                val file = if (asVideo) {
                    ClipExporter.exportVideo(
                        context = context,
                        song = song,
                        startMs = startMs,
                        lengthMs = lengthMs,
                        color = cardColor,
                        lines = syncedLines,
                        style = storyStyle,
                        showLyrics = showLyrics,
                        plainLines = plainLines,
                    ) { exportProgress = it }
                } else {
                    ClipExporter.exportAudio(context, song, startMs, lengthMs) { exportProgress = it }
                }
                if (asVideo) madeVideo = partKey to file else madeAudio = partKey to file
                then(file)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                Toast.makeText(
                    context,
                    if (asVideo) "Couldn't make the video on this phone. Try \"Audio\"." else "Couldn't cut this song.",
                    Toast.LENGTH_LONG,
                ).show()
            } finally {
                exportLabel = null
            }
        }
    }
    val busy = exportLabel != null

    ModalBottomSheet(
        onDismissRequest = {
            exportJob?.cancel()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .testTag("clip_share_sheet"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Share a clip",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "${lengthSec}s · ${storyStyle.label}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.Top) {
                // Live 9:16 story preview card
                Box(
                    modifier = Modifier
                        .width(130.dp)
                        .height(232.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(storyColor.copy(alpha = 0.5f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                        .clickable(enabled = !busy) { if (previewing) stopPreview() else startPreview() }
                        .semantics { contentDescription = "Story preview. Tap to listen" }
                        .testTag("clip_story_preview"),
                    contentAlignment = Alignment.Center,
                ) {
                    Crossfade(
                        targetState = storyImage,
                        animationSpec = tween(durationMillis = if (previewing) 60 else 200),
                        label = "clip_story_preview",
                    ) { image ->
                        if (image != null) {
                            Image(
                                bitmap = image,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = Color.White)
                            }
                        }
                    }
                    if (busy) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.58f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                progress = { exportProgress / 100f },
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                "$exportProgress%",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    } else if (previewing) {
                        val elapsed = (previewProgress * lengthMs).toLong()
                        Text(
                            text = "${formatDuration(elapsed)} / ${formatDuration(lengthMs)}",
                            color = Color.White,
                            style = TimecodeTextStyle.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.62f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.48f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        song.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        song.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "Length",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        CLIP_LENGTHS.forEach { seconds ->
                            val selected = lengthSec == seconds
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable(enabled = !busy) {
                                        stopPreview()
                                        lengthSec = seconds
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("clip_length_$seconds"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${seconds}s",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    // Selected window + precision -1s / +1s nudges
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            "${formatDuration(startMs)} – ${formatDuration(startMs + lengthMs)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        NudgeButton(
                            icon = Icons.Rounded.Remove,
                            description = "Back 1 second",
                            enabled = !busy && startMs > 0L,
                            testTag = "clip_nudge_back",
                        ) {
                            if (previewing) stopPreview()
                            startMs = (startMs - 1_000L).coerceIn(0L, maxStart)
                        }
                        NudgeButton(
                            icon = Icons.Rounded.Add,
                            description = "Forward 1 second",
                            enabled = !busy && startMs < maxStart,
                            testTag = "clip_nudge_forward",
                        ) {
                            if (previewing) stopPreview()
                            startMs = (startMs + 1_000L).coerceIn(0L, maxStart)
                        }
                    }

                    if (liveLyric != null || syncedLines.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = if (liveLyric != null) "♪ $liveLyric" else "Tap arrows to snap to a lyric",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (syncedLines.isNotEmpty()) {
                                NudgeButton(
                                    icon = Icons.Rounded.ChevronLeft,
                                    description = "Previous lyric line",
                                    enabled = !busy,
                                    testTag = "clip_prev_lyric",
                                ) { snapToLyricOffset(-1) }
                                NudgeButton(
                                    icon = Icons.Rounded.ChevronRight,
                                    description = "Next lyric line",
                                    enabled = !busy,
                                    testTag = "clip_next_lyric",
                                ) { snapToLyricOffset(1) }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            ClipScrubber(
                bars = waveform,
                songLength = songLength,
                startMs = startMs,
                lengthMs = lengthMs,
                playhead = if (previewing) previewProgress else null,
                accent = MaterialTheme.colorScheme.primary,
                idle = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
                enabled = !busy && maxStart > 0,
                onStartChange = { newStart ->
                    if (previewing) stopPreview()
                    startMs = newStart.coerceIn(0L, maxStart)
                },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("0:00", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Drag box or tap waveform to pick moment",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(formatDuration(songLength), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                SmallAction(
                    icon = if (previewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    label = if (previewing) "Stop" else "Listen",
                    enabled = !busy,
                    onClick = { if (previewing) stopPreview() else startPreview() },
                    testTag = "clip_preview_button",
                )
                SmallAction(
                    icon = Icons.Rounded.MyLocation,
                    label = "From now",
                    enabled = !busy,
                    onClick = {
                        stopPreview()
                        startMs = (startHintMs / 1000L * 1000L).coerceIn(0L, maxStart)
                    },
                    testTag = "clip_from_now_button",
                )
                SmallAction(
                    icon = Icons.Rounded.Palette,
                    label = "Style: ${storyStyle.label}",
                    enabled = !busy,
                    onClick = {
                        val all = StoryStyle.entries
                        storyStyle = all[(all.indexOf(storyStyle) + 1) % all.size]
                    },
                    testTag = "clip_style_toggle",
                )
                if (hasLyricsAvailable) {
                    SmallAction(
                        icon = Icons.Rounded.Lyrics,
                        label = if (showLyrics) "Lyrics: On" else "Lyrics: Off",
                        enabled = !busy,
                        onClick = { showLyrics = !showLyrics },
                        testTag = "clip_lyrics_toggle",
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            // Story background theme swatches
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                palette.forEachIndexed { idx, color ->
                    val selected = color == selectedColor
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(enabled = !busy) { selectedColor = color }
                            .padding(3.dp)
                            .testTag("clip_color_swatch_$idx"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected theme color",
                                    tint = if (color.luminance() > 0.45f) Color(0xFF141418) else Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = busy, enter = fadeIn(), exit = fadeOut()) {
                Column(modifier = Modifier.padding(top = 14.dp)) {
                    Text(exportLabel.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { exportProgress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text("Share or save", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                ClipTarget(
                    label = "Story",
                    icon = Icons.Rounded.CameraAlt,
                    background = Brush.linearGradient(listOf(Color(0xFF833AB4), Color(0xFFE1306C), Color(0xFFF77737))),
                    enabled = !busy,
                    testTag = "clip_share_instagram",
                ) { runExport(asVideo = true) { file -> shareVideoToInstagramStory(context, fileUri(context, file)) } }
                ClipTarget(
                    label = "WhatsApp",
                    icon = Icons.AutoMirrored.Rounded.Chat,
                    background = Brush.linearGradient(listOf(Color(0xFF25D366), Color(0xFF128C7E))),
                    enabled = !busy,
                    testTag = "clip_share_whatsapp",
                ) { runExport(asVideo = true) { file -> shareFile(context, fileUri(context, file), "video/mp4", song, WHATSAPP_APP) } }
                ClipTarget(
                    label = "Save",
                    icon = Icons.Rounded.Download,
                    background = Brush.linearGradient(listOf(Color(0xFF3A3A44), Color(0xFF25252D))),
                    enabled = !busy,
                    testTag = "clip_share_save",
                ) {
                    runExport(asVideo = true) { file ->
                        val savedPath = ClipExporter.saveClipToDevice(context, file, song, isVideo = true)
                        Toast.makeText(
                            context,
                            if (savedPath != null) "Saved to $savedPath" else "Could not save video",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
                ClipTarget(
                    label = "Audio",
                    icon = Icons.Rounded.MusicNote,
                    background = Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant),
                    ),
                    enabled = !busy,
                    testTag = "clip_share_audio",
                ) { runExport(asVideo = false) { file -> shareFile(context, fileUri(context, file), "audio/mp4", song, null) } }
                ClipTarget(
                    label = "More",
                    icon = Icons.Rounded.Share,
                    background = Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant),
                    ),
                    enabled = !busy,
                    testTag = "clip_share_more",
                ) { runExport(asVideo = true) { file -> shareFile(context, fileUri(context, file), "video/mp4", song, null) } }
            }
        }
    }
}

@Composable
private fun NudgeButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .clip(CircleShape)
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 1f else 0.45f),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.4f),
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * Interactive song energy waveform with a draggable selection window and live playhead.
 */
@Composable
private fun ClipScrubber(
    bars: FloatArray,
    songLength: Long,
    startMs: Long,
    lengthMs: Long,
    playhead: Float?,
    accent: Color,
    idle: Color,
    enabled: Boolean,
    onStartChange: (Long) -> Unit,
) {
    val latestStart by rememberUpdatedState(startMs)
    val latestOnChange by rememberUpdatedState(onStartChange)
    val strokePx = with(LocalDensity.current) { 2.dp.toPx() }
    val maxStart = (songLength - lengthMs).coerceAtLeast(0L)

    fun snapped(ms: Float): Long = ((ms / 1000f).roundToLong() * 1000L).coerceIn(0L, maxStart)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .pointerInput(enabled, songLength, lengthMs) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val center = offset.x / size.width * songLength
                    latestOnChange(snapped(center - lengthMs / 2f))
                }
            }
            .pointerInput(enabled, songLength, lengthMs) {
                if (!enabled) return@pointerInput
                var dragStart = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragStart = latestStart.toFloat() },
                ) { change, amount ->
                    change.consume()
                    dragStart += amount / size.width * songLength
                    latestOnChange(snapped(dragStart))
                }
            }
            .testTag("clip_start_slider"),
    ) {
        val w = size.width
        val h = size.height
        val count = bars.size.coerceAtLeast(1)
        val barSlot = w / count
        val barWidth = barSlot * 0.56f
        val x0 = (startMs.toFloat() / songLength) * w
        val x1 = ((startMs + lengthMs).toFloat() / songLength) * w
        bars.forEachIndexed { i, value ->
            val cx = barSlot * (i + 0.5f)
            val bh = (h - 18f) * value
            drawRoundRect(
                color = if (cx in x0..x1) accent else idle,
                topLeft = Offset(cx - barWidth / 2f, (h - bh) / 2f),
                size = Size(barWidth, bh),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
        val boxWidth = (x1 - x0).coerceAtLeast(strokePx * 4)
        drawRoundRect(
            color = accent.copy(alpha = 0.14f),
            topLeft = Offset(x0, 0f),
            size = Size(boxWidth, h),
            cornerRadius = CornerRadius(14f),
        )
        drawRoundRect(
            color = accent,
            topLeft = Offset(x0, strokePx / 2f),
            size = Size(boxWidth, h - strokePx),
            cornerRadius = CornerRadius(14f),
            style = Stroke(width = strokePx),
        )
        // Grip ticks on the left & right edges of the selection frame
        val gripHeight = h * 0.34f
        val gripY = (h - gripHeight) / 2f
        drawLine(accent, Offset(x0 + strokePx * 1.5f, gripY), Offset(x0 + strokePx * 1.5f, gripY + gripHeight), strokeWidth = strokePx * 1.3f)
        drawLine(accent, Offset(x0 + boxWidth - strokePx * 1.5f, gripY), Offset(x0 + boxWidth - strokePx * 1.5f, gripY + gripHeight), strokeWidth = strokePx * 1.3f)

        if (playhead != null) {
            val px = x0 + boxWidth * playhead.coerceIn(0f, 1f)
            drawLine(Color.White, Offset(px, 4f), Offset(px, h - 4f), strokeWidth = strokePx * 1.2f)
        }
    }
}

@Composable
private fun SmallAction(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit, testTag: String) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ClipTarget(
    label: String,
    icon: ImageVector,
    background: Brush,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(68.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(background, alpha = if (enabled) 1f else 0.4f),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun fileUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

/** Opens Instagram's story editor with the clip as the story's background video. */
private fun shareVideoToInstagramStory(context: Context, uri: Uri) {
    val story = Intent("com.instagram.share.ADD_TO_STORY").apply {
        putExtra("source_application", FACEBOOK_APP_ID)
        setDataAndType(uri, "video/mp4")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.grantUriPermission(INSTAGRAM_APP, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(story)
    } catch (_: ActivityNotFoundException) {
        shareFile(context, uri, "video/mp4", null, INSTAGRAM_APP)
    }
}

/** Sends the file to one app (package), or through the system share sheet when [targetPackage] is null. */
private fun shareFile(context: Context, uri: Uri, mimeType: String, song: Song?, targetPackage: String?) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        song?.let { putExtra(Intent.EXTRA_TEXT, "${it.title} — ${it.artist}") }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    if (targetPackage != null) {
        try {
            context.startActivity(Intent(send).setPackage(targetPackage).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "App not installed, choose another", Toast.LENGTH_SHORT).show()
        }
    }
    context.startActivity(Intent.createChooser(send, "Share clip").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
