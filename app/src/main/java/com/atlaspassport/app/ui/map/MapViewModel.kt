package com.atlaspassport.app.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.atlaspassport.app.core.connectivity.NetworkMonitor
import com.atlaspassport.app.data.local.entity.LocalPoiEntity
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.data.repository.PlaceRepository
import com.atlaspassport.app.data.repository.PoiRepository
import com.atlaspassport.app.data.repository.RouteRepository
import com.atlaspassport.app.data.repository.StampRepository
import com.atlaspassport.app.domain.model.ActiveRouteState
import com.atlaspassport.app.domain.model.ExploredPin
import com.atlaspassport.app.domain.model.MapStyleOption
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.domain.model.PlaceSearchResult
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.domain.model.PoiCategory
import com.atlaspassport.app.domain.model.RouteProfile
import com.atlaspassport.app.domain.model.UnlockSource
import com.atlaspassport.app.ui.stamp.StampBitmapExporter
import com.atlaspassport.app.ui.stamp.StampPhotoFetcher
import com.atlaspassport.app.workers.WorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

data class MapSearchHit(
    val id: String,
    val title: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val country: String,
    val region: String,
    val source: String,
    val savedPlaceId: String? = null,
    val cachedPoi: LocalPoiEntity? = null
)

data class MapUiState(
    val places: List<TravelPlaceEntity> = emptyList(),
    val visiblePois: List<LocalPoiEntity> = emptyList(),
    val enabledCategories: Set<PoiCategory> = PoiCategory.entries.toSet(),
    val isOnline: Boolean = true,
    val pendingSyncCount: Int = 0,
    val selectedPlace: TravelPlaceEntity? = null,
    val selectedPoi: LocalPoiEntity? = null,
    val exploredPin: ExploredPin? = null,
    val activeRoute: ActiveRouteState? = null,
    val selectedProfile: RouteProfile = RouteProfile.DRIVING,
    val mapStyle: MapStyleOption = MapStyleOption.LIBERTY,
    val followUser: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<MapSearchHit> = emptyList(),
    val isSearching: Boolean = false,
    val isExploringArea: Boolean = false,
    val statusBanner: String? = null
)

