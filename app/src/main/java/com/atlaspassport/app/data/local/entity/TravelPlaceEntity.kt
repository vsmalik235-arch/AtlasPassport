package com.atlaspassport.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.domain.model.SpecialtyType

@Entity(
    tableName = "travel_places",
    indices = [
        Index(value = ["status"]),
        Index(value = ["syncPending"])
    ]
)
data class TravelPlaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val country: String,
    val region: String = "",
    val latitude: Double,
    val longitude: Double,
    val status: PlaceStatus = PlaceStatus.PLANNED,
    val notes: String = "",
    val guidelinesTitle: String = "",
    val guidelinesSummary: String = "",
    val wikivoyageUrl: String = "",
    val detectedSpecialty: String = "",
    val customSpecialty: String = "",
    val specialtyType: SpecialtyType = SpecialtyType.COMPASS,
    val visitedAtEpochMs: Long? = null,
    val offlineRegionId: Long? = null,
    val offlinePackStatus: OfflinePackStatus = OfflinePackStatus.NONE,
    val offlineProgress: Int = 0,
    val poiCount: Int = 0,
    val syncPending: Boolean = false,
    val lastSyncedAtEpochMs: Long? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
) {
    val effectiveSpecialty: String
        get() = customSpecialty.trim().ifEmpty {
            detectedSpecialty.trim().ifEmpty { specialtyType.displayName }
        }
}
