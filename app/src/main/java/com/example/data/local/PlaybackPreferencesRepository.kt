package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
)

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
        val HIDE_SHORT_AUDIO = booleanPreferencesKey("hide_short_audio")
    }

    val sortPreferencesFlow: Flow<LibrarySortPreferences> = context.dataStore.data.map { prefs ->
        val sortOption = prefs[Keys.SORT_OPTION]?.let { name ->
            SortOption.entries.firstOrNull { it.name == name }
        } ?: SortOption.TITLE
        val ascending = prefs[Keys.SORT_ASCENDING] ?: true
        LibrarySortPreferences(sortOption = sortOption, sortAscending = ascending)
    }

    val hideShortAudioFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.HIDE_SHORT_AUDIO] ?: true
    }

    suspend fun getPlaybackState(): PlaybackPersistenceState {
        val prefs = context.dataStore.data.first()
        val queueRaw = prefs[Keys.LAST_QUEUE_IDS].orEmpty()
        val queueIds = if (queueRaw.isBlank()) emptyList() else queueRaw.split("|")
        val repeatMode = prefs[Keys.REPEAT_MODE]?.let { name ->
            RepeatModeOption.entries.firstOrNull { it.name == name }
        } ?: RepeatModeOption.OFF
        return PlaybackPersistenceState(
            lastSongId = prefs[Keys.LAST_SONG_ID],
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            lastQueueIds = queueIds,
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            repeatMode = repeatMode,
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
}
