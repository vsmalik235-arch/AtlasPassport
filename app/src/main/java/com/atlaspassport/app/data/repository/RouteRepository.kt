package com.atlaspassport.app.data.repository

import com.atlaspassport.app.core.common.GeoMath
import com.atlaspassport.app.core.connectivity.NetworkMonitor
import com.atlaspassport.app.data.local.dao.CachedRouteDao
import com.atlaspassport.app.data.local.entity.CachedRouteEntity
import com.atlaspassport.app.data.remote.api.OsrmApi
import com.atlaspassport.app.domain.model.GeoPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RouteRepository @Inject constructor(
    private val cachedRouteDao: CachedRouteDao,
    private val osrmApi: OsrmApi,
    private val networkMonitor: NetworkMonitor
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observeLatestRoute(placeId: String): Flow<CachedRouteEntity?> =
        cachedRouteDao.observeLatestForPlace(placeId)

    suspend fun fetchOrFallbackRoute(
        placeId: String,
        originLat: Double,
        originLon: Double,
        destLat: Double,
        destLon: Double,
        profile: String = "driving"
    ): CachedRouteEntity {
        if (networkMonitor.checkCurrentConnectivity()) {
            val coords = String.format(
                Locale.US,
                "%.5f,%.5f;%.5f,%.5f",
                originLon, originLat, destLon, destLat
            )
            val remote = runCatching {
                val res = osrmApi.route(profile = profile, coordinates = coords)
                val first = res.routes.firstOrNull() ?: return@runCatching null
                val points = GeoMath.decodePolyline(first.geometry)
                if (points.isEmpty()) return@runCatching null
                CachedRouteEntity(
                    id = "${placeId}_$profile",
                    placeId = placeId,
                    originLat = originLat,
                    originLon = originLon,
                    destLat = destLat,
                    destLon = destLon,
                    profile = profile,
                    distanceMeters = first.distance,
                    durationSeconds = first.duration,
                    polylineJson = json.encodeToString(points.map { listOf(it.latitude, it.longitude) }),
                    isFallbackStraightLine = false,
                    fetchedAtEpochMs = System.currentTimeMillis()
                )
            }.getOrNull()

            if (remote != null) {
                cachedRouteDao.upsert(remote)
                return remote
            }
        }

        // Offline: return previously cached polyline if available
        cachedRouteDao.getLatestForPlace(placeId, profile)?.let { return it }

        // Straight-line geodesic fallback
        val distance = GeoMath.haversineDistanceMeters(originLat, originLon, destLat, destLon)
        val duration = GeoMath.estimateDurationSeconds(distance, profile)
        val straightLine = GeoMath.straightLinePolyline(
            GeoPoint(originLat, originLon),
            GeoPoint(destLat, destLon),
            segments = 8
        )
        val fallback = CachedRouteEntity(
            id = "${placeId}_$profile",
            placeId = placeId,
            originLat = originLat,
            originLon = originLon,
            destLat = destLat,
            destLon = destLon,
            profile = profile,
            distanceMeters = distance,
            durationSeconds = duration,
            polylineJson = json.encodeToString(straightLine.map { listOf(it.latitude, it.longitude) }),
            isFallbackStraightLine = true,
            fetchedAtEpochMs = System.currentTimeMillis()
        )
        cachedRouteDao.upsert(fallback)
        return fallback
    }

    fun decodePolylinePoints(polylineJson: String): List<GeoPoint> {
        return runCatching {
            json.decodeFromString<List<List<Double>>>(polylineJson)
                .filter { it.size >= 2 }
                .map { GeoPoint(it[0], it[1]) }
        }.getOrDefault(emptyList())
    }
}
