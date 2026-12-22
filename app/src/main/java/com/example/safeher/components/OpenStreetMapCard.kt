package com.example.safeher.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.safeher.ui.theme.*
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
fun OpenStreetMapCard(
    latitude: Double?,
    longitude: Double?,
    title: String = "Current Location",
    isLoading: Boolean = false,
    modifier: Modifier = Modifier,
    showRefresh: Boolean = true,
    unavailableMessage: String = "Location unavailable. Tap refresh to try again.",
    onRefreshLocation: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Initialize OSMDroid configuration with a compliant, production-grade User-Agent
    remember(context) {
        val prefs = context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
        Configuration.getInstance().load(context, prefs)
        // Identify the app and link to its repository in tile requests.
        Configuration.getInstance().userAgentValue = "SafeHer/1.0 (+https://github.com/ferdousali12/safeherthe)"
        true
    }

    val point = if (latitude != null && longitude != null &&
        latitude in -90.0..90.0 && longitude in -180.0..180.0
    ) GeoPoint(latitude, longitude) else null

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        modifier = modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = PrimaryPurple,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = TextPrimary
                    )
                }

                if (showRefresh) IconButton(onClick = onRefreshLocation, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh Location",
                        tint = PrimaryPurple,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Map Container Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(LightPurpleCard),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = PrimaryPurple)
                } else if (point == null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = unavailableMessage,
                            fontSize = 13.sp,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    val mapViewRef = remember { mutableStateOf<MapView?>(null) }
                    val markerRef = remember { mutableStateOf<Marker?>(null) }

                    // Lifecycle management for MapView
                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            when (event) {
                                Lifecycle.Event.ON_RESUME -> mapViewRef.value?.onResume()
                                Lifecycle.Event.ON_PAUSE -> mapViewRef.value?.onPause()
                                else -> {}
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose {
                            lifecycleOwner.lifecycle.removeObserver(observer)
                            mapViewRef.value?.onDetach()
                        }
                    }

                    AndroidView(
                        factory = { ctx ->
                            MapView(ctx).apply {
                                setTileSource(TileSourceFactory.MAPNIK)
                                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) onResume()
                                setMultiTouchControls(true)
                                controller.setZoom(16.0)
                                controller.setCenter(point)

                                val marker = Marker(this).apply {
                                    position = point
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                    setTitle("SafeHer Location")
                                    setSnippet("Lat: $latitude, Lng: $longitude")
                                }
                                overlays.add(marker)
                                markerRef.value = marker
                                mapViewRef.value = this
                            }
                        },
                        update = { mapView ->
                            mapViewRef.value = mapView

                            // Update existing marker position instead of recreating all overlays (preserves user pan & zoom)
                            val marker = markerRef.value
                            if (marker != null) {
                                if (marker.position != point) mapView.controller.setCenter(point)
                                marker.position = point
                                marker.setSnippet("Lat: $latitude, Lng: $longitude")
                            } else {
                                val newMarker = Marker(mapView).apply {
                                    position = point
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                    setTitle("SafeHer Location")
                                    setSnippet("Lat: $latitude, Lng: $longitude")
                                }
                                mapView.overlays.add(newMarker)
                                markerRef.value = newMarker
                            }
                            mapView.invalidate()
                        },
                        modifier = Modifier.fillMaxSize().testTag("journey-map-view")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Footer & OSM Attribution
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (point != null) "Lat: %.4f, Lng: %.4f".format(point.latitude, point.longitude) else "GPS Status: Waiting for fix",
                    fontSize = 11.sp,
                    color = TextSecondary
                )

                Text(
                    text = "© OpenStreetMap contributors",
                    fontSize = 10.sp,
                    color = TextSecondary
                )
            }
        }
    }
}
