package com.atlaspassport.app.di

import com.atlaspassport.app.BuildConfig
import com.atlaspassport.app.data.remote.UserAgentInterceptor
import com.atlaspassport.app.data.remote.api.NominatimApi
import com.atlaspassport.app.data.remote.api.OsrmApi
import com.atlaspassport.app.data.remote.api.OverpassApi
import com.atlaspassport.app.data.remote.api.PhotonApi
import com.atlaspassport.app.data.remote.api.WikipediaApi
import com.atlaspassport.app.data.remote.api.WikivoyageApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }
        return OkHttpClient.Builder()
            .addInterceptor(UserAgentInterceptor())
            .addInterceptor(logging)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private fun buildRetrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    @Provides
    @Singleton
    fun providePhotonApi(client: OkHttpClient, json: Json): PhotonApi =
        buildRetrofit("https://photon.komoot.io/", client, json).create(PhotonApi::class.java)

    @Provides
    @Singleton
    fun provideNominatimApi(client: OkHttpClient, json: Json): NominatimApi =
        buildRetrofit("https://nominatim.openstreetmap.org/", client, json).create(NominatimApi::class.java)

    @Provides
    @Singleton
    fun provideOverpassApi(client: OkHttpClient, json: Json): OverpassApi =
        buildRetrofit("https://overpass-api.de/", client, json).create(OverpassApi::class.java)

    @Provides
    @Singleton
    fun provideWikivoyageApi(client: OkHttpClient, json: Json): WikivoyageApi =
        buildRetrofit("https://en.wikivoyage.org/", client, json).create(WikivoyageApi::class.java)

    @Provides
    @Singleton
    fun provideWikipediaApi(client: OkHttpClient, json: Json): WikipediaApi =
        buildRetrofit("https://en.wikipedia.org/", client, json).create(WikipediaApi::class.java)

    @Provides
    @Singleton
    fun provideOsrmApi(client: OkHttpClient, json: Json): OsrmApi =
        buildRetrofit("https://router.project-osrm.org/", client, json).create(OsrmApi::class.java)
}
