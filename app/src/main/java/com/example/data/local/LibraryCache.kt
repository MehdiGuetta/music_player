package com.example.data.local

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.data.model.Song
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class CachedSong(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val dateAddedSec: Long,
    val uri: String,
    val artworkUri: String? = null,
    val filePath: String? = null,
    val relativePath: String? = null,
    val displayName: String? = null,
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val genre: String? = null,
    val albumArtist: String? = null,
    val year: Int? = null,
)

@Serializable
private data class CachedLibrary(
    val version: Int = CACHE_VERSION,
    val mediaStoreVersion: String? = null,
    val songs: List<CachedSong> = emptyList(),
    /** Songs whose files were already opened to read disc tags (never probe them again). */
    val probedIds: List<String> = emptyList(),
)

private const val CACHE_VERSION = 2

/** What the app remembers about the library between launches. */
data class LibrarySnapshot(
    val songs: List<Song>,
    val probedIds: Set<String>,
    val mediaStoreVersion: String?,
)

/**
 * Saves the scanned library to a file so the app opens instantly with the full list instead of
 * scanning every time Android closes it in the background. A rescan only happens when the
 * phone's music actually changed.
 */
class LibraryCache(private val context: Context) {
    private val file get() = File(context.filesDir, "library_cache.json")
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun load(): LibrarySnapshot? = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists()) return@runCatching null
            val cached = json.decodeFromString<CachedLibrary>(file.readText())
            if (cached.version != CACHE_VERSION || cached.songs.isEmpty()) return@runCatching null
            LibrarySnapshot(
                songs = cached.songs.map { it.toSong() },
                probedIds = cached.probedIds.toSet(),
                mediaStoreVersion = cached.mediaStoreVersion,
            )
        }.getOrNull()
    }

    suspend fun save(songs: List<Song>, probedIds: Set<String>, mediaStoreVersion: String?) =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = CachedLibrary(
                    mediaStoreVersion = mediaStoreVersion,
                    songs = songs.filterNot { it.isSample }.map { it.toCached() },
                    probedIds = probedIds.toList(),
                )
                val tmp = File(context.filesDir, "library_cache.json.tmp")
                tmp.writeText(json.encodeToString(CachedLibrary.serializer(), payload))
                tmp.renameTo(file)
            }
        }

    /**
     * A value that changes whenever the phone's media library changes (Android 11+).
     * Null on older Android, where the app always rescans (quickly, thanks to the probe cache).
     */
    fun currentMediaStoreVersion(): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return runCatching {
            MediaStore.getExternalVolumeNames(context).sorted().joinToString(",") { volume ->
                "$volume:${MediaStore.getVersion(context, volume)}:${MediaStore.getGeneration(context, volume)}"
            }
        }.getOrNull()
    }

    private fun CachedSong.toSong() = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        dateAddedSec = dateAddedSec,
        uri = Uri.parse(uri),
        artworkUri = artworkUri?.let(Uri::parse),
        filePath = filePath,
        relativePath = relativePath,
        displayName = displayName,
        trackNumber = trackNumber,
        discNumber = discNumber,
        genre = genre,
        albumArtist = albumArtist,
        year = year,
    )

    private fun Song.toCached() = CachedSong(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        dateAddedSec = dateAddedSec,
        uri = uri.toString(),
        artworkUri = artworkUri?.toString(),
        filePath = filePath,
        relativePath = relativePath,
        displayName = displayName,
        trackNumber = trackNumber,
        discNumber = discNumber,
        genre = genre,
        albumArtist = albumArtist,
        year = year,
    )
}
