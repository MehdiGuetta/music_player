package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ResonanceDatabase
import com.example.data.model.LrcParser
import com.example.data.model.Song
import com.example.data.remote.LrcLibClient
import com.example.data.repository.MusicRepository
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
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
class LrcLyricsTest {

    private lateinit var context: Context
    private lateinit var database: ResonanceDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, ResonanceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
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
    fun `loadLyricsForSong finds sibling lrc file, caches it, and returns empty when missing offline`() = runTest {
        val repository = MusicRepository(context, database.musicDao())
        val tempDir = File(context.cacheDir, "lyrics_test_${System.currentTimeMillis()}").apply {
            mkdirs()
        }
        try {
            val audioFile = File(tempDir, "midnight_song.mp3").apply { createNewFile() }
            File(tempDir, "midnight_song.lrc").apply {
                writeText("[00:05.00]Hello world\n[00:10.00]Second verse")
            }

            val songWithLyrics = sampleSong(
                id = "test_1",
                file = audioFile,
            )

            val parsed = repository.loadLyricsForSong(songWithLyrics, fetchOnline = false)
            assertTrue(parsed.isSynced)
            assertEquals(2, parsed.syncedLines.size)
            assertEquals("Hello world", parsed.syncedLines[0].text)
            assertEquals(5_000L, parsed.syncedLines[0].timestampMs)

            val missingSong = sampleSong(
                id = "test_missing",
                file = File(tempDir, "missing_song.mp3").apply { createNewFile() },
            )
            val missing = repository.loadLyricsForSong(missingSong, fetchOnline = false)
            assertFalse(missing.hasLyrics)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `lrclib api get prefers syncedLyrics, caches in Room, and works offline on second load`() = runTest {
        val callCount = AtomicInteger(0)
        val recordedUrls = mutableListOf<String>()
        val client = mockLrcLibClient { request ->
            callCount.incrementAndGet()
            recordedUrls.add(request.url.toString())
            jsonResponse(
                request = request,
                code = 200,
                body = """
                    {
                      "id": 1,
                      "trackName": "Starlight",
                      "artistName": "Luna",
                      "albumName": "Nocturne",
                      "duration": 185,
                      "syncedLyrics": "[00:04.00]Line one\n[00:08.00]Line two",
                      "plainLyrics": "Plain one\nPlain two"
                    }
                """.trimIndent(),
            )
        }
        val repository = MusicRepository(context, database.musicDao(), client)
        val song = sampleSong(id = "online_synced", durationMs = 185_400L)

        val first = repository.loadLyricsForSong(song, fetchOnline = true, nowMs = 1_000L)
        assertTrue(first.isSynced)
        assertEquals(2, first.syncedLines.size)
        assertEquals("Line one", first.syncedLines[0].text)
        assertEquals(1, callCount.get())
        assertTrue(recordedUrls.single().contains("/api/get"))
        assertTrue(recordedUrls.single().contains("duration=185"))

        // Second call hits Room cache with zero network requests even if fetchOnline=false
        val second = repository.loadLyricsForSong(song, fetchOnline = false, nowMs = 2_000L)
        assertTrue(second.isSynced)
        assertEquals("Line two", second.syncedLines[1].text)
        assertEquals(1, callCount.get())
    }

    @Test
    fun `lrclib falls back to search when get returns 404 and uses plainLyrics when unsynced`() = runTest {
        val callCount = AtomicInteger(0)
        val client = mockLrcLibClient { request ->
            callCount.incrementAndGet()
            if (request.url.encodedPath.endsWith("/api/get")) {
                jsonResponse(request, 404, """{"message":"Not found"}""")
            } else {
                jsonResponse(
                    request = request,
                    code = 200,
                    body = """
                        [
                          {
                            "id": 10,
                            "trackName": "Starlight",
                            "duration": 180,
                            "plainLyrics": "Verse one\n\nChorus line"
                          }
                        ]
                    """.trimIndent(),
                )
            }
        }
        val repository = MusicRepository(context, database.musicDao(), client)
        val song = sampleSong(id = "search_plain", durationMs = 180_000L)

        val first = repository.loadLyricsForSong(song, fetchOnline = true, nowMs = 10_000L)
        assertFalse(first.isSynced)
        assertTrue(first.hasLyrics)
        assertEquals(listOf("Verse one", "", "Chorus line"), first.plainLines)
        assertEquals(2, callCount.get())

        // Subsequent call served immediately from Room cache
        val second = repository.loadLyricsForSong(song, fetchOnline = true, nowMs = 20_000L)
        assertEquals(listOf("Verse one", "", "Chorus line"), second.plainLines)
        assertEquals(2, callCount.get())
    }

    @Test
    fun `not found result is cached in Room and retried only after 7 days`() = runTest {
        val callCount = AtomicInteger(0)
        var shouldFindOnRetry = false
        val client = mockLrcLibClient { request ->
            callCount.incrementAndGet()
            if (!shouldFindOnRetry) {
                jsonResponse(request, 404, if (request.url.encodedPath.endsWith("/api/get")) "{}" else "[]")
            } else {
                jsonResponse(
                    request = request,
                    code = 200,
                    body = """{"syncedLyrics":"[00:01.00]Found later"}""",
                )
            }
        }
        val repository = MusicRepository(context, database.musicDao(), client)
        val song = sampleSong(id = "not_found_ttl")
        val dayMs = 24L * 60L * 60L * 1000L
        val t0 = 1_700_000_000_000L

        val initial = repository.loadLyricsForSong(song, fetchOnline = true, nowMs = t0)
        assertFalse(initial.hasLyrics)
        val initialCalls = callCount.get()
        assertEquals(2, initialCalls) // /api/get + /api/search

        // Within 7 days: cached NOT_FOUND skips network completely
        shouldFindOnRetry = true
        val withinTtl = repository.loadLyricsForSong(song, fetchOnline = true, nowMs = t0 + 6 * dayMs)
        assertFalse(withinTtl.hasLyrics)
        assertEquals(initialCalls, callCount.get())

        // After 7 days: retries LRCLIB and caches newly found lyrics
        val afterTtl = repository.loadLyricsForSong(song, fetchOnline = true, nowMs = t0 + 8 * dayMs)
        assertTrue(afterTtl.isSynced)
        assertEquals("Found later", afterTtl.syncedLines.single().text)
        assertEquals(initialCalls + 1, callCount.get())
    }

    @Test
    fun `network error does not cache not found so next playback can retry`() = runTest {
        val callCount = AtomicInteger(0)
        var failNetwork = true
        val client = mockLrcLibClient { request ->
            callCount.incrementAndGet()
            if (failNetwork) {
                throw IOException("Offline")
            }
            jsonResponse(
                request = request,
                code = 200,
                body = """{"plainLyrics":"Recovered lyrics"}""",
            )
        }
        val repository = MusicRepository(context, database.musicDao(), client)
        val song = sampleSong(id = "network_retry")

        val offlineResult = repository.loadLyricsForSong(song, fetchOnline = true, nowMs = 1_000L)
        assertFalse(offlineResult.hasLyrics)
        assertEquals(1, callCount.get())

        failNetwork = false
        val onlineResult = repository.loadLyricsForSong(song, fetchOnline = true, nowMs = 2_000L)
        assertEquals(listOf("Recovered lyrics"), onlineResult.plainLines)
        assertEquals(2, callCount.get())
    }

    private fun sampleSong(
        id: String,
        durationMs: Long = 180_000L,
        file: File? = null,
    ): Song = Song(
        id = id,
        title = "Starlight",
        artist = "Luna",
        album = "Nocturne",
        durationMs = durationMs,
        dateAddedSec = 100L,
        uri = file?.let { Uri.fromFile(it) } ?: Uri.parse("content://media/external/audio/media/$id"),
        artworkUri = null,
        filePath = file?.absolutePath,
    )

    private fun mockLrcLibClient(handler: (Request) -> Response): LrcLibClient {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain -> handler(chain.request()) })
            .build()
        return LrcLibClient(
            baseUrl = "https://lrclib.net".toHttpUrl(),
            client = okHttp,
        )
    }

    private fun jsonResponse(request: Request, code: Int, body: String): Response {
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "Error")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }
}
