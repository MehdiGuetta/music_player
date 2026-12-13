package com.example.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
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

enum class StoryStyle(val label: String) {
    CLASSIC("Card"),
    CANVAS("Canvas"),
    VINYL("Vinyl"),
}

/**
 * Draws the frames of a shared clip's story (1080x1920 at [scale] 1) in one of three styles:
 *  - [StoryStyle.CLASSIC]: Spotify-style floating rounded card with header, lyrics window, and footer.
 *  - [StoryStyle.CANVAS]: Edge-to-edge full-bleed atmospheric gradient with centered art & floating lyrics.
 *  - [StoryStyle.VINYL]: Editorial vinyl-sleeve card with a grooved record peeking behind the cover art.
 *
 * Everything static is drawn once into [base]; each frame draws the animated lyrics and clip progress bar.
 */
internal class StoryPainter(
    context: Context,
    private val song: Song,
    seedColor: Int,
    private val cover: Bitmap?,
    private val lines: List<LyricLine>,
    startMs: Long,
    lengthMs: Long,
    private val scale: Float,
    private val storyStyle: StoryStyle = StoryStyle.CLASSIC,
    private val showLyrics: Boolean = true,
    plainLines: List<String> = emptyList(),
) {
    private val outWidth = (ClipExporter.CARD_WIDTH * scale).toInt().coerceAtLeast(1)
    private val outHeight = (ClipExporter.CARD_HEIGHT * scale).toInt().coerceAtLeast(1)

    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val cardColor = cardColorOf(seedColor)
    private val isLightCard = storyStyle != StoryStyle.CANVAS && ColorUtils.calculateLuminance(cardColor) > 0.45
    private val primaryInk = if (isLightCard) 0xFF141418.toInt() else white
    private val secondaryInk = if (isLightCard) 0xB3141418.toInt() else 0xCCFFFFFF.toInt()
    private val dimInk = if (isLightCard) 0x52141418 else 0x66FFFFFF
    private val trackColor = if (isLightCard) 0x24141418 else 0x2EFFFFFF

    private val extraBold = ClipExporter.font(context, R.font.jakarta_extrabold)
    private val semiBold = ClipExporter.font(context, R.font.jakarta_semibold)
    private val bold = ClipExporter.font(context, R.font.jakarta_bold)

    private val plainExcerpt = plainLines.map { it.trim() }.filter { it.isNotEmpty() }.take(4)
    private val hasSyncedLyrics = showLyrics && lines.isNotEmpty()
    private val hasPlainLyrics = showLyrics && lines.isEmpty() && plainExcerpt.isNotEmpty()
    private val hasAnyLyrics = hasSyncedLyrics || hasPlainLyrics

    private val cardLeft = 100f
    private val cardRight = ClipExporter.CARD_WIDTH - 100f
    private val pad = 60f
    private val innerLeft = if (storyStyle == StoryStyle.CANVAS) 96f else cardLeft + pad
    private val innerRight = if (storyStyle == StoryStyle.CANVAS) ClipExporter.CARD_WIDTH - 96f else cardRight - pad
    private val innerWidth = innerRight - innerLeft
    private val cardHeight = when {
        storyStyle == StoryStyle.VINYL -> if (hasAnyLyrics) 1140f else 1120f
        hasAnyLyrics -> 1060f
        else -> 1140f
    }
    private val cardTop = (ClipExporter.CARD_HEIGHT - cardHeight) / 2f - 20f
    private val card = RectF(cardLeft, cardTop, cardRight, cardTop + cardHeight)

    private val headerCover = 144f
    private val lyricsTop = when (storyStyle) {
        StoryStyle.CLASSIC -> cardTop + pad + headerCover + 48f
        StoryStyle.VINYL -> cardTop + pad + 320f + 136f
        StoryStyle.CANVAS -> 900f
    }
    private val lyricsBottom = when (storyStyle) {
        StoryStyle.CANVAS -> ClipExporter.CARD_HEIGHT - 270f
        else -> cardTop + cardHeight - 178f
    }
    private val progressBarY = when (storyStyle) {
        StoryStyle.CANVAS -> ClipExporter.CARD_HEIGHT - 216f
        else -> cardTop + cardHeight - 134f
    }
    private val restY = lyricsTop

    private val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = if (storyStyle == StoryStyle.CANVAS) 64f else 60f
        typeface = extraBold
        setColor(primaryInk)
    }
    private val lyricGap = 32f
    private val layouts = HashMap<Int, StaticLayout>()

    private val base: Bitmap = drawBase(context, startMs, lengthMs)

    /**
     * Renders the story frame with [activeIndex] highlighted, [progress] (0..1) into the transition
     * to that line, and [clipFraction] (0..1) along the clip's progress bar.
     */
    @Synchronized
    fun frame(activeIndex: Int, progress: Float = 1f, clipFraction: Float = 0f): Bitmap {
        if (base.isRecycled) {
            return Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        }
        val bitmap = base.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        if (hasSyncedLyrics) {
            drawLyrics(canvas, activeIndex, progress.coerceIn(0f, 1f))
        }
        drawProgressBar(canvas, clipFraction.coerceIn(0f, 1f))
        return bitmap
    }

    fun release() {
        if (!base.isRecycled) base.recycle()
    }

    // ---------- Lyrics & Progress ----------

    private fun layoutOf(index: Int): StaticLayout = layouts.getOrPut(index) {
        val text = lines[index].text.ifBlank { "♪" }
        val alignment = if (storyStyle == StoryStyle.CANVAS) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL
        StaticLayout.Builder
            .obtain(text, 0, text.length, lyricPaint, innerWidth.toInt())
            .setAlignment(alignment)
            .setLineSpacing(0f, 1.05f)
            .setMaxLines(3)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    private fun drawLyrics(canvas: Canvas, active: Int, progress: Float) {
        val eased = easeInOut(progress)
        val moving = progress < 1f && active >= 1
        val settledFirst = (active - 1).coerceAtLeast(0)
        val first = if (moving) (active - 2).coerceAtLeast(0) else settledFirst
        val shift = if (moving && active - 2 >= 0) (layoutOf(active - 2).height + lyricGap) * eased else 0f

        // Lyrics go in their own layer so the top and bottom can fade to transparent:
        // painting the fades in a solid color left visible bands on gradient backgrounds
        val layerLeft = innerLeft - 12f
        val layerRight = innerRight + 12f
        val layerTop = lyricsTop - 10f
        val saved = canvas.saveLayer(layerLeft, layerTop, layerRight, lyricsBottom, null)
        canvas.clipRect(layerLeft, layerTop, layerRight, lyricsBottom)
        var y = restY - shift
        var index = first
        while (index < lines.size && y < lyricsBottom) {
            val layout = layoutOf(index)
            val weight = when {
                index == active -> if (moving) eased else 1f
                index == active - 1 && moving -> 1f - eased
                else -> 0f
            }
            lyricPaint.color = ColorUtils.blendARGB(dimInk, primaryInk, weight)
            canvas.save()
            canvas.translate(innerLeft, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + lyricGap
            index++
        }
        eraseEdges(canvas, layerLeft, layerRight, layerTop, lyricsTop + 44f, lyricsBottom - 110f, lyricsBottom)
        canvas.restoreToCount(saved)
    }

    /** Fades the current layer to transparent between [fadeInTop]..[fadeInBottom] and [fadeOutTop]..[fadeOutBottom]. */
    private fun eraseEdges(
        canvas: Canvas,
        left: Float,
        right: Float,
        fadeInTop: Float,
        fadeInBottom: Float,
        fadeOutTop: Float,
        fadeOutBottom: Float,
    ) {
        val eraser = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }
        eraser.shader = LinearGradient(0f, fadeInTop, 0f, fadeInBottom, black, 0x00000000, Shader.TileMode.CLAMP)
        canvas.drawRect(left, fadeInTop, right, fadeInBottom, eraser)
        eraser.shader = LinearGradient(0f, fadeOutTop, 0f, fadeOutBottom, 0x00000000, black, Shader.TileMode.CLAMP)
        canvas.drawRect(left, fadeOutTop, right, fadeOutBottom, eraser)
    }

    private fun drawPlainLyricsStatic(canvas: Canvas) {
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = if (storyStyle == StoryStyle.CANVAS) 58f else 54f
            typeface = extraBold
            color = primaryInk
        }
        val alignment = if (storyStyle == StoryStyle.CANVAS) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL
        val saved = canvas.saveLayer(innerLeft - 12f, lyricsTop - 8f, innerRight + 12f, lyricsBottom, null)
        canvas.clipRect(innerLeft - 12f, lyricsTop - 8f, innerRight + 12f, lyricsBottom)
        var y = lyricsTop
        for (line in plainExcerpt) {
            if (y >= lyricsBottom) break
            val layout = StaticLayout.Builder
                .obtain(line, 0, line.length, textPaint, innerWidth.toInt())
                .setAlignment(alignment)
                .setLineSpacing(0f, 1.06f)
                .setMaxLines(3)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
            canvas.save()
            canvas.translate(innerLeft, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 24f
        }
        eraseEdges(canvas, innerLeft - 12f, innerRight + 12f, lyricsTop - 8f, lyricsTop - 8f, lyricsBottom - 110f, lyricsBottom)
        canvas.restoreToCount(saved)
    }

    private fun drawProgressBar(canvas: Canvas, fraction: Float) {
        val barHeight = 6f
        val radius = barHeight / 2f
        val barWidth = innerWidth
        canvas.drawRoundRect(
            innerLeft,
            progressBarY,
            innerLeft + barWidth,
            progressBarY + barHeight,
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackColor },
        )
        val fillWidth = (barWidth * fraction).coerceAtLeast(barHeight)
        canvas.drawRoundRect(
            innerLeft,
            progressBarY,
            innerLeft + fillWidth,
            progressBarY + barHeight,
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryInk },
        )
    }

    private fun easeInOut(t: Float): Float =
        if (t < 0.5f) 4f * t * t * t else 1f - Math.pow((-2.0 * t + 2.0), 3.0).toFloat() / 2f

    // ---------- Static base layers ----------

    private fun canvasMidColor(): Int = ColorUtils.blendARGB(cardColor, black, 0.52f)

    private fun drawBase(context: Context, startMs: Long, lengthMs: Long): Bitmap {
        val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        val w = ClipExporter.CARD_WIDTH.toFloat()
        val h = ClipExporter.CARD_HEIGHT.toFloat()

        // Atmospheric backdrop gradient
        val topBg = if (isLightCard) {
            ColorUtils.blendARGB(0xFF2B2825.toInt(), cardColor, 0.16f)
        } else {
            ColorUtils.blendARGB(cardColor, black, 0.36f)
        }
        val bottomBg = if (isLightCard) {
            0xFF121215.toInt()
        } else {
            ColorUtils.blendARGB(cardColor, black, 0.86f)
        }
        canvas.drawRect(
            0f,
            0f,
            w,
            h,
            Paint().apply {
                shader = LinearGradient(0f, 0f, 0f, h, topBg, bottomBg, Shader.TileMode.CLAMP)
            },
        )

        if (storyStyle == StoryStyle.CANVAS) {
            drawCanvasStyleBase(context, canvas, w, h, startMs, lengthMs)
            return bitmap
        }

        // Card container for CLASSIC & VINYL
        canvas.drawRoundRect(
            card,
            56f,
            56f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cardColor
                setShadowLayer(70f, 0f, 28f, 0x66000000)
            },
        )
        // Subtle top highlight sheen on the card
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(card, 56f, 56f, Path.Direction.CW) })
        val sheenTop = if (isLightCard) 0x33FFFFFF else 0x1FFFFFFF
        val sheenBottom = if (isLightCard) 0x00FFFFFF else 0x00FFFFFF
        canvas.drawRect(
            card.left,
            card.top,
            card.right,
            card.top + 360f,
            Paint().apply {
                shader = LinearGradient(
                    0f,
                    card.top,
                    0f,
                    card.top + 360f,
                    sheenTop,
                    sheenBottom,
                    Shader.TileMode.CLAMP,
                )
            },
        )
        canvas.restore()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryInk
            typeface = extraBold
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryInk
            typeface = semiBold
        }

        if (storyStyle == StoryStyle.VINYL) {
            drawVinylHeader(canvas, titlePaint, artistPaint)
        } else if (hasAnyLyrics) {
            val coverRect = RectF(innerLeft, cardTop + pad, innerLeft + headerCover, cardTop + pad + headerCover)
            drawCover(canvas, coverRect, 22f)
            val textLeft = coverRect.right + 32f
            val textWidth = innerRight - textLeft
            titlePaint.textSize = 48f
            artistPaint.textSize = 36f
            val title = TextUtils.ellipsize(song.title, titlePaint, textWidth, TextUtils.TruncateAt.END)
            val artist = TextUtils.ellipsize(song.artist, artistPaint, textWidth, TextUtils.TruncateAt.END)
            canvas.drawText(title, 0, title.length, textLeft, coverRect.top + 64f, titlePaint)
            canvas.drawText(artist, 0, artist.length, textLeft, coverRect.top + 116f, artistPaint)
        } else {
            // No lyrics: the cover is the hero — big, centered, with a soft glow of its color
            val coverSize = innerWidth.coerceAtMost(700f)
            val coverLeft = (w - coverSize) / 2f
            val coverTop = cardTop + pad + 20f
            val coverRect = RectF(coverLeft, coverTop, coverLeft + coverSize, coverTop + coverSize)
            drawGlow(canvas, coverRect.centerX(), coverRect.centerY(), coverSize * 0.78f)
            drawCover(canvas, coverRect, 32f)
            titlePaint.textSize = 56f
            titlePaint.textAlign = Paint.Align.CENTER
            artistPaint.textSize = 38f
            artistPaint.textAlign = Paint.Align.CENTER
            val title = TextUtils.ellipsize(song.title, titlePaint, innerWidth, TextUtils.TruncateAt.END)
            val artist = TextUtils.ellipsize(song.artist, artistPaint, innerWidth, TextUtils.TruncateAt.END)
            canvas.drawText(title, 0, title.length, w / 2f, coverRect.bottom + 92f, titlePaint)
            canvas.drawText(artist, 0, artist.length, w / 2f, coverRect.bottom + 146f, artistPaint)
        }

        if (hasPlainLyrics) {
            drawPlainLyricsStatic(canvas)
        }

        // Footer inside card
        val footerY = cardTop + cardHeight - pad - 4f
        drawFooter(context, canvas, innerLeft, innerRight, footerY, startMs, lengthMs)
        return bitmap
    }

    private fun drawVinylHeader(
        canvas: Canvas,
        titlePaint: TextPaint,
        artistPaint: TextPaint,
    ) {
        val sleeveSize = if (hasAnyLyrics) 290f else 500f
        val vinylRadius = sleeveSize * 0.48f
        val vinylCenterX = if (hasAnyLyrics) innerLeft + sleeveSize * 0.88f else 540f + sleeveSize * 0.24f
        val sleeveLeft = if (hasAnyLyrics) innerLeft else 540f - sleeveSize * 0.62f
        val sleeveTop = cardTop + pad
        val vinylCenterY = sleeveTop + sleeveSize / 2f

        // Vinyl disc peeking out behind the sleeve
        canvas.drawCircle(
            vinylCenterX,
            vinylCenterY,
            vinylRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF141418.toInt()
                setShadowLayer(26f, 0f, 10f, 0x55000000)
            },
        )
        val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = 0x26FFFFFF
        }
        canvas.drawCircle(vinylCenterX, vinylCenterY, vinylRadius * 0.86f, groovePaint)
        canvas.drawCircle(vinylCenterX, vinylCenterY, vinylRadius * 0.70f, groovePaint)
        canvas.drawCircle(vinylCenterX, vinylCenterY, vinylRadius * 0.54f, groovePaint)
        // Center record label tinted with card color + spindle hole
        canvas.drawCircle(
            vinylCenterX,
            vinylCenterY,
            vinylRadius * 0.34f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ColorUtils.blendARGB(cardColor, white, if (isLightCard) 0.1f else 0.25f)
            },
        )
        canvas.drawCircle(
            vinylCenterX,
            vinylCenterY,
            vinylRadius * 0.08f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF141418.toInt() },
        )

        val sleeveRect = RectF(sleeveLeft, sleeveTop, sleeveLeft + sleeveSize, sleeveTop + sleeveSize)
        drawCover(canvas, sleeveRect, 24f)

        val metaTop = sleeveRect.bottom + 54f
        titlePaint.textSize = if (hasAnyLyrics) 50f else 54f
        artistPaint.textSize = if (hasAnyLyrics) 36f else 40f
        val title = TextUtils.ellipsize(song.title, titlePaint, innerWidth, TextUtils.TruncateAt.END)
        val artist = TextUtils.ellipsize(song.artist, artistPaint, innerWidth, TextUtils.TruncateAt.END)
        canvas.drawText(title, 0, title.length, innerLeft, metaTop, titlePaint)
        canvas.drawText(artist, 0, artist.length, innerLeft, metaTop + 48f, artistPaint)
    }

    private fun drawCanvasStyleBase(
        context: Context,
        canvas: Canvas,
        w: Float,
        h: Float,
        startMs: Long,
        lengthMs: Long,
    ) {
        // Soft atmospheric aura behind artwork
        val auraRadius = w * 0.72f
        canvas.drawCircle(
            w / 2f,
            h * 0.30f,
            auraRadius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w / 2f,
                    h * 0.30f,
                    auraRadius,
                    intArrayOf(
                        ColorUtils.setAlphaComponent(cardColor, 140),
                        ColorUtils.setAlphaComponent(cardColor, 0),
                    ),
                    null,
                    Shader.TileMode.CLAMP,
                )
            },
        )

        val coverSize = if (hasAnyLyrics) 400f else 720f
        val coverTop = if (hasAnyLyrics) 240f else 360f
        val coverRect = RectF((w - coverSize) / 2f, coverTop, (w + coverSize) / 2f, coverTop + coverSize)
        drawCover(canvas, coverRect, 36f)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = white
            typeface = extraBold
            textSize = 56f
            textAlign = Paint.Align.CENTER
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            typeface = semiBold
            textSize = 38f
            textAlign = Paint.Align.CENTER
        }
        val title = TextUtils.ellipsize(song.title, titlePaint, innerWidth, TextUtils.TruncateAt.END)
        val artist = TextUtils.ellipsize(song.artist, artistPaint, innerWidth, TextUtils.TruncateAt.END)
        canvas.drawText(title, 0, title.length, w / 2f, coverRect.bottom + 82f, titlePaint)
        canvas.drawText(artist, 0, artist.length, w / 2f, coverRect.bottom + 136f, artistPaint)

        if (hasPlainLyrics) {
            drawPlainLyricsStatic(canvas)
        }

        drawFooter(context, canvas, innerLeft, innerRight, h - 138f, startMs, lengthMs)
    }

    private fun drawFooter(
        context: Context,
        canvas: Canvas,
        left: Float,
        right: Float,
        footerY: Float,
        startMs: Long,
        lengthMs: Long,
    ) {
        ContextCompat.getDrawable(context, R.drawable.ic_launcher_lime_foreground)?.let { logo ->
            val size = 84
            val iconLeft = (left - 16f).toInt()
            val iconTop = (footerY - 56f).toInt()
            logo.setBounds(iconLeft, iconTop, iconLeft + size, iconTop + size)
            logo.draw(canvas)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryInk
            textSize = 34f
            typeface = bold
        }
        canvas.drawText("Resonance", left + 74f, footerY, footerPaint)
        val timePaint = TextPaint(footerPaint).apply {
            color = secondaryInk
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(
            "${ClipExporter.clock(startMs)} – ${ClipExporter.clock(startMs + lengthMs)}",
            right,
            footerY,
            timePaint,
        )
    }

    /** A soft halo of the card color, lighter in the middle, behind a cover. */
    private fun drawGlow(canvas: Canvas, cx: Float, cy: Float, radius: Float) {
        val light = ColorUtils.blendARGB(cardColor, white, if (isLightCard) 0.0f else 0.22f)
        canvas.drawCircle(
            cx, cy, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, radius,
                    intArrayOf(ColorUtils.setAlphaComponent(light, 120), ColorUtils.setAlphaComponent(light, 0)),
                    null,
                    Shader.TileMode.CLAMP,
                )
            },
        )
    }

    private fun drawCover(canvas: Canvas, rect: RectF, radius: Float) {
        val image = cover
        canvas.drawRoundRect(
            rect,
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x33FFFFFF
                setShadowLayer(40f, 0f, 18f, 0x55000000)
            },
        )
        if (image != null && !image.isRecycled) {
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) })
            canvas.drawBitmap(image, null, rect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            canvas.restore()
        }
    }

    companion object {
        /**
         * Adapts a chosen theme color into a rich card background while preserving explicit
         * dark obsidian (#141418) or warm paper (#F3EFE7) user selections.
         */
        fun cardColorOf(color: Int): Int {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(color, hsl)
            if (hsl[1] <= 0.14f && hsl[2] > 0.72f) return color // Warm Cream / light editorial
            if (hsl[1] <= 0.14f && hsl[2] < 0.16f) return color // Obsidian / matte black
            if (hsl[1] > 0.12f) hsl[1] = hsl[1].coerceIn(0.35f, 0.85f)
            hsl[2] = hsl[2].coerceIn(0.24f, 0.42f)
            return ColorUtils.HSLToColor(hsl)
        }
    }
}
