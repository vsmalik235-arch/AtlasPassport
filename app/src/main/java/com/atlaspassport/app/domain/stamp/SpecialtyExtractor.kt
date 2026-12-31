package com.atlaspassport.app.domain.stamp

import com.atlaspassport.app.domain.model.SpecialtyType

data class SpecialtyResult(
    val type: SpecialtyType,
    val label: String
)

object SpecialtyExtractor {
    private data class Rule(
        val type: SpecialtyType,
        val keywords: List<String>,
        val labelBuilder: (matched: String, placeName: String) -> String
    )

    // Place-specific signature specialties so iconic destinations feel genuinely unique even offline
    private val iconicPlaces: List<Pair<List<String>, SpecialtyResult>> = listOf(
        listOf("mahalaxmi", "mahalakshmi", "ambabai") to SpecialtyResult(SpecialtyType.TEMPLE, "Ambabai Sacred Temple"),
        listOf("kolhapur") to SpecialtyResult(SpecialtyType.TEMPLE, "Kolhapur Heritage"),
        listOf("manali", "solang", "rohtang") to SpecialtyResult(SpecialtyType.MOUNTAIN, "Himalayan Snow Valley"),
        listOf("shimla", "mussoorie", "nainital", "darjeeling", "gangtok") to SpecialtyResult(SpecialtyType.MOUNTAIN, "Hill Station Peaks"),
        listOf("leh", "ladakh", "spiti", "kasol", "gulmarg", "dharamshala") to SpecialtyResult(SpecialtyType.MOUNTAIN, "High Altitude Pass"),
        listOf("munnar", "coorg", "ooty", "assam") to SpecialtyResult(SpecialtyType.TEA_COFFEE, "Misty Tea Estates"),
        listOf("varanasi", "kashi", "banaras") to SpecialtyResult(SpecialtyType.TEMPLE, "Sacred River Ghats"),
        listOf("rishikesh", "haridwar", "tirupati", "madurai", "somnath", "kedarnath", "badrinath", "shirdi", "amritsar", "golden temple") to SpecialtyResult(SpecialtyType.TEMPLE, "Sacred Pilgrimage"),
        listOf("jaipur", "udaipur", "jodhpur", "jaisalmer") to SpecialtyResult(SpecialtyType.ARCHITECTURE, "Royal Rajputana"),
        listOf("agra", "taj mahal") to SpecialtyResult(SpecialtyType.ARCHITECTURE, "Marble Monument"),
        listOf("hampi", "khajuraho", "ajanta", "ellora", "mysuru", "mysore") to SpecialtyResult(SpecialtyType.ARCHITECTURE, "Ancient Heritage"),
        listOf("goa", "pondicherry", "puducherry", "kochi", "andaman", "varkala", "gokarna", "maldives", "bali", "phuket") to SpecialtyResult(SpecialtyType.COASTAL, "Coastal Paradise"),
        listOf("singapore", "marina bay", "sentosa") to SpecialtyResult(SpecialtyType.CITY_SKYLINE, "Garden City Skyline"),
        listOf("shanghai", "hong kong", "shenzhen", "dubai", "mumbai", "tokyo", "seoul", "new york", "london") to SpecialtyResult(SpecialtyType.CITY_SKYLINE, "Global Skyline"),
        listOf("beijing", "great wall", "xi'an", "xian", "forbidden city") to SpecialtyResult(SpecialtyType.ARCHITECTURE, "Imperial Heritage"),
        listOf("kyoto", "nara", "uji") to SpecialtyResult(SpecialtyType.TEA_COFFEE, "Matcha & Shrines"),
        listOf("zermatt", "matterhorn", "interlaken", "chamonix", "banff") to SpecialtyResult(SpecialtyType.MOUNTAIN, "Alpine Peaks"),
        listOf("paris", "rome", "florence", "venice", "athens", "cairo", "petra", "angkor") to SpecialtyResult(SpecialtyType.ARCHITECTURE, "Timeless Landmark")
    )

