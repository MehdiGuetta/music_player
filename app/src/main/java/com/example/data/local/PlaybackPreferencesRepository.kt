package com.example.data.local

import kotlinx.coroutines.flow.distinctUntilChanged
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.RepeatModeOption
import com.example.data.model.SortOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "resonance_prefs")

data class PlaybackPersistenceState(
    val lastSongId: String? = null,
    val lastPositionMs: Long = 0L,
    val lastQueueIds: List<String> = emptyList(),
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val playbackSpeed: Float = 1.0f,
)

data class EqualizerPreferences(
    val enabled: Boolean = false,
    val presetIndex: Int = -1,
    val bandLevelsMb: List<Int> = emptyList(),
    val bassBoostStrength: Int = 0,
)

@Immutable
data class LibrarySortPreferences(
    val sortOption: SortOption = SortOption.TITLE,
    val sortAscending: Boolean = true,
)

class PlaybackPreferencesRepository(private val context: Context) {

    private object Keys {
        val LAST_SONG_ID = stringPreferencesKey("last_song_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val LAST_QUEUE_IDS = stringPreferencesKey("last_queue_ids")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val SORT_ASCENDING = booleanPreferencesKey("sort_ascending")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val HIDE_SHORT_AUDIO = booleanPreferencesKey("hide_short_audio")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_INDEX = intPreferencesKey("eq_preset_index")
        val EQ_BAND_LEVELS_MB = stringPreferencesKey("eq_band_levels_mb")
        val BASS_BOOST_STRENGTH = intPreferencesKey("bass_boost_strength")
        val FETCH_LYRICS_ONLINE = booleanPreferencesKey("fetch_lyrics_online")
        val LYRICS_FOLDER_URI = stringPreferencesKey("lyrics_folder_uri")
        val FADE_SECONDS = intPreferencesKey("fade_seconds")
        val NORMALIZE_VOLUME = booleanPreferencesKey("normalize_volume")
        val FETCH_ONLINE_COVERS = booleanPreferencesKey("fetch_online_covers")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
    }

