package com.example.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.example.R
import com.example.data.model.LyricLine
import com.example.data.model.Song

/**
 * Draws the pictures of a shared clip's story (1080x1920 at [scale] 1): a compact card in the
 * middle, like Spotify's — small cover, title and artist, a lyrics window, and the app name
 * with the time range. Everything that never changes is drawn once; each picture only adds
 * the lyrics, so the in-between pictures of a transition are quick to make.
 *
 * [scale] < 1 draws a smaller copy, used for the live preview in the share sheet.
 */
internal class StoryPainter(
    context: Context,
    private val song: Song,
    color: Int,
    private val cover: Bitmap?,
    private val lines: List<LyricLine>,
    startMs: Long,
    lengthMs: Long,
    private val scale: Float,
) {
    private val outWidth = (ClipExporter.CARD_WIDTH * scale).toInt().coerceAtLeast(1)
    private val outHeight = (ClipExporter.CARD_HEIGHT * scale).toInt().coerceAtLeast(1)

    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val dim = 0x6BFFFFFF
    private val cardColor = cardColorOf(color)

    private val extraBold = ClipExporter.font(context, R.font.jakarta_extrabold)
    private val semiBold = ClipExporter.font(context, R.font.jakarta_semibold)
    private val bold = ClipExporter.font(context, R.font.jakarta_bold)

    private val hasLyrics = lines.isNotEmpty()
    private val cardLeft = 100f
    private val cardRight = ClipExporter.CARD_WIDTH - 100f
    private val pad = 60f
    private val innerLeft = cardLeft + pad
    private val innerWidth = cardRight - cardLeft - pad * 2
    private val cardHeight = if (hasLyrics) 1040f else 1120f
    private val cardTop = (ClipExporter.CARD_HEIGHT - cardHeight) / 2f - 20f
    private val card = RectF(cardLeft, cardTop, cardRight, cardTop + cardHeight)

    private val headerCover = 140f
    private val lyricsTop = cardTop + pad + headerCover + 50f
    private val lyricsBottom = cardTop + cardHeight - 150f
    /** Where the sung line rests: one line below the top of the window. */
    private val restY = lyricsTop

    private val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 62f
        typeface = extraBold
        setColor(white)
    }
    private val lyricGap = 34f
    private val layouts = HashMap<Int, StaticLayout>()

    private val base: Bitmap = drawBase(context, startMs, lengthMs)

    /**
     * The picture with [activeIndex] sung. [progress] < 1 is part-way through the move from the
     * previous line: the lyrics glide up and the colors cross over, with an ease in and out.
     */
    @Synchronized
    fun frame(activeIndex: Int, progress: Float = 1f): Bitmap {
        val bitmap = base.copy(Bitmap.Config.ARGB_8888, true)
        if (hasLyrics) {
            val canvas = Canvas(bitmap)
            canvas.scale(scale, scale)
            drawLyrics(canvas, activeIndex, progress.coerceIn(0f, 1f))
        }
        return bitmap
    }

    fun release() {
        if (!base.isRecycled) base.recycle()
    }

    // ---------- Lyrics ----------

    private fun layoutOf(index: Int): StaticLayout = layouts.getOrPut(index) {
        val text = lines[index].text.ifBlank { "♪" }
        StaticLayout.Builder
            .obtain(text, 0, text.length, lyricPaint, innerWidth.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.05f)
            .setMaxLines(3)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    private fun drawLyrics(canvas: Canvas, active: Int, progress: Float) {
        val eased = easeInOut(progress)
        val moving = progress < 1f && active >= 1
        // First line drawn: the one before the sung line (or, mid-move, the one before that)
        val settledFirst = (active - 1).coerceAtLeast(0)
        val first = if (moving) (active - 2).coerceAtLeast(0) else settledFirst
        val shift = if (moving && active - 2 >= 0) (layoutOf(active - 2).height + lyricGap) * eased else 0f

        canvas.save()
        canvas.clipRect(innerLeft - 6f, lyricsTop - 10f, cardRight - pad + 6f, lyricsBottom)
        var y = restY - shift
        var index = first
        while (index < lines.size && y < lyricsBottom) {
            val layout = layoutOf(index)
            val weight = when {
                index == active -> if (moving) eased else 1f
                index == active - 1 && moving -> 1f - eased
                else -> 0f
            }
            lyricPaint.color = ColorUtils.blendARGB(dim, white, weight)
            canvas.save()
            canvas.translate(innerLeft, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + lyricGap
            index++
        }
        canvas.restore()

        // Soft fades at both edges of the window, so lines slide in and out gently
        fade(canvas, lyricsTop - 10f, lyricsTop + 40f, fromCard = true)
        fade(canvas, lyricsBottom - 110f, lyricsBottom, fromCard = false)
    }

    private fun fade(canvas: Canvas, top: Float, bottom: Float, fromCard: Boolean) {
        val solid = cardColor
        val clear = ColorUtils.setAlphaComponent(cardColor, 0)
        canvas.drawRect(
            cardLeft, top, cardRight, bottom,
            Paint().apply {
                shader = LinearGradient(
                    0f, top, 0f, bottom,
                    if (fromCard) solid else clear,
                    if (fromCard) clear else solid,
                    Shader.TileMode.CLAMP,
                )
            },
        )
    }

    private fun easeInOut(t: Float): Float =
        if (t < 0.5f) 4f * t * t * t else 1f - Math.pow((-2.0 * t + 2.0), 3.0).toFloat() / 2f

    // ---------- Everything that doesn't change ----------

    private fun drawBase(context: Context, startMs: Long, lengthMs: Long): Bitmap {
        val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        val w = ClipExporter.CARD_WIDTH.toFloat()
        val h = ClipExporter.CARD_HEIGHT.toFloat()

        // Backdrop: a deeper shade of the card color
        canvas.drawRect(
            0f, 0f, w, h,
            Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h,
                    ColorUtils.blendARGB(cardColor, black, 0.42f),
                    ColorUtils.blendARGB(cardColor, black, 0.84f),
                    Shader.TileMode.CLAMP,
                )
            },
        )
        canvas.drawRoundRect(
            card, 56f, 56f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cardColor
                setShadowLayer(70f, 0f, 28f, 0x66000000)
            },
        )
        // A faint light at the top of the card gives it some depth
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(card, 56f, 56f, Path.Direction.CW) })
        canvas.drawRect(
            card.left, card.top, card.right, card.top + 360f,
            Paint().apply {
                shader = LinearGradient(
                    0f, card.top, 0f, card.top + 360f,
                    0x1FFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP,
                )
            },
        )
        canvas.restore()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = white
            typeface = extraBold
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            typeface = semiBold
        }

        val contentBottom: Float
        if (hasLyrics) {
            val coverRect = RectF(innerLeft, cardTop + pad, innerLeft + headerCover, cardTop + pad + headerCover)
            drawCover(canvas, coverRect, 20f)
            val textLeft = coverRect.right + 32f
            val textWidth = cardRight - pad - textLeft
            titlePaint.textSize = 48f
            artistPaint.textSize = 36f
            val title = TextUtils.ellipsize(song.title, titlePaint, textWidth, TextUtils.TruncateAt.END)
            val artist = TextUtils.ellipsize(song.artist, artistPaint, textWidth, TextUtils.TruncateAt.END)
            canvas.drawText(title, 0, title.length, textLeft, coverRect.top + 62f, titlePaint)
            canvas.drawText(artist, 0, artist.length, textLeft, coverRect.top + 114f, artistPaint)
            contentBottom = lyricsBottom
        } else {
            val coverRect = RectF(innerLeft, cardTop + pad, innerLeft + innerWidth, cardTop + pad + innerWidth)
            drawCover(canvas, coverRect, 30f)
            titlePaint.textSize = 56f
            artistPaint.textSize = 40f
            val title = TextUtils.ellipsize(song.title, titlePaint, innerWidth, TextUtils.TruncateAt.END)
            val artist = TextUtils.ellipsize(song.artist, artistPaint, innerWidth, TextUtils.TruncateAt.END)
            canvas.drawText(title, 0, title.length, innerLeft, coverRect.bottom + 86f, titlePaint)
            canvas.drawText(artist, 0, artist.length, innerLeft, coverRect.bottom + 142f, artistPaint)
            contentBottom = coverRect.bottom + 142f
        }

        // Footer inside the card: logo, app name and the part of the song
        val footerY = maxOf(contentBottom + 70f, cardTop + cardHeight - pad - 8f)
        ContextCompat.getDrawable(context, R.drawable.ic_launcher_lime_foreground)?.let { logo ->
            // The icon file has adaptive-icon padding; draw it bigger so the disc is ~52px
            val size = 88
            val left = (innerLeft - 18f).toInt()
            val top = (footerY - 58f).toInt()
            logo.setBounds(left, top, left + size, top + size)
            logo.draw(canvas)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = white
            textSize = 34f
            typeface = bold
        }
        canvas.drawText("Resonance", innerLeft + 76f, footerY, footerPaint)
        val timePaint = TextPaint(footerPaint).apply {
            color = 0xB3FFFFFF.toInt()
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(
            "${ClipExporter.clock(startMs)} – ${ClipExporter.clock(startMs + lengthMs)}",
            cardRight - pad, footerY, timePaint,
        )
        return bitmap
    }

    private fun drawCover(canvas: Canvas, rect: RectF, radius: Float) {
        val image = cover
        if (image != null && !image.isRecycled) {
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) })
            canvas.drawBitmap(image, null, rect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            canvas.restore()
        } else {
            canvas.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF })
        }
    }

    companion object {
        /** The cover color kept in its hue but deep enough for white text (like the lyrics screen). */
        fun cardColorOf(color: Int): Int {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(color, hsl)
            if (hsl[1] > 0.12f) hsl[1] = hsl[1].coerceIn(0.35f, 0.85f)
            hsl[2] = hsl[2].coerceIn(0.26f, 0.40f)
            return ColorUtils.HSLToColor(hsl)
        }
    }
}
