package com.atlaspassport.app.data.repository

import com.atlaspassport.app.data.local.dao.PassportStampDao
import com.atlaspassport.app.data.local.dao.TravelPlaceDao
import com.atlaspassport.app.data.local.entity.PassportStampEntity
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.domain.model.UnlockSource
import com.atlaspassport.app.domain.stamp.StampDesignFactory
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StampRepository @Inject constructor(
    private val stampDao: PassportStampDao,
    private val placeDao: TravelPlaceDao,
    private val timelineRepository: TimelineRepository
) {
    fun observeAllStamps(): Flow<List<PassportStampEntity>> = stampDao.observeAll()

    fun observeStampForPlace(placeId: String): Flow<PassportStampEntity?> =
        stampDao.observeByPlace(placeId)

    suspend fun getStampForPlace(placeId: String): PassportStampEntity? =
        stampDao.getByPlace(placeId)

    suspend fun unlockStampForPlace(
        placeId: String,
        source: UnlockSource,
        photoPath: String? = null,
        bitmapPathProvider: (suspend (PassportStampEntity) -> String?)? = null
    ): PassportStampEntity? {
        val place = placeDao.getById(placeId) ?: return null
        val existing = stampDao.getByPlace(placeId)
        val now = existing?.unlockedAtEpochMs ?: System.currentTimeMillis()

        placeDao.updateStatus(placeId, PlaceStatus.VISITED, now)

        val generated = existing?.copy(photoPath = photoPath ?: existing.photoPath)
            ?: StampDesignFactory.createStampForPlace(
                place = place,
                unlockedVia = source,
                unlockedAtEpochMs = now,
                photoPath = photoPath
            )
        val savedPath = bitmapPathProvider?.invoke(generated) ?: generated.stampBitmapPath
        val finalStamp = generated.copy(stampBitmapPath = savedPath)
        stampDao.upsert(finalStamp)

        if (existing == null) {
            timelineRepository.addEntry(
                placeId = placeId,
                tripLabel = place.country.ifBlank { place.name },
                caption = "Arrived in ${place.name} via ${source.label.lowercase()} — unlocked the ${finalStamp.specialtyLabel} stamp!",
                capturedAtEpochMs = now,
                latitude = place.latitude,
                longitude = place.longitude,
                isVisitEvent = true,
                stampId = finalStamp.id
            )
        }
        return finalStamp
    }

    suspend fun regenerateStampForPlace(
        placeId: String,
        photoPath: String? = null,
        bitmapPathProvider: (suspend (PassportStampEntity) -> String?)? = null
    ): PassportStampEntity? {
        val place = placeDao.getById(placeId) ?: return null
        val existing = stampDao.getByPlace(placeId)
        val unlockedAt = existing?.unlockedAtEpochMs ?: place.visitedAtEpochMs ?: System.currentTimeMillis()
        val updated = StampDesignFactory.createStampForPlace(
            place = place,
            unlockedVia = existing?.unlockedVia ?: UnlockSource.MANUAL,
            unlockedAtEpochMs = unlockedAt,
            existingStampId = existing?.id,
            photoPath = photoPath ?: existing?.photoPath
        )
        val savedPath = bitmapPathProvider?.invoke(updated) ?: updated.stampBitmapPath
        val finalStamp = updated.copy(stampBitmapPath = savedPath)
        stampDao.upsert(finalStamp)
        return finalStamp
    }

    suspend fun saveBitmapPath(stampId: String, path: String) {
        val existing = stampDao.getById(stampId) ?: return
        stampDao.upsert(existing.copy(stampBitmapPath = path))
    }
}