@HiltViewModel
class MapViewModel @Inject constructor(
    private val placeRepository: PlaceRepository,
    private val poiRepository: PoiRepository,
    private val stampRepository: StampRepository,
    private val routeRepository: RouteRepository,
    private val stampBitmapExporter: StampBitmapExporter,
    private val stampPhotoFetcher: StampPhotoFetcher,
    private val workScheduler: WorkScheduler,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    private val enabledCategories = MutableStateFlow(PoiCategory.entries.toSet())
    private val selectedPlaceId = MutableStateFlow<String?>(null)
    private val selectedPoi = MutableStateFlow<LocalPoiEntity?>(null)
    private val exploredPin = MutableStateFlow<ExploredPin?>(null)
    private val exploredPois = MutableStateFlow<List<LocalPoiEntity>>(emptyList())
    private val activeRoute = MutableStateFlow<ActiveRouteState?>(null)
    private val selectedProfile = MutableStateFlow(RouteProfile.DRIVING)
    private val mapStyle = MutableStateFlow(MapStyleOption.LIBERTY)
    private val followUser = MutableStateFlow(false)
    private val searchQuery = MutableStateFlow("")
    private val onlineSearchResults = MutableStateFlow<List<PlaceSearchResult>>(emptyList())
    private val isSearching = MutableStateFlow(false)
    private val isExploringArea = MutableStateFlow(false)
    private val statusBanner = MutableStateFlow<String?>(null)

    private var searchJob: Job? = null

    private data class OverlaySlice(
        val categories: Set<PoiCategory>,
        val placeId: String?,
        val poi: LocalPoiEntity?,
        val pin: ExploredPin?,
        val route: ActiveRouteState?
    )

    private data class UiMetaSlice(
        val profile: RouteProfile,
        val style: MapStyleOption,
        val follow: Boolean,
        val exploring: Boolean,
        val banner: String?
    )

    private data class SearchSlice(
        val query: String,
        val remoteHits: List<PlaceSearchResult>,
        val searching: Boolean,
        val extraPois: List<LocalPoiEntity>
    )

    private val overlayFlow = combine(
        enabledCategories, selectedPlaceId, selectedPoi, exploredPin, activeRoute
    ) { cats, pid, poi, pin, route -> OverlaySlice(cats, pid, poi, pin, route) }

    private val metaFlow = combine(
        selectedProfile, mapStyle, followUser, isExploringArea, statusBanner
    ) { profile, style, follow, exploring, banner -> UiMetaSlice(profile, style, follow, exploring, banner) }

    private val searchFlow = combine(
        searchQuery, onlineSearchResults, isSearching, exploredPois
    ) { q, hits, loading, extraPois -> SearchSlice(q, hits, loading, extraPois) }

    val uiState: StateFlow<MapUiState> = combine(
        placeRepository.observeAllPlaces(),
        poiRepository.observeAllPois(),
        networkMonitor.isOnline,
        combine(overlayFlow, metaFlow, searchFlow) { o, m, s -> Triple(o, m, s) }
    ) { places, savedPois, isOnline, (ov, meta, search) ->
        val allPois = (savedPois + search.extraPois).distinctBy { it.id }
        val filteredPois = allPois.filter { it.category in ov.categories }
        val selectedPlace = ov.placeId?.let { id -> places.find { it.id == id } }

        val mergedHits = buildSearchHits(search.query, places, allPois, search.remoteHits)

        MapUiState(
            places = places,
            visiblePois = filteredPois,
            enabledCategories = ov.categories,
            isOnline = isOnline,
            pendingSyncCount = places.count { it.syncPending },
            selectedPlace = selectedPlace,
            selectedPoi = ov.poi,
            exploredPin = ov.pin,
            activeRoute = ov.route,
            selectedProfile = meta.profile,
            mapStyle = meta.style,
            followUser = meta.follow,
            searchQuery = search.query,
            searchResults = mergedHits,
            isSearching = search.searching,
            isExploringArea = meta.exploring,
            statusBanner = meta.banner
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MapUiState())

    private fun buildSearchHits(
        query: String,
        places: List<TravelPlaceEntity>,
        pois: List<LocalPoiEntity>,
        remote: List<PlaceSearchResult>
    ): List<MapSearchHit> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()

        val localPlaces = places
            .filter {
                it.name.lowercase().contains(q) ||
                    it.country.lowercase().contains(q) ||
                    it.region.lowercase().contains(q)
            }
            .take(4)
            .map {
                MapSearchHit(
                    id = "saved_${it.id}",
                    title = it.name,
                    subtitle = "${it.country.ifBlank { "Saved" }} · Saved Trip",
                    latitude = it.latitude,
                    longitude = it.longitude,
                    country = it.country,
                    region = it.region,
                    source = "Saved",
                    savedPlaceId = it.id
                )
            }

        val localPois = pois
            .filter { it.name.lowercase().contains(q) || it.cuisine.lowercase().contains(q) }
            .take(4)
            .map {
                MapSearchHit(
                    id = "poi_${it.id}",
                    title = it.name,
                    subtitle = "${it.category.label}${if (it.address.isNotBlank()) " · ${it.address}" else ""}",
                    latitude = it.latitude,
                    longitude = it.longitude,
                    country = "",
                    region = "",
                    source = "Cached POI",
                    cachedPoi = it
                )
            }

        val remoteHits = remote.mapIndexed { idx, r ->
            MapSearchHit(
                id = "remote_${idx}_${r.name}",
                title = r.name,
                subtitle = listOfNotNull(
                    r.region.takeIf(String::isNotBlank),
                    r.country.takeIf(String::isNotBlank)
                ).joinToString(", ").ifBlank {
                    String.format(Locale.US, "%.4f, %.4f", r.latitude, r.longitude)
                },
                latitude = r.latitude,
                longitude = r.longitude,
                country = r.country,
                region = r.region,
                source = r.source
            )
        }

        return (localPlaces + localPois + remoteHits)
            .distinctBy { "${it.title.lowercase()}|${"%.3f".format(it.latitude)}|${"%.3f".format(it.longitude)}" }
            .take(15)
    }

    fun onSearchQueryChange(query: String, biasLat: Double?, biasLon: Double?) {
        searchQuery.value = query
        searchJob?.cancel()
        if (query.trim().length < 2) {
            onlineSearchResults.value = emptyList()
            isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(380)
            executeOnlineSearch(query, biasLat, biasLon)
        }
    }

    fun submitSearch(biasLat: Double?, biasLon: Double?) {
        val query = searchQuery.value.trim()
        if (query.isEmpty()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            executeOnlineSearch(query, biasLat, biasLon)
        }
    }

    private suspend fun executeOnlineSearch(query: String, biasLat: Double?, biasLon: Double?) {
        isSearching.value = true
        placeRepository.searchPlacesOnline(query, biasLat = biasLat, biasLon = biasLon)
            .onSuccess { results -> onlineSearchResults.value = results }
            .onFailure { onlineSearchResults.value = emptyList() }
        isSearching.value = false
    }

    fun clearSearch() {
        searchJob?.cancel()
        searchQuery.value = ""
        onlineSearchResults.value = emptyList()
        isSearching.value = false
    }

    fun dropPin(lat: Double, lon: Double) {
        selectedPlaceId.value = null
        selectedPoi.value = null
        val coordText = String.format(Locale.US, "%.5f, %.5f", lat, lon)
        exploredPin.value = ExploredPin(
            name = "Dropped Pin",
            subtitle = coordText,
            country = "",
            region = "",
            latitude = lat,
            longitude = lon,
            source = "Map Pin"
        )
        viewModelScope.launch {
            val resolved = placeRepository.reverseGeocodeLabel(lat, lon) ?: return@launch
            val current = exploredPin.value ?: return@launch
            if (current.latitude == lat && current.longitude == lon && current.source == "Map Pin") {
                exploredPin.value = current.copy(
                    name = resolved.first,
                    subtitle = resolved.second.ifBlank { coordText },
                    region = resolved.second,
                    country = resolved.third
                )
            }
        }
    }

    fun selectSearchHit(hit: MapSearchHit) {
        clearSearch()
        when {
            hit.savedPlaceId != null -> selectPlace(hit.savedPlaceId)
            hit.cachedPoi != null -> selectPoi(hit.cachedPoi)
            else -> {
                selectedPlaceId.value = null
                selectedPoi.value = null
                exploredPin.value = ExploredPin(
                    name = hit.title,
                    subtitle = hit.subtitle,
                    country = hit.country,
                    region = hit.region,
                    latitude = hit.latitude,
                    longitude = hit.longitude,
                    source = hit.source
                )
            }
        }
    }

    fun saveCustomPlace(
        name: String,
        categoryHint: String,
        notes: String,
        latitude: Double,
        longitude: Double,
        downloadOfflinePack: Boolean
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val rev = placeRepository.reverseGeocodeLabel(latitude, longitude)
            val status = if (downloadOfflinePack) PlaceStatus.CURRENT_TRAVEL else PlaceStatus.PLANNED
            val saved = placeRepository.addPlace(
                name = cleanName,
                country = rev?.third.orEmpty(),
                region = rev?.second.orEmpty(),
                latitude = latitude,
                longitude = longitude,
                status = status,
                notes = notes.trim(),
                customSpecialty = categoryHint.trim()
            )
            if (downloadOfflinePack) {
                placeRepository.updateOfflinePackStatus(saved.id, OfflinePackStatus.QUEUED, 5)
                workScheduler.enqueueAreaPackDownload(saved.id)
                statusBanner.value = "Saved ${saved.name} — caching 12 km offline area"
            } else {
                statusBanner.value = "Saved \"${saved.name}\" — now searchable offline!"
            }
            clearSearch()
            exploredPin.value = null
            selectedPlaceId.value = saved.id
        }
    }

    fun saveExploredPinToTrips(pin: ExploredPin, downloadOfflinePack: Boolean) {
        viewModelScope.launch {
            val status = if (downloadOfflinePack) PlaceStatus.CURRENT_TRAVEL else PlaceStatus.PLANNED
            val saved = placeRepository.addPlace(
                name = pin.name,
                country = pin.country,
                region = pin.region,
                latitude = pin.latitude,
                longitude = pin.longitude,
                status = status
            )
            if (downloadOfflinePack) {
                placeRepository.updateOfflinePackStatus(saved.id, OfflinePackStatus.QUEUED, 5)
                workScheduler.enqueueAreaPackDownload(saved.id)
                statusBanner.value = "Saved ${saved.name} — downloading 12 km offline pack"
            } else {
                workScheduler.enqueuePendingSync()
                statusBanner.value = if (saved.syncPending) {
                    "Saved ${saved.name} offline — queued for auto-sync"
                } else {
                    "Saved ${saved.name} to your trips"
                }
            }
            exploredPin.value = null
            selectedPlaceId.value = saved.id
        }
    }

    fun exploreNearby(centerLat: Double, centerLon: Double) {
        viewModelScope.launch {
            isExploringArea.value = true
            poiRepository.exploreAreaPois(centerLat, centerLon, radiusKm = 3.5)
                .onSuccess { found ->
                    exploredPois.value = found
                    statusBanner.value = if (found.isNotEmpty()) {
                        "Loaded ${found.size} nearby places"
                    } else {
                        "No extra POIs found in this area"
                    }
                }
                .onFailure { err ->
                    statusBanner.value = err.message ?: "Offline — showing cached POIs"
                }
            isExploringArea.value = false
        }
    }

    fun setMapStyle(style: MapStyleOption) {
        mapStyle.value = style
    }

    fun toggleFollowUser() {
        followUser.value = !followUser.value
    }

    fun toggleCategory(category: PoiCategory) {
        val current = enabledCategories.value
        enabledCategories.value = if (category in current) current - category else current + category
    }

    fun selectPlace(placeId: String?) {
        selectedPoi.value = null
        exploredPin.value = null
        selectedPlaceId.value = placeId
    }

    fun selectPoi(poi: LocalPoiEntity?) {
        selectedPlaceId.value = null
        exploredPin.value = null
        selectedPoi.value = poi
    }

    fun clearSelection() {
        selectedPlaceId.value = null
        selectedPoi.value = null
        exploredPin.value = null
    }

    fun toggleVisited(place: TravelPlaceEntity) {
        viewModelScope.launch {
            if (place.status == PlaceStatus.VISITED) {
                placeRepository.updateStatus(place.id, PlaceStatus.PLANNED, null)
            } else {
                val match = stampPhotoFetcher.findOrFetchPhoto(place, preferUserPhoto = true)
                val stamp = stampRepository.unlockStampForPlace(
                    placeId = place.id,
                    source = UnlockSource.MANUAL,
                    photoPath = match.localPhotoPath,
                    bitmapPathProvider = { s -> stampBitmapExporter.exportAndSave(s) }
                )
                if (stamp != null) {
                    statusBanner.value = "Stamp unlocked for ${stamp.placeName}: ${stamp.specialtyLabel}"
                }
            }
        }
    }

    fun setCurrentTravel(place: TravelPlaceEntity) {
        viewModelScope.launch {
            placeRepository.updateStatus(place.id, PlaceStatus.CURRENT_TRAVEL, place.visitedAtEpochMs)
            placeRepository.updateOfflinePackStatus(place.id, OfflinePackStatus.QUEUED, 5)
            workScheduler.enqueueAreaPackDownload(place.id)
        }
    }

    fun routeToTarget(
        savedPlaceId: String?,
        name: String,
        originLat: Double,
        originLon: Double,
        destLat: Double,
        destLon: Double,
        profile: RouteProfile = selectedProfile.value
    ) {
        selectedProfile.value = profile
        viewModelScope.launch {
            val route = routeRepository.computeActiveRoute(
                savedPlaceId = savedPlaceId,
                destinationName = name,
                originLat = originLat,
                originLon = originLon,
                destLat = destLat,
                destLon = destLon,
                profile = profile
            )
            activeRoute.value = route
        }
    }

    fun switchRouteProfile(profile: RouteProfile, originLat: Double, originLon: Double) {
        val current = activeRoute.value ?: return
        routeToTarget(
            savedPlaceId = current.destinationId,
            name = current.destinationName,
            originLat = originLat,
            originLon = originLon,
            destLat = current.destLat,
            destLon = current.destLon,
            profile = profile
        )
    }

    fun clearRoute() {
        activeRoute.value = null
        followUser.value = false
    }

    fun dismissBanner() {
        statusBanner.value = null
    }
}
