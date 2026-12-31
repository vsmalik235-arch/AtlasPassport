package com.atlaspassport.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.atlaspassport.app.data.local.entity.PassportStampEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PassportStampDao {
    @Query("SELECT * FROM passport_stamps ORDER BY unlockedAtEpochMs DESC")
    fun observeAll(): Flow<List<PassportStampEntity>>

    @Query("SELECT * FROM passport_stamps WHERE placeId = :placeId LIMIT 1")
    fun observeByPlace(placeId: String): Flow<PassportStampEntity?>

    @Query("SELECT * FROM passport_stamps WHERE placeId = :placeId LIMIT 1")
    suspend fun getByPlace(placeId: String): PassportStampEntity?

    @Query("SELECT * FROM passport_stamps WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PassportStampEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stamp: PassportStampEntity)

    @Query("DELETE FROM passport_stamps WHERE placeId = :placeId")
    suspend fun deleteByPlace(placeId: String)
}
