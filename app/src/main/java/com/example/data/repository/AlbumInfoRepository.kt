package com.example.data.repository

import android.content.Context
import com.example.data.model.AlbumCandidate
import com.example.data.model.AlbumInfo
import com.example.data.model.AlbumTrackInfo
import com.example.data.model.normalizeForMatch
import com.example.data.model.looseKey
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Looks albums up in the iTunes / Apple Music catalogue (free, no key) and keeps the chosen
 * details in a small JSON file, so the album page shows the real release date, genre, label
 * and full track list even when the file tags are wrong.
 */
class AlbumInfoRepository(context: Context) {
    private val file = File(context.filesDir, "album_info.json")
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
    private val mapSerializer = MapSerializer(String.serializer(), AlbumInfo.serializer())
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
    private val writeMutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _info = MutableStateFlow<Map<String, AlbumInfo>>(emptyMap())
    val infoFlow: StateFlow<Map<String, AlbumInfo>> = _info.asStateFlow()

    init {
        scope.launch {
            val saved = runCatching {
                if (file.exists()) json.decodeFromString(mapSerializer, file.readText()) else emptyMap()
            }.getOrDefault(emptyMap())
            _info.update { current -> saved + current }
        }
    }

    /**
     * Tries [queries] in order (what you typed first, then simpler versions) and returns the
     * albums found, best match first. Stops early once a clear match turns up.
     * [albumName], [artist] and [localSongCount] describe the album in the library and are only
     * used to rank the results.
     */
    suspend fun search(
        queries: List<String>,
        albumName: String,
        artist: String,
        localSongCount: Int,
    ): Result<List<AlbumCandidate>> {
        val found = LinkedHashMap<Long, AlbumCandidate>()
        var lastError: Throwable? = null
        var anySucceeded = false
        for (query in queries.distinctBy { it.lowercase() }.take(5)) {
            val result = searchOnce(query)
            result.onSuccess { list ->
                anySucceeded = true
                list.forEach { found.putIfAbsent(it.collectionId, it) }
            }.onFailure { lastError = it }
            val ranked = rank(found.values.toList(), albumName, artist, localSongCount)
            if (ranked.firstOrNull()?.let { score(it, albumName, artist, localSongCount) >= STRONG_MATCH } == true) {
                return Result.success(ranked)
            }
        }
        if (!anySucceeded && lastError != null) return Result.failure(lastError!!)
        return Result.success(rank(found.values.toList(), albumName, artist, localSongCount))
    }

