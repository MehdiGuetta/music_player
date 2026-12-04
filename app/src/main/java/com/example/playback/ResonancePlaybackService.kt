package com.example.playback

import android.app.PendingIntent
import android.content.ContentUris
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.data.local.MusicDao
import com.example.data.local.PlaybackPreferencesRepository
import com.example.data.local.ResonanceDatabase
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ResonancePlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var preferencesRepository: PlaybackPreferencesRepository
    private lateinit var audioEffectsManager: AudioEffectsManager
    private lateinit var musicDao: MusicDao
    private lateinit var playHistoryTracker: PlayHistoryTracker
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val historyWriteScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var listeningTickerJob: Job? = null
    private var smartVolume: SmartVolumeController? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PlaybackPreferencesRepository(applicationContext)
        audioEffectsManager = AudioEffectsManager.getInstance(applicationContext)
        musicDao = ResonanceDatabase.getInstance(applicationContext).musicDao()
        playHistoryTracker = PlayHistoryTracker(thresholdMs = 5_000L) { songId ->
            historyWriteScope.launch {
                musicDao.recordSongPlay(songId)
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val generatedSessionId = runCatching { audioManager?.generateAudioSessionId() }.getOrNull()
        if (generatedSessionId != null &&
            generatedSessionId != AudioManager.ERROR &&
            generatedSessionId != C.AUDIO_SESSION_ID_UNSET
        ) {
            runCatching { player.audioSessionId = generatedSessionId }
        }

        val initialSessionId = player.audioSessionId
        if (initialSessionId != C.AUDIO_SESSION_ID_UNSET && initialSessionId != 0) {
            audioEffectsManager.attachToSession(initialSessionId)
        }

        serviceScope.launch {
            val saved = preferencesRepository.getPlaybackState()
            player.setPlaybackSpeed(saved.playbackSpeed.coerceIn(0.5f, 2.0f))
        }

        val volumeController = SmartVolumeController(applicationContext, player, serviceScope)
        smartVolume = volumeController
        serviceScope.launch {
            preferencesRepository.fadeSecondsFlow.collect { seconds ->
                volumeController.fadeDurationMs = seconds * 1_000L
            }
        }
        serviceScope.launch {
            preferencesRepository.normalizeVolumeFlow.collect { enabled ->
                volumeController.normalizationEnabled = enabled
            }
        }

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) {
                    audioEffectsManager.attachToSession(audioSessionId)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playHistoryTracker.onIsPlayingChanged(
                    isPlaying = isPlaying,
                    songId = player.currentMediaItem?.mediaId,
                )
                smartVolume?.onIsPlayingChanged()
                updateWidget(player)
                if (isPlaying) {
                    startListeningTicker()
                } else {
                    stopListeningTicker()
                    persistCurrentSnapshot(player)
                }
            }

            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                playHistoryTracker.onTrackChanged(
                    songId = mediaItem?.mediaId,
                    isPlaying = player.isPlaying,
                )
                smartVolume?.onMediaItemTransition(reason)
                persistCurrentSnapshot(player)
                updateWidget(player)
            }
        })

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .setCallback(object : MediaSession.Callback {
                // Called when the widget or a headset button asks to play while nothing is loaded:
                // rebuild the last queue from the saved song ids.
                override fun onPlaybackResumption(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                    val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
                    serviceScope.launch {
                        val saved = runCatching { preferencesRepository.getPlaybackState() }.getOrNull()
                        val ids = saved?.lastQueueIds.orEmpty()
                            .ifEmpty { listOfNotNull(saved?.lastSongId) }
                        val items = ids.mapNotNull { id ->
                            id.removePrefix("ms_").toLongOrNull()?.let { mediaStoreId ->
                                MediaItem.Builder()
                                    .setMediaId(id)
                                    .setUri(
                                        ContentUris.withAppendedId(
                                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                                            mediaStoreId,
                                        ),
                                    )
                                    .build()
                            }
                        }
                        val startIndex = items.indexOfFirst { it.mediaId == saved?.lastSongId }.coerceAtLeast(0)
                        future.set(
                            MediaSession.MediaItemsWithStartPosition(
                                items,
                                startIndex,
                                saved?.lastPositionMs ?: 0L,
                            ),
                        )
                    }
                    return future
                }
            })
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val session = mediaSession
        if (session != null) {
            val player = session.player
            persistCurrentSnapshot(player)
            if (!player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
                stopSelf()
            }
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stopListeningTicker()
        smartVolume?.release()
        smartVolume = null
        mediaSession?.player?.let { player ->
            playHistoryTracker.onIsPlayingChanged(
                isPlaying = false,
                songId = player.currentMediaItem?.mediaId,
            )
        }
        audioEffectsManager.detachSession()
        mediaSession?.run {
            persistCurrentSnapshot(player)
            player.release()
            release()
            mediaSession = null
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun updateWidget(player: Player) {
        val metadata = player.currentMediaItem?.mediaMetadata
        WidgetUpdater.update(
            context = applicationContext,
            title = metadata?.title?.toString(),
            artist = metadata?.artist?.toString(),
            isPlaying = player.isPlaying,
        )
    }

    private fun startListeningTicker() {
        if (listeningTickerJob?.isActive == true) return
        listeningTickerJob = serviceScope.launch {
            while (isActive) {
                delay(1_000L)
                playHistoryTracker.tick()
            }
        }
    }

    private fun stopListeningTicker() {
        listeningTickerJob?.cancel()
        listeningTickerJob = null
    }

    private fun persistCurrentSnapshot(player: Player) {
        val currentId = player.currentMediaItem?.mediaId ?: return
        val position = player.currentPosition.coerceAtLeast(0L)
        val queueIds = (0 until player.mediaItemCount).mapNotNull { index ->
            player.getMediaItemAt(index).mediaId.takeIf { it.isNotBlank() }
        }
        serviceScope.launch(Dispatchers.IO) {
            preferencesRepository.saveLastPlayed(
                songId = currentId,
                positionMs = position,
                queueIds = queueIds,
            )
        }
    }
}
