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

    /** Exports the story video. [onProgress] gets 0..100 when the encoder reports it. */
    suspend fun exportVideo(
        context: Context,
        song: Song,
        startMs: Long,
        lengthMs: Long,
        color: Int,
        lyricLine: String?,
        onProgress: (Int) -> Unit,
    ): File {
        val dir = clipsDir(context)
        val card = drawCard(context, song, color, lyricLine, startMs, lengthMs)
        val cardFile = File(dir, "clip_card.png")
        withContext(Dispatchers.IO) {
            cardFile.outputStream().use { card.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        card.recycle()
        val output = File(dir, "${safeName(song)}_clip.mp4").apply { delete() }

        val picture = EditedMediaItem.Builder(
            MediaItem.Builder()
                .setUri(Uri.fromFile(cardFile))
                .setImageDurationMs(lengthMs)
                .build(),
        )
            .setFrameRate(30)
            .build()
        val composition = Composition.Builder(
            listOf(
                EditedMediaItemSequence(listOf(picture)),
                EditedMediaItemSequence(listOf(audioPart(song, startMs, lengthMs))),
            ),
        )
            // The picture has no sound of its own; the song part is mixed in from the second track
            .experimentalSetForceAudioTrack(true)
            .build()
        run(context, composition, output, withVideo = true, onProgress = onProgress)
        return output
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

    private suspend fun drawCard(
        context: Context,
        song: Song,
        color: Int,
        lyricLine: String?,
        startMs: Long,
        lengthMs: Long,
    ): Bitmap {
        val cover = loadCover(context, song, 860)
        return withContext(Dispatchers.Default) {
            val w = CARD_WIDTH
            val h = CARD_HEIGHT
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            // Background: the cover color, deepening towards the bottom
            val top = ColorUtils.blendARGB(color, 0xFF000000.toInt(), 0.15f)
            val bottom = ColorUtils.blendARGB(color, 0xFF000000.toInt(), 0.78f)
            canvas.drawRect(
                0f, 0f, w.toFloat(), h.toFloat(),
                Paint().apply { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), top, bottom, Shader.TileMode.CLAMP) },
            )

            val extraBold = font(context, R.font.jakarta_extrabold)
            val semiBold = font(context, R.font.jakarta_semibold)
            val bold = font(context, R.font.jakarta_bold)
            val side = 100f

            // Cover with soft shadow and rounded corners
            val coverSize = 820f
            val coverLeft = (w - coverSize) / 2f
            val coverTop = if (lyricLine.isNullOrBlank()) 330f else 250f
            val coverRect = RectF(coverLeft, coverTop, coverLeft + coverSize, coverTop + coverSize)
            canvas.drawRoundRect(
                coverRect, 44f, 44f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = 0xFF000000.toInt()
                    setShadowLayer(60f, 0f, 24f, 0x88000000.toInt())
                },
            )
            if (cover != null) {
                val save = canvas.save()
                val path = android.graphics.Path().apply { addRoundRect(coverRect, 44f, 44f, android.graphics.Path.Direction.CW) }
                canvas.clipPath(path)
                canvas.drawBitmap(cover, null, coverRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
                canvas.restoreToCount(save)
            } else {
                canvas.drawRoundRect(coverRect, 44f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0x33FFFFFF })
            }

            var y = coverRect.bottom + 110f
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = 0xFFFFFFFF.toInt()
                textSize = 68f
                typeface = extraBold
                letterSpacing = -0.01f
            }
            val title = TextUtils.ellipsize(song.title, titlePaint, w - side * 2, TextUtils.TruncateAt.END)
            canvas.drawText(title, 0, title.length, side, y, titlePaint)
            y += 70f
            val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = 0xCCFFFFFF.toInt()
                textSize = 46f
                typeface = semiBold
            }
            val artist = TextUtils.ellipsize(song.artist, artistPaint, w - side * 2, TextUtils.TruncateAt.END)
            canvas.drawText(artist, 0, artist.length, side, y, artistPaint)

            // The lyric line heard at the start of the clip
            if (!lyricLine.isNullOrBlank()) {
                y += 70f
                val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = 0xFFFFFFFF.toInt()
                    textSize = 58f
                    typeface = extraBold
                }
                val layout = StaticLayout.Builder
                    .obtain(lyricLine, 0, lyricLine.length, lyricPaint, (w - side * 2).toInt())
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 1.08f)
                    .setMaxLines(3)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .build()
                canvas.save()
                canvas.translate(side, y)
                layout.draw(canvas)
                canvas.restore()
            }

            // Footer: app logo, name and the part of the song
            val footerY = h - 150f
            val logo = ContextCompat.getDrawable(context, R.drawable.ic_launcher_lime_foreground)
            if (logo != null) {
                // The icon file has adaptive-icon padding; draw it bigger so the disc fills ~64px
                val logoSize = 108
                val left = (side - 22f).toInt()
                val topPx = (footerY - 70f).toInt()
                logo.setBounds(left, topPx, left + logoSize, topPx + logoSize)
                logo.draw(canvas)
            }
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = 0xFFFFFFFF.toInt()
                textSize = 40f
                typeface = bold
            }
            canvas.drawText("Resonance", side + 96f, footerY, footerPaint)
            val timePaint = TextPaint(footerPaint).apply {
                this.color = 0xB3FFFFFF.toInt()
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(
                "${clock(startMs)} – ${clock(startMs + lengthMs)}",
                w - side, footerY, timePaint,
            )
            cover?.recycle()
            bitmap
        }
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
