package com.atlaspassport.app

import com.atlaspassport.app.domain.search.LocationInputParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LocationInputParserTest {

    @Test
    fun parseCoordinates_parsesPlainCommaAndSpaceFormats() {
        val comma = LocationInputParser.parseCoordinates("16.6948, 74.2229")
        assertNotNull(comma)
        assertEquals(16.6948, comma!!.latitude, 0.0001)
        assertEquals(74.2229, comma.longitude, 0.0001)

        val space = LocationInputParser.parseCoordinates("32.2432 77.1892")
        assertNotNull(space)
        assertEquals(32.2432, space!!.latitude, 0.0001)
        assertEquals(77.1892, space.longitude, 0.0001)
    }

    @Test
    fun parseCoordinates_parsesGeoUriAndMapLinks() {
        val geo = LocationInputParser.parseCoordinates("geo:18.5204,73.8567?q=Farmhouse")
        assertNotNull(geo)
        assertEquals(18.5204, geo!!.latitude, 0.0001)
        assertEquals(73.8567, geo.longitude, 0.0001)

        val atLink = LocationInputParser.parseCoordinates("https://www.google.com/maps/@16.7050,74.2433,15z")
        assertNotNull(atLink)
        assertEquals(16.7050, atLink!!.latitude, 0.0001)
        assertEquals(74.2433, atLink.longitude, 0.0001)

        val queryLink = LocationInputParser.parseCoordinates("https://maps.google.com/?q=12.9716,77.5946")
        assertNotNull(queryLink)
        assertEquals(12.9716, queryLink!!.latitude, 0.0001)
        assertEquals(77.5946, queryLink.longitude, 0.0001)

        val osmLink = LocationInputParser.parseCoordinates("https://www.openstreetmap.org/#map=16/19.0760/72.8777")
        assertNotNull(osmLink)
        assertEquals(19.0760, osmLink!!.latitude, 0.0001)
        assertEquals(72.8777, osmLink.longitude, 0.0001)
    }

    @Test
    fun parseCoordinates_rejectsTextAndOutOfRangeCoords() {
        assertNull(LocationInputParser.parseCoordinates("Patil Farmhouse Kolhapur"))
        assertNull(LocationInputParser.parseCoordinates("95.0, 200.0"))
        assertNull(LocationInputParser.parseCoordinates(""))
    }

    @Test
    fun escapeOverpassRegex_escapesQuotesAndMetacharacters() {
        val escaped = LocationInputParser.escapeOverpassRegex("""Shree "Agro" (Farm)+[1];drop""")
        assertEquals("""Shree \"Agro\" \(Farm\)\+\[1\] drop""", escaped)
    }
}
