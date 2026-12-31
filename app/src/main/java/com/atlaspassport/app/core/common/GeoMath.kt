package com.atlaspassport.app.core.common

import com.atlaspassport.app.domain.model.BoundingBox
import com.atlaspassport.app.domain.model.GeoPoint
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object GeoMath {
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    const val DEFAULT_PACK_RADIUS_KM = 12.0
    const val DEFAULT_GEOFENCE_RADIUS_METERS = 500f

    /**
     * Computes a bounding box centered at (lat, lon) with half-width equal to [radiusKm].
     */
    fun boundingBoxFromRadius(
        latitude: Double,
        longitude: Double,
        radiusKm: Double = DEFAULT_PACK_RADIUS_KM
    ): BoundingBox {
        val latDelta = radiusKm / 111.32
        val cosLat = cos(Math.toRadians(latitude)).coerceAtLeast(0.01)
        val lonDelta = radiusKm / (111.32 * cosLat)
        return BoundingBox(
            south = (latitude - latDelta).coerceIn(-85.0, 85.0),
            west = (longitude - lonDelta).coerceIn(-180.0, 180.0),
            north = (latitude + latDelta).coerceIn(-85.0, 85.0),
            east = (longitude + lonDelta).coerceIn(-180.0, 180.0)
        )
    }

    /**
     * Computes great-circle distance in meters using the Haversine formula.
     */
    fun haversineDistanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt((1 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Generates an interpolated fallback polyline between two points when offline.
     */
    fun straightLinePolyline(
        origin: GeoPoint,
        destination: GeoPoint,
        segments: Int = 8
    ): List<GeoPoint> {
        val safeSegments = segments.coerceAtLeast(1)
        return (0..safeSegments).map { index ->
            val t = index.toDouble() / safeSegments
            GeoPoint(
                latitude = origin.latitude + (destination.latitude - origin.latitude) * t,
                longitude = origin.longitude + (destination.longitude - origin.longitude) * t
            )
        }
    }

    /**
     * Generates smooth spherical great-circle arc points between two global coordinates.
     */
    fun greatCircleArc(
        origin: GeoPoint,
        destination: GeoPoint,
        segments: Int = 24
    ): List<GeoPoint> {
        val lat1 = Math.toRadians(origin.latitude)
        val lon1 = Math.toRadians(origin.longitude)
        val lat2 = Math.toRadians(destination.latitude)
        val lon2 = Math.toRadians(destination.longitude)

        val x1 = cos(lat1) * cos(lon1)
        val y1 = cos(lat1) * sin(lon1)
        val z1 = sin(lat1)

        val x2 = cos(lat2) * cos(lon2)
        val y2 = cos(lat2) * sin(lon2)
        val z2 = sin(lat2)

        val dot = (x1 * x2 + y1 * y2 + z1 * z2).coerceIn(-1.0, 1.0)
        val omega = kotlin.math.acos(dot)
        if (omega < 1e-6) return listOf(origin, destination)

        val sinOmega = sin(omega)
        val safeSegments = segments.coerceAtLeast(2)
        return (0..safeSegments).map { i ->
            val t = i.toDouble() / safeSegments
            val w1 = sin((1.0 - t) * omega) / sinOmega
            val w2 = sin(t * omega) / sinOmega
            val x = w1 * x1 + w2 * x2
            val y = w1 * y1 + w2 * y2
            val z = w1 * z1 + w2 * z2
            GeoPoint(
                latitude = Math.toDegrees(atan2(z, sqrt(x * x + y * y))),
                longitude = Math.toDegrees(atan2(y, x))
            )
        }
    }

    /**
     * Estimates travel duration in seconds for fallback straight-line routes.
     */
    fun estimateDurationSeconds(distanceMeters: Double, profile: String): Double {
        val speedMetersPerSecond = when (profile) {
            "foot" -> 1.35 // ~4.8 km/h
            "bike" -> 4.2  // ~15 km/h
            else -> 11.1   // ~40 km/h urban/regional average
        }
        return distanceMeters / speedMetersPerSecond
    }

    /**
     * Decodes an OSRM / Google encoded polyline (precision 1e5) into [GeoPoint] list.
     */
    fun decodePolyline(encoded: String): List<GeoPoint> {
        val points = mutableListOf<GeoPoint>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0
        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                if (index >= len) break
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLat = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
            lat += dLat

            shift = 0
            result = 0
            do {
                if (index >= len) break
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLng = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
            lng += dLng

            points.add(GeoPoint(lat / 1e5, lng / 1e5))
        }
        return points
    }

    fun isInsideRadius(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
        radiusMeters: Double
    ): Boolean = haversineDistanceMeters(lat1, lon1, lat2, lon2) <= radiusMeters
}
