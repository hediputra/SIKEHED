package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.util.Log
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import kotlin.math.*

/**
 * Service for capturing real device coordinates and validating them
 * against the village officer attendance geofence boundary.
 */
class GeolocationService(private val context: Context) {

    private val TAG = "GeolocationService"

    // Target office center coordinate (Kantor Kepala Desa)
    val officeLat = -6.2088
    val officeLng = 106.8456
    val maxRadiusMeters = 100.0

    private val fusedLocationClient: FusedLocationProviderClient by lazy {
        LocationServices.getFusedLocationProviderClient(context)
    }

    /**
     * Checks whether GPS or Network location providers are active.
     */
    fun isLocationProviderEnabled(): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        return locationManager?.run {
            isProviderEnabled(LocationManager.GPS_PROVIDER) || isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        } ?: false
    }

    /**
     * Request the current real GPS coordinate from FusedLocationProviderClient with high precision.
     * Uses coroutines to suspend until a fresh location is obtained.
     */
    @SuppressLint("MissingPermission")
    suspend fun getCurrentCoordinate(): Result<Pair<Double, Double>> {
        if (!isLocationProviderEnabled()) {
            return Result.failure(Exception("GPS / Layanan Lokasi dinonaktifkan di perangkat Anda."))
        }

        return try {
            val cts = CancellationTokenSource()
            // Request fresh high priority position to avoid stale cached location
            val location = fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                cts.token
            ).await()

            if (location != null) {
                Log.d(TAG, "Successfully captured real GPS Coordinate: Lattitude ${location.latitude}, Longitude ${location.longitude}")
                Result.success(Pair(location.latitude, location.longitude))
            } else {
                // Fall back to last known location if getCurrentLocation returned null
                val lastKnown = fusedLocationClient.lastLocation.await()
                if (lastKnown != null) {
                    Log.d(TAG, "Using fallback last known GPS Coordinate: Lattitude ${lastKnown.latitude}, Longitude ${lastKnown.longitude}")
                    Result.success(Pair(lastKnown.latitude, lastKnown.longitude))
                } else {
                    Result.failure(Exception("Gagal mendeteksi koordinat lokasi saat ini."))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error obtaining device geolocation: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Calculate absolute distance from user coordinate to the Village Office using the Haversine formula
     * for exact compatibility and verification.
     */
    fun calculateDistanceToOffice(userLat: Double, userLng: Double): Double {
        val r = 6371e3 // Earth's planetary radius in meters
        val phi1 = Math.toRadians(userLat)
        val phi2 = Math.toRadians(officeLat)
        val deltaPhi = Math.toRadians(officeLat - userLat)
        val deltaLambda = Math.toRadians(officeLng - userLng)

        val a = sin(deltaPhi / 2).pow(2) + cos(phi1) * cos(phi2) * sin(deltaLambda / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    /**
     * Validate whether the coordinate is within permitted geofenced boundary limit.
     */
    fun isWithinOfficeBoundaries(userLat: Double, userLng: Double): Boolean {
        val distance = calculateDistanceToOffice(userLat, userLng)
        return distance <= maxRadiusMeters
    }
}
