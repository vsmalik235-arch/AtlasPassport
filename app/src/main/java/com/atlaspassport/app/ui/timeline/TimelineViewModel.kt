package com.atlaspassport.app.ui.timeline

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.atlaspassport.app.core.connectivity.NetworkMonitor
import com.atlaspassport.app.core.storage.PhotoStorageManager
import com.atlaspassport.app.data.local.entity.PassportStampEntity
import com.atlaspassport.app.data.local.entity.TimelineEntryEntity
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.data.repository.PlaceRepository
import com.atlaspassport.app.data.repository.StampRepository
import com.atlaspassport.app.data.repository.TimelineRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TimelineEntryUiModel(
    val entry: TimelineEntryEntity,
    val place: TravelPlaceEntity?,
    val photoPaths: List<String>,
    val stamp: PassportStampEntity?
)

data class TimelineUiState(
    val entries: List<TimelineEntryUiModel> = emptyList(),
    val places: List<TravelPlaceEntity> = emptyList(),
    val isOnline: Boolean = true,
    val isSaving: Boolean = false,
    val feedbackMessage: String? = null
)

@HiltViewModel
class TimelineViewModel @Inject constructor(
    private val timelineRepository: TimelineRepository,
    placeRepository: PlaceRepository,
    stampRepository: StampRepository,
    private val photoStorageManager: PhotoStorageManager,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    private val isSaving = MutableStateFlow(false)
    private val feedbackMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TimelineUiState> = combine(
        timelineRepository.observeAllEntries(),
        placeRepository.observeAllPlaces(),
        stampRepository.observeAllStamps(),
        networkMonitor.isOnline,
        combine(isSaving, feedbackMessage) { s, m -> s to m }
    ) { entries, places, stamps, online, status ->
        val placeMap = places.associateBy { it.id }
        val stampById = stamps.associateBy { it.id }
        val stampByPlace = stamps.associateBy { it.placeId }
        val models = entries.map { entry ->
            TimelineEntryUiModel(
                entry = entry,
                place = placeMap[entry.placeId],
                photoPaths = timelineRepository.decodePhotoPaths(entry.photoPathsJson),
                stamp = entry.stampId?.let { stampById[it] } ?: if (entry.isVisitEvent) stampByPlace[entry.placeId] else null
            )
        }
        TimelineUiState(
            entries = models,
            places = places,
            isOnline = online,
            isSaving = status.first,
            feedbackMessage = status.second
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimelineUiState())

    fun saveMemory(
        placeId: String,
        tripLabel: String,
        caption: String,
        photoUris: List<Uri>
    ) {
        if (caption.isBlank() && photoUris.isEmpty()) return
        viewModelScope.launch {
            isSaving.value = true
            val savedPaths = mutableListOf<String>()
            var exifDate: Long? = null
            var exifLat: Double? = null
            var exifLon: Double? = null

            for (uri in photoUris) {
                val saved = photoStorageManager.importAndCompressPhoto(uri)
                if (saved != null) {
                    savedPaths.add(saved.absolutePath)
                    if (exifDate == null) exifDate = saved.exif.capturedAtEpochMs
                    if (exifLat == null) exifLat = saved.exif.latitude
                    if (exifLon == null) exifLon = saved.exif.longitude
                }
            }

            timelineRepository.addEntry(
                placeId = placeId,
                tripLabel = tripLabel,
                caption = caption.ifBlank { "Captured ${savedPaths.size} travel photo(s)" },
                photoPaths = savedPaths,
                capturedAtEpochMs = exifDate ?: System.currentTimeMillis(),
                latitude = exifLat,
                longitude = exifLon
            )
            isSaving.value = false
            feedbackMessage.value = if (savedPaths.isNotEmpty()) {
                "Saved memory with ${savedPaths.size} offline photo(s)"
            } else {
                "Saved journal memory"
            }
        }
    }

    fun deleteEntry(entryId: String) {
        viewModelScope.launch {
            timelineRepository.deleteEntry(entryId)
        }
    }

    fun clearFeedback() {
        feedbackMessage.value = null
    }
}
