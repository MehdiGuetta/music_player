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
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val genre: String? = null,
    val albumArtist: String? = null,
    val year: Int? = null,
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
data class AlbumDiscGroup(
    val discNumber: Int,
    val songs: List<Song>,
)

@Immutable
data class AlbumGroup(
    val key: String,
    val name: String,
    val artist: String,
    val coverSong: Song,
    val songs: List<Song>,
    val discGroups: List<AlbumDiscGroup> = emptyList(),
)

@Immutable
data class ArtistGroup(
    val key: String,
    val name: String,
    val coverSong: Song,
    val songs: List<Song>,
)

data class TrackTag(
    val discNumber: Int?,
    val trackNumber: Int?,
)

fun parseMediaStoreTrack(rawTrack: Int): TrackTag {
    if (rawTrack <= 0) return TrackTag(discNumber = null, trackNumber = null)
    val disc = (rawTrack / 1000).takeIf { it > 0 }
    val track = (rawTrack % 1000).takeIf { it > 0 }
    return TrackTag(discNumber = disc, trackNumber = track)
}

private val DISC_NUMBER_REGEX = Regex("""\d+""")
private val LIVE_VERSION_REGEX = Regex("""(?i)(?:\s[-–—]\s*live\b|[\(\[]\s*live\b)""")
private val FILENAME_DISC_KEYWORD_REGEX = Regex("""(?i)\b(?:disc|disk|cd)\s*0*([1-9]\d?)\b""")
private val FILENAME_DISC_TRACK_PREFIX_REGEX = Regex("""^0*([1-9]\d?)\s*[-._]\s*0*(\d{1,3})(?:\D|$)""")

fun parseMediaStoreDiscNumber(rawDisc: String?): Int? {
    val beforeSlash = rawDisc?.substringBefore('/')?.trim() ?: return null
    val match = DISC_NUMBER_REGEX.find(beforeSlash) ?: return null
    return match.value.toIntOrNull()?.takeIf { it > 0 }
}

private fun isLiveEditionSong(song: Song): Boolean {
    if (LIVE_VERSION_REGEX.containsMatchIn(song.title)) return true
    val fileStem = song.displayName?.substringBeforeLast('.')
        ?: song.filePath?.replace('\\', '/')?.substringAfterLast('/')?.substringBeforeLast('.')
    return fileStem != null && LIVE_VERSION_REGEX.containsMatchIn(fileStem)
}

private fun inferDiscFromFilename(song: Song): Int? {
    val fileStem = song.displayName?.substringBeforeLast('.')?.trim()
        ?: song.filePath?.replace('\\', '/')?.substringAfterLast('/')?.substringBeforeLast('.')?.trim()
        ?: return null
    if (fileStem.isEmpty()) return null

    FILENAME_DISC_KEYWORD_REGEX.find(fileStem)?.let { match ->
        val disc = match.groupValues[1].toIntOrNull()
        if (disc != null && disc > 0) return disc
    }

    val expectedTrack = song.trackNumber?.takeIf { it > 0 } ?: return null
    FILENAME_DISC_TRACK_PREFIX_REGEX.find(fileStem)?.let { match ->
        val disc = match.groupValues[1].toIntOrNull()
        val track = match.groupValues[2].toIntOrNull()
        if (disc != null && disc in 1..99 && track == expectedTrack) {
            return disc
        }
    }
    return null
}

private fun assignSequentialDiscsByTrackOccurrence(
    songs: List<Song>,
    startDisc: Int,
): Pair<List<Pair<Int, Song>>, Int> {
    val sorted = songs.sortedWith(
        compareBy<Song>(
            { it.trackNumber!! },
            { it.title.lowercase() },
        ),
    )
    val trackOccurrences = mutableMapOf<Int, Int>()
    var maxDiscUsed = startDisc
    val assignments = sorted.map { song ->
        val track = song.trackNumber!!
        val offset = trackOccurrences[track] ?: 0
        trackOccurrences[track] = offset + 1
        val disc = startDisc + offset
        if (disc > maxDiscUsed) maxDiscUsed = disc
        disc to song
    }
    return assignments to maxDiscUsed
}

