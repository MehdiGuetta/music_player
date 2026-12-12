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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import java.io.File
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val INSTAGRAM_APP = "com.instagram.android"
private const val WHATSAPP_APP = "com.whatsapp"

/** Clip lengths offered (seconds). Instagram Stories take up to 60 s per story. */
private val CLIP_LENGTHS = listOf(15, 30, 60)

/**
 * "Share a clip" (like Spotify's song previews): a live preview of the story, a picker over
 * the whole song to choose 15, 30 or 60 seconds, a Listen button (the preview follows the
 * lyrics while it plays), then Instagram Story, WhatsApp, audio only or the share menu.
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
    val lyric = remember(startMs) { lyricLineAt(startMs)?.takeIf { it.isNotBlank() } }
    val cardColor = (coverColor ?: Color(0xFF3A3A44)).toArgb()
    val storyColor = Color(StoryPainter.cardColorOf(cardColor))

    // ----- Preview player (separate from the main player) -----
    val preview = remember { ExoPlayer.Builder(context).build() }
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
    LaunchedEffect(previewing) {
        while (previewing) {
            previewProgress = (preview.currentPosition.toFloat() / lengthMs).coerceIn(0f, 1f)
            delay(80L)
        }
    }

    // ----- Live story preview: the same pictures the video is made of, drawn small -----
    val cover by produceState<Bitmap?>(null, song.id) { value = ClipExporter.loadCover(context, song, 300) }
    var painter by remember { mutableStateOf<StoryPainter?>(null) }
    LaunchedEffect(cover, cardColor, startMs, lengthMs, syncedLines) {
        delay(120L) // wait for the slider to settle
        painter = withContext(Dispatchers.Default) {
            StoryPainter(context, song, cardColor, cover, syncedLines, startMs, lengthMs, scale = 0.36f)
        }
    }
    val previewPositionMs = startMs + if (previewing) (previewProgress * lengthMs).toLong() else 0L
    val previewActive = remember(syncedLines, previewPositionMs) {
        if (syncedLines.isEmpty()) -1 else LrcParser.findActiveLineIndex(syncedLines, previewPositionMs)
    }
    var storyImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var shownActive by remember { mutableIntStateOf(Int.MIN_VALUE) }
    LaunchedEffect(painter, previewActive) {
        val current = painter ?: return@LaunchedEffect
        // While listening, play the same glide the video will have when the line changes
        if (previewing && previewActive == shownActive + 1 && previewActive >= 1) {
            for (step in 1..5) {
                storyImage = withContext(Dispatchers.Default) { current.frame(previewActive, step / 6f).asImageBitmap() }
                delay(45L)
            }
        }
        storyImage = withContext(Dispatchers.Default) { current.frame(previewActive, 1f).asImageBitmap() }
        shownActive = previewActive
    }

    // ----- Export -----
    var exportJob by remember { mutableStateOf<Job?>(null) }
    var exportLabel by remember { mutableStateOf<String?>(null) }
    var exportProgress by remember { mutableIntStateOf(0) }
    // Reuse what was already made for the same part (sharing to several apps)
    var madeVideo by remember { mutableStateOf<Pair<String, File>?>(null) }
    var madeAudio by remember { mutableStateOf<Pair<String, File>?>(null) }
    val partKey = "${song.id}_${startMs}_$lengthMs"

    fun runExport(asVideo: Boolean, then: (Uri) -> Unit) {
        if (exportJob?.isActive == true) return
        stopPreview()
        val ready = if (asVideo) madeVideo else madeAudio
        if (ready != null && ready.first == partKey && ready.second.exists()) {
            then(fileUri(context, ready.second))
            return
        }
        exportJob = scope.launch {
            exportLabel = if (asVideo) "Making your story…" else "Cutting the audio…"
            exportProgress = 0
            try {
                val file = if (asVideo) {
                    ClipExporter.exportVideo(context, song, startMs, lengthMs, cardColor, syncedLines) { exportProgress = it }
                } else {
                    ClipExporter.exportAudio(context, song, startMs, lengthMs) { exportProgress = it }
                }
                if (asVideo) madeVideo = partKey to file else madeAudio = partKey to file
                then(fileUri(context, file))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    if (asVideo) "Couldn't make the video on this phone. Try \"Audio only\"." else "Couldn't cut this song.",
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
                .testTag("clip_share_sheet"),
        ) {
            Text(
                "Share a clip",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.Top) {
                // What the story will look like (9:16), live
                Box(
                    modifier = Modifier
                        .width(128.dp)
                        .height(228.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(storyColor.copy(alpha = 0.5f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                        .clickable(enabled = !busy) { if (previewing) stopPreview() else startPreview() }
                        .semantics { contentDescription = "Story preview. Tap to listen" }
                        .testTag("clip_story_preview"),
                    contentAlignment = Alignment.Center,
                ) {
                    Crossfade(
                        targetState = storyImage,
                        animationSpec = tween(durationMillis = if (previewing) 60 else 220),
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
                                .background(Color.Black.copy(alpha = 0.55f)),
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
                    } else if (!previewing) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f)),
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
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "Length",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CLIP_LENGTHS.forEach { seconds ->
                            val selected = lengthSec == seconds
                            Text(
                                "${seconds}s",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable(enabled = !busy) {
                                        stopPreview()
                                        lengthSec = seconds
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("clip_length_$seconds"),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "${formatDuration(startMs)} – ${formatDuration(startMs + lengthMs)}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (lyric != null) {
                        Text(
                            "♪ $lyric",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            ClipScrubber(
                seed = song.id.hashCode(),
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
                    "Drag the box to choose the part",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(formatDuration(songLength), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            }

            AnimatedVisibility(visible = busy, enter = fadeIn(), exit = fadeOut()) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    Text(exportLabel.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { exportProgress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            Text("Share to", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ClipTarget(
                    label = "Story",
                    icon = Icons.Rounded.CameraAlt,
                    background = Brush.linearGradient(listOf(Color(0xFF833AB4), Color(0xFFE1306C), Color(0xFFF77737))),
                    enabled = !busy,
                    testTag = "clip_share_instagram",
                ) { runExport(asVideo = true) { uri -> shareVideoToInstagramStory(context, uri) } }
                ClipTarget(
                    label = "WhatsApp",
                    icon = Icons.AutoMirrored.Rounded.Chat,
                    background = Brush.linearGradient(listOf(Color(0xFF25D366), Color(0xFF128C7E))),
                    enabled = !busy,
                    testTag = "clip_share_whatsapp",
                ) { runExport(asVideo = true) { uri -> shareFile(context, uri, "video/mp4", song, WHATSAPP_APP) } }
                ClipTarget(
                    label = "Audio only",
                    icon = Icons.Rounded.MusicNote,
                    background = Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant),
                    ),
                    enabled = !busy,
                    testTag = "clip_share_audio",
                ) { runExport(asVideo = false) { uri -> shareFile(context, uri, "audio/mp4", song, null) } }
                ClipTarget(
                    label = "More",
                    icon = Icons.Rounded.Share,
                    background = Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant),
                    ),
                    enabled = !busy,
                    testTag = "clip_share_more",
                ) { runExport(asVideo = true) { uri -> shareFile(context, uri, "video/mp4", song, null) } }
            }
        }
    }
}

/**
 * The whole song as a row of bars with the clip as a box you drag (or tap to jump to).
 * The bars are only decoration, not the real waveform.
 */
