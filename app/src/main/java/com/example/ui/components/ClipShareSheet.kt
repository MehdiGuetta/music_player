package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.model.LyricLine
import com.example.data.model.Song
import com.example.playback.ClipExporter
import java.io.File
import kotlin.math.roundToLong
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val INSTAGRAM_APP = "com.instagram.android"
private const val WHATSAPP_APP = "com.whatsapp"

/** Clip lengths offered (seconds). Instagram Stories take up to 60 s per story. */
private val CLIP_LENGTHS = listOf(15, 30, 60)

/**
 * "Share a clip" (like Spotify's song previews): choose 15, 30 or 60 seconds of the song,
 * listen to it, then send it to an Instagram Story or WhatsApp as a video with the cover,
 * or as an audio file.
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
            delay(100L)
        }
    }

    // ----- Export -----
    var exportJob by remember { mutableStateOf<Job?>(null) }
    var exportLabel by remember { mutableStateOf<String?>(null) }
    var exportProgress by remember { mutableIntStateOf(0) }
    // Reuse what was already made for the same part (sharing to several apps)
    var madeVideo by remember { mutableStateOf<Pair<String, File>?>(null) }
    var madeAudio by remember { mutableStateOf<Pair<String, File>?>(null) }
    val partKey = "${song.id}_${startMs}_$lengthMs"
    val cardColor = (coverColor ?: Color(0xFF3A3A44)).toArgb()

    fun runExport(asVideo: Boolean, then: (Uri) -> Unit) {
        if (exportJob?.isActive == true) return
        stopPreview()
        val ready = if (asVideo) madeVideo else madeAudio
        if (ready != null && ready.first == partKey && ready.second.exists()) {
            then(fileUri(context, ready.second))
            return
        }
        exportJob = scope.launch {
            exportLabel = if (asVideo) "Making the story video…" else "Cutting the audio…"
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
                .padding(bottom = 28.dp)
                .testTag("clip_share_sheet"),
        ) {
            Text(
                "Share a clip",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                "Pick a part of the song and send it to your story or a chat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Song + the lyric heard at the start of the clip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background((coverColor ?: MaterialTheme.colorScheme.surfaceVariant).copy(alpha = 0.35f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlbumArtwork(
                    song = song,
                    modifier = Modifier.size(64.dp),
                    shape = RoundedCornerShape(10.dp),
                    iconSize = 24.dp,
                    artworkSize = 128.dp,
                    crossfade = false,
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
                        song.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (lyric != null) {
                        Text(
                            "♪ $lyric",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text("Length", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CLIP_LENGTHS.forEach { seconds ->
                    val selected = lengthSec == seconds
                    Text(
                        "$seconds s",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .border(
                                1.dp,
                                if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                                CircleShape,
                            )
                            .clickable {
                                stopPreview()
                                lengthSec = seconds
                            }
                            .padding(horizontal = 18.dp, vertical = 9.dp)
                            .testTag("clip_length_$seconds"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Part",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${formatDuration(startMs)} – ${formatDuration(startMs + lengthMs)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Slider(
                value = if (maxStart > 0) startMs.toFloat() / maxStart else 0f,
                onValueChange = { fraction ->
                    if (previewing) stopPreview()
                    // Snap to whole seconds so the times read cleanly
                    startMs = ((fraction * maxStart) / 1000f).roundToLong() * 1000L
                },
                enabled = maxStart > 0,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.testTag("clip_start_slider"),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallAction(
                    icon = if (previewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    label = if (previewing) "Stop" else "Listen",
                    onClick = { if (previewing) stopPreview() else startPreview() },
                    testTag = "clip_preview_button",
                )
                Spacer(modifier = Modifier.width(8.dp))
                SmallAction(
                    icon = Icons.Rounded.MyLocation,
                    label = "From now",
                    onClick = {
                        stopPreview()
                        startMs = (startHintMs / 1000L * 1000L).coerceIn(0L, maxStart)
                    },
                    testTag = "clip_from_now_button",
                )
            }
            AnimatedVisibility(visible = previewing, enter = fadeIn(), exit = fadeOut()) {
                LinearProgressIndicator(
                    progress = { previewProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                )
            }

            Spacer(modifier = Modifier.height(22.dp))
            exportLabel?.let { label ->
                Text(label, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { exportProgress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            val busy = exportLabel != null
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ClipTarget(
                    label = "Instagram Story",
                    badge = "IG",
                    background = Color(0xFFD62976),
                    enabled = !busy,
                    testTag = "clip_share_instagram",
                ) { runExport(asVideo = true) { uri -> shareVideoToInstagramStory(context, uri) } }
                ClipTarget(
                    label = "WhatsApp",
                    badge = "WA",
                    background = Color(0xFF25D366),
                    enabled = !busy,
                    testTag = "clip_share_whatsapp",
                ) { runExport(asVideo = true) { uri -> shareFile(context, uri, "video/mp4", song, WHATSAPP_APP) } }
                ClipTarget(
                    label = "Audio only",
                    icon = Icons.Rounded.AudioFile,
                    background = MaterialTheme.colorScheme.surfaceVariant,
                    enabled = !busy,
                    testTag = "clip_share_audio",
                ) { runExport(asVideo = false) { uri -> shareFile(context, uri, "audio/mp4", song, null) } }
                ClipTarget(
                    label = "More",
                    icon = Icons.Rounded.Share,
                    background = MaterialTheme.colorScheme.surfaceVariant,
                    enabled = !busy,
                    testTag = "clip_share_more",
                ) { runExport(asVideo = true) { uri -> shareFile(context, uri, "video/mp4", song, null) } }
            }
        }
    }
}

@Composable
private fun SmallAction(icon: ImageVector, label: String, onClick: () -> Unit, testTag: String) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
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
    background: Color,
    enabled: Boolean,
    testTag: String,
    badge: String? = null,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(78.dp)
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
                .background(if (enabled) background else background.copy(alpha = 0.4f)),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            } else if (badge != null) {
                Text(badge, color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold))
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 2,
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
