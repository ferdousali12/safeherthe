package com.example.safeher.ui.screens.contacts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.safeher.components.SafeHerButton
import com.example.safeher.components.SafeHerTextField
import com.example.safeher.data.model.Contact
import com.example.safeher.presentation.contacts.ContactsViewModel
import com.example.safeher.ui.theme.*
import com.example.safeher.utils.DemoManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddContactScreen(
    onBack: () -> Unit,
    contactId: String? = null,
    viewModel: ContactsViewModel = viewModel()
) {
    val isDemoMode by DemoManager.isDemoMode.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val loading by viewModel.isLoading.collectAsState()
    val contacts by viewModel.contacts.collectAsState()
    val demoContacts by DemoManager.demoContacts.collectAsState()
    val existingContact = if (contactId == null) null else {
        (if (isDemoMode) demoContacts else contacts).firstOrNull { it.id == contactId }
    }
    val editing = contactId != null
    var formError by rememberSaveable(contactId) { mutableStateOf<String?>(null) }

    var name by rememberSaveable(existingContact?.id) { mutableStateOf(existingContact?.name.orEmpty()) }
    var phone by rememberSaveable(existingContact?.id) { mutableStateOf(existingContact?.phoneNumber.orEmpty()) }
    var relationship by rememberSaveable(existingContact?.id) { mutableStateOf(existingContact?.relationship ?: "Friend") }
    var isPreferred by rememberSaveable(existingContact?.id) { mutableStateOf(existingContact?.isPreferred ?: false) }

    LaunchedEffect(contactId) { viewModel.clearError() }

    var dropdownExpanded by remember { mutableStateOf(false) }
    val relationshipOptions = listOf("Mother", "Father", "Sister", "Brother", "Friend", "Spouse", "Other")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editing) "Edit Contact" else "Add Contact", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryPurple)
            )
        }
    ) { padding ->
        if (editing && existingContact == null) {
            Column(Modifier.padding(padding).padding(24.dp)) {
                if (loading && !isDemoMode) LinearProgressIndicator(Modifier.fillMaxWidth())
                else Text(errorMessage ?: "This contact is no longer available.")
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(BackgroundLight)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                SafeHerTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Contact Name",
                    modifier = Modifier.testTag("contact-name"),
                    leadingIcon = Icons.Default.Person
                )

                SafeHerTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = "Phone Number (e.g. +923001234567)",
                    modifier = Modifier.testTag("contact-phone"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    leadingIcon = Icons.Default.Phone
                )

                // Relationship Dropdown Field
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = relationship,
                        onValueChange = {},
                        readOnly = true,
                        placeholder = { Text("Relationship", color = TextSecondary) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryPurple) },
                        trailingIcon = {
                            IconButton(onClick = { dropdownExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = PrimaryPurple)
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryPurple,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = SurfaceWhite,
                            unfocusedContainerColor = SurfaceWhite
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        relationshipOptions.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    relationship = option
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Primary contact")
                    Switch(checked = isPreferred, onCheckedChange = { isPreferred = it })
                }

                val error = formError ?: errorMessage.takeUnless { isDemoMode }
                if (error != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            SafeHerButton(
                text = when {
                    loading && !isDemoMode -> "Saving…"
                    editing -> "Save Changes"
                    else -> "Save Contact"
                },
                enabled = isDemoMode || !loading,
                onClick = {
                    formError = when {
                        name.isBlank() -> "Enter a name."
                        phone.trim() != existingContact?.phoneNumber?.trim() &&
                            !Regex("""\+[1-9]\d{6,14}""").matches(phone.trim()) ->
                            "Enter a phone number with its country code."
                        else -> null
                    }
                    if (formError != null) return@SafeHerButton
                    val contact = (existingContact ?: Contact()).copy(
                        name = name.trim(),
                        phoneNumber = phone.trim(),
                        relationship = relationship,
                        isPreferred = isPreferred
                    )
                    when {
                        isDemoMode && editing -> {
                            DemoManager.updateDemoContact(contact)
                            onBack()
                        }
                        isDemoMode -> {
                            DemoManager.addDemoContact(contact.copy(userId = DemoManager.demoUser.uid))
                            onBack()
                        }
                        editing -> viewModel.updateContact(contact, onBack)
                        else -> viewModel.addContact(contact.name, contact.phoneNumber, relationship, isPreferred, onBack)
                    }
                }
            )
        }
    }
}
