package com.example.safeher.ui.screens.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.safeher.components.SafeHerButton
import com.example.safeher.components.SafeHerTextField
import com.example.safeher.presentation.auth.AuthViewModel
import com.example.safeher.presentation.contacts.ContactsViewModel
import com.example.safeher.presentation.profile.ProfileViewModel
import com.example.safeher.utils.DemoManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit,
    profileViewModel: ProfileViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel(),
    contactsViewModel: ContactsViewModel = viewModel()
) {
    val isDemoMode by DemoManager.isDemoMode.collectAsState()
    val realUser by profileViewModel.user.collectAsState()
    val user = if (isDemoMode) DemoManager.demoUser else realUser
    val contacts by contactsViewModel.contacts.collectAsState()
    val demoContacts by DemoManager.demoContacts.collectAsState()
    val activeContacts = if (isDemoMode) demoContacts else contacts

    var isEditing by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf(user?.fullName ?: "") }
    var phone by remember { mutableStateOf(user?.phoneNumber ?: "") }
    var bloodGroup by remember { mutableStateOf(user?.bloodGroup ?: "") }
    var allergies by remember { mutableStateOf(user?.allergies ?: "") }
    var medicalConditions by remember { mutableStateOf(user?.medicalConditions ?: "") }
    var medicalNotes by remember { mutableStateOf(user?.medicalNotes ?: "") }

    LaunchedEffect(user) {
        if (user != null) {
            fullName = user.fullName
            phone = user.phoneNumber
            bloodGroup = user.bloodGroup
            allergies = user.allergies
            medicalConditions = user.medicalConditions
            medicalNotes = user.medicalNotes
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isDemoMode) "Demo Profile & Medical Info" else "Personal & Emergency Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { isEditing = !isEditing }) {
                        Icon(if (isEditing) Icons.Default.Check else Icons.Default.Edit, contentDescription = "Edit Profile")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Personal Information Card
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Personal Information", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                        if (isEditing) {
                            SafeHerTextField(value = fullName, onValueChange = { fullName = it }, label = "Full Name")
                            SafeHerTextField(value = phone, onValueChange = { phone = it }, label = "Phone Number")
                        } else {
                            Text(text = "Name: ${user?.fullName ?: "N/A"} surfactant", fontWeight = FontWeight.Medium)
                            Text(text = "Email: ${user?.email ?: "N/A"}")
                            Text(text = "Phone: ${user?.phoneNumber ?: "N/A"}")
                        }
                    }
                }
            }

            // Medical Information Card
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Medical Information (Self-Reported)", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.error)
                        }
                        if (isEditing) {
                            SafeHerTextField(value = bloodGroup, onValueChange = { bloodGroup = it }, label = "Blood Group (e.g. O+, A-, B+)")
                            SafeHerTextField(value = allergies, onValueChange = { allergies = it }, label = "Allergies")
                            SafeHerTextField(value = medicalConditions, onValueChange = { medicalConditions = it }, label = "Medical Conditions")
                            SafeHerTextField(value = medicalNotes, onValueChange = { medicalNotes = it }, label = "Important Medical Notes")
                        } else {
                            Text(text = "Blood Group: ${user?.bloodGroup.takeIf { !it.isNullOrBlank() } ?: "Not specified"}", fontWeight = FontWeight.Bold)
                            Text(text = "Allergies: ${user?.allergies.takeIf { !it.isNullOrBlank() } ?: "None"}")
                            Text(text = "Medical Conditions: ${user?.medicalConditions.takeIf { !it.isNullOrBlank() } ?: "None"}")
                            Text(text = "Medical Notes: ${user?.medicalNotes.takeIf { !it.isNullOrBlank() } ?: "None"}")
                        }
                    }
                }
            }

            // Trusted Contacts Summary Card
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Emergency Contacts", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                        if (activeContacts.isEmpty()) {
                            Text("No emergency contacts saved.")
                        } else {
                            activeContacts.forEach { contact ->
                                Text(text = "${if (contact.isPreferred) "Primary" else "Backup"}: ${contact.name} (${contact.phoneNumber})", fontSize = 14.sp)
                            }
                        }
                    }
                }
            }

            if (isEditing) {
                item {
                    SafeHerButton(
                        text = "Save Profile Changes",
                        onClick = {
                            if (user != null) {
                                val updated = user.copy(
                                    fullName = fullName,
                                    phoneNumber = phone,
                                    bloodGroup = bloodGroup,
                                    allergies = allergies,
                                    medicalConditions = medicalConditions,
                                    medicalNotes = medicalNotes
                                )
                                profileViewModel.updateProfile(updated) {
                                    isEditing = false
                                }
                            }
                        }
                    )
                }
            }

            // Log Out Button
            item {
                Spacer(modifier = Modifier.height(8.dp))
                SafeHerButton(
                    text = if (isDemoMode) "Exit Demo Mode" else "Log Out",
                    onClick = {
                        if (isDemoMode) {
                            DemoManager.setDemoMode(false)
                            onLogout()
                        } else {
                            authViewModel.logout(onLogout)
                        }
                    },
                    isDestructive = true
                )
            }
        }
    }
}
