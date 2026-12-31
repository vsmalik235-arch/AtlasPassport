package com.atlaspassport.app.ui.stamp

import android.graphics.Bitmap
import android.graphics.Canvas
import com.atlaspassport.app.core.storage.PhotoStorageManager
import com.atlaspassport.app.data.local.entity.PassportStampEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StampBitmapExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storageManager: PhotoStorageManager
) {
    /**
     * Renders [stamp] offscreen into a transparent 640x640 PNG inside filesDir/passport_stamps/.
     */
    suspend fun exportAndSave(
        stamp: PassportStampEntity,
        sizePx: Int = 640
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            StampRenderer.drawStamp(canvas, context, stamp, sizePx.toFloat())
            val outFile = File(storageManager.stampsDir, "${stamp.placeId}_${stamp.specialtyType.name.lowercase()}.png")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
            }
            bitmap.recycle()
            outFile.absolutePath
        }.getOrNull()
    }
}
