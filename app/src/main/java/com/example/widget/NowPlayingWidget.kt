package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.KeyEvent
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver
import com.example.MainActivity
import com.example.R
import com.example.data.local.FavoriteEntity
import com.example.data.local.ResonanceDatabase
import com.example.data.model.LrcParser
import com.example.data.model.LyricLine
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Compact 4x1 home-screen widget: current song with previous, play/pause and next buttons. */
class NowPlayingWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.renderCompact(context, appWidgetManager, appWidgetIds)
    }
}

/** 3x3 Square album-cover home-screen widget. */
class SquarePlayerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.renderSquare(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        WidgetUpdater.handleWidgetBroadcast(this, context, intent)
    }
}

/** 3x2 Wide album-cover home-screen widget. */
class WidePlayerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.renderWide(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        WidgetUpdater.handleWidgetBroadcast(this, context, intent)
    }
}

/** Live Synced Lyrics home-screen widget with atmospheric album backdrop and playback controls. */
class LyricsWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.renderLyrics(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        WidgetUpdater.handleWidgetBroadcast(this, context, intent)
    }
}

@Serializable
private data class CachedSyncedLine(val t: Long, val s: String)

@Serializable
private data class CachedWidgetLyrics(
    val songId: String = "",
    val synced: List<CachedSyncedLine> = emptyList(),
    val plain: List<String> = emptyList(),
)

data class WidgetLyricsDisplay(
    val previousLine: String?,
    val currentLine: String,
    val nextLine: String?,
    val highlightCurrentInAccent: Boolean,
)

object WidgetUpdater {
    const val ACTION_TOGGLE_FAVORITE = "com.example.widget.ACTION_TOGGLE_FAVORITE"
    const val EXTRA_OPEN_NOW_PLAYING = "com.example.widget.EXTRA_OPEN_NOW_PLAYING"
    const val EXTRA_OPEN_LYRICS = "com.example.widget.EXTRA_OPEN_LYRICS"

    private const val PREFS = "now_playing_widget"
    private const val KEY_SONG_ID = "song_id"
    private const val KEY_TITLE = "title"
    private const val KEY_ARTIST = "artist"
    private const val KEY_ARTWORK_URI = "artwork_uri"
    private const val KEY_SONG_URI = "song_uri"
    private const val KEY_PLAYING = "playing"
    private const val KEY_FAVORITE = "favorite"
    private const val KEY_POSITION_MS = "position_ms"
    private const val KEY_DURATION_MS = "duration_ms"
    private const val KEY_LYRICS_JSON = "lyrics_json"

    private const val SQUARE_ART_PX = 256
    private const val SQUARE_CORNER_PX = 24f
    private const val WIDE_ART_W_PX = 320
    private const val WIDE_ART_H_PX = 214
    private const val WIDE_CORNER_PX = 22f
    private const val BACKDROP_BLUR_W_PX = 160
    private const val BACKDROP_BLUR_H_PX = 96
    private const val AVATAR_OUTPUT_PX = 72

    private val json = Json { ignoreUnknownKeys = true }
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cachedArtworkKey: String? = null

    @Volatile
    private var loadingArtworkKey: String? = null

    @Volatile
    private var cachedSquareBitmap: Bitmap? = null

    @Volatile
    private var cachedWideBitmap: Bitmap? = null

    @Volatile
    private var cachedBlurredBackdrop: Bitmap? = null

    @Volatile
    private var cachedCircleBitmap: Bitmap? = null

    @Volatile
    private var cachedLyricsPayload: CachedWidgetLyrics? = null

    internal fun handleWidgetBroadcast(receiver: AppWidgetProvider, context: Context, intent: Intent) {
        if (intent.action != ACTION_TOGGLE_FAVORITE) return
        val songId = currentSongId(context)?.takeIf { it.isNotBlank() } ?: return
        val pendingResult = receiver.goAsync()
        ioScope.launch {
            try {
                val dao = ResonanceDatabase.getInstance(context).musicDao()
                val nowFavorite = if (dao.isFavorite(songId)) {
                    dao.deleteFavorite(songId)
                    false
                } else {
                    dao.insertFavorite(FavoriteEntity(songId = songId))
                    true
                }
                updateFavorite(context, songId, nowFavorite)
            } finally {
                pendingResult.finish()
            }
        }
    }

