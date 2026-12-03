package com.example.playback

import android.app.PendingIntent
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

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PlaybackPreferencesRepository(applicationContext)
        audioEffectsManager = AudioEffectsManager.getInstance(applicationContext)
        musicDao = ResonanceDatabase.getInstance(applicationContext).musicDao()
        playHistoryTracker = PlayHistoryTracker { songId ->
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
                persistCurrentSnapshot(player)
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
