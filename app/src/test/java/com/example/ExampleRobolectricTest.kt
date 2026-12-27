package com.example

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.MediaStore
import android.view.View
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.height
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PlaybackPreferencesRepository
import com.example.data.local.ResonanceDatabase
import com.example.data.model.Song
import com.example.data.model.TrackTag
import com.example.data.model.filterShortAudioSongs
import com.example.data.model.groupSongsIntoAlbums
import com.example.data.model.groupSongsIntoArtists
import com.example.data.model.parseMediaStoreDiscNumber
import com.example.data.model.parseMediaStoreTrack
import com.example.data.repository.MusicRepository
import com.example.playback.ClipExporter
import com.example.playback.PlaybackPositionState
import com.example.playback.StoryPainter
import com.example.playback.StoryStyle
import com.example.ui.LyricsUiState
import com.example.ui.components.ClipShareSheet
import com.example.ui.components.FullScreenLyrics
import com.example.ui.components.LocalOpenSongMenu
import com.example.ui.components.LyricsPreviewCard
import com.example.ui.components.SongRowItem
import com.example.ui.components.formatDuration
import com.example.ui.components.formatLrcTimestamp
import com.example.ui.components.formatSleepTimerRemaining
import com.example.ui.components.shiftLrcTimestamps
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SearchTab
import com.example.ui.theme.ResonanceTheme
import com.example.data.model.LyricLine
import com.example.widget.LyricsWidgetProvider
import com.example.widget.NowPlayingWidgetProvider
import com.example.widget.SquarePlayerWidgetProvider
import com.example.widget.WidePlayerWidgetProvider
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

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

    @Test
    fun `parseMediaStoreDiscNumber parses slash format and ignores invalid values`() {
        assertEquals(1, parseMediaStoreDiscNumber("1/2"))
        assertEquals(2, parseMediaStoreDiscNumber("2/2"))
        assertEquals(3, parseMediaStoreDiscNumber(" 03 / 04 "))
        assertEquals(2, parseMediaStoreDiscNumber("2"))
        assertEquals(1, parseMediaStoreDiscNumber("Disc 1/2"))
        assertEquals(2, parseMediaStoreDiscNumber("CD 2"))
        assertEquals(1, parseMediaStoreDiscNumber("1 of 2"))
        assertNull(parseMediaStoreDiscNumber("0/2"))
        assertNull(parseMediaStoreDiscNumber("0"))
        assertNull(parseMediaStoreDiscNumber(""))
        assertNull(parseMediaStoreDiscNumber(null))
        assertNull(parseMediaStoreDiscNumber("abc"))
    }

    @Test
    fun `scanLibrary reads DISC_NUMBER slash format on Android 11 plus`() = runTest {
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
                    MediaStore.Audio.Media.DISC_NUMBER,
                )
                val cursor = MatrixCursor(cols)
                fun addRow(id: Long, title: String, track: Int, disc: String?) {
                    val row = cols.map<String, Any?> { col ->
                        when (col) {
                            MediaStore.Audio.Media._ID -> id
                            MediaStore.Audio.Media.TITLE -> title
                            MediaStore.Audio.Media.ARTIST -> "Band"
                            MediaStore.Audio.Media.ALBUM -> "Double Album"
                            MediaStore.Audio.Media.ALBUM_ID -> 20L
                            MediaStore.Audio.Media.DURATION -> 190_000L
                            MediaStore.Audio.Media.DATE_ADDED -> 1_700_000_000L
                            MediaStore.Audio.Media.TRACK -> track
                            MediaStore.Audio.Media.DISC_NUMBER -> disc
                            else -> null
                        }
                    }.toTypedArray()
                    cursor.addRow(row)
                }
                addRow(1L, "Disc 2 Track 1", 1, "2/2")
                addRow(2L, "Disc 1 Track 2", 2, "1/2")
                addRow(3L, "Disc 1 Track 1", 1, "1/2")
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
        val album = groupSongsIntoAlbums(result.songs).single()
        assertEquals(2, album.discGroups.size)
        assertEquals(1, album.discGroups[0].discNumber)
        assertEquals(listOf("Disc 1 Track 1", "Disc 1 Track 2"), album.discGroups[0].songs.map { it.title })
        assertEquals(2, album.discGroups[1].discNumber)
        assertEquals(listOf("Disc 2 Track 1"), album.discGroups[1].songs.map { it.title })
        assertEquals(listOf(1, 2, 1), album.songs.map { it.trackNumber })
    }

    @Test
    fun `untagged songs with repeating track numbers split into separate discs`() {
        fun untagged(id: String, title: String, track: Int, relPath: String? = null) = Song(
            id = id,
            title = title,
            artist = "Artist",
            album = "Live Set",
            durationMs = 180_000L,
            dateAddedSec = 100L,
            uri = Uri.EMPTY,
            artworkUri = null,
            trackNumber = track,
            discNumber = null,
            relativePath = relPath,
        )

        val folderAlbum = groupSongsIntoAlbums(
            listOf(
                untagged("d2t2", "Encore", 2, "Music/Live Set/Disc 2/"),
                untagged("d1t1", "Zebra Opener", 1, "Music/Live Set/Disc 1/"),
                untagged("d2t1", "Alpha Act Two", 1, "Music/Live Set/Disc 2/"),
                untagged("d1t2", "Second Song", 2, "Music/Live Set/Disc 1/"),
            ),
        ).single()

        assertEquals(2, folderAlbum.discGroups.size)
        assertEquals(listOf("d1t1", "d1t2"), folderAlbum.discGroups[0].songs.map { it.id })
        assertEquals(listOf("d2t1", "d2t2"), folderAlbum.discGroups[1].songs.map { it.id })

        val flatAlbum = groupSongsIntoAlbums(
            listOf(
                untagged("t1_b", "Part Two Opener", 1),
                untagged("t1_a", "Part One Opener", 1),
                untagged("t2_a", "Part One Next", 2),
                untagged("t2_b", "Part Two Next", 2),
            ),
        ).single()

        assertEquals(2, flatAlbum.discGroups.size)
        assertEquals(listOf("t1_a", "t2_a"), flatAlbum.discGroups[0].songs.map { it.id })
        assertEquals(listOf("t1_b", "t2_b"), flatAlbum.discGroups[1].songs.map { it.id })
        assertEquals(listOf(1, 2), flatAlbum.discGroups[0].songs.map { it.trackNumber })
        assertEquals(listOf(1, 2), flatAlbum.discGroups[1].songs.map { it.trackNumber })
    }

    @Test
    fun `album detail shows Disc headers for multi-disc album`() {
        fun albumSong(id: String, title: String, disc: Int?, track: Int) = Song(
            id = id,
            title = title,
            artist = "Artist",
            album = "Edition",
            durationMs = 180_000L,
            dateAddedSec = 100L,
            uri = Uri.EMPTY,
            artworkUri = null,
            discNumber = disc,
            trackNumber = track,
        )

        val multiDiscAlbum = groupSongsIntoAlbums(
            listOf(
                albumSong("d2t1", "Second Disc Intro", disc = 2, track = 1),
                albumSong("d1t2", "First Disc Second", disc = 1, track = 2),
                albumSong("d1t1", "First Disc First", disc = 1, track = 1),
            ),
        ).single()

        var playClicked = false
        var shuffleClicked = false

        composeRule.setContent {
            ResonanceTheme {
                AlbumDetailScreen(
                    album = multiDiscAlbum,
                    currentSongId = null,
                    isPlaying = false,
                    favoriteIds = emptySet(),
                    bottomContentPadding = PaddingValues(),
                    onBack = {},
                    onPlayAll = { playClicked = true },
                    onShuffleAll = { shuffleClicked = true },
                    onSongClick = {},
                    onToggleFavorite = {},
                    onPlayNext = {},
                    onAddToQueue = {},
                    onAddToPlaylist = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("album_disc_header_1").assertIsDisplayed()
        composeRule.onNodeWithText("Disc 1").assertIsDisplayed()
        composeRule.onNodeWithTag("album_disc_header_2").assertIsDisplayed()
        composeRule.onNodeWithText("Disc 2").assertIsDisplayed()
        composeRule.onNodeWithTag("song_track_number_d1t1", useUnmergedTree = true).assertTextEquals("1")
        composeRule.onNodeWithTag("song_track_number_d1t2", useUnmergedTree = true).assertTextEquals("2")
        composeRule.onNodeWithTag("album_detail_song_list").performScrollToKey("d2t1")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("song_track_number_d2t1", useUnmergedTree = true).assertTextEquals("1")

        composeRule.onNodeWithTag("album_play_all_button").performClick()
        composeRule.onNodeWithTag("album_shuffle_button").performClick()
        composeRule.waitForIdle()
        assertTrue(playClicked)
        assertTrue(shuffleClicked)
        assertEquals("d1t1", multiDiscAlbum.songs.first().id)
    }

    @Test
    fun `album detail hides Disc headers for single-disc album`() {
        fun albumSong(id: String, title: String, disc: Int?, track: Int) = Song(
            id = id,
            title = title,
            artist = "Artist",
            album = "Edition",
            durationMs = 180_000L,
            dateAddedSec = 100L,
            uri = Uri.EMPTY,
            artworkUri = null,
            discNumber = disc,
            trackNumber = track,
        )

        val singleDiscAlbum = groupSongsIntoAlbums(
            listOf(
                albumSong("s1", "Track One", disc = 1, track = 1),
                albumSong("s2", "Track Two", disc = 1, track = 2),
            ),
        ).single()

        composeRule.setContent {
            ResonanceTheme {
                AlbumDetailScreen(
                    album = singleDiscAlbum,
                    currentSongId = null,
                    isPlaying = false,
                    favoriteIds = emptySet(),
                    bottomContentPadding = PaddingValues(),
                    onBack = {},
                    onPlayAll = {},
                    onShuffleAll = {},
                    onSongClick = {},
                    onToggleFavorite = {},
                    onPlayNext = {},
                    onAddToQueue = {},
                    onAddToPlaylist = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("album_disc_header_1").assertDoesNotExist()
        composeRule.onNodeWithText("Disc 1").assertDoesNotExist()
        composeRule.onNodeWithTag("song_track_number_s1", useUnmergedTree = true).assertTextEquals("1")
        composeRule.onNodeWithTag("song_track_number_s2", useUnmergedTree = true).assertTextEquals("2")
    }

    @Test
    fun `untagged live plus studio double album separates live disc 1 and studio disc 2`() {
        fun track(id: String, title: String, track: Int, album: String = "+-=÷× (Tour Collection: Live)") = Song(
            id = id,
            title = title,
            artist = "Ed Sheeran",
            album = album,
            durationMs = 210_000L,
            dateAddedSec = 100L,
            uri = Uri.EMPTY,
            artworkUri = null,
            trackNumber = track,
            discNumber = null,
        )

        val liveCollection = groupSongsIntoAlbums(
            listOf(
                track("s1", "The A Team", 1),
                track("l2", "BLOW - Live", 2),
                track("l3", "Castle on the Hill - Live", 3),
                track("s4", "Give Me Love", 4),
                track("s5", "Sing", 5),
                track("l1", "Tides - Live", 1),
                track("s2", "You Need Me, I Don't Need You", 2),
                track("s3", "Lego House", 3),
                track("l4", "Shivers - Live", 4),
                track("l5", "The A Team - Live", 5),
            ),
        ).single()

        assertEquals(2, liveCollection.discGroups.size)
        assertEquals(
            listOf("l1", "l2", "l3", "l4", "l5"),
            liveCollection.discGroups[0].songs.map { it.id },
        )
        assertEquals(
            listOf("s1", "s2", "s3", "s4", "s5"),
            liveCollection.discGroups[1].songs.map { it.id },
        )

        val studioDeluxe = groupSongsIntoAlbums(
            listOf(
                track("dl_l1", "Tides - Live", 1, album = "Tour Edition"),
                track("dl_s1", "The A Team", 1, album = "Tour Edition"),
                track("dl_l2", "BLOW - Live", 2, album = "Tour Edition"),
                track("dl_s2", "You Need Me", 2, album = "Tour Edition"),
            ),
        ).single()

        assertEquals(2, studioDeluxe.discGroups.size)
        assertEquals(listOf("dl_s1", "dl_s2"), studioDeluxe.discGroups[0].songs.map { it.id })
        assertEquals(listOf("dl_l1", "dl_l2"), studioDeluxe.discGroups[1].songs.map { it.id })
    }

    @Test
    fun `untagged songs with filename disc prefixes split cleanly`() {
        fun fileSong(id: String, title: String, track: Int, fileName: String) = Song(
            id = id,
            title = title,
            artist = "Artist",
            album = "Anthology",
            durationMs = 180_000L,
            dateAddedSec = 100L,
            uri = Uri.EMPTY,
            artworkUri = null,
            trackNumber = track,
            discNumber = null,
            displayName = fileName,
        )

        val album = groupSongsIntoAlbums(
            listOf(
                fileSong("2_1", "Alpha Second Disc", 1, "2-01 Alpha Second Disc.mp3"),
                fileSong("1_1", "Zeta First Disc", 1, "1-01 Zeta First Disc.mp3"),
                fileSong("2_2", "Beta Second Disc", 2, "2-02 Beta Second Disc.mp3"),
                fileSong("1_2", "Omega First Disc", 2, "1-02 Omega First Disc.mp3"),
            ),
        ).single()

        assertEquals(2, album.discGroups.size)
        assertEquals(listOf("1_1", "1_2"), album.discGroups[0].songs.map { it.id })
        assertEquals(listOf("2_1", "2_2"), album.discGroups[1].songs.map { it.id })
    }

    @Test
    fun `partial disc 1 tags with untagged disc 2 tracks separates cleanly without merging into disc 1`() {
        fun song(id: String, title: String, track: Int, disc: Int?) = Song(
            id = id,
            title = title,
            artist = "Ed Sheeran",
            album = "+-=÷× (Tour Collection: Live)",
            durationMs = 200_000L,
            dateAddedSec = 100L,
            uri = Uri.EMPTY,
            artworkUri = null,
            trackNumber = track,
            discNumber = disc,
        )

        val album = groupSongsIntoAlbums(
            listOf(
                song("live_1", "Tides - Live", 1, disc = 1),
                song("live_2", "BLOW - Live", 2, disc = 1),
                song("studio_1", "The A Team", 1, disc = null),
                song("studio_2", "You Need Me", 2, disc = null),
            ),
        ).single()

        assertEquals(2, album.discGroups.size)
        assertEquals(listOf("live_1", "live_2"), album.discGroups[0].songs.map { it.id })
        assertEquals(listOf("studio_1", "studio_2"), album.discGroups[1].songs.map { it.id })
    }

    @Test
    fun `long pressing a song row invokes full song menu`() {
        val track = Song(
            id = "lp_1",
            title = "Midnight Drift",
            artist = "Luna",
            album = "After Hours",
            durationMs = 210_000L,
            dateAddedSec = 100L,
            uri = Uri.EMPTY,
            artworkUri = null,
        )
        var openedSongId: String? = null

        composeRule.setContent {
            ResonanceTheme {
                CompositionLocalProvider(
                    LocalOpenSongMenu provides { song, _ -> openedSongId = song.id },
                ) {
                    SongRowItem(
                        song = track,
                        isActive = false,
                        isPlaying = false,
                        isFavorite = false,
                        onClick = {},
                        onToggleFavorite = {},
                        onPlayNext = {},
                        onAddToQueue = {},
                        onAddToPlaylist = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("song_row_lp_1").performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals("lp_1", openedSongId)
    }

    @Test
    fun `search supports multi-word queries and long-press menu on results`() {
        val songs = listOf(
            Song(
                id = "s_bonnie",
                title = "'97 Bonnie & Clyde",
                artist = "Eminem",
                album = "The Slim Shady LP",
                genre = "Hip-Hop",
                durationMs = 316_000L,
                dateAddedSec = 200L,
                uri = Uri.EMPTY,
                artworkUri = null,
            ),
            Song(
                id = "s_other",
                title = "Clancy",
                artist = "Twenty One Pilots",
                album = "Clancy",
                genre = "Alternative",
                durationMs = 220_000L,
                dateAddedSec = 100L,
                uri = Uri.EMPTY,
                artworkUri = null,
            ),
        )
        var openedMenuSongId: String? = null

        composeRule.setContent {
            ResonanceTheme {
                CompositionLocalProvider(
                    LocalOpenSongMenu provides { song, _ -> openedMenuSongId = song.id },
                ) {
                    SearchScreen(
                        initialQuery = "",
                        initialTab = SearchTab.ALL,
                        allSongs = songs,
                        albums = groupSongsIntoAlbums(songs),
                        artists = groupSongsIntoArtists(songs),
                        playlists = emptyList(),
                        recentSearches = emptyList(),
                        currentSongId = null,
                        isPlaying = false,
                        favoriteIds = emptySet(),
                        bottomContentPadding = PaddingValues(),
                        onBack = {},
                        onPlaySong = { _, _ -> },
                        onOpenAlbum = {},
                        onOpenArtist = {},
                        onOpenPlaylist = {},
                        onSaveRecentSearch = {},
                        onRemoveRecentSearch = {},
                        onClearRecentSearches = {},
                        onToggleFavorite = {},
                        onPlayNext = {},
                        onAddToQueue = {},
                        onAddToPlaylist = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("search_field").performTextInput("eminem bonnie")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("search_top_result").assertIsDisplayed()
        composeRule.onNodeWithTag("song_row_s_bonnie").assertIsDisplayed()
        composeRule.onNodeWithTag("song_row_s_other").assertDoesNotExist()

        composeRule.onNodeWithTag("song_row_s_bonnie").performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals("s_bonnie", openedMenuSongId)
    }

    @Test
    fun `square widget formats elapsed, remaining, and progress accurately`() {
        assertEquals("0:52", WidgetUpdater.formatWidgetDuration(52_000L))
        assertEquals("-1:21", WidgetUpdater.formatWidgetRemaining(52_000L, 133_000L))
        assertEquals("-0:00", WidgetUpdater.formatWidgetRemaining(0L, 0L))
        assertEquals(0, WidgetUpdater.calculateWidgetProgress(10_000L, 0L))
        assertEquals(500, WidgetUpdater.calculateWidgetProgress(60_000L, 120_000L))
        assertEquals(1000, WidgetUpdater.calculateWidgetProgress(150_000L, 120_000L))
    }

    @Test
    fun `square and compact widgets are registered and render state cleanly`() {
        val receivers = context.packageManager.queryBroadcastReceivers(
            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE),
            PackageManager.GET_META_DATA,
        )
        val receiverNames = receivers.map { it.activityInfo.name }.toSet()
        assertTrue(receiverNames.contains(NowPlayingWidgetProvider::class.java.name))
        assertTrue(receiverNames.contains(SquarePlayerWidgetProvider::class.java.name))
        assertTrue(receiverNames.contains(WidePlayerWidgetProvider::class.java.name))
        assertTrue(receiverNames.contains(LyricsWidgetProvider::class.java.name))

        WidgetUpdater.update(
            context = context,
            title = "Midnight Drift",
            artist = "Luna & Vesper",
            isPlaying = true,
            songId = "sample_midnight_drift",
            artworkUri = null,
            songUri = null,
            positionMs = 52_000L,
            durationMs = 133_000L,
            isFavorite = true,
        )
        assertEquals("sample_midnight_drift", WidgetUpdater.currentSongId(context))

        val manager = AppWidgetManager.getInstance(context)
        val shadowManager = org.robolectric.Shadows.shadowOf(manager)
        val squareId = shadowManager.createWidget(SquarePlayerWidgetProvider::class.java, R.layout.widget_square_player)
        val wideId = shadowManager.createWidget(WidePlayerWidgetProvider::class.java, R.layout.widget_wide_player)
        val lyricsId = shadowManager.createWidget(LyricsWidgetProvider::class.java, R.layout.widget_lyrics_player)

        WidgetUpdater.renderSquare(context, manager, intArrayOf(squareId))
        WidgetUpdater.renderWide(context, manager, intArrayOf(wideId))

        val squareView = shadowManager.getViewFor(squareId)
        assertEquals("Midnight Drift", squareView.findViewById<TextView>(R.id.widget_square_title).text.toString())
        assertEquals("0:52", squareView.findViewById<TextView>(R.id.widget_square_elapsed).text.toString())
        assertEquals("-1:21", squareView.findViewById<TextView>(R.id.widget_square_remaining).text.toString())
        assertEquals(390, squareView.findViewById<ProgressBar>(R.id.widget_square_progress).progress)

        val wideView = shadowManager.getViewFor(wideId)
        assertEquals("Midnight Drift", wideView.findViewById<TextView>(R.id.widget_wide_title).text.toString())
        assertEquals("0:52", wideView.findViewById<TextView>(R.id.widget_wide_elapsed).text.toString())
        assertEquals("-1:21", wideView.findViewById<TextView>(R.id.widget_wide_remaining).text.toString())

        val lines = listOf(
            LyricLine(timestampMs = 10_000L, text = "First line"),
            LyricLine(timestampMs = 45_000L, text = "Second active line"),
            LyricLine(timestampMs = 60_000L, text = "Third upcoming line"),
        )
        WidgetUpdater.updateLyrics(context, "sample_midnight_drift", lines, emptyList())
        WidgetUpdater.renderLyrics(context, manager, intArrayOf(lyricsId))

        val lyricsView = shadowManager.getViewFor(lyricsId)
        assertEquals("First line", lyricsView.findViewById<TextView>(R.id.widget_lyrics_prev).text.toString())
        assertEquals("Second active line", lyricsView.findViewById<TextView>(R.id.widget_lyrics_current).text.toString())
        assertEquals("Third upcoming line", lyricsView.findViewById<TextView>(R.id.widget_lyrics_next_line).text.toString())

        WidgetUpdater.updateProgress(context, positionMs = 61_000L, durationMs = 133_000L, isPlaying = false)
        WidgetUpdater.updateFavorite(context, songId = "sample_midnight_drift", isFavorite = false)

        val updatedSquare = shadowManager.getViewFor(squareId)
        assertEquals("1:01", updatedSquare.findViewById<TextView>(R.id.widget_square_elapsed).text.toString())
        assertEquals("-1:12", updatedSquare.findViewById<TextView>(R.id.widget_square_remaining).text.toString())

        val updatedLyrics = shadowManager.getViewFor(lyricsId)
        assertEquals("Second active line", updatedLyrics.findViewById<TextView>(R.id.widget_lyrics_prev).text.toString())
        assertEquals("Third upcoming line", updatedLyrics.findViewById<TextView>(R.id.widget_lyrics_current).text.toString())
        assertEquals(View.GONE, updatedLyrics.findViewById<TextView>(R.id.widget_lyrics_next_line).visibility)

        val compactId = shadowManager.createWidget(NowPlayingWidgetProvider::class.java, R.layout.widget_now_playing)
        WidgetUpdater.renderCompact(context, manager, intArrayOf(compactId))
        assertEquals(
            "Midnight Drift",
            shadowManager.getViewFor(compactId).findViewById<TextView>(R.id.widget_title).text.toString(),
        )
    }

    @Test
    fun `lyrics widget display helper handles intro, plain lyrics, and empty state`() {
        val synced = listOf(
            LyricLine(timestampMs = 15_000L, text = "Opening chorus"),
            LyricLine(timestampMs = 30_000L, text = "Second verse"),
        )
        val intro = WidgetUpdater.resolveWidgetLyricsDisplay(
            syncedLines = synced,
            plainLines = emptyList(),
            positionMs = 5_000L,
            durationMs = 180_000L,
            hasSong = true,
            emptyText = "Lyrics unavailable",
            tapHintText = "Tap to view",
            nothingPlayingText = "Nothing playing",
            tapToOpenText = "Tap to open",
        )
        assertNull(intro.previousLine)
        assertEquals("• • •", intro.currentLine)
        assertEquals("Opening chorus", intro.nextLine)
        assertTrue(intro.highlightCurrentInAccent)

        val plainMid = WidgetUpdater.resolveWidgetLyricsDisplay(
            syncedLines = emptyList(),
            plainLines = listOf("Line one", "Line two", "Line three", "Line four"),
            positionMs = 60_000L,
            durationMs = 120_000L,
            hasSong = true,
            emptyText = "Lyrics unavailable",
            tapHintText = "Tap to view",
            nothingPlayingText = "Nothing playing",
            tapToOpenText = "Tap to open",
        )
        assertEquals("Line two", plainMid.previousLine)
        assertEquals("Line three", plainMid.currentLine)
        assertEquals("Line four", plainMid.nextLine)
    }

    @Test
    fun `full screen lyrics displays bold synced lines, tap-to-seek, and resizes play pause section`() {
        val song = Song(
            id = "fs_1",
            title = "Bandito",
            artist = "Twenty One Pilots",
            album = "Trench",
            durationMs = 331_000L,
            dateAddedSec = 100L,
            uri = Uri.EMPTY,
            artworkUri = null,
        )
        val synced = listOf(
            LyricLine(timestampMs = 5_000L, text = "I'm a ban-, I'm a bandito"),
            LyricLine(timestampMs = 20_000L, text = "But I recently discovered it's a heatless fire"),
            LyricLine(timestampMs = 45_000L, text = "Like nicknames they give themselves to uninspire"),
        )
        val positionFlow = MutableStateFlow(
            PlaybackPositionState(currentPositionMs = 22_000L, durationMs = 331_000L),
        )
        var seekedTo: Long? = null
        var playPauseToggles = 0

        composeRule.setContent {
            ResonanceTheme {
                FullScreenLyrics(
                    song = song,
                    lyricsState = LyricsUiState(
                        songId = song.id,
                        syncedLines = synced,
                    ),
                    positionStateFlow = positionFlow,
                    isPlaying = true,
                    isFavorite = false,
                    backgroundColor = null,
                    onSeekTo = { seekedTo = it },
                    onTogglePlayPause = { playPauseToggles++ },
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onToggleFavorite = {},
                    onClose = {},
                    onOpenLyricsTools = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("full_screen_lyrics").assertIsDisplayed()
        composeRule.onNodeWithTag("full_screen_lyric_active").assertIsDisplayed()
        composeRule.onNodeWithText("But I recently discovered it's a heatless fire").assertIsDisplayed()
        composeRule.onNodeWithTag("lyrics_controls_resizer").assertIsDisplayed()

        // Long gaps (15 s and 25 s here) get an instrumental break with a progress bar
        composeRule.onNodeWithTag("full_screen_lyric_3").assertExists()

        // Tap upcoming line seeks to its timestamp (index 4: two breaks were added before it)
        composeRule.onNodeWithTag("full_screen_lyric_4").performClick()
        composeRule.waitForIdle()
        assertEquals(45_000L, seekedTo)

        // Starts with the full controls
        val fullDockHeight = composeRule.onNodeWithTag("lyrics_playback_dock").getUnclippedBoundsInRoot().height
        composeRule.onNodeWithTag("lyrics_find_button").assertIsDisplayed()
        composeRule.onNodeWithTag("lyrics_text_size_button").assertIsDisplayed()

        // Play/Pause works in full mode
        composeRule.onNodeWithTag("lyrics_play_pause_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, playPauseToggles)

        // Tap handle -> controls close completely (only the "Controls" pill stays)
        composeRule.onNodeWithTag("lyrics_controls_resizer").performClick()
        composeRule.waitForIdle()
        val hiddenDockHeight = composeRule.onNodeWithTag("lyrics_playback_dock").getUnclippedBoundsInRoot().height
        assertTrue(hiddenDockHeight < fullDockHeight)
        composeRule.onNodeWithTag("lyrics_dock_hidden_hint").assertIsDisplayed()

        // Tap "Controls" -> opens full size again (no middle size)
        composeRule.onNodeWithTag("lyrics_controls_resizer").performClick()
        composeRule.waitForIdle()
        val reopenedDockHeight = composeRule.onNodeWithTag("lyrics_playback_dock").getUnclippedBoundsInRoot().height
        assertEquals(fullDockHeight.value, reopenedDockHeight.value, 1f)
        composeRule.onNodeWithTag("lyrics_play_pause_button").performClick()
        composeRule.waitForIdle()
        assertEquals(2, playPauseToggles)

        // Drag down on the handle closes the controls
        composeRule.onNodeWithTag("lyrics_controls_resizer").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 350f)
        }
        composeRule.waitForIdle()
        val draggedDockHeight = composeRule.onNodeWithTag("lyrics_playback_dock").getUnclippedBoundsInRoot().height
        assertTrue(draggedDockHeight < fullDockHeight)
    }

    @Test
    fun `lrc timestamp formatter and shifter clamp at zero`() {
        assertEquals("[01:23.45]", formatLrcTimestamp(83_450L))
        assertEquals("[00:00.00]", formatLrcTimestamp(-500L))
        val raw = "[00:01.00] Intro line\n[00:10.50] Next line"
        assertEquals("[00:01.50] Intro line\n[00:11.00] Next line", shiftLrcTimestamps(raw, 500L))
        assertEquals("[00:00.00] Intro line\n[00:09.00] Next line", shiftLrcTimestamps(raw, -1_500L))
    }

    @Test
    fun `lyrics preview card shows synced badge, edit pill, and action callbacks`() {
        val synced = listOf(
            LyricLine(timestampMs = 1_000L, text = "First preview line"),
            LyricLine(timestampMs = 5_000L, text = "Second preview line"),
        )
        val positionFlow = MutableStateFlow(
            PlaybackPositionState(currentPositionMs = 2_000L, durationMs = 120_000L),
        )
        var openedFull = 0
        var openedEdit = 0
        var openedTools = 0

        composeRule.setContent {
            ResonanceTheme {
                LyricsPreviewCard(
                    lyricsState = LyricsUiState(songId = "p_1", syncedLines = synced),
                    positionStateFlow = positionFlow,
                    coverColor = null,
                    onShowLyrics = { openedFull++ },
                    onFindLyrics = { openedTools++ },
                    onEditLyrics = { openedEdit++ },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("lyrics_preview_card").assertIsDisplayed()
        composeRule.onNodeWithText("Synced").assertIsDisplayed()
        composeRule.onNodeWithTag("lyrics_preview_tools_button").performClick()
        composeRule.onNodeWithTag("lyrics_preview_edit_button").performClick()
        composeRule.onNodeWithTag("lyrics_preview_button").performClick()
        assertEquals(1, openedTools)
        assertEquals(1, openedEdit)
        assertEquals(1, openedFull)
    }

    @Test
    fun `full screen lyrics handles skipping to a loading next song without crashing`() {
        val firstSong = Song(
            id = "skip_1",
            title = "You Need Me",
            artist = "Ed Sheeran",
            album = "+",
            durationMs = 220_000L,
            dateAddedSec = 100L,
            uri = Uri.EMPTY,
            artworkUri = null,
        )
        val secondSong = Song(
            id = "skip_2",
            title = "The A Team",
            artist = "Ed Sheeran",
            album = "+",
            durationMs = 258_000L,
            dateAddedSec = 90L,
            uri = Uri.EMPTY,
            artworkUri = null,
        )
        val currentSongState = mutableStateOf(firstSong)
        val lyricsState = mutableStateOf(
            LyricsUiState(
                songId = firstSong.id,
                syncedLines = listOf(
                    LyricLine(timestampMs = 11_000L, text = "Now, I'm in town, break it down"),
                    LyricLine(timestampMs = 18_000L, text = "Playing a different show every night"),
                ),
            ),
        )
        val positionFlow = MutableStateFlow(
            PlaybackPositionState(currentPositionMs = 0L, durationMs = firstSong.durationMs),
        )

        composeRule.setContent {
            ResonanceTheme {
                FullScreenLyrics(
                    song = currentSongState.value,
                    lyricsState = lyricsState.value,
                    positionStateFlow = positionFlow,
                    isPlaying = false,
                    isFavorite = false,
                    backgroundColor = null,
                    onSeekTo = {},
                    onTogglePlayPause = {},
                    onSkipNext = {
                        currentSongState.value = secondSong
                        lyricsState.value = LyricsUiState(
                            songId = secondSong.id,
                            isLoading = true,
                            syncedLines = emptyList(),
                        )
                        positionFlow.value = PlaybackPositionState(
                            currentPositionMs = 0L,
                            durationMs = secondSong.durationMs,
                        )
                    },
                    onSkipPrevious = {},
                    onToggleFavorite = {},
                    onClose = {},
                    onOpenLyricsTools = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("lyrics_intro_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("lyrics_next_button").performClick()
        composeRule.mainClock.advanceTimeBy(160L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("full_screen_lyrics").assertIsDisplayed()
        composeRule.onNodeWithText("The A Team").assertIsDisplayed()

        // Emit synced lyrics for the next song after loading completes
        lyricsState.value = LyricsUiState(
            songId = secondSong.id,
            syncedLines = listOf(
                LyricLine(timestampMs = 12_000L, text = "White lips, pale face"),
            ),
        )
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("White lips, pale face").assertIsDisplayed()
    }

    @Test
    fun `clip share sheet supports length presets, fine nudge, lyric pick, style switch, and save action`() {
        val song = Song(
            id = "clip_1",
            title = "Midnight Drift",
            artist = "Luna",
            album = "After Hours",
            durationMs = 180_000L,
            dateAddedSec = 100L,
            uri = Uri.EMPTY,
            artworkUri = null,
            isSample = true,
        )
        val synced = listOf(
            LyricLine(timestampMs = 10_000L, text = "First lyric line"),
            LyricLine(timestampMs = 25_000L, text = "Second chorus line"),
            LyricLine(timestampMs = 50_000L, text = "Bridge enters softly"),
        )

        composeRule.setContent {
            ResonanceTheme {
                ClipShareSheet(
                    song = song,
                    durationMs = song.durationMs,
                    startHintMs = 10_000L,
                    coverColor = androidx.compose.ui.graphics.Color(0xFF4A6FA5),
                    lyricLineAt = { ms -> synced.lastOrNull { it.timestampMs <= ms }?.text },
                    onPauseMain = {},
                    syncedLines = synced,
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("clip_share_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("clip_length_10").assertIsDisplayed()
        composeRule.onNodeWithTag("clip_length_15").performClick()
        composeRule.onNodeWithTag("clip_nudge_forward").performClick()
        // Start from a lyric: tap a line in the lyric list
        composeRule.onNodeWithTag("clip_lyric_picker").assertExists()
        composeRule.onNodeWithTag("clip_lyric_2").performClick()
        composeRule.onNodeWithTag("clip_overview").assertExists()
        composeRule.onNodeWithTag("clip_style_toggle").performClick()
        composeRule.onNodeWithTag("clip_lyrics_toggle").performClick()
        composeRule.onNodeWithTag("clip_share_save").assertIsDisplayed()
        composeRule.waitForIdle()

        // Verify StoryPainter renders all three styles safely (scaled preview)
        StoryStyle.entries.forEach { style ->
            val painter = StoryPainter(
                context = context,
                song = song,
                seedColor = 0xFFF3EFE7.toInt(),
                cover = null,
                lines = synced,
                startMs = 10_000L,
                lengthMs = 15_000L,
                scale = 0.2f,
                storyStyle = style,
                showLyrics = true,
            )
            val frame = painter.frame(activeIndex = 1, progress = 0.5f, clipFraction = 0.4f)
            assertTrue(frame.width > 0 && frame.height > 0)
            frame.recycle()
            painter.release()
        }
        assertEquals(64, ClipExporter.fallbackWaveform(song.id.hashCode(), buckets = 64).size)
    }
}
