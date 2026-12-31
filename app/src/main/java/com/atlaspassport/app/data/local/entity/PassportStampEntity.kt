package com.atlaspassport.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.atlaspassport.app.domain.model.SpecialtyType
import com.atlaspassport.app.domain.model.StampBorderShape
import com.atlaspassport.app.domain.model.UnlockSource

@Entity(
    tableName = "passport_stamps",
    foreignKeys = [
        ForeignKey(
            entity = TravelPlaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["placeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["placeId"], unique = true)
    ]
)
data class PassportStampEntity(
    @PrimaryKey val id: String,
    val placeId: String,
    val placeName: String,
    val country: String,
    val specialtyLabel: String,
    val specialtyType: SpecialtyType,
    val emblemResName: String,
    val borderShape: StampBorderShape,
    val inkColorHex: String,
    val rotationDeg: Float,
    val arrivalDateText: String,
    val unlockedVia: UnlockSource,
    val unlockedAtEpochMs: Long,
    val stampBitmapPath: String? = null,
    val photoPath: String? = null
)
