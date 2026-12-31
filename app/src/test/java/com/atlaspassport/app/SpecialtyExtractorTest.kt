package com.atlaspassport.app

import com.atlaspassport.app.domain.model.SpecialtyType
import com.atlaspassport.app.domain.stamp.SpecialtyExtractor
import org.junit.Assert.assertEquals
import org.junit.Test

class SpecialtyExtractorTest {

    @Test
    fun extract_identifiesTeaAndMatcha() {
        val kyotoResult = SpecialtyExtractor.extract(
            placeName = "Kyoto",
            summaryText = "Historic tea houses serving ceremonial matcha tea.",
            poiCuisines = listOf("matcha;japanese")
        )
        assertEquals(SpecialtyType.TEA_COFFEE, kyotoResult.type)
        assertEquals("Matcha & Shrines", kyotoResult.label)

        val teaTownResult = SpecialtyExtractor.extract(
            placeName = "Nishio",
            summaryText = "Historic tea houses serving ceremonial matcha tea.",
            poiCuisines = listOf("matcha;japanese")
        )
        assertEquals(SpecialtyType.TEA_COFFEE, teaTownResult.type)
        assertEquals("Matcha & Tea Ritual", teaTownResult.label)
    }

    @Test
    fun extract_identifiesAlpineMountain() {
        val result = SpecialtyExtractor.extract(
            placeName = "Zermatt",
            summaryText = "Alpine resort below the Matterhorn glacier with scenic hiking."
        )
        assertEquals(SpecialtyType.MOUNTAIN, result.type)
    }

    @Test
    fun extract_identifiesHistoricArchitecture() {
        val result = SpecialtyExtractor.extract(
            placeName = "Jaipur",
            summaryText = "Famous for its royal fort, palace, and historic architecture."
        )
        assertEquals(SpecialtyType.ARCHITECTURE, result.type)
    }

    @Test
    fun extract_respectsCustomOverride() {
        val result = SpecialtyExtractor.extract(
            placeName = "Lisbon",
            summaryText = "Coastal hills and historic trams",
            customOverride = "Seafood & Tiles"
        )
        assertEquals(SpecialtyType.COASTAL, result.type)
        assertEquals("Seafood & Tiles", result.label)
    }

    @Test
    fun extract_identifiesMahalaxmiTemple() {
        val result = SpecialtyExtractor.extract(
            placeName = "Mahalaxmi Temple",
            summaryText = "",
            region = "Kolhapur",
            country = "India"
        )
        assertEquals(SpecialtyType.TEMPLE, result.type)
        assertEquals("Ambabai Sacred Temple", result.label)
    }

    @Test
    fun extract_identifiesManaliMountainValley() {
        val result = SpecialtyExtractor.extract(
            placeName = "Manali",
            summaryText = "",
            region = "Himachal Pradesh",
            country = "India"
        )
        assertEquals(SpecialtyType.MOUNTAIN, result.type)
        assertEquals("Himalayan Snow Valley", result.label)
    }

    @Test
    fun extract_identifiesSingaporeSkyline() {
        val result = SpecialtyExtractor.extract(
            placeName = "Singapore",
            summaryText = "",
            country = "Singapore"
        )
        assertEquals(SpecialtyType.CITY_SKYLINE, result.type)
        assertEquals("Garden City Skyline", result.label)
    }

    @Test
    fun extract_fallsBackToContextualNonExplorerLabel() {
        val result = SpecialtyExtractor.extract(
            placeName = "Nowhere",
            summaryText = "A quiet town with pleasant avenues.",
            region = "Oaxaca",
            country = "Mexico"
        )
        assertEquals(SpecialtyType.COMPASS, result.type)
        assertEquals("Oaxaca Arrival", result.label)
    }
}
