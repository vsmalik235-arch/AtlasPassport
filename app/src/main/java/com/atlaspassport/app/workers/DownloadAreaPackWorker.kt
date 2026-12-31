package com.atlaspassport.app.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.atlaspassport.app.core.common.GeoMath
import com.atlaspassport.app.data.repository.PlaceRepository
import com.atlaspassport.app.data.repository.PoiRepository
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.location.GeofenceManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@HiltWorker
class DownloadAreaPackWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val placeRepository: PlaceRepository,
    private val poiRepository: PoiRepository,
    private val mapPackDownloader: OfflineMapPackDownloader,
    private val geofenceManager: GeofenceManager,
    private val notificationHelper: NotificationHelper
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val placeId = inputData.getString(KEY_PLACE_ID) ?: return Result.failure()
        val place = placeRepository.getPlace(placeId) ?: return Result.failure()
        val notifId = NOTIFICATION_ID_BASE + (placeId.hashCode() and 0x0FFF)

        val updateStage: suspend (String, Int) -> Unit = { stage, progress ->
            val clamped = progress.coerceIn(0, 100)
            placeRepository.updateOfflinePackStatus(placeId, OfflinePackStatus.DOWNLOADING, clamped)
            setProgress(workDataOf(KEY_PROGRESS to clamped, KEY_STAGE to stage))
            runCatching {
                setForeground(
                    notificationHelper.createDownloadForegroundInfo(
                        notificationId = notifId,
                        placeName = place.name,
                        stageText = stage,
                        progress = clamped
                    )
                )
            }
        }

        // Step 0: Register geofence immediately (works even offline)
        geofenceManager.registerGeofenceForPlace(place)

        // Step 1: Download offline map tiles (12 km radius) — 5% -> 55%
        updateStage("Downloading 12 km offline map pack…", 10)
        val mapResult = coroutineScope {
            var lastReported = 10
            mapPackDownloader.downloadRegion(
                placeId = place.id,
                placeName = place.name,
                latitude = place.latitude,
                longitude = place.longitude,
                radiusKm = GeoMath.DEFAULT_PACK_RADIUS_KM
            ) { tilePct ->
                val overall = 10 + (tilePct * 45) / 100
                if (overall - lastReported >= 5 || tilePct == 100) {
                    lastReported = overall
                    launch {
                        placeRepository.updateOfflinePackStatus(placeId, OfflinePackStatus.DOWNLOADING, overall)
                    }
                }
            }
        }

        // Step 2: Fetch & cache all 6 Overpass POI categories — 55% -> 80%
        updateStage("Caching local shops, dining, stays & monuments…", 60)
        val poiResult = poiRepository.fetchAndCachePois(placeId, GeoMath.DEFAULT_PACK_RADIUS_KM)
        val cachedPoiCount = poiResult.getOrElse { poiRepository.getPoisForPlace(placeId).size }

        // Step 3: Fetch & cache Wikivoyage/Wikipedia guidelines + specialty keywords — 80% -> 95%
        updateStage("Downloading travel guidelines & specialty keywords…", 82)
        val guideResult = placeRepository.syncGuidelines(placeId)

        val anySuccess = mapResult.completed || poiResult.isSuccess || guideResult.isSuccess
        val finalStatus = if (anySuccess) OfflinePackStatus.READY else OfflinePackStatus.FAILED
        placeRepository.updateOfflinePackStatus(
            placeId = placeId,
            status = finalStatus,
            progress = if (anySuccess) 100 else 0,
            regionId = mapResult.regionId
        )

        if (anySuccess) {
            notificationHelper.notifyPackReady(
                placeName = place.name,
                poiCount = cachedPoiCount,
                mapTilesReady = mapResult.completed
            )
            return Result.success(
                workDataOf(
                    KEY_PROGRESS to 100,
                    KEY_POI_COUNT to cachedPoiCount,
                    KEY_MAP_READY to mapResult.completed
                )
            )
        }

        return if (runAttemptCount < 2) Result.retry() else Result.failure()
    }

    companion object {
        const val KEY_PLACE_ID = "place_id"
        const val KEY_PROGRESS = "progress"
        const val KEY_STAGE = "stage"
        const val KEY_POI_COUNT = "poi_count"
        const val KEY_MAP_READY = "map_ready"
        private const val NOTIFICATION_ID_BASE = 2100
    }
}