    val recentSearchesFlow: Flow<List<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.RECENT_SEARCHES].orEmpty().split('\n').filter { it.isNotBlank() }
    }.distinctUntilChanged()

    suspend fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES].orEmpty().split('\n').filter { it.isNotBlank() }
            val updated = (listOf(trimmed) + current.filterNot { it.equals(trimmed, ignoreCase = true) }).take(12)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString("\n")
        }
    }

    suspend fun removeRecentSearch(query: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES].orEmpty().split('\n').filter { it.isNotBlank() }
            prefs[Keys.RECENT_SEARCHES] = current.filterNot { it == query }.joinToString("\n")
        }
    }

    suspend fun clearRecentSearches() {
        context.dataStore.edit { prefs -> prefs.remove(Keys.RECENT_SEARCHES) }
    }

    val fetchOnlineCoversFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.FETCH_ONLINE_COVERS] ?: true
    }.distinctUntilChanged()

    suspend fun saveFetchOnlineCovers(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FETCH_ONLINE_COVERS] = enabled
        }
    }

    val fadeSecondsFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[Keys.FADE_SECONDS] ?: 0).coerceIn(0, 12)
    }.distinctUntilChanged()

    val normalizeVolumeFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.NORMALIZE_VOLUME] ?: false
    }.distinctUntilChanged()

    suspend fun saveFadeSeconds(seconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FADE_SECONDS] = seconds.coerceIn(0, 12)
        }
    }

    suspend fun saveNormalizeVolume(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NORMALIZE_VOLUME] = enabled
        }
    }

    val sortPreferencesFlow: Flow<LibrarySortPreferences> = context.dataStore.data.map { prefs ->
        val sortOption = prefs[Keys.SORT_OPTION]?.let { name ->
            SortOption.entries.firstOrNull { it.name == name }
        } ?: SortOption.TITLE
        val ascending = prefs[Keys.SORT_ASCENDING] ?: true
        LibrarySortPreferences(sortOption = sortOption, sortAscending = ascending)
    }.distinctUntilChanged()

    val hideShortAudioFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.HIDE_SHORT_AUDIO] ?: true
    }.distinctUntilChanged()

    val equalizerPreferencesFlow: Flow<EqualizerPreferences> = context.dataStore.data.map { prefs ->
        prefs.toEqualizerPreferences()
    }.distinctUntilChanged()

    val fetchLyricsOnlineFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.FETCH_LYRICS_ONLINE] ?: true
    }.distinctUntilChanged()

    val lyricsFolderUriFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.LYRICS_FOLDER_URI]?.takeIf { it.isNotBlank() }
    }.distinctUntilChanged()

    suspend fun getEqualizerPreferences(): EqualizerPreferences {
        return context.dataStore.data.first().toEqualizerPreferences()
    }

    suspend fun getPlaybackState(): PlaybackPersistenceState {
        val prefs = context.dataStore.data.first()
        val queueRaw = prefs[Keys.LAST_QUEUE_IDS].orEmpty()
        val queueIds = if (queueRaw.isBlank()) emptyList() else queueRaw.split("|")
        val repeatMode = prefs[Keys.REPEAT_MODE]?.let { name ->
            RepeatModeOption.entries.firstOrNull { it.name == name }
        } ?: RepeatModeOption.OFF
        val playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f)
        return PlaybackPersistenceState(
            lastSongId = prefs[Keys.LAST_SONG_ID],
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            lastQueueIds = queueIds,
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            repeatMode = repeatMode,
            playbackSpeed = playbackSpeed,
        )
    }

    suspend fun saveLastPlayed(
        songId: String,
        positionMs: Long,
        queueIds: List<String>,
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SONG_ID] = songId
            prefs[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
            if (queueIds.isNotEmpty()) {
                prefs[Keys.LAST_QUEUE_IDS] = queueIds.joinToString("|")
            }
        }
    }

    suspend fun saveLastPosition(positionMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun saveShuffleEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHUFFLE_ENABLED] = enabled
        }
    }

    suspend fun saveRepeatMode(mode: RepeatModeOption) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REPEAT_MODE] = mode.name
        }
    }

    suspend fun savePlaybackSpeed(speed: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f)
        }
    }

    suspend fun saveSortPreferences(option: SortOption, ascending: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SORT_OPTION] = option.name
            prefs[Keys.SORT_ASCENDING] = ascending
        }
    }

    suspend fun saveHideShortAudio(hide: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HIDE_SHORT_AUDIO] = hide
        }
    }

    suspend fun saveEqualizerPreferences(eqPrefs: EqualizerPreferences) {
        context.dataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = eqPrefs.enabled
            prefs[Keys.EQ_PRESET_INDEX] = eqPrefs.presetIndex
            prefs[Keys.EQ_BAND_LEVELS_MB] = eqPrefs.bandLevelsMb.joinToString("|")
            prefs[Keys.BASS_BOOST_STRENGTH] = eqPrefs.bassBoostStrength.coerceIn(0, 1000)
        }
    }

    suspend fun saveFetchLyricsOnline(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FETCH_LYRICS_ONLINE] = enabled
        }
    }

    suspend fun saveLyricsFolderUri(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri.isNullOrBlank()) {
                prefs.remove(Keys.LYRICS_FOLDER_URI)
            } else {
                prefs[Keys.LYRICS_FOLDER_URI] = uri
            }
        }
    }

    private fun Preferences.toEqualizerPreferences(): EqualizerPreferences {
        val rawBands = this[Keys.EQ_BAND_LEVELS_MB].orEmpty()
        val parsedBands = if (rawBands.isBlank()) {
            emptyList()
        } else {
            rawBands.split("|").mapNotNull { it.toIntOrNull() }
        }
        return EqualizerPreferences(
            enabled = this[Keys.EQ_ENABLED] ?: false,
            presetIndex = this[Keys.EQ_PRESET_INDEX] ?: -1,
            bandLevelsMb = parsedBands,
            bassBoostStrength = (this[Keys.BASS_BOOST_STRENGTH] ?: 0).coerceIn(0, 1000),
        )
    }
}
