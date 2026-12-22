package com.example.safeher.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.example.safeher.services.LocationService
import kotlinx.coroutines.launch

@Composable
fun JourneyLocationCard(demo: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val permissions = remember {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    var latitude by remember(demo) { mutableStateOf<Double?>(null) }
    var longitude by remember(demo) { mutableStateOf<Double?>(null) }
    var loading by remember(demo) { mutableStateOf(false) }
    var permissionNeeded by remember(demo) { mutableStateOf(false) }

    fun hasPermission() = permissions.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    val refresh = {
        if (!loading && !demo) {
            loading = true
            scope.launch {
                try {
                    val location = LocationService(context).getCurrentLocation()
                    latitude = location?.latitude
                    longitude = location?.longitude
                } finally {
                    loading = false
                }
            }
        }
    }
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasPermission()) refresh() else permissionNeeded = true
    }

    LaunchedEffect(demo) {
        if (!demo && hasPermission()) refresh()
    }

    OpenStreetMapCard(
        latitude = if (demo) 31.5204 else latitude,
        longitude = if (demo) 74.3587 else longitude,
        title = if (demo) "Journey map · Demo location" else "Journey map",
        isLoading = loading,
        showRefresh = !demo,
        unavailableMessage = if (permissionNeeded || (!demo && !hasPermission())) {
            "Allow location access to see your position."
        } else "Location unavailable. Tap refresh to try again.",
        onRefreshLocation = {
            if (hasPermission()) refresh() else permissionRequest.launch(permissions)
        }
    )
}
