package com.atlaspassport.app

import com.atlaspassport.app.domain.model.SpecialtyType
import com.atlaspassport.app.domain.stamp.SpecialtyExtractor
import org.junit.Assert.assertEquals
import org.junit.Test

class SpecialtyExtractorTest {

    @Test
    fun extract_identifiesTeaAndMatcha() {
        val result = SpecialtyExtractor.extract(
            placeName = "Kyoto",
            summaryText = "Historic tea houses serving ceremonial matcha tea.",
            poiCuisines = listOf("matcha;japanese")
        )
        assertEquals(SpecialtyType.TEA_COFFEE, result.type)
        assertEquals("Matcha & Tea Ritual", result.label)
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
    fun extract_fallsBackToCompass() {
        val result = SpecialtyExtractor.extract(
            placeName = "Nowhere",
            summaryText = "A quiet town with pleasant avenues."
        )
        assertEquals(SpecialtyType.COMPASS, result.type)
    }
}
