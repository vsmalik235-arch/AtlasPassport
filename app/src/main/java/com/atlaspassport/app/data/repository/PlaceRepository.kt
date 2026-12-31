package com.atlaspassport.app.data.repository

import com.atlaspassport.app.core.connectivity.NetworkMonitor
import com.atlaspassport.app.data.local.dao.LocalPoiDao
import com.atlaspassport.app.data.local.dao.TravelPlaceDao
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.data.remote.api.NominatimApi
import com.atlaspassport.app.data.remote.api.PhotonApi
import com.atlaspassport.app.data.remote.api.WikipediaApi
import com.atlaspassport.app.data.remote.api.WikivoyageApi
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.domain.model.PlaceSearchResult
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.domain.model.SpecialtyType
import com.atlaspassport.app.domain.stamp.SpecialtyExtractor
import kotlinx.coroutines.flow.Flow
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
        if (!networkMonitor.checkCurrentConnectivity()) {
            return Result.failure(IllegalStateException("Offline — showing saved places"))
        }

        val photonResults = runCatching {
            photonApi.search(
                query = trimmed,
                limit = 10,
                lat = biasLat,
                lon = biasLon
            ).features.mapNotNull { feature ->
                val coords = feature.geometry.coordinates
                if (coords.size < 2) return@mapNotNull null
                val props = feature.properties
                val name = props.name ?: props.city ?: return@mapNotNull null
                PlaceSearchResult(
                    name = name,
                    country = props.country.orEmpty(),
                    region = props.state ?: props.county.orEmpty(),
                    latitude = coords[1],
                    longitude = coords[0],
                    source = "Photon"
                )
            }
        }.getOrDefault(emptyList())

        if (photonResults.isNotEmpty()) {
            return Result.success(photonResults.distinctBy { "${it.name}|${it.country}" })
        }

        // Nominatim fallback
        return runCatching {
            nominatimApi.search(trimmed, limit = 10).mapNotNull { item ->
                val lat = item.lat.toDoubleOrNull() ?: return@mapNotNull null
                val lon = item.lon.toDoubleOrNull() ?: return@mapNotNull null
                val name = item.name?.takeIf { it.isNotBlank() }
                    ?: item.address?.city
                    ?: item.address?.town
                    ?: item.address?.village
                    ?: item.displayName.substringBefore(",").trim()
                if (name.isBlank()) return@mapNotNull null
                PlaceSearchResult(
                    name = name,
                    country = item.address?.country.orEmpty(),
                    region = item.address?.state.orEmpty(),
                    latitude = lat,
                    longitude = lon,
                    source = "Nominatim"
                )
            }.distinctBy { "${it.name}|${it.country}" }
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
            customOverride = customSpecialty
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
