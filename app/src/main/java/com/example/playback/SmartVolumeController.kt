package com.example.playback

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import java.io.InputStream
import kotlin.math.pow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Drives the player volume for two features:
 * - Fade between songs: fades the end of a track out and the next one in (single player, so this is
 *   a fade-out / fade-in rather than an overlapping crossfade).
 * - Volume normalization: applies the file's ReplayGain track gain (attenuation only, a player
 *   cannot go above 100% volume).
 */
class SmartVolumeController(
    private val context: Context,
    private val player: ExoPlayer,
    private val scope: CoroutineScope,
) {
    private val gainCache = mutableMapOf<String, Float>()
    private var currentGain = 1f
    private var fadeInCurrent = false
    private var tickerJob: Job? = null

    var fadeDurationMs: Long = 0L
        set(value) {
            field = value.coerceIn(0L, 12_000L)
            updateTicker()
            apply()
        }

    var normalizationEnabled: Boolean = false
        set(value) {
            field = value
            refreshGain()
        }

    fun onMediaItemTransition(reason: Int) {
        fadeInCurrent = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
            reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
        refreshGain()
    }

    fun onIsPlayingChanged() {
        updateTicker()
        apply()
    }

    fun release() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun updateTicker() {
        val needsTicker = fadeDurationMs > 0L && player.isPlaying
        if (needsTicker) {
            if (tickerJob?.isActive == true) return
            tickerJob = scope.launch {
                while (isActive) {
                    apply()
                    delay(TICK_MS)
                }
            }
        } else {
            tickerJob?.cancel()
            tickerJob = null
        }
    }

    private fun refreshGain() {
        val item = player.currentMediaItem
        if (item == null || !normalizationEnabled) {
            currentGain = 1f
            apply()
            return
        }
        val id = item.mediaId
        gainCache[id]?.let { cached ->
            currentGain = cached
            apply()
            return
        }
        currentGain = 1f
        apply()
        val uri: Uri = item.localConfiguration?.uri
            ?: id.removePrefix("ms_").toLongOrNull()?.let {
                ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, it)
            }
            ?: return
        scope.launch {
            val gainDb = withContext(Dispatchers.IO) { ReplayGainReader.readTrackGainDb(context, uri) }
            val factor = gainDb?.let { 10f.pow(it / 20f).coerceIn(0.05f, 1f) } ?: 1f
            gainCache[id] = factor
            if (player.currentMediaItem?.mediaId == id && normalizationEnabled) {
                currentGain = factor
                apply()
            }
        }
    }

    private var lastVolume = -1f

    private fun apply() {
        val target = (currentGain * fadeFactor()).coerceIn(0f, 1f)
        // Setting the same volume still notifies every listener; skip tiny or no changes
        if (kotlin.math.abs(target - lastVolume) < 0.005f) return
        lastVolume = target
        player.volume = target
    }

    private fun fadeFactor(): Float {
        val fadeMs = fadeDurationMs
        if (fadeMs <= 0L) return 1f
        val duration = player.duration
        if (duration == C.TIME_UNSET || duration < fadeMs * 3) return 1f
        val position = player.currentPosition.coerceAtLeast(0L)
        val fadeIn = if (fadeInCurrent) (position.toFloat() / fadeMs).coerceIn(0f, 1f) else 1f
        val fadeOut = if (player.hasNextMediaItem()) {
            ((duration - position).toFloat() / fadeMs).coerceIn(0f, 1f)
        } else {
            1f
        }
        return minOf(fadeIn, fadeOut)
    }

    private companion object {
        const val TICK_MS = 100L
    }
}

/** Finds a REPLAYGAIN_TRACK_GAIN value (ID3 TXXX, Vorbis/FLAC/Opus comments or MP4 freeform). */
object ReplayGainReader {
    private const val PROBE_BYTES = 512 * 1024
    private val GAIN_REGEX = Regex(
        """REPLAYGAIN_TRACK_GAIN[^0-9+\-]{0,24}([+\-]?\d{1,2}(?:[.,]\d+)?)\s*dB""",
        RegexOption.IGNORE_CASE,
    )

    fun readTrackGainDb(context: Context, uri: Uri): Float? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val text = String(readUpTo(stream, PROBE_BYTES), Charsets.ISO_8859_1).replace("\u0000", "")
            GAIN_REGEX.find(text)?.groupValues?.get(1)?.replace(',', '.')?.toFloatOrNull()
        }
    }.getOrNull()

    private fun readUpTo(stream: InputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArray(maxBytes)
        var total = 0
        while (total < maxBytes) {
            val read = stream.read(buffer, total, maxBytes - total)
            if (read <= 0) break
            total += read
        }
        return buffer.copyOf(total)
    }
}
