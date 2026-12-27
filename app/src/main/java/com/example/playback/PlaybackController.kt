package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.local.PlaybackPreferencesRepository
import com.example.data.model.RepeatModeOption
import com.example.data.model.Song
import java.util.UUID
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class QueueSongItem(
    val uid: String,
    val song: Song,
)

@Immutable
data class PlaybackPositionState(
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
)

@Immutable
data class PlaybackUiState(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val queueItems: List<QueueSongItem> = emptyList(),
    val currentQueueIndex: Int = -1,
    /** Queue positions that will play after the current song, in play order (follows shuffle). */
    val upNextIndices: List<Int> = emptyList(),
    val isPlaying: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    /** Song a "next" swipe/skip will play, following shuffle and repeat. */
    val nextSong: Song? = null,
    /** Song a "previous" swipe will play, following shuffle and repeat. */
    val previousSong: Song? = null,
    val sleepTimerRemainingMs: Long? = null,
    val sleepTimerSelectedMinutes: Int? = null,
    val isConnected: Boolean = false,
)

class PlaybackController(
    private val context: Context,
    private val preferencesRepository: PlaybackPreferencesRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private val _sleepTimerRemaining = MutableStateFlow<Long?>(null)
    /** Live countdown, updated every second; kept out of [uiState] so the app does not redraw each tick. */
    val sleepTimerRemaining: StateFlow<Long?> = _sleepTimerRemaining.asStateFlow()

    private val _positionState = MutableStateFlow(PlaybackPositionState())
    val positionState: StateFlow<PlaybackPositionState> = _positionState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private var librarySongsById: Map<String, Song> = emptyMap()
    private var hasAttemptedRestoration = false
    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lastPersistedTimeMs = 0L
    private var isAppInForeground = true
    private var isNowPlayingVisible = false

    private val playerListener = object : Player.Listener {
        // One sync per batch of player events (it used to run 2-3 times per change), and none for
        // events the UI does not show, such as volume changes (fade sets the volume 10x a second).
        override fun onEvents(player: Player, events: Player.Events) {
            val queueChanged = events.containsAny(
                Player.EVENT_TIMELINE_CHANGED,
                Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                Player.EVENT_REPEAT_MODE_CHANGED,
            )
            val relevant = queueChanged || events.containsAny(
                Player.EVENT_IS_PLAYING_CHANGED,
                Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_PLAYBACK_PARAMETERS_CHANGED,
                Player.EVENT_POSITION_DISCONTINUITY,
                Player.EVENT_MEDIA_METADATA_CHANGED,
            )
            if (relevant) syncFromPlayer(player, rebuildQueue = queueChanged)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                updatePositionTicker()
            } else {
                stopPositionTicker()
                persistPositionNow()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            persistSnapshotNow()
        }

        // Repeat, shuffle and speed changes are handled by onEvents above
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(
            context,
            ComponentName(context, ResonancePlaybackService::class.java),
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { controller ->
                    mediaController = controller
                    controller.addListener(playerListener)
                    _uiState.update { it.copy(isConnected = true) }
                    syncFromPlayer(controller)
                    tryRestoreLastPlayed()
                    updatePositionTicker()
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun updateLibrarySongs(songs: List<Song>) {
        librarySongsById = songs.associateBy { it.id }
        mediaController?.let { syncFromPlayer(it) }
        tryRestoreLastPlayed()
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0, shuffleEnabled: Boolean? = null) {
        if (songs.isEmpty()) return
        val controller = mediaController ?: return
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        val mediaItems = songs.map { it.toMediaItem() }

        if (shuffleEnabled != null) {
            if (controller.shuffleModeEnabled != shuffleEnabled) {
                controller.shuffleModeEnabled = shuffleEnabled
                scope.launch(Dispatchers.IO) {
                    preferencesRepository.saveShuffleEnabled(shuffleEnabled)
                }
            }
        }

        controller.setMediaItems(mediaItems, safeIndex, 0L)
        controller.prepare()
        controller.play()

        _uiState.update {
            it.copy(
                queue = songs,
                queueItems = mediaItems.mapIndexed { idx, item ->
                    QueueSongItem(uid = item.queueUid(idx), song = songs[idx])
                },
                currentQueueIndex = safeIndex,
                currentSong = songs[safeIndex],
                shuffleEnabled = shuffleEnabled ?: controller.shuffleModeEnabled,
            )
        }
        _positionState.value = PlaybackPositionState(
            currentPositionMs = 0L,
            durationMs = songs[safeIndex].durationMs.coerceAtLeast(0L),
        )
        persistSnapshotNow()
    }

    fun playNext(song: Song) {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) {
            playSongs(listOf(song), 0)
            return
        }
        val currentIdx = controller.currentMediaItemIndex.takeIf { it in 0 until controller.mediaItemCount } ?: 0
        val insertIndex = (currentIdx + 1).coerceIn(0, controller.mediaItemCount)
        controller.addMediaItem(insertIndex, song.toMediaItem())
        syncFromPlayer(controller)
        persistSnapshotNow()
    }

    fun addToQueue(song: Song) {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) {
            playSongs(listOf(song), 0)
            return
        }
        controller.addMediaItem(song.toMediaItem())
        syncFromPlayer(controller)
        persistSnapshotNow()
    }

    fun jumpToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index !in 0 until controller.mediaItemCount) return
        controller.seekTo(index, 0L)
        if (controller.playbackState == Player.STATE_IDLE) {
            controller.prepare()
        }
        controller.play()
        syncFromPlayer(controller)
        persistSnapshotNow()
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val controller = mediaController ?: return
        if (fromIndex == toIndex) return
        if (fromIndex !in 0 until controller.mediaItemCount || toIndex !in 0 until controller.mediaItemCount) return
        controller.moveMediaItem(fromIndex, toIndex)
        syncFromPlayer(controller)
        persistSnapshotNow()
    }

    fun removeQueueItem(index: Int) {
        val controller = mediaController ?: return
        if (index !in 0 until controller.mediaItemCount) return
        controller.removeMediaItem(index)
        syncFromPlayer(controller)
        persistSnapshotNow()
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_IDLE && controller.mediaItemCount > 0) {
                controller.prepare()
            }
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekToDefaultPosition(0)
            }
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val duration = controller.duration.let {
            if (it > 0L) it else (_uiState.value.currentSong?.durationMs ?: 0L)
        }
        val clamped = positionMs.coerceIn(0L, duration.coerceAtLeast(0L))
        controller.seekTo(clamped)
        _positionState.value = PlaybackPositionState(
            currentPositionMs = clamped,
            durationMs = duration.coerceAtLeast(0L),
        )
        persistPositionNow()
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
            if (!controller.isPlaying) {
                controller.play()
            }
        } else if (controller.repeatMode == Player.REPEAT_MODE_ALL && controller.mediaItemCount > 0) {
            val firstIdx = if (!controller.currentTimeline.isEmpty) {
                controller.currentTimeline.getFirstWindowIndex(controller.shuffleModeEnabled)
                    .takeIf { it != C.INDEX_UNSET } ?: 0
            } else {
                0
            }
            controller.seekTo(firstIdx, 0L)
            if (!controller.isPlaying) {
                controller.play()
            }
        } else if (controller.repeatMode == Player.REPEAT_MODE_ONE && controller.mediaItemCount > 0) {
            controller.seekTo(0L)
            if (!controller.isPlaying) {
                controller.play()
            }
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3_000L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else if (controller.repeatMode == Player.REPEAT_MODE_ALL && controller.mediaItemCount > 0) {
            val lastIdx = if (!controller.currentTimeline.isEmpty) {
                controller.currentTimeline.getLastWindowIndex(controller.shuffleModeEnabled)
                    .takeIf { it != C.INDEX_UNSET } ?: (controller.mediaItemCount - 1)
            } else {
                (controller.mediaItemCount - 1).coerceAtLeast(0)
            }
            controller.seekTo(lastIdx, 0L)
        } else {
            controller.seekTo(0L)
        }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val newValue = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = newValue
        syncFromPlayer(controller)
        scope.launch(Dispatchers.IO) {
            preferencesRepository.saveShuffleEnabled(newValue)
        }
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val nextOption = when (controller.repeatMode.toOption()) {
            RepeatModeOption.OFF -> RepeatModeOption.ALL
            RepeatModeOption.ALL -> RepeatModeOption.ONE
            RepeatModeOption.ONE -> RepeatModeOption.OFF
        }
        controller.repeatMode = nextOption.toPlayerRepeatMode()
        syncFromPlayer(controller)
        scope.launch(Dispatchers.IO) {
            preferencesRepository.saveRepeatMode(nextOption)
        }
    }

    /** Always goes to the previous track (used by the swipe gesture), never restarts unless Repeat OFF at start. */
    fun skipToPreviousTrack() {
        val controller = mediaController ?: return
        if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else if (controller.repeatMode == Player.REPEAT_MODE_ALL && controller.mediaItemCount > 0) {
            val lastIdx = if (!controller.currentTimeline.isEmpty) {
                controller.currentTimeline.getLastWindowIndex(controller.shuffleModeEnabled)
                    .takeIf { it != C.INDEX_UNSET } ?: (controller.mediaItemCount - 1)
            } else {
                (controller.mediaItemCount - 1).coerceAtLeast(0)
            }
            controller.seekTo(lastIdx, 0L)
        } else {
            controller.seekTo(0L)
        }
        if (!controller.isPlaying) controller.play()
    }

    fun setPlaybackPitch(pitch: Float) {
        val controller = mediaController ?: return
        val clamped = pitch.coerceIn(0.5f, 2.0f)
        controller.playbackParameters = PlaybackParameters(controller.playbackParameters.speed, clamped)
        _uiState.update { it.copy(playbackPitch = clamped) }
    }

    /** Removes everything that would play after the current song; the current song keeps playing. */
    fun clearUpcoming() {
        val controller = mediaController ?: return
        val current = controller.currentMediaItemIndex
        if (current !in 0 until controller.mediaItemCount) return
        if (!controller.shuffleModeEnabled) {
            if (current + 1 < controller.mediaItemCount) {
                controller.removeMediaItems(current + 1, controller.mediaItemCount)
            }
        } else {
            _uiState.value.upNextIndices
                .filter { it in 0 until controller.mediaItemCount && it != current }
                .sortedDescending()
                .forEach { controller.removeMediaItem(it) }
        }
        syncFromPlayer(controller)
        persistSnapshotNow()
    }

    fun clearQueue() {
        val controller = mediaController ?: return
        controller.stop()
        controller.clearMediaItems()
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
        scope.launch(Dispatchers.IO) {
            preferencesRepository.savePlaybackSpeed(clamped)
        }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _sleepTimerRemaining.value = null
            _uiState.update {
                it.copy(
                    sleepTimerRemainingMs = null,
                    sleepTimerSelectedMinutes = null,
                )
            }
            return
        }

        val totalMs = minutes * 60_000L
        _sleepTimerRemaining.value = totalMs
        _uiState.update {
            it.copy(
                sleepTimerRemainingMs = totalMs,
                sleepTimerSelectedMinutes = minutes,
            )
        }

        sleepTimerJob = scope.launch {
            var remaining = totalMs
            while (isActive && remaining > 0L) {
                delay(1_000L)
                remaining = (remaining - 1_000L).coerceAtLeast(0L)
                _sleepTimerRemaining.value = remaining
            }
            if (isActive) {
                mediaController?.pause()
                _sleepTimerRemaining.value = null
                _uiState.update {
                    it.copy(
                        sleepTimerRemainingMs = null,
                        sleepTimerSelectedMinutes = null,
                    )
                }
            }
        }
    }

    fun setAppInForeground(inForeground: Boolean) {
        if (isAppInForeground == inForeground) return
        isAppInForeground = inForeground
        if (inForeground) {
            mediaController?.let { updatePositionFromController(it) }
        }
        updatePositionTicker()
    }

    fun setNowPlayingVisible(visible: Boolean) {
        if (isNowPlayingVisible == visible) return
        isNowPlayingVisible = visible
        if (visible) {
            mediaController?.let { updatePositionFromController(it) }
        }
        if (isAppInForeground && mediaController?.isPlaying == true) {
            restartPositionTicker()
        }
    }

    fun release() {
        persistPositionNow()
        stopPositionTicker()
        sleepTimerJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    private fun tryRestoreLastPlayed() {
        val controller = mediaController ?: return
        if (hasAttemptedRestoration || librarySongsById.isEmpty()) return
        if (controller.mediaItemCount > 0) {
            hasAttemptedRestoration = true
            return
        }
        hasAttemptedRestoration = true

        scope.launch {
            val saved = preferencesRepository.getPlaybackState()
            controller.shuffleModeEnabled = saved.shuffleEnabled
            controller.repeatMode = saved.repeatMode.toPlayerRepeatMode()
            controller.setPlaybackSpeed(saved.playbackSpeed.coerceIn(0.5f, 2.0f))

            val restoredQueue = saved.lastQueueIds.mapNotNull { librarySongsById[it] }
                .ifEmpty { librarySongsById.values.toList() }

            if (restoredQueue.isEmpty()) return@launch

            val targetIndex = saved.lastSongId?.let { id ->
                restoredQueue.indexOfFirst { it.id == id }.takeIf { it >= 0 }
            } ?: 0
            val targetSong = restoredQueue[targetIndex]
            val targetPos = saved.lastPositionMs.coerceIn(0L, targetSong.durationMs.coerceAtLeast(0L))

            if (controller.mediaItemCount == 0 && saved.lastSongId != null) {
                controller.setMediaItems(
                    restoredQueue.map { it.toMediaItem() },
                    targetIndex,
                    targetPos,
                )
                controller.prepare()
                syncFromPlayer(controller)
            }
        }
    }

    private fun syncFromPlayer(player: Player, rebuildQueue: Boolean = true) {
        val currentId = player.currentMediaItem?.mediaId
        val resolvedCurrentSong = currentId?.let { librarySongsById[it] }
        // Walking the whole queue (can be the entire library) is only needed when it changed
        val previous = _uiState.value
        val resolvedQueueItems = if (!rebuildQueue && previous.queueItems.size == player.mediaItemCount) {
            previous.queueItems
        } else {
            (0 until player.mediaItemCount).mapNotNull { idx ->
                val mediaItem = player.getMediaItemAt(idx)
                val song = librarySongsById[mediaItem.mediaId] ?: return@mapNotNull null
                QueueSongItem(uid = mediaItem.queueUid(idx), song = song)
            }
        }
        val resolvedQueue = if (resolvedQueueItems === previous.queueItems) {
            previous.queue
        } else {
            resolvedQueueItems.map { it.song }
        }
        val repeatOption = player.repeatMode.toOption()
        val nextIndex = player.nextMediaItemIndex.takeIf { it != C.INDEX_UNSET }
            ?: if (repeatOption == RepeatModeOption.ALL && player.mediaItemCount > 1 && !player.currentTimeline.isEmpty) {
                player.currentTimeline.getFirstWindowIndex(player.shuffleModeEnabled)
                    .takeIf { it != player.currentMediaItemIndex && it != C.INDEX_UNSET }
            } else {
                null
            }
        val previousIndex = player.previousMediaItemIndex.takeIf { it != C.INDEX_UNSET }
            ?: if (repeatOption == RepeatModeOption.ALL && player.mediaItemCount > 1 && !player.currentTimeline.isEmpty) {
                player.currentTimeline.getLastWindowIndex(player.shuffleModeEnabled)
                    .takeIf { it != player.currentMediaItemIndex && it != C.INDEX_UNSET }
            } else {
                null
            }
        val resolvedNextSong = nextIndex
            ?.takeIf { it in 0 until player.mediaItemCount }
            ?.let { librarySongsById[player.getMediaItemAt(it).mediaId] }
        val resolvedPreviousSong = previousIndex
            ?.takeIf { it in 0 until player.mediaItemCount }
            ?.let { librarySongsById[player.getMediaItemAt(it).mediaId] }
        val currentIdx = player.currentMediaItemIndex.takeIf { it in resolvedQueueItems.indices } ?: -1
        // What plays next, in the real order (shuffle included), up to the end of the queue
        val upNext = ArrayList<Int>()
        val timeline = player.currentTimeline
        if (currentIdx >= 0 && !timeline.isEmpty) {
            var i = timeline.getNextWindowIndex(currentIdx, Player.REPEAT_MODE_OFF, player.shuffleModeEnabled)
            while (i != C.INDEX_UNSET && upNext.size < MAX_UP_NEXT) {
                if (i in resolvedQueueItems.indices) upNext += i
                i = timeline.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, player.shuffleModeEnabled)
            }
        }
        val resolvedUpNext = if (upNext == previous.upNextIndices) previous.upNextIndices else upNext
        val rawDuration = player.duration
        val duration = if (rawDuration > 0L) rawDuration else (resolvedCurrentSong?.durationMs ?: 0L)
        val position = player.currentPosition.coerceIn(0L, duration.coerceAtLeast(0L))

        _uiState.update { state ->
            state.copy(
                currentSong = resolvedCurrentSong,
                queue = resolvedQueue,
                queueItems = resolvedQueueItems,
                currentQueueIndex = currentIdx,
                upNextIndices = resolvedUpNext,
                isPlaying = player.isPlaying,
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = player.repeatMode.toOption(),
                playbackSpeed = player.playbackParameters.speed.coerceIn(0.5f, 2.0f),
                playbackPitch = player.playbackParameters.pitch.coerceIn(0.5f, 2.0f),
                nextSong = resolvedNextSong,
                previousSong = resolvedPreviousSong,
            )
        }
        _positionState.value = PlaybackPositionState(
            currentPositionMs = position,
            durationMs = duration.coerceAtLeast(0L),
        )
    }

    private fun updatePositionFromController(player: Player) {
        val rawDuration = player.duration
        val duration = if (rawDuration > 0L) rawDuration else (_uiState.value.currentSong?.durationMs ?: 0L)
        val pos = player.currentPosition.coerceIn(0L, duration.coerceAtLeast(0L))
        _positionState.value = PlaybackPositionState(
            currentPositionMs = pos,
            durationMs = duration.coerceAtLeast(0L),
        )
    }

    private fun updatePositionTicker() {
        if (isAppInForeground && mediaController?.isPlaying == true) {
            startPositionTicker()
        } else {
            stopPositionTicker()
        }
    }

    private fun restartPositionTicker() {
        stopPositionTicker()
        updatePositionTicker()
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        if (!isAppInForeground || mediaController?.isPlaying != true) return
        positionTickerJob = scope.launch {
            while (isActive && isAppInForeground) {
                val controller = mediaController ?: break
                if (!controller.isPlaying) break
                updatePositionFromController(controller)
                val now = System.currentTimeMillis()
                if (now - lastPersistedTimeMs > POSITION_SAVE_INTERVAL_MS) {
                    lastPersistedTimeMs = now
                    persistPositionNow()
                }
                delay(tickerIntervalMs(isNowPlayingVisible))
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun persistSnapshotNow() {
        val controller = mediaController ?: return
        val currentId = controller.currentMediaItem?.mediaId ?: return
        val position = controller.currentPosition.coerceAtLeast(0L)
        val queueIds = (0 until controller.mediaItemCount).mapNotNull { idx ->
            controller.getMediaItemAt(idx).mediaId.takeIf { it.isNotBlank() }
        }
        scope.launch(Dispatchers.IO) {
            preferencesRepository.saveLastPlayed(
                songId = currentId,
                positionMs = position,
                queueIds = queueIds,
            )
        }
    }

    private fun persistPositionNow() {
        val controller = mediaController ?: return
        val currentId = controller.currentMediaItem?.mediaId ?: return
        val position = controller.currentPosition.coerceAtLeast(0L)
        scope.launch(Dispatchers.IO) {
            preferencesRepository.saveLastPlayed(
                songId = currentId,
                positionMs = position,
                queueIds = emptyList(),
            )
        }
    }

    private fun Song.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putString(EXTRA_QUEUE_UID, UUID.randomUUID().toString())
            putLong(EXTRA_DURATION_MS, durationMs.coerceAtLeast(0L))
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUri)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun MediaItem.queueUid(fallbackIndex: Int): String {
        return mediaMetadata.extras?.getString(EXTRA_QUEUE_UID) ?: "${fallbackIndex}_$mediaId"
    }

    companion object {
        private const val EXTRA_QUEUE_UID = "resonance_queue_uid"
        const val EXTRA_DURATION_MS = "resonance_duration_ms"
        /** How often the position is saved while playing (pause, seek and song changes save at once). */
        private const val POSITION_SAVE_INTERVAL_MS = 10_000L
        const val POSITION_TICK_NOW_PLAYING_MS = 250L
        const val POSITION_TICK_DEFAULT_MS = 1_000L

        fun tickerIntervalMs(nowPlayingVisible: Boolean): Long {
            return if (nowPlayingVisible) POSITION_TICK_NOW_PLAYING_MS else POSITION_TICK_DEFAULT_MS
        }
    }

    private fun Int.toOption(): RepeatModeOption = when (this) {
        Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
        Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
        else -> RepeatModeOption.OFF
    }

    private fun RepeatModeOption.toPlayerRepeatMode(): Int = when (this) {
        RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
        RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
        RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
    }
}

/** Longest "Next up" list worked out (the queue can be the whole library). */
private const val MAX_UP_NEXT = 1000
