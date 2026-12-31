package com.atlaspassport.app.data.repository

import com.atlaspassport.app.core.common.GeoMath
import com.atlaspassport.app.core.connectivity.NetworkMonitor
import com.atlaspassport.app.data.local.dao.LocalPoiDao
import com.atlaspassport.app.data.local.dao.TravelPlaceDao
import com.atlaspassport.app.data.local.entity.LocalPoiEntity
import com.atlaspassport.app.data.remote.api.OverpassApi
import com.atlaspassport.app.data.remote.parser.OverpassParser
import com.atlaspassport.app.data.remote.parser.OverpassQueryBuilder
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PoiRepository @Inject constructor(
    private val poiDao: LocalPoiDao,
    private val placeDao: TravelPlaceDao,
    private val overpassApi: OverpassApi,
    private val networkMonitor: NetworkMonitor
) {
    fun observeAllPois(): Flow<List<LocalPoiEntity>> = poiDao.observeAll()

    fun observePoisForPlace(placeId: String): Flow<List<LocalPoiEntity>> =
        poiDao.observeByPlace(placeId)

    suspend fun getPoisForPlace(placeId: String): List<LocalPoiEntity> =
        poiDao.getByPlace(placeId)

    suspend fun fetchAndCachePois(
        placeId: String,
        radiusKm: Double = GeoMath.DEFAULT_PACK_RADIUS_KM
    ): Result<Int> {
        val place = placeDao.getById(placeId)
            ?: return Result.failure(IllegalArgumentException("Place not found: $placeId"))

        if (!networkMonitor.checkCurrentConnectivity()) {
            return Result.failure(IllegalStateException("Offline — using cached POIs"))
        }

        val bbox = GeoMath.boundingBoxFromRadius(place.latitude, place.longitude, radiusKm)
        val query = OverpassQueryBuilder.buildBoundingBoxQuery(bbox)

        return runCatching {
            val response = overpassApi.queryPois(query)
            val parsed = OverpassParser.parse(response, placeId = placeId)
            if (parsed.isNotEmpty()) {
                poiDao.deleteByPlace(placeId)
                poiDao.upsertAll(parsed)
                placeDao.updatePoiCount(placeId, parsed.size)
            }
            parsed.size
        }
    }

    /**
     * Queries Overpass for nearby POIs around any map viewport center without mutating saved trips.
     */
    suspend fun exploreAreaPois(
        centerLat: Double,
        centerLon: Double,
        radiusKm: Double = 3.5
    ): Result<List<LocalPoiEntity>> {
        if (!networkMonitor.checkCurrentConnectivity()) {
            return Result.failure(IllegalStateException("Offline — showing cached POIs"))
        }
        val bbox = GeoMath.boundingBoxFromRadius(centerLat, centerLon, radiusKm)
        val query = OverpassQueryBuilder.buildBoundingBoxQuery(bbox, timeoutSeconds = 20, perCategoryLimit = 18)
        return runCatching {
            val response = overpassApi.queryPois(query)
            OverpassParser.parse(response, placeId = "explore", maxPerCategory = 15)
        }
    }
}
