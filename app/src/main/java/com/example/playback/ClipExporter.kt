package com.example.playback

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.data.model.LrcParser
import com.example.data.model.LyricLine
import com.example.data.model.Song
import java.io.File
import java.util.Random
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Makes shareable clips of a song, like Spotify's song previews:
 *  - a story video (1080x1920): Card, Full Canvas, or Vinyl style with live progress bar and synced/plain lyrics,
 *    with the chosen part of the song as its sound;
 *  - or just the audio part (.m4a);
 *  - plus quick waveform extraction and saving to device Movies / Music folders.
 */
@OptIn(UnstableApi::class)
object ClipExporter {

    const val CARD_WIDTH = 1080
    const val CARD_HEIGHT = 1920

    private fun clipsDir(context: Context) = File(context.cacheDir, "shared_clips").apply { mkdirs() }

    /**
     * Exports the story video. With synced lyrics (and [showLyrics] enabled) the card follows the song
     * line by line with smooth gliding transitions and an animated progress bar. [onProgress] gets 0..100.
     */
    suspend fun exportVideo(
        context: Context,
        song: Song,
        startMs: Long,
        lengthMs: Long,
        color: Int,
        lines: List<LyricLine>,
        style: StoryStyle = StoryStyle.CLASSIC,
        showLyrics: Boolean = true,
        plainLines: List<String> = emptyList(),
        onProgress: (Int) -> Unit,
    ): File {
        val dir = clipsDir(context)
        dir.listFiles { f -> f.name.startsWith("clip_frame_") }?.forEach { it.delete() }
        val cover = loadCover(context, song, 640)
        val effectiveLines = if (showLyrics) lines else emptyList()
        val shots = storyShots(effectiveLines, startMs, lengthMs)
        val frames = withContext(Dispatchers.Default) {
            val painter = StoryPainter(
                context = context,
                song = song,
                seedColor = color,
                cover = cover,
                lines = effectiveLines,
                startMs = startMs,
                lengthMs = lengthMs,
                scale = 1f,
                storyStyle = style,
                showLyrics = showLyrics,
                plainLines = plainLines,
            )
            val files = shots.mapIndexed { index, shot ->
                val bitmap = painter.frame(shot.activeIndex, shot.progress, shot.clipFraction)
                val file = File(dir, "clip_frame_$index.jpg")
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                bitmap.recycle()
                onProgress(((index + 1) * 30) / shots.size)
                file to shot.durationMs
            }
            painter.release()
            files
        }
        cover?.recycle()
        val output = File(dir, "${safeName(song)}_clip.mp4").apply { delete() }

        val pictures = frames.map { (file, durationMs) ->
            EditedMediaItem.Builder(
                MediaItem.Builder()
                    .setUri(Uri.fromFile(file))
                    .setImageDurationMs(durationMs)
                    .build(),
            )
                .setFrameRate(30)
                .build()
        }
        val composition = Composition.Builder(
            listOf(
                EditedMediaItemSequence(pictures),
                EditedMediaItemSequence(listOf(audioPart(song, startMs, lengthMs))),
            ),
        )
            .experimentalSetForceAudioTrack(true)
            .build()
        run(context, composition, output, withVideo = true) { encoder -> onProgress(30 + encoder * 70 / 100) }
        return output
    }

    /** One picture of the video: which line is sung, transition progress, clip progress fraction, and duration. */
    private data class Shot(
        val durationMs: Long,
        val activeIndex: Int,
        val progress: Float,
        val clipFraction: Float,
    )

    private data class Segment(val startMs: Long, val endMs: Long, val activeIndex: Int)

    /** Pictures for the whole clip: transition keyframes plus periodic progress steps. */
    private fun storyShots(lines: List<LyricLine>, startMs: Long, lengthMs: Long): List<Shot> {
        val segments = lyricSegments(lines, startMs, lengthMs)
        val safeLength = lengthMs.coerceAtLeast(1L).toFloat()
        val shots = ArrayList<Shot>()
        segments.forEachIndexed { index, segment ->
            val duration = (segment.endMs - segment.startMs).coerceAtLeast(100L)
            val previous = segments.getOrNull(index - 1)
            val animate = previous != null &&
                segment.activeIndex >= 0 &&
                segment.activeIndex == previous.activeIndex + 1 &&
                duration >= TRANSITION_STEPS * TRANSITION_STEP_MS + 200L
            var cursorMs = segment.startMs
            var remainingMs = duration
            if (animate) {
                for (step in 1 until TRANSITION_STEPS) {
                    val fraction = ((cursorMs - startMs) / safeLength).coerceIn(0f, 1f)
                    shots += Shot(
                        durationMs = TRANSITION_STEP_MS,
                        activeIndex = segment.activeIndex,
                        progress = step / TRANSITION_STEPS.toFloat(),
                        clipFraction = fraction,
                    )
                    cursorMs += TRANSITION_STEP_MS
                    remainingMs -= TRANSITION_STEP_MS
                }
            }
            // Subdivide long steady holds into gentle progress ticks (~1.5s) while keeping total frames reasonable
            val progressChunks = (remainingMs / PROGRESS_TICK_MS).toInt().coerceIn(1, 6)
            val chunkMs = (remainingMs / progressChunks).coerceAtLeast(100L)
            var left = remainingMs
            for (c in 0 until progressChunks) {
                val slice = if (c == progressChunks - 1) left else chunkMs
                val fraction = ((cursorMs + slice / 2 - startMs) / safeLength).coerceIn(0f, 1f)
                shots += Shot(
                    durationMs = slice,
                    activeIndex = segment.activeIndex,
                    progress = 1f,
                    clipFraction = fraction,
                )
                cursorMs += slice
                left -= slice
            }
        }
        return shots
    }

