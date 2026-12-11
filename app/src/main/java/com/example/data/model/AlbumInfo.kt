package com.example.data.model

import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.Serializable

/** Exact album details fetched from the iTunes / Apple Music catalogue and saved on the phone. */
@Serializable
data class AlbumInfo(
    val collectionId: Long,
    val name: String,
    val artist: String,
    /** ISO date from the catalogue, e.g. 2013-01-08T08:00:00Z */
    val releaseDate: String? = null,
    val genre: String? = null,
    val copyright: String? = null,
    val trackCount: Int = 0,
    val discCount: Int = 1,
    val explicit: Boolean = false,
    val artworkUrl: String? = null,
    val storeUrl: String? = null,
    val tracks: List<AlbumTrackInfo> = emptyList(),
    val fetchedAt: Long = 0L,
)

@Serializable
data class AlbumTrackInfo(
    val disc: Int = 1,
    val number: Int = 0,
    val title: String,
    val durationMs: Long = 0L,
)

/** One search result shown in the "pick the right album" list. */
@Serializable
data class AlbumCandidate(
    val collectionId: Long,
    val name: String,
    val artist: String,
    val releaseDate: String? = null,
    val trackCount: Int = 0,
    val genre: String? = null,
    val artworkUrl: String? = null,
)

data class AlbumInfoSearchState(
    val albumKey: String? = null,
    val query: String = "",
    val isLoading: Boolean = false,
    val searched: Boolean = false,
    val results: List<AlbumCandidate> = emptyList(),
    val error: String? = null,
    /** Result being downloaded after the user picked it. */
    val applyingId: Long? = null,
)

val AlbumInfo.releaseYear: Int?
    get() = releaseDate?.take(4)?.toIntOrNull()

val AlbumCandidate.releaseYear: Int?
    get() = releaseDate?.take(4)?.toIntOrNull()

/** "8 Jan 2013" in the phone's language, or the year alone if the date can't be read. */
fun AlbumInfo.formattedReleaseDate(): String? {
    val raw = releaseDate ?: return null
    return runCatching {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val date = parser.parse(raw.take(10)) ?: return@runCatching null
        DateFormat.getDateInstance(DateFormat.MEDIUM).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(date)
    }.getOrNull() ?: releaseYear?.toString()
}

/**
 * The record label, read from the copyright line and kept short:
 * "℗ 2015 Fueled By Ramen LLC for the United States and WEA International..." -> "Fueled By Ramen".
 */
