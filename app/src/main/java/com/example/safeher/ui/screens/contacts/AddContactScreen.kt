package com.example.safeher.ui.screens.contacts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    viewModel: ContactsViewModel = viewModel()
) {
    val isDemoMode by DemoManager.isDemoMode.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("+92") }
    var relationship by remember { mutableStateOf("Friend") }
    var isPreferred by remember { mutableStateOf(false) }

    var dropdownExpanded by remember { mutableStateOf(false) }
    val relationshipOptions = listOf("Primary Contact", "Backup Contact", "Mother", "Father", "Sister", "Brother", "Friend", "Spouse")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Contact", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryPurple)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(BackgroundLight)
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

                // Hero Illustration Box
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .background(LightPurple, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = PrimaryPurple,
                        modifier = Modifier.size(54.dp)
                    )
                }

                Text(
                    text = "Add a Trusted Contact",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Text(
                    text = "Choose someone who can help you in case of an emergency.",
                    fontSize = 14.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                SafeHerTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Contact Name",
                    leadingIcon = Icons.Default.Person
                )

                SafeHerTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = "Phone Number (e.g. +923001234567)",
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
                                    if (option == "Primary Contact") {
                                        isPreferred = true
                                    } else if (option == "Backup Contact") {
                                        isPreferred = false
                                    }
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                if (errorMessage != null && !isDemoMode) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            SafeHerButton(
                text = "Save Contact",
                onClick = {
                    if (isDemoMode) {
                        val newContact = Contact(
                            userId = DemoManager.demoUser.uid,
                            name = name,
                            phoneNumber = phone,
                            relationship = relationship,
                            isPreferred = isPreferred
                        )
                        DemoManager.addDemoContact(newContact)
                        onBack()
                    } else {
                        viewModel.addContact(name, phone, relationship, isPreferred) {
                            onBack()
                        }
                    }
                }
            )
        }
    }
}
