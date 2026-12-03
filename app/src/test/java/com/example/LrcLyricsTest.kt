package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ResonanceDatabase
import com.example.data.model.LrcParser
import com.example.data.model.Song
import com.example.data.repository.MusicRepository
import java.io.File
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
class LrcLyricsTest {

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
    fun `lrc parser handles bom, multiple timestamps, metadata, and active line lookup`() {
        val rawLrc = "\uFEFF" + """
            [ti:Starlight]
            [ar:Resonance]
            [00:12.50]First line
            [00:25.00][01:05.25]Chorus line
            [00:40.00]
            [00:42.100]Bridge line
        """.trimIndent()

        val lines = LrcParser.parse(rawLrc)
        assertEquals(4, lines.size)
        assertEquals(12_500L, lines[0].timestampMs)
        assertEquals("First line", lines[0].text)
        assertEquals(25_000L, lines[1].timestampMs)
        assertEquals("Chorus line", lines[1].text)
        assertEquals(42_100L, lines[2].timestampMs)
        assertEquals("Bridge line", lines[2].text)
        assertEquals(65_250L, lines[3].timestampMs)
        assertEquals("Chorus line", lines[3].text)

        assertEquals(-1, LrcParser.findActiveLineIndex(lines, 5_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 12_500L))
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 24_999L))
        assertEquals(1, LrcParser.findActiveLineIndex(lines, 30_000L))
        assertEquals(2, LrcParser.findActiveLineIndex(lines, 50_000L))
        assertEquals(3, LrcParser.findActiveLineIndex(lines, 70_000L))
    }

    @Test
    fun `loadLyricsForSong finds sibling lrc file next to audio file and returns empty when missing`() = runTest {
        val tempDir = File(context.cacheDir, "lyrics_test_${System.currentTimeMillis()}").apply {
            mkdirs()
        }
        try {
            val audioFile = File(tempDir, "midnight_song.mp3").apply { createNewFile() }
            val lrcFile = File(tempDir, "midnight_song.lrc").apply {
                writeText("[00:05.00]Hello world\n[00:10.00]Second verse")
            }

            val songWithLyrics = Song(
                id = "test_1",
                title = "Midnight Song",
                artist = "Artist",
                album = "Album",
                durationMs = 120_000L,
                dateAddedSec = 100L,
                uri = Uri.fromFile(audioFile),
                artworkUri = null,
                filePath = audioFile.absolutePath,
            )

            val parsed = repository.loadLyricsForSong(songWithLyrics)
            assertEquals(2, parsed.size)
            assertEquals("Hello world", parsed[0].text)
            assertEquals(5_000L, parsed[0].timestampMs)

            lrcFile.delete()
            val missing = repository.loadLyricsForSong(songWithLyrics)
            assertTrue(missing.isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
