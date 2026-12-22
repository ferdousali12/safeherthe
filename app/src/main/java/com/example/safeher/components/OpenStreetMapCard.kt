package com.example.safeher.components

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.safeher.ui.theme.PrimaryPurple
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
fun OpenStreetMapCard(
    latitude: Double?,
    longitude: Double?,
    status: String,
    isLoading: Boolean,
    actionLabel: String?,
    showRefresh: Boolean,
    onRefreshLocation: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val point = if (latitude != null && longitude != null &&
        latitude in -90.0..90.0 && longitude in -180.0..180.0
    ) GeoPoint(latitude, longitude) else null
    val mapRef = remember { mutableStateOf<MapView?>(null) }
    val markerRef = remember { mutableStateOf<Marker?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapRef.value?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapRef.value?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = PrimaryPurple)
                Spacer(Modifier.width(8.dp))
                Text("Journey map", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (showRefresh) {
                    IconButton(onClick = onRefreshLocation, enabled = !isLoading) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh location", tint = PrimaryPurple)
                    }
                }
            }

            AndroidView(
                factory = { viewContext ->
                    val preferences = context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
                    Configuration.getInstance().load(context.applicationContext, preferences)
                    Configuration.getInstance().userAgentValue = "SafeHer/1.0 (+https://github.com/ferdousali12/safeherthe)"
                    MapView(viewContext).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(2.0)
                        // This is the center of the world view. Add a marker only for an actual fix.
                        controller.setCenter(GeoPoint(0.0, 0.0))
                        mapRef.value = this
                        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) onResume()
                    }
                },
                update = { map ->
                    val marker = markerRef.value
                    if (point == null) {
                        if (marker != null) {
                            map.overlays.remove(marker)
                            markerRef.value = null
                        }
                    } else if (marker == null) {
                        val newMarker = Marker(map).apply {
                            position = point
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            title = "Your location"
                        }
                        map.overlays.add(newMarker)
                        markerRef.value = newMarker
                        map.controller.setZoom(16.0)
                        map.controller.setCenter(point)
                    } else if (marker.position != point) {
                        marker.position = point
                        map.controller.setCenter(point)
                    }
                    map.invalidate()
                },
                onRelease = { map ->
                    map.onDetach()
                    mapRef.value = null
                    markerRef.value = null
                },
                modifier = Modifier.fillMaxWidth().height(200.dp)
                    .clip(RoundedCornerShape(12.dp)).testTag("journey-map-view")
            )

            if (isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (actionLabel != null) TextButton(onClick = onRefreshLocation) { Text(actionLabel) }
            Text("© OpenStreetMap contributors", style = MaterialTheme.typography.labelSmall)
        }
    }
}
