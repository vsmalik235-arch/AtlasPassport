package com.atlaspassport.app.data.remote.parser

import com.atlaspassport.app.data.local.entity.LocalPoiEntity
import com.atlaspassport.app.data.remote.dto.OverpassElementDto
import com.atlaspassport.app.data.remote.dto.OverpassResponseDto
import com.atlaspassport.app.domain.model.PoiCategory
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object OverpassParser {
    private val json = Json { encodeDefaults = false }
    private val restaurantAmenities = setOf("restaurant", "cafe", "fast_food")
    private val lodgeTourism = setOf("chalet", "guest_house", "hostel", "alpine_hut")
    private val campTourism = setOf("camp_site", "caravan_site")
    private val monumentHistoric = setOf("monument", "memorial", "castle", "ruins", "archaeological_site")

    fun parse(
        response: OverpassResponseDto,
        placeId: String,
        fetchedAtEpochMs: Long = System.currentTimeMillis(),
        maxPerCategory: Int = 35
    ): List<LocalPoiEntity> {
        val seenIds = mutableSetOf<String>()
        val categoryCounts = mutableMapOf<PoiCategory, Int>()
        val results = mutableListOf<LocalPoiEntity>()

        for (element in response.elements) {
            val category = classifyCategory(element.tags) ?: continue
            val count = categoryCounts.getOrDefault(category, 0)
            if (count >= maxPerCategory) continue

            val name = element.tags["name"]?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            val lat = element.lat ?: element.center?.lat ?: continue
            val lon = element.lon ?: element.center?.lon ?: continue
            val id = "${placeId}_${element.type}_${element.id}"
            if (!seenIds.add(id)) continue

            categoryCounts[category] = count + 1
            results.add(
                LocalPoiEntity(
                    id = id,
                    placeId = placeId,
                    category = category,
                    name = name,
                    latitude = lat,
                    longitude = lon,
                    address = buildAddress(element.tags),
                    phone = element.tags["phone"] ?: element.tags["contact:phone"].orEmpty(),
                    website = element.tags["website"] ?: element.tags["contact:website"].orEmpty(),
                    openingHours = element.tags["opening_hours"].orEmpty(),
                    cuisine = element.tags["cuisine"].orEmpty(),
                    rawTagsJson = runCatching { json.encodeToString(element.tags) }.getOrDefault("{}"),
                    fetchedAtEpochMs = fetchedAtEpochMs
                )
            )
        }
        return results
    }

    fun classifyCategory(tags: Map<String, String>): PoiCategory? {
        val tourism = tags["tourism"]?.lowercase()
        val historic = tags["historic"]?.lowercase()
        val amenity = tags["amenity"]?.lowercase()
        val shop = tags["shop"]?.lowercase()

        return when {
            historic in monumentHistoric || tourism == "attraction" -> PoiCategory.MONUMENT
            tourism == "hotel" -> PoiCategory.HOTEL
            tourism in lodgeTourism -> PoiCategory.LODGE
            tourism in campTourism -> PoiCategory.CAMP
            amenity in restaurantAmenities -> PoiCategory.RESTAURANT
            !shop.isNullOrBlank() -> PoiCategory.SHOP
            else -> null
        }
    }

    private fun buildAddress(tags: Map<String, String>): String {
        val street = listOfNotNull(
            tags["addr:housenumber"]?.takeIf { it.isNotBlank() },
            tags["addr:street"]?.takeIf { it.isNotBlank() }
        ).joinToString(" ")
        val parts = listOfNotNull(
            street.takeIf { it.isNotBlank() },
            tags["addr:suburb"]?.takeIf { it.isNotBlank() },
            tags["addr:city"]?.takeIf { it.isNotBlank() }
        )
        return parts.joinToString(", ")
    }
}
