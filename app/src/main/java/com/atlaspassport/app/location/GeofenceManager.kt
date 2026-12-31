package com.atlaspassport.app.location

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.atlaspassport.app.core.common.GeoMath
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingClient
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GeofenceManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val geofencingClient: GeofencingClient = LocationServices.getGeofencingClient(context)

    private val geofencePendingIntent: PendingIntent by lazy {
        val intent = Intent(context, GeofenceBroadcastReceiver::class.java)
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
    }

    @SuppressLint("MissingPermission")
    fun registerGeofenceForPlace(
        place: TravelPlaceEntity,
        radiusMeters: Float = GeoMath.DEFAULT_GEOFENCE_RADIUS_METERS
    ): Boolean {
        if (!LocationPermissionHelper.hasFineLocation(context)) return false

        val geofence = Geofence.Builder()
            .setRequestId(place.id)
            .setCircularRegion(place.latitude, place.longitude, radiusMeters)
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER)
            .build()

        val request = GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
            .addGeofence(geofence)
            .build()

        return runCatching {
            geofencingClient.addGeofences(request, geofencePendingIntent)
            true
        }.getOrDefault(false)
    }

    fun removeGeofence(placeId: String) {
        runCatching {
            geofencingClient.removeGeofences(listOf(placeId))
        }
    }

    companion object {
        private const val REQUEST_CODE = 7701
    }
}
