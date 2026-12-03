package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SavedPlaceEntity::class,
        HazardReportEntity::class,
        OfflineRegionEntity::class,
        TripHistoryEntity::class,
        RecentSearchEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class VeloWayDatabase : RoomDatabase() {
    abstract fun savedPlaceDao(): SavedPlaceDao
    abstract fun hazardReportDao(): HazardReportDao
    abstract fun offlineRegionDao(): OfflineRegionDao
    abstract fun tripHistoryDao(): TripHistoryDao
    abstract fun recentSearchDao(): RecentSearchDao

    companion object {
        @Volatile
        private var instance: VeloWayDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recent_searches` (
                        `id` TEXT NOT NULL,
                        `queryText` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `lat` REAL NOT NULL,
                        `lon` REAL NOT NULL,
                        `regionHint` TEXT,
                        `source` TEXT NOT NULL,
                        `searchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): VeloWayDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    VeloWayDatabase::class.java,
                    "veloway_offline.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
