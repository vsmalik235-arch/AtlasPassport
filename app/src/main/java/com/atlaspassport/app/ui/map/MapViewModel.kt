package com.atlaspassport.app.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.atlaspassport.app.core.connectivity.NetworkMonitor
import com.atlaspassport.app.data.local.entity.CachedRouteEntity
import com.atlaspassport.app.data.local.entity.LocalPoiEntity
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.data.repository.PlaceRepository
import com.atlaspassport.app.data.repository.PoiRepository
import com.atlaspassport.app.data.repository.RouteRepository
import com.atlaspassport.app.data.repository.StampRepository
import com.atlaspassport.app.domain.model.GeoPoint
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.domain.model.PoiCategory
import com.atlaspassport.app.domain.model.UnlockSource
import com.atlaspassport.app.ui.stamp.StampBitmapExporter
import com.atlaspassport.app.workers.WorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MapUiState(
    val places: List<TravelPlaceEntity> = emptyList(),
    val visiblePois: List<LocalPoiEntity> = emptyList(),
    val enabledCategories: Set<PoiCategory> = PoiCategory.entries.toSet(),
    val isOnline: Boolean = true,
    val pendingSyncCount: Int = 0,
    val selectedPlace: TravelPlaceEntity? = null,
    val selectedPoi: LocalPoiEntity? = null,
    val activeRoute: CachedRouteEntity? = null,
    val routePoints: List<GeoPoint> = emptyList(),
    val unlockedBanner: String? = null
)

@HiltViewModel
class MapViewModel @Inject constructor(
    private val placeRepository: PlaceRepository,
    private val poiRepository: PoiRepository,
    private val stampRepository: StampRepository,
    private val routeRepository: RouteRepository,
    private val stampBitmapExporter: StampBitmapExporter,
    private val workScheduler: WorkScheduler,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    private val enabledCategories = MutableStateFlow(PoiCategory.entries.toSet())
    private val selectedPlaceId = MutableStateFlow<String?>(null)
    private val selectedPoi = MutableStateFlow<LocalPoiEntity?>(null)
    private val activeRoute = MutableStateFlow<CachedRouteEntity?>(null)
    private val unlockedBanner = MutableStateFlow<String?>(null)

    private data class SelectionSlice(
        val categories: Set<PoiCategory>,
        val placeId: String?,
        val poi: LocalPoiEntity?,
        val route: CachedRouteEntity?,
        val banner: String?
    )

    private val selectionFlow = combine(
        enabledCategories,
        selectedPlaceId,
        selectedPoi,
        activeRoute,
        unlockedBanner
    ) { cats, pid, poi, route, banner ->
        SelectionSlice(cats, pid, poi, route, banner)
    }

    val uiState: StateFlow<MapUiState> = combine(
        placeRepository.observeAllPlaces(),
        poiRepository.observeAllPois(),
        networkMonitor.isOnline,
        selectionFlow
    ) { places, pois, isOnline, sel ->
        val filteredPois = pois.filter { it.category in sel.categories }
        val selectedPlace = sel.placeId?.let { id -> places.find { it.id == id } }
        val routePts = sel.route?.let { routeRepository.decodePolylinePoints(it.polylineJson) }.orEmpty()
        MapUiState(
            places = places,
            visiblePois = filteredPois,
            enabledCategories = sel.categories,
            isOnline = isOnline,
            pendingSyncCount = places.count { it.syncPending },
            selectedPlace = selectedPlace,
            selectedPoi = sel.poi,
            activeRoute = sel.route,
            routePoints = routePts,
            unlockedBanner = sel.banner
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MapUiState())

    fun toggleCategory(category: PoiCategory) {
        val current = enabledCategories.value
        enabledCategories.value = if (category in current) current - category else current + category
    }

    fun selectPlace(placeId: String?) {
        selectedPoi.value = null
        selectedPlaceId.value = placeId
    }

    fun selectPoi(poi: LocalPoiEntity?) {
        selectedPlaceId.value = null
        selectedPoi.value = poi
    }

    fun clearSelection() {
        selectedPlaceId.value = null
        selectedPoi.value = null
    }

    fun toggleVisited(place: TravelPlaceEntity) {
        viewModelScope.launch {
            if (place.status == PlaceStatus.VISITED) {
                placeRepository.updateStatus(place.id, PlaceStatus.PLANNED, null)
            } else {
                val stamp = stampRepository.unlockStampForPlace(
                    placeId = place.id,
                    source = UnlockSource.MANUAL,
                    bitmapPathProvider = { s -> stampBitmapExporter.exportAndSave(s) }
                )
                if (stamp != null) {
                    unlockedBanner.value = "Stamp unlocked for ${stamp.placeName}: ${stamp.specialtyLabel}"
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

    fun buildRouteToPlace(place: TravelPlaceEntity, originLat: Double, originLon: Double) {
        viewModelScope.launch {
            val route = routeRepository.fetchOrFallbackRoute(
                placeId = place.id,
                originLat = originLat,
                originLon = originLon,
                destLat = place.latitude,
                destLon = place.longitude
            )
            activeRoute.value = route
        }
    }

    fun clearRoute() {
        activeRoute.value = null
    }

    fun dismissBanner() {
        unlockedBanner.value = null
    }
}
