package com.example.safeher.services

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

interface LocationProvider {
    suspend fun getCurrentLocation(): Location?
    fun getGoogleMapsUrl(lat: Double, lng: Double): String
}

class LocationService(private val context: Context) : LocationProvider {
    private val manager = context.getSystemService(LocationManager::class.java)

    val hasPermission: Boolean
        get() = hasPrecisePermission || isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)

    val isLocationEnabled: Boolean
        get() = manager?.let(LocationManagerCompat::isLocationEnabled) == true

    private val hasPrecisePermission: Boolean
        get() = isGranted(Manifest.permission.ACCESS_FINE_LOCATION)

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    // Emergency messages have a shorter wait than an interactive map refresh.
    override suspend fun getCurrentLocation(): Location? = findLocation(6000L)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeMapLocations(): Flow<Location> = merge(androidMapUpdates(), fusedMapUpdates())

    @SuppressLint("MissingPermission")
    private fun androidMapUpdates(): Flow<Location> = callbackFlow {
        val locationManager = manager
        if (locationManager == null || !hasPermission || !isLocationEnabled) {
            close()
            return@callbackFlow
        }

        val providers = buildList {
            add(LocationManager.NETWORK_PROVIDER)
            if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
            if (hasPrecisePermission) add(LocationManager.GPS_PROVIDER)
        }.filter { it in locationManager.getProviders(true) }
        if (providers.isEmpty()) {
            close()
            return@callbackFlow
        }

        val listener = LocationListenerCompat { fix -> trySend(fix) }
        val request = LocationRequestCompat.Builder(3000L).setMinUpdateIntervalMillis(1000L).build()
        for (provider in providers) {
            try {
                locationManager.getLastKnownLocation(provider)?.takeIf(::isRecent)?.let { trySend(it) }
                LocationManagerCompat.requestLocationUpdates(
                    locationManager, provider, request, ContextCompat.getMainExecutor(context), listener
                )
            } catch (_: SecurityException) {
                // Android may revoke permission while the map is open.
            } catch (_: IllegalArgumentException) {
                // Continue with the providers available on this device.
            }
        }
        awaitClose { runCatching { LocationManagerCompat.removeUpdates(locationManager, listener) } }
    }

    @SuppressLint("MissingPermission")
    private fun fusedMapUpdates(): Flow<Location> = callbackFlow {
        if (!hasPermission || !isLocationEnabled) {
            close()
            return@callbackFlow
        }
        val client = try {
            LocationServices.getFusedLocationProviderClient(context)
        } catch (_: RuntimeException) {
            close()
            return@callbackFlow
        }
        val priority = if (hasPrecisePermission) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
        val request = LocationRequest.Builder(priority, 3000L)
            .setMinUpdateIntervalMillis(1000L)
            .setMaxUpdateAgeMillis(60_000L)
            .setWaitForAccurateLocation(false)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(it) }
            }
        }
        try {
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
                .addOnFailureListener { close() }
        } catch (_: SecurityException) {
            close()
        }
        awaitClose { runCatching { client.removeLocationUpdates(callback) } }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun findLocation(timeoutMillis: Long): Location? {
        if (!hasPermission || !isLocationEnabled) return null
        val sources = buildList {
            add(flow { emit(fusedLocation(timeoutMillis)) })
            val locationManager = manager ?: return@buildList
            if (LocationManager.NETWORK_PROVIDER in locationManager.getProviders(true)) {
                add(flow { emit(nativeLocation(locationManager, LocationManager.NETWORK_PROVIDER)) })
            }
            if (hasPrecisePermission && LocationManager.GPS_PROVIDER in locationManager.getProviders(true)) {
                add(flow { emit(nativeLocation(locationManager, LocationManager.GPS_PROVIDER)) })
            }
        }
        return withTimeoutOrNull(timeoutMillis) {
            sources.merge().filterNotNull().firstOrNull()
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fusedLocation(timeoutMillis: Long): Location? {
        val cancellation = CancellationTokenSource()
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val request = CurrentLocationRequest.Builder()
                .setPriority(if (hasPrecisePermission) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY)
                .setDurationMillis(timeoutMillis)
                .setMaxUpdateAgeMillis(60_000L)
                .build()
            client.getCurrentLocation(request, cancellation.token).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            cancellation.cancel()
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun nativeLocation(manager: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { continuation ->
            val cancellation = CancellationSignal()
            continuation.invokeOnCancellation { cancellation.cancel() }
            try {
                val recent = manager.getLastKnownLocation(provider)?.takeIf(::isRecent)
                if (recent != null) {
                    continuation.resume(recent)
                } else {
                    LocationManagerCompat.getCurrentLocation(
                        manager, provider, cancellation, ContextCompat.getMainExecutor(context)
                    ) { location -> continuation.resume(location) }
                }
            } catch (_: SecurityException) {
                continuation.resume(null)
            } catch (_: IllegalArgumentException) {
                continuation.resume(null)
            }
        }

    private fun isRecent(location: Location): Boolean =
        SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos in 0L..60_000_000_000L

    override fun getGoogleMapsUrl(lat: Double, lng: Double): String =
        "https://maps.google.com/?q=$lat,$lng"
}
