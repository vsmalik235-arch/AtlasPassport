package com.atlaspassport.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cached_routes",
    foreignKeys = [
        ForeignKey(
            entity = TravelPlaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["placeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["placeId"])
    ]
)
data class CachedRouteEntity(
    @PrimaryKey val id: String,
    val placeId: String,
    val originLat: Double,
    val originLon: Double,
    val destLat: Double,
    val destLon: Double,
    val profile: String,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val polylineJson: String,
    val isFallbackStraightLine: Boolean,
    val fetchedAtEpochMs: Long = System.currentTimeMillis()
)
