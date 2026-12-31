package com.atlaspassport.app.domain.stamp

import com.atlaspassport.app.core.common.DateFormatters
import com.atlaspassport.app.data.local.entity.PassportStampEntity
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.domain.model.SpecialtyType
import com.atlaspassport.app.domain.model.StampBorderShape
import com.atlaspassport.app.domain.model.UnlockSource
import java.util.UUID
import kotlin.math.abs

object StampDesignFactory {
    // High-contrast, rich jewel-toned rubber-stamp inks designed for warm ivory passport paper
    private val inkPalette = mapOf(
        SpecialtyType.TEMPLE to listOf("#B83B1D", "#C2410C", "#9F1239"),
        SpecialtyType.CITY_SKYLINE to listOf("#0F4C81", "#1D4ED8", "#0E7490"),
        SpecialtyType.CULINARY to listOf("#A62424", "#B91C1C", "#9A3412"),
        SpecialtyType.MOUNTAIN to listOf("#14532D", "#0F5E63", "#166534"),
        SpecialtyType.ARCHITECTURE to listOf("#5B21B6", "#3730A3", "#6D28D9"),
        SpecialtyType.COASTAL to listOf("#0E5A8A", "#0284C7", "#0F766E"),
        SpecialtyType.TEA_COFFEE to listOf("#7C3F1C", "#3F6212", "#854D0E"),
        SpecialtyType.ARTISAN to listOf("#B45309", "#9A3412", "#A16207"),
        SpecialtyType.WILDLIFE to listOf("#166534", "#15803D", "#115E59"),
        SpecialtyType.COMPASS to listOf("#1E3A5F", "#881337", "#0F5162")
    )

    private val shapes = StampBorderShape.entries

    fun createStampForPlace(
        place: TravelPlaceEntity,
        unlockedVia: UnlockSource,
        unlockedAtEpochMs: Long = System.currentTimeMillis(),
        existingStampId: String? = null,
        photoPath: String? = null
    ): PassportStampEntity {
        val seed = abs(place.id.hashCode() * 31 + place.name.hashCode())
        val isStaleGeneric = place.customSpecialty.isBlank() && (
            place.specialtyType == SpecialtyType.COMPASS ||
                place.detectedSpecialty.endsWith("Explorer")
            )

        val resolved = SpecialtyExtractor.extract(
            placeName = place.name,
            summaryText = place.guidelinesSummary.ifBlank { place.notes },
            customOverride = place.customSpecialty,
            region = place.region,
            country = place.country
        )

        val specialtyType = when {
            place.customSpecialty.isNotBlank() ->
                if (resolved.type == SpecialtyType.COMPASS && place.specialtyType != SpecialtyType.COMPASS) {
                    place.specialtyType
                } else {
                    resolved.type
                }
            isStaleGeneric -> resolved.type
            else -> place.specialtyType
        }

        val effectiveLabel = when {
            place.customSpecialty.isNotBlank() -> place.customSpecialty.trim()
            isStaleGeneric -> resolved.label
            else -> place.effectiveSpecialty
        }

        val inks = inkPalette[specialtyType] ?: inkPalette.getValue(SpecialtyType.COMPASS)
        val inkColorHex = inks[seed % inks.size]
        val borderShape = shapes[(seed / 3) % shapes.size]
        val rotationDeg = (((seed % 11) - 5) * 0.8f)

        return PassportStampEntity(
            id = existingStampId ?: "stamp-${UUID.randomUUID()}",
            placeId = place.id,
            placeName = place.name,
            country = place.country.ifBlank { "World" },
            specialtyLabel = effectiveLabel,
            specialtyType = specialtyType,
            emblemResName = specialtyType.emblemResName,
            borderShape = borderShape,
            inkColorHex = inkColorHex,
            rotationDeg = rotationDeg,
            arrivalDateText = DateFormatters.formatStampDate(unlockedAtEpochMs),
            unlockedVia = unlockedVia,
            unlockedAtEpochMs = unlockedAtEpochMs,
            stampBitmapPath = null,
            photoPath = photoPath
        )
    }
}
