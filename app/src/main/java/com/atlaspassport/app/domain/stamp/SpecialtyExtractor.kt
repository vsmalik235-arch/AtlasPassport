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

    private val rules = listOf(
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
            keywords = listOf("mountain", "alpine", "alps", "glacier", "matterhorn", "summit", "peak", "trek", "hiking", "fjord", "chalet", "ski", "himalaya"),
            labelBuilder = { matched, _ ->
                when (matched) {
                    "glacier" -> "Glacier & Peaks"
                    "alpine", "alps", "matterhorn" -> "Alpine Peaks"
                    "fjord" -> "Fjord Highlands"
                    else -> "Mountain Heritage"
                }
            }
        ),
        Rule(
            type = SpecialtyType.COASTAL,
            keywords = listOf("beach", "coast", "coastal", "island", "harbour", "harbor", "maritime", "bay", "surf", "coral", "lagoon", "seafood", "port", "mediterranean"),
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
            keywords = listOf("ramen", "sushi", "kaiseki", "fondue", "pasta", "pizza", "tacos", "cuisine", "street food", "culinary", "bakery", "pastry", "bistro", "wine", "vineyard", "cheese", "spice", "curry", "barbecue", "tapas", "noodle", "dumpling", "chocolate"),
            labelBuilder = { matched, _ ->
                val pretty = matched.replaceFirstChar { it.uppercase() }
                if (matched in setOf("cuisine", "culinary")) "Local Cuisine" else "$pretty Specialty"
            }
        ),
        Rule(
            type = SpecialtyType.ARCHITECTURE,
            keywords = listOf("castle", "fort", "palace", "temple", "shrine", "cathedral", "mosque", "ruins", "citadel", "monument", "historic", "architecture", "heritage", "unesco", "old town", "mahal", "acropolis", "colosseum", "pyramids"),
            labelBuilder = { matched, _ ->
                when (matched) {
                    "temple", "shrine" -> "Sacred Temples"
                    "castle", "fort", "citadel", "palace", "mahal" -> "Royal Fortresses"
                    "cathedral", "mosque" -> "Historic Domes"
                    "ruins", "acropolis", "pyramids" -> "Ancient Ruins"
                    else -> "Historic Architecture"
                }
            }
        ),
        Rule(
            type = SpecialtyType.ARTISAN,
            keywords = listOf("bazaar", "market", "textile", "pottery", "ceramic", "silk", "weaving", "craft", "artisan", "handicraft", "woodwork", "lantern", "carpet", "gemstone", "glasswork", "leather", "block-print"),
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
            keywords = listOf("safari", "wildlife", "national park", "forest", "rainforest", "savanna", "reserve", "sanctuary", "bamboo", "bird", "elephant", "tiger", "penguin", "botanical"),
            labelBuilder = { matched, _ ->
                when (matched) {
                    "safari", "savanna" -> "Safari Wilderness"
                    "rainforest", "forest", "bamboo" -> "Forest Sanctuary"
                    else -> "Nature & Wildlife"
                }
            }
        )
    )

    fun extract(
        placeName: String,
        summaryText: String,
        poiCuisines: List<String> = emptyList(),
        customOverride: String = ""
    ): SpecialtyResult {
        val normalizedCustom = customOverride.trim()
        if (normalizedCustom.isNotEmpty()) {
            val inferredType = matchBestRule(normalizedCustom.lowercase())?.type ?: SpecialtyType.COMPASS
            return SpecialtyResult(type = inferredType, label = normalizedCustom)
        }

        val combined = buildString {
            append(summaryText.lowercase())
            if (poiCuisines.isNotEmpty()) {
                append(' ')
                append(poiCuisines.joinToString(" ") { it.lowercase().replace(';', ' ').replace('_', ' ') })
            }
        }

        val matched = matchBestRule(combined)
        return if (matched != null) {
            SpecialtyResult(
                type = matched.type,
                label = matched.labelBuilder(matched.keyword, placeName)
            )
        } else {
            SpecialtyResult(
                type = SpecialtyType.COMPASS,
                label = "${placeName.take(16)} Explorer"
            )
        }
    }

    private data class MatchedRule(val type: SpecialtyType, val keyword: String, val labelBuilder: (String, String) -> String)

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
