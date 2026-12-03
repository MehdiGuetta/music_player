package com.example.data.remote

import com.example.data.model.Song
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
data class LrcLibTrackDto(
    val id: Long? = null,
    val trackName: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    val duration: Double? = null,
    val instrumental: Boolean? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
)

sealed interface LrcLibFetchResult {
    data class Found(
        val syncedLyrics: String?,
        val plainLyrics: String?,
    ) : LrcLibFetchResult

    data object NotFound : LrcLibFetchResult
    data object NetworkError : LrcLibFetchResult
}

class LrcLibClient(
    private val baseUrl: HttpUrl = DEFAULT_BASE_URL.toHttpUrl(),
    private val client: OkHttpClient = defaultOkHttpClient(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun fetchLyrics(song: Song): LrcLibFetchResult {
        val cleanTitle = song.title.trim()
        if (cleanTitle.isBlank()) return LrcLibFetchResult.NotFound

        val cleanArtist = song.artist.trim()
            .takeIf { it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true) }
        val cleanAlbum = song.album.trim()
            .takeIf {
                it.isNotBlank() &&
                    !it.equals("Unknown Album", ignoreCase = true) &&
                    !it.equals("Single", ignoreCase = true)
            }
        val durationSec = (song.durationMs / 1000L).coerceAtLeast(1L)

        // 1. Exact match via /api/get
        val getResult = queryGetEndpoint(
            trackName = cleanTitle,
            artistName = cleanArtist ?: song.artist.trim(),
            albumName = cleanAlbum ?: song.album.trim(),
            durationSec = durationSec,
        )
        when (getResult) {
            is LrcLibFetchResult.Found -> return getResult
            LrcLibFetchResult.NetworkError -> return LrcLibFetchResult.NetworkError
            LrcLibFetchResult.NotFound -> Unit
        }

        // 2. Fallback via /api/search
        return querySearchEndpoint(
            trackName = cleanTitle,
            artistName = cleanArtist,
            durationSec = durationSec,
        )
    }

    /** Returns every LRCLIB match with lyrics so the user can pick the right one. */
    fun searchCandidates(query: String): List<LrcLibTrackDto> {
        if (query.isBlank()) return emptyList()
        val url = baseUrl.newBuilder()
            .addPathSegments("api/search")
            .addQueryParameter("q", query.trim())
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string().orEmpty()
                runCatching { json.decodeFromString<List<LrcLibTrackDto>>(body) }
                    .getOrNull()
                    .orEmpty()
                    .filter { !it.syncedLyrics.isNullOrBlank() || !it.plainLyrics.isNullOrBlank() }
                    .take(20)
            }
        } catch (_: IOException) {
            emptyList()
        }
    }

    private fun queryGetEndpoint(
        trackName: String,
        artistName: String,
        albumName: String,
        durationSec: Long,
    ): LrcLibFetchResult {
        val url = baseUrl.newBuilder()
            .addPathSegments("api/get")
            .addQueryParameter("track_name", trackName)
            .addQueryParameter("artist_name", artistName)
            .addQueryParameter("album_name", albumName)
            .addQueryParameter("duration", durationSec.toString())
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 404 -> LrcLibFetchResult.NotFound
                    response.code >= 500 -> LrcLibFetchResult.NetworkError
                    !response.isSuccessful -> LrcLibFetchResult.NotFound
                    else -> {
                        val body = response.body?.string().orEmpty()
                        if (body.isBlank()) return LrcLibFetchResult.NotFound
                        val dto = runCatching { json.decodeFromString<LrcLibTrackDto>(body) }.getOrNull()
                            ?: return LrcLibFetchResult.NotFound
                        dto.toFoundOrNotFound()
                    }
                }
            }
        } catch (_: IOException) {
            LrcLibFetchResult.NetworkError
        }
    }

    private fun querySearchEndpoint(
        trackName: String,
        artistName: String?,
        durationSec: Long,
    ): LrcLibFetchResult {
        val urlBuilder = baseUrl.newBuilder()
            .addPathSegments("api/search")
        if (!artistName.isNullOrBlank()) {
            urlBuilder.addQueryParameter("track_name", trackName)
            urlBuilder.addQueryParameter("artist_name", artistName)
        } else {
            urlBuilder.addQueryParameter("q", trackName)
        }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 404 -> LrcLibFetchResult.NotFound
                    response.code >= 500 -> LrcLibFetchResult.NetworkError
                    !response.isSuccessful -> LrcLibFetchResult.NotFound
                    else -> {
                        val body = response.body?.string().orEmpty()
                        if (body.isBlank()) return LrcLibFetchResult.NotFound
                        val candidates = runCatching {
                            json.decodeFromString<List<LrcLibTrackDto>>(body)
                        }.getOrNull().orEmpty()

                        val valid = candidates.filter { dto ->
                            !dto.syncedLyrics.isNullOrBlank() || !dto.plainLyrics.isNullOrBlank()
                        }
                        if (valid.isEmpty()) return LrcLibFetchResult.NotFound

                        val best = valid.minWithOrNull(
                            compareBy<LrcLibTrackDto> { if (!it.syncedLyrics.isNullOrBlank()) 0 else 1 }
                                .thenBy { dto ->
                                    dto.duration?.let { abs(it - durationSec.toDouble()) } ?: Double.MAX_VALUE
                                },
                        ) ?: return LrcLibFetchResult.NotFound

                        best.toFoundOrNotFound()
                    }
                }
            }
        } catch (_: IOException) {
            LrcLibFetchResult.NetworkError
        }
    }

    private fun LrcLibTrackDto.toFoundOrNotFound(): LrcLibFetchResult {
        val synced = syncedLyrics?.takeIf { it.isNotBlank() }
        val plain = plainLyrics?.takeIf { it.isNotBlank() }
        return if (synced != null || plain != null) {
            LrcLibFetchResult.Found(syncedLyrics = synced, plainLyrics = plain)
        } else {
            LrcLibFetchResult.NotFound
        }
    }

    companion object {
        private const val DEFAULT_BASE_URL = "https://lrclib.net"
        private const val USER_AGENT = "Resonance/1.0 (Android)"

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(6, TimeUnit.SECONDS)
            .build()
    }
}