val ALBUM_SONG_COMPARATOR: Comparator<Song> = Comparator { a, b ->
    val aTrack = a.trackNumber?.takeIf { it > 0 }
    val bTrack = b.trackNumber?.takeIf { it > 0 }
    val aDisc = a.discNumber?.takeIf { it > 0 }
    val bDisc = b.discNumber?.takeIf { it > 0 }
    val aHasOrder = aTrack != null || aDisc != null
    val bHasOrder = bTrack != null || bDisc != null
    if (aHasOrder != bHasOrder) {
        return@Comparator if (aHasOrder) -1 else 1
    }
    if (aHasOrder && bHasOrder) {
        val aDiscOrd = aDisc ?: 1
        val bDiscOrd = bDisc ?: 1
        if (aDiscOrd != bDiscOrd) return@Comparator aDiscOrd.compareTo(bDiscOrd)
        val aTrackOrd = aTrack ?: Int.MAX_VALUE
        val bTrackOrd = bTrack ?: Int.MAX_VALUE
        if (aTrackOrd != bTrackOrd) return@Comparator aTrackOrd.compareTo(bTrackOrd)
    }
    a.title.lowercase().compareTo(b.title.lowercase())
}

data class AlbumDiscOrganization(
    val sortedSongs: List<Song>,
    val discGroups: List<AlbumDiscGroup>,
)

private fun discFolderKey(song: Song): String? {
    val rel = song.relativePath
        ?.replace('\\', '/')
        ?.trim()
        ?.trimEnd('/')
        ?.takeIf { it.isNotEmpty() }
    if (rel != null) return rel.lowercase()
    return song.filePath
        ?.replace('\\', '/')
        ?.substringBeforeLast('/', "")
        ?.trim()
        ?.trimEnd('/')
        ?.takeIf { it.isNotEmpty() }
        ?.lowercase()
}

/**
 * Entry point for disc grouping. Uses tag/folder/filename based grouping first; if that leaves live
 * and studio versions mixed together inside the same disc (typical when disc tags are missing or
 * wrong), the album is regrouped as Disc 1 = live versions, Disc 2 = studio versions.
 */
fun organizeAlbumDiscs(songs: List<Song>): AlbumDiscOrganization {
    val byTags = organizeAlbumDiscsByTags(songs)
    return regroupLiveAndStudio(songs, byTags) ?: byTags
}

private const val MIN_SONGS_PER_COHORT = 3

private fun regroupLiveAndStudio(
    songs: List<Song>,
    current: AlbumDiscOrganization,
): AlbumDiscOrganization? {
    val live = songs.filter(::isLiveEditionSong)
    val studio = songs.filterNot(::isLiveEditionSong)
    if (live.size < MIN_SONGS_PER_COHORT || studio.size < MIN_SONGS_PER_COHORT) return null

    val liveIds = live.map { it.id }.toSet()
    val mixed = current.discGroups.any { group ->
        val liveInGroup = group.songs.count { it.id in liveIds }
        liveInGroup >= 2 && group.songs.size - liveInGroup >= 2
    }
    if (!mixed) return null

    // Keep the order the songs already had inside their original disc/track sequence.
    val originalOrder = current.sortedSongs.withIndex().associate { it.value.id to it.index }
    fun renumber(cohort: List<Song>, disc: Int): AlbumDiscGroup {
        val ordered = cohort.sortedBy { originalOrder[it.id] ?: Int.MAX_VALUE }
        return AlbumDiscGroup(
            discNumber = disc,
            songs = ordered.mapIndexed { index, song ->
                song.copy(discNumber = disc, trackNumber = index + 1)
            },
        )
    }

    val groups = listOf(renumber(live, 1), renumber(studio, 2))
    return AlbumDiscOrganization(
        sortedSongs = groups.flatMap { it.songs },
        discGroups = groups,
    )
}

