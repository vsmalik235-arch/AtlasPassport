package com.atlaspassport.app.ui.passport

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.atlaspassport.app.core.connectivity.NetworkMonitor
import com.atlaspassport.app.data.local.entity.PassportStampEntity
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.data.repository.PlaceRepository
import com.atlaspassport.app.data.repository.StampRepository
import com.atlaspassport.app.domain.model.SpecialtyType
import com.atlaspassport.app.domain.model.UnlockSource
import com.atlaspassport.app.ui.stamp.StampBitmapExporter
import com.atlaspassport.app.ui.stamp.StampPhotoFetcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class PassportUiState(
    val collectedStamps: List<PassportStampEntity> = emptyList(),
    val unvisitedPlaces: List<TravelPlaceEntity> = emptyList(),
    val totalPlaces: Int = 0,
    val isOnline: Boolean = true,
    val isFetchingPhoto: Boolean = false,
    val selectedStamp: PassportStampEntity? = null,
    val feedbackMessage: String? = null
)

@HiltViewModel
class PassportViewModel @Inject constructor(
    private val stampRepository: StampRepository,
    private val placeRepository: PlaceRepository,
    private val stampBitmapExporter: StampBitmapExporter,
    private val stampPhotoFetcher: StampPhotoFetcher,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    private val selectedStampId = MutableStateFlow<String?>(null)
    private val isFetchingPhoto = MutableStateFlow(false)
    private val feedbackMessage = MutableStateFlow<String?>(null)

    private val metaFlow = combine(selectedStampId, isFetchingPhoto, feedbackMessage) { id, busy, msg ->
        Triple(id, busy, msg)
    }

    val uiState: StateFlow<PassportUiState> = combine(
        stampRepository.observeAllStamps(),
        placeRepository.observeAllPlaces(),
        networkMonitor.isOnline,
        metaFlow
    ) { stamps, places, online, (selectedId, busy, feedback) ->
        val stampedPlaceIds = stamps.map { it.placeId }.toSet()
        PassportUiState(
            collectedStamps = stamps,
            unvisitedPlaces = places.filter { it.id !in stampedPlaceIds },
            totalPlaces = places.size,
            isOnline = online,
            isFetchingPhoto = busy,
            selectedStamp = selectedId?.let { id -> stamps.find { it.id == id } },
            feedbackMessage = feedback
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PassportUiState())

    init {
        autoUpgradeLegacyStamps()
    }

    /**
     * Upgrades any older stamps (e.g., generic "Explorer" / Compass stamps or missing landmark photos)
     * automatically in the background so users immediately see unique, vivid stamps without re-adding trips.
     */
    private fun autoUpgradeLegacyStamps() {
        viewModelScope.launch {
            val stamps = stampRepository.observeAllStamps().firstOrNull().orEmpty()
            for (stamp in stamps) {
                val hasValidPhoto = !stamp.photoPath.isNullOrBlank() && File(stamp.photoPath).exists()
                val looksGeneric = stamp.specialtyType == SpecialtyType.COMPASS ||
                    stamp.specialtyLabel.endsWith("Explorer")
                if (hasValidPhoto && !looksGeneric) continue

                val place = placeRepository.getPlace(stamp.placeId) ?: continue
                val photoMatch = if (!hasValidPhoto) {
                    stampPhotoFetcher.findOrFetchPhoto(place, preferUserPhoto = true)
                } else {
                    null
                }
                val photoPath = photoMatch?.localPhotoPath ?: stamp.photoPath
                if (looksGeneric || photoPath != stamp.photoPath) {
                    stampRepository.regenerateStampForPlace(
                        placeId = place.id,
                        photoPath = photoPath,
                        bitmapPathProvider = { s -> stampBitmapExporter.exportAndSave(s) }
                    )
                }
            }
        }
    }

    fun selectStamp(stampId: String?) {
        selectedStampId.value = stampId
    }

    fun updateStampSpecialty(placeId: String, newSpecialty: String) {
        viewModelScope.launch {
            placeRepository.updateCustomSpecialty(placeId, newSpecialty)
            val updated = stampRepository.regenerateStampForPlace(
                placeId = placeId,
                bitmapPathProvider = { stamp -> stampBitmapExporter.exportAndSave(stamp) }
            )
            if (updated != null) {
                selectedStampId.value = updated.id
                feedbackMessage.value = "Updated stamp to \"${updated.specialtyLabel}\""
            }
        }
    }

    fun fetchLandmarkPhoto(placeId: String) {
        viewModelScope.launch {
            val place = placeRepository.getPlace(placeId) ?: return@launch
            isFetchingPhoto.value = true
            val match = stampPhotoFetcher.findOrFetchPhoto(
                place = place,
                preferUserPhoto = false,
                forceRefreshOnline = true
            )
            val updated = stampRepository.regenerateStampForPlace(
                placeId = placeId,
                photoPath = match.localPhotoPath,
                bitmapPathProvider = { s -> stampBitmapExporter.exportAndSave(s) }
            )
            isFetchingPhoto.value = false
            if (updated != null) selectedStampId.value = updated.id
            feedbackMessage.value = if (match.localPhotoPath != null) {
                "Added real landmark photo for ${place.name}!"
            } else {
                "No online photo found — keeping custom vector emblem"
            }
        }
    }

    fun setCustomStampPhoto(placeId: String, uri: Uri) {
        viewModelScope.launch {
            isFetchingPhoto.value = true
            val savedPath = stampPhotoFetcher.importCustomStampPhoto(placeId, uri)
            if (savedPath != null) {
                val updated = stampRepository.regenerateStampForPlace(
                    placeId = placeId,
                    photoPath = savedPath,
                    bitmapPathProvider = { s -> stampBitmapExporter.exportAndSave(s) }
                )
                if (updated != null) selectedStampId.value = updated.id
                feedbackMessage.value = "Applied your photo to the stamp!"
            } else {
                feedbackMessage.value = "Could not validate image file"
            }
            isFetchingPhoto.value = false
        }
    }

    fun unlockManualStamp(place: TravelPlaceEntity) {
        viewModelScope.launch {
            isFetchingPhoto.value = true
            val match = stampPhotoFetcher.findOrFetchPhoto(place, preferUserPhoto = true)
            val stamp = stampRepository.unlockStampForPlace(
                placeId = place.id,
                source = UnlockSource.MANUAL,
                photoPath = match.localPhotoPath,
                bitmapPathProvider = { s -> stampBitmapExporter.exportAndSave(s) }
            )
            isFetchingPhoto.value = false
            if (stamp != null) {
                selectedStampId.value = stamp.id
                feedbackMessage.value = "Stamped ${stamp.placeName}!"
            }
        }
    }

    fun clearFeedback() {
        feedbackMessage.value = null
    }
}
