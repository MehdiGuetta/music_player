package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ResonanceDatabase
import com.example.data.repository.MusicRepository
import com.example.ui.components.formatDuration
import com.example.ui.components.formatSleepTimerRemaining
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: ResonanceDatabase
    private lateinit var repository: MusicRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, ResonanceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = MusicRepository(context, database.musicDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app name matches Resonance`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("Resonance", appName)
    }

    @Test
    fun `sample tracks fallback provides 4 bundled tracks when MediaStore is empty`() = runTest {
        val result = repository.scanLibrary()
        assertTrue(result.isUsingSampleTracks)
        assertEquals(4, result.songs.size)
        assertTrue(result.songs.all { it.isSample })
    }

    @Test
    fun `favorites and playlists persist in Room`() = runTest {
        repository.toggleFavorite("sample_midnight_drift")
        assertTrue(repository.favoriteIdsFlow.first().contains("sample_midnight_drift"))

        repository.toggleFavorite("sample_midnight_drift")
        assertFalse(repository.favoriteIdsFlow.first().contains("sample_midnight_drift"))

        val playlistId = repository.createPlaylist("Focus Flow")
        repository.addSongsToPlaylist(playlistId, listOf("sample_midnight_drift", "sample_amber_solstice"))
        val playlists = repository.playlistsFlow.first()
        assertEquals(1, playlists.size)
        assertEquals("Focus Flow", playlists.first().name)
        assertEquals(2, playlists.first().songIds.size)

        repository.renamePlaylist(playlistId, "Deep Focus")
        assertEquals("Deep Focus", repository.playlistsFlow.first().first().name)

        repository.removeSongFromPlaylist(playlistId, "sample_midnight_drift")
        assertEquals(listOf("sample_amber_solstice"), repository.playlistsFlow.first().first().songIds)

        repository.deletePlaylist(playlistId)
        assertTrue(repository.playlistsFlow.first().isEmpty())
    }

    @Test
    fun `duration and sleep timer formatting`() {
        assertEquals("0:42", formatDuration(42_000L))
        assertEquals("3:05", formatDuration(185_000L))
        assertEquals("15:00", formatSleepTimerRemaining(900_000L))
    }
}