private fun organizeAlbumDiscsByTags(songs: List<Song>): AlbumDiscOrganization {
    if (songs.isEmpty()) {
        return AlbumDiscOrganization(sortedSongs = emptyList(), discGroups = emptyList())
    }

    val albumTitle = songs.first().album.trim()
    val explicitDiscSongs = mutableListOf<Pair<Int, Song>>()
    val noDiscWithTrack = mutableListOf<Song>()
    val noDiscNoTrack = mutableListOf<Song>()

    for (song in songs) {
        val explicitDisc = song.discNumber?.takeIf { it > 0 }
        val track = song.trackNumber?.takeIf { it > 0 }
        when {
            explicitDisc != null -> explicitDiscSongs += explicitDisc to song
            track != null -> noDiscWithTrack += song
            else -> noDiscNoTrack += song
        }
    }

    val inferredDiscSongs = mutableListOf<Pair<Int, Song>>()
    if (noDiscWithTrack.isNotEmpty()) {
        val hasRepeatingTracks = noDiscWithTrack
            .groupingBy { it.trackNumber!! }
            .eachCount()
            .values
            .any { it > 1 }

        if (!hasRepeatingTracks) {
            val disc1ExplicitTracks = explicitDiscSongs
                .filter { it.first == 1 }
                .mapNotNull { it.second.trackNumber?.takeIf { t -> t > 0 } }
                .toSet()
            val targetDisc = if (disc1ExplicitTracks.isNotEmpty() &&
                noDiscWithTrack.any { it.trackNumber in disc1ExplicitTracks }
            ) {
                explicitDiscSongs.maxOf { it.first } + 1
            } else {
                1
            }
            for (song in noDiscWithTrack) {
                inferredDiscSongs += targetDisc to song
            }
        } else {
            val folders = noDiscWithTrack.map(::discFolderKey)
            val allHaveFolders = folders.all { it != null }
            val distinctFolderCount = folders.filterNotNull().distinct().size
            val filenameDiscs = noDiscWithTrack.map(::inferDiscFromFilename)
            val allHaveFilenameDiscs = filenameDiscs.all { it != null } &&
                filenameDiscs.filterNotNull().distinct().size >= 2

            if (allHaveFolders && distinctFolderCount >= 2) {
                val sortedByFolder = noDiscWithTrack.sortedWith(
                    compareBy<Song>(
                        { discFolderKey(it).orEmpty() },
                        { it.trackNumber!! },
                        { it.title.lowercase() },
                    ),
                )
                val folderBatches = mutableListOf<List<Song>>()
                var currentFolder: String? = null
                var currentBatch = mutableListOf<Song>()
                for (song in sortedByFolder) {
                    val folder = discFolderKey(song).orEmpty()
                    if (currentFolder != null && folder != currentFolder) {
                        folderBatches += currentBatch
                        currentBatch = mutableListOf()
                    }
                    currentFolder = folder
                    currentBatch += song
                }
                if (currentBatch.isNotEmpty()) {
                    folderBatches += currentBatch
                }

                var currentDisc = 1
                val seenTracksInDisc = mutableSetOf<Int>()
                for (batch in folderBatches) {
                    val batchTracks = batch.map { it.trackNumber!! }
                    if (seenTracksInDisc.isNotEmpty() && batchTracks.any { it in seenTracksInDisc }) {
                        currentDisc++
                        seenTracksInDisc.clear()
                    }
                    val perTrackCounts = mutableMapOf<Int, Int>()
                    for (song in batch) {
                        val track = song.trackNumber!!
                        val repeatOffset = perTrackCounts[track] ?: 0
                        perTrackCounts[track] = repeatOffset + 1
                        inferredDiscSongs += (currentDisc + repeatOffset) to song
                        if (repeatOffset == 0) {
                            seenTracksInDisc.add(track)
                        }
                    }
                    val maxOffset = (perTrackCounts.values.maxOrNull() ?: 1) - 1
                    if (maxOffset > 0) {
                        currentDisc += maxOffset
                        seenTracksInDisc.clear()
                    }
                }
            } else if (allHaveFilenameDiscs) {
                noDiscWithTrack.forEachIndexed { index, song ->
                    inferredDiscSongs += (filenameDiscs[index] ?: 1) to song
                }
            } else {
                val liveSongs = noDiscWithTrack.filter(::isLiveEditionSong)
                val studioSongs = noDiscWithTrack.filterNot(::isLiveEditionSong)
                val liveTracks = liveSongs.map { it.trackNumber!! }.toSet()
                val studioTracks = studioSongs.map { it.trackNumber!! }.toSet()
                val cohortsOverlapOnTracks = liveSongs.isNotEmpty() &&
                    studioSongs.isNotEmpty() &&
                    liveTracks.any { it in studioTracks }

                if (cohortsOverlapOnTracks) {
                    val liveIsDiscOne = albumTitle.contains("live", ignoreCase = true)
                    val firstCohort = if (liveIsDiscOne) liveSongs else studioSongs
                    val secondCohort = if (liveIsDiscOne) studioSongs else liveSongs

                    val (firstAssignments, lastDiscOfFirst) = assignSequentialDiscsByTrackOccurrence(
                        songs = firstCohort,
                        startDisc = 1,
                    )
                    val (secondAssignments, _) = assignSequentialDiscsByTrackOccurrence(
                        songs = secondCohort,
                        startDisc = lastDiscOfFirst + 1,
                    )
                    inferredDiscSongs += firstAssignments
                    inferredDiscSongs += secondAssignments
                } else {
                    val (assignments, _) = assignSequentialDiscsByTrackOccurrence(
                        songs = noDiscWithTrack,
                        startDisc = 1,
                    )
                    inferredDiscSongs += assignments
                }
            }
        }
    }

    val orderedWithDisc = (explicitDiscSongs + inferredDiscSongs).sortedWith(
        compareBy<Pair<Int, Song>>(
            { it.first },
            { it.second.trackNumber?.takeIf { t -> t > 0 } ?: Int.MAX_VALUE },
            { it.second.title.lowercase() },
        ),
    )

    val sortedUntagged = noDiscNoTrack.sortedBy { it.title.lowercase() }

    val baseGroups = orderedWithDisc
        .groupBy(keySelector = { it.first }, valueTransform = { it.second })
        .entries
        .sortedBy { it.key }
        .map { (disc, discSongs) -> AlbumDiscGroup(discNumber = disc, songs = discSongs) }

    val discGroups = when {
        sortedUntagged.isEmpty() -> baseGroups
        baseGroups.isEmpty() -> listOf(AlbumDiscGroup(discNumber = 1, songs = sortedUntagged))
        else -> baseGroups.dropLast(1) + baseGroups.last().let { last ->
            last.copy(songs = last.songs + sortedUntagged)
        }
    }

    return AlbumDiscOrganization(
        sortedSongs = discGroups.flatMap { it.songs },
        discGroups = discGroups,
    )
}

