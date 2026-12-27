package com.example.ui

import kotlinx.coroutines.flow.flowOn
import com.example.data.local.LibraryCache
import android.app.Application
import android.app.RecoverableSecurityException
import android.content.IntentSender
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.net.Uri
import android.widget.Toast
import com.example.CrashLogger
import com.example.data.local.SongOverrideEntity
import com.example.data.remote.LrcLibTrackDto
import com.example.data.repository.LibraryExtrasRepository
import com.example.data.repository.AlbumInfoRepository
import com.example.data.model.AlbumCandidate
import com.example.data.model.AlbumInfo
import com.example.data.model.AlbumInfoSearchState
import com.example.data.model.applyAlbumInfo
import com.example.data.model.primaryArtistOf
import com.example.data.repository.albumSearchQueries
import com.example.data.repository.applySongOverrides
import kotlinx.coroutines.flow.distinctUntilChanged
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
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
data class LyricsSearchState(
    val query: String = "",
    val results: List<LrcLibTrackDto> = emptyList(),
    val isLoading: Boolean = false,
    val searched: Boolean = false,
)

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
    private val extrasRepository = LibraryExtrasRepository(application, database.musicDao())
    private val albumInfoRepository = AlbumInfoRepository(application)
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

    /** In-app tag edits and lyrics offsets, keyed by song id. */
    val songOverrides: StateFlow<Map<String, SongOverrideEntity>> = extrasRepository.overridesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyMap(),
        )

    val allSongs: StateFlow<List<Song>> = combine(
        _scannedSongs,
        hideShortAudio,
        songOverrides,
        albumInfoRepository.infoFlow,
    ) { songs, hideShort, overrides, albumDetails ->
        // Fetched album details fix names, track/disc numbers, year and genre; your own tag
        // edits are applied last so they always win
        val fixed = applyAlbumInfo(filterShortAudioSongs(songs, hideShort), albumDetails)
        applySongOverrides(fixed, overrides)
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val hiddenShortAudioCount: StateFlow<Int> = combine(_scannedSongs, hideShortAudio) { songs, hideShort ->
        if (!hideShort) 0 else songs.count { !it.isSample && it.durationMs < SHORT_AUDIO_DURATION_MS }
    }.flowOn(Dispatchers.Default).stateIn(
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
    }.flowOn(Dispatchers.Default).stateIn(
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
    }.flowOn(Dispatchers.Default).stateIn(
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
    }.flowOn(Dispatchers.Default).stateIn(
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
    }.flowOn(Dispatchers.Default).stateIn(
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
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val artists: StateFlow<List<ArtistGroup>> = allSongs
        .map(::groupSongsIntoArtists)
        .flowOn(Dispatchers.Default)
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

    val fadeSeconds: StateFlow<Int> = preferencesRepository.fadeSecondsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0,
        )

    val normalizeVolume: StateFlow<Boolean> = preferencesRepository.normalizeVolumeFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )

    fun setFadeSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.saveFadeSeconds(seconds) }
    }

    fun setNormalizeVolume(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.saveNormalizeVolume(enabled) }
    }

    private val lyricsReloadTick = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val rawLyricsState: StateFlow<LyricsUiState> = combine(
        playbackState.map { it.currentSong }.distinctUntilChangedBy { it?.id },
        lyricsFolderUri,
        fetchLyricsOnline,
        lyricsReloadTick,
    ) { song, folderUri, fetchOnline, _ ->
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

    /** Lyrics offset for the current song in ms (positive = lyrics appear later). */
    val currentLyricsOffsetMs: StateFlow<Long> = combine(
        playbackState.map { it.currentSong?.id }.distinctUntilChanged(),
        songOverrides,
    ) { songId, overrides ->
        songId?.let { overrides[it]?.lyricsOffsetMs } ?: 0L
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = 0L,
    )

    val lyricsState: StateFlow<LyricsUiState> = combine(rawLyricsState, currentLyricsOffsetMs) { raw, offset ->
        if (offset == 0L || raw.syncedLines.isEmpty()) {
            raw
        } else {
            raw.copy(
                syncedLines = raw.syncedLines.map { line ->
                    line.copy(timestampMs = (line.timestampMs + offset).coerceAtLeast(0L))
                },
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LyricsUiState(),
    )

    fun lyricsOffsetForSong(songId: String): Long =
        songOverrides.value[songId]?.lyricsOffsetMs ?: 0L

    fun setLyricsOffset(offsetMs: Long) {
        val songId = playbackState.value.currentSong?.id ?: return
        setLyricsOffsetForSong(songId, offsetMs)
    }

    fun setLyricsOffsetForSong(songId: String, offsetMs: Long) {
        viewModelScope.launch { extrasRepository.setLyricsOffset(songId, offsetMs) }
    }

    // ---------- Exact album details (iTunes / Apple Music catalogue) ----------

    /** Fetched details per album key. */
    val albumInfo: StateFlow<Map<String, AlbumInfo>> = albumInfoRepository.infoFlow

    private val _albumInfoSearch = MutableStateFlow(AlbumInfoSearchState())
    val albumInfoSearch: StateFlow<AlbumInfoSearchState> = _albumInfoSearch.asStateFlow()

    fun searchAlbumInfo(album: AlbumGroup, query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        _albumInfoSearch.value = AlbumInfoSearchState(albumKey = album.key, query = trimmed, isLoading = true)
        viewModelScope.launch {
            val mainArtist = album.artist.takeUnless { it.equals("Various Artists", ignoreCase = true) }
                ?: primaryArtistOf(album.songs)
                ?: ""
            val result = albumInfoRepository.search(
                queries = albumSearchQueries(trimmed, album.name, mainArtist),
                albumName = album.name,
                artist = mainArtist,
                localSongCount = album.songs.size,
            )
            // Ignore a late answer for a search that has since changed
            if (_albumInfoSearch.value.albumKey != album.key || _albumInfoSearch.value.query != trimmed) return@launch
            _albumInfoSearch.value = AlbumInfoSearchState(
                albumKey = album.key,
                query = trimmed,
                searched = true,
                results = result.getOrDefault(emptyList()),
                error = result.exceptionOrNull()?.message,
            )
        }
    }

    fun chooseAlbumInfo(albumKey: String, candidate: AlbumCandidate) {
        _albumInfoSearch.update { it.copy(applyingId = candidate.collectionId, error = null) }
        viewModelScope.launch {
            val result = albumInfoRepository.fetchAndSave(albumKey, candidate)
            if (result.isSuccess) {
                _albumInfoSearch.value = AlbumInfoSearchState()
                toast("Album details updated")
            } else {
                _albumInfoSearch.update {
                    it.copy(applyingId = null, error = result.exceptionOrNull()?.message ?: "Couldn't fetch the album")
                }
            }
        }
    }

    fun resetAlbumInfoSearch() {
        _albumInfoSearch.value = AlbumInfoSearchState()
    }

    fun clearAlbumInfo(albumKey: String) {
        viewModelScope.launch {
            albumInfoRepository.clear(albumKey)
            toast("Album details removed")
        }
    }

    private val _lyricsCandidates = MutableStateFlow<LyricsSearchState>(LyricsSearchState())
    val lyricsCandidates: StateFlow<LyricsSearchState> = _lyricsCandidates.asStateFlow()

    fun searchLyrics(query: String) {
        _lyricsCandidates.value = LyricsSearchState(query = query, isLoading = true)
        viewModelScope.launch {
            val results = extrasRepository.searchLyricsCandidates(query)
            _lyricsCandidates.value = LyricsSearchState(query = query, results = results, searched = true)
        }
    }

    fun chooseLyrics(candidate: LrcLibTrackDto) {
        val songId = playbackState.value.currentSong?.id ?: return
        chooseLyricsForSong(songId, candidate)
    }

    fun chooseLyricsForSong(songId: String, candidate: LrcLibTrackDto) {
        viewModelScope.launch {
            extrasRepository.chooseLyrics(songId, candidate)
            lyricsReloadTick.value += 1
            toast("Lyrics updated")
        }
    }

    // ---------- Tag editor ----------

    fun saveTagEdits(
        songId: String,
        title: String,
        artist: String,
        album: String,
        discNumber: Int?,
        trackNumber: Int?,
    ) {
        viewModelScope.launch {
            extrasRepository.saveTagEdits(songId, title, artist, album, discNumber, trackNumber)
            toast("Song info saved")
        }
    }

    // ---------- Online covers ----------

    val fetchOnlineCovers: StateFlow<Boolean> = preferencesRepository.fetchOnlineCoversFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = true,
        )

    val onlineArtwork: StateFlow<Map<String, String>> = extrasRepository.onlineArtworkFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyMap(),
        )

    fun setFetchOnlineCovers(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.saveFetchOnlineCovers(enabled) }
    }

    /** Called by artwork views when a song has no embedded cover. */
    private val onlineArtworkAttempted = java.util.Collections.synchronizedSet(HashSet<String>())

    /** Looks each album up online at most once per app session (offline used to retry on every scroll). */
    fun requestOnlineArtwork(song: Song) {
        if (song.isSample || !fetchOnlineCovers.value) return
        if (!onlineArtworkAttempted.add(LibraryExtrasRepository.albumArtworkKey(song))) return
        viewModelScope.launch(Dispatchers.IO) { extrasRepository.fetchOnlineArtwork(song) }
    }

    val sleepTimerRemaining: StateFlow<Long?> = playbackController.sleepTimerRemaining

    // ---------- Playlists (.m3u) and backup ----------

    fun exportPlaylist(uri: Uri, playlist: Playlist) {
        viewModelScope.launch {
            val songs = resolvePlaylistSongs(playlist, allSongs.value)
            runCatching { extrasRepository.exportPlaylistM3u(uri, playlist.name, songs) }
                .onSuccess { toast("Playlist exported") }
                .onFailure { toast("Could not export playlist") }
        }
    }

    fun importPlaylist(uri: Uri) {
        viewModelScope.launch {
            val count = runCatching { extrasRepository.importPlaylistM3u(uri, allSongs.value) }.getOrDefault(0)
            toast(if (count > 0) "Imported $count songs" else "No matching songs found in that file")
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching { extrasRepository.exportBackup(uri, favoriteIds.value, playlists.value) }
                .onSuccess { toast("Backup saved") }
                .onFailure { toast("Could not save backup") }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val ok = runCatching { extrasRepository.importBackup(uri) }.getOrDefault(false)
            toast(if (ok) "Backup restored" else "That file is not a Resonance backup")
        }
    }

    // ---------- Search ----------

    val recentSearches: StateFlow<List<String>> = preferencesRepository.recentSearchesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    fun addRecentSearch(query: String) {
        viewModelScope.launch { preferencesRepository.addRecentSearch(query) }
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch { preferencesRepository.removeRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { preferencesRepository.clearRecentSearches() }
    }

    // ---------- Song menu actions ----------

    fun skipToPreviousTrack() = playbackController.skipToPreviousTrack()

    fun setPlaybackPitch(pitch: Float) = playbackController.setPlaybackPitch(pitch)

    fun clearQueue() {
        playbackController.clearQueue()
        toast("Queue cleared")
    }

    fun clearUpcoming() {
        playbackController.clearUpcoming()
        toast("Up next cleared")
    }

    fun saveQueueAsPlaylist(name: String) {
        val songIds = playbackState.value.queue.map { it.id }
        if (songIds.isEmpty()) return
        viewModelScope.launch {
            val playlistId = musicRepository.createPlaylist(name)
            musicRepository.addSongsToPlaylist(playlistId, songIds)
            toast("Saved ${songIds.size} songs to \"$name\"")
        }
    }

    fun saveEditedLyrics(songId: String, text: String) {
        viewModelScope.launch {
            extrasRepository.saveEditedLyrics(songId, text)
            lyricsReloadTick.value += 1
            toast(if (text.isBlank()) "Lyrics edit removed" else "Lyrics saved")
        }
    }

    fun loadLyricsText(songId: String, onLoaded: (String) -> Unit) {
        viewModelScope.launch { onLoaded(extrasRepository.currentLyricsText(songId)) }
    }

    /** Folder the Songs tab should open (set by "Go to folder"). */
    private val _pendingFolder = MutableStateFlow<String?>(null)
    val pendingFolder: StateFlow<String?> = _pendingFolder.asStateFlow()

    fun openFolder(folderKey: String) {
        _pendingFolder.value = folderKey
    }

    fun consumePendingFolder() {
        _pendingFolder.value = null
    }

    /**
     * Deletes the song file. Android asks the user to confirm, so this hands back the system
     * prompt to show; [onSongDeleted] finishes the job once the user agrees.
     */
    fun requestDeleteSong(song: Song, launchPrompt: (IntentSender) -> Unit) {
        if (song.isSample) return
        viewModelScope.launch {
            val app = getApplication<Application>()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val request = MediaStore.createDeleteRequest(app.contentResolver, listOf(song.uri))
                launchPrompt(request.intentSender)
            } else {
                val deleted = withContext(Dispatchers.IO) {
                    try {
                        app.contentResolver.delete(song.uri, null, null) > 0
                    } catch (e: SecurityException) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                            withContext(Dispatchers.Main) { launchPrompt(e.userAction.actionIntent.intentSender) }
                        }
                        false
                    }
                }
                if (deleted) onSongDeleted(song)
            }
        }
    }

    fun onSongDeleted(song: Song) {
        val queueIndex = playbackState.value.queue.indexOfFirst { it.id == song.id }
        if (queueIndex >= 0) playbackController.removeQueueItem(queueIndex)
        toast("Deleted \"${song.title}\"")
        refreshLibrary(userInitiated = false)
    }

    // ---------- Crash log ----------

    fun readCrashLog(): String? = CrashLogger.read(getApplication<Application>())

    fun clearCrashLog() {
        CrashLogger.clear(getApplication<Application>())
        toast("Crash log cleared")
    }

    private fun toast(message: String) {
        Toast.makeText(getApplication<Application>(), message, Toast.LENGTH_SHORT).show()
    }

    // Declared before init: the library observer started in init uses them
    private val libraryCache = LibraryCache(application)
    @Volatile private var lastScannedMediaStoreVersion: String? = null
    private var probedSongIds: Set<String> = emptySet()
    private var startupLoaded = false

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
            lyricsState.collect { state ->
                val songId = state.songId
                if (!state.isLoading && !songId.isNullOrBlank()) {
                    WidgetUpdater.updateLyrics(
                        context = getApplication(),
                        songId = songId,
                        syncedLines = state.syncedLines,
                        plainLines = state.plainLines,
                    )
                }
            }
        }
        viewModelScope.launch {
            hasAudioPermission
                .flatMapLatest { granted ->
                    if (granted) {
                        musicRepository.observeMediaStoreAudioChanges()
                            .debounce(1_500L)
                    } else {
                        emptyFlow()
                    }
                }
                .collect {
                    // Many apps poke MediaStore; only rescan when its version really changed
                    val version = withContext(Dispatchers.IO) { libraryCache.currentMediaStoreVersion() }
                    if (version == null || version != lastScannedMediaStoreVersion) {
                        refreshLibrary(userInitiated = false)
                    }
                }
        }
    }


    fun onAudioPermissionStatusChanged(granted: Boolean) {
        val previouslyGranted = _hasAudioPermission.value
        _hasAudioPermission.value = granted
        if (!granted) return
        if (!startupLoaded) {
            startupLoaded = true
            loadLibraryAtStartup()
        } else if (!previouslyGranted || _scannedSongs.value.isEmpty()) {
            refreshLibrary(userInitiated = false)
        }
    }

    /**
     * Shows the saved library instantly, then rescans only if the phone's music changed while
     * the app was closed (Android 11+), or quietly in the background on older phones.
     */
    private fun loadLibraryAtStartup() {
        viewModelScope.launch {
            val snapshot = libraryCache.load()
            if (snapshot != null && _scannedSongs.value.isEmpty()) {
                _scannedSongs.value = snapshot.songs
                _isUsingSampleTracks.value = false
                probedSongIds = snapshot.probedIds
            }
            val currentVersion = withContext(Dispatchers.IO) { libraryCache.currentMediaStoreVersion() }
            val unchanged = snapshot != null && currentVersion != null && currentVersion == snapshot.mediaStoreVersion
            if (unchanged) lastScannedMediaStoreVersion = currentVersion
            if (!unchanged) refreshLibrary(userInitiated = false)
        }
    }

    fun refreshLibrary(userInitiated: Boolean = true) {
        viewModelScope.launch {
            _isScanning.value = true
            if (userInitiated) {
                _isPullRefreshing.value = true
            }
            try {
                val previous = if (_isUsingSampleTracks.value) emptyList() else _scannedSongs.value
                val result = musicRepository.scanLibrary(previous, probedSongIds)
                _scannedSongs.value = result.songs
                _isUsingSampleTracks.value = result.isUsingSampleTracks
                probedSongIds = result.probedIds
                if (!result.isUsingSampleTracks) {
                    val version = withContext(Dispatchers.IO) { libraryCache.currentMediaStoreVersion() }
                    lastScannedMediaStoreVersion = version
                    libraryCache.save(
                        songs = result.songs,
                        probedIds = result.probedIds,
                        mediaStoreVersion = version,
                    )
                }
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
            val wasFavorite = songId in favoriteIds.value
            musicRepository.toggleFavorite(songId)
            WidgetUpdater.updateFavorite(getApplication(), songId, !wasFavorite)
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
