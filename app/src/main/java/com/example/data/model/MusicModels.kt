package com.example.data.model

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable

@Immutable
data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val dateAddedSec: Long,
    val uri: Uri,
    val artworkUri: Uri?,
    @param:DrawableRes val fallbackDrawableResId: Int? = null,
    val isSample: Boolean = false,
    val filePath: String? = null,
    val relativePath: String? = null,
    val displayName: String? = null,
)

enum class SortOption(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    DATE_ADDED("Date added"),
}

enum class RepeatModeOption {
    OFF,
    ALL,
    ONE,
}

@Immutable
data class Playlist(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val songIds: List<String>,
)

@Immutable
data class PlayedSongItem(
    val song: Song,
    val playCount: Int,
    val lastPlayedAt: Long,
)

@Immutable
data class LyricLine(
    val timestampMs: Long,
    val text: String,
)

@Immutable
data class LyricsContent(
    val syncedLines: List<LyricLine> = emptyList(),
    val plainLines: List<String> = emptyList(),
) {
    val hasLyrics: Boolean get() = syncedLines.isNotEmpty() || plainLines.isNotEmpty()
    val isSynced: Boolean get() = syncedLines.isNotEmpty()
}

@Immutable
data class AlbumGroup(
    val key: String,
    val name: String,
    val artist: String,
    val coverSong: Song,
    val songs: List<Song>,
)

@Immutable
data class ArtistGroup(
    val key: String,
    val name: String,
    val coverSong: Song,
    val songs: List<Song>,
)

fun groupSongsIntoAlbums(songs: List<Song>): List<AlbumGroup> {
    if (songs.isEmpty()) return emptyList()
    return songs
        .groupBy { song ->
            song.album.trim().ifEmpty { "Unknown Album" }.lowercase()
        }
        .map { (key, groupSongs) ->
            val albumName = groupSongs.first().album.trim().ifEmpty { "Unknown Album" }
            val distinctArtists = groupSongs
                .map { it.artist.trim().ifEmpty { "Unknown Artist" } }
                .distinctBy { it.lowercase() }
            val displayArtist = if (distinctArtists.size == 1) {
                distinctArtists.first()
            } else {
                "Various Artists"
            }
            val coverSong = groupSongs.firstOrNull {
                it.fallbackDrawableResId != null || it.artworkUri != null
            } ?: groupSongs.first()
            AlbumGroup(
                key = key,
                name = albumName,
                artist = displayArtist,
                coverSong = coverSong,
                songs = groupSongs.sortedBy { it.title.lowercase() },
            )
        }
        .sortedBy { it.name.lowercase() }
}

fun groupSongsIntoArtists(songs: List<Song>): List<ArtistGroup> {
    if (songs.isEmpty()) return emptyList()
    return songs
        .groupBy { song ->
            song.artist.trim().ifEmpty { "Unknown Artist" }.lowercase()
        }
        .map { (key, groupSongs) ->
            val artistName = groupSongs.first().artist.trim().ifEmpty { "Unknown Artist" }
            val coverSong = groupSongs.firstOrNull {
                it.fallbackDrawableResId != null || it.artworkUri != null
            } ?: groupSongs.first()
            ArtistGroup(
                key = key,
                name = artistName,
                coverSong = coverSong,
                songs = groupSongs.sortedBy { it.title.lowercase() },
            )
        }
        .sortedBy { it.name.lowercase() }
}

const val SHORT_AUDIO_DURATION_MS = 60_000L

fun filterShortAudioSongs(songs: List<Song>, hideShortAudio: Boolean): List<Song> {
    if (!hideShortAudio) return songs
    return songs.filter { song ->
        song.isSample || song.durationMs >= SHORT_AUDIO_DURATION_MS
    }
}


