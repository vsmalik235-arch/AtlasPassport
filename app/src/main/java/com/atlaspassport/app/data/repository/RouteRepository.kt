package com.atlaspassport.app.data.repository

import com.atlaspassport.app.core.common.GeoMath
import com.atlaspassport.app.core.connectivity.NetworkMonitor
import com.atlaspassport.app.data.local.dao.CachedRouteDao
import com.atlaspassport.app.data.local.entity.CachedRouteEntity
import com.atlaspassport.app.data.remote.api.OsrmApi
import com.atlaspassport.app.data.remote.dto.OsrmStepDto
import com.atlaspassport.app.domain.model.ActiveRouteState
import com.atlaspassport.app.domain.model.GeoPoint
import com.atlaspassport.app.domain.model.RouteProfile
import com.atlaspassport.app.domain.model.RouteStep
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
        val routeProfile = RouteProfile.entries.firstOrNull { it.osrmProfile == profile } ?: RouteProfile.DRIVING
        val active = computeActiveRoute(
            savedPlaceId = placeId,
            destinationName = placeId,
            originLat = originLat,
            originLon = originLon,
            destLat = destLat,
            destLon = destLon,
            profile = routeProfile
        )
        return CachedRouteEntity(
            id = "${placeId}_${routeProfile.osrmProfile}",
            placeId = placeId,
            originLat = originLat,
            originLon = originLon,
            destLat = destLat,
            destLon = destLon,
            profile = routeProfile.osrmProfile,
            distanceMeters = active.distanceMeters,
            durationSeconds = active.durationSeconds,
            polylineJson = json.encodeToString(active.points.map { listOf(it.latitude, it.longitude) }),
            isFallbackStraightLine = active.isFallbackStraightLine,
            fetchedAtEpochMs = System.currentTimeMillis()
        )
    }

    /**
     * Computes Drive / Walk / Cycle route with OSRM turn-by-turn steps.
     * Persists to Room only when [savedPlaceId] references a saved trip (never fails FK on dropped pins).
     */
    suspend fun computeActiveRoute(
        savedPlaceId: String?,
        destinationName: String,
        originLat: Double,
        originLon: Double,
        destLat: Double,
        destLon: Double,
        profile: RouteProfile = RouteProfile.DRIVING
    ): ActiveRouteState {
        if (networkMonitor.checkCurrentConnectivity()) {
            val coords = String.format(
                Locale.US,
                "%.5f,%.5f;%.5f,%.5f",
                originLon, originLat, destLon, destLat
            )
            val remote = runCatching {
                val res = osrmApi.route(profile = profile.osrmProfile, coordinates = coords)
                val first = res.routes.firstOrNull() ?: return@runCatching null
                val points = GeoMath.decodePolyline(first.geometry)
                if (points.isEmpty()) return@runCatching null
                val steps = first.legs
                    .flatMap { it.steps }
                    .mapNotNull(::formatStep)
                    .take(25)

                if (savedPlaceId != null) {
                    cachedRouteDao.upsert(
                        CachedRouteEntity(
                            id = "${savedPlaceId}_${profile.osrmProfile}",
                            placeId = savedPlaceId,
                            originLat = originLat,
                            originLon = originLon,
                            destLat = destLat,
                            destLon = destLon,
                            profile = profile.osrmProfile,
                            distanceMeters = first.distance,
                            durationSeconds = first.duration,
                            polylineJson = json.encodeToString(points.map { listOf(it.latitude, it.longitude) }),
                            isFallbackStraightLine = false,
                            fetchedAtEpochMs = System.currentTimeMillis()
                        )
                    )
                }

                ActiveRouteState(
                    destinationId = savedPlaceId,
                    destinationName = destinationName,
                    destLat = destLat,
                    destLon = destLon,
                    profile = profile,
                    distanceMeters = first.distance,
                    durationSeconds = first.duration,
                    points = points,
                    steps = steps,
                    isFallbackStraightLine = false
                )
            }.getOrNull()

            if (remote != null) return remote
        }

        // Offline: return previously cached polyline if this is a saved place
        if (savedPlaceId != null) {
            cachedRouteDao.getLatestForPlace(savedPlaceId, profile.osrmProfile)?.let { cached ->
                return ActiveRouteState(
                    destinationId = savedPlaceId,
                    destinationName = destinationName,
                    destLat = cached.destLat,
                    destLon = cached.destLon,
                    profile = profile,
                    distanceMeters = cached.distanceMeters,
                    durationSeconds = cached.durationSeconds,
                    points = decodePolylinePoints(cached.polylineJson),
                    steps = listOf(RouteStep("Follow cached route to $destinationName", cached.distanceMeters)),
                    isFallbackStraightLine = cached.isFallbackStraightLine
                )
            }
        }

        // Straight-line geodesic fallback
        val distance = GeoMath.haversineDistanceMeters(originLat, originLon, destLat, destLon)
        val duration = GeoMath.estimateDurationSeconds(distance, profile.osrmProfile)
        val straightLine = GeoMath.straightLinePolyline(
            GeoPoint(originLat, originLon),
            GeoPoint(destLat, destLon),
            segments = 10
        )
        if (savedPlaceId != null) {
            cachedRouteDao.upsert(
                CachedRouteEntity(
                    id = "${savedPlaceId}_${profile.osrmProfile}",
                    placeId = savedPlaceId,
                    originLat = originLat,
                    originLon = originLon,
                    destLat = destLat,
                    destLon = destLon,
                    profile = profile.osrmProfile,
                    distanceMeters = distance,
                    durationSeconds = duration,
                    polylineJson = json.encodeToString(straightLine.map { listOf(it.latitude, it.longitude) }),
                    isFallbackStraightLine = true,
                    fetchedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
        return ActiveRouteState(
            destinationId = savedPlaceId,
            destinationName = destinationName,
            destLat = destLat,
            destLon = destLon,
            profile = profile,
            distanceMeters = distance,
            durationSeconds = duration,
            points = straightLine,
            steps = listOf(RouteStep("Offline straight-line heading toward $destinationName", distance)),
            isFallbackStraightLine = true
        )
    }

    private fun formatStep(step: OsrmStepDto): RouteStep? {
        val type = step.maneuver?.type.orEmpty()
        val modifier = step.maneuver?.modifier
        val road = step.name.trim()
        val verb = when (type) {
            "depart" -> "Head"
            "arrive" -> "Arrive at destination"
            "roundabout", "rotary" -> "Take roundabout"
            "fork" -> "Keep"
            "merge" -> "Merge"
            "turn" -> "Turn"
            "new name", "continue" -> "Continue"
            else -> type.replaceFirstChar { it.uppercase() }.ifBlank { "Continue" }
        }
        val dir = modifier?.takeIf { type != "arrive" }?.let { " $it" }.orEmpty()
        val onRoad = when {
            type == "arrive" -> ""
            road.isNotBlank() -> " onto $road"
            else -> ""
        }
        val text = if (type == "arrive") verb else "$verb$dir$onRoad".trim()
        if (text.isBlank()) return null
        return RouteStep(
            instruction = text,
            distanceMeters = step.distance,
            modifier = modifier
        )
    }

    fun decodePolylinePoints(polylineJson: String): List<GeoPoint> {
        return runCatching {
            json.decodeFromString<List<List<Double>>>(polylineJson)
                .filter { it.size >= 2 }
                .map { GeoPoint(it[0], it[1]) }
        }.getOrDefault(emptyList())
    }
}
