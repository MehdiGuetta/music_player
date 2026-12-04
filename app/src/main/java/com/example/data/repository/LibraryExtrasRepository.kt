package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.FavoriteEntity
import com.example.data.local.LyricsCacheEntity
import com.example.data.local.MusicDao
import com.example.data.local.OnlineArtworkEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSongCrossRef
import com.example.data.local.SongOverrideEntity
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.remote.LrcLibClient
import com.example.data.remote.LrcLibTrackDto
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
data class BackupSongOverride(
    val songId: String,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val discNumber: Int? = null,
    val trackNumber: Int? = null,
    val lyricsOffsetMs: Long = 0L,
)

@Serializable
data class BackupPlaylist(
    val name: String,
    val songIds: List<String>,
)

@Serializable
data class ResonanceBackup(
    val version: Int = 1,
    val favorites: List<String> = emptyList(),
    val playlists: List<BackupPlaylist> = emptyList(),
    val overrides: List<BackupSongOverride> = emptyList(),
)

/**
 * Features added on top of the core library: in-app tag edits, lyrics offset and match picking,
 * online cover art, playlist import/export and backup.
 */
class LibraryExtrasRepository(
    private val context: Context,
    private val musicDao: MusicDao,
    private val lrcLibClient: LrcLibClient = LrcLibClient(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = true
    }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()
    private val artworkMutex = Mutex()
    private val artworkInFlight = mutableSetOf<String>()

    // ---------- Tag edits & lyrics offset ----------

    val overridesFlow: Flow<Map<String, SongOverrideEntity>> =
        musicDao.observeSongOverrides().map { list -> list.associateBy { it.songId } }

    suspend fun saveTagEdits(
        songId: String,
        title: String?,
        artist: String?,
        album: String?,
        discNumber: Int?,
        trackNumber: Int?,
    ) = withContext(Dispatchers.IO) {
        val existing = musicDao.getSongOverride(songId)
        musicDao.upsertSongOverride(
            SongOverrideEntity(
                songId = songId,
                title = title?.trim()?.takeIf { it.isNotEmpty() },
                artist = artist?.trim()?.takeIf { it.isNotEmpty() },
                album = album?.trim()?.takeIf { it.isNotEmpty() },
                discNumber = discNumber?.takeIf { it > 0 },
                trackNumber = trackNumber?.takeIf { it > 0 },
                lyricsOffsetMs = existing?.lyricsOffsetMs ?: 0L,
            ),
        )
    }

    suspend fun setLyricsOffset(songId: String, offsetMs: Long) = withContext(Dispatchers.IO) {
        val existing = musicDao.getSongOverride(songId) ?: SongOverrideEntity(songId = songId)
        musicDao.upsertSongOverride(existing.copy(lyricsOffsetMs = offsetMs.coerceIn(-10_000L, 10_000L)))
    }

    // ---------- Lyrics match picking ----------

    suspend fun searchLyricsCandidates(query: String): List<LrcLibTrackDto> = withContext(Dispatchers.IO) {
        lrcLibClient.searchCandidates(query)
    }

    suspend fun chooseLyrics(songId: String, candidate: LrcLibTrackDto) = withContext(Dispatchers.IO) {
        val synced = candidate.syncedLyrics?.takeIf { it.isNotBlank() }
        val plain = candidate.plainLyrics?.takeIf { it.isNotBlank() }
        musicDao.upsertLyricsCache(
            LyricsCacheEntity(
                songId = songId,
                status = if (synced != null) "SYNCED" else "PLAIN",
                syncedLyrics = synced,
                plainLyrics = plain,
                fetchedAt = System.currentTimeMillis(),
            ),
        )
    }

    /** Saves lyrics typed in "Edit lyrics". LRC timestamps make them synced; blank text removes the edit. */
    suspend fun saveEditedLyrics(songId: String, text: String) = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            musicDao.deleteLyricsCache(songId)
            return@withContext
        }
        val isSynced = com.example.data.model.LrcParser.parse(trimmed).isNotEmpty()
        musicDao.upsertLyricsCache(
            LyricsCacheEntity(
                songId = songId,
                status = if (isSynced) "USER_SYNCED" else "USER_PLAIN",
                syncedLyrics = if (isSynced) trimmed else null,
                plainLyrics = if (isSynced) null else trimmed,
                fetchedAt = System.currentTimeMillis(),
            ),
        )
    }

    /** Raw text of the current lyrics for the editor (user edit, then cached download). */
    suspend fun currentLyricsText(songId: String): String = withContext(Dispatchers.IO) {
        val cached = musicDao.getLyricsCache(songId) ?: return@withContext ""
        cached.syncedLyrics?.takeIf { it.isNotBlank() } ?: cached.plainLyrics.orEmpty()
    }

    // ---------- Online cover art (iTunes Search API, no key needed) ----------

    val onlineArtworkFlow: Flow<Map<String, String>> = musicDao.observeOnlineArtwork().map { list ->
        list.mapNotNull { entity -> entity.imageUrl?.let { entity.albumKey to it } }.toMap()
    }

    suspend fun fetchOnlineArtwork(song: Song) = withContext(Dispatchers.IO) {
        val key = albumArtworkKey(song)
        val shouldFetch = artworkMutex.withLock {
            if (key in artworkInFlight) false else {
                artworkInFlight += key
                true
            }
        }
        if (!shouldFetch) return@withContext
        try {
            val existing = musicDao.getOnlineArtwork(key)
            val retryAfterMs = 7L * 24 * 60 * 60 * 1000
            if (existing != null &&
                (existing.imageUrl != null || System.currentTimeMillis() - existing.fetchedAt < retryAfterMs)
            ) {
                return@withContext
            }
            val term = listOf(song.artist, song.album)
                .filter { it.isNotBlank() && !it.startsWith("Unknown", ignoreCase = true) && it != "Single" }
                .joinToString(" ")
                .ifBlank { "${song.artist} ${song.title}" }
            val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
                .addQueryParameter("term", term)
                .addQueryParameter("entity", if (song.album == "Single") "song" else "album")
                .addQueryParameter("limit", "1")
                .build()
            val imageUrl = try {
                httpClient.newCall(Request.Builder().url(url).get().build()).execute().use { response ->
                    // Rate limited or server error: don't remember a miss, try again later.
                    if (!response.isSuccessful) return@withContext
                    val body = response.body?.string().orEmpty()
                    val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                    val first = root?.get("results")?.jsonArray?.firstOrNull() as? JsonObject
                    first?.get("artworkUrl100")?.jsonPrimitive?.content
                        ?.replace("100x100bb", "600x600bb")
                }
            } catch (_: IOException) {
                return@withContext // offline: try again another time
            }
            musicDao.upsertOnlineArtwork(OnlineArtworkEntity(albumKey = key, imageUrl = imageUrl))
        } finally {
            artworkMutex.withLock { artworkInFlight -= key }
        }
    }

    // ---------- Playlists as .m3u ----------

    suspend fun exportPlaylistM3u(uri: Uri, playlistName: String, songs: List<Song>) =
        withContext(Dispatchers.IO) {
            val text = buildString {
                appendLine("#EXTM3U")
                appendLine("#PLAYLIST:$playlistName")
                songs.forEach { song ->
                    appendLine("#EXTINF:${song.durationMs / 1000},${song.artist} - ${song.title}")
                    appendLine(song.filePath ?: song.uri.toString())
                }
            }
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) }
        }

    /** Reads an .m3u file and creates a playlist from the entries that match songs in the library. */
    suspend fun importPlaylistM3u(uri: Uri, library: List<Song>): Int = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: return@withContext 0
        val byPath = library.filter { it.filePath != null }.associateBy { it.filePath!!.lowercase() }
        val byFileName = library.filter { it.filePath != null }
            .associateBy { File(it.filePath!!).name.lowercase() }
        val byUri = library.associateBy { it.uri.toString() }
        var playlistName = displayNameFromUri(uri)?.substringBeforeLast('.') ?: "Imported playlist"
        val matched = mutableListOf<String>()
        text.lineSequence().map { it.trim() }.forEach { line ->
            when {
                line.isEmpty() -> Unit
                line.startsWith("#PLAYLIST:") -> playlistName = line.removePrefix("#PLAYLIST:").trim()
                line.startsWith("#") -> Unit
                else -> {
                    val normalized = line.replace('\\', '/')
                    val song = byUri[line]
                        ?: byPath[normalized.lowercase()]
                        ?: byFileName[normalized.substringAfterLast('/').lowercase()]
                    if (song != null && song.id !in matched) matched += song.id
                }
            }
        }
        if (matched.isEmpty()) return@withContext 0
        val playlistId = musicDao.insertPlaylist(PlaylistEntity(name = playlistName))
        musicDao.insertPlaylistSongs(matched.map { PlaylistSongCrossRef(playlistId = playlistId, songId = it) })
        matched.size
    }

    // ---------- Backup / restore ----------

    suspend fun exportBackup(uri: Uri, favorites: Set<String>, playlists: List<Playlist>) =
        withContext(Dispatchers.IO) {
            val backup = ResonanceBackup(
                favorites = favorites.toList(),
                playlists = playlists.map { BackupPlaylist(name = it.name, songIds = it.songIds) },
                overrides = musicDao.getAllSongOverrides().map {
                    BackupSongOverride(
                        songId = it.songId,
                        title = it.title,
                        artist = it.artist,
                        album = it.album,
                        discNumber = it.discNumber,
                        trackNumber = it.trackNumber,
                        lyricsOffsetMs = it.lyricsOffsetMs,
                    )
                },
            )
            context.contentResolver.openOutputStream(uri, "wt")?.use {
                it.write(json.encodeToString(backup).toByteArray())
            }
        }

    /** Restores favorites, playlists and tag edits. Returns false if the file is not a valid backup. */
    suspend fun importBackup(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: return@withContext false
        val backup = runCatching { json.decodeFromString<ResonanceBackup>(text) }.getOrNull()
            ?: return@withContext false
        backup.favorites.forEach { musicDao.insertFavorite(FavoriteEntity(songId = it)) }
        backup.playlists.forEach { playlist ->
            val id = musicDao.insertPlaylist(PlaylistEntity(name = playlist.name))
            musicDao.insertPlaylistSongs(playlist.songIds.map { PlaylistSongCrossRef(playlistId = id, songId = it) })
        }
        backup.overrides.forEach {
            musicDao.upsertSongOverride(
                SongOverrideEntity(
                    songId = it.songId,
                    title = it.title,
                    artist = it.artist,
                    album = it.album,
                    discNumber = it.discNumber,
                    trackNumber = it.trackNumber,
                    lyricsOffsetMs = it.lyricsOffsetMs,
                ),
            )
        }
        true
    }

    private fun displayNameFromUri(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()

    companion object {
        fun albumArtworkKey(song: Song): String =
            "${song.artist.trim().lowercase()}|${song.album.trim().lowercase()}"
    }
}

/** Applies the user's in-app tag edits on top of what was read from the files. */
fun applySongOverrides(songs: List<Song>, overrides: Map<String, SongOverrideEntity>): List<Song> {
    if (overrides.isEmpty()) return songs
    return songs.map { song ->
        val o = overrides[song.id] ?: return@map song
        if (o.title == null && o.artist == null && o.album == null && o.discNumber == null && o.trackNumber == null) {
            song
        } else {
            song.copy(
                title = o.title ?: song.title,
                artist = o.artist ?: song.artist,
                album = o.album ?: song.album,
                discNumber = o.discNumber ?: song.discNumber,
                trackNumber = o.trackNumber ?: song.trackNumber,
            )
        }
    }
}
