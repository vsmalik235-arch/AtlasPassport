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
    private val inkPalette = mapOf(
        SpecialtyType.CULINARY to listOf("#A63232", "#B54524", "#8D2B38"),
        SpecialtyType.MOUNTAIN to listOf("#2A5C45", "#1E4D5C", "#365B43"),
        SpecialtyType.ARCHITECTURE to listOf("#4A2E7A", "#2C3566", "#5E3263"),
        SpecialtyType.COASTAL to listOf("#165B83", "#106B73", "#1D4E78"),
        SpecialtyType.TEA_COFFEE to listOf("#6B4423", "#4F5D34", "#7C3F2C"),
        SpecialtyType.ARTISAN to listOf("#A35C1E", "#9C4327", "#7D4E24"),
        SpecialtyType.WILDLIFE to listOf("#1F6F54", "#336B2E", "#245C50"),
        SpecialtyType.COMPASS to listOf("#1B2A41", "#7B3A2A", "#2B4C59")
    )

    private val shapes = StampBorderShape.entries

    fun createStampForPlace(
        place: TravelPlaceEntity,
        unlockedVia: UnlockSource,
        unlockedAtEpochMs: Long = System.currentTimeMillis(),
        existingStampId: String? = null
    ): PassportStampEntity {
        val seed = abs(place.id.hashCode() * 31 + place.name.hashCode())
        val effectiveLabel = place.effectiveSpecialty
        val specialtyType = if (place.customSpecialty.isNotBlank()) {
            SpecialtyExtractor.extract(
                placeName = place.name,
                summaryText = "",
                customOverride = place.customSpecialty
            ).type.let { if (it == SpecialtyType.COMPASS && place.specialtyType != SpecialtyType.COMPASS) place.specialtyType else it }
        } else {
            place.specialtyType
        }

        val inks = inkPalette[specialtyType] ?: inkPalette.getValue(SpecialtyType.COMPASS)
        val inkColorHex = inks[seed % inks.size]
        val borderShape = shapes[(seed / 3) % shapes.size]
        val rotationDeg = (((seed % 15) - 7) * 0.9f)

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
            stampBitmapPath = null
        )
    }
}
