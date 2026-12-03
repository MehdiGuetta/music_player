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
import com.example.data.local.ResonanceDatabase
import com.example.data.model.groupSongsIntoAlbums
import com.example.data.repository.MusicRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class LegacyMediaStoreDiscTest {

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
    fun `scanLibrary on pre-Android 11 derives disc number from TRACK divided by 1000`() = runTest {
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
                            MediaStore.Audio.Media.ALBUM -> "Legacy Double"
                            MediaStore.Audio.Media.ALBUM_ID -> 30L
                            MediaStore.Audio.Media.DURATION -> 200_000L
                            MediaStore.Audio.Media.DATE_ADDED -> 1_700_000_000L
                            MediaStore.Audio.Media.TRACK -> track
                            else -> null
                        }
                    }.toTypedArray()
                    cursor.addRow(row)
                }
                addRow(1L, "Disc 2 Track 1", 2001)
                addRow(2L, "Disc 1 Track 1", 1001)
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
        assertEquals(listOf("Disc 1 Track 1", "Disc 2 Track 1"), album.songs.map { it.title })
        assertEquals(listOf(1, 2), album.songs.map { it.discNumber })
        assertEquals(listOf(1, 1), album.songs.map { it.trackNumber })
    }
}
