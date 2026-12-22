package com.fizzflow.music.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
        RecentPlayEntity::class,
        LyricsCacheEntity::class,
        DislikedSongEntity::class,
        ArtistAffinityEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class FizzFlowDatabase : RoomDatabase() {
    abstract fun fizzFlowDao(): FizzFlowDao

    companion object {
        @Volatile
        private var INSTANCE: FizzFlowDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lyrics_cache` (
                        `songId` TEXT NOT NULL,
                        `rawLrc` TEXT NOT NULL,
                        `sourceLabel` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`songId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `disliked_songs` (
                        `songId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `canonicalKey` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`songId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `artist_affinity` (
                        `artistKey` TEXT NOT NULL,
                        `artistName` TEXT NOT NULL,
                        `score` INTEGER NOT NULL,
                        `listenCount` INTEGER NOT NULL,
                        `skipCount` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`artistKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): FizzFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FizzFlowDatabase::class.java,
                    "fizzflow_music.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