    fun currentSongId(context: Context): String? {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SONG_ID, null)
    }

    fun currentLyricsSongId(context: Context): String? {
        return loadCachedLyrics(context)?.songId?.takeIf { it.isNotBlank() }
    }

    fun hasLyricsWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return manager.getAppWidgetIds(ComponentName(context, LyricsWidgetProvider::class.java)).isNotEmpty()
    }

    /** Saves the latest playback info and redraws every placed widget. */
    fun update(
        context: Context,
        title: String?,
        artist: String?,
        isPlaying: Boolean,
        songId: String? = null,
        artworkUri: String? = null,
        songUri: String? = null,
        positionMs: Long = 0L,
        durationMs: Long = 0L,
        isFavorite: Boolean? = null,
    ) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prevSongId = prefs.getString(KEY_SONG_ID, null)
        val resolvedFavorite = isFavorite ?: if (songId != null && songId == prevSongId) {
            prefs.getBoolean(KEY_FAVORITE, false)
        } else {
            false
        }
        val editor = prefs.edit()
            .putString(KEY_SONG_ID, songId)
            .putString(KEY_TITLE, title)
            .putString(KEY_ARTIST, artist)
            .putString(KEY_ARTWORK_URI, artworkUri)
            .putString(KEY_SONG_URI, songUri)
            .putBoolean(KEY_PLAYING, isPlaying)
            .putBoolean(KEY_FAVORITE, resolvedFavorite)
            .putLong(KEY_POSITION_MS, positionMs.coerceAtLeast(0L))
            .putLong(KEY_DURATION_MS, durationMs.coerceAtLeast(0L))
        if (songId != prevSongId) {
            cachedLyricsPayload = null
            editor.remove(KEY_LYRICS_JSON)
        }
        editor.apply()

        renderAll(context)
    }

    /** Updates cached synced/plain lyrics for the active song and redraws Live Lyrics widgets. */
    fun updateLyrics(
        context: Context,
        songId: String?,
        syncedLines: List<LyricLine>,
        plainLines: List<String>,
    ) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val currentId = prefs.getString(KEY_SONG_ID, null)
        if (songId.isNullOrBlank() || (currentId != null && currentId != songId)) return

        val payload = CachedWidgetLyrics(
            songId = songId,
            synced = syncedLines.map { CachedSyncedLine(t = it.timestampMs, s = it.text) },
            plain = plainLines.filter { it.isNotBlank() },
        )
        cachedLyricsPayload = payload
        runCatching {
            prefs.edit().putString(KEY_LYRICS_JSON, json.encodeToString(payload)).apply()
        }

        val manager = AppWidgetManager.getInstance(context)
        val lyricsIds = manager.getAppWidgetIds(ComponentName(context, LyricsWidgetProvider::class.java))
        if (lyricsIds.isNotEmpty()) renderLyrics(context, manager, lyricsIds)
    }

    /** Lightweight progress/state update during playback ticks. */
    fun updateProgress(
        context: Context,
        positionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
    ) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val wasPlaying = prefs.getBoolean(KEY_PLAYING, false)
        prefs.edit()
            .putLong(KEY_POSITION_MS, positionMs.coerceAtLeast(0L))
            .putLong(KEY_DURATION_MS, durationMs.coerceAtLeast(0L))
            .putBoolean(KEY_PLAYING, isPlaying)
            .apply()

        val manager = AppWidgetManager.getInstance(context)
        if (wasPlaying != isPlaying) {
            val compactIds = manager.getAppWidgetIds(ComponentName(context, NowPlayingWidgetProvider::class.java))
            if (compactIds.isNotEmpty()) renderCompact(context, manager, compactIds)
        }
        val squareIds = manager.getAppWidgetIds(ComponentName(context, SquarePlayerWidgetProvider::class.java))
        val wideIds = manager.getAppWidgetIds(ComponentName(context, WidePlayerWidgetProvider::class.java))
        if (wasPlaying == isPlaying) {
            // Every second only the time and progress bar change: send just those, not the
            // whole widget with its cover bitmaps (that was costly each second)
            if (squareIds.isNotEmpty()) {
                partialProgress(
                    context, manager, squareIds, R.layout.widget_square_player,
                    R.id.widget_square_elapsed, R.id.widget_square_remaining, R.id.widget_square_progress,
                    positionMs, durationMs,
                )
            }
            if (wideIds.isNotEmpty()) {
                partialProgress(
                    context, manager, wideIds, R.layout.widget_wide_player,
                    R.id.widget_wide_elapsed, R.id.widget_wide_remaining, R.id.widget_wide_progress,
                    positionMs, durationMs,
                )
            }
        } else {
            if (squareIds.isNotEmpty()) renderSquare(context, manager, squareIds)
            if (wideIds.isNotEmpty()) renderWide(context, manager, wideIds)
        }
        val lyricsIds = manager.getAppWidgetIds(ComponentName(context, LyricsWidgetProvider::class.java))
        if (lyricsIds.isNotEmpty()) renderLyrics(context, manager, lyricsIds)
    }

    private fun partialProgress(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        layoutId: Int,
        elapsedId: Int,
        remainingId: Int,
        progressId: Int,
        positionMs: Long,
        durationMs: Long,
    ) {
        val clamped = if (durationMs > 0L) positionMs.coerceIn(0L, durationMs) else 0L
        val views = RemoteViews(context.packageName, layoutId).apply {
            setTextViewText(elapsedId, formatWidgetDuration(clamped))
            setTextViewText(remainingId, formatWidgetRemaining(clamped, durationMs))
            setProgressBar(progressId, 1000, calculateWidgetProgress(clamped, durationMs), false)
        }
        manager.partiallyUpdateAppWidget(ids, views)
    }

    /** Updates favorite heart status if the given song is currently shown on widgets. */
    fun updateFavorite(context: Context, songId: String?, isFavorite: Boolean) {
        if (songId.isNullOrBlank()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val currentId = prefs.getString(KEY_SONG_ID, null)
        if (currentId != songId) return
        prefs.edit().putBoolean(KEY_FAVORITE, isFavorite).apply()
        val manager = AppWidgetManager.getInstance(context)
        val squareIds = manager.getAppWidgetIds(ComponentName(context, SquarePlayerWidgetProvider::class.java))
        if (squareIds.isNotEmpty()) renderSquare(context, manager, squareIds)
        val wideIds = manager.getAppWidgetIds(ComponentName(context, WidePlayerWidgetProvider::class.java))
        if (wideIds.isNotEmpty()) renderWide(context, manager, wideIds)
        val lyricsIds = manager.getAppWidgetIds(ComponentName(context, LyricsWidgetProvider::class.java))
        if (lyricsIds.isNotEmpty()) renderLyrics(context, manager, lyricsIds)
    }

    fun renderAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val compactIds = manager.getAppWidgetIds(ComponentName(context, NowPlayingWidgetProvider::class.java))
        if (compactIds.isNotEmpty()) renderCompact(context, manager, compactIds)
        val squareIds = manager.getAppWidgetIds(ComponentName(context, SquarePlayerWidgetProvider::class.java))
        if (squareIds.isNotEmpty()) renderSquare(context, manager, squareIds)
        val wideIds = manager.getAppWidgetIds(ComponentName(context, WidePlayerWidgetProvider::class.java))
        if (wideIds.isNotEmpty()) renderWide(context, manager, wideIds)
        val lyricsIds = manager.getAppWidgetIds(ComponentName(context, LyricsWidgetProvider::class.java))
        if (lyricsIds.isNotEmpty()) renderLyrics(context, manager, lyricsIds)
    }

    fun renderCompact(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val title = prefs.getString(KEY_TITLE, null)
        val artist = prefs.getString(KEY_ARTIST, null)
        val isPlaying = prefs.getBoolean(KEY_PLAYING, false)

        val views = RemoteViews(context.packageName, R.layout.widget_now_playing).apply {
            setTextViewText(
                R.id.widget_title,
                title ?: context.getString(R.string.widget_nothing_playing),
            )
            setTextViewText(
                R.id.widget_artist,
                artist ?: context.getString(R.string.widget_tap_to_open),
            )
            setImageViewResource(
                R.id.widget_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            )
            setOnClickPendingIntent(R.id.widget_root, openAppIntent(context, requestCode = 0))
            setOnClickPendingIntent(
                R.id.widget_play_pause,
                mediaButtonIntent(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 1),
            )
            setOnClickPendingIntent(
                R.id.widget_next,
                mediaButtonIntent(context, KeyEvent.KEYCODE_MEDIA_NEXT, 2),
            )
            setOnClickPendingIntent(
                R.id.widget_previous,
                mediaButtonIntent(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS, 3),
            )
        }
        manager.updateAppWidget(ids, views)
    }

    fun renderSquare(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val songId = prefs.getString(KEY_SONG_ID, null)
        val title = prefs.getString(KEY_TITLE, null)
        val artist = prefs.getString(KEY_ARTIST, null)
        val artworkUri = prefs.getString(KEY_ARTWORK_URI, null)
        val songUri = prefs.getString(KEY_SONG_URI, null)
        val isPlaying = prefs.getBoolean(KEY_PLAYING, false)
        val isFavorite = prefs.getBoolean(KEY_FAVORITE, false)
        val positionMs = prefs.getLong(KEY_POSITION_MS, 0L)
        val durationMs = prefs.getLong(KEY_DURATION_MS, 0L)

        ensureArtworkLoaded(context, artworkUri, songUri)
        val artKey = buildArtworkCacheKey(artworkUri, songUri)
        val squareBitmap = if (artKey != null && artKey == cachedArtworkKey) cachedSquareBitmap else null
        val circleBitmap = if (artKey != null && artKey == cachedArtworkKey) cachedCircleBitmap else null

        val clampedPos = if (durationMs > 0L) positionMs.coerceIn(0L, durationMs) else 0L
        val elapsedText = formatWidgetDuration(clampedPos)
        val remainingText = formatWidgetRemaining(clampedPos, durationMs)
        val progress = calculateWidgetProgress(clampedPos, durationMs)
        val openIntent = openAppIntent(context, requestCode = 10, openNowPlaying = !songId.isNullOrBlank())

        val views = RemoteViews(context.packageName, R.layout.widget_square_player).apply {
            setTextViewText(R.id.widget_square_title, title ?: context.getString(R.string.widget_nothing_playing))
            setTextViewText(R.id.widget_square_artist, artist ?: context.getString(R.string.widget_tap_to_open))
            setTextViewText(R.id.widget_square_elapsed, elapsedText)
            setTextViewText(R.id.widget_square_remaining, remainingText)
            setProgressBar(R.id.widget_square_progress, 1000, progress, false)

            if (squareBitmap != null) {
                setImageViewBitmap(R.id.widget_square_artwork, squareBitmap)
            } else {
                setImageViewResource(R.id.widget_square_artwork, R.drawable.widget_square_artwork_placeholder)
            }
            if (circleBitmap != null) {
                setImageViewBitmap(R.id.widget_square_avatar, circleBitmap)
            } else {
                setImageViewResource(R.id.widget_square_avatar, R.drawable.ic_launcher_lime_foreground)
            }

            setImageViewResource(
                R.id.widget_square_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            )
            setImageViewResource(
                R.id.widget_square_favorite,
                if (isFavorite) R.drawable.ic_widget_favorite_filled else R.drawable.ic_widget_favorite_outline,
            )

            setOnClickPendingIntent(R.id.widget_square_root, openIntent)
            setOnClickPendingIntent(R.id.widget_square_header_pill, openIntent)
            setOnClickPendingIntent(
                R.id.widget_square_play_pause,
                mediaButtonIntent(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 11),
            )
            setOnClickPendingIntent(
                R.id.widget_square_next,
                mediaButtonIntent(context, KeyEvent.KEYCODE_MEDIA_NEXT, 12),
            )
            setOnClickPendingIntent(
                R.id.widget_square_previous,
                mediaButtonIntent(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS, 13),
            )
            setOnClickPendingIntent(
                R.id.widget_square_favorite,
                toggleFavoriteIntent(context, songId, requestCode = 14),
            )
            setOnClickPendingIntent(
                R.id.widget_square_share,
                shareSongIntent(context, title, artist, songUri, requestCode = 15),
            )
        }
        manager.updateAppWidget(ids, views)
    }

    fun renderWide(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val songId = prefs.getString(KEY_SONG_ID, null)
        val title = prefs.getString(KEY_TITLE, null)
        val artist = prefs.getString(KEY_ARTIST, null)
        val artworkUri = prefs.getString(KEY_ARTWORK_URI, null)
        val songUri = prefs.getString(KEY_SONG_URI, null)
        val isPlaying = prefs.getBoolean(KEY_PLAYING, false)
        val isFavorite = prefs.getBoolean(KEY_FAVORITE, false)
        val positionMs = prefs.getLong(KEY_POSITION_MS, 0L)
        val durationMs = prefs.getLong(KEY_DURATION_MS, 0L)

        ensureArtworkLoaded(context, artworkUri, songUri)
        val artKey = buildArtworkCacheKey(artworkUri, songUri)
        val wideBitmap = if (artKey != null && artKey == cachedArtworkKey) cachedWideBitmap else null
        val circleBitmap = if (artKey != null && artKey == cachedArtworkKey) cachedCircleBitmap else null

        val clampedPos = if (durationMs > 0L) positionMs.coerceIn(0L, durationMs) else 0L
        val elapsedText = formatWidgetDuration(clampedPos)
        val remainingText = formatWidgetRemaining(clampedPos, durationMs)
        val progress = calculateWidgetProgress(clampedPos, durationMs)
        val openIntent = openAppIntent(context, requestCode = 20, openNowPlaying = !songId.isNullOrBlank())

        val views = RemoteViews(context.packageName, R.layout.widget_wide_player).apply {
            setTextViewText(R.id.widget_wide_title, title ?: context.getString(R.string.widget_nothing_playing))
            setTextViewText(R.id.widget_wide_artist, artist ?: context.getString(R.string.widget_tap_to_open))
            setTextViewText(R.id.widget_wide_elapsed, elapsedText)
            setTextViewText(R.id.widget_wide_remaining, remainingText)
            setProgressBar(R.id.widget_wide_progress, 1000, progress, false)

            if (wideBitmap != null) {
                setImageViewBitmap(R.id.widget_wide_artwork, wideBitmap)
            } else {
                setImageViewResource(R.id.widget_wide_artwork, R.drawable.widget_wide_artwork_placeholder)
            }
            if (circleBitmap != null) {
                setImageViewBitmap(R.id.widget_wide_avatar, circleBitmap)
            } else {
                setImageViewResource(R.id.widget_wide_avatar, R.drawable.ic_launcher_lime_foreground)
            }

            setImageViewResource(
                R.id.widget_wide_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            )
            setImageViewResource(
                R.id.widget_wide_favorite,
                if (isFavorite) R.drawable.ic_widget_favorite_filled else R.drawable.ic_widget_favorite_outline,
            )

            setOnClickPendingIntent(R.id.widget_wide_root, openIntent)
            setOnClickPendingIntent(R.id.widget_wide_header_pill, openIntent)
            setOnClickPendingIntent(
                R.id.widget_wide_play_pause,
                mediaButtonIntent(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 21),
            )
            setOnClickPendingIntent(
                R.id.widget_wide_next,
                mediaButtonIntent(context, KeyEvent.KEYCODE_MEDIA_NEXT, 22),
            )
            setOnClickPendingIntent(
                R.id.widget_wide_previous,
                mediaButtonIntent(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS, 23),
            )
            setOnClickPendingIntent(
                R.id.widget_wide_favorite,
                toggleFavoriteIntent(context, songId, requestCode = 24),
            )
            setOnClickPendingIntent(
                R.id.widget_wide_share,
                shareSongIntent(context, title, artist, songUri, requestCode = 25),
            )
        }
        manager.updateAppWidget(ids, views)
    }

    fun renderLyrics(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val songId = prefs.getString(KEY_SONG_ID, null)
        val title = prefs.getString(KEY_TITLE, null)
        val artist = prefs.getString(KEY_ARTIST, null)
        val artworkUri = prefs.getString(KEY_ARTWORK_URI, null)
        val songUri = prefs.getString(KEY_SONG_URI, null)
        val isPlaying = prefs.getBoolean(KEY_PLAYING, false)
        val isFavorite = prefs.getBoolean(KEY_FAVORITE, false)
        val positionMs = prefs.getLong(KEY_POSITION_MS, 0L)
        val durationMs = prefs.getLong(KEY_DURATION_MS, 0L)

        ensureArtworkLoaded(context, artworkUri, songUri)
        val artKey = buildArtworkCacheKey(artworkUri, songUri)
        val backdropBitmap = if (artKey != null && artKey == cachedArtworkKey) cachedBlurredBackdrop else null
        val circleBitmap = if (artKey != null && artKey == cachedArtworkKey) cachedCircleBitmap else null

        val cached = loadCachedLyrics(context)?.takeIf { it.songId == songId }
        val synced = cached?.synced.orEmpty().map { LyricLine(timestampMs = it.t, text = it.s) }
        val plain = cached?.plain.orEmpty()

        val display = resolveWidgetLyricsDisplay(
            syncedLines = synced,
            plainLines = plain,
            positionMs = positionMs,
            durationMs = durationMs,
            hasSong = !songId.isNullOrBlank() || !title.isNullOrBlank(),
            emptyText = context.getString(R.string.widget_lyrics_empty),
            tapHintText = context.getString(R.string.widget_lyrics_tap_hint),
            nothingPlayingText = context.getString(R.string.widget_nothing_playing),
            tapToOpenText = context.getString(R.string.widget_tap_to_open),
        )

        val clampedPos = if (durationMs > 0L) positionMs.coerceIn(0L, durationMs) else 0L
        val progress = calculateWidgetProgress(clampedPos, durationMs)
        val hasSong = !songId.isNullOrBlank()
        val openLyricsIntent = openAppIntent(
            context,
            requestCode = 30,
            openNowPlaying = hasSong,
            openLyrics = hasSong,
        )

        val views = RemoteViews(context.packageName, R.layout.widget_lyrics_player).apply {
            setTextViewText(R.id.widget_lyrics_title, title ?: context.getString(R.string.widget_nothing_playing))
            setTextViewText(R.id.widget_lyrics_artist, artist ?: context.getString(R.string.widget_tap_to_open))
            setProgressBar(R.id.widget_lyrics_progress, 1000, progress, false)

            if (display.previousLine.isNullOrBlank()) {
                setViewVisibility(R.id.widget_lyrics_prev, View.GONE)
            } else {
                setViewVisibility(R.id.widget_lyrics_prev, View.VISIBLE)
                setTextViewText(R.id.widget_lyrics_prev, display.previousLine)
            }

            setTextViewText(R.id.widget_lyrics_current, display.currentLine)
            setTextColor(
                R.id.widget_lyrics_current,
                if (display.highlightCurrentInAccent) 0xFFC8E65A.toInt() else 0xFFF5F5F7.toInt(),
            )

            if (display.nextLine.isNullOrBlank()) {
                setViewVisibility(R.id.widget_lyrics_next_line, View.GONE)
            } else {
                setViewVisibility(R.id.widget_lyrics_next_line, View.VISIBLE)
                setTextViewText(R.id.widget_lyrics_next_line, display.nextLine)
            }

            if (backdropBitmap != null) {
                setImageViewBitmap(R.id.widget_lyrics_backdrop, backdropBitmap)
            } else {
                setImageViewResource(R.id.widget_lyrics_backdrop, R.drawable.widget_wide_artwork_placeholder)
            }
            if (circleBitmap != null) {
                setImageViewBitmap(R.id.widget_lyrics_avatar, circleBitmap)
            } else {
                setImageViewResource(R.id.widget_lyrics_avatar, R.drawable.ic_launcher_lime_foreground)
            }

            setImageViewResource(
                R.id.widget_lyrics_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            )
            setImageViewResource(
                R.id.widget_lyrics_favorite,
                if (isFavorite) R.drawable.ic_widget_favorite_filled else R.drawable.ic_widget_favorite_outline,
            )

            setOnClickPendingIntent(R.id.widget_lyrics_root, openLyricsIntent)
            setOnClickPendingIntent(R.id.widget_lyrics_header_pill, openLyricsIntent)
            setOnClickPendingIntent(R.id.widget_lyrics_body, openLyricsIntent)
            setOnClickPendingIntent(
                R.id.widget_lyrics_play_pause,
                mediaButtonIntent(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 31),
            )
            setOnClickPendingIntent(
                R.id.widget_lyrics_next,
                mediaButtonIntent(context, KeyEvent.KEYCODE_MEDIA_NEXT, 32),
            )
            setOnClickPendingIntent(
                R.id.widget_lyrics_previous,
                mediaButtonIntent(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS, 33),
            )
            setOnClickPendingIntent(
                R.id.widget_lyrics_favorite,
                toggleFavoriteIntent(context, songId, requestCode = 34),
            )
        }
        manager.updateAppWidget(ids, views)
    }

    internal fun resolveWidgetLyricsDisplay(
        syncedLines: List<LyricLine>,
        plainLines: List<String>,
        positionMs: Long,
        durationMs: Long,
        hasSong: Boolean,
        emptyText: String,
        tapHintText: String,
        nothingPlayingText: String,
        tapToOpenText: String,
    ): WidgetLyricsDisplay {
        if (!hasSong) {
            return WidgetLyricsDisplay(
                previousLine = null,
                currentLine = nothingPlayingText,
                nextLine = tapToOpenText,
                highlightCurrentInAccent = false,
            )
        }

        if (syncedLines.isNotEmpty()) {
            val activeIdx = LrcParser.findActiveLineIndex(syncedLines, positionMs)
            return if (activeIdx < 0) {
                WidgetLyricsDisplay(
                    previousLine = null,
                    currentLine = "• • •",
                    nextLine = syncedLines.firstOrNull()?.text?.takeIf { it.isNotBlank() },
                    highlightCurrentInAccent = true,
                )
            } else {
                val prev = syncedLines.getOrNull(activeIdx - 1)?.text?.takeIf { it.isNotBlank() }
                val curr = syncedLines[activeIdx].text.ifBlank { "♪" }
                val next = syncedLines.getOrNull(activeIdx + 1)?.text?.takeIf { it.isNotBlank() }
                WidgetLyricsDisplay(
                    previousLine = prev,
                    currentLine = curr,
                    nextLine = next,
                    highlightCurrentInAccent = true,
                )
            }
        }

        val cleanPlain = plainLines.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanPlain.isNotEmpty()) {
            val activeIdx = if (durationMs > 0L && cleanPlain.size > 1) {
                val ratio = (positionMs.coerceIn(0L, durationMs).toFloat() / durationMs.toFloat())
                (ratio * cleanPlain.size).toInt().coerceIn(0, cleanPlain.lastIndex)
            } else {
                0
            }
            return WidgetLyricsDisplay(
                previousLine = cleanPlain.getOrNull(activeIdx - 1),
                currentLine = cleanPlain[activeIdx],
                nextLine = cleanPlain.getOrNull(activeIdx + 1),
                highlightCurrentInAccent = true,
            )
        }

        return WidgetLyricsDisplay(
            previousLine = null,
            currentLine = emptyText,
            nextLine = tapHintText,
            highlightCurrentInAccent = false,
        )
    }

    internal fun formatWidgetDuration(durationMs: Long): String {
        val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    internal fun formatWidgetRemaining(positionMs: Long, durationMs: Long): String {
        val safeDuration = durationMs.coerceAtLeast(0L)
        val remaining = (safeDuration - positionMs.coerceIn(0L, safeDuration)).coerceAtLeast(0L)
        return "-${formatWidgetDuration(remaining)}"
    }

    internal fun calculateWidgetProgress(positionMs: Long, durationMs: Long): Int {
        if (durationMs <= 0L) return 0
        val clamped = positionMs.coerceIn(0L, durationMs)
        return ((clamped * 1000L) / durationMs).toInt().coerceIn(0, 1000)
    }

    private fun loadCachedLyrics(context: Context): CachedWidgetLyrics? {
        cachedLyricsPayload?.let { return it }
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LYRICS_JSON, null)
            ?.takeIf { it.isNotBlank() }
            ?: return null
        return runCatching { json.decodeFromString<CachedWidgetLyrics>(raw) }.getOrNull()?.also {
            cachedLyricsPayload = it
        }
    }

    private fun ensureArtworkLoaded(context: Context, artworkUri: String?, songUri: String?) {
        val artKey = buildArtworkCacheKey(artworkUri, songUri)
        if (artKey != null && artKey != cachedArtworkKey && artKey != loadingArtworkKey) {
            triggerArtworkDecode(context.applicationContext, artKey, artworkUri, songUri)
        } else if (artKey == null && cachedArtworkKey != null) {
            cachedArtworkKey = null
            cachedSquareBitmap = null
            cachedWideBitmap = null
            cachedBlurredBackdrop = null
            cachedCircleBitmap = null
        }
    }

    private fun buildArtworkCacheKey(artworkUri: String?, songUri: String?): String? {
        val primary = artworkUri?.takeIf { it.isNotBlank() }
        val secondary = songUri?.takeIf { it.isNotBlank() }
        return if (primary == null && secondary == null) null else "${primary.orEmpty()}|${secondary.orEmpty()}"
    }

    private fun triggerArtworkDecode(
        appContext: Context,
        artKey: String,
        artworkUri: String?,
        songUri: String?,
    ) {
        loadingArtworkKey = artKey
        ioScope.launch {
            try {
                val decoded = loadArtworkBitmap(appContext, artworkUri, songUri)
                if (decoded != null) {
                    cachedSquareBitmap = createRoundedBitmap(
                        decoded,
                        SQUARE_ART_PX,
                        SQUARE_ART_PX,
                        SQUARE_CORNER_PX,
                    )
                    cachedWideBitmap = createRoundedBitmap(
                        decoded,
                        WIDE_ART_W_PX,
                        WIDE_ART_H_PX,
                        WIDE_CORNER_PX,
                    )
                    cachedBlurredBackdrop = createBlurredBackdropBitmap(
                        decoded,
                        BACKDROP_BLUR_W_PX,
                        BACKDROP_BLUR_H_PX,
                        WIDE_CORNER_PX,
                    )
                    cachedCircleBitmap = createRoundedBitmap(
                        decoded,
                        AVATAR_OUTPUT_PX,
                        AVATAR_OUTPUT_PX,
                        AVATAR_OUTPUT_PX / 2f,
                    )
                    if (!decoded.isRecycled) {
                        decoded.recycle()
                    }
                } else {
                    cachedSquareBitmap = null
                    cachedWideBitmap = null
                    cachedBlurredBackdrop = null
                    cachedCircleBitmap = null
                }
                cachedArtworkKey = artKey
                renderAll(appContext)
            } finally {
                if (loadingArtworkKey == artKey) {
                    loadingArtworkKey = null
                }
            }
        }
    }

    private fun loadArtworkBitmap(
        context: Context,
        artworkUriString: String?,
        songUriString: String?,
    ): Bitmap? {
        if (!artworkUriString.isNullOrBlank()) {
            val uri = Uri.parse(artworkUriString)
            val scheme = uri.scheme?.lowercase()
            if (scheme == ContentResolver.SCHEME_CONTENT ||
                scheme == ContentResolver.SCHEME_FILE ||
                scheme == ContentResolver.SCHEME_ANDROID_RESOURCE
            ) {
                decodeSampledFromUri(context, uri, WIDE_ART_W_PX)?.let { return it }
            }
        }
        if (!songUriString.isNullOrBlank()) {
            val songUri = Uri.parse(songUriString)
            if (songUri.scheme?.lowercase() != ContentResolver.SCHEME_ANDROID_RESOURCE) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, songUri)
                    val embedded = retriever.embeddedPicture
                    if (embedded != null && embedded.isNotEmpty()) {
                        return decodeSampledFromBytes(embedded, WIDE_ART_W_PX)
                    }
                } catch (_: Throwable) {
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }
        return null
    }

    private fun decodeSampledFromUri(context: Context, uri: Uri, targetPx: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, targetPx, targetPx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        }.getOrNull()
    }

    private fun decodeSampledFromBytes(data: ByteArray, targetPx: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, targetPx, targetPx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(data, 0, data.size, opts)
        }.getOrNull()
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun createRoundedBitmap(
        source: Bitmap,
        targetW: Int,
        targetH: Int,
        radiusPx: Float,
    ): Bitmap {
        val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val scale = maxOf(
            targetW.toFloat() / source.width.coerceAtLeast(1),
            targetH.toFloat() / source.height.coerceAtLeast(1),
        )
        val dx = (targetW - source.width * scale) / 2f
        val dy = (targetH - source.height * scale) / 2f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        shader.setLocalMatrix(matrix)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = shader
            isFilterBitmap = true
        }
        canvas.drawRoundRect(RectF(0f, 0f, targetW.toFloat(), targetH.toFloat()), radiusPx, radiusPx, paint)
        return output
    }

    private fun createBlurredBackdropBitmap(
        source: Bitmap,
        targetW: Int,
        targetH: Int,
        radiusPx: Float,
    ): Bitmap {
        val tiny = Bitmap.createScaledBitmap(source, 20, 12, true)
        return try {
            createRoundedBitmap(tiny, targetW, targetH, radiusPx)
        } finally {
            if (tiny != source && !tiny.isRecycled) tiny.recycle()
        }
    }

    private fun openAppIntent(
        context: Context,
        requestCode: Int,
        openNowPlaying: Boolean = false,
        openLyrics: Boolean = false,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_NOW_PLAYING, openNowPlaying)
            putExtra(EXTRA_OPEN_LYRICS, openLyrics)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun toggleFavoriteIntent(context: Context, songId: String?, requestCode: Int): PendingIntent {
        if (songId.isNullOrBlank()) {
            return openAppIntent(context, requestCode = requestCode)
        }
        val intent = Intent(context, SquarePlayerWidgetProvider::class.java).apply {
            action = ACTION_TOGGLE_FAVORITE
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun shareSongIntent(
        context: Context,
        title: String?,
        artist: String?,
        songUri: String?,
        requestCode: Int,
    ): PendingIntent {
        if (title.isNullOrBlank()) {
            return openAppIntent(context, requestCode = requestCode)
        }
        val parsedUri = songUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val isLocalShareableAudio = parsedUri != null &&
            parsedUri.scheme?.lowercase() != ContentResolver.SCHEME_ANDROID_RESOURCE
        val sendIntent = if (isLocalShareableAudio) {
            Intent(Intent.ACTION_SEND).apply {
                type = "audio/*"
                putExtra(Intent.EXTRA_STREAM, parsedUri)
                putExtra(Intent.EXTRA_TEXT, "$title — ${artist ?: "Resonance"}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Listening to $title by ${artist ?: "Resonance"}")
            }
        }
        val chooser = Intent.createChooser(sendIntent, context.getString(R.string.widget_share)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            chooser,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    @OptIn(UnstableApi::class)
    private fun mediaButtonIntent(context: Context, keyCode: Int, requestCode: Int): PendingIntent {
        val intent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
            component = ComponentName(context, MediaButtonReceiver::class.java)
            putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