    /** Splits the clip at each lyric line change (very short lines are merged so nothing flickers). */
    private fun lyricSegments(lines: List<LyricLine>, startMs: Long, lengthMs: Long): List<Segment> {
        val endMs = startMs + lengthMs
        if (lines.isEmpty()) return listOf(Segment(startMs, endMs, -1))
        val cuts = (listOf(startMs, endMs) + lines.map { it.timestampMs }.filter { it > startMs && it < endMs })
            .distinct()
            .sorted()
        val raw = cuts.zipWithNext { a, b -> Segment(a, b, LrcParser.findActiveLineIndex(lines, a)) }
        val merged = ArrayList<Segment>()
        for (segment in raw) {
            val last = merged.lastOrNull()
            when {
                last != null && last.activeIndex == segment.activeIndex ->
                    merged[merged.lastIndex] = last.copy(endMs = segment.endMs)
                last != null && segment.endMs - segment.startMs < 400L ->
                    merged[merged.lastIndex] = last.copy(endMs = segment.endMs)
                else -> merged += segment
            }
        }
        while (merged.size > 40) {
            val shortest = (0 until merged.lastIndex).minByOrNull { merged[it].endMs - merged[it].startMs } ?: break
            merged[shortest] = merged[shortest].copy(endMs = merged[shortest + 1].endMs)
            merged.removeAt(shortest + 1)
        }
        return merged
    }

    private const val TRANSITION_STEPS = 6
    private const val TRANSITION_STEP_MS = 50L
    private const val PROGRESS_TICK_MS = 1_500L

    /** Exports only the sound of the chosen part, as AAC in an .m4a file. */
    suspend fun exportAudio(
        context: Context,
        song: Song,
        startMs: Long,
        lengthMs: Long,
        onProgress: (Int) -> Unit,
    ): File {
        val output = File(clipsDir(context), "${safeName(song)}_clip.m4a").apply { delete() }
        val composition = Composition.Builder(
            listOf(EditedMediaItemSequence(listOf(audioPart(song, startMs, lengthMs)))),
        ).build()
        run(context, composition, output, withVideo = false, onProgress = onProgress)
        return output
    }

