package com.example.safeher.ui.screens.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.safeher.components.SafeHerButton
import com.example.safeher.components.SafeHerTextField
import com.example.safeher.data.model.User
import com.example.safeher.presentation.auth.AuthViewModel
import com.example.safeher.presentation.contacts.ContactsViewModel
import com.example.safeher.presentation.profile.ProfileViewModel
import com.example.safeher.services.EmergencyService
import com.example.safeher.utils.DemoManager

private enum class ProfileEditor { PERSONAL, MEDICAL }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onTrustedContacts: () -> Unit,
    profileViewModel: ProfileViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel(),
    contactsViewModel: ContactsViewModel = viewModel()
) {
    val demo by DemoManager.isDemoMode.collectAsState()
    val demoUser by DemoManager.demoUserState.collectAsState()
    val account by profileViewModel.user.collectAsState()
    val contacts by contactsViewModel.contacts.collectAsState()
    val demoContacts by DemoManager.demoContacts.collectAsState()
    val loading by profileViewModel.isLoading.collectAsState()
    val error by profileViewModel.error.collectAsState()
    val saved by profileViewModel.successMessage.collectAsState()
    val user = if (demo) demoUser else account
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (!demo) contactsViewModel.loadContacts()
    }
    val contactCount = (if (demo) demoContacts else contacts).size

    var editor by rememberSaveable(user?.uid) { mutableStateOf<ProfileEditor?>(null) }
    var name by rememberSaveable(user?.uid) { mutableStateOf("") }
    var phone by rememberSaveable(user?.uid) { mutableStateOf("") }
    var bloodGroup by rememberSaveable(user?.uid) { mutableStateOf("") }
    var allergies by rememberSaveable(user?.uid) { mutableStateOf("") }
    var conditions by rememberSaveable(user?.uid) { mutableStateOf("") }
    var notes by rememberSaveable(user?.uid) { mutableStateOf("") }

    val canSave = demo || !loading
    fun save(updated: User) {
        if (demo) {
            DemoManager.updateDemoUser(updated)
            editor = null
        } else {
            profileViewModel.updateProfile(updated) { editor = null }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding().testTag("profile-content"),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (loading && user == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (!demo) {
                error?.let { message ->
                    item {
                        Text(message, color = MaterialTheme.colorScheme.error)
                        if (user == null) TextButton(onClick = profileViewModel::loadProfile) { Text("Retry") }
                    }
                }
                if (editor == null) saved?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.tertiary) } }
            }
            if (user != null) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Row(
                            Modifier.fillMaxWidth().padding(20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                                Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        user.fullName.trim().split(" ").filter(String::isNotBlank)
                                            .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "SH" },
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(user.fullName.ifBlank { "Your profile" }, style = MaterialTheme.typography.titleLarge)
                                Text(user.email, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                item {
                    ProfileSection("Personal details") {
                        if (editor == ProfileEditor.PERSONAL) {
                            SafeHerTextField(name, { name = it }, "Full name", modifier = Modifier.testTag("profile-name"))
                            SafeHerTextField(phone, { phone = it }, "Phone number")
                            SafeHerButton(
                                text = if (canSave) "Save profile" else "Saving…",
                                enabled = canSave && name.isNotBlank(),
                                onClick = { save(user.copy(fullName = name.trim(), phoneNumber = phone.trim())) }
                            )
                            TextButton(enabled = canSave, onClick = { editor = null }) { Text("Cancel") }
                        } else {
                            TextButton(enabled = editor == null, onClick = {
                                name = user.fullName
                                phone = user.phoneNumber
                                editor = ProfileEditor.PERSONAL
                            }) { Text("Edit profile") }
                            ProfileValue("Phone", user.phoneNumber)
                        }
                    }
                }
                item {
                    ProfileSection("Emergency medical details") {
                        if (editor == ProfileEditor.MEDICAL) {
                            SafeHerTextField(
                                bloodGroup, { bloodGroup = it }, "Blood group",
                                modifier = Modifier.testTag("profile-blood-group")
                            )
                            SafeHerTextField(allergies, { allergies = it }, "Allergies")
                            SafeHerTextField(conditions, { conditions = it }, "Medical conditions")
                            SafeHerTextField(notes, { notes = it }, "Medical notes")
                            SafeHerButton(
                                text = if (canSave) "Save medical details" else "Saving…",
                                enabled = canSave,
                                onClick = {
                                    save(user.copy(
                                        bloodGroup = bloodGroup.trim(),
                                        allergies = allergies.trim(),
                                        medicalConditions = conditions.trim(),
                                        medicalNotes = notes.trim()
                                    ))
                                }
                            )
                            TextButton(enabled = canSave, onClick = { editor = null }) { Text("Cancel") }
                        } else {
                            TextButton(enabled = editor == null, onClick = {
                                bloodGroup = user.bloodGroup
                                allergies = user.allergies
                                conditions = user.medicalConditions
                                notes = user.medicalNotes
                                editor = ProfileEditor.MEDICAL
                            }) { Text("Edit medical details") }
                            ProfileValue("Blood group", user.bloodGroup)
                            ProfileValue("Allergies", user.allergies)
                            ProfileValue("Medical conditions", user.medicalConditions)
                            ProfileValue("Medical notes", user.medicalNotes)
                        }
                    }
                }
            }
            item {
                ProfileSection("Trusted contacts") {
                    Text(if (contactCount == 0) "No contacts saved" else "$contactCount saved")
                    TextButton(onClick = onTrustedContacts) { Text("Manage trusted contacts") }
                }
            }
            item {
                OutlinedButton(
                    onClick = {
                        EmergencyService.journey.stopSirenAndEndJourney()
                        if (demo) {
                            DemoManager.setDemoMode(false)
                            onLogout()
                        } else authViewModel.logout(onLogout)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (demo) "Exit Demo Mode" else "Log out") }
            }
        }
    }
}

@Composable
private fun ProfileSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun ProfileValue(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "Not provided" }, style = MaterialTheme.typography.bodyLarge)
    }
}
