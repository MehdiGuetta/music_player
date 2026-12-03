package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ResonanceDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao

    companion object {
        @Volatile
        private var INSTANCE: ResonanceDatabase? = null

        fun getInstance(context: Context): ResonanceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ResonanceDatabase::class.java,
                    "resonance_music.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
