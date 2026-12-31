package com.atlaspassport.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PhotonResponseDto(
    val features: List<PhotonFeatureDto> = emptyList()
)

@Serializable
data class PhotonFeatureDto(
    val geometry: PhotonGeometryDto,
    val properties: PhotonPropertiesDto
)

@Serializable
data class PhotonGeometryDto(
    val coordinates: List<Double> = emptyList()
)

@Serializable
data class PhotonPropertiesDto(
    val name: String? = null,
    val street: String? = null,
    val city: String? = null,
    val state: String? = null,
    val country: String? = null,
    val county: String? = null,
    @SerialName("osm_key") val osmKey: String? = null,
    @SerialName("osm_value") val osmValue: String? = null
)

@Serializable
data class NominatimResultDto(
    val name: String? = null,
    @SerialName("display_name") val displayName: String = "",
    val lat: String = "0",
    val lon: String = "0",
    val type: String? = null,
    @SerialName("class") val osmClass: String? = null,
    val extratags: Map<String, String>? = null,
    val address: NominatimAddressDto? = null
)

@Serializable
data class NominatimReverseDto(
    val name: String? = null,
    @SerialName("display_name") val displayName: String = "",
    val address: NominatimAddressDto? = null
)

@Serializable
data class NominatimAddressDto(
    val road: String? = null,
    val suburb: String? = null,
    val hamlet: String? = null,
    val village: String? = null,
    val town: String? = null,
    val city: String? = null,
    @SerialName("state_district") val stateDistrict: String? = null,
    val state: String? = null,
    val country: String? = null
)

@Serializable
data class OverpassResponseDto(
    val elements: List<OverpassElementDto> = emptyList()
)

@Serializable
data class OverpassElementDto(
    val type: String = "node",
    val id: Long = 0L,
    val lat: Double? = null,
    val lon: Double? = null,
    val center: OverpassCenterDto? = null,
    val tags: Map<String, String> = emptyMap()
)

@Serializable
data class OverpassCenterDto(
    val lat: Double,
    val lon: Double
)

@Serializable
data class WikivoyageQueryResponseDto(
    val query: WikivoyageQueryDto? = null
)

@Serializable
data class WikivoyageQueryDto(
    val pages: Map<String, WikivoyagePageDto> = emptyMap()
)

@Serializable
data class WikivoyagePageDto(
    val pageid: Long? = null,
    val title: String = "",
    val extract: String? = null,
    val fullurl: String? = null
)

@Serializable
data class WikipediaSummaryDto(
    val title: String = "",
    val description: String? = null,
    val extract: String = "",
    val thumbnail: WikipediaThumbnailDto? = null,
    @SerialName("content_urls") val contentUrls: WikipediaContentUrlsDto? = null
)

@Serializable
data class WikipediaThumbnailDto(
    val source: String = "",
    val width: Int = 0,
    val height: Int = 0
)

@Serializable
data class WikipediaPageImagesResponseDto(
    val query: WikipediaPageImagesQueryDto? = null
)

@Serializable
data class WikipediaPageImagesQueryDto(
    val pages: Map<String, WikipediaPageImageItemDto> = emptyMap()
)

@Serializable
data class WikipediaPageImageItemDto(
    val pageid: Long = 0L,
    val index: Int = 999,
    val title: String = "",
    val extract: String? = null,
    val thumbnail: WikipediaThumbnailDto? = null
)

@Serializable
data class WikipediaContentUrlsDto(
    val mobile: WikipediaPageUrlDto? = null,
    val desktop: WikipediaPageUrlDto? = null
)

@Serializable
data class WikipediaPageUrlDto(
    val page: String? = null
)

@Serializable
data class OsrmRouteResponseDto(
    val code: String = "",
    val routes: List<OsrmRouteDto> = emptyList()
)

@Serializable
data class OsrmRouteDto(
    val distance: Double = 0.0,
    val duration: Double = 0.0,
    val geometry: String = "",
    val legs: List<OsrmLegDto> = emptyList()
)

@Serializable
data class OsrmLegDto(
    val steps: List<OsrmStepDto> = emptyList()
)

@Serializable
data class OsrmStepDto(
    val distance: Double = 0.0,
    val duration: Double = 0.0,
    val name: String = "",
    val maneuver: OsrmManeuverDto? = null
)

@Serializable
data class OsrmManeuverDto(
    val type: String = "",
    val modifier: String? = null
)
