package com.atlaspassport.app.workers

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import com.atlaspassport.app.MainActivity
import com.atlaspassport.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        ensureChannels()
    }

    fun ensureChannels() {
        val downloadChannel = NotificationChannel(
            CHANNEL_DOWNLOAD,
            context.getString(R.string.channel_download_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_download_desc)
            setShowBadge(false)
        }
        val stampChannel = NotificationChannel(
            CHANNEL_STAMPS,
            context.getString(R.string.channel_stamp_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.channel_stamp_desc)
        }
        manager.createNotificationChannel(downloadChannel)
        manager.createNotificationChannel(stampChannel)
    }

    fun buildDownloadNotification(
        placeName: String,
        stageText: String,
        progress: Int
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_DOWNLOAD)
            .setSmallIcon(R.drawable.ic_place_unvisited_badge)
            .setContentTitle("Caching $placeName offline")
            .setContentText(stageText)
            .setProgress(100, progress.coerceIn(0, 100), progress <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .build()
    }

    fun createDownloadForegroundInfo(
        notificationId: Int,
        placeName: String,
        stageText: String,
        progress: Int
    ): ForegroundInfo {
        val notification = buildDownloadNotification(placeName, stageText, progress)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    fun notifyPackReady(placeName: String, poiCount: Int, mapTilesReady: Boolean) {
        val tileStatus = if (mapTilesReady) "Offline map pack" else "Guide & POIs (map tiles retry later)"
        val notification = NotificationCompat.Builder(context, CHANNEL_DOWNLOAD)
            .setSmallIcon(R.drawable.ic_place_visited_badge)
            .setContentTitle("$placeName is offline ready")
            .setContentText("$tileStatus · $poiCount local POIs cached")
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(placeName.hashCode(), notification) }
    }

    fun notifyStampUnlocked(placeName: String, specialtyLabel: String) {
        val openIntent = PendingIntent.getActivity(
            context,
            placeName.hashCode(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_STAMPS)
            .setSmallIcon(R.drawable.ic_place_visited_badge)
            .setContentTitle("Passport Stamp Unlocked: $placeName")
            .setContentText("New seal earned — $specialtyLabel")
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        runCatching { manager.notify(STAMP_NOTIF_BASE + (placeName.hashCode() and 0x0FFF), notification) }
    }

    companion object {
        const val CHANNEL_DOWNLOAD = "atlas_offline_downloads"
        const val CHANNEL_STAMPS = "atlas_passport_stamps"
        private const val STAMP_NOTIF_BASE = 4200
    }
}