val AlbumInfo.label: String?
    get() {
        val text = copyright?.trim().orEmpty()
        if (text.isBlank()) return null
        val name = text
            .replace(Regex("^((℗|©|\\([pc]\\))\\s*)+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("^\\d{4}(\\s*,\\s*\\d{4})*\\s*"), "")
            // Cut the legal tail: "... for the United States", "..., a division of ...", "... under license ..."
            .split(
                Regex(
                    "\\s+for\\s+the\\s+|,\\s*a\\s+|\\s+under\\s+|\\s+distributed\\s+by\\s+|\\.\\s+|\\s+/\\s+|;",
                    RegexOption.IGNORE_CASE,
                ),
            )
            .first()
            .replace(Regex("[,\\s]+(llc|inc\\.?|ltd\\.?|limited|gmbh|s\\.a\\.)$", RegexOption.IGNORE_CASE), "")
            .trim()
        return name.takeIf { it.isNotBlank() }
    }

/** Lowercase letters and digits only, with "(Deluxe)", "- Bonus Track", "feat." parts removed. */
fun normalizeForMatch(text: String): String =
    text.lowercase(Locale.ROOT)
        .replace(Regex("\\(.*?\\)|\\[.*?]"), " ")
        .replace(Regex("\\s-\\s.*$"), " ")
        .replace(Regex("\\b(feat|ft)\\.?\\b.*$"), " ")
        .replace(Regex("[^\\p{L}\\p{N}]+"), "")

/** Letters and digits only, keeping words in brackets ("+-=÷× (Tour Collection: Live)" -> "tourcollectionlive"). */
fun looseKey(text: String): String =
    text.lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]+"), "")

private val JUNK_SUFFIX = Regex(
    "\\s*[-–—|:]\\s*(www\\.)?[a-z0-9-]+\\.(com|net|org|io|me|cc|to|co|info|xyz|ru|fm|app)\\b.*$",
    RegexOption.IGNORE_CASE,
)
private val JUNK_BRACKET = Regex(
    "\\s*[\\[(]\\s*(www\\.)?[a-z0-9-]+\\.(com|net|org|io|me|cc|to|co|info|xyz|ru|fm|app)\\s*[\\])]",
    RegexOption.IGNORE_CASE,
)

/** Removes download-site tags from a song name: "Not Today - SpotubeDL.com" -> "Not Today". */
fun cleanSongTitle(title: String): String {
    val cleaned = title.replace(JUNK_BRACKET, "").replace(JUNK_SUFFIX, "").trim()
    return cleaned.ifBlank { title }
}

/** Same key the album list groups by (album name, lowercase). */
fun albumKeyOf(song: Song): String = song.album.trim().ifEmpty { "Unknown Album" }.lowercase()

/**
 * Applies fetched album details to the songs themselves, so the right names, track and disc
 * numbers, year, genre and album artist show everywhere (lists, player, notification).
 * Songs are matched to the album's tracks by name, then by length. Download-site tags are
 * removed from every song name.
 */
fun applyAlbumInfo(songs: List<Song>, infoByAlbum: Map<String, AlbumInfo>): List<Song> {
    if (songs.isEmpty()) return songs
    val cleaned = songs.map { song ->
        val title = cleanSongTitle(song.title)
        if (title == song.title) song else song.copy(title = title)
    }
    if (infoByAlbum.isEmpty()) return cleaned
    val result = cleaned.toMutableList()
    cleaned.withIndex()
        .groupBy({ albumKeyOf(it.value) }, { it })
        .forEach { (key, albumSongs) ->
            val info = infoByAlbum[key] ?: return@forEach
            val used = HashSet<Int>()
            val year = info.releaseYear
            // Songs whose names match first, so length-only matches can't steal their tracks
            val ordered = albumSongs.sortedByDescending { indexed ->
                val k = normalizeForMatch(indexed.value.title)
                info.tracks.any { normalizeForMatch(it.title) == k }
            }
            ordered.forEach { (index, song) ->
                val trackIndex = matchTrack(song, info.tracks, used)
                val track = trackIndex?.let { info.tracks[it] }
                if (trackIndex != null) used += trackIndex
                result[index] = song.copy(
                    title = track?.title ?: song.title,
                    trackNumber = track?.number?.takeIf { it > 0 } ?: song.trackNumber,
                    discNumber = when {
                        track == null -> song.discNumber
                        info.discCount > 1 -> track.disc
                        else -> 1
                    },
                    year = year ?: song.year,
                    genre = info.genre ?: song.genre,
                    albumArtist = info.artist.takeIf { it.isNotBlank() } ?: song.albumArtist,
                )
            }
        }
    return result
}

/** Index of the album track that is this song: same name (closest length wins), else same length. */
private fun matchTrack(song: Song, tracks: List<AlbumTrackInfo>, used: Set<Int>): Int? {
    val key = normalizeForMatch(song.title)
    val loose = looseKey(song.title)
    fun lengthGap(i: Int): Long =
        if (tracks[i].durationMs > 0 && song.durationMs > 0) kotlin.math.abs(tracks[i].durationMs - song.durationMs) else 0L
    val free = tracks.indices.filter { it !in used }
    if (key.isNotBlank()) {
        val exact = free.filter { normalizeForMatch(tracks[it].title) == key || looseKey(tracks[it].title) == loose }
        if (exact.isNotEmpty()) return exact.minByOrNull(::lengthGap)
        val partial = free.filter {
            val other = normalizeForMatch(tracks[it].title)
            other.isNotBlank() && (other.contains(key) || key.contains(other))
        }
        if (partial.isNotEmpty()) return partial.minByOrNull(::lengthGap)
    }
    // No name match (names in another language, typos...): accept a near-identical length
    if (song.durationMs <= 0) return null
    return free
        .filter { tracks[it].durationMs > 0 && lengthGap(it) <= 1_500L }
        .minByOrNull(::lengthGap)
}

/** Tracks of the fetched album that are not in the user's library (matched by title). */
fun AlbumInfo.missingTracks(localSongs: List<Song>): List<AlbumTrackInfo> {
    val local = localSongs.map { normalizeForMatch(it.title) }.filter { it.isNotBlank() }
    return tracks.filter { track ->
        val key = normalizeForMatch(track.title)
        key.isNotBlank() && local.none { it == key || it.contains(key) || key.contains(it) }
    }
}