    private val rules = listOf(
        Rule(
            type = SpecialtyType.TEMPLE,
            keywords = listOf("temple", "mandir", "shrine", "mahalaxmi", "mahalakshmi", "ambabai", "devi", "pagoda", "stupa", "monastery", "ashram", "gurudwara", "dargah", "masjid", "mosque", "cathedral", "church", "basilica", "ghat", "sanctum", "sacred", "pilgrimage", "deity", "gopuram", "shikhara"),
            labelBuilder = { matched, _ ->
                when (matched) {
                    "temple", "mandir", "gopuram", "shikhara", "mahalaxmi", "mahalakshmi", "ambabai", "deity" -> "Sacred Temple"
                    "pagoda", "stupa", "monastery" -> "Serene Sanctuary"
                    "gurudwara" -> "Sacred Gurudwara"
                    "mosque", "masjid", "dargah" -> "Historic Mosque"
                    "cathedral", "church", "basilica" -> "Historic Cathedral"
                    "ghat" -> "Sacred River Ghats"
                    else -> "Sacred Heritage"
                }
            }
        ),
        Rule(
            type = SpecialtyType.TEA_COFFEE,
            keywords = listOf("matcha", "tea house", "tea", "coffee", "espresso", "roastery", "chai", "cafe", "oolong", "darjeeling"),
            labelBuilder = { matched, _ ->
                when (matched) {
                    "matcha" -> "Matcha & Tea Ritual"
                    "chai" -> "Spiced Chai Culture"
                    "espresso", "coffee", "roastery" -> "Artisan Coffee Craft"
                    else -> "Local Tea & Coffee"
                }
            }
        ),
        Rule(
            type = SpecialtyType.MOUNTAIN,
            keywords = listOf("mountain", "alpine", "alps", "glacier", "matterhorn", "summit", "peak", "peaks", "valley", "trek", "hiking", "fjord", "chalet", "ski", "himalaya", "himalayan", "hill station", "snow", "pass"),
            labelBuilder = { matched, _ ->
                when (matched) {
                    "glacier" -> "Glacier & Peaks"
                    "alpine", "alps", "matterhorn" -> "Alpine Peaks"
                    "himalaya", "himalayan" -> "Himalayan Peaks"
                    "valley" -> "Mountain Valley"
                    "fjord" -> "Fjord Highlands"
                    else -> "Mountain Heritage"
                }
            }
        ),
        Rule(
            type = SpecialtyType.CITY_SKYLINE,
            keywords = listOf("skyline", "metropolis", "downtown", "skyscraper", "financial district", "marina", "tower", "city center", "modern city"),
            labelBuilder = { matched, _ ->
                when (matched) {
                    "marina" -> "Bay & Skyline"
                    "tower" -> "Iconic Towers"
                    else -> "City Skyline"
                }
            }
        ),
        Rule(
            type = SpecialtyType.COASTAL,
            keywords = listOf("beach", "coast", "coastal", "island", "harbour", "harbor", "maritime", "bay", "surf", "coral", "lagoon", "seafood", "port", "mediterranean", "ocean", "sea"),
            labelBuilder = { matched, _ ->
                when (matched) {
                    "island" -> "Island Haven"
                    "coral", "lagoon" -> "Lagoon & Reef"
                    "surf" -> "Surf Coast"
                    "harbour", "harbor", "port", "maritime" -> "Maritime Harbour"
                    else -> "Coastal Breeze"
                }
            }
        ),
        Rule(
            type = SpecialtyType.CULINARY,
            keywords = listOf("ramen", "sushi", "kaiseki", "fondue", "pasta", "pizza", "tacos", "cuisine", "street food", "culinary", "bakery", "pastry", "bistro", "wine", "vineyard", "cheese", "spice", "curry", "biryani", "barbecue", "tapas", "noodle", "dumpling", "chocolate", "misal"),
            labelBuilder = { matched, _ ->
                val pretty = matched.replaceFirstChar { it.uppercase() }
                if (matched in setOf("cuisine", "culinary")) "Local Cuisine" else "$pretty Specialty"
            }
        ),
        Rule(
            type = SpecialtyType.ARCHITECTURE,
            keywords = listOf("castle", "fort", "palace", "ruins", "citadel", "monument", "historic", "architecture", "heritage", "unesco", "old town", "mahal", "acropolis", "colosseum", "pyramids", "wall", "gateway", "museum"),
            labelBuilder = { matched, _ ->
                when (matched) {
                    "castle", "fort", "citadel", "palace", "mahal" -> "Royal Fortresses"
                    "ruins", "acropolis", "pyramids" -> "Ancient Ruins"
                    "museum" -> "Cultural Museum"
                    else -> "Historic Architecture"
                }
            }
        ),
        Rule(
            type = SpecialtyType.ARTISAN,
            keywords = listOf("bazaar", "market", "textile", "pottery", "ceramic", "silk", "weaving", "craft", "artisan", "handicraft", "woodwork", "lantern", "carpet", "gemstone", "glasswork", "leather", "block-print", "chappal"),
            labelBuilder = { matched, _ ->
                when (matched) {
                    "textile", "silk", "weaving", "block-print" -> "Woven Textiles"
                    "pottery", "ceramic" -> "Ceramic Crafts"
                    "bazaar", "market" -> "Bazaar Artisans"
                    "gemstone" -> "Gemstone Craft"
                    else -> "Artisan Heritage"
                }
            }
        ),
        Rule(
            type = SpecialtyType.WILDLIFE,
            keywords = listOf("safari", "wildlife", "national park", "forest", "rainforest", "savanna", "reserve", "sanctuary", "bamboo", "bird", "elephant", "tiger", "penguin", "botanical", "garden", "lake", "waterfall"),
            labelBuilder = { matched, _ ->
                when (matched) {
                    "safari", "savanna" -> "Safari Wilderness"
                    "rainforest", "forest", "bamboo" -> "Forest Sanctuary"
                    "waterfall" -> "Scenic Falls"
                    "lake" -> "Serene Lake"
                    else -> "Nature & Wildlife"
                }
            }
        )
    )