/**
 * Who an album is by. Uses the "album artist" tag when the songs agree on one; otherwise the
 * main artist of most songs ("Ed Sheeran" when some tracks are "Rudimental/Ed Sheeran" or
 * "feat." collaborations). "Various Artists" only for real compilations.
 */
fun albumDisplayArtist(songs: List<Song>): String {
    if (songs.isEmpty()) return "Unknown Artist"
    val tagged = songs.mapNotNull { it.albumArtist?.trim()?.takeIf { aa -> aa.isNotBlank() } }
    val topTag = tagged.groupingBy { it.lowercase() }.eachCount().maxByOrNull { it.value }
    if (topTag != null && topTag.value * 2 >= songs.size && topTag.key != "various artists") {
        return tagged.first { it.lowercase() == topTag.key }
    }
    val distinct = songs.map { it.artist.trim().ifEmpty { "Unknown Artist" } }.distinctBy { it.lowercase() }
    if (distinct.size == 1) return distinct.first()
    return primaryArtistOf(songs) ?: "Various Artists"
}

/** The artist named on at least 60% of [songs] (counting every name in "A/B", "A & B", "A feat. B"). */
fun primaryArtistOf(songs: List<Song>): String? {
    if (songs.isEmpty()) return null
    // 1) The whole name without "feat." guests ("Simon & Garfunkel", "Tyler, The Creator")
    val feat = Regex("\\s*[(\\[]?\\b(feat|ft|featuring)\\b\\.?.*$", RegexOption.IGNORE_CASE)
    val whole = songs.map { it.artist.replace(feat, "").trim() }.filter { it.isNotBlank() }
    whole.groupingBy { it.lowercase() }.eachCount().maxByOrNull { it.value }?.let { top ->
        if (top.value * 10 >= songs.size * 6) return whole.first { it.lowercase() == top.key }
    }
    // 2) Each name in "A/B", "A; B", "A & B", "A feat. B"
    val splitter = Regex("\\s*(/|;|&|\\bfeat\\b\\.?|\\bft\\b\\.?|\\bfeaturing\\b)\\s*", RegexOption.IGNORE_CASE)
    val counts = HashMap<String, Int>()
    val spelling = HashMap<String, String>()
    songs.forEach { song ->
        song.artist.split(splitter)
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("Unknown", ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .forEach { name ->
                val key = name.lowercase()
                counts[key] = (counts[key] ?: 0) + 1
                spelling.putIfAbsent(key, name)
            }
    }
    val best = counts.maxByOrNull { it.value } ?: return null
    return if (best.value * 10 >= songs.size * 6) spelling[best.key] else null
}

fun groupSongsIntoAlbums(songs: List<Song>): List<AlbumGroup> {
    if (songs.isEmpty()) return emptyList()
    return songs
        .groupBy { song ->
            song.album.trim().ifEmpty { "Unknown Album" }.lowercase()
        }
        .map { (key, groupSongs) ->
            val organization = organizeAlbumDiscs(groupSongs)
            val sortedSongs = organization.sortedSongs
            val albumName = sortedSongs.first().album.trim().ifEmpty { "Unknown Album" }
            val displayArtist = albumDisplayArtist(sortedSongs)
            val coverSong = sortedSongs.firstOrNull {
                it.fallbackDrawableResId != null || it.artworkUri != null
            } ?: sortedSongs.first()
            AlbumGroup(
                key = key,
                name = albumName,
                artist = displayArtist,
                coverSong = coverSong,
                songs = sortedSongs,
                discGroups = organization.discGroups,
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



/** Folder a song is stored in, e.g. "Music/Ed Sheeran" (used by the Folders view and "Go to folder"). */
fun songFolderKey(song: Song): String =
    song.relativePath?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
        ?: song.filePath?.replace('\\', '/')?.substringBeforeLast('/', "")?.takeIf { it.isNotEmpty() }
        ?: "Other"

/** Release year of an album: the most common year among its songs. */
val AlbumGroup.year: Int?
    get() = songs.mapNotNull { it.year }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

/** Total length of an album in milliseconds. */
val AlbumGroup.totalDurationMs: Long
    get() = songs.sumOf { it.durationMs }

/** Newest "date added" among the album's songs (for "Recently added" sorting). */
val AlbumGroup.latestDateAddedSec: Long
    get() = songs.maxOfOrNull { it.dateAddedSec } ?: 0L

/** Genres found in the album, most common first. */
val AlbumGroup.genres: List<String>
    get() = songs.mapNotNull { it.genre }.groupingBy { it }.eachCount().entries
        .sortedByDescending { it.value }.map { it.key }
