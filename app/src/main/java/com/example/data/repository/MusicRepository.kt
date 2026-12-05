package com.example.data.repository

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.MetadataRetriever
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import com.example.R
import com.example.data.local.FavoriteEntity
import com.example.data.local.LyricsCacheEntity
import com.example.data.local.MusicDao
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSongCrossRef
import com.example.data.model.LrcParser
import com.example.data.model.LyricsContent
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.model.parseMediaStoreDiscNumber
import com.example.data.model.parseMediaStoreTrack
import com.example.data.remote.LrcLibClient
import com.example.data.remote.LrcLibFetchResult
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class LibraryScanResult(
    val songs: List<Song>,
    val isUsingSampleTracks: Boolean,
    /** Songs whose files have been opened to read disc tags (including earlier scans). */
    val probedIds: Set<String> = emptySet(),
)

class MusicRepository(
    private val context: Context,
    private val musicDao: MusicDao,
    private val lrcLibClient: LrcLibClient = LrcLibClient(),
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

    /**
     * [previousSongs]/[previouslyProbed] come from the last scan: files already opened for disc
     * tags are not opened again (that was the slow part of every scan).
     */
    suspend fun scanLibrary(
        previousSongs: List<Song> = emptyList(),
        previouslyProbed: Set<String> = emptySet(),
    ): LibraryScanResult = withContext(Dispatchers.IO) {
        val deviceSongs = queryDeviceSongs()
        if (deviceSongs.isNotEmpty()) {
            val probed = previouslyProbed.toMutableSet()
            val enriched = enrichMissingDiscTags(deviceSongs, previousSongs.associateBy { it.id }, probed)
            probed.retainAll(deviceSongs.mapTo(HashSet()) { it.id })
            LibraryScanResult(songs = enriched, isUsingSampleTracks = false, probedIds = probed)
        } else {
            LibraryScanResult(songs = bundledSampleSongs(), isUsingSampleTracks = true)
        }
    }

    private fun enrichMissingDiscTags(
        songs: List<Song>,
        previousById: Map<String, Song> = emptyMap(),
        probedIds: MutableSet<String> = mutableSetOf(),
    ): List<Song> {
        if (songs.size < 2) return songs
        val albumIndices = songs.indices.groupBy { index ->
            songs[index].album.trim().ifEmpty { "Unknown Album" }.lowercase()
        }
        val indicesToProbe = mutableListOf<Int>()
        for (indices in albumIndices.values) {
            if (indices.size < 2) continue
            val albumSongs = indices.map { songs[it] }
            val hasMissingDisc = albumSongs.any { (it.discNumber ?: 0) <= 0 }
            val hasExplicitDisc = albumSongs.any { (it.discNumber ?: 0) > 0 }
            val hasRepeatingTracks = albumSongs
                .mapNotNull { it.trackNumber?.takeIf { t -> t > 0 } }
                .groupingBy { it }
                .eachCount()
                .values
                .any { it > 1 }
            if (hasRepeatingTracks || (hasMissingDisc && hasExplicitDisc)) {
                for (idx in indices) {
                    val song = songs[idx]
                    if (!song.isSample && (hasRepeatingTracks || (song.discNumber ?: 0) <= 0)) {
                        indicesToProbe += idx
                    }
                }
            }
        }
        if (indicesToProbe.isEmpty()) return songs

        val updated = songs.toMutableList()
        for (idx in indicesToProbe) {
            val song = updated[idx]
            // Already read on an earlier scan and the file is unchanged: reuse that result
            val previous = previousById[song.id]
            if (song.id in probedIds && previous != null &&
                previous.dateAddedSec == song.dateAddedSec && previous.durationMs == song.durationMs
            ) {
                updated[idx] = song.copy(
                    discNumber = previous.discNumber ?: song.discNumber,
                    trackNumber = song.trackNumber ?: previous.trackNumber,
                )
                continue
            }
            probedIds += song.id
            val directTag = AudioTagReader.readFromUri(context, song.uri, song.filePath)
            val retrievedDisc = directTag?.discNumber
                ?: readDiscTagFromMedia3Retriever(song)
                ?: readDiscTagFromNativeRetriever(song)
            val resolvedTrack = song.trackNumber ?: directTag?.trackNumber
            if (retrievedDisc != null || resolvedTrack != song.trackNumber) {
                updated[idx] = song.copy(
                    discNumber = retrievedDisc ?: song.discNumber,
                    trackNumber = resolvedTrack,
                )
            }
        }
        return updated
    }

    @OptIn(UnstableApi::class)
    private fun readDiscTagFromMedia3Retriever(song: Song): Int? {
        if (song.isSample) return null
        return runCatching {
            val trackGroups = MetadataRetriever
                .retrieveMetadata(context, MediaItem.fromUri(song.uri))
                .get(2, TimeUnit.SECONDS)

            for (i in 0 until trackGroups.length) {
                val group = trackGroups[i]
                for (j in 0 until group.length) {
                    val metadata = group.getFormat(j).metadata ?: continue
                    val populated = MediaMetadata.Builder()
                        .populateFromMetadata(metadata)
                        .build()
                    populated.discNumber?.takeIf { it > 0 }?.let { return@runCatching it }

                    for (k in 0 until metadata.length()) {
                        val entry = metadata[k]
                        when (entry) {
                            is VorbisComment -> {
                                val key = entry.key.trim().uppercase()
                                if (key == "DISCNUMBER" || key == "DISC" || key == "DISC_NUMBER" || key == "TPOS") {
                                    parseMediaStoreDiscNumber(entry.value)?.let { return@runCatching it }
                                }
                            }
                            is TextInformationFrame -> {
                                if (entry.id.equals("TPOS", ignoreCase = true) ||
                                    entry.id.equals("TPA", ignoreCase = true)
                                ) {
                                    entry.values.firstOrNull()?.let(::parseMediaStoreDiscNumber)
                                        ?.let { return@runCatching it }
                                }
                            }
                        }
                    }
                }
            }
            null
        }.getOrNull()
    }

    private fun readDiscTagFromNativeRetriever(song: Song): Int? {
        if (song.isSample) return null
        val retriever = MediaMetadataRetriever()
        return try {
            try {
                retriever.setDataSource(context, song.uri)
            } catch (_: Throwable) {
                val path = song.filePath?.takeIf { it.isNotBlank() } ?: return null
                retriever.setDataSource(path)
            }
            parseMediaStoreDiscNumber(
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER),
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun queryDeviceSongs(): List<Song> {
        val songs = mutableListOf<Song>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.DISC_NUMBER)
                add(MediaStore.Audio.Media.GENRE)
                add(MediaStore.Audio.Media.ALBUM_ARTIST)
            }
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
                add(MediaStore.Audio.Media.DISPLAY_NAME)
            }
        }.toTypedArray()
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
                val trackCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val discCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.DISC_NUMBER)
                } else {
                    -1
                }
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                } else {
                    -1
                }
                val albumArtistCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
                } else {
                    -1
                }
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    -1
                }
                val displayNameCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                } else {
                    -1
                }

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
                    val rawTrack = if (trackCol >= 0 && !cursor.isNull(trackCol)) {
                        cursor.getInt(trackCol)
                    } else {
                        0
                    }
                    val trackTag = parseMediaStoreTrack(rawTrack)
                    val rawDisc = if (discCol >= 0 && !cursor.isNull(discCol)) {
                        cursor.getString(discCol)
                    } else {
                        null
                    }
                    val discNumber = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        parseMediaStoreDiscNumber(rawDisc) ?: trackTag.discNumber
                    } else {
                        trackTag.discNumber
                    }
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val relativePath = if (relPathCol >= 0) cursor.getString(relPathCol) else null
                    val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol) else null
                    val albumArtist = if (albumArtistCol >= 0) {
                        cursor.getString(albumArtistCol)?.trim()?.takeIf { it.isNotEmpty() && it != "<unknown>" }
                    } else {
                        null
                    }
                    val genre = if (genreCol >= 0) {
                        cursor.getString(genreCol)?.trim()?.takeIf { it.isNotEmpty() && it != "<unknown>" }
                    } else {
                        null
                    }

                    val year = if (yearCol >= 0 && !cursor.isNull(yearCol)) {
                        cursor.getInt(yearCol).takeIf { it in 1000..2999 }
                    } else {
                        null
                    }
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
                            filePath = filePath,
                            relativePath = relativePath,
                            displayName = displayName,
                            trackNumber = trackTag.trackNumber,
                            discNumber = discNumber,
                            genre = genre,
                            albumArtist = albumArtist,
                            year = year,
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
                trackNumber = 1,
                discNumber = 1,
                genre = "Electronic",
                albumArtist = "Luna & Vesper",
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
                trackNumber = 1,
                discNumber = 1,
                genre = "Ambient",
                albumArtist = "Kairo Vale",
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
                trackNumber = 1,
                discNumber = 1,
                genre = "Indie Instrumental",
                albumArtist = "Moss & Glass",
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
                trackNumber = 1,
                discNumber = 1,
                genre = "Synthwave",
                albumArtist = "Aria Sol",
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

    suspend fun loadLyricsForSong(
        song: Song,
        lyricsFolderUri: String? = null,
        fetchOnline: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
    ): LyricsContent = withContext(Dispatchers.IO) {
        // 0. Lyrics the user typed or pasted in "Edit lyrics" always win
        val userEdited = musicDao.getLyricsCache(song.id)
        if (userEdited != null && userEdited.status.startsWith("USER")) {
            val synced = LrcParser.parse(userEdited.syncedLyrics.orEmpty())
            if (synced.isNotEmpty()) return@withContext LyricsContent(syncedLines = synced)
            val plain = parsePlainLyrics(userEdited.plainLyrics.orEmpty())
            if (plain.isNotEmpty()) return@withContext LyricsContent(plainLines = plain)
        }

        // 1. User-chosen SAF lyrics folder takes highest priority
        if (!lyricsFolderUri.isNullOrBlank()) {
            val safLrc = readLrcFromSafFolder(song, lyricsFolderUri)
            if (!safLrc.isNullOrBlank()) {
                val content = parseAndCacheLocalLyrics(song.id, safLrc, nowMs)
                if (content.hasLyrics) return@withContext content
            }
        }

        // 2. Sibling .lrc file next to the song
        val siblingLrc = readSiblingLrcFromFilesystem(song) ?: readSiblingLrcFromMediaStore(song)
        if (!siblingLrc.isNullOrBlank()) {
            val content = parseAndCacheLocalLyrics(song.id, siblingLrc, nowMs)
            if (content.hasLyrics) return@withContext content
        }

        // 3. Room lyrics cache (including 7-day NOT_FOUND TTL)
        val cached = musicDao.getLyricsCache(song.id)
        if (cached != null) {
            when (cached.status) {
                LYRICS_STATUS_SYNCED -> {
                    val synced = LrcParser.parse(cached.syncedLyrics.orEmpty())
                    if (synced.isNotEmpty()) {
                        return@withContext LyricsContent(syncedLines = synced)
                    }
                }
                LYRICS_STATUS_PLAIN -> {
                    val plain = parsePlainLyrics(cached.plainLyrics.orEmpty())
                    if (plain.isNotEmpty()) {
                        return@withContext LyricsContent(plainLines = plain)
                    }
                }
                LYRICS_STATUS_NOT_FOUND -> {
                    if (nowMs - cached.fetchedAt < NOT_FOUND_CACHE_TTL_MS) {
                        return@withContext LyricsContent()
                    }
                }
            }
        }

        // 4. Online LRCLIB fetch if enabled
        if (!fetchOnline) {
            return@withContext LyricsContent()
        }

        when (val result = lrcLibClient.fetchLyrics(song)) {
            is LrcLibFetchResult.Found -> {
                val syncedText = result.syncedLyrics?.takeIf { it.isNotBlank() }
                if (syncedText != null) {
                    val parsedSynced = LrcParser.parse(syncedText)
                    if (parsedSynced.isNotEmpty()) {
                        musicDao.upsertLyricsCache(
                            LyricsCacheEntity(
                                songId = song.id,
                                status = LYRICS_STATUS_SYNCED,
                                syncedLyrics = syncedText,
                                plainLyrics = result.plainLyrics,
                                fetchedAt = nowMs,
                            ),
                        )
                        return@withContext LyricsContent(syncedLines = parsedSynced)
                    }
                }

                val plainText = result.plainLyrics?.takeIf { it.isNotBlank() }
                if (plainText != null) {
                    val parsedPlain = parsePlainLyrics(plainText)
                    if (parsedPlain.isNotEmpty()) {
                        musicDao.upsertLyricsCache(
                            LyricsCacheEntity(
                                songId = song.id,
                                status = LYRICS_STATUS_PLAIN,
                                syncedLyrics = null,
                                plainLyrics = plainText,
                                fetchedAt = nowMs,
                            ),
                        )
                        return@withContext LyricsContent(plainLines = parsedPlain)
                    }
                }

                musicDao.upsertLyricsCache(
                    LyricsCacheEntity(
                        songId = song.id,
                        status = LYRICS_STATUS_NOT_FOUND,
                        fetchedAt = nowMs,
                    ),
                )
                LyricsContent()
            }
            LrcLibFetchResult.NotFound -> {
                musicDao.upsertLyricsCache(
                    LyricsCacheEntity(
                        songId = song.id,
                        status = LYRICS_STATUS_NOT_FOUND,
                        fetchedAt = nowMs,
                    ),
                )
                LyricsContent()
            }
            LrcLibFetchResult.NetworkError -> LyricsContent()
        }
    }

    private suspend fun parseAndCacheLocalLyrics(
        songId: String,
        rawText: String,
        nowMs: Long,
    ): LyricsContent {
        val synced = LrcParser.parse(rawText)
        if (synced.isNotEmpty()) {
            musicDao.upsertLyricsCache(
                LyricsCacheEntity(
                    songId = songId,
                    status = LYRICS_STATUS_SYNCED,
                    syncedLyrics = rawText,
                    fetchedAt = nowMs,
                ),
            )
            return LyricsContent(syncedLines = synced)
        }
        val plain = parsePlainLyrics(rawText)
        if (plain.isNotEmpty()) {
            musicDao.upsertLyricsCache(
                LyricsCacheEntity(
                    songId = songId,
                    status = LYRICS_STATUS_PLAIN,
                    plainLyrics = rawText,
                    fetchedAt = nowMs,
                ),
            )
            return LyricsContent(plainLines = plain)
        }
        return LyricsContent()
    }

    private fun parsePlainLyrics(raw: String): List<String> {
        val normalized = raw
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()
        if (normalized.isEmpty()) return emptyList()
        return normalized.lines()
    }

    private fun candidateLrcBaseNames(song: Song): List<String> {
        val resolvedPath = song.filePath ?: song.uri.takeIf { it.scheme == ContentResolver.SCHEME_FILE }?.path
        val fileBaseName = resolvedPath?.let { File(it).nameWithoutExtension }
            ?: song.displayName?.substringBeforeLast('.')
        return buildList {
            if (!fileBaseName.isNullOrBlank()) add(fileBaseName)
            val titleTrimmed = song.title.trim()
            if (titleTrimmed.isNotBlank() && !titleTrimmed.equals(fileBaseName, ignoreCase = true)) {
                add(titleTrimmed)
            }
        }
    }

    private fun readLrcFromSafFolder(song: Song, folderUriString: String): String? {
        val treeUri = runCatching { Uri.parse(folderUriString) }.getOrNull() ?: return null
        val candidateFilenames = candidateLrcBaseNames(song).map { "$it.lrc" }
        if (candidateFilenames.isEmpty()) return null

        return runCatching {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            )

            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                if (idCol < 0 || nameCol < 0) return@use null

                var matchedDocId: String? = null
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameCol) ?: continue
                    if (candidateFilenames.any { it.equals(name, ignoreCase = true) }) {
                        matchedDocId = cursor.getString(idCol)
                        break
                    }
                }

                matchedDocId?.let { docId ->
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    context.contentResolver.openInputStream(docUri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    }
                }
            }
        }.getOrNull()
    }

    private fun readSiblingLrcFromFilesystem(song: Song): String? {
        val resolvedPath = song.filePath ?: song.uri.takeIf { it.scheme == ContentResolver.SCHEME_FILE }?.path
        if (resolvedPath.isNullOrBlank()) return null

        val audioFile = File(resolvedPath)
        val parentDir = audioFile.parentFile ?: return null
        val candidateNames = candidateLrcBaseNames(song)

        for (base in candidateNames) {
            val directFile = File(parentDir, "$base.lrc")
            if (directFile.isFile && directFile.canRead()) {
                return runCatching { directFile.readText(Charsets.UTF_8) }.getOrNull()
            }
        }

        val siblingFiles = runCatching { parentDir.listFiles() }.getOrNull() ?: return null
        for (base in candidateNames) {
            val match = siblingFiles.firstOrNull { candidate ->
                candidate.isFile &&
                    candidate.canRead() &&
                    candidate.extension.equals("lrc", ignoreCase = true) &&
                    candidate.nameWithoutExtension.equals(base, ignoreCase = true)
            }
            if (match != null) {
                return runCatching { match.readText(Charsets.UTF_8) }.getOrNull()
            }
        }
        return null
    }

    private fun readSiblingLrcFromMediaStore(song: Song): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val relPath = song.relativePath?.takeIf { it.isNotBlank() } ?: return null

        val candidateFilenames = candidateLrcBaseNames(song).map { "$it.lrc" }
        if (candidateFilenames.isEmpty()) return null

        val filesUri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
        )
        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
        val selectionArgs = arrayOf(relPath)

        return runCatching {
            context.contentResolver.query(
                filesUri,
                projection,
                selection,
                selectionArgs,
                null,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                var matchedId: Long? = null

                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameCol) ?: continue
                    if (candidateFilenames.any { it.equals(name, ignoreCase = true) }) {
                        matchedId = cursor.getLong(idCol)
                        break
                    }
                }

                matchedId?.let { id ->
                    val targetUri = ContentUris.withAppendedId(filesUri, id)
                    context.contentResolver.openInputStream(targetUri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    }
                }
            }
        }.getOrNull()
    }

    companion object {
        const val LYRICS_STATUS_SYNCED = "SYNCED"
        const val LYRICS_STATUS_PLAIN = "PLAIN"
        const val LYRICS_STATUS_NOT_FOUND = "NOT_FOUND"
        const val NOT_FOUND_CACHE_TTL_MS = 7L * 24L * 60L * 60L * 1000L
    }
}
