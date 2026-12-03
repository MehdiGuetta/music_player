package com.example.data.model

import android.net.Uri
import androidx.annotation.DrawableRes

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

data class Playlist(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val songIds: List<String>,
)
