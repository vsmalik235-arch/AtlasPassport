package com.atlaspassport.app.data.remote.parser

import com.atlaspassport.app.domain.model.BoundingBox
import java.util.Locale

object OverpassQueryBuilder {
    /**
     * Builds an Overpass QL query fetching all 6 required travel POI categories inside [bbox].
     */
    fun buildBoundingBoxQuery(
        bbox: BoundingBox,
        timeoutSeconds: Int = 25,
        perCategoryLimit: Int = 40
    ): String {
        val box = String.format(
            Locale.US,
            "%.5f,%.5f,%.5f,%.5f",
            bbox.south,
            bbox.west,
            bbox.north,
            bbox.east
        )
        return buildString {
            appendLine("[out:json][timeout:$timeoutSeconds];")
            appendLine("(")
            // 1. Shops & small local enterprises / workshops / offices
            appendLine("  nwr[\"shop\"]($box);")
            appendLine("  nwr[\"craft\"]($box);")
            appendLine("  nwr[\"office\"]($box);")
            // 2. Restaurants, cafes, fast food
            appendLine("  nwr[\"amenity\"~\"restaurant|cafe|fast_food\"]($box);")
            // 3. Hotels & resorts
            appendLine("  nwr[\"tourism\"~\"hotel|resort|motel\"]($box);")
            // 4. Lodges, farm stays, farmhouses, guest houses, homestays
            appendLine("  nwr[\"tourism\"~\"chalet|guest_house|hostel|alpine_hut|farm_stay\"]($box);")
            appendLine("  nwr[\"building\"=\"farmhouse\"][\"name\"]($box);")
            // 5. Camps
            appendLine("  nwr[\"tourism\"~\"camp_site|caravan_site\"]($box);")
            // 6. Monumental places & attractions
            appendLine("  nwr[\"historic\"~\"monument|memorial|castle|ruins|archaeological_site\"]($box);")
            appendLine("  nwr[\"tourism\"=\"attraction\"]($box);")
            appendLine(");")
            append("out center ${perCategoryLimit * 6};")
        }
    }

    /**
     * Searches live OpenStreetMap features directly by case-insensitive name regex inside [bbox].
     * Finds small local enterprises, farmhouses, villas, dhabas, clinics, shops, and homestays
     * that geocoder indexes (Photon/Nominatim) frequently miss or bury beneath global cities.
     */
    fun buildNameSearchQuery(
        rawQuery: String,
        bbox: BoundingBox,
        timeoutSeconds: Int = 15,
        limit: Int = 25
    ): String {
        val safeRegex = com.atlaspassport.app.domain.search.LocationInputParser.escapeOverpassRegex(rawQuery)
        val box = String.format(
            Locale.US,
            "%.5f,%.5f,%.5f,%.5f",
            bbox.south,
            bbox.west,
            bbox.north,
            bbox.east
        )
        return buildString {
            appendLine("[out:json][timeout:$timeoutSeconds];")
            appendLine("(")
            appendLine("  nwr[\"name\"~\"$safeRegex\",i]($box);")
            appendLine(");")
            append("out center $limit;")
        }
    }
}