    private suspend fun searchOnce(query: String): Result<List<AlbumCandidate>> = withContext(Dispatchers.IO) {
        val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("term", query)
            .addQueryParameter("media", "music")
            .addQueryParameter("entity", "album")
            .addQueryParameter("limit", "20")
            .build()
        try {
            httpClient.newCall(Request.Builder().url(url).get().build()).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("The catalogue is busy (${response.code}). Try again in a minute."))
                }
                val root = json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject
                val candidates = root["results"]?.jsonArray.orEmpty().mapNotNull { element ->
                    val obj = element as? JsonObject ?: return@mapNotNull null
                    val id = obj.long("collectionId") ?: return@mapNotNull null
                    AlbumCandidate(
                        collectionId = id,
                        name = obj.string("collectionName") ?: return@mapNotNull null,
                        artist = obj.string("artistName").orEmpty(),
                        releaseDate = obj.string("releaseDate"),
                        trackCount = obj.int("trackCount") ?: 0,
                        genre = obj.string("primaryGenreName"),
                        artworkUrl = obj.string("artworkUrl100"),
                    )
                }.distinctBy { it.collectionId }
                Result.success(candidates)
            }
        } catch (e: IOException) {
            Result.failure(IOException("No connection. Check your internet and try again.", e))
        } catch (e: Exception) {
            Result.failure(IOException("Couldn't read the results. Try again.", e))
        }
    }

    /** Downloads the full details and track list of [candidate] and saves them for [albumKey]. */
    suspend fun fetchAndSave(albumKey: String, candidate: AlbumCandidate): Result<AlbumInfo> = withContext(Dispatchers.IO) {
        val url = "https://itunes.apple.com/lookup".toHttpUrl().newBuilder()
            .addQueryParameter("id", candidate.collectionId.toString())
            .addQueryParameter("entity", "song")
            .addQueryParameter("limit", "200")
            .build()
        try {
            httpClient.newCall(Request.Builder().url(url).get().build()).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("The catalogue is busy (${response.code}). Try again in a minute."))
                }
                val results = json.parseToJsonElement(response.body?.string().orEmpty())
                    .jsonObject["results"]?.jsonArray.orEmpty()
                    .mapNotNull { it as? JsonObject }
                val collection = results.firstOrNull { it.string("wrapperType") == "collection" }
                val tracks = results
                    .filter { it.string("wrapperType") == "track" && it.string("kind") == "song" }
                    .map { track ->
                        AlbumTrackInfo(
                            disc = track.int("discNumber") ?: 1,
                            number = track.int("trackNumber") ?: 0,
                            title = track.string("trackName").orEmpty(),
                            durationMs = track.long("trackTimeMillis") ?: 0L,
                        )
                    }
                    .filter { it.title.isNotBlank() }
                    .sortedWith(compareBy({ it.disc }, { it.number }))
                val discCount = results.mapNotNull { it.int("discCount") }.maxOrNull()
                    ?: tracks.maxOfOrNull { it.disc } ?: 1
                val info = AlbumInfo(
                    collectionId = candidate.collectionId,
                    name = collection?.string("collectionName") ?: candidate.name,
                    artist = collection?.string("artistName") ?: candidate.artist,
                    releaseDate = collection?.string("releaseDate") ?: candidate.releaseDate,
                    genre = collection?.string("primaryGenreName") ?: candidate.genre,
                    copyright = collection?.string("copyright"),
                    trackCount = collection?.int("trackCount") ?: candidate.trackCount.takeIf { it > 0 } ?: tracks.size,
                    discCount = discCount.coerceAtLeast(1),
                    explicit = collection?.string("collectionExplicitness") == "explicit",
                    artworkUrl = (collection?.string("artworkUrl100") ?: candidate.artworkUrl)
                        ?.replace("100x100bb", "1000x1000bb"),
                    storeUrl = collection?.string("collectionViewUrl"),
                    tracks = tracks,
                    fetchedAt = System.currentTimeMillis(),
                )
                save { it + (albumKey to info) }
                Result.success(info)
            }
        } catch (e: IOException) {
            Result.failure(IOException("No connection. Check your internet and try again.", e))
        } catch (e: Exception) {
            Result.failure(IOException("Couldn't read the album details. Try again.", e))
        }
    }

    suspend fun clear(albumKey: String) = withContext(Dispatchers.IO) {
        save { it - albumKey }
    }

    private suspend fun save(change: (Map<String, AlbumInfo>) -> Map<String, AlbumInfo>) {
        writeMutex.withLock {
            val next = change(_info.value)
            _info.value = next
            runCatching { file.writeText(json.encodeToString(mapSerializer, next)) }
        }
    }

    /** Best match first: same album name and artist, then a track count close to what you have. */
    private fun rank(
        candidates: List<AlbumCandidate>,
        albumName: String,
        artist: String,
        localSongCount: Int,
    ): List<AlbumCandidate> =
        candidates
            .withIndex()
            .sortedWith(
                compareByDescending<IndexedValue<AlbumCandidate>> { score(it.value, albumName, artist, localSongCount) }
                    .thenBy { it.index },
            )
            .map { it.value }

    private fun score(candidate: AlbumCandidate, albumName: String, artist: String, localSongCount: Int): Int {
        val wantAlbum = normalizeForMatch(albumName)
        val wantAlbumLoose = looseKey(albumName)
        val wantArtist = normalizeForMatch(artist)
        val gotAlbum = normalizeForMatch(candidate.name)
        val gotAlbumLoose = looseKey(candidate.name)
        val gotArtist = normalizeForMatch(candidate.artist)
        var score = 0
        if (wantArtist.isNotBlank() && gotArtist.isNotBlank()) {
            score += when {
                gotArtist == wantArtist -> 40
                gotArtist.contains(wantArtist) || wantArtist.contains(gotArtist) -> 25
                else -> 0
            }
        }
        score += when {
            wantAlbumLoose.isNotBlank() && gotAlbumLoose == wantAlbumLoose -> 55
            wantAlbum.isNotBlank() && gotAlbum == wantAlbum -> 50
            wantAlbumLoose.length >= 4 && (gotAlbumLoose.contains(wantAlbumLoose) || wantAlbumLoose.contains(gotAlbumLoose)) -> 32
            wantAlbum.length >= 3 && (gotAlbum.contains(wantAlbum) || wantAlbum.contains(gotAlbum)) -> 30
            else -> 0
        }
        // Prefer the edition with enough tracks for the songs you have, and the plain one
        if (localSongCount > 0 && candidate.trackCount >= localSongCount) score += 5
        if (candidate.name.contains("deluxe", ignoreCase = true) == albumName.contains("deluxe", ignoreCase = true)) {
            score += 3
        }
        return score
    }

    private companion object {
        /** Album and artist both match: no need to try the simpler searches. */
        const val STRONG_MATCH = 80
    }
}

/**
 * Searches to try, from the most precise to the broadest: what was typed, then the artist with
 * the album name in plain words (symbols like "+-=÷×" removed), the album words alone, and
 * finally all of the artist's albums.
 */
fun albumSearchQueries(typed: String, albumName: String, mainArtist: String): List<String> {
    fun plain(text: String) = text.replace(Regex("[^\\p{L}\\p{N}\\s']+"), " ").replace(Regex("\\s+"), " ").trim()
    val album = plain(albumName)
    val albumNoExtras = plain(albumName.replace(Regex("\\(.*?\\)|\\[.*?]|\\s-\\s.*$"), " "))
    val artist = plain(mainArtist).takeUnless { it.equals("Various Artists", ignoreCase = true) }.orEmpty()
    return listOf(
        typed,
        plain(typed),
        listOf(artist, album).filter { it.isNotBlank() }.joinToString(" "),
        listOf(artist, albumNoExtras).filter { it.isNotBlank() }.joinToString(" "),
        album,
        artist,
    ).map { it.trim() }.filter { it.length >= 2 }.distinctBy { it.lowercase() }
}

private fun JsonObject.string(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull
private fun JsonObject.int(key: String): Int? = this[key]?.jsonPrimitive?.intOrNull
private fun JsonObject.long(key: String): Long? = this[key]?.jsonPrimitive?.longOrNull

@Suppress("unused")
private fun JsonObject.bool(key: String): Boolean? = this[key]?.jsonPrimitive?.booleanOrNull
