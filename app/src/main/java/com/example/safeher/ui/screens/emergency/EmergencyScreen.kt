package com.example.safeher.ui.screens.emergency

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.safeher.R
import com.example.safeher.components.PermissionRationaleDialog
import com.example.safeher.components.SOSButton
import com.example.safeher.components.SafeHerButton
import com.example.safeher.data.model.Alert
import com.example.safeher.presentation.contacts.ContactsViewModel
import com.example.safeher.presentation.emergency.EmergencyViewModel
import com.example.safeher.services.LocationService
import com.example.safeher.services.PhoneCallService
import com.example.safeher.ui.theme.*
import com.example.safeher.utils.DemoManager
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmergencyScreen(
    onBack: () -> Unit,
    onManageContacts: () -> Unit,
    emergencyViewModel: EmergencyViewModel = viewModel(),
    contactsViewModel: ContactsViewModel = viewModel()
) {
    val context = LocalContext.current
    val isDemoMode by DemoManager.isDemoMode.collectAsState()

    val sosState by emergencyViewModel.sosState.collectAsState()
    val countdown by emergencyViewModel.countdown.collectAsState()
    val realHistory by emergencyViewModel.emergencyHistory.collectAsState()
    val demoHistory by DemoManager.demoAlerts.collectAsState()
    val history = if (isDemoMode) demoHistory else realHistory
    val dispatchStatus by emergencyViewModel.dispatchStatus.collectAsState()
    val sirenActive by emergencyViewModel.sirenActive.collectAsState()

    val realContacts by contactsViewModel.contacts.collectAsState()
    val demoContacts by DemoManager.demoContacts.collectAsState()
    val contacts = if (isDemoMode) demoContacts else realContacts

    var currentLat by remember { mutableStateOf<Double?>(null) }
    var currentLng by remember { mutableStateOf<Double?>(null) }
    var lastUpdatedTime by remember { mutableStateOf("Just now") }

    LaunchedEffect(Unit) {
        if (isDemoMode) return@LaunchedEffect
        val locService = LocationService(context)
        val loc = locService.getCurrentLocation()
        if (loc != null && loc.latitude != 0.0) {
            currentLat = loc.latitude
            currentLng = loc.longitude
            lastUpdatedTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
        }
    }

    var showPermissionRationale by remember { mutableStateOf(false) }
    var rationalePermissionName by remember { mutableStateOf("") }
    var rationaleText by remember { mutableStateOf("") }

    val multiPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        emergencyViewModel.startCountdown(context)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_safeher_logo),
                            contentDescription = "SafeHer Logo",
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Emergency SOS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        emergencyViewModel.cancelSOS(context)
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryPurple)
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(
                    if (sosState is EmergencyViewModel.SOSState.Active) EmergencyRed.copy(alpha = 0.12f)
                    else BackgroundLight
                )
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            // 1. Emergency Assistance Info Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                    modifier = Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(EmergencyRed.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = EmergencyRed)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Emergency Assistance Active", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                            Text("Tap SOS to trigger siren, GPS coordinates & auto-notify trusted contacts.", fontSize = 12.sp, color = TextSecondary)
                        }
                    }
                }
            }

            // 2. Large SOS Button Section
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (sosState) {
                        is EmergencyViewModel.SOSState.Idle -> {
                            SOSButton(
                                onClick = {
                                    if (isDemoMode) {
                                        emergencyViewModel.startCountdown(context)
                                        val simAlert = Alert(
                                            userId = DemoManager.demoUser.uid,
                                            latitude = currentLat,
                                            longitude = currentLng,
                                            timestamp = System.currentTimeMillis(),
                                            status = "Simulated SOS Alert"
                                        )
                                        DemoManager.addDemoAlert(simAlert)
                                    } else {
                                        val permissionsNeeded = mutableListOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                            Manifest.permission.CALL_PHONE,
                                            Manifest.permission.SEND_SMS
                                        )
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            permissionsNeeded.add(Manifest.permission.POST_NOTIFICATIONS)
                                        }

                                        val missingPermissions = permissionsNeeded.filter {
                                            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                                        }

                                        if (missingPermissions.isEmpty()) {
                                            emergencyViewModel.startCountdown(context)
                                        } else {
                                            rationalePermissionName = "Location & Emergency"
                                            rationaleText = "Allow SafeHer to call and text trusted contacts and include your location during SOS."
                                            showPermissionRationale = true
                                        }
                                    }
                                }
                            )
                        }
                        is EmergencyViewModel.SOSState.Countdown -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "SOS in $countdown seconds...",
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EmergencyRed
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                SafeHerButton(
                                    text = "CANCEL ACCIDENTAL SOS",
                                    onClick = { emergencyViewModel.cancelCountdown(context) },
                                    isDestructive = true
                                )
                            }
                        }
                        is EmergencyViewModel.SOSState.Active -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "EMERGENCY SOS ACTIVE!",
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EmergencyRed
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(dispatchStatus.ifBlank { "Contacting your trusted contacts…" }, fontSize = 13.sp, color = TextSecondary)
                                Spacer(modifier = Modifier.height(16.dp))
                                SafeHerButton(
                                    text = "End Emergency",
                                    onClick = { emergencyViewModel.cancelSOS(context) },
                                    isDestructive = true
                                )
                            }
                        }
                    }
                }
            }

            // 3. Siren Control Toggle Button
            item {
                OutlinedButton(
                    onClick = { emergencyViewModel.toggleSiren(context, !sirenActive) },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (sirenActive) EmergencyRed else PrimaryPurple
                    ),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (sirenActive) "Stop Emergency Siren" else "Sound Emergency Siren Only", fontWeight = FontWeight.Bold)
                }
            }

            // 4. Trusted Contact Call Section (Primary & Backup Cards)
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Trusted Contacts", Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    if (sosState is EmergencyViewModel.SOSState.Idle) {
                        TextButton(onClick = onManageContacts) { Text("Manage contacts") }
                    }
                }
            }

            item {
                if (contacts.isEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text("No trusted contacts saved. Add someone you can reach in an emergency.", modifier = Modifier.padding(16.dp), fontSize = 13.sp)
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        contacts.take(2).forEachIndexed { idx, contact ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                                modifier = Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(16.dp))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier.size(44.dp).background(LightPurple, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryPurple)
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(contact.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Surface(color = LightPurple, shape = RoundedCornerShape(8.dp)) {
                                                    Text(
                                                        text = if (idx == 0 || contact.isPreferred) "Primary" else "Backup",
                                                        color = PrimaryPurple,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(contact.phoneNumber, fontSize = 13.sp, color = TextSecondary)
                                        }
                                    }

                                    Button(
                                        enabled = !isDemoMode,
                                        onClick = { PhoneCallService().makeCall(context, contact.phoneNumber) },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple)
                                    ) {
                                        Icon(Icons.Default.Call, contentDescription = "Call", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Call", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Emergency Services Section (Police & Rescue Buttons)
            item {
                Text("Emergency Services", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        enabled = !isDemoMode,
                        onClick = { emergencyViewModel.callEmergencyNumber(context, "15") },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Police (15)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        enabled = !isDemoMode,
                        onClick = { emergencyViewModel.callEmergencyNumber(context, "1122") },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rescue (1122)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 6. Current Location Section
            item {
                Text("Current Location", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                    modifier = Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = PrimaryPurple)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("GPS Location Fix", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                        }
                        Text(if (currentLat == null || currentLng == null) "Location unavailable" else "Latitude: $currentLat, Longitude: $currentLng", fontSize = 13.sp, color = TextSecondary)
                        if (currentLat != null && currentLng != null) {
                            Text("Last updated: $lastUpdatedTime", fontSize = 12.sp, color = TextSecondary)
                        }

                        Button(
                            enabled = currentLat != null && currentLng != null,
                            onClick = {
                                val mapsUrl = "https://maps.google.com/?q=$currentLat,$currentLng"
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(mapsUrl))
                                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                try { context.startActivity(intent) } catch (_: Exception) {}
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SecondaryPurple),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("View on Google Maps", fontSize = 13.sp)
                        }
                    }
                }
            }

            // 7. Redesigned Emergency History Section
            item {
                Text("Emergency Alert History", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            }

            item {
                if (history.isEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text("No past emergency alerts recorded.", modifier = Modifier.padding(16.dp), fontSize = 13.sp, color = TextSecondary)
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        history.take(5).forEach { alert ->
                            val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(alert.timestamp))
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                                modifier = Modifier.fillMaxWidth().shadow(1.dp, RoundedCornerShape(12.dp))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(text = alert.status, fontWeight = FontWeight.Bold, color = EmergencyRed, fontSize = 14.sp)
                                        Surface(color = LightPurple, shape = RoundedCornerShape(6.dp)) {
                                            Text("SOS", color = PrimaryPurple, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(text = "Time: $dateStr", fontSize = 12.sp, color = TextSecondary)
                                    Text(text = if (alert.latitude == null || alert.longitude == null) "Location unavailable" else "Location: ${alert.latitude}, ${alert.longitude}", fontSize = 12.sp, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }

        if (showPermissionRationale) {
            PermissionRationaleDialog(
                permissionName = rationalePermissionName,
                rationaleText = rationaleText,
                onDismiss = { showPermissionRationale = false },
                onGrant = {
                    showPermissionRationale = false
                    val permissions = mutableListOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.CALL_PHONE,
                        Manifest.permission.SEND_SMS
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    multiPermissionLauncher.launch(permissions.toTypedArray())
                }
            )
        }
    }
}
