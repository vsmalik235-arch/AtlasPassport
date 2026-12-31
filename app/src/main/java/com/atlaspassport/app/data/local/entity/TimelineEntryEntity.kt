package com.atlaspassport.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "timeline_entries",
    foreignKeys = [
        ForeignKey(
            entity = TravelPlaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["placeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["placeId"]),
        Index(value = ["capturedAtEpochMs"])
    ]
)
data class TimelineEntryEntity(
    @PrimaryKey val id: String,
    val placeId: String,
    val tripLabel: String,
    val caption: String,
    val photoPathsJson: String = "[]",
    val capturedAtEpochMs: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isVisitEvent: Boolean = false,
    val stampId: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)
