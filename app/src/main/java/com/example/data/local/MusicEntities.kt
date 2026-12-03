package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val songId: String,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val playlistId: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["playlistId"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index(value = ["playlistId"]), Index(value = ["songId"])],
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val songId: String,
    val addedAt: Long = System.currentTimeMillis(),
)

data class PlaylistWithSongRefs(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "playlistId",
        entityColumn = "playlistId",
    )
    val songRefs: List<PlaylistSongCrossRef>,
)

@Entity(
    tableName = "play_history",
    indices = [
        Index(value = ["lastPlayedAt"]),
        Index(value = ["playCount"]),
    ],
)
data class PlayHistoryEntity(
    @PrimaryKey val songId: String,
    val playCount: Int = 1,
    val lastPlayedAt: Long = System.currentTimeMillis(),
)

/** User edits made in the app's tag editor, plus the per-song lyrics timing offset. */
@Entity(tableName = "song_overrides")
data class SongOverrideEntity(
    @PrimaryKey val songId: String,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val discNumber: Int? = null,
    val trackNumber: Int? = null,
    val lyricsOffsetMs: Long = 0L,
)

/** Cover art found online for albums whose files have no embedded artwork. */
@Entity(tableName = "online_artwork")
data class OnlineArtworkEntity(
    @PrimaryKey val albumKey: String,
    val imageUrl: String? = null,
    val fetchedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "lyrics_cache")
data class LyricsCacheEntity(
    @PrimaryKey val songId: String,
    val status: String, // "SYNCED", "PLAIN", "NOT_FOUND"
    val syncedLyrics: String? = null,
    val plainLyrics: String? = null,
    val fetchedAt: Long = System.currentTimeMillis(),
)
