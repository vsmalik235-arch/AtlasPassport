package com.atlaspassport.app

import com.atlaspassport.app.data.remote.dto.OverpassCenterDto
import com.atlaspassport.app.data.remote.dto.OverpassElementDto
import com.atlaspassport.app.data.remote.dto.OverpassResponseDto
import com.atlaspassport.app.data.remote.parser.OverpassParser
import com.atlaspassport.app.domain.model.PoiCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OverpassParserTest {

    @Test
    fun parse_classifiesAllSixCategories_andHandlesWayCenterAndDedup() {
        val response = OverpassResponseDto(
            elements = listOf(
                OverpassElementDto("node", 1L, 35.01, 135.76, tags = mapOf("name" to "Tea Shop", "shop" to "tea")),
                OverpassElementDto("node", 2L, 35.02, 135.77, tags = mapOf("name" to "Ramen Bar", "amenity" to "restaurant", "cuisine" to "ramen")),
                OverpassElementDto("node", 3L, 35.03, 135.78, tags = mapOf("name" to "Grand Hotel", "tourism" to "hotel")),
                OverpassElementDto("way", 4L, center = OverpassCenterDto(35.04, 135.79), tags = mapOf("name" to "Alpine Hut", "tourism" to "alpine_hut")),
                OverpassElementDto("relation", 5L, center = OverpassCenterDto(35.05, 135.80), tags = mapOf("name" to "River Camp", "tourism" to "camp_site")),
                OverpassElementDto("way", 6L, center = OverpassCenterDto(35.06, 135.81), tags = mapOf("name" to "Old Castle", "historic" to "castle", "addr:city" to "Kyoto")),
                // Duplicate element ID should be skipped
                OverpassElementDto("node", 1L, 35.01, 135.76, tags = mapOf("name" to "Tea Shop", "shop" to "tea")),
                // Unnamed element should be skipped
                OverpassElementDto("node", 7L, 35.07, 135.82, tags = mapOf("shop" to "bakery")),
                // Missing coordinates should be skipped
                OverpassElementDto("way", 8L, tags = mapOf("name" to "No Coord", "tourism" to "hotel"))
            )
        )

        val parsed = OverpassParser.parse(response, placeId = "p1", fetchedAtEpochMs = 1000L)

        assertEquals(6, parsed.size)
        val categories = parsed.map { it.category }.toSet()
        assertEquals(PoiCategory.entries.toSet(), categories)

        val castle = parsed.first { it.category == PoiCategory.MONUMENT }
        assertEquals("Old Castle", castle.name)
        assertEquals("Kyoto", castle.address)
        assertEquals(35.06, castle.latitude, 0.0001)
    }

    @Test
    fun parse_respectsPerCategoryLimit() {
        val elements = (1..10).map { i ->
            OverpassElementDto("node", i.toLong(), 35.0 + i * 0.001, 135.0, tags = mapOf("name" to "Cafe $i", "amenity" to "cafe"))
        }
        val parsed = OverpassParser.parse(OverpassResponseDto(elements), placeId = "p2", maxPerCategory = 4)
        assertEquals(4, parsed.size)
        assertTrue(parsed.all { it.category == PoiCategory.RESTAURANT })
    }

    @Test
    fun parse_classifiesFarmhouseCraftOfficeAndNamedResults() {
        val response = OverpassResponseDto(
            elements = listOf(
                OverpassElementDto("way", 10L, center = OverpassCenterDto(16.7, 74.2), tags = mapOf("name" to "Patil Farmhouse", "building" to "farmhouse", "addr:village" to "Shiroli")),
                OverpassElementDto("node", 11L, 16.71, 74.21, tags = mapOf("name" to "Sahyadri Pottery", "craft" to "pottery")),
                OverpassElementDto("node", 12L, 16.72, 74.22, tags = mapOf("name" to "Green Agro Traders", "office" to "company"))
            )
        )

        val pois = OverpassParser.parse(response, placeId = "p3")
        assertEquals(3, pois.size)
        assertEquals(PoiCategory.LODGE, pois.first { it.name == "Patil Farmhouse" }.category)
        assertEquals(PoiCategory.SHOP, pois.first { it.name == "Sahyadri Pottery" }.category)
        assertEquals(PoiCategory.SHOP, pois.first { it.name == "Green Agro Traders" }.category)

        val named = OverpassParser.parseNamedResults(response)
        assertEquals(3, named.size)
        assertEquals("Local OSM", named[0].source)
        assertEquals("Farmhouse · Shiroli", named[0].region)
    }
}
