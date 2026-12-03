package com.example

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.MediaStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PlaybackPreferencesRepository
import com.example.data.local.ResonanceDatabase
import com.example.data.model.Song
import com.example.data.model.TrackTag
import com.example.data.model.filterShortAudioSongs
import com.example.data.model.groupSongsIntoAlbums
import com.example.data.model.groupSongsIntoArtists
import com.example.data.model.parseMediaStoreTrack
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
import org.robolectric.shadows.ShadowContentResolver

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

    @Test
    fun `songs group accurately into albums and artists`() {
        val sampleSongs = listOf(
            Song(
                id = "1",
                title = "Beta",
                artist = "Artist One",
                album = "Night Sky",
                durationMs = 120_000L,
                dateAddedSec = 100L,
                uri = Uri.EMPTY,
                artworkUri = null,
            ),
            Song(
                id = "2",
                title = "Alpha",
                artist = "Artist Two",
                album = "Night Sky",
                durationMs = 140_000L,
                dateAddedSec = 200L,
                uri = Uri.EMPTY,
                artworkUri = null,
            ),
            Song(
                id = "3",
                title = "Gamma",
                artist = "Artist One",
                album = "Dawn",
                durationMs = 150_000L,
                dateAddedSec = 300L,
                uri = Uri.EMPTY,
                artworkUri = null,
            ),
        )

        val albums = groupSongsIntoAlbums(sampleSongs)
        assertEquals(2, albums.size)
        assertEquals("Dawn", albums[0].name)
        assertEquals("Artist One", albums[0].artist)
        assertEquals("Night Sky", albums[1].name)
        assertEquals("Various Artists", albums[1].artist)
        assertEquals(listOf("Alpha", "Beta"), albums[1].songs.map { it.title })

        val artists = groupSongsIntoArtists(sampleSongs)
        assertEquals(2, artists.size)
        assertEquals("Artist One", artists[0].name)
        assertEquals(2, artists[0].songs.size)
        assertEquals("Artist Two", artists[1].name)
        assertEquals(1, artists[1].songs.size)
    }

    @Test
    fun `short audio filter hides device tracks under 60 seconds while keeping samples`() = runTest {
        val mixedSongs = listOf(
            Song(
                id = "short_device",
                title = "Voice Note",
                artist = "Me",
                album = "Recordings",
                durationMs = 25_000L,
                dateAddedSec = 100L,
                uri = Uri.EMPTY,
                artworkUri = null,
                isSample = false,
            ),
            Song(
                id = "exact_60s_device",
                title = "One Minute Track",
                artist = "Band",
                album = "LP",
                durationMs = 60_000L,
                dateAddedSec = 200L,
                uri = Uri.EMPTY,
                artworkUri = null,
                isSample = false,
            ),
            Song(
                id = "sample_short",
                title = "Midnight Drift",
                artist = "Luna",
                album = "Sessions",
                durationMs = 36_000L,
                dateAddedSec = 300L,
                uri = Uri.EMPTY,
                artworkUri = null,
                isSample = true,
            ),
        )

        val hidden = filterShortAudioSongs(mixedSongs, hideShortAudio = true)
        assertEquals(listOf("exact_60s_device", "sample_short"), hidden.map { it.id })

        val shown = filterShortAudioSongs(mixedSongs, hideShortAudio = false)
        assertEquals(3, shown.size)

        val prefsRepo = PlaybackPreferencesRepository(context)
        assertTrue(prefsRepo.hideShortAudioFlow.first())
        prefsRepo.saveHideShortAudio(false)
        assertFalse(prefsRepo.hideShortAudioFlow.first())
    }

    @Test
    fun `parseMediaStoreTrack extracts disc and track numbers`() {
        assertEquals(TrackTag(discNumber = 1, trackNumber = 1), parseMediaStoreTrack(1001))
        assertEquals(TrackTag(discNumber = 2, trackNumber = 12), parseMediaStoreTrack(2012))
        assertEquals(TrackTag(discNumber = null, trackNumber = 7), parseMediaStoreTrack(7))
        assertEquals(TrackTag(discNumber = 1, trackNumber = null), parseMediaStoreTrack(1000))
        assertEquals(TrackTag(discNumber = null, trackNumber = null), parseMediaStoreTrack(0))
        assertEquals(TrackTag(discNumber = null, trackNumber = null), parseMediaStoreTrack(-1))
    }

    @Test
    fun `album songs sort by disc then track then title with untagged songs last`() {
        fun song(id: String, title: String, disc: Int?, track: Int?) = Song(
            id = id,
            title = title,
            artist = "Artist",
            album = "Double LP",
            durationMs = 180_000L,
            dateAddedSec = 100L,
            uri = Uri.EMPTY,
            artworkUri = null,
            trackNumber = track,
            discNumber = disc,
        )

        val input = listOf(
            song("d2t1", "Disc Two Opener", disc = 2, track = 1),
            song("untagged_z", "Zeta Bonus", disc = null, track = null),
            song("d1t2_b", "Beta", disc = 1, track = 2),
            song("untagged_a", "Alpha Bonus", disc = null, track = null),
            song("d1t1", "Overture", disc = 1, track = 1),
            song("d1t2_a", "Aardvark", disc = 1, track = 2),
            song("d1t10", "Finale", disc = 1, track = 10),
        )

        val album = groupSongsIntoAlbums(input).single()
        assertEquals(
            listOf("d1t1", "d1t2_a", "d1t2_b", "d1t10", "d2t1", "untagged_a", "untagged_z"),
            album.songs.map { it.id },
        )
        assertEquals(1, album.songs.first().trackNumber)
    }

    @Test
    fun `scanLibrary reads TRACK column from MediaStore and sorts album starting at track 1`() = runTest {
        val provider = object : ContentProvider() {
            override fun onCreate(): Boolean = true
            override fun query(
                uri: Uri,
                projection: Array<out String>?,
                selection: String?,
                selectionArgs: Array<out String>?,
                sortOrder: String?,
            ): Cursor {
                val cols = projection ?: arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.ALBUM,
                    MediaStore.Audio.Media.ALBUM_ID,
                    MediaStore.Audio.Media.DURATION,
                    MediaStore.Audio.Media.DATE_ADDED,
                    MediaStore.Audio.Media.TRACK,
                )
                val cursor = MatrixCursor(cols)
                fun addRow(id: Long, title: String, track: Int) {
                    val row = cols.map<String, Any?> { col ->
                        when (col) {
                            MediaStore.Audio.Media._ID -> id
                            MediaStore.Audio.Media.TITLE -> title
                            MediaStore.Audio.Media.ARTIST -> "Band"
                            MediaStore.Audio.Media.ALBUM -> "Anthology"
                            MediaStore.Audio.Media.ALBUM_ID -> 10L
                            MediaStore.Audio.Media.DURATION -> 200_000L
                            MediaStore.Audio.Media.DATE_ADDED -> 1_700_000_000L
                            MediaStore.Audio.Media.TRACK -> track
                            else -> null
                        }
                    }.toTypedArray()
                    cursor.addRow(row)
                }
                addRow(1L, "Track Two Disc Two", 2002)
                addRow(2L, "Hidden Track", 0)
                addRow(3L, "Opening Track", 1001)
                return cursor
            }

            override fun getType(uri: Uri): String? = null
            override fun insert(uri: Uri, values: ContentValues?): Uri? = null
            override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
            override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
        }
        provider.onCreate()
        ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, provider)

        val result = repository.scanLibrary()
        assertFalse(result.isUsingSampleTracks)
        val album = groupSongsIntoAlbums(result.songs).single()
        assertEquals(listOf("Opening Track", "Track Two Disc Two", "Hidden Track"), album.songs.map { it.title })
        assertEquals(1, album.songs[0].discNumber)
        assertEquals(1, album.songs[0].trackNumber)
        assertEquals(2, album.songs[1].discNumber)
        assertEquals(2, album.songs[1].trackNumber)
        assertEquals(null, album.songs[2].trackNumber)
    }
}
