package com.atlaspassport.app.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.atlaspassport.app.data.repository.PlaceRepository
import com.atlaspassport.app.data.repository.PoiRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class SyncPendingPlacesWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val placeRepository: PlaceRepository,
    private val poiRepository: PoiRepository
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val pending = placeRepository.getPendingSyncPlaces()
        if (pending.isEmpty()) return Result.success()

        var anyFailure = false
        for (place in pending) {
            val guideRes = placeRepository.syncGuidelines(place.id)
            val poiRes = poiRepository.fetchAndCachePois(place.id)
            if (guideRes.isFailure && poiRes.isFailure) {
                anyFailure = true
            }
        }
        return if (anyFailure && runAttemptCount < 2) Result.retry() else Result.success()
    }
}
