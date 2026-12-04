package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
    @Query("SELECT songId FROM favorites ORDER BY addedAt DESC")
    fun observeFavoriteIds(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE songId = :songId)")
    suspend fun isFavorite(songId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE songId = :songId")
    suspend fun deleteFavorite(songId: String)

    @Transaction
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylistsWithSongs(): Flow<List<PlaylistWithSongRefs>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE playlistId = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    @Query("DELETE FROM playlists WHERE playlistId = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistSong(crossRef: PlaylistSongCrossRef)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistSongs(crossRefs: List<PlaylistSongCrossRef>)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removePlaylistSong(playlistId: Long, songId: String)

    @Query("SELECT * FROM play_history ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeRecentlyPlayed(limit: Int = 12): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history ORDER BY playCount DESC, lastPlayedAt DESC LIMIT :limit")
    fun observeMostPlayed(limit: Int = 12): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history WHERE songId = :songId LIMIT 1")
    suspend fun getPlayHistoryForSong(songId: String): PlayHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayHistory(entry: PlayHistoryEntity)

    @Transaction
    suspend fun recordSongPlay(songId: String, playedAt: Long = System.currentTimeMillis()) {
        val existing = getPlayHistoryForSong(songId)
        val updated = if (existing == null) {
            PlayHistoryEntity(
                songId = songId,
                playCount = 1,
                lastPlayedAt = playedAt,
            )
        } else {
            existing.copy(
                playCount = existing.playCount + 1,
                lastPlayedAt = playedAt,
            )
        }
        upsertPlayHistory(updated)
    }

    @Query("DELETE FROM play_history")
    suspend fun clearPlayHistory()

    @Query("SELECT * FROM song_overrides")
    fun observeSongOverrides(): Flow<List<SongOverrideEntity>>

    @Query("SELECT * FROM song_overrides")
    suspend fun getAllSongOverrides(): List<SongOverrideEntity>

    @Query("SELECT * FROM song_overrides WHERE songId = :songId LIMIT 1")
    suspend fun getSongOverride(songId: String): SongOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSongOverride(entity: SongOverrideEntity)

    @Query("SELECT * FROM online_artwork")
    fun observeOnlineArtwork(): Flow<List<OnlineArtworkEntity>>

    @Query("SELECT * FROM online_artwork WHERE albumKey = :albumKey LIMIT 1")
    suspend fun getOnlineArtwork(albumKey: String): OnlineArtworkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOnlineArtwork(entity: OnlineArtworkEntity)

    @Query("SELECT * FROM lyrics_cache WHERE songId = :songId LIMIT 1")
    suspend fun getLyricsCache(songId: String): LyricsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyricsCache(entry: LyricsCacheEntity)

    @Query("DELETE FROM lyrics_cache WHERE songId = :songId")
    suspend fun deleteLyricsCache(songId: String)

    @Query("DELETE FROM lyrics_cache")
    suspend fun clearLyricsCache()
}
