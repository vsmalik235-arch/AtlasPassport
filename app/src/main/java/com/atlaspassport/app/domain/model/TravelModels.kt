package com.atlaspassport.app.domain.model

enum class PlaceStatus {
    PLANNED,
    CURRENT_TRAVEL,
    VISITED
}

enum class PoiCategory(
    val label: String,
    val pluralLabel: String,
    val iconResName: String,
    val colorHex: String
) {
    SHOP("Shop", "Shops", "ic_poi_shop", "#D97706"),
    RESTAURANT("Restaurant", "Restaurants", "ic_poi_restaurant", "#DC2626"),
    HOTEL("Hotel", "Hotels", "ic_poi_hotel", "#2563EB"),
    LODGE("Lodge", "Lodges", "ic_poi_lodge", "#15803D"),
    CAMP("Camp", "Camps", "ic_poi_camp", "#0D9488"),
    MONUMENT("Monument", "Monuments", "ic_poi_monument", "#7C3AED")
}

enum class OfflinePackStatus(val label: String) {
    NONE("Not Downloaded"),
    QUEUED("Queued"),
    DOWNLOADING("Downloading"),
    READY("Offline Ready"),
    FAILED("Retry Needed")
}

enum class SpecialtyType(
    val displayName: String,
    val emblemResName: String,
    val defaultInkHex: String
) {
    TEMPLE("Sacred Temple", "ic_stamp_temple", "#B83B1D"),
    CITY_SKYLINE("City Skyline", "ic_stamp_skyline", "#0F4C81"),
    CULINARY("Local Cuisine", "ic_stamp_culinary", "#A62424"),
    MOUNTAIN("Himalayan & Alpine", "ic_stamp_mountain", "#14532D"),
    ARCHITECTURE("Historic Heritage", "ic_stamp_architecture", "#5B21B6"),
    COASTAL("Coastal & Maritime", "ic_stamp_coastal", "#0E5A8A"),
    TEA_COFFEE("Tea & Coffee Craft", "ic_stamp_tea_coffee", "#7C3F1C"),
    ARTISAN("Artisan Crafts", "ic_stamp_artisan", "#B45309"),
    WILDLIFE("Nature & Wildlife", "ic_stamp_wildlife", "#166534"),
    COMPASS("World Journey", "ic_stamp_compass", "#1E3A5F")
}

enum class StampBorderShape {
    CIRCLE,
    OCTAGON,
    SCALLOP,
    POSTMARK,
    SHIELD
}

enum class UnlockSource(val label: String) {
    GEOFENCE("Geofence Arrival"),
    MANUAL("Manual Check-in"),
    SEED("Sample Stamp")
}

data class BoundingBox(
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double
)

data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

data class PlaceSearchResult(
    val name: String,
    val country: String,
    val region: String,
    val latitude: Double,
    val longitude: Double,
    val source: String
)

enum class MapStyleOption(
    val label: String,
    val styleUrl: String
) {
    LIBERTY("Liberty", "https://tiles.openfreemap.org/styles/liberty"),
    BRIGHT("Bright", "https://tiles.openfreemap.org/styles/bright"),
    DARK("Dark", "https://tiles.openfreemap.org/styles/dark")
}

enum class RouteProfile(
    val osrmProfile: String,
    val label: String
) {
    DRIVING("driving", "Drive"),
    WALKING("foot", "Walk"),
    CYCLING("bike", "Cycle")
}

data class RouteStep(
    val instruction: String,
    val distanceMeters: Double,
    val modifier: String? = null
)

data class ActiveRouteState(
    val destinationId: String?,
    val destinationName: String,
    val destLat: Double,
    val destLon: Double,
    val profile: RouteProfile,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val points: List<GeoPoint>,
    val steps: List<RouteStep> = emptyList(),
    val isFallbackStraightLine: Boolean
)

data class ExploredPin(
    val name: String,
    val subtitle: String,
    val country: String,
    val region: String,
    val latitude: Double,
    val longitude: Double,
    val source: String
)
