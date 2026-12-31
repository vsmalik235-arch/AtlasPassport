package com.atlaspassport.app.ui.detail

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.atlaspassport.app.core.connectivity.NetworkMonitor
import com.atlaspassport.app.core.storage.PhotoStorageManager
import com.atlaspassport.app.data.local.entity.CachedRouteEntity
import com.atlaspassport.app.data.local.entity.LocalPoiEntity
import com.atlaspassport.app.data.local.entity.PassportStampEntity
import com.atlaspassport.app.data.local.entity.TimelineEntryEntity
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.data.repository.PlaceRepository
import com.atlaspassport.app.data.repository.PoiRepository
import com.atlaspassport.app.data.repository.RouteRepository
import com.atlaspassport.app.data.repository.StampRepository
import com.atlaspassport.app.data.repository.TimelineRepository
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.domain.model.PoiCategory
import com.atlaspassport.app.domain.model.UnlockSource
import com.atlaspassport.app.ui.stamp.StampBitmapExporter
import com.atlaspassport.app.ui.stamp.StampPhotoFetcher
import com.atlaspassport.app.workers.WorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlaceDetailUiState(
    val place: TravelPlaceEntity? = null,
    val pois: List<LocalPoiEntity> = emptyList(),
    val entries: List<TimelineEntryEntity> = emptyList(),
    val stamp: PassportStampEntity? = null,
    val route: CachedRouteEntity? = null,
    val isOnline: Boolean = true,
    val selectedCategoryFilter: PoiCategory? = null,
    val feedbackMessage: String? = null
) {
    val filteredPois: List<LocalPoiEntity>
        get() = selectedCategoryFilter?.let { cat -> pois.filter { it.category == cat } } ?: pois
}

