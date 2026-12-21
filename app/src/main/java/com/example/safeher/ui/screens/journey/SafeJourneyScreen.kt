package com.example.safeher.ui.screens.journey

import android.widget.Toast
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.safeher.components.SafeHerButton
import com.example.safeher.components.OpenStreetMapCard
import com.example.safeher.components.SafeHerTextField
import com.example.safeher.presentation.journey.JourneyViewModel
import com.example.safeher.services.LocationService
import com.example.safeher.ui.theme.EmergencyRed
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeJourneyScreen(
    onBack: () -> Unit,
    viewModel: JourneyViewModel = viewModel()
) {
    val context = LocalContext.current
    val journeyState by viewModel.journeyState.collectAsState()
    val destination by viewModel.destination.collectAsState()
    val unsafePerson by viewModel.unsafePerson.collectAsState()
    val timerSeconds by viewModel.timerSecondsRemaining.collectAsState()
    val countdownSeconds by viewModel.countdownSeconds.collectAsState()
    val backupPhone by viewModel.backupPhone.collectAsState()

    var destInput by remember { mutableStateOf("") }
    var durationInput by remember { mutableStateOf("30") }
    var unsafeNoteInput by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    var currentLat by remember { mutableDoubleStateOf(0.0) }
    var currentLng by remember { mutableDoubleStateOf(0.0) }
    var isLocLoading by remember { mutableStateOf(false) }

    val fetchLocation = {
        isLocLoading = true
        MainScope().launch {
            val locService = LocationService(context)
            val loc = locService.getCurrentLocation()
            if (loc != null) {
                currentLat = loc.latitude
                currentLng = loc.longitude
            }
            isLocLoading = false
        }
    }

    LaunchedEffect(Unit) {
        fetchLocation()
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
                    if (journeyState == JourneyViewModel.JourneyState.UNSAFE || journeyState == JourneyViewModel.JourneyState.EXPIRED)
                        EmergencyRed.copy(alpha = 0.1f)
                    else
                        MaterialTheme.colorScheme.background
                )
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (journeyState) {
                JourneyViewModel.JourneyState.IDLE -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text("Start Safe Journey", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                            SafeHerTextField(value = destInput, onValueChange = { destInput = it; showError = false }, label = "Destination (e.g. Home)")
                            SafeHerTextField(value = durationInput, onValueChange = { durationInput = it }, label = "Expected Duration (minutes)")
                            SafeHerTextField(value = unsafeNoteInput, onValueChange = { unsafeNoteInput = it }, label = "Person you feel unsafe about (optional)")

                            if (showError) {
                                Text(
                                    text = "Please enter a valid destination.",
                                    color = EmergencyRed,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            SafeHerButton(
                                text = "Start Journey",
                                onClick = {
                                    if (destInput.isBlank()) {
                                        showError = true
                                        Toast.makeText(context, "Please enter a destination", Toast.LENGTH_SHORT).show()
                                    } else {
                                        val duration = durationInput.toIntOrNull() ?: 30
                                        viewModel.startJourney(context, destInput, duration, unsafeNoteInput)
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

                JourneyViewModel.JourneyState.RUNNING -> {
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
                                    onClick = { viewModel.stopSirenAndEndJourney(context) },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("I'm Safe (End)")
                                }

                                Button(
                                    onClick = { viewModel.triggerUnsafe(context) },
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
                        title = "Live Journey Tracking",
                        isLoading = isLocLoading,
                        onRefreshLocation = { fetchLocation() }
                    )
                }

                JourneyViewModel.JourneyState.COUNTDOWN -> {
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
                            onClick = { viewModel.cancelCountdown(context) },
                            isDestructive = false
                        )
                    }
                }

                JourneyViewModel.JourneyState.EXPIRED, JourneyViewModel.JourneyState.UNSAFE -> {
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
                                text = if (journeyState == JourneyViewModel.JourneyState.EXPIRED) "Timer Expired! Emergency Triggered" else "EMERGENCY: I Feel Unsafe!",
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Siren is active, primary contact called, and location SMS is prepared.",
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )

                            if (!backupPhone.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = { viewModel.callBackupContact(context) },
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
                                onClick = { viewModel.stopSirenAndEndJourney(context) },
                                isDestructive = true
                            )
                        }
                    }
                }
            }
        }
    }
}
