package com.atlaspassport.app.ui.passport

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.atlaspassport.app.core.connectivity.NetworkMonitor
import com.atlaspassport.app.data.local.entity.PassportStampEntity
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.data.repository.PlaceRepository
import com.atlaspassport.app.data.repository.StampRepository
import com.atlaspassport.app.domain.model.UnlockSource
import com.atlaspassport.app.ui.stamp.StampBitmapExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PassportUiState(
    val collectedStamps: List<PassportStampEntity> = emptyList(),
    val unvisitedPlaces: List<TravelPlaceEntity> = emptyList(),
    val totalPlaces: Int = 0,
    val isOnline: Boolean = true,
    val selectedStamp: PassportStampEntity? = null,
    val feedbackMessage: String? = null
)

@HiltViewModel
class PassportViewModel @Inject constructor(
    private val stampRepository: StampRepository,
    private val placeRepository: PlaceRepository,
    private val stampBitmapExporter: StampBitmapExporter,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    private val selectedStampId = MutableStateFlow<String?>(null)
    private val feedbackMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<PassportUiState> = combine(
        stampRepository.observeAllStamps(),
        placeRepository.observeAllPlaces(),
        networkMonitor.isOnline,
        selectedStampId,
        feedbackMessage
    ) { stamps, places, online, selectedId, feedback ->
        val stampedPlaceIds = stamps.map { it.placeId }.toSet()
        PassportUiState(
            collectedStamps = stamps,
            unvisitedPlaces = places.filter { it.id !in stampedPlaceIds },
            totalPlaces = places.size,
            isOnline = online,
            selectedStamp = selectedId?.let { id -> stamps.find { it.id == id } },
            feedbackMessage = feedback
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PassportUiState())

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

    fun unlockManualStamp(place: TravelPlaceEntity) {
        viewModelScope.launch {
            val stamp = stampRepository.unlockStampForPlace(
                placeId = place.id,
                source = UnlockSource.MANUAL,
                bitmapPathProvider = { s -> stampBitmapExporter.exportAndSave(s) }
            )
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
