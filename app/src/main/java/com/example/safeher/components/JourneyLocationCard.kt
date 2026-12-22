package com.example.safeher.components

import android.Manifest
import android.content.Intent
import android.location.Location
import android.net.Uri
import android.provider.Settings
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import com.example.safeher.services.LocationService
import kotlinx.coroutines.launch

@Composable
fun JourneyLocationCard(demo: Boolean) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val service = remember(context) { LocationService(context) }
    var location by remember(demo) { mutableStateOf<Location?>(null) }
    var loading by remember(demo) { mutableStateOf(false) }
    var permitted by remember(demo) { mutableStateOf(service.hasPermission) }
    var enabled by remember(demo) { mutableStateOf(service.isLocationEnabled) }
    var permissionDenied by remember(demo) { mutableStateOf(false) }

    var request by remember(demo) { mutableIntStateOf(0) }

    fun refresh() {
        request++
    }

    LaunchedEffect(service, demo, request, lifecycle) {
        if (demo) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            permitted = service.hasPermission
            enabled = service.isLocationEnabled
            if (!permitted || !enabled) {
                location = null
                loading = false
                return@repeatOnLifecycle
            }
            permissionDenied = false
            location = location?.takeIf {
                SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos in 0L..60_000_000_000L
            }
            loading = location == null
            val waitIndicator = launch {
                delay(25_000L)
                loading = false
            }
            try {
                service.observeMapLocations().collect { fix ->
                    val previous = location
                    if (previous == null || fix.elapsedRealtimeNanos >= previous.elapsedRealtimeNanos) {
                        location = fix
                        loading = false
                        waitIndicator.cancel()
                    }
                }
            } finally {
                waitIndicator.cancel()
                loading = false
            }
        }
    }

    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionDenied = !service.hasPermission
        refresh()
    }

    val status = when {
        demo -> "Demo location"
        !permitted -> "Allow location access to show your position."
        !enabled -> "Turn on your phone’s location to show your position."
        loading -> "Finding your location…"
        location == null -> "No location fix yet. SafeHer is still waiting for your phone."
        else -> "Lat: %.4f, Lng: %.4f".format(location?.latitude, location?.longitude)
    }
    val action = when {
        demo -> null
        !permitted && permissionDenied -> "App permissions"
        !permitted -> "Allow location"
        !enabled -> "Open location settings"
        else -> null
    }
    val refreshOrResolve = {
        when {
            !service.hasPermission && permissionDenied -> {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
            }
            !service.hasPermission -> permissionRequest.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
            !service.isLocationEnabled -> context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            else -> refresh()
        }
    }

    OpenStreetMapCard(
        latitude = if (demo) 31.5204 else location?.latitude,
        longitude = if (demo) 74.3587 else location?.longitude,
        status = status,
        isLoading = loading,
        actionLabel = action,
        showRefresh = !demo,
        onRefreshLocation = refreshOrResolve
    )
}
