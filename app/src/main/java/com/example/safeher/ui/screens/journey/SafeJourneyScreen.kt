package com.example.safeher.ui.screens.journey

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.safeher.components.SafeHerButton
import com.example.safeher.components.OpenStreetMapCard
import com.example.safeher.components.SafeHerTextField
import com.example.safeher.presentation.journey.JourneySession
import com.example.safeher.services.EmergencyService
import com.example.safeher.services.LocationService
import com.example.safeher.ui.theme.EmergencyRed
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeJourneyScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val session = EmergencyService.journey
    val scope = rememberCoroutineScope()
    val journeyState by session.journeyState.collectAsState()
    val destination by session.destination.collectAsState()
    val unsafePerson by session.unsafePerson.collectAsState()
    val timerSeconds by session.timerSecondsRemaining.collectAsState()
    val countdownSeconds by session.countdownSeconds.collectAsState()
    val backupPhone by session.backupPhone.collectAsState()
    val dispatchStatus by session.dispatchStatus.collectAsState()

    var destInput by remember { mutableStateOf("") }
    var durationInput by remember { mutableStateOf("30") }
    var unsafeNoteInput by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    var currentLat by remember { mutableStateOf<Double?>(null) }
    var currentLng by remember { mutableStateOf<Double?>(null) }
    var isLocLoading by remember { mutableStateOf(false) }

    val fetchLocation = {
        isLocLoading = true
        scope.launch {
            val locService = LocationService(context)
            val loc = locService.getCurrentLocation()
            currentLat = loc?.latitude
            currentLng = loc?.longitude
            isLocLoading = false
        }
    }

    LaunchedEffect(Unit) {
        fetchLocation()
    }

    val startPermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val duration = durationInput.toIntOrNull() ?: return@rememberLauncherForActivityResult
        if (!EmergencyService.startJourney(context, destInput.trim(), duration, unsafeNoteInput.trim())) {
            Toast.makeText(context, "Could not start the journey timer", Toast.LENGTH_LONG).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Safe Journey & Background Protection") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(
                    if (journeyState == JourneySession.JourneyState.UNSAFE)
                        EmergencyRed.copy(alpha = 0.1f)
                    else
                        MaterialTheme.colorScheme.background
                )
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (journeyState) {
                JourneySession.JourneyState.IDLE -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text("Start Safe Journey", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                            SafeHerTextField(value = destInput, onValueChange = { destInput = it; error = null }, label = "Destination (e.g. Home)")
                            SafeHerTextField(value = durationInput, onValueChange = { durationInput = it }, label = "Expected Duration (minutes)")
                            SafeHerTextField(value = unsafeNoteInput, onValueChange = { unsafeNoteInput = it }, label = "Person you feel unsafe about (optional)")

                            if (error != null) {
                                Text(
                                    text = error.orEmpty(),
                                    color = EmergencyRed,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            SafeHerButton(
                                text = "Start Journey",
                                onClick = {
                                    val duration = durationInput.toIntOrNull()
                                    when {
                                        destInput.isBlank() -> error = "Enter a destination."
                                        duration == null || duration !in 1..EmergencyService.MAX_JOURNEY_MINUTES ->
                                            error = "Enter a duration from 1 to 1440 minutes."
                                        else -> startPermissions.launch(buildList {
                                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                            add(Manifest.permission.CALL_PHONE)
                                            add(Manifest.permission.SEND_SMS)
                                            if (android.os.Build.VERSION.SDK_INT >= 33) {
                                                add(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        }.toTypedArray())
                                    }
                                }
                            )
                        }
                    }

                    // Live Location Map preview in Idle state
                    OpenStreetMapCard(
                        latitude = currentLat,
                        longitude = currentLng,
                        title = "Your Current Location",
                        isLoading = isLocLoading,
                        onRefreshLocation = { fetchLocation() }
                    )
                }

                JourneySession.JourneyState.RUNNING -> {
                    val mins = timerSeconds / 60
                    val secs = timerSeconds % 60
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text("Journey in Progress", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
                            Text(text = "Destination: $destination", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            if (unsafePerson.isNotBlank()) {
                                Text(text = "Unsafe note: $unsafePerson", fontSize = 14.sp, color = EmergencyRed)
                            }

                            Text(
                                text = "%02d:%02d".format(mins, secs),
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = { session.stopSirenAndEndJourney() },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("I'm Safe (End)")
                                }

                                Button(
                                    onClick = { session.triggerUnsafe(context) },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("I Feel Unsafe")
                                }
                            }
                        }
                    }

                    // Live Journey Tracking Map
                    OpenStreetMapCard(
                        latitude = currentLat,
                        longitude = currentLng,
                        title = "Journey Location Preview",
                        isLoading = isLocLoading,
                        onRefreshLocation = { fetchLocation() }
                    )
                }

                JourneySession.JourneyState.COUNTDOWN -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Alerting in $countdownSeconds seconds...",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = EmergencyRed
                        )
                        Text("Siren sounding. Tap Cancel if you are safe.")
                        Spacer(modifier = Modifier.height(12.dp))
                        SafeHerButton(
                            text = "CANCEL ACCIDENTAL ALARM",
                            onClick = { session.cancelCountdown(context) },
                            isDestructive = false
                        )
                    }
                }

                JourneySession.JourneyState.UNSAFE -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "Journey emergency",
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = dispatchStatus.ifBlank { "Contacting your trusted contacts…" },
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )

                            if (!backupPhone.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = { session.callBackupContact(context) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Call Backup Contact")
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            SafeHerButton(
                                text = "STOP SIREN & END EMERGENCY",
                                onClick = { session.stopSirenAndEndJourney() },
                                isDestructive = true
                            )
                        }
                    }
                }
            }
        }
    }
}
