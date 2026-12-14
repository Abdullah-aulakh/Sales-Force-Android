package com.example.salesforce.core.location

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingClient
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices

class GeofenceManager(private val context: Context) {

    private val geofencingClient: GeofencingClient =
        LocationServices.getGeofencingClient(context)

    private val pendingIntent: PendingIntent by lazy {
        val intent = Intent(context, GeofenceBroadcastReceiver::class.java)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        PendingIntent.getBroadcast(context, 0, intent, flags)
    }

    fun addOfficeGeofence(
        geofenceId: String = "OFFICE_GEOFENCE",
        latitude: Double,
        longitude: Double,
        radiusInMeters: Float = 100f,
        dwellDelayMillis: Int = 30000, // 30 seconds
    ) {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w("GeofenceManager", "Cannot add geofence: FINE_LOCATION permission missing.")
            return
        }

        val geofence = Geofence.Builder()
            .setRequestId(geofenceId)
            .setCircularRegion(latitude, longitude, radiusInMeters)
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(
                Geofence.GEOFENCE_TRANSITION_ENTER or
                    Geofence.GEOFENCE_TRANSITION_EXIT or
                    Geofence.GEOFENCE_TRANSITION_DWELL,
            )
            .setLoiteringDelay(dwellDelayMillis)
            .build()

        val request = GeofencingRequest.Builder()
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER or GeofencingRequest.INITIAL_TRIGGER_DWELL)
            .addGeofence(geofence)
            .build()

        geofencingClient.addGeofences(request, pendingIntent)
            .addOnSuccessListener {
                Log.d("GeofenceManager", "Geofence '$geofenceId' added successfully (Lat=$latitude, Lng=$longitude, Radius=${radiusInMeters}m).")
            }
            .addOnFailureListener { e ->
                Log.e("GeofenceManager", "Failed to add geofence '$geofenceId'", e)
            }
    }

    fun removeOfficeGeofence(geofenceId: String = "OFFICE_GEOFENCE") {
        geofencingClient.removeGeofences(listOf(geofenceId))
            .addOnSuccessListener {
                Log.d("GeofenceManager", "Geofence '$geofenceId' removed successfully.")
            }
            .addOnFailureListener { e ->
                Log.e("GeofenceManager", "Failed to remove geofence '$geofenceId'", e)
            }
    }
}
