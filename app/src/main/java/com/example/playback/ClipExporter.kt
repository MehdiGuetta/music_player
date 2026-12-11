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
     * Exports the story video. With synced lyrics the card changes with the song: one picture
     * per lyric line, each shown exactly while that line is sung. [onProgress] gets 0..100.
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
        val segments = lyricSegments(lines, startMs, lengthMs)
        val frames = withContext(Dispatchers.Default) {
            segments.mapIndexed { index, segment ->
                val bitmap = drawFrame(context, song, color, cover, lines, segment.activeIndex, startMs, lengthMs)
                val file = File(dir, "clip_frame_$index.jpg")
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 94, it) }
                bitmap.recycle()
                file to (segment.endMs - segment.startMs)
            }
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
        run(context, composition, output, withVideo = true, onProgress = onProgress)
        return output
    }

    private data class Segment(val startMs: Long, val endMs: Long, val activeIndex: Int)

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
        // Keep the video light: at most 60 pictures
        while (merged.size > 60) {
            val shortest = (0 until merged.lastIndex).minByOrNull { merged[it].endMs - merged[it].startMs } ?: break
            merged[shortest] = merged[shortest].copy(endMs = merged[shortest + 1].endMs)
            merged.removeAt(shortest + 1)
        }
        return merged
    }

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

    /**
     * One picture of the story (1080x1920): a compact card in the middle, like Spotify's —
     * small cover with title and artist, then the lyrics with the sung line in white (or a
     * bigger cover when there are no synced lyrics), and the app name with the time range.
     */
    private fun drawFrame(
        context: Context,
        song: Song,
        color: Int,
        cover: Bitmap?,
        lines: List<LyricLine>,
        activeIndex: Int,
        startMs: Long,
        lengthMs: Long,
    ): Bitmap {
        val w = CARD_WIDTH
        val h = CARD_HEIGHT
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()

        val cardColor = cardColorOf(color)
        // Backdrop: a deeper shade of the card color
        canvas.drawRect(
            0f, 0f, w.toFloat(), h.toFloat(),
            Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    ColorUtils.blendARGB(cardColor, black, 0.45f),
                    ColorUtils.blendARGB(cardColor, black, 0.82f),
                    Shader.TileMode.CLAMP,
                )
            },
        )

        val extraBold = font(context, R.font.jakarta_extrabold)
        val semiBold = font(context, R.font.jakarta_semibold)
        val bold = font(context, R.font.jakarta_bold)

        val cardLeft = 110f
        val cardRight = w - 110f
        val cardWidth = cardRight - cardLeft
        val pad = 56f
        val hasLyrics = lines.isNotEmpty()
        val cardHeight = if (hasLyrics) 1000f else 1080f
        val cardTop = (h - cardHeight) / 2f
        val card = RectF(cardLeft, cardTop, cardRight, cardTop + cardHeight)
        canvas.drawRoundRect(
            card, 52f, 52f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = cardColor
                setShadowLayer(70f, 0f, 28f, 0x66000000)
            },
        )

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = white
            typeface = extraBold
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = 0xCCFFFFFF.toInt()
            typeface = semiBold
        }
        val innerLeft = cardLeft + pad
        val innerWidth = cardWidth - pad * 2

        val contentBottom: Float
        if (hasLyrics) {
            // Header: small cover + title / artist
            val coverSize = 136f
            val coverRect = RectF(innerLeft, cardTop + pad, innerLeft + coverSize, cardTop + pad + coverSize)
            drawCover(canvas, cover, coverRect, 18f)
            val textLeft = coverRect.right + 30f
            val textWidth = cardRight - pad - textLeft
            titlePaint.textSize = 46f
            artistPaint.textSize = 36f
            val title = TextUtils.ellipsize(song.title, titlePaint, textWidth, TextUtils.TruncateAt.END)
            val artist = TextUtils.ellipsize(song.artist, artistPaint, textWidth, TextUtils.TruncateAt.END)
            canvas.drawText(title, 0, title.length, textLeft, coverRect.top + 60f, titlePaint)
            canvas.drawText(artist, 0, artist.length, textLeft, coverRect.top + 112f, artistPaint)

            // Lyrics window: the previous line, the sung line (white) and what comes next
            val areaTop = coverRect.bottom + 56f
            val areaBottom = cardTop + cardHeight - 140f
            val sung = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = white
                textSize = 60f
                typeface = extraBold
            }
            val other = TextPaint(sung).apply { this.color = 0x73FFFFFF }
            val first = (if (activeIndex >= 0) activeIndex - 1 else 0).coerceAtLeast(0)
            canvas.save()
            canvas.clipRect(innerLeft - 4f, areaTop, cardRight - pad + 4f, areaBottom)
            var y = areaTop
            var index = first
            while (index < lines.size && y < areaBottom) {
                val text = lines[index].text.ifBlank { "♪" }
                val layout = StaticLayout.Builder
                    .obtain(text, 0, text.length, if (index == activeIndex) sung else other, innerWidth.toInt())
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 1.06f)
                    .setMaxLines(3)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .build()
                canvas.save()
                canvas.translate(innerLeft, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 30f
                index++
            }
            canvas.restore()
            // Soft fade at the bottom of the lyrics so cut lines don't end abruptly
            canvas.drawRect(
                cardLeft, areaBottom - 90f, cardRight, areaBottom,
                Paint().apply {
                    shader = LinearGradient(
                        0f, areaBottom - 90f, 0f, areaBottom,
                        ColorUtils.setAlphaComponent(cardColor, 0), cardColor,
                        Shader.TileMode.CLAMP,
                    )
                },
            )
            contentBottom = areaBottom
        } else {
            // No synced lyrics: a bigger cover with the title and artist under it
            val coverSize = innerWidth
            val coverRect = RectF(innerLeft, cardTop + pad, innerLeft + coverSize, cardTop + pad + coverSize)
            drawCover(canvas, cover, coverRect, 28f)
            titlePaint.textSize = 54f
            artistPaint.textSize = 40f
            val title = TextUtils.ellipsize(song.title, titlePaint, innerWidth, TextUtils.TruncateAt.END)
            val artist = TextUtils.ellipsize(song.artist, artistPaint, innerWidth, TextUtils.TruncateAt.END)
            canvas.drawText(title, 0, title.length, innerLeft, coverRect.bottom + 84f, titlePaint)
            canvas.drawText(artist, 0, artist.length, innerLeft, coverRect.bottom + 140f, artistPaint)
            contentBottom = coverRect.bottom + 140f
        }

        // Footer inside the card: logo, app name and the part of the song
        val footerY = maxOf(contentBottom + 70f, cardTop + cardHeight - pad - 10f)
        val logo = ContextCompat.getDrawable(context, R.drawable.ic_launcher_lime_foreground)
        if (logo != null) {
            // The icon file has adaptive-icon padding; draw it bigger so the disc is ~52px
            val logoSize = 88
            val left = (innerLeft - 18f).toInt()
            val top = (footerY - 58f).toInt()
            logo.setBounds(left, top, left + logoSize, top + logoSize)
            logo.draw(canvas)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = white
            textSize = 34f
            typeface = bold
        }
        canvas.drawText("Resonance", innerLeft + 76f, footerY, footerPaint)
        val timePaint = TextPaint(footerPaint).apply {
            this.color = 0xB3FFFFFF.toInt()
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("${clock(startMs)} – ${clock(startMs + lengthMs)}", cardRight - pad, footerY, timePaint)
        return bitmap
    }

    private fun drawCover(canvas: Canvas, cover: Bitmap?, rect: RectF, radius: Float) {
        if (cover != null) {
            val save = canvas.save()
            val path = android.graphics.Path().apply { addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW) }
            canvas.clipPath(path)
            canvas.drawBitmap(cover, null, rect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            canvas.restoreToCount(save)
        } else {
            canvas.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF })
        }
    }

    /** The cover color kept in its hue but deep enough for white text (same idea as the lyrics screen). */
    private fun cardColorOf(color: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        if (hsl[1] > 0.12f) hsl[1] = hsl[1].coerceIn(0.35f, 0.85f)
        hsl[2] = hsl[2].coerceIn(0.26f, 0.40f)
        return ColorUtils.HSLToColor(hsl)
    }

    private suspend fun loadCover(context: Context, song: Song, size: Int): Bitmap? = withContext(Dispatchers.IO) {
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

    private fun font(context: Context, res: Int): Typeface =
        runCatching { ResourcesCompat.getFont(context, res) }.getOrNull() ?: Typeface.DEFAULT_BOLD

    private fun clock(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(total / 60, total % 60)
    }

    private fun safeName(song: Song): String =
        song.title.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().replace(' ', '_').take(40).ifBlank { "song" }
}
