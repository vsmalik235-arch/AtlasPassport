package com.atlaspassport.app.data.repository

import com.atlaspassport.app.core.common.GeoMath
import com.atlaspassport.app.core.connectivity.NetworkMonitor
import com.atlaspassport.app.data.local.dao.LocalPoiDao
import com.atlaspassport.app.data.local.dao.TravelPlaceDao
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.data.remote.api.NominatimApi
import com.atlaspassport.app.data.remote.api.OverpassApi
import com.atlaspassport.app.data.remote.api.PhotonApi
import com.atlaspassport.app.data.remote.api.WikipediaApi
import com.atlaspassport.app.data.remote.api.WikivoyageApi
import com.atlaspassport.app.data.remote.parser.OverpassParser
import com.atlaspassport.app.data.remote.parser.OverpassQueryBuilder
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.domain.model.PlaceSearchResult
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.domain.model.SpecialtyType
import com.atlaspassport.app.domain.search.LocationInputParser
import com.atlaspassport.app.domain.stamp.SpecialtyExtractor
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class GuideFetchResult(
    val title: String,
    val summary: String,
    val url: String,
    val specialtyLabel: String,
    val specialtyType: SpecialtyType
)

@Singleton
class PlaceRepository @Inject constructor(
    private val placeDao: TravelPlaceDao,
    private val poiDao: LocalPoiDao,
    private val photonApi: PhotonApi,
    private val nominatimApi: NominatimApi,
    private val overpassApi: OverpassApi,
    private val wikivoyageApi: WikivoyageApi,
    private val wikipediaApi: WikipediaApi,
    private val networkMonitor: NetworkMonitor
) {
    fun observeAllPlaces(): Flow<List<TravelPlaceEntity>> = placeDao.observeAll()

    fun observePlace(placeId: String): Flow<TravelPlaceEntity?> = placeDao.observeById(placeId)

    suspend fun getPlace(placeId: String): TravelPlaceEntity? = placeDao.getById(placeId)

    suspend fun getPendingSyncPlaces(): List<TravelPlaceEntity> = placeDao.getPendingSync()

    suspend fun getAllPlaces(): List<TravelPlaceEntity> = placeDao.getAll()

    suspend fun searchPlacesOnline(
        query: String,
        biasLat: Double? = null,
        biasLon: Double? = null
    ): Result<List<PlaceSearchResult>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return Result.success(emptyList())

        // 0. Instant local resolution for pasted GPS coordinates, geo: URIs, or shared map links
        LocationInputParser.parseCoordinates(trimmed)?.let { point ->
            val label = reverseGeocodeLabel(point.latitude, point.longitude)
            return Result.success(
                listOf(
                    PlaceSearchResult(
                        name = label?.first ?: "Pinned Location",
                        country = label?.third.orEmpty(),
                        region = label?.second ?: String.format(
                            Locale.US,
                            "%.5f, %.5f",
                            point.latitude,
                            point.longitude
                        ),
                        latitude = point.latitude,
                        longitude = point.longitude,
                        source = "Coordinates"
                    )
                )
            )
        }

        if (!networkMonitor.checkCurrentConnectivity()) {
            return Result.failure(IllegalStateException("Offline — showing saved places"))
        }

        val viewbox = if (biasLat != null && biasLon != null) {
            val box = GeoMath.boundingBoxFromRadius(biasLat, biasLon, radiusKm = 45.0)
            // Nominatim viewbox order: left,top,right,bottom (west,north,east,south)
            String.format(Locale.US, "%.5f,%.5f,%.5f,%.5f", box.west, box.north, box.east, box.south)
        } else {
            null
        }

        val combined = coroutineScope {
            val photonDeferred = async {
                runCatching {
                    photonApi.search(
                        query = trimmed,
                        limit = 12,
                        lat = biasLat,
                        lon = biasLon
                    ).features.mapNotNull { feature ->
                        val coords = feature.geometry.coordinates
                        if (coords.size < 2) return@mapNotNull null
                        val props = feature.properties
                        val name = props.name ?: props.street ?: props.city ?: return@mapNotNull null
                        val typeHint = props.osmValue
                            ?.takeIf { it != "yes" && it != "unclassified" }
                            ?.replace('_', ' ')
                            ?.replaceFirstChar { it.uppercase() }
                        val region = listOfNotNull(
                            typeHint,
                            props.city?.takeIf { !it.equals(name, ignoreCase = true) },
                            props.state ?: props.county
                        ).distinct().joinToString(" · ")
                        PlaceSearchResult(
                            name = name,
                            country = props.country.orEmpty(),
                            region = region,
                            latitude = coords[1],
                            longitude = coords[0],
                            source = "Photon"
                        )
                    }
                }.getOrDefault(emptyList())
            }

            val nominatimDeferred = async {
                val localHits = if (viewbox != null) {
                    runCatching {
                        mapNominatim(
                            nominatimApi.search(
                                query = trimmed,
                                limit = 12,
                                viewbox = viewbox,
                                bounded = 1
                            )
                        )
                    }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                val globalHits = if (localHits.size < 5) {
                    runCatching {
                        mapNominatim(
                            nominatimApi.search(
                                query = trimmed,
                                limit = 12,
                                viewbox = viewbox,
                                bounded = 0
                            )
                        )
                    }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                localHits + globalHits
            }

            val overpassDeferred = async {
                if (biasLat == null || biasLon == null || trimmed.length < 3) {
                    emptyList()
                } else {
                    runCatching {
                        val bbox = GeoMath.boundingBoxFromRadius(biasLat, biasLon, radiusKm = 30.0)
                        val ql = OverpassQueryBuilder.buildNameSearchQuery(
                            rawQuery = trimmed,
                            bbox = bbox,
                            timeoutSeconds = 12,
                            limit = 25
                        )
                        OverpassParser.parseNamedResults(overpassApi.queryPois(ql))
                    }.getOrDefault(emptyList())
                }
            }

            overpassDeferred.await() + photonDeferred.await() + nominatimDeferred.await()
        }

        val queryLower = trimmed.lowercase()
        val deduped = combined
            .distinctBy {
                "${it.name.lowercase()}|${"%.3f".format(Locale.US, it.latitude)}|${"%.3f".format(Locale.US, it.longitude)}"
            }
            .sortedBy { hit ->
                val nameLower = hit.name.lowercase()
                val matchRank = when {
                    nameLower == queryLower -> 0
                    nameLower.startsWith(queryLower) -> 1
                    nameLower.contains(queryLower) -> 2
                    else -> 3
                }
                val distKm = if (biasLat != null && biasLon != null) {
                    GeoMath.haversineDistanceMeters(biasLat, biasLon, hit.latitude, hit.longitude) / 1000.0
                } else {
                    0.0
                }
                // Strongly favor local farmhouses & enterprises within 60 km over distant global hits
                val distanceBucket = when {
                    biasLat == null -> 0
                    distKm <= 15.0 -> 0
                    distKm <= 60.0 -> 1
                    distKm <= 250.0 -> 2
                    else -> 3
                }
                (distanceBucket * 10_000_000.0) + (matchRank * 1_000_000.0) + distKm.coerceAtMost(999_999.0)
            }
            .take(15)

        return Result.success(deduped)
    }

    /**
     * Reverse-geocodes any dropped map pin or pasted coordinate into (name, region, country).
     */
    suspend fun reverseGeocodeLabel(lat: Double, lon: Double): Triple<String, String, String>? {
        if (!networkMonitor.checkCurrentConnectivity()) return null
        return runCatching {
            val rev = nominatimApi.reverse(lat = lat, lon = lon)
            val addr = rev.address
            val name = rev.name?.takeIf { it.isNotBlank() }
                ?: addr?.road?.takeIf { it.isNotBlank() }
                ?: addr?.hamlet?.takeIf { it.isNotBlank() }
                ?: addr?.village?.takeIf { it.isNotBlank() }
                ?: addr?.suburb?.takeIf { it.isNotBlank() }
                ?: rev.displayName.substringBefore(",").trim().takeIf { it.isNotBlank() }
                ?: return@runCatching null
            val region = listOfNotNull(
                addr?.suburb ?: addr?.village ?: addr?.hamlet,
                addr?.city ?: addr?.town ?: addr?.stateDistrict,
                addr?.state
            ).distinct().joinToString(", ")
            Triple(name, region, addr?.country.orEmpty())
        }.getOrNull()
    }

    private fun mapNominatim(items: List<com.atlaspassport.app.data.remote.dto.NominatimResultDto>): List<PlaceSearchResult> {
        return items.mapNotNull { item ->
            val lat = item.lat.toDoubleOrNull() ?: return@mapNotNull null
            val lon = item.lon.toDoubleOrNull() ?: return@mapNotNull null
            val name = item.name?.takeIf { it.isNotBlank() }
                ?: item.address?.road
                ?: item.address?.village
                ?: item.address?.town
                ?: item.address?.city
                ?: item.displayName.substringBefore(",").trim()
            if (name.isBlank()) return@mapNotNull null
            val typeHint = item.type
                ?.takeIf { it != "yes" && it != "administrative" && it != "unclassified" }
                ?.replace('_', ' ')
                ?.replaceFirstChar { it.uppercase() }
            val area = listOfNotNull(
                typeHint,
                item.address?.suburb ?: item.address?.village ?: item.address?.hamlet,
                item.address?.city ?: item.address?.town ?: item.address?.stateDistrict,
                item.address?.state
            ).filter { !it.equals(name, ignoreCase = true) }.distinct().joinToString(" · ")
            PlaceSearchResult(
                name = name,
                country = item.address?.country.orEmpty(),
                region = area,
                latitude = lat,
                longitude = lon,
                source = "Nominatim"
            )
        }
    }

    suspend fun addPlace(
        name: String,
        country: String,
        region: String,
        latitude: Double,
        longitude: Double,
        status: PlaceStatus = PlaceStatus.PLANNED,
        notes: String = "",
        customSpecialty: String = ""
    ): TravelPlaceEntity {
        val online = networkMonitor.checkCurrentConnectivity()
        val specialty = SpecialtyExtractor.extract(
            placeName = name,
            summaryText = notes,
            customOverride = customSpecialty,
            region = region,
            country = country
        )
        val entity = TravelPlaceEntity(
            id = "place-${UUID.randomUUID()}",
            name = name.trim(),
            country = country.trim(),
            region = region.trim(),
            latitude = latitude,
            longitude = longitude,
            status = status,
            notes = notes.trim(),
            detectedSpecialty = if (customSpecialty.isBlank()) specialty.label else "",
            customSpecialty = customSpecialty.trim(),
            specialtyType = specialty.type,
            syncPending = !online,
            createdAtEpochMs = System.currentTimeMillis()
        )
        placeDao.upsert(entity)
        return entity
    }

    suspend fun updateStatus(
        placeId: String,
        status: PlaceStatus,
        visitedAtEpochMs: Long? = if (status == PlaceStatus.VISITED) System.currentTimeMillis() else null
    ) {
        placeDao.updateStatus(placeId, status, visitedAtEpochMs)
    }

    suspend fun updateOfflinePackStatus(
        placeId: String,
        status: OfflinePackStatus,
        progress: Int,
        regionId: Long? = null
    ) {
        placeDao.updateOfflinePack(placeId, status, progress.coerceIn(0, 100), regionId)
    }

    suspend fun updateCustomSpecialty(
        placeId: String,
        customSpecialty: String
    ): TravelPlaceEntity? {
        val existing = placeDao.getById(placeId) ?: return null
        val poiCuisines = poiDao.getByPlace(placeId).mapNotNull { it.cuisine.takeIf(String::isNotBlank) }
        val result = SpecialtyExtractor.extract(
            placeName = existing.name,
            summaryText = existing.guidelinesSummary,
            poiCuisines = poiCuisines,
            customOverride = customSpecialty,
            region = existing.region,
            country = existing.country
        )
        placeDao.updateCustomSpecialty(placeId, customSpecialty.trim(), result.type)
        return placeDao.getById(placeId)
    }

    suspend fun syncGuidelines(placeId: String): Result<GuideFetchResult> {
        val place = placeDao.getById(placeId)
            ?: return Result.failure(IllegalArgumentException("Place not found: $placeId"))

        if (!networkMonitor.checkCurrentConnectivity()) {
            return Result.failure(IllegalStateException("Device is offline"))
        }

        val fetched = fetchWikivoyageOrWikipedia(place.name)
            ?: return Result.failure(IllegalStateException("No travel guide found for ${place.name}"))

        val poiCuisines = poiDao.getByPlace(placeId).mapNotNull { it.cuisine.takeIf(String::isNotBlank) }
        val specialty = SpecialtyExtractor.extract(
            placeName = place.name,
            summaryText = fetched.summary,
            poiCuisines = poiCuisines,
            region = place.region,
            country = place.country
        )

        placeDao.updateGuidelines(
            id = placeId,
            title = fetched.title,
            summary = fetched.summary,
            url = fetched.url,
            detectedSpecialty = specialty.label,
            specialtyType = if (place.customSpecialty.isBlank()) specialty.type else place.specialtyType,
            syncedAt = System.currentTimeMillis()
        )

        return Result.success(
            GuideFetchResult(
                title = fetched.title,
                summary = fetched.summary,
                url = fetched.url,
                specialtyLabel = specialty.label,
                specialtyType = specialty.type
            )
        )
    }

    suspend fun deletePlace(placeId: String) {
        placeDao.deleteById(placeId)
    }

    private data class RawGuide(val title: String, val summary: String, val url: String)

    private suspend fun fetchWikivoyageOrWikipedia(placeName: String): RawGuide? {
        val voyager = runCatching {
            val res = wikivoyageApi.fetchGuide(titles = placeName)
            res.query?.pages?.values?.firstOrNull { page ->
                (page.pageid ?: -1L) > 0L && !page.extract.isNullOrBlank()
            }?.let { page ->
                RawGuide(
                    title = "${page.title} Travel Guide",
                    summary = page.extract!!.trim().take(1200),
                    url = page.fullurl ?: "https://en.wikivoyage.org/wiki/${page.title.replace(' ', '_')}"
                )
            }
        }.getOrNull()

        if (voyager != null) return voyager

        return runCatching {
            val encodedTitle = placeName.trim().replace(' ', '_')
            val summary = wikipediaApi.fetchSummary(encodedTitle)
            if (summary.extract.isBlank()) return@runCatching null
            RawGuide(
                title = summary.title.ifBlank { placeName },
                summary = summary.extract.trim().take(1200),
                url = summary.contentUrls?.desktop?.page
                    ?: summary.contentUrls?.mobile?.page
                    ?: "https://en.wikipedia.org/wiki/$encodedTitle"
            )
        }.getOrNull()
    }
}
