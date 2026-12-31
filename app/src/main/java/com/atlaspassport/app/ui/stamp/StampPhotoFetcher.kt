package com.atlaspassport.app.ui.stamp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.atlaspassport.app.core.connectivity.NetworkMonitor
import com.atlaspassport.app.core.security.AtlasSecurityGuard
import com.atlaspassport.app.core.storage.PhotoStorageManager
import com.atlaspassport.app.data.local.dao.TimelineEntryDao
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.data.remote.api.WikipediaApi
import com.atlaspassport.app.data.remote.dto.WikipediaPageImageItemDto
import com.atlaspassport.app.data.repository.TimelineRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class LandmarkPhotoMatch(
    val localPhotoPath: String?,
    val wikipediaSummary: String? = null
)

/**
 * Fetches unique landmark photography for each passport stamp using a 3-tier offline-friendly strategy:
 * 1. User's own travel photo attached to that destination (100% personal & offline)
 * 2. Wikipedia generator=search thumbnail (handles spelling variants, skips flags/logos/maps/trains)
 * 3. Wikipedia generator=geosearch thumbnail near the place's exact GPS coordinates
 * All downloaded images are validated with AtlasSecurityGuard magic-byte & size checks and cached locally.
 */
@Singleton
class StampPhotoFetcher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val wikipediaApi: WikipediaApi,
    private val okHttpClient: OkHttpClient,
    private val storageManager: PhotoStorageManager,
    private val timelineEntryDao: TimelineEntryDao,
    private val timelineRepository: TimelineRepository,
    private val networkMonitor: NetworkMonitor
) {
    val stampPhotosDir: File
        get() = File(context.filesDir, "stamp_photos").apply { if (!exists()) mkdirs() }

    suspend fun findOrFetchPhoto(
        place: TravelPlaceEntity,
        preferUserPhoto: Boolean = true,
        forceRefreshOnline: Boolean = false
    ): LandmarkPhotoMatch = withContext(Dispatchers.IO) {
        // 1. Reuse existing cached stamp photo if valid & not forcing refresh
        if (!forceRefreshOnline) {
            val cachedFile = File(stampPhotosDir, "${safeFileKey(place.id)}.jpg")
            if (cachedFile.exists() && cachedFile.length() > 100 && AtlasSecurityGuard.isPathInsideDir(stampPhotosDir, cachedFile)) {
                return@withContext LandmarkPhotoMatch(localPhotoPath = cachedFile.absolutePath)
            }
        }

        // 2. Check user's own attached travel photos for this destination
        if (preferUserPhoto && !forceRefreshOnline) {
            val entries = timelineEntryDao.observeByPlace(place.id).firstOrNull().orEmpty()
            for (entry in entries) {
                val path = timelineRepository.decodePhotoPaths(entry.photoPathsJson)
                    .firstOrNull { File(it).exists() }
                if (path != null) {
                    return@withContext LandmarkPhotoMatch(localPhotoPath = path)
                }
            }
        }

        if (!networkMonitor.checkCurrentConnectivity()) {
            return@withContext LandmarkPhotoMatch(localPhotoPath = null)
        }

        // 3. Wikipedia Search API (with scoring to avoid flags, logos, or unrelated matches like "Mahalaxmi Express")
        val query = listOf(place.name, place.region, place.country)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
        val searchCandidates = runCatching {
            wikipediaApi.searchPageImages(query = query).query?.pages?.values.orEmpty().toList()
        }.getOrDefault(emptyList())

        val bestSearch = pickBestCandidate(place.name, searchCandidates)
        val searchSaved = bestSearch?.thumbnail?.source?.let { downloadAndCache(place.id, it) }
        if (searchSaved != null) {
            return@withContext LandmarkPhotoMatch(
                localPhotoPath = searchSaved,
                wikipediaSummary = bestSearch.extract
            )
        }

        // 4. Wikipedia GeoSearch fallback around exact GPS coordinates (catches Mahalaxmi vs Mahalakshmi!)
        val coord = String.format(Locale.US, "%.5f|%.5f", place.latitude, place.longitude)
        val geoCandidates = runCatching {
            wikipediaApi.geoSearchPageImages(coord = coord).query?.pages?.values.orEmpty().toList()
        }.getOrDefault(emptyList())

        val bestGeo = pickBestCandidate(place.name, geoCandidates)
        val geoSaved = bestGeo?.thumbnail?.source?.let { downloadAndCache(place.id, it) }
        if (geoSaved != null) {
            return@withContext LandmarkPhotoMatch(
                localPhotoPath = geoSaved,
                wikipediaSummary = bestGeo.extract
            )
        }

        // 5. Fallback to direct summary thumbnail
        val directSummary = runCatching {
            wikipediaApi.fetchSummary(place.name.trim().replace(' ', '_'))
        }.getOrNull()
        val directSaved = directSummary?.thumbnail?.source
            ?.takeIf { !isUnwantedImageUrl(it) }
            ?.let { downloadAndCache(place.id, it) }

        LandmarkPhotoMatch(
            localPhotoPath = directSaved,
            wikipediaSummary = directSummary?.extract?.takeIf(String::isNotBlank)
                ?: bestSearch?.extract
                ?: bestGeo?.extract
        )
    }

    suspend fun importCustomStampPhoto(placeId: String, sourceUri: Uri): String? = withContext(Dispatchers.IO) {
        val saved = storageManager.importAndCompressPhoto(sourceUri) ?: return@withContext null
        val srcFile = File(saved.absolutePath)
        val destFile = File(stampPhotosDir, "${safeFileKey(placeId)}.jpg")
        if (!AtlasSecurityGuard.isPathInsideDir(stampPhotosDir, destFile)) return@withContext null
        runCatching {
            srcFile.copyTo(destFile, overwrite = true)
            destFile.absolutePath
        }.getOrNull()
    }

    private fun pickBestCandidate(
        placeName: String,
        candidates: List<WikipediaPageImageItemDto>
    ): WikipediaPageImageItemDto? {
        val tokens = placeName.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 }
        val bannedTitleTerms = listOf("express", "train", "railway", "flag of", "coat of arms", "logo", "emblem", "locator", "election", "district")

        return candidates
            .filter { item ->
                val url = item.thumbnail?.source.orEmpty()
                url.isNotBlank() && !isUnwantedImageUrl(url) &&
                    AtlasSecurityGuard.isSafeHttpsUrl(url)
            }
            .maxByOrNull { item ->
                val title = item.title.lowercase()
                var score = 0
                if (tokens.any { title.contains(it) }) score += 20
                score += tokens.count { title.contains(it) } * 12
                // Favor fuzzy prefix match (e.g. "Mahalaxmi" vs "Mahalakshmi")
                for (token in tokens) {
                    val prefix = token.take(5)
                    if (prefix.length >= 4 && title.contains(prefix)) score += 10
                }
                if (bannedTitleTerms.any { title.contains(it) && !placeName.lowercase().contains(it) }) score -= 45
                if (title.contains("temple") && placeName.lowercase().contains("temple")) score += 35
                if (title.contains("mahal") && placeName.lowercase().contains("mahal")) score += 25
                if (title.contains("fort") && placeName.lowercase().contains("fort")) score += 25
                // Prefer Wikipedia's top relevance rank
                score -= (item.index.coerceIn(0, 10))
                score
            }
    }

    private fun isUnwantedImageUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("flag_of_") ||
            lower.contains("coat_of_arms") ||
            lower.contains("locator_map") ||
            lower.contains(".svg") ||
            lower.contains("logo")
    }

    private fun downloadAndCache(placeId: String, imageUrl: String): String? {
        if (!AtlasSecurityGuard.isSafeHttpsUrl(imageUrl)) return null
        return runCatching {
            val request = Request.Builder().url(imageUrl).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bytes = response.body?.bytes() ?: return null
                if (bytes.size < 500 || bytes.size > 10 * 1024 * 1024) return null
                if (!AtlasSecurityGuard.isValidImageHeader(bytes)) return null

                val rawBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                val scaled = scaleCenterSquare(rawBitmap, 480)
                if (scaled !== rawBitmap) rawBitmap.recycle()

                val outFile = File(stampPhotosDir, "${safeFileKey(placeId)}.jpg")
                if (!AtlasSecurityGuard.isPathInsideDir(stampPhotosDir, outFile)) {
                    scaled.recycle()
                    return null
                }
                FileOutputStream(outFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
                }
                scaled.recycle()
                outFile.absolutePath
            }
        }.getOrNull()
    }

    private fun scaleCenterSquare(src: Bitmap, targetSize: Int): Bitmap {
        val side = minOf(src.width, src.height)
        val x = (src.width - side) / 2
        val y = (src.height - side) / 2
        val cropped = Bitmap.createBitmap(src, x, y, side, side)
        val scaled = Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
        if (scaled !== cropped) cropped.recycle()
        return scaled
    }

    private fun safeFileKey(placeId: String): String =
        placeId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)
}
