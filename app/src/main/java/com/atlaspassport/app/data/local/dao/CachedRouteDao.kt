package com.atlaspassport.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.atlaspassport.app.data.local.entity.CachedRouteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CachedRouteDao {
    @Query("SELECT * FROM cached_routes WHERE placeId = :placeId ORDER BY fetchedAtEpochMs DESC LIMIT 1")
    fun observeLatestForPlace(placeId: String): Flow<CachedRouteEntity?>

    @Query("SELECT * FROM cached_routes WHERE placeId = :placeId AND profile = :profile ORDER BY fetchedAtEpochMs DESC LIMIT 1")
    suspend fun getLatestForPlace(placeId: String, profile: String): CachedRouteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(route: CachedRouteEntity)

    @Query("DELETE FROM cached_routes WHERE placeId = :placeId")
    suspend fun deleteByPlace(placeId: String)
}
