package com.atlaspassport.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.atlaspassport.app.data.local.entity.TimelineEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TimelineEntryDao {
    @Query("SELECT * FROM timeline_entries ORDER BY capturedAtEpochMs DESC, createdAtEpochMs DESC")
    fun observeAll(): Flow<List<TimelineEntryEntity>>

    @Query("SELECT * FROM timeline_entries WHERE placeId = :placeId ORDER BY capturedAtEpochMs DESC")
    fun observeByPlace(placeId: String): Flow<List<TimelineEntryEntity>>

    @Query("SELECT * FROM timeline_entries WHERE id = :id")
    suspend fun getById(id: String): TimelineEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: TimelineEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<TimelineEntryEntity>)

    @Query("DELETE FROM timeline_entries WHERE id = :id")
    suspend fun deleteById(id: String)
}
