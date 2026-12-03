package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedPlaceDao {
    @Query("SELECT * FROM saved_places ORDER BY isFavorite DESC, lastVisitedAt DESC, name ASC")
    fun observeAll(): Flow<List<SavedPlaceEntity>>

    @Query("SELECT * FROM saved_places WHERE regionId = :regionId ORDER BY isFavorite DESC, lastVisitedAt DESC, name ASC")
    fun observeByRegion(regionId: String): Flow<List<SavedPlaceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(places: List<SavedPlaceEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(places: List<SavedPlaceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(place: SavedPlaceEntity)

    @Query("UPDATE saved_places SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query("UPDATE saved_places SET lastVisitedAt = :timestamp WHERE id = :id")
    suspend fun markVisited(id: String, timestamp: Long)

    @Query("UPDATE saved_places SET shortcutTag = NULL WHERE shortcutTag = :tag")
    suspend fun clearShortcutTag(tag: String)

    @Query("UPDATE saved_places SET shortcutTag = :tag, isFavorite = 1 WHERE id = :id")
    suspend fun assignShortcutTag(id: String, tag: String)

    @Query("DELETE FROM saved_places WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM saved_places WHERE regionId = :regionId")
    suspend fun deleteByRegion(regionId: String)

    @Query("SELECT COUNT(*) FROM saved_places")
    suspend fun count(): Int
}

@Dao
interface HazardReportDao {
    @Query("SELECT * FROM hazard_reports ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<HazardReportEntity>>

    @Query("SELECT * FROM hazard_reports WHERE regionId = :regionId ORDER BY createdAt DESC")
    fun observeByRegion(regionId: String): Flow<List<HazardReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reports: List<HazardReportEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(reports: List<HazardReportEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(report: HazardReportEntity)

    @Query("UPDATE hazard_reports SET upvotes = upvotes + 1 WHERE id = :id")
    suspend fun upvote(id: String)

    @Query("DELETE FROM hazard_reports WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM hazard_reports WHERE regionId = :regionId")
    suspend fun deleteByRegion(regionId: String)

    @Query("SELECT COUNT(*) FROM hazard_reports")
    suspend fun count(): Int
}

@Dao
interface OfflineRegionDao {
    @Query("SELECT * FROM offline_regions ORDER BY isActive DESC, isDownloaded DESC, name ASC")
    fun observeAll(): Flow<List<OfflineRegionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(regions: List<OfflineRegionEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(regions: List<OfflineRegionEntity>)

    @Query("UPDATE offline_regions SET isDownloaded = :downloaded, lastUpdated = :timestamp WHERE regionId = :regionId")
    suspend fun setDownloaded(regionId: String, downloaded: Boolean, timestamp: Long)

    @Query("UPDATE offline_regions SET isDownloaded = 1")
    suspend fun markAllDownloaded()

    @Query("DELETE FROM offline_regions WHERE regionId = :regionId")
    suspend fun deleteById(regionId: String)

    @Query("UPDATE offline_regions SET isActive = (regionId = :regionId)")
    suspend fun setActiveRegion(regionId: String)

    @Query("SELECT COUNT(*) FROM offline_regions")
    suspend fun count(): Int
}

@Dao
interface TripHistoryDao {
    @Query("SELECT * FROM trip_history ORDER BY completedAt DESC LIMIT 50")
    fun observeAll(): Flow<List<TripHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(trip: TripHistoryEntity)

    @Query("DELETE FROM trip_history")
    suspend fun clearAll()
}

@Dao
interface RecentSearchDao {
    @Query("SELECT * FROM recent_searches ORDER BY searchedAt DESC LIMIT 12")
    fun observeRecent(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: RecentSearchEntity)

    @Query("DELETE FROM recent_searches WHERE id NOT IN (SELECT id FROM recent_searches ORDER BY searchedAt DESC LIMIT :keepCount)")
    suspend fun pruneOld(keepCount: Int = 12)

    @Query("DELETE FROM recent_searches WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM recent_searches")
    suspend fun clearAll()
}
