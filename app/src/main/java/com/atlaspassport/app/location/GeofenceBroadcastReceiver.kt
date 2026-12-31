package com.atlaspassport.app.location

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.atlaspassport.app.data.repository.StampRepository
import com.atlaspassport.app.domain.model.UnlockSource
import com.atlaspassport.app.ui.stamp.StampBitmapExporter
import com.atlaspassport.app.workers.NotificationHelper
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class GeofenceBroadcastReceiver : BroadcastReceiver() {

    @Inject
    lateinit var stampRepository: StampRepository

    @Inject
    lateinit var stampBitmapExporter: StampBitmapExporter

    @Inject
    lateinit var notificationHelper: NotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return
        if (event.geofenceTransition != Geofence.GEOFENCE_TRANSITION_ENTER) return

        val triggering = event.triggeringGeofences ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                for (geofence in triggering) {
                    val unlocked = stampRepository.unlockStampForPlace(
                        placeId = geofence.requestId,
                        source = UnlockSource.GEOFENCE,
                        bitmapPathProvider = { stamp -> stampBitmapExporter.exportAndSave(stamp) }
                    )
                    if (unlocked != null) {
                        notificationHelper.notifyStampUnlocked(
                            placeName = unlocked.placeName,
                            specialtyLabel = unlocked.specialtyLabel
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
