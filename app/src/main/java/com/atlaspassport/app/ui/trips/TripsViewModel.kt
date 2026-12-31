package com.atlaspassport.app.ui.trips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.atlaspassport.app.core.connectivity.NetworkMonitor
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.data.repository.PlaceRepository
import com.atlaspassport.app.data.repository.StampRepository
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.domain.model.PlaceSearchResult
import com.atlaspassport.app.domain.model.PlaceStatus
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

data class TripsUiState(
    val places: List<TravelPlaceEntity> = emptyList(),
    val isOnline: Boolean = true,
    val searchQuery: String = "",
    val searchResults: List<PlaceSearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val searchMessage: String? = null,
    val feedbackMessage: String? = null
)

@HiltViewModel
class TripsViewModel @Inject constructor(
    private val placeRepository: PlaceRepository,
    private val stampRepository: StampRepository,
    private val stampBitmapExporter: StampBitmapExporter,
    private val stampPhotoFetcher: StampPhotoFetcher,
    private val workScheduler: WorkScheduler,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val searchResults = MutableStateFlow<List<PlaceSearchResult>>(emptyList())
    private val isSearching = MutableStateFlow(false)
    private val searchMessage = MutableStateFlow<String?>(null)
    private val feedbackMessage = MutableStateFlow<String?>(null)

    private data class SearchSlice(
        val query: String,
        val results: List<PlaceSearchResult>,
        val searching: Boolean,
        val searchMsg: String?,
        val feedback: String?
    )

    private val searchSliceFlow = combine(
        searchQuery, searchResults, isSearching, searchMessage, feedbackMessage
    ) { q, r, s, sm, fb -> SearchSlice(q, r, s, sm, fb) }

    val uiState: StateFlow<TripsUiState> = combine(
        placeRepository.observeAllPlaces(),
        networkMonitor.isOnline,
        searchSliceFlow
    ) { places, online, slice ->
        TripsUiState(
            places = places,
            isOnline = online,
            searchQuery = slice.query,
            searchResults = slice.results,
            isSearching = slice.searching,
            searchMessage = slice.searchMsg,
            feedbackMessage = slice.feedback
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TripsUiState())

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun executeSearch() {
        val query = searchQuery.value.trim()
        if (query.isEmpty()) return
        viewModelScope.launch {
            isSearching.value = true
            searchMessage.value = null
            placeRepository.searchPlacesOnline(query)
                .onSuccess { results ->
                    searchResults.value = results
                    if (results.isEmpty()) {
                        searchMessage.value = "No matches found. You can add it manually below."
                    }
                }
                .onFailure { err ->
                    searchResults.value = emptyList()
                    searchMessage.value = err.message ?: "Search failed"
                }
            isSearching.value = false
        }
    }

    fun addFromSearch(result: PlaceSearchResult, markCurrentTravel: Boolean) {
        viewModelScope.launch {
            val status = if (markCurrentTravel) PlaceStatus.CURRENT_TRAVEL else PlaceStatus.PLANNED
            val created = placeRepository.addPlace(
                name = result.name,
                country = result.country,
                region = result.region,
                latitude = result.latitude,
                longitude = result.longitude,
                status = status
            )
            if (markCurrentTravel) {
                placeRepository.updateOfflinePackStatus(created.id, OfflinePackStatus.QUEUED, 5)
                workScheduler.enqueueAreaPackDownload(created.id)
                feedbackMessage.value = "Added ${created.name} — downloading 12 km offline pack"
            } else {
                workScheduler.enqueuePendingSync()
                feedbackMessage.value = "Added ${created.name} to your trips"
            }
            searchResults.value = emptyList()
            searchQuery.value = ""
        }
    }

    fun addManualPlace(
        name: String,
        country: String,
        latitude: Double,
        longitude: Double,
        notes: String,
        customSpecialty: String,
        markCurrentTravel: Boolean
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val status = if (markCurrentTravel) PlaceStatus.CURRENT_TRAVEL else PlaceStatus.PLANNED
            val created = placeRepository.addPlace(
                name = name,
                country = country,
                region = "",
                latitude = latitude,
                longitude = longitude,
                status = status,
                notes = notes,
                customSpecialty = customSpecialty
            )
            if (markCurrentTravel) {
                placeRepository.updateOfflinePackStatus(created.id, OfflinePackStatus.QUEUED, 5)
                workScheduler.enqueueAreaPackDownload(created.id)
                feedbackMessage.value = "Saved ${created.name} — offline pack queued"
            } else {
                workScheduler.enqueuePendingSync()
                feedbackMessage.value = if (created.syncPending) {
                    "Saved ${created.name} offline — queued for auto-sync"
                } else {
                    "Saved ${created.name} to your trips"
                }
            }
        }
    }

    fun setCurrentTravel(place: TravelPlaceEntity) {
        viewModelScope.launch {
            placeRepository.updateStatus(place.id, PlaceStatus.CURRENT_TRAVEL, place.visitedAtEpochMs)
            placeRepository.updateOfflinePackStatus(place.id, OfflinePackStatus.QUEUED, 5)
            workScheduler.enqueueAreaPackDownload(place.id)
            feedbackMessage.value = "Downloading offline pack for ${place.name}"
        }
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
                feedbackMessage.value = stamp?.let {
                    "Unlocked ${it.placeName} stamp (${it.specialtyLabel})"
                }
            }
        }
    }

    fun deletePlace(placeId: String) {
        viewModelScope.launch { placeRepository.deletePlace(placeId) }
    }

    fun clearFeedback() {
        feedbackMessage.value = null
    }
}
