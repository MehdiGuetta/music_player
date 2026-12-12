package com.example.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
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
import com.example.R
import com.example.data.model.LrcParser
import com.example.data.model.LyricLine
import com.example.data.model.Song
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Makes shareable clips of a song, like Spotify's song previews:
 *  - a story video (1080x1920): a card with the cover, title, artist and the lyric line,
 *    with the chosen part of the song as its sound;
 *  - or just the audio part (.m4a).
 * Uses Media3 Transformer, so the work runs on the phone's hardware encoders.
 */
@OptIn(UnstableApi::class)
object ClipExporter {

    const val CARD_WIDTH = 1080
    const val CARD_HEIGHT = 1920

    private fun clipsDir(context: Context) = File(context.cacheDir, "shared_clips").apply { mkdirs() }

    /**
     * Exports the story video. With synced lyrics the card follows the song line by line, and
     * each change is animated: the lyrics glide up while the old line dims and the new one
     * lights up (about a third of a second), like the lyrics screen. [onProgress] gets 0..100.
     */
    suspend fun exportVideo(
        context: Context,
        song: Song,
        startMs: Long,
        lengthMs: Long,
        color: Int,
        lines: List<LyricLine>,
        onProgress: (Int) -> Unit,
    ): File {
        val dir = clipsDir(context)
        dir.listFiles { f -> f.name.startsWith("clip_frame_") }?.forEach { it.delete() }
        val cover = loadCover(context, song, 420)
        val shots = storyShots(lines, startMs, lengthMs)
        val frames = withContext(Dispatchers.Default) {
            val painter = StoryPainter(context, song, color, cover, lines, startMs, lengthMs, scale = 1f)
            val files = shots.mapIndexed { index, shot ->
                val bitmap = painter.frame(shot.activeIndex, shot.progress)
                val file = File(dir, "clip_frame_$index.jpg")
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                bitmap.recycle()
                // Pictures are about a third of the work; the encoder reports the rest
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
            // The pictures have no sound of their own; the song part is mixed in from the second track
            .experimentalSetForceAudioTrack(true)
            .build()
        run(context, composition, output, withVideo = true) { encoder -> onProgress(30 + encoder * 70 / 100) }
        return output
    }

    /** One picture of the video: which line is sung, how far the move to it is (0..1), for how long. */
    private data class Shot(val durationMs: Long, val activeIndex: Int, val progress: Float)

    private data class Segment(val startMs: Long, val endMs: Long, val activeIndex: Int)

    /** Pictures for the whole clip: a few in-between pictures at each line change, then a still. */
    private fun storyShots(lines: List<LyricLine>, startMs: Long, lengthMs: Long): List<Shot> {
        val segments = lyricSegments(lines, startMs, lengthMs)
        val shots = ArrayList<Shot>()
        segments.forEachIndexed { index, segment ->
            val duration = segment.endMs - segment.startMs
            val previous = segments.getOrNull(index - 1)
            val animate = previous != null &&
                segment.activeIndex >= 0 &&
                segment.activeIndex == previous.activeIndex + 1 &&
                duration >= TRANSITION_STEPS * TRANSITION_STEP_MS + 200L
            if (animate) {
                for (step in 1 until TRANSITION_STEPS) {
                    shots += Shot(TRANSITION_STEP_MS, segment.activeIndex, step / TRANSITION_STEPS.toFloat())
                }
                shots += Shot(duration - (TRANSITION_STEPS - 1) * TRANSITION_STEP_MS, segment.activeIndex, 1f)
            } else {
                shots += Shot(duration, segment.activeIndex, 1f)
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
        // Keep the video light: at most 40 lines (each with its few in-between pictures)
        while (merged.size > 40) {
            val shortest = (0 until merged.lastIndex).minByOrNull { merged[it].endMs - merged[it].startMs } ?: break
            merged[shortest] = merged[shortest].copy(endMs = merged[shortest + 1].endMs)
            merged.removeAt(shortest + 1)
        }
        return merged
    }

    private const val TRANSITION_STEPS = 6
    private const val TRANSITION_STEP_MS = 50L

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
            .setRemoveVideo(true) // embedded cover art in MP3s counts as "video"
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

    // ---------- The story picture ----------

    /** The cover, as a software bitmap the story pictures can be drawn from. */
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
