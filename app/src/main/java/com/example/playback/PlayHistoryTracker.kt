package com.example.playback

import android.os.SystemClock

class PlayHistoryTracker(
    private val thresholdMs: Long = DEFAULT_THRESHOLD_MS,
    private val elapsedRealtimeMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val onRecordPlay: (songId: String) -> Unit,
) {
    private var currentSongId: String? = null
    private var accumulatedListeningMs: Long = 0L
    private var playingStartedAtRealtimeMs: Long? = null
    private var hasRecordedCurrentPlay: Boolean = false

    fun onTrackChanged(songId: String?, isPlaying: Boolean) {
        flushElapsed()
        currentSongId = songId?.takeIf { it.isNotBlank() }
        accumulatedListeningMs = 0L
        hasRecordedCurrentPlay = false
        playingStartedAtRealtimeMs = if (isPlaying && currentSongId != null) {
            elapsedRealtimeMs()
        } else {
            null
        }
    }

    fun onIsPlayingChanged(isPlaying: Boolean, songId: String?) {
        val normalizedId = songId?.takeIf { it.isNotBlank() }
        if (normalizedId != currentSongId) {
            onTrackChanged(normalizedId, isPlaying)
            return
        }
        if (isPlaying) {
            if (currentSongId != null && !hasRecordedCurrentPlay && playingStartedAtRealtimeMs == null) {
                playingStartedAtRealtimeMs = elapsedRealtimeMs()
            }
        } else {
            flushElapsed()
            playingStartedAtRealtimeMs = null
        }
    }

    fun tick() {
        flushElapsed()
    }

    fun reset() {
        currentSongId = null
        accumulatedListeningMs = 0L
        playingStartedAtRealtimeMs = null
        hasRecordedCurrentPlay = false
    }

    private fun flushElapsed() {
        val activeSongId = currentSongId ?: return
        if (hasRecordedCurrentPlay) return
        val startedAt = playingStartedAtRealtimeMs ?: return
        val now = elapsedRealtimeMs()
        val delta = (now - startedAt).coerceAtLeast(0L)
        accumulatedListeningMs += delta
        playingStartedAtRealtimeMs = now

        if (accumulatedListeningMs >= thresholdMs) {
            hasRecordedCurrentPlay = true
            playingStartedAtRealtimeMs = null
            onRecordPlay(activeSongId)
        }
    }

    companion object {
        const val DEFAULT_THRESHOLD_MS = 30_000L
    }
}