@Composable
private fun ClipScrubber(
    seed: Int,
    songLength: Long,
    startMs: Long,
    lengthMs: Long,
    playhead: Float?,
    accent: Color,
    idle: Color,
    enabled: Boolean,
    onStartChange: (Long) -> Unit,
) {
    val bars = remember(seed) {
        val random = java.util.Random(seed.toLong())
        val raw = FloatArray(56) { 0.25f + random.nextFloat() * 0.75f }
        // Smooth neighbours so it reads like music, not noise
        FloatArray(raw.size) { i ->
            val a = raw[(i - 1).coerceAtLeast(0)]
            val b = raw[i]
            val c = raw[(i + 1).coerceAtMost(raw.lastIndex)]
            (a + b * 2f + c) / 4f
        }
    }
    val latestStart by rememberUpdatedState(startMs)
    val latestOnChange by rememberUpdatedState(onStartChange)
    val strokePx = with(LocalDensity.current) { 2.dp.toPx() }
    val maxStart = (songLength - lengthMs).coerceAtLeast(0L)

    fun snapped(ms: Float): Long = ((ms / 1000f).roundToLong() * 1000L).coerceIn(0L, maxStart)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .pointerInput(enabled, songLength, lengthMs) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    // Tap: center the clip where you tapped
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
        val barSlot = w / bars.size
        val barWidth = barSlot * 0.55f
        val x0 = startMs.toFloat() / songLength * w
        val x1 = (startMs + lengthMs).toFloat() / songLength * w
        bars.forEachIndexed { i, value ->
            val cx = barSlot * (i + 0.5f)
            val bh = (h - 16f) * value
            drawRoundRect(
                color = if (cx in x0..x1) accent else idle,
                topLeft = Offset(cx - barWidth / 2f, (h - bh) / 2f),
                size = Size(barWidth, bh),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
        // The clip box
        drawRoundRect(
            color = accent.copy(alpha = 0.14f),
            topLeft = Offset(x0, 0f),
            size = Size((x1 - x0).coerceAtLeast(strokePx * 4), h),
            cornerRadius = CornerRadius(14f),
        )
        drawRoundRect(
            color = accent,
            topLeft = Offset(x0, strokePx / 2f),
            size = Size((x1 - x0).coerceAtLeast(strokePx * 4), h - strokePx),
            cornerRadius = CornerRadius(14f),
            style = Stroke(width = strokePx),
        )
        if (playhead != null) {
            val px = x0 + (x1 - x0) * playhead
            drawLine(Color.White, Offset(px, 4f), Offset(px, h - 4f), strokeWidth = strokePx)
        }
    }
}

@Composable
private fun SmallAction(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit, testTag: String) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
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
            .width(76.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(background, alpha = if (enabled) 1f else 0.4f),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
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
