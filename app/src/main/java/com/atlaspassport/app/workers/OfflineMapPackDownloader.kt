package com.atlaspassport.app.workers

import android.content.Context
import com.atlaspassport.app.core.common.GeoMath
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class OfflineMapPackResult(
    val regionId: Long?,
    val completed: Boolean,
    val message: String
)

@Singleton
class OfflineMapPackDownloader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    /**
     * Downloads OpenFreeMap vector tiles inside a 12 km radius bounding box using MapLibre OfflineManager.
     */
    suspend fun downloadRegion(
        placeId: String,
        placeName: String,
        latitude: Double,
        longitude: Double,
        radiusKm: Double = GeoMath.DEFAULT_PACK_RADIUS_KM,
        onProgress: (Int) -> Unit
    ): OfflineMapPackResult {
        val bbox = GeoMath.boundingBoxFromRadius(latitude, longitude, radiusKm)
        val bounds = LatLngBounds.Builder()
            .include(LatLng(bbox.north, bbox.east))
            .include(LatLng(bbox.south, bbox.west))
            .build()
        val pixelRatio = context.resources.displayMetrics.density.coerceIn(1f, 3f)

        val definition = OfflineTilePyramidRegionDefinition(
            OPEN_FREE_MAP_STYLE_URL,
            bounds,
            MIN_ZOOM,
            MAX_ZOOM,
            pixelRatio
        )

        val metadata = JSONObject()
            .put("placeId", placeId)
            .put("placeName", placeName)
            .toString()
            .toByteArray(Charsets.UTF_8)

        val result = withTimeoutOrNull(DOWNLOAD_TIMEOUT_MS) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine<OfflineMapPackResult> { cont ->
                    val offlineManager = OfflineManager.getInstance(context)
                    offlineManager.createOfflineRegion(
                        definition,
                        metadata,
                        object : OfflineManager.CreateOfflineRegionCallback {
                            override fun onCreate(offlineRegion: OfflineRegion) {
                                var finished = false
                                offlineRegion.setObserver(object : OfflineRegion.OfflineRegionObserver {
                                    override fun onStatusChanged(status: OfflineRegionStatus) {
                                        val pct = if (status.requiredResourceCount > 0L) {
                                            ((status.completedResourceCount * 100L) / status.requiredResourceCount)
                                                .toInt()
                                                .coerceIn(0, 100)
                                        } else {
                                            0
                                        }
                                        onProgress(pct)
                                        if (status.isComplete && !finished) {
                                            finished = true
                                            offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                            if (cont.isActive) {
                                                cont.resume(
                                                    OfflineMapPackResult(
                                                        regionId = offlineRegion.id,
                                                        completed = true,
                                                        message = "Downloaded ${status.completedResourceCount} map resources"
                                                    )
                                                )
                                            }
                                        }
                                    }

                                    override fun onError(error: OfflineRegionError) {
                                        if (!finished) {
                                            finished = true
                                            offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                            if (cont.isActive) {
                                                cont.resume(
                                                    OfflineMapPackResult(
                                                        regionId = offlineRegion.id,
                                                        completed = false,
                                                        message = error.message ?: error.reason
                                                    )
                                                )
                                            }
                                        }
                                    }

                                    override fun mapboxTileCountLimitExceeded(limit: Long) {
                                        if (!finished) {
                                            finished = true
                                            offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                            if (cont.isActive) {
                                                cont.resume(
                                                    OfflineMapPackResult(
                                                        regionId = offlineRegion.id,
                                                        completed = false,
                                                        message = "Tile limit exceeded ($limit)"
                                                    )
                                                )
                                            }
                                        }
                                    }
                                })
                                offlineRegion.setDownloadState(OfflineRegion.STATE_ACTIVE)
                                cont.invokeOnCancellation {
                                    offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                }
                            }

                            override fun onError(error: String) {
                                if (cont.isActive) {
                                    cont.resume(
                                        OfflineMapPackResult(
                                            regionId = null,
                                            completed = false,
                                            message = error
                                        )
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }

        return result ?: OfflineMapPackResult(
            regionId = null,
            completed = false,
            message = "Map tile download timed out"
        )
    }

    companion object {
        const val OPEN_FREE_MAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
        const val MIN_ZOOM = 10.0
        const val MAX_ZOOM = 14.0
        private const val DOWNLOAD_TIMEOUT_MS = 120_000L
    }
}
