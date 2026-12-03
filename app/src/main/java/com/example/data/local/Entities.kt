package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_places")
data class SavedPlaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val address: String,
    val lat: Double,
    val lon: Double,
    val regionId: String,
    val isFavorite: Boolean = false,
    val shortcutTag: String? = null, // "RUMAH", "KANTOR", or null
    val lastVisitedAt: Long = 0L
)

@Entity(tableName = "hazard_reports")
data class HazardReportEntity(
    @PrimaryKey val id: String,
    val type: String, // TRAFFIC, POLICE, ACCIDENT, ROADWORK, POTHOLE, CAMERA
    val title: String,
    val roadName: String,
    val lat: Double,
    val lon: Double,
    val regionId: String,
    val upvotes: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val isUserCreated: Boolean = true
)

@Entity(tableName = "offline_regions")
data class OfflineRegionEntity(
    @PrimaryKey val regionId: String,
    val name: String,
    val subtitle: String,
    val centerLat: Double,
    val centerLon: Double,
    val sizeMb: Int,
    val roadCount: Int,
    val poiCount: Int,
    val isDownloaded: Boolean,
    val isActive: Boolean,
    val lastUpdated: Long = System.currentTimeMillis()
)

@Entity(tableName = "trip_history")
data class TripHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originName: String,
    val destinationName: String,
    val regionId: String,
    val distanceMeters: Double,
    val durationSeconds: Int,
    val avgSpeedKmh: Int,
    val wasSimulated: Boolean,
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val id: String,
    val queryText: String,
    val title: String,
    val subtitle: String,
    val lat: Double,
    val lon: Double,
    val regionHint: String? = null,
    val source: String = "OFFLINE_STREET",
    val searchedAt: Long = System.currentTimeMillis()
)
