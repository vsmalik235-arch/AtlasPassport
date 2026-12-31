package com.atlaspassport.app.data.remote.api

import com.atlaspassport.app.data.remote.dto.NominatimResultDto
import com.atlaspassport.app.data.remote.dto.OsrmRouteResponseDto
import com.atlaspassport.app.data.remote.dto.OverpassResponseDto
import com.atlaspassport.app.data.remote.dto.PhotonResponseDto
import com.atlaspassport.app.data.remote.dto.WikipediaPageImagesResponseDto
import com.atlaspassport.app.data.remote.dto.WikipediaSummaryDto
import com.atlaspassport.app.data.remote.dto.WikivoyageQueryResponseDto
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface PhotonApi {
    @GET("api/")
    suspend fun search(
        @Query("q") query: String,
        @Query("limit") limit: Int = 10,
        @Query("lang") lang: String = "en",
        @Query("lat") lat: Double? = null,
        @Query("lon") lon: Double? = null
    ): PhotonResponseDto
}

interface NominatimApi {
    @GET("search")
    suspend fun search(
        @Query("q") query: String,
        @Query("format") format: String = "json",
        @Query("addressdetails") addressDetails: Int = 1,
        @Query("extratags") extraTags: Int = 1,
        @Query("limit") limit: Int = 12,
        @Query("viewbox") viewbox: String? = null,
        @Query("bounded") bounded: Int? = null
    ): List<NominatimResultDto>

    @GET("reverse")
    suspend fun reverse(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("format") format: String = "json",
        @Query("addressdetails") addressDetails: Int = 1
    ): com.atlaspassport.app.data.remote.dto.NominatimReverseDto
}

interface OverpassApi {
    @FormUrlEncoded
    @POST("api/interpreter")
    suspend fun queryPois(
        @Field("data") query: String
    ): OverpassResponseDto
}

interface WikivoyageApi {
    @GET("w/api.php")
    suspend fun fetchGuide(
        @Query("action") action: String = "query",
        @Query("prop") prop: String = "extracts|info",
        @Query("exintro") exIntro: Int = 1,
        @Query("explaintext") exPlainText: Int = 1,
        @Query("inprop") inProp: String = "url",
        @Query("redirects") redirects: Int = 1,
        @Query("format") format: String = "json",
        @Query("titles") titles: String
    ): WikivoyageQueryResponseDto
}

interface WikipediaApi {
    @GET("api/rest_v1/page/summary/{title}")
    suspend fun fetchSummary(
        @Path("title") title: String
    ): WikipediaSummaryDto

    @GET("w/api.php")
    suspend fun searchPageImages(
        @Query("action") action: String = "query",
        @Query("generator") generator: String = "search",
        @Query("gsrsearch") query: String,
        @Query("gsrlimit") limit: Int = 6,
        @Query("prop") prop: String = "pageimages|extracts",
        @Query("pithumbsize") thumbSize: Int = 512,
        @Query("exintro") exIntro: Int = 1,
        @Query("explaintext") exPlainText: Int = 1,
        @Query("exsentences") exSentences: Int = 2,
        @Query("format") format: String = "json"
    ): WikipediaPageImagesResponseDto

    @GET("w/api.php")
    suspend fun geoSearchPageImages(
        @Query("action") action: String = "query",
        @Query("generator") generator: String = "geosearch",
        @Query("ggscoord") coord: String,
        @Query("ggsradius") radiusMeters: Int = 6000,
        @Query("ggslimit") limit: Int = 6,
        @Query("prop") prop: String = "pageimages|extracts",
        @Query("pithumbsize") thumbSize: Int = 512,
        @Query("exintro") exIntro: Int = 1,
        @Query("explaintext") exPlainText: Int = 1,
        @Query("exsentences") exSentences: Int = 2,
        @Query("format") format: String = "json"
    ): WikipediaPageImagesResponseDto
}

interface OsrmApi {
    @GET("route/v1/{profile}/{coordinates}")
    suspend fun route(
        @Path("profile") profile: String,
        @Path("coordinates", encoded = true) coordinates: String,
        @Query("overview") overview: String = "full",
        @Query("geometries") geometries: String = "polyline",
        @Query("steps") steps: String = "true"
    ): OsrmRouteResponseDto
}
