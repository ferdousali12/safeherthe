package com.example.safeher.ui.screens.contacts

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.safeher.components.SafeHerBottomNavBar
import com.example.safeher.data.model.Contact
import com.example.safeher.presentation.contacts.ContactsViewModel
import com.example.safeher.utils.DemoManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrustedContactsScreen(
    onBack: () -> Unit,
    onNavigateToAddContact: () -> Unit,
    onNavigateToEditContact: (String) -> Unit,
    onNavigateToHome: () -> Unit,
    onNavigateToJourney: () -> Unit,
    onNavigateToProfile: () -> Unit,
    viewModel: ContactsViewModel = viewModel()
) {
    val context = LocalContext.current
    val demo by DemoManager.isDemoMode.collectAsState()
    val savedContacts by viewModel.contacts.collectAsState()
    val sampleContacts by DemoManager.demoContacts.collectAsState()
    val loading by viewModel.isLoading.collectAsState()
    val error by viewModel.errorMessage.collectAsState()
    val contacts = (if (demo) sampleContacts else savedContacts).sortedByDescending { it.isPreferred }

    var pendingRemoval by remember { mutableStateOf<Contact?>(null) }
    var dialError by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trusted Contacts") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            SafeHerBottomNavBar(
                currentRoute = "contacts",
                onNavigateToHome = onNavigateToHome,
                onNavigateToJourney = onNavigateToJourney,
                onNavigateToContacts = {},
                onNavigateToProfile = onNavigateToProfile
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("contacts-content"),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Your safety circle", style = MaterialTheme.typography.titleLarge)
                        Text("SafeHer calls a primary contact first, then texts your saved contacts during SOS.")
                        Button(onClick = onNavigateToAddContact) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Add contact")
                        }
                    }
                }
            }
            if (loading && !demo) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (!demo) error?.let { message ->
                item {
                    Text(message, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { viewModel.loadContacts() }) { Text("Retry") }
                }
            }
            if (dialError) item { Text("Could not open the phone app.", color = MaterialTheme.colorScheme.error) }
            if (contacts.isEmpty() && (demo || (!loading && error == null))) {
                item { Text("No trusted contacts yet. Add someone you can reach in an emergency.") }
            }
            items(contacts, key = { it.id }) { contact ->
                var menuOpen by remember { mutableStateOf(false) }
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                                Text(contact.name.trim().firstOrNull()?.uppercase() ?: "?")
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(contact.name, style = MaterialTheme.typography.titleMedium)
                            Text(contact.phoneNumber, style = MaterialTheme.typography.bodyMedium)
                            val detail = listOfNotNull(
                                "Primary".takeIf { contact.isPreferred }, contact.relationship.takeIf { it.isNotBlank() }
                            ).distinct().joinToString(" · ")
                            if (detail.isNotBlank()) Text(detail, color = MaterialTheme.colorScheme.tertiary)
                        }
                        if (!demo) {
                            IconButton(onClick = {
                                dialError = try {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", contact.phoneNumber, null)))
                                    false
                                } catch (_: android.content.ActivityNotFoundException) {
                                    true
                                }
                            }) { Icon(Icons.Default.Call, contentDescription = "Call ${contact.name}") }
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Options for ${contact.name}")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(text = { Text("Edit contact") }, onClick = {
                                    menuOpen = false
                                    onNavigateToEditContact(contact.id)
                                })
                                DropdownMenuItem(text = { Text("Remove contact") }, onClick = {
                                    menuOpen = false
                                    pendingRemoval = contact
                                })
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRemoval?.let { contact ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text("Remove ${contact.name}?") },
            text = { Text("This contact will be removed from your safety circle.") },
            confirmButton = {
                TextButton(onClick = {
                    if (demo) DemoManager.deleteDemoContact(contact.id) else viewModel.deleteContact(contact.id)
                    pendingRemoval = null
                }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingRemoval = null }) { Text("Cancel") } }
        )
    }
}
