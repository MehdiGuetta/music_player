package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ResonanceDatabase
import com.example.data.repository.MusicRepository
import com.example.playback.PlayHistoryTracker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayHistoryTest {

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
    fun `play history tracker records play only after 30 seconds of active listening`() {
        var fakeClockMs = 1_000L
        val recordedPlays = mutableListOf<String>()
        val tracker = PlayHistoryTracker(
            thresholdMs = 30_000L,
            elapsedRealtimeMs = { fakeClockMs },
            onRecordPlay = { recordedPlays.add(it) },
        )

        tracker.onTrackChanged(songId = "song_1", isPlaying = true)
        fakeClockMs += 20_000L
        tracker.tick()
        assertTrue(recordedPlays.isEmpty())

        // Pause for 15s (should not advance listening time)
        tracker.onIsPlayingChanged(isPlaying = false, songId = "song_1")
        fakeClockMs += 15_000L
        tracker.tick()
        assertTrue(recordedPlays.isEmpty())

        // Resume and listen 9s (29s total -> still not counted)
        tracker.onIsPlayingChanged(isPlaying = true, songId = "song_1")
        fakeClockMs += 9_000L
        tracker.tick()
        assertTrue(recordedPlays.isEmpty())

        // Listen 1 more second (30s total -> recorded once!)
        fakeClockMs += 1_000L
        tracker.tick()
        assertEquals(listOf("song_1"), recordedPlays)

        // Continuing to listen does not double-count the same play
        fakeClockMs += 30_000L
        tracker.tick()
        assertEquals(listOf("song_1"), recordedPlays)

        // Switching or replaying resets the 30s counter
        tracker.onTrackChanged(songId = "song_1", isPlaying = true)
        fakeClockMs += 30_000L
        tracker.tick()
        assertEquals(listOf("song_1", "song_1"), recordedPlays)
    }

    @Test
    fun `room play history orders recently played and most played and clears cleanly`() = runTest {
        val dao = database.musicDao()

        dao.recordSongPlay("song_a", playedAt = 1_000L)
        dao.recordSongPlay("song_b", playedAt = 2_000L)
        dao.recordSongPlay("song_a", playedAt = 3_000L)
        dao.recordSongPlay("song_c", playedAt = 4_000L)

        val recent = repository.recentlyPlayedFlow.first()
        assertEquals(listOf("song_c", "song_a", "song_b"), recent.map { it.songId })

        val most = repository.mostPlayedFlow.first()
        assertEquals("song_a", most.first().songId)
        assertEquals(2, most.first().playCount)
        assertEquals(listOf("song_a", "song_c", "song_b"), most.map { it.songId })

        repository.clearPlayHistory()
        assertTrue(repository.recentlyPlayedFlow.first().isEmpty())
        assertTrue(repository.mostPlayedFlow.first().isEmpty())
    }
}
