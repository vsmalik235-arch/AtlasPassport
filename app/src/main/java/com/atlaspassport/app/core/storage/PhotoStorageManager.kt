package com.atlaspassport.app.core.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.atlaspassport.app.core.security.AtlasSecurityGuard
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class ExifMetadata(
    val capturedAtEpochMs: Long?,
    val latitude: Double?,
    val longitude: Double?
)

data class SavedPhotoResult(
    val absolutePath: String,
    val exif: ExifMetadata
)

@Singleton
class PhotoStorageManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val photosDir: File
        get() = File(context.filesDir, "travel_photos").apply { if (!exists()) mkdirs() }

    val stampsDir: File
        get() = File(context.filesDir, "passport_stamps").apply { if (!exists()) mkdirs() }

    val cameraCacheDir: File
        get() = File(context.cacheDir, "camera_captures").apply { if (!exists()) mkdirs() }

    fun createTempCameraFile(): File {
        return File(cameraCacheDir, "capture_${UUID.randomUUID()}.jpg")
    }

    suspend fun importAndCompressPhoto(sourceUri: Uri): SavedPhotoResult? = withContext(Dispatchers.IO) {
        // Block disguised non-image payloads (e.g., renamed APKs/scripts/executables) before decoding
        if (!hasValidImageMagicBytes(sourceUri)) return@withContext null

        val exif = readExif(sourceUri)
        val decoded = decodeSampledBitmap(sourceUri, maxDimension = 1600) ?: return@withContext null
        val orientation = readExifOrientation(sourceUri)
        val oriented = rotateIfNeeded(decoded, orientation)

        val outputFile = File(photosDir, "photo_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg")
        if (!AtlasSecurityGuard.isPathInsideDir(photosDir, outputFile)) {
            if (oriented !== decoded) decoded.recycle()
            oriented.recycle()
            return@withContext null
        }
        FileOutputStream(outputFile).use { out ->
            oriented.compress(Bitmap.CompressFormat.JPEG, 82, out)
        }
        if (oriented !== decoded) decoded.recycle()
        oriented.recycle()

        SavedPhotoResult(
            absolutePath = outputFile.absolutePath,
            exif = exif
        )
    }

    private fun hasValidImageMagicBytes(uri: Uri): Boolean {
        return runCatching {
            val size = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            if (size > AtlasSecurityGuard.MAX_PHOTO_BYTES) return false
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(12)
                val read = stream.read(header)
                read >= 3 && AtlasSecurityGuard.isValidImageHeader(header)
            } ?: false
        }.getOrDefault(false)
    }

    fun readExif(uri: Uri): ExifMetadata {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val latLong = exif.latLong
                val dateStr = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                ExifMetadata(
                    capturedAtEpochMs = parseExifDate(dateStr),
                    latitude = latLong?.getOrNull(0),
                    longitude = latLong?.getOrNull(1)
                )
            } ?: ExifMetadata(null, null, null)
        }.getOrDefault(ExifMetadata(null, null, null))
    }

    private fun readExifOrientation(uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    }

    private fun decodeSampledBitmap(uri: Uri, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDimension || bounds.outHeight / sampleSize > maxDimension) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    }

    private fun rotateIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
        val angle = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        val matrix = Matrix().apply { postRotate(angle) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun parseExifDate(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).parse(raw)?.time
        }.getOrNull()
    }
}