@HiltViewModel
class PlaceDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val placeRepository: PlaceRepository,
    private val poiRepository: PoiRepository,
    private val timelineRepository: TimelineRepository,
    private val stampRepository: StampRepository,
    private val routeRepository: RouteRepository,
    private val photoStorageManager: PhotoStorageManager,
    private val stampBitmapExporter: StampBitmapExporter,
    private val stampPhotoFetcher: StampPhotoFetcher,
    private val workScheduler: WorkScheduler,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    val placeId: String = checkNotNull(savedStateHandle["placeId"])
    private val selectedCategory = MutableStateFlow<PoiCategory?>(null)
    private val feedbackMessage = MutableStateFlow<String?>(null)

    private val extraFlow = combine(
        routeRepository.observeLatestRoute(placeId),
        networkMonitor.isOnline,
        selectedCategory,
        feedbackMessage
    ) { route, online, cat, msg -> ExtraSlice(route, online, cat, msg) }

    private data class ExtraSlice(
        val route: CachedRouteEntity?,
        val online: Boolean,
        val cat: PoiCategory?,
        val msg: String?
    )

    val uiState: StateFlow<PlaceDetailUiState> = combine(
        placeRepository.observePlace(placeId),
        poiRepository.observePoisForPlace(placeId),
        timelineRepository.observeEntriesForPlace(placeId),
        stampRepository.observeStampForPlace(placeId),
        extraFlow
    ) { place, pois, entries, stamp, extra ->
        PlaceDetailUiState(
            place = place,
            pois = pois,
            entries = entries,
            stamp = stamp,
            route = extra.route,
            isOnline = extra.online,
            selectedCategoryFilter = extra.cat,
            feedbackMessage = extra.msg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlaceDetailUiState())

    fun selectCategory(category: PoiCategory?) {
        selectedCategory.value = if (selectedCategory.value == category) null else category
    }

    fun toggleVisited() {
        val current = uiState.value.place ?: return
        viewModelScope.launch {
            if (current.status == PlaceStatus.VISITED) {
                placeRepository.updateStatus(placeId, PlaceStatus.PLANNED, null)
                feedbackMessage.value = "Marked ${current.name} as Planned"
            } else {
                val photoMatch = stampPhotoFetcher.findOrFetchPhoto(current, preferUserPhoto = true)
                val stamp = stampRepository.unlockStampForPlace(
                    placeId = placeId,
                    source = UnlockSource.MANUAL,
                    photoPath = photoMatch.localPhotoPath,
                    bitmapPathProvider = { s -> stampBitmapExporter.exportAndSave(s) }
                )
                feedbackMessage.value = stamp?.let {
                    "Visited! Unlocked ${it.specialtyLabel} passport stamp"
                }
            }
        }
    }

    fun downloadOfflinePack() {
        val current = uiState.value.place ?: return
        viewModelScope.launch {
            placeRepository.updateStatus(placeId, PlaceStatus.CURRENT_TRAVEL, current.visitedAtEpochMs)
            placeRepository.updateOfflinePackStatus(placeId, OfflinePackStatus.QUEUED, 5)
            workScheduler.enqueueAreaPackDownload(placeId)
            feedbackMessage.value = "Downloading 12 km offline pack for ${current.name}"
        }
    }

    fun refreshGuideAndPois() {
        viewModelScope.launch {
            val guideRes = placeRepository.syncGuidelines(placeId)
            val poiRes = poiRepository.fetchAndCachePois(placeId)
            feedbackMessage.value = when {
                guideRes.isSuccess && poiRes.isSuccess -> "Synced guide + ${poiRes.getOrDefault(0)} POIs"
                guideRes.isSuccess -> "Synced guide (POIs offline/cached)"
                poiRes.isSuccess -> "Synced ${poiRes.getOrDefault(0)} POIs"
                else -> "Offline — showing cached data"
            }
        }
    }

    fun computeRouteFrom(originLat: Double, originLon: Double) {
        val place = uiState.value.place ?: return
        viewModelScope.launch {
            val route = routeRepository.fetchOrFallbackRoute(
                placeId = placeId,
                originLat = originLat,
                originLon = originLon,
                destLat = place.latitude,
                destLon = place.longitude
            )
            feedbackMessage.value = if (route.isFallbackStraightLine) {
                "Offline straight-line estimate calculated"
            } else {
                "OSRM route cached for offline use"
            }
        }
    }

    fun updateSpecialty(newSpecialty: String) {
        viewModelScope.launch {
            placeRepository.updateCustomSpecialty(placeId, newSpecialty)
            if (uiState.value.stamp != null) {
                stampRepository.regenerateStampForPlace(
                    placeId = placeId,
                    bitmapPathProvider = { s -> stampBitmapExporter.exportAndSave(s) }
                )
            }
            feedbackMessage.value = "Updated specialty keyword"
        }
    }

    fun attachMemory(caption: String, photoUris: List<Uri>) {
        val place = uiState.value.place ?: return
        viewModelScope.launch {
            val savedPaths = mutableListOf<String>()
            var exifDate: Long? = null
            var exifLat: Double? = null
            var exifLon: Double? = null
            for (uri in photoUris) {
                val res = photoStorageManager.importAndCompressPhoto(uri)
                if (res != null) {
                    savedPaths.add(res.absolutePath)
                    if (exifDate == null) exifDate = res.exif.capturedAtEpochMs
                    if (exifLat == null) exifLat = res.exif.latitude
                    if (exifLon == null) exifLon = res.exif.longitude
                }
            }
            timelineRepository.addEntry(
                placeId = placeId,
                tripLabel = place.country.ifBlank { place.name },
                caption = caption.ifBlank { "Memory from ${place.name}" },
                photoPaths = savedPaths,
                capturedAtEpochMs = exifDate ?: System.currentTimeMillis(),
                latitude = exifLat ?: place.latitude,
                longitude = exifLon ?: place.longitude
            )
            feedbackMessage.value = "Added memory with ${savedPaths.size} photo(s)"
        }
    }

    fun decodePhotoPaths(json: String): List<String> = timelineRepository.decodePhotoPaths(json)

    fun clearFeedback() {
        feedbackMessage.value = null
    }
}
