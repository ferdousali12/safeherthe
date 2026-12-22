package com.example.safeher.services

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

interface LocationProvider {
    suspend fun getCurrentLocation(): Location?
    fun getGoogleMapsUrl(lat: Double, lng: Double): String
}

class LocationService(private val context: Context) : LocationProvider {
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    override suspend fun getCurrentLocation(): Location? {
        val request = CancellationTokenSource()
        val fresh = try {
            withTimeoutOrNull(5000) {
                fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, request.token).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            request.cancel()
        }
        if (fresh != null) return fresh

        return try {
            withTimeoutOrNull(1000) { fusedLocationClient.lastLocation.await() }?.takeIf {
                val ageNanos = SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos
                ageNanos in 0L..60_000_000_000L
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override fun getGoogleMapsUrl(lat: Double, lng: Double): String {
        return "https://maps.google.com/?q=$lat,$lng"
    }
}
