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
    CULINARY("Local Cuisine", "ic_stamp_culinary", "#A63232"),
    MOUNTAIN("Alpine Heritage", "ic_stamp_mountain", "#2A5C45"),
    ARCHITECTURE("Historic Architecture", "ic_stamp_architecture", "#4A2E7A"),
    COASTAL("Coastal & Maritime", "ic_stamp_coastal", "#165B83"),
    TEA_COFFEE("Tea & Coffee Craft", "ic_stamp_tea_coffee", "#6B4423"),
    ARTISAN("Artisan Crafts", "ic_stamp_artisan", "#A35C1E"),
    WILDLIFE("Nature & Wildlife", "ic_stamp_wildlife", "#1F6F54"),
    COMPASS("World Explorer", "ic_stamp_compass", "#1B2A41")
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
