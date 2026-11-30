package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SavedPlaceEntity::class,
        HazardReportEntity::class,
        OfflineRegionEntity::class,
        TripHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class VeloWayDatabase : RoomDatabase() {
    abstract fun savedPlaceDao(): SavedPlaceDao
    abstract fun hazardReportDao(): HazardReportDao
    abstract fun offlineRegionDao(): OfflineRegionDao
    abstract fun tripHistoryDao(): TripHistoryDao

    companion object {
        @Volatile
        private var instance: VeloWayDatabase? = null

        fun getInstance(context: Context): VeloWayDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    VeloWayDatabase::class.java,
                    "veloway_offline.db"
                ).build().also { instance = it }
            }
        }
    }
}
