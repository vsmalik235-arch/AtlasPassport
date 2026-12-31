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
            // 1. Shops
            appendLine("  nwr[\"shop\"]($box);")
            // 2. Restaurants, cafes, fast food
            appendLine("  nwr[\"amenity\"~\"restaurant|cafe|fast_food\"]($box);")
            // 3. Hotels
            appendLine("  nwr[\"tourism\"=\"hotel\"]($box);")
            // 4. Lodges (chalet, guest_house, hostel, alpine_hut)
            appendLine("  nwr[\"tourism\"~\"chalet|guest_house|hostel|alpine_hut\"]($box);")
            // 5. Camps
            appendLine("  nwr[\"tourism\"~\"camp_site|caravan_site\"]($box);")
            // 6. Monumental places & attractions
            appendLine("  nwr[\"historic\"~\"monument|memorial|castle|ruins|archaeological_site\"]($box);")
            appendLine("  nwr[\"tourism\"=\"attraction\"]($box);")
            appendLine(");")
            append("out center ${perCategoryLimit * 6};")
        }
    }
}
