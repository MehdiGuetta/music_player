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
import android.os.Bundle
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.R
import com.example.data.local.FavoriteEntity
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.example.MainActivity
import com.example.data.local.MusicDao
import com.example.data.local.PlaybackPreferencesRepository
import com.example.data.local.ResonanceDatabase
import com.example.data.model.Song
import com.example.data.repository.MusicRepository
import com.example.widget.WidgetUpdater
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ResonancePlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var preferencesRepository: PlaybackPreferencesRepository
    private lateinit var audioEffectsManager: AudioEffectsManager
    private lateinit var musicDao: MusicDao
    private lateinit var musicRepository: MusicRepository
    private lateinit var playHistoryTracker: PlayHistoryTracker
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val historyWriteScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var listeningTickerJob: Job? = null
    private var lyricsLoadJob: Job? = null
    private var smartVolume: SmartVolumeController? = null
    private var favoriteIds: Set<String> = emptySet()

    // Extra buttons in the media notification / lock screen player, next to prev, play and next
    private val toggleFavoriteCommand = SessionCommand(COMMAND_TOGGLE_FAVORITE, Bundle.EMPTY)
    private val toggleShuffleCommand = SessionCommand(COMMAND_TOGGLE_SHUFFLE, Bundle.EMPTY)

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PlaybackPreferencesRepository(applicationContext)
        audioEffectsManager = AudioEffectsManager.getInstance(applicationContext)
        musicDao = ResonanceDatabase.getInstance(applicationContext).musicDao()
        musicRepository = MusicRepository(applicationContext, musicDao)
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

        serviceScope.launch {
            musicDao.observeFavoriteIds().collect { ids ->
                favoriteIds = ids.toSet()
                refreshNotificationButtons()
                val currentId = player.currentMediaItem?.mediaId
                if (!currentId.isNullOrBlank()) {
                    WidgetUpdater.updateFavorite(
                        context = applicationContext,
                        songId = currentId,
                        isFavorite = currentId in favoriteIds,
                    )
                }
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

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                playHistoryTracker.onTrackChanged(
                    songId = mediaItem?.mediaId,
                    isPlaying = player.isPlaying,
                )
                smartVolume?.onMediaItemTransition(reason)
                persistCurrentSnapshot(player)
                updateWidget(player)
                refreshNotificationButtons()
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                refreshNotificationButtons()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED) {
                    updateWidget(player)
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                updateWidgetProgress(player)
            }

            override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) {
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

        // Our own status bar icon and a clear channel name ("Now playing") in system settings
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelName(R.string.notification_channel_now_playing)
                .build()
                .also { it.setSmallIcon(R.drawable.ic_stat_resonance) },
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .setCallback(object : MediaSession.Callback {
                // Allow the favorite and shuffle buttons for every controller (notification,
                // lock screen, Bluetooth, the app itself)
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult {
                    val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                        .add(toggleFavoriteCommand)
                        .add(toggleShuffleCommand)
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(sessionCommands)
                        .build()
                }

                @Suppress("DEPRECATION")
                override fun onPostConnect(session: MediaSession, controller: MediaSession.ControllerInfo) {
                    session.setCustomLayout(controller, notificationButtons(session.player))
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle,
                ): ListenableFuture<SessionResult> {
                    when (customCommand.customAction) {
                        COMMAND_TOGGLE_FAVORITE -> toggleCurrentFavorite(session.player)
                        COMMAND_TOGGLE_SHUFFLE -> {
                            session.player.shuffleModeEnabled = !session.player.shuffleModeEnabled
                        }
                        else -> return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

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

    /** Heart (filled when the song is a favorite) and shuffle (dimmed when off). */
    @OptIn(UnstableApi::class)
    @Suppress("DEPRECATION")
    private fun notificationButtons(player: Player): List<CommandButton> {
        val songId = player.currentMediaItem?.mediaId
        val isFavorite = !songId.isNullOrBlank() && songId in favoriteIds
        val shuffleOn = player.shuffleModeEnabled
        val favorite = CommandButton.Builder()
            .setDisplayName(if (isFavorite) "Remove from favorites" else "Add to favorites")
            .setIconResId(if (isFavorite) R.drawable.ic_notif_favorite_filled else R.drawable.ic_notif_favorite_outline)
            .setSessionCommand(toggleFavoriteCommand)
            .build()
        val shuffle = CommandButton.Builder()
            .setDisplayName(if (shuffleOn) "Turn shuffle off" else "Turn shuffle on")
            .setIconResId(if (shuffleOn) R.drawable.ic_notif_shuffle_on else R.drawable.ic_notif_shuffle_off)
            .setSessionCommand(toggleShuffleCommand)
            .build()
        return ImmutableList.of(favorite, shuffle)
    }

    @OptIn(UnstableApi::class)
    @Suppress("DEPRECATION")
    private fun refreshNotificationButtons() {
        val session = mediaSession ?: return
        session.setCustomLayout(notificationButtons(session.player))
    }

    private fun toggleCurrentFavorite(player: Player) {
        val songId = player.currentMediaItem?.mediaId
        if (songId.isNullOrBlank()) return
        val makeFavorite = songId !in favoriteIds
        // Update the heart right away; the database write follows
        favoriteIds = if (makeFavorite) favoriteIds + songId else favoriteIds - songId
        refreshNotificationButtons()
        WidgetUpdater.updateFavorite(
            context = applicationContext,
            songId = songId,
            isFavorite = makeFavorite,
        )
        historyWriteScope.launch {
            if (makeFavorite) {
                musicDao.insertFavorite(FavoriteEntity(songId = songId))
            } else {
                musicDao.deleteFavorite(songId)
            }
        }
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

    private fun resolveDurationMs(player: Player): Long {
        val raw = player.duration
        if (raw > 0L && raw != C.TIME_UNSET) return raw
        return player.currentMediaItem?.mediaMetadata?.extras
            ?.getLong(PlaybackController.EXTRA_DURATION_MS, 0L)
            ?.coerceAtLeast(0L)
            ?: 0L
    }

    private fun updateWidget(player: Player) {
        val currentItem = player.currentMediaItem
        val metadata = currentItem?.mediaMetadata
        val songId = currentItem?.mediaId
        val durationMs = resolveDurationMs(player)
        WidgetUpdater.update(
            context = applicationContext,
            title = metadata?.title?.toString(),
            artist = metadata?.artist?.toString(),
            isPlaying = player.isPlaying,
            songId = songId,
            artworkUri = metadata?.artworkUri?.toString(),
            songUri = currentItem?.localConfiguration?.uri?.toString(),
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = durationMs,
            isFavorite = songId != null && songId in favoriteIds,
        )
        maybeLoadWidgetLyrics(currentItem, durationMs)
    }

    private fun maybeLoadWidgetLyrics(currentItem: MediaItem?, durationMs: Long) {
        val songId = currentItem?.mediaId?.takeIf { it.isNotBlank() } ?: return
        if (!WidgetUpdater.hasLyricsWidgets(applicationContext)) return
        if (WidgetUpdater.currentLyricsSongId(applicationContext) == songId) return
        val metadata = currentItem.mediaMetadata
        val uri = currentItem.localConfiguration?.uri ?: Uri.EMPTY
        val stubSong = Song(
            id = songId,
            title = metadata.title?.toString().orEmpty().ifBlank { "Unknown" },
            artist = metadata.artist?.toString().orEmpty().ifBlank { "Unknown Artist" },
            album = metadata.albumTitle?.toString().orEmpty().ifBlank { "Single" },
            durationMs = durationMs,
            dateAddedSec = 0L,
            uri = uri,
            artworkUri = metadata.artworkUri,
        )
        lyricsLoadJob?.cancel()
        lyricsLoadJob = serviceScope.launch {
            val folderUri = runCatching { preferencesRepository.lyricsFolderUriFlow.first() }.getOrNull()
            val fetchOnline = runCatching { preferencesRepository.fetchLyricsOnlineFlow.first() }.getOrDefault(true)
            val content = runCatching {
                musicRepository.loadLyricsForSong(
                    song = stubSong,
                    lyricsFolderUri = folderUri,
                    fetchOnline = fetchOnline,
                )
            }.getOrNull() ?: return@launch
            val offsetMs = runCatching { musicDao.getSongOverride(songId)?.lyricsOffsetMs }.getOrNull() ?: 0L
            val shiftedSynced = if (offsetMs == 0L) {
                content.syncedLines
            } else {
                content.syncedLines.map { line ->
                    line.copy(timestampMs = (line.timestampMs + offsetMs).coerceAtLeast(0L))
                }
            }
            WidgetUpdater.updateLyrics(
                context = applicationContext,
                songId = songId,
                syncedLines = shiftedSynced,
                plainLines = content.plainLines,
            )
        }
    }

    private fun updateWidgetProgress(player: Player) {
        // Read the player on the main thread, build and send the widget update in the background
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        val durationMs = resolveDurationMs(player)
        val isPlaying = player.isPlaying
        serviceScope.launch(Dispatchers.Default) {
            runCatching {
                WidgetUpdater.updateProgress(
                    context = applicationContext,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    isPlaying = isPlaying,
                )
            }
        }
    }

    private fun startListeningTicker() {
        if (listeningTickerJob?.isActive == true) return
        listeningTickerJob = serviceScope.launch {
            while (isActive) {
                delay(1_000L)
                playHistoryTracker.tick()
                mediaSession?.player?.let { player ->
                    if (player.isPlaying) {
                        updateWidgetProgress(player)
                    }
                }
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

    private companion object {
        const val COMMAND_TOGGLE_FAVORITE = "com.example.playback.TOGGLE_FAVORITE"
        const val COMMAND_TOGGLE_SHUFFLE = "com.example.playback.TOGGLE_SHUFFLE"
    }
}
