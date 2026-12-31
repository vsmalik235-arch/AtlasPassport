package com.atlaspassport.app.data.repository

import com.atlaspassport.app.data.local.dao.TimelineEntryDao
import com.atlaspassport.app.data.local.entity.TimelineEntryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimelineRepository @Inject constructor(
    private val timelineEntryDao: TimelineEntryDao
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observeAllEntries(): Flow<List<TimelineEntryEntity>> = timelineEntryDao.observeAll()

    fun observeEntriesForPlace(placeId: String): Flow<List<TimelineEntryEntity>> =
        timelineEntryDao.observeByPlace(placeId)

    suspend fun addEntry(
        placeId: String,
        tripLabel: String,
        caption: String,
        photoPaths: List<String> = emptyList(),
        capturedAtEpochMs: Long = System.currentTimeMillis(),
        latitude: Double? = null,
        longitude: Double? = null,
        isVisitEvent: Boolean = false,
        stampId: String? = null
    ): TimelineEntryEntity {
        val entry = TimelineEntryEntity(
            id = "entry-${UUID.randomUUID()}",
            placeId = placeId,
            tripLabel = tripLabel.trim().ifEmpty { "World Travels" },
            caption = caption.trim(),
            photoPathsJson = json.encodeToString(photoPaths),
            capturedAtEpochMs = capturedAtEpochMs,
            latitude = latitude,
            longitude = longitude,
            isVisitEvent = isVisitEvent,
            stampId = stampId,
            createdAtEpochMs = System.currentTimeMillis()
        )
        timelineEntryDao.upsert(entry)
        return entry
    }

    suspend fun deleteEntry(entryId: String) {
        timelineEntryDao.deleteById(entryId)
    }

    fun decodePhotoPaths(photoPathsJson: String): List<String> {
        return runCatching { json.decodeFromString<List<String>>(photoPathsJson) }
            .getOrDefault(emptyList())
    }
}
