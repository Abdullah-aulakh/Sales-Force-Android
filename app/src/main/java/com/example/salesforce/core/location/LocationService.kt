package com.example.salesforce.core.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume

data class LocationDetails(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val address: String? = null,
)

class LocationService(private val context: Context) {

    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    fun hasLocationPermission(): Boolean {
        val fineLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        val coarseLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        return fineLocation || coarseLocation
    }

    fun isGpsEnabled(): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        return locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
            locationManager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
    }

    fun calculateDistanceMeters(
        startLat: Double,
        startLng: Double,
        endLat: Double,
        endLng: Double,
    ): Float {
        val results = FloatArray(1)
        Location.distanceBetween(startLat, startLng, endLat, endLng, results)
        return results[0]
    }

    suspend fun getCurrentLocation(): LocationDetails? {
        if (!hasLocationPermission()) {
            Log.w("LocationService", "Location permission missing.")
            return null
        }

        return try {
            val cancellationTokenSource = CancellationTokenSource()
            val locationTask = fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                cancellationTokenSource.token,
            )

            var location: Location? = awaitTask(locationTask)
            if (location == null) {
                location = awaitTask(fusedLocationClient.lastLocation)
            }

            if (location != null) {
                val address = getAddressFromLocation(location.latitude, location.longitude)
                Log.d(
                    "LocationService",
                    "Fetched Location: Lat=${location.latitude}, Lng=${location.longitude}, Accuracy=${location.accuracy}m, Address=$address",
                )
                LocationDetails(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracy = location.accuracy,
                    address = address,
                )
            } else {
                Log.w("LocationService", "Location is null.")
                null
            }
        } catch (e: Exception) {
            Log.e("LocationService", "Error retrieving current location", e)
            null
        }
    }

    @Suppress("DEPRECATION")
    fun getAddressFromLocation(latitude: Double, longitude: Double): String? {
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                var addressResult: String? = null
                geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                    if (addresses.isNotEmpty()) {
                        val addr = addresses[0]
                        addressResult = addr.getAddressLine(0) ?: "${addr.locality}, ${addr.countryName}"
                    }
                }
                addressResult
            } else {
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                if (!addresses.isNullOrEmpty()) {
                    val addr = addresses[0]
                    addr.getAddressLine(0) ?: "${addr.locality}, ${addr.countryName}"
                } else null
            }
        } catch (e: Exception) {
            Log.e("LocationService", "Geocoder failed for lat=$latitude, lng=$longitude", e)
            null
        }
    }

    private suspend fun <T> awaitTask(task: Task<T>): T? = suspendCancellableCoroutine { continuation ->
        task.addOnSuccessListener { result ->
            if (continuation.isActive) continuation.resume(result)
        }.addOnFailureListener {
            if (continuation.isActive) continuation.resume(null)
        }
    }
}
