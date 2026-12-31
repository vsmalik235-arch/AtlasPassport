package com.atlaspassport.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.domain.model.SpecialtyType
import kotlinx.coroutines.flow.Flow

@Dao
interface TravelPlaceDao {
    @Query("SELECT * FROM travel_places ORDER BY CASE status WHEN 'CURRENT_TRAVEL' THEN 0 WHEN 'PLANNED' THEN 1 ELSE 2 END, createdAtEpochMs DESC")
    fun observeAll(): Flow<List<TravelPlaceEntity>>

    @Query("SELECT * FROM travel_places WHERE id = :id")
    fun observeById(id: String): Flow<TravelPlaceEntity?>

    @Query("SELECT * FROM travel_places WHERE id = :id")
    suspend fun getById(id: String): TravelPlaceEntity?

    @Query("SELECT * FROM travel_places")
    suspend fun getAll(): List<TravelPlaceEntity>

    @Query("SELECT * FROM travel_places WHERE status = :status ORDER BY createdAtEpochMs DESC")
    suspend fun getByStatus(status: PlaceStatus): List<TravelPlaceEntity>

    @Query("SELECT * FROM travel_places WHERE syncPending = 1")
    suspend fun getPendingSync(): List<TravelPlaceEntity>

    @Query("SELECT COUNT(*) FROM travel_places")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(place: TravelPlaceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(places: List<TravelPlaceEntity>)

    @Update
    suspend fun update(place: TravelPlaceEntity)

    @Query("UPDATE travel_places SET status = :status, visitedAtEpochMs = :visitedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: PlaceStatus, visitedAt: Long?)

    @Query("UPDATE travel_places SET offlinePackStatus = :packStatus, offlineProgress = :progress, offlineRegionId = :regionId WHERE id = :id")
    suspend fun updateOfflinePack(
        id: String,
        packStatus: OfflinePackStatus,
        progress: Int,
        regionId: Long? = null
    )

    @Query(
        "UPDATE travel_places SET guidelinesTitle = :title, guidelinesSummary = :summary, wikivoyageUrl = :url, " +
            "detectedSpecialty = :detectedSpecialty, specialtyType = :specialtyType, syncPending = 0, lastSyncedAtEpochMs = :syncedAt WHERE id = :id"
    )
    suspend fun updateGuidelines(
        id: String,
        title: String,
        summary: String,
        url: String,
        detectedSpecialty: String,
        specialtyType: SpecialtyType,
        syncedAt: Long
    )

    @Query("UPDATE travel_places SET poiCount = :count WHERE id = :id")
    suspend fun updatePoiCount(id: String, count: Int)

    @Query("UPDATE travel_places SET customSpecialty = :customSpecialty, specialtyType = :specialtyType WHERE id = :id")
    suspend fun updateCustomSpecialty(id: String, customSpecialty: String, specialtyType: SpecialtyType)

    @Query("DELETE FROM travel_places WHERE id = :id")
    suspend fun deleteById(id: String)
}
