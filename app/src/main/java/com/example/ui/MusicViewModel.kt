package com.example.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LibrarySortPreferences
import com.example.data.local.PlaybackPreferencesRepository
import com.example.data.local.ResonanceDatabase
import com.example.data.model.AlbumGroup
import com.example.data.model.ArtistGroup
import com.example.data.model.LyricLine
import com.example.data.model.PlayedSongItem
import com.example.data.model.Playlist
import com.example.data.model.SHORT_AUDIO_DURATION_MS
import com.example.data.model.Song
import com.example.data.model.SortOption
import com.example.data.model.filterShortAudioSongs
import com.example.data.model.groupSongsIntoAlbums
import com.example.data.model.groupSongsIntoArtists
import com.example.data.repository.MusicRepository
import com.example.playback.AudioEffectsManager
import com.example.playback.EqualizerUiState
import com.example.playback.PlaybackController
import com.example.playback.PlaybackPositionState
import com.example.playback.PlaybackUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class LyricsUiState(
    val songId: String? = null,
    val syncedLines: List<LyricLine> = emptyList(),
    val plainLines: List<String> = emptyList(),
    val isLoading: Boolean = false,
) {
    val hasLyrics: Boolean get() = syncedLines.isNotEmpty() || plainLines.isNotEmpty()
}

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ResonanceDatabase.getInstance(application)
    private val preferencesRepository = PlaybackPreferencesRepository(application)
    private val musicRepository = MusicRepository(application, database.musicDao())
    private val audioEffectsManager = AudioEffectsManager.getInstance(application)
    val playbackController = PlaybackController(application, preferencesRepository)

    private val _hasAudioPermission = MutableStateFlow(false)
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _isPullRefreshing = MutableStateFlow(false)
    val isPullRefreshing: StateFlow<Boolean> = _isPullRefreshing.asStateFlow()

    private val _isUsingSampleTracks = MutableStateFlow(false)
    val isUsingSampleTracks: StateFlow<Boolean> = _isUsingSampleTracks.asStateFlow()

    private val _scannedSongs = MutableStateFlow<List<Song>>(emptyList())

    val hideShortAudio: StateFlow<Boolean> = preferencesRepository.hideShortAudioFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = true,
        )

    val allSongs: StateFlow<List<Song>> = combine(_scannedSongs, hideShortAudio) { songs, hideShort ->
        filterShortAudioSongs(songs, hideShort)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val hiddenShortAudioCount: StateFlow<Int> = combine(_scannedSongs, hideShortAudio) { songs, hideShort ->
        if (!hideShort) 0 else songs.count { !it.isSample && it.durationMs < SHORT_AUDIO_DURATION_MS }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val sortPreferences: StateFlow<LibrarySortPreferences> = preferencesRepository.sortPreferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LibrarySortPreferences(),
        )

    val filteredSongs: StateFlow<List<Song>> = combine(
        allSongs,
        _searchQuery,
        sortPreferences,
    ) { songs, query, sortPrefs ->
        val filtered = if (query.isBlank()) {
            songs
        } else {
            val q = query.trim().lowercase()
            songs.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q)
            }
        }
        val sorted = when (sortPrefs.sortOption) {
            SortOption.TITLE -> filtered.sortedBy { it.title.lowercase() }
            SortOption.ARTIST -> filtered.sortedBy { it.artist.lowercase() }
            SortOption.DATE_ADDED -> filtered.sortedBy { it.dateAddedSec }
        }
        if (sortPrefs.sortAscending) sorted else sorted.reversed()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val favoriteIds: StateFlow<Set<String>> = musicRepository.favoriteIdsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet(),
        )

    val favoriteSongs: StateFlow<List<Song>> = combine(allSongs, favoriteIds) { songs, favIds ->
        val byId = songs.associateBy { it.id }
        favIds.mapNotNull { byId[it] }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val recentlyPlayedSongs: StateFlow<List<PlayedSongItem>> = combine(
        allSongs,
        musicRepository.recentlyPlayedFlow,
    ) { songs, history ->
        val byId = songs.associateBy { it.id }
        history.mapNotNull { entry ->
            byId[entry.songId]?.let { song ->
                PlayedSongItem(
                    song = song,
                    playCount = entry.playCount,
                    lastPlayedAt = entry.lastPlayedAt,
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val mostPlayedSongs: StateFlow<List<PlayedSongItem>> = combine(
        allSongs,
        musicRepository.mostPlayedFlow,
    ) { songs, history ->
        val byId = songs.associateBy { it.id }
        history.mapNotNull { entry ->
            byId[entry.songId]?.let { song ->
                PlayedSongItem(
                    song = song,
                    playCount = entry.playCount,
                    lastPlayedAt = entry.lastPlayedAt,
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val playlists: StateFlow<List<Playlist>> = musicRepository.playlistsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val albums: StateFlow<List<AlbumGroup>> = allSongs
        .map(::groupSongsIntoAlbums)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val artists: StateFlow<List<ArtistGroup>> = allSongs
        .map(::groupSongsIntoArtists)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val playbackState: StateFlow<PlaybackUiState> = playbackController.uiState

    val playbackPositionState: StateFlow<PlaybackPositionState> = playbackController.positionState

    val equalizerState: StateFlow<EqualizerUiState> = audioEffectsManager.uiState

    val fetchLyricsOnline: StateFlow<Boolean> = preferencesRepository.fetchLyricsOnlineFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = true,
        )

    val lyricsFolderUri: StateFlow<String?> = preferencesRepository.lyricsFolderUriFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val lyricsState: StateFlow<LyricsUiState> = combine(
        playbackState.map { it.currentSong }.distinctUntilChangedBy { it?.id },
        lyricsFolderUri,
        fetchLyricsOnline,
    ) { song, folderUri, fetchOnline ->
        Triple(song, folderUri, fetchOnline)
    }
        .flatMapLatest { (song, folderUri, fetchOnline) ->
            if (song == null) {
                flowOf(LyricsUiState())
            } else {
                flow {
                    emit(LyricsUiState(songId = song.id, isLoading = true))
                    val content = musicRepository.loadLyricsForSong(
                        song = song,
                        lyricsFolderUri = folderUri,
                        fetchOnline = fetchOnline,
                    )
                    emit(
                        LyricsUiState(
                            songId = song.id,
                            syncedLines = content.syncedLines,
                            plainLines = content.plainLines,
                            isLoading = false,
                        ),
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = LyricsUiState(),
        )

    init {
        playbackController.connect()
        observeLibrarySync()
    }

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private fun observeLibrarySync() {
        viewModelScope.launch {
            allSongs.collect { songs ->
                playbackController.updateLibrarySongs(songs)
            }
        }
        viewModelScope.launch {
            hasAudioPermission
                .flatMapLatest { granted ->
                    if (granted) {
                        musicRepository.observeMediaStoreAudioChanges()
                            .debounce(500L)
                    } else {
                        emptyFlow()
                    }
                }
                .collect {
                    refreshLibrary(userInitiated = false)
                }
        }
    }

    fun onAudioPermissionStatusChanged(granted: Boolean) {
        val previouslyGranted = _hasAudioPermission.value
        _hasAudioPermission.value = granted
        if (granted && (!previouslyGranted || _scannedSongs.value.isEmpty())) {
            refreshLibrary(userInitiated = false)
        }
    }

    fun refreshLibrary(userInitiated: Boolean = true) {
        viewModelScope.launch {
            _isScanning.value = true
            if (userInitiated) {
                _isPullRefreshing.value = true
            }
            try {
                val result = musicRepository.scanLibrary()
                _scannedSongs.value = result.songs
                _isUsingSampleTracks.value = result.isUsingSampleTracks
                if (userInitiated) {
                    delay(250L)
                }
            } finally {
                _isScanning.value = false
                if (userInitiated) {
                    _isPullRefreshing.value = false
                }
            }
        }
    }

    fun setHideShortAudio(hide: Boolean) {
        viewModelScope.launch {
            preferencesRepository.saveHideShortAudio(hide)
        }
    }

    fun setFetchLyricsOnline(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.saveFetchLyricsOnline(enabled)
        }
    }

    fun setLyricsFolderUri(uri: String?) {
        viewModelScope.launch {
            preferencesRepository.saveLyricsFolderUri(uri)
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectSortOption(option: SortOption) {
        viewModelScope.launch {
            val current = sortPreferences.value
            val newAscending = if (current.sortOption == option) {
                !current.sortAscending
            } else {
                option != SortOption.DATE_ADDED
            }
            preferencesRepository.saveSortPreferences(option, newAscending)
        }
    }

    fun toggleSortDirection() {
        viewModelScope.launch {
            val current = sortPreferences.value
            preferencesRepository.saveSortPreferences(current.sortOption, !current.sortAscending)
        }
    }

    fun playSong(song: Song, queue: List<Song>) {
        val targetQueue = queue.ifEmpty { listOf(song) }
        val index = targetQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        playbackController.playSongs(targetQueue, index)
    }

    fun playQueue(songs: List<Song>, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        val queue = if (shuffle) songs.shuffled() else songs
        playbackController.playSongs(queue, 0, shuffleEnabled = false)
    }

    fun togglePlayPause() = playbackController.togglePlayPause()

    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)

    fun skipNext() = playbackController.skipNext()

    fun skipPrevious() = playbackController.skipPrevious()

    fun toggleShuffle() = playbackController.toggleShuffle()

    fun cycleRepeatMode() = playbackController.cycleRepeatMode()

    fun setPlaybackSpeed(speed: Float) = playbackController.setPlaybackSpeed(speed)

    fun setAppInForeground(inForeground: Boolean) = playbackController.setAppInForeground(inForeground)

    fun setNowPlayingVisible(visible: Boolean) = playbackController.setNowPlayingVisible(visible)

    fun setEqualizerEnabled(enabled: Boolean) = audioEffectsManager.setEnabled(enabled)

    fun selectEqualizerPreset(presetIndex: Int) = audioEffectsManager.selectPreset(presetIndex)

    fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int) =
        audioEffectsManager.setBandLevel(bandIndex, levelMb)

    fun setBassBoostStrength(strength: Int) = audioEffectsManager.setBassBoostStrength(strength)

    fun resetEqualizer() = audioEffectsManager.resetToFlat()

    fun setSleepTimer(minutes: Int?) = playbackController.setSleepTimer(minutes)

    fun playNext(song: Song) = playbackController.playNext(song)

    fun addToQueue(song: Song) = playbackController.addToQueue(song)

    fun jumpToQueueIndex(index: Int) = playbackController.jumpToQueueIndex(index)

    fun moveQueueItem(fromIndex: Int, toIndex: Int) = playbackController.moveQueueItem(fromIndex, toIndex)

    fun removeQueueItem(index: Int) = playbackController.removeQueueItem(index)

    fun toggleFavorite(songId: String) {
        viewModelScope.launch {
            musicRepository.toggleFavorite(songId)
        }
    }

    fun createPlaylist(name: String, initialSongId: String? = null) {
        viewModelScope.launch {
            val id = musicRepository.createPlaylist(name)
            if (id > 0 && initialSongId != null) {
                musicRepository.addSongToPlaylist(id, initialSongId)
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            musicRepository.renamePlaylist(playlistId, newName)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            musicRepository.deletePlaylist(playlistId)
        }
    }

    fun addSongToPlaylist(playlistId: Long, songId: String) {
        viewModelScope.launch {
            musicRepository.addSongToPlaylist(playlistId, songId)
        }
    }

    fun addSongsToPlaylist(playlistId: Long, songIds: List<String>) {
        viewModelScope.launch {
            musicRepository.addSongsToPlaylist(playlistId, songIds)
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        viewModelScope.launch {
            musicRepository.removeSongFromPlaylist(playlistId, songId)
        }
    }

    fun clearPlayHistory() {
        viewModelScope.launch {
            musicRepository.clearPlayHistory()
        }
    }

    fun resolvePlaylistSongs(playlist: Playlist, library: List<Song>): List<Song> {
        val byId = library.associateBy { it.id }
        return playlist.songIds.mapNotNull { byId[it] }
    }

    override fun onCleared() {
        playbackController.release()
        super.onCleared()
    }
}
