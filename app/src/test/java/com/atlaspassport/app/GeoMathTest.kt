package com.atlaspassport.app

import com.atlaspassport.app.core.common.GeoMath
import com.atlaspassport.app.domain.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoMathTest {

    @Test
    fun boundingBoxFromRadius_spansApproximatelyTwelveKmEachDirection() {
        val box = GeoMath.boundingBoxFromRadius(46.0207, 7.7491, radiusKm = 12.0)
        val northDist = GeoMath.haversineDistanceMeters(46.0207, 7.7491, box.north, 7.7491)
        val eastDist = GeoMath.haversineDistanceMeters(46.0207, 7.7491, 46.0207, box.east)

        assertEquals(12_000.0, northDist, 250.0)
        assertEquals(12_000.0, eastDist, 250.0)
    }

    @Test
    fun haversineDistance_kyotoToTokyo_isRealistic() {
        val distKm = GeoMath.haversineDistanceMeters(35.0116, 135.7681, 35.6762, 139.6503) / 1000.0
        assertTrue("Expected ~365 km, got $distKm", distKm in 350.0..380.0)
    }

    @Test
    fun straightLinePolyline_returnsInterpolatedPoints() {
        val origin = GeoPoint(0.0, 0.0)
        val dest = GeoPoint(1.0, 2.0)
        val line = GeoMath.straightLinePolyline(origin, dest, segments = 4)
        assertEquals(5, line.size)
        assertEquals(0.5, line[2].latitude, 0.0001)
        assertEquals(1.0, line[2].longitude, 0.0001)
    }

    @Test
    fun decodePolyline_decodesStandardEncodedString() {
        // Encodes (38.5, -120.2), (40.7, -120.95), (43.252, -126.453)
        val points = GeoMath.decodePolyline("_p~iF~ps|U_ulLnnqC_mqNvxq`@")
        assertEquals(3, points.size)
        assertEquals(38.5, points[0].latitude, 0.001)
        assertEquals(-120.2, points[0].longitude, 0.001)
        assertEquals(43.252, points[2].latitude, 0.001)
        assertEquals(-126.453, points[2].longitude, 0.001)
    }

    @Test
    fun greatCircleArc_indiaToSingapore_interpolatesSmoothly() {
        val india = GeoPoint(28.6139, 77.2090) // New Delhi
        val singapore = GeoPoint(1.3521, 103.8198)
        val arc = GeoMath.greatCircleArc(india, singapore, segments = 16)
        assertEquals(17, arc.size)
        assertEquals(india.latitude, arc.first().latitude, 0.001)
        assertEquals(singapore.latitude, arc.last().latitude, 0.001)
        val midpoint = arc[8]
        assertTrue("Expected mid latitude between 10 and 20, got ${midpoint.latitude}", midpoint.latitude in 10.0..20.0)
        assertTrue("Expected mid longitude between 85 and 98, got ${midpoint.longitude}", midpoint.longitude in 85.0..98.0)
    }
}
