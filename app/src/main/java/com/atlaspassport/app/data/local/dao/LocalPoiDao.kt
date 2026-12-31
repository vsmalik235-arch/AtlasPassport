package com.atlaspassport.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.atlaspassport.app.data.local.entity.LocalPoiEntity
import com.atlaspassport.app.domain.model.PoiCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalPoiDao {
    @Query("SELECT * FROM local_pois ORDER BY name ASC")
    fun observeAll(): Flow<List<LocalPoiEntity>>

    @Query("SELECT * FROM local_pois WHERE placeId = :placeId ORDER BY category ASC, name ASC")
    fun observeByPlace(placeId: String): Flow<List<LocalPoiEntity>>

    @Query("SELECT * FROM local_pois WHERE placeId = :placeId AND category IN (:categories) ORDER BY name ASC")
    fun observeByPlaceAndCategories(
        placeId: String,
        categories: List<PoiCategory>
    ): Flow<List<LocalPoiEntity>>

    @Query("SELECT * FROM local_pois WHERE placeId = :placeId")
    suspend fun getByPlace(placeId: String): List<LocalPoiEntity>

    @Query("SELECT COUNT(*) FROM local_pois WHERE placeId = :placeId")
    suspend fun countByPlace(placeId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(pois: List<LocalPoiEntity>)

    @Query("DELETE FROM local_pois WHERE placeId = :placeId")
    suspend fun deleteByPlace(placeId: String)
}
