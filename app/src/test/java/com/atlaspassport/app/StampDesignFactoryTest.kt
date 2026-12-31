package com.atlaspassport.app

import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.domain.model.SpecialtyType
import com.atlaspassport.app.domain.model.UnlockSource
import com.atlaspassport.app.domain.stamp.StampDesignFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StampDesignFactoryTest {

    @Test
    fun createStampForPlace_isDeterministicForSamePlace() {
        val place = TravelPlaceEntity(
            id = "place-kyoto",
            name = "Kyoto",
            country = "Japan",
            latitude = 35.0116,
            longitude = 135.7681,
            detectedSpecialty = "Matcha & Tea Ritual",
            specialtyType = SpecialtyType.TEA_COFFEE
        )

        val first = StampDesignFactory.createStampForPlace(place, UnlockSource.MANUAL, 1_700_000_000_000L, existingStampId = "s1")
        val second = StampDesignFactory.createStampForPlace(place, UnlockSource.MANUAL, 1_700_000_000_000L, existingStampId = "s1")

        assertEquals(first.borderShape, second.borderShape)
        assertEquals(first.inkColorHex, second.inkColorHex)
        assertEquals(first.rotationDeg, second.rotationDeg, 0.001f)
        assertEquals("ic_stamp_tea_coffee", first.emblemResName)
        assertTrue(first.inkColorHex.startsWith("#"))
    }

    @Test
    fun createStampForPlace_usesCustomSpecialtyOverride() {
        val place = TravelPlaceEntity(
            id = "place-zermatt",
            name = "Zermatt",
            country = "Switzerland",
            latitude = 46.0207,
            longitude = 7.7491,
            detectedSpecialty = "Mountain Heritage",
            customSpecialty = "Swiss Cheese Fondue",
            specialtyType = SpecialtyType.MOUNTAIN
        )

        val stamp = StampDesignFactory.createStampForPlace(place, UnlockSource.GEOFENCE, 1_700_000_000_000L)
        assertEquals("Swiss Cheese Fondue", stamp.specialtyLabel)
        assertEquals(SpecialtyType.CULINARY, stamp.specialtyType)
        assertEquals("ic_stamp_culinary", stamp.emblemResName)
    }

    @Test
    fun createStampForPlace_upgradesStaleExplorerStampAndPreservesPhoto() {
        val legacyPlace = TravelPlaceEntity(
            id = "place-mahalaxmi",
            name = "Mahalaxmi Temple",
            region = "Kolhapur",
            country = "India",
            latitude = 16.6948,
            longitude = 74.2229,
            detectedSpecialty = "Mahalaxmi Temple Explorer",
            specialtyType = SpecialtyType.COMPASS
        )

        val stamp = StampDesignFactory.createStampForPlace(
            place = legacyPlace,
            unlockedVia = UnlockSource.MANUAL,
            unlockedAtEpochMs = 1_700_000_000_000L,
            existingStampId = "stamp-legacy",
            photoPath = "/files/stamp_photos/mahalaxmi.jpg"
        )

        assertEquals("stamp-legacy", stamp.id)
        assertEquals(SpecialtyType.TEMPLE, stamp.specialtyType)
        assertEquals("Ambabai Sacred Temple", stamp.specialtyLabel)
        assertEquals("ic_stamp_temple", stamp.emblemResName)
        assertEquals("/files/stamp_photos/mahalaxmi.jpg", stamp.photoPath)
    }
}
