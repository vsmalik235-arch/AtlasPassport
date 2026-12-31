package com.atlaspassport.app.domain.search

import com.atlaspassport.app.domain.model.GeoPoint

/**
 * On-device parser for pasted GPS coordinates, geo: URIs, and map share URLs
 * (common for farmhouses & small local businesses shared over WhatsApp),
 * plus safe Overpass regex escaping.
 */
object LocationInputParser {
    private val plainCoordRegex = Regex("""^\s*(-?\d{1,2}(?:\.\d+)?)\s*[,;\s]\s*(-?\d{1,3}(?:\.\d+)?)\s*$""")
    private val geoUriRegex = Regex("""^geo:(-?\d{1,2}(?:\.\d+)?),(-?\d{1,3}(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
    private val atCoordRegex = Regex("""@(-?\d{1,2}(?:\.\d+)?),(-?\d{1,3}(?:\.\d+)?)""")
    private val queryCoordRegex = Regex("""[?&](?:q|query|ll|destination)=(-?\d{1,2}(?:\.\d+)?)(?:%2C|,|\+)(-?\d{1,3}(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
    private val osmHashRegex = Regex("""#map=\d+/(-?\d{1,2}(?:\.\d+)?)/(-?\d{1,3}(?:\.\d+)?)""", RegexOption.IGNORE_CASE)

    fun parseCoordinates(raw: String): GeoPoint? {
        val text = raw.trim()
        if (text.isEmpty()) return null

        val match = plainCoordRegex.matchEntire(text)
            ?: geoUriRegex.find(text)
            ?: queryCoordRegex.find(text)
            ?: atCoordRegex.find(text)
            ?: osmHashRegex.find(text)
            ?: return null

        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lon = match.groupValues[2].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return GeoPoint(latitude = lat, longitude = lon)
    }

    /**
     * Escapes special regex metacharacters and double-quotes so user queries
     * can be embedded safely inside Overpass QL `["name"~"...",i]`.
     */
    fun escapeOverpassRegex(raw: String): String {
        val trimmed = raw.trim().take(64)
        val sb = StringBuilder(trimmed.length * 2)
        for (ch in trimmed) {
            when (ch) {
                '\\', '.', '*', '+', '?', '^', '$', '(', ')', '[', ']', '{', '}', '|' -> {
                    sb.append('\\').append(ch)
                }
                '"' -> sb.append("\\\"")
                '\n', '\r', ';' -> sb.append(' ')
                else -> sb.append(ch)
            }
        }
        return sb.toString().trim()
    }
}
