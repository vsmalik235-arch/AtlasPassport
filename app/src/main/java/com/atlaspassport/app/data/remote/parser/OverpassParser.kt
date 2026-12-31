package com.atlaspassport.app.data.remote.parser

import com.atlaspassport.app.data.local.entity.LocalPoiEntity
import com.atlaspassport.app.data.remote.dto.OverpassElementDto
import com.atlaspassport.app.data.remote.dto.OverpassResponseDto
import com.atlaspassport.app.domain.model.PlaceSearchResult
import com.atlaspassport.app.domain.model.PoiCategory
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object OverpassParser {
    private val json = Json { encodeDefaults = false }
    private val restaurantAmenities = setOf("restaurant", "cafe", "fast_food")
    private val hotelTourism = setOf("hotel", "resort", "motel")
    private val lodgeTourism = setOf("chalet", "guest_house", "hostel", "alpine_hut", "farm_stay")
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
        val building = tags["building"]?.lowercase()
        val craft = tags["craft"]?.lowercase()
        val office = tags["office"]?.lowercase()

        return when {
            historic in monumentHistoric || tourism == "attraction" -> PoiCategory.MONUMENT
            tourism in hotelTourism -> PoiCategory.HOTEL
            tourism in lodgeTourism || building == "farmhouse" -> PoiCategory.LODGE
            tourism in campTourism -> PoiCategory.CAMP
            amenity in restaurantAmenities -> PoiCategory.RESTAURANT
            !shop.isNullOrBlank() || !craft.isNullOrBlank() || !office.isNullOrBlank() -> PoiCategory.SHOP
            else -> null
        }
    }

    /**
     * Converts live Overpass name-search elements (including farmhouses, villas, small shops,
     * workshops, offices, dhabas, clinics, and hamlets) into [PlaceSearchResult] items.
     */
    fun parseNamedResults(response: OverpassResponseDto): List<PlaceSearchResult> {
        val seen = mutableSetOf<String>()
        val results = mutableListOf<PlaceSearchResult>()
        for (element in response.elements) {
            val name = element.tags["name"]?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            val lat = element.lat ?: element.center?.lat ?: continue
            val lon = element.lon ?: element.center?.lon ?: continue
            val dedupeKey = "${name.lowercase()}|${"%.4f".format(lat)}|${"%.4f".format(lon)}"
            if (!seen.add(dedupeKey)) continue

            val typeLabel = describeLocalFeature(element.tags)
            val address = buildAddress(element.tags)
            val region = listOfNotNull(
                typeLabel.takeIf { it.isNotBlank() },
                address.takeIf { it.isNotBlank() }
            ).joinToString(" · ")

            results.add(
                PlaceSearchResult(
                    name = name,
                    country = element.tags["addr:country"].orEmpty(),
                    region = region,
                    latitude = lat,
                    longitude = lon,
                    source = "Local OSM"
                )
            )
        }
        return results
    }

    private fun describeLocalFeature(tags: Map<String, String>): String {
        val raw = tags["tourism"]
            ?: tags["shop"]
            ?: tags["craft"]
            ?: tags["office"]
            ?: tags["amenity"]
            ?: tags["leisure"]
            ?: tags["building"]?.takeIf { it != "yes" }
            ?: tags["place"]
            ?: tags["landuse"]?.takeIf { it == "farmyard" }
            ?: return ""
        return raw.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }

    private fun buildAddress(tags: Map<String, String>): String {
        val street = listOfNotNull(
            tags["addr:housenumber"]?.takeIf { it.isNotBlank() },
            tags["addr:street"]?.takeIf { it.isNotBlank() }
        ).joinToString(" ")
        val parts = listOfNotNull(
            street.takeIf { it.isNotBlank() },
            tags["addr:suburb"]?.takeIf { it.isNotBlank() },
            tags["addr:village"]?.takeIf { it.isNotBlank() },
            tags["addr:city"]?.takeIf { it.isNotBlank() }
        )
        return parts.joinToString(", ")
    }
}