    /** Saves an exported clip to public Movies/Resonance or Music/Resonance via Scoped Storage. */
    suspend fun saveClipToDevice(
        context: Context,
        sourceFile: File,
        song: Song,
        isVideo: Boolean,
    ): String? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists()) return@withContext null
        val ext = if (isVideo) "mp4" else "m4a"
        val mime = if (isVideo) "video/mp4" else "audio/mp4"
        val folderName = if (isVideo) "${Environment.DIRECTORY_MOVIES}/Resonance" else "${Environment.DIRECTORY_MUSIC}/Resonance"
        val displayName = "${safeName(song)}_clip_${System.currentTimeMillis()}.$ext"
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    if (isVideo) {
                        put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                        put(MediaStore.Video.Media.MIME_TYPE, mime)
                        put(MediaStore.Video.Media.RELATIVE_PATH, folderName)
                        put(MediaStore.Video.Media.IS_PENDING, 1)
                    } else {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                        put(MediaStore.Audio.Media.MIME_TYPE, mime)
                        put(MediaStore.Audio.Media.TITLE, "${song.title} (Clip)")
                        put(MediaStore.Audio.Media.ARTIST, song.artist)
                        put(MediaStore.Audio.Media.RELATIVE_PATH, folderName)
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                }
                val collection = if (isVideo) {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                }
                val uri = context.contentResolver.insert(collection, values) ?: return@runCatching null
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: return@runCatching null
                val publish = ContentValues().apply {
                    if (isVideo) {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    } else {
                        put(MediaStore.Audio.Media.IS_PENDING, 0)
                    }
                }
                context.contentResolver.update(uri, publish, null, null)
                folderName
            } else {
                val base = Environment.getExternalStoragePublicDirectory(
                    if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_MUSIC,
                )
                val targetDir = File(base, "Resonance").apply { mkdirs() }
                val dest = File(targetDir, displayName)
                sourceFile.copyTo(dest, overwrite = true)
                folderName
            }
        }.getOrNull()
    }

    /**
     * Samples a normalized [buckets]-bar energy contour from the audio file via [MediaExtractor]
     * packet sizes across seek windows, falling back to a musical seeded curve if unavailable.
     */
    suspend fun extractWaveform(
        context: Context,
        song: Song,
        durationMs: Long,
        buckets: Int = 64,
    ): FloatArray = withContext(Dispatchers.IO) {
        val fallback = fallbackWaveform(song.id.hashCode(), buckets)
        if (song.isSample || song.uri == Uri.EMPTY || durationMs <= 0L) return@withContext fallback

        val extracted = runCatching {
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, song.uri, null)
                var audioTrack = -1
                var trackDurationUs = durationMs * 1000L
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        audioTrack = i
                        if (format.containsKey(MediaFormat.KEY_DURATION)) {
                            trackDurationUs = format.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1_000L)
                        }
                        break
                    }
                }
                if (audioTrack < 0 || trackDurationUs <= 0L) return@runCatching null
                extractor.selectTrack(audioTrack)
                val samples = FloatArray(buckets)
                val stepUs = trackDurationUs / buckets
                for (b in 0 until buckets) {
                    val targetUs = b * stepUs
                    extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    var totalBytes = 0L
                    var framesRead = 0
                    while (framesRead < 6) {
                        val size = extractor.sampleSize
                        if (size <= 0L) break
                        totalBytes += size
                        framesRead++
                        if (!extractor.advance()) break
                    }
                    samples[b] = if (framesRead > 0) totalBytes.toFloat() / framesRead else 0f
                }
                val minVal = samples.minOrNull() ?: 0f
                val maxVal = samples.maxOrNull() ?: 0f
                val span = maxVal - minVal
                if (span <= 1f) return@runCatching null
                FloatArray(buckets) { idx ->
                    val norm = ((samples[idx] - minVal) / span).coerceIn(0f, 1f)
                    0.22f + norm * 0.78f
                }
            } finally {
                runCatching { extractor.release() }
            }
        }.getOrNull()

        if (extracted == null) return@withContext fallback
        // Smooth neighbours slightly so transitions read organically
        FloatArray(buckets) { i ->
            val a = extracted[(i - 1).coerceAtLeast(0)]
            val b = extracted[i]
            val c = extracted[(i + 1).coerceAtMost(buckets - 1)]
            (a + b * 2f + c) / 4f
        }
    }

    internal fun fallbackWaveform(seed: Int, buckets: Int = 64): FloatArray {
        val random = Random(seed.toLong())
        val raw = FloatArray(buckets) { 0.24f + random.nextFloat() * 0.76f }
        return FloatArray(buckets) { i ->
            val a = raw[(i - 1).coerceAtLeast(0)]
            val b = raw[i]
            val c = raw[(i + 1).coerceAtMost(raw.lastIndex)]
            (a + b * 2f + c) / 4f
        }
    }

    private fun audioPart(song: Song, startMs: Long, lengthMs: Long): EditedMediaItem {
        val item = MediaItem.Builder()
            .setUri(song.uri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs)
                    .setEndPositionMs(startMs + lengthMs)
                    .build(),
            )
            .build()
        return EditedMediaItem.Builder(item)
            .setRemoveVideo(true)
            .build()
    }

    /** Runs Transformer on the main thread and waits for it, reporting progress. */
    private suspend fun run(
        context: Context,
        composition: Composition,
        output: File,
        withVideo: Boolean,
        onProgress: (Int) -> Unit,
    ) = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            val handler = Handler(Looper.getMainLooper())
            val builder = Transformer.Builder(context)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
            if (withVideo) builder.setVideoMimeType(MimeTypes.VIDEO_H264)
            lateinit var poll: Runnable
            val transformer = builder
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        handler.removeCallbacks(poll)
                        onProgress(100)
                        if (continuation.isActive) continuation.resume(Unit)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        handler.removeCallbacks(poll)
                        output.delete()
                        if (continuation.isActive) continuation.resumeWithException(exportException)
                    }
                })
                .build()
            val holder = ProgressHolder()
            poll = Runnable {
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(holder.progress)
                }
                handler.postDelayed(poll, 200L)
            }
            continuation.invokeOnCancellation {
                handler.post {
                    handler.removeCallbacks(poll)
                    transformer.cancel()
                    output.delete()
                }
            }
            transformer.start(composition, output.absolutePath)
            handler.postDelayed(poll, 200L)
        }
    }

    internal suspend fun loadCover(context: Context, song: Song, size: Int): Bitmap? = withContext(Dispatchers.IO) {
        val model: Any = song.fallbackDrawableResId ?: song.artworkUri ?: return@withContext null
        runCatching {
            val request = ImageRequest.Builder(context)
                .data(model)
                .size(size)
                .allowHardware(false)
                .build()
            val result = context.imageLoader.execute(request) as? SuccessResult
            (result?.drawable as? BitmapDrawable)?.bitmap?.copy(Bitmap.Config.ARGB_8888, false)
        }.getOrNull()
    }

    internal fun font(context: Context, res: Int): Typeface =
        runCatching { ResourcesCompat.getFont(context, res) }.getOrNull() ?: Typeface.DEFAULT_BOLD

    internal fun clock(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(total / 60, total % 60)
    }

    private fun safeName(song: Song): String =
        song.title.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().replace(' ', '_').take(40).ifBlank { "song" }
}
