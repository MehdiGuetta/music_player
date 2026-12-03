package com.example.data.repository

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.example.R
import com.example.data.local.FavoriteEntity
import com.example.data.local.MusicDao
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSongCrossRef
import com.example.data.model.Playlist
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class LibraryScanResult(
    val songs: List<Song>,
    val isUsingSampleTracks: Boolean,
)

class MusicRepository(
    private val context: Context,
    private val musicDao: MusicDao,
) {
    val favoriteIdsFlow: Flow<Set<String>> = musicDao.observeFavoriteIds().map { it.toSet() }

    val playlistsFlow: Flow<List<Playlist>> = musicDao.observePlaylistsWithSongs().map { list ->
        list.map { item ->
            Playlist(
                id = item.playlist.playlistId,
                name = item.playlist.name,
                createdAt = item.playlist.createdAt,
                songIds = item.songRefs.sortedBy { it.addedAt }.map { it.songId },
            )
        }
    }

    val recentlyPlayedFlow: Flow<List<PlayHistoryEntity>> = musicDao.observeRecentlyPlayed()

    val mostPlayedFlow: Flow<List<PlayHistoryEntity>> = musicDao.observeMostPlayed()

    fun observeMediaStoreAudioChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        context.contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            observer,
        )
        awaitClose {
            context.contentResolver.unregisterContentObserver(observer)
        }
    }

    suspend fun scanLibrary(): LibraryScanResult = withContext(Dispatchers.IO) {
        val deviceSongs = queryDeviceSongs()
        if (deviceSongs.isNotEmpty()) {
            LibraryScanResult(songs = deviceSongs, isUsingSampleTracks = false)
        } else {
            LibraryScanResult(songs = bundledSampleSongs(), isUsingSampleTracks = true)
        }
    }

    private fun queryDeviceSongs(): List<Song> {
        val songs = mutableListOf<Song>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 1000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)

                val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown Track"
                    val rawArtist = cursor.getString(artistCol)
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") {
                        "Unknown Artist"
                    } else {
                        rawArtist
                    }
                    val album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() } ?: "Single"
                    val albumId = cursor.getLong(albumIdCol)
                    val durationMs = cursor.getLong(durationCol)
                    val dateAdded = cursor.getLong(dateAddedCol)

                    val contentUri = ContentUris.withAppendedId(collection, mediaId)
                    val artworkUri = if (albumId > 0) {
                        ContentUris.withAppendedId(albumArtBaseUri, albumId)
                    } else {
                        null
                    }

                    songs.add(
                        Song(
                            id = "ms_$mediaId",
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = durationMs,
                            dateAddedSec = dateAdded,
                            uri = contentUri,
                            artworkUri = artworkUri,
                            isSample = false,
                        )
                    )
                }
            }
        }
        return songs
    }

    fun bundledSampleSongs(): List<Song> {
        val pkg = context.packageName
        fun rawUri(resId: Int): Uri =
            Uri.Builder()
                .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
                .authority(pkg)
                .appendPath(resId.toString())
                .build()

        fun drawableUri(resId: Int): Uri =
            Uri.Builder()
                .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
                .authority(pkg)
                .appendPath(resId.toString())
                .build()

        return listOf(
            Song(
                id = "sample_midnight_drift",
                title = "Midnight Drift",
                artist = "Luna & Vesper",
                album = "Nocturne Sessions",
                durationMs = 36_000L,
                dateAddedSec = 1_764_000_400L,
                uri = rawUri(R.raw.sample_midnight_drift),
                artworkUri = drawableUri(R.drawable.img_cover_midnight_1796269446405),
                fallbackDrawableResId = R.drawable.img_cover_midnight_1796269446405,
                isSample = true,
            ),
            Song(
                id = "sample_amber_solstice",
                title = "Amber Solstice",
                artist = "Kairo Vale",
                album = "Golden Hour Sketches",
                durationMs = 42_000L,
                dateAddedSec = 1_764_000_300L,
                uri = rawUri(R.raw.sample_amber_solstice),
                artworkUri = drawableUri(R.drawable.img_cover_solstice_1796269446172),
                fallbackDrawableResId = R.drawable.img_cover_solstice_1796269446172,
                isSample = true,
            ),
            Song(
                id = "sample_emerald_echo",
                title = "Emerald Echo",
                artist = "Moss & Glass",
                album = "Refractions",
                durationMs = 39_000L,
                dateAddedSec = 1_764_000_200L,
                uri = rawUri(R.raw.sample_emerald_echo),
                artworkUri = drawableUri(R.drawable.img_cover_emerald_1796269446368),
                fallbackDrawableResId = R.drawable.img_cover_emerald_1796269446368,
                isSample = true,
            ),
            Song(
                id = "sample_velvet_horizon",
                title = "Velvet Horizon",
                artist = "Aria Sol",
                album = "Twilight Tide",
                durationMs = 45_000L,
                dateAddedSec = 1_764_000_100L,
                uri = rawUri(R.raw.sample_velvet_horizon),
                artworkUri = drawableUri(R.drawable.img_cover_velvet_1796269454389),
                fallbackDrawableResId = R.drawable.img_cover_velvet_1796269454389,
                isSample = true,
            ),
        )
    }

    suspend fun toggleFavorite(songId: String) {
        if (musicDao.isFavorite(songId)) {
            musicDao.deleteFavorite(songId)
        } else {
            musicDao.insertFavorite(FavoriteEntity(songId = songId))
        }
    }

    suspend fun createPlaylist(name: String): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return -1L
        return musicDao.insertPlaylist(PlaylistEntity(name = trimmed))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            musicDao.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        musicDao.deletePlaylist(playlistId)
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: String) {
        musicDao.insertPlaylistSong(PlaylistSongCrossRef(playlistId = playlistId, songId = songId))
    }

    suspend fun addSongsToPlaylist(playlistId: Long, songIds: List<String>) {
        val now = System.currentTimeMillis()
        val refs = songIds.mapIndexed { index, songId ->
            PlaylistSongCrossRef(
                playlistId = playlistId,
                songId = songId,
                addedAt = now + index,
            )
        }
        musicDao.insertPlaylistSongs(refs)
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        musicDao.removePlaylistSong(playlistId, songId)
    }

    suspend fun clearPlayHistory() {
        musicDao.clearPlayHistory()
    }
}
