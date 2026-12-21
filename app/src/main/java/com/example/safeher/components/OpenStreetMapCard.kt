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
    latitude: Double,
    longitude: Double,
    title: String = "Current Location",
    isLoading: Boolean = false,
    modifier: Modifier = Modifier,
    onRefreshLocation: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Initialize OSMDroid configuration with a compliant, production-grade User-Agent
    remember(context) {
        val prefs = context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
        Configuration.getInstance().load(context, prefs)
        // Production User-Agent string adhering strictly to OSM Tile Usage Policy
        Configuration.getInstance().userAgentValue = "SafeHer/1.0 (Android OS; contact@safeher.app; https://safeher.app)"
        true
    }

    val hasValidLocation = latitude != 0.0 && longitude != 0.0

    Card(
        shape = RoundedCornerShape(16.dp),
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

                IconButton(onClick = onRefreshLocation, modifier = Modifier.size(32.dp)) {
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
                } else if (!hasValidLocation) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "GPS location unavailable.\nTap refresh button to fetch position.",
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
                                setMultiTouchControls(true)
                                controller.setZoom(16.0)
                                val point = GeoPoint(latitude, longitude)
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
                            val point = GeoPoint(latitude, longitude)

                            // Update existing marker position instead of recreating all overlays (preserves user pan & zoom)
                            val marker = markerRef.value
                            if (marker != null) {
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
                        modifier = Modifier.fillMaxSize()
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
                    text = if (hasValidLocation) "Lat: %.4f, Lng: %.4f".format(latitude, longitude) else "GPS Status: Waiting for fix",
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
