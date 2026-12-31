package com.atlaspassport.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.atlaspassport.app.domain.model.PoiCategory

@Entity(
    tableName = "local_pois",
    foreignKeys = [
        ForeignKey(
            entity = TravelPlaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["placeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["placeId", "category"])
    ]
)
data class LocalPoiEntity(
    @PrimaryKey val id: String,
    val placeId: String,
    val category: PoiCategory,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val address: String = "",
    val phone: String = "",
    val website: String = "",
    val openingHours: String = "",
    val cuisine: String = "",
    val rawTagsJson: String = "{}",
    val fetchedAtEpochMs: Long = System.currentTimeMillis()
)