    fun extract(
        placeName: String,
        summaryText: String,
        poiCuisines: List<String> = emptyList(),
        customOverride: String = "",
        region: String = "",
        country: String = ""
    ): SpecialtyResult {
        val normalizedCustom = customOverride.trim()
        if (normalizedCustom.isNotEmpty()) {
            val lowerCustom = normalizedCustom.lowercase()
            val iconic = iconicPlaces.firstOrNull { (keys, _) -> keys.any { lowerCustom.contains(it) } }?.second
            val inferredType = iconic?.type ?: matchBestRule(lowerCustom)?.type ?: SpecialtyType.COMPASS
            return SpecialtyResult(type = inferredType, label = normalizedCustom)
        }

        // Scan placeName, region, and country directly so places without a downloaded guide still get unique stamps!
        val placeIdentity = listOf(placeName, region, country).joinToString(" ").lowercase()
        val combined = buildString {
            append(placeIdentity)
            if (summaryText.isNotBlank()) {
                append(' ')
                append(summaryText.lowercase())
            }
            if (poiCuisines.isNotEmpty()) {
                append(' ')
                append(poiCuisines.joinToString(" ") { it.lowercase().replace(';', ' ').replace('_', ' ') })
            }
        }

        // Prefer exact iconic place signature first (e.g., Mahalaxmi Temple -> Ambabai Sacred Temple, Manali -> Himalayan Snow Valley)
        iconicPlaces.firstOrNull { (keys, _) ->
            keys.any { placeIdentity.contains(it) }
        }?.let { (_, result) -> return result }

        // Next check strong direct keyword matches inside placeName (e.g. "Golden Temple", "City Palace", "Tiger Reserve")
        matchBestRule(placeIdentity)?.let { matched ->
            return SpecialtyResult(
                type = matched.type,
                label = matched.labelBuilder(matched.keyword, placeName)
            )
        }

        // Next score the full guide + POI cuisine text
        matchBestRule(combined)?.let { matched ->
            return SpecialtyResult(
                type = matched.type,
                label = matched.labelBuilder(matched.keyword, placeName)
            )
        }

        // Clean contextual fallback (never boring "X Explorer")
        val subtitle = when {
            region.isNotBlank() -> "$region Arrival"
            country.isNotBlank() -> "$country Journey"
            else -> "Passport Seal"
        }
        return SpecialtyResult(
            type = SpecialtyType.COMPASS,
            label = subtitle.take(22)
        )
    }

    private data class MatchedRule(
        val type: SpecialtyType,
        val keyword: String,
        val labelBuilder: (String, String) -> String
    )

    private fun matchBestRule(text: String): MatchedRule? {
        if (text.isBlank()) return null
        var best: MatchedRule? = null
        var bestScore = 0
        for (rule in rules) {
            var hits = 0
            var firstKeyword: String? = null
            for (keyword in rule.keywords) {
                val pattern = Regex("\\b${Regex.escape(keyword)}\\b")
                val count = pattern.findAll(text).count()
                if (count > 0) {
                    hits += count
                    if (firstKeyword == null) firstKeyword = keyword
                }
            }
            if (hits > bestScore && firstKeyword != null) {
                bestScore = hits
                best = MatchedRule(rule.type, firstKeyword, rule.labelBuilder)
            }
        }
        return best
    }
}
