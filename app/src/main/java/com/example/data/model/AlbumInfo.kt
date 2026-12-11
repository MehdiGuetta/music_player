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

/** The record label, read from the copyright line ("℗ 2013 Fueled By Ramen" -> "Fueled By Ramen"). */
val AlbumInfo.label: String?
    get() {
        val text = copyright?.trim().orEmpty()
        if (text.isBlank()) return null
        return text
            .replace(Regex("^((℗|©|\\([pc]\\))\\s*)+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("^\\d{4}(\\s*,\\s*\\d{4})*\\s*"), "")
            .trim()
            .takeIf { it.isNotBlank() }
    }

/** Lowercase letters and digits only, with "(Deluxe)", "- Bonus Track", "feat." parts removed. */
fun normalizeForMatch(text: String): String =
    text.lowercase(Locale.ROOT)
        .replace(Regex("\\(.*?\\)|\\[.*?]"), " ")
        .replace(Regex("\\s-\\s.*$"), " ")
        .replace(Regex("\\b(feat|ft)\\.?\\b.*$"), " ")
        .replace(Regex("[^\\p{L}\\p{N}]+"), "")

/** Tracks of the fetched album that are not in the user's library (matched by title). */
fun AlbumInfo.missingTracks(localSongs: List<Song>): List<AlbumTrackInfo> {
    val local = localSongs.map { normalizeForMatch(it.title) }.filter { it.isNotBlank() }
    return tracks.filter { track ->
        val key = normalizeForMatch(track.title)
        key.isNotBlank() && local.none { it == key || it.contains(key) || key.contains(it) }
    }
}
