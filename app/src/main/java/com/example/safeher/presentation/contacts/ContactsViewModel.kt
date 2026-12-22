package com.example.safeher.presentation.contacts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.safeher.data.model.Contact
import com.example.safeher.data.repository.AuthRepository
import com.example.safeher.data.repository.ContactRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ContactsViewModel : ViewModel() {
    private val authRepository = AuthRepository()
    private val contactRepository = ContactRepository()

    private val _contacts = MutableStateFlow<List<Contact>>(emptyList())
    val contacts: StateFlow<List<Contact>> = _contacts.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        loadContacts()
    }

    fun loadContacts() {
        val userId = authRepository.currentUser?.uid ?: return
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = contactRepository.getContacts(userId)
            _isLoading.value = false
            if (result.isSuccess) {
                _contacts.value = result.getOrDefault(emptyList())
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message
            }
        }
    }

    fun saveContacts(contact1Name: String, contact1Phone: String, contact1Rel: String,
                     contact2Name: String, contact2Phone: String, contact2Rel: String,
                     onComplete: () -> Unit) {
        val userId = authRepository.currentUser?.uid ?: run {
            _errorMessage.value = "User not authenticated."
            return
        }

        if (contact1Name.isBlank() || contact1Phone.isBlank() || contact2Name.isBlank() || contact2Phone.isBlank()) {
            _errorMessage.value = "Both Primary and Backup contacts must have a Name and Phone Number."
            return
        }

        if (!contact1Phone.trim().startsWith("+") || !contact2Phone.trim().startsWith("+")) {
            _errorMessage.value = "Phone numbers must include country code starting with '+' (e.g. +923001234567)."
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null

            // Clear existing and save 2 contacts
            val current = contactRepository.getContacts(userId).getOrDefault(emptyList())
            for (c in current) {
                contactRepository.deleteContact(userId, c.id)
            }

            val primary = Contact(
                userId = userId,
                name = contact1Name.trim(),
                phoneNumber = contact1Phone.trim(),
                relationship = contact1Rel.trim().ifBlank { "Primary" },
                isPreferred = true
            )
            val backup = Contact(
                userId = userId,
                name = contact2Name.trim(),
                phoneNumber = contact2Phone.trim(),
                relationship = contact2Rel.trim().ifBlank { "Backup" },
                isPreferred = false
            )

            contactRepository.addContact(primary)
            contactRepository.addContact(backup)

            _isLoading.value = false
            loadContacts()
            onComplete()
        }
    }

    fun addContact(name: String, phone: String, relationship: String, isPreferred: Boolean, onComplete: () -> Unit) {
        val userId = authRepository.currentUser?.uid ?: run {
            _errorMessage.value = "User not authenticated."
            return
        }
        if (name.isBlank() || phone.isBlank()) {
            _errorMessage.value = "Name and phone number cannot be blank."
            return
        }
        if (!Regex("""\+[1-9]\d{6,14}""").matches(phone.trim())) {
            _errorMessage.value = "Phone number must include country code starting with '+' (e.g. +923001234567)."
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val contact = Contact(
                userId = userId,
                name = name.trim(),
                phoneNumber = phone.trim(),
                relationship = relationship.trim(),
                isPreferred = isPreferred
            )
            val result = contactRepository.addContact(contact)
            _isLoading.value = false
            if (result.isSuccess) {
                val id = result.getOrThrow()
                _contacts.value = _contacts.value + contact.copy(id = id)
                onComplete()
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message ?: "Failed to add contact."
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun updateContact(contact: Contact, onComplete: () -> Unit) {
        val userId = authRepository.currentUser?.uid
        val previous = _contacts.value.firstOrNull { it.id == contact.id }
        if (userId == null || previous == null) {
            _errorMessage.value = "This contact is no longer available."
            return
        }
        val normalized = contact.copy(userId = userId, phoneNumber = contact.phoneNumber.trim())
        if (normalized.name.isBlank()) {
            _errorMessage.value = "Enter a name."
            return
        }
        if (normalized.phoneNumber != previous.phoneNumber.trim() &&
            !Regex("""\+[1-9]\d{6,14}""").matches(normalized.phoneNumber)
        ) {
            _errorMessage.value = "Phone number must include country code starting with '+' (e.g. +923001234567)."
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = contactRepository.updateContact(normalized, previous.phoneNumber)
            _isLoading.value = false
            if (result.isSuccess) {
                _contacts.value = _contacts.value.map { if (it.id == normalized.id) normalized else it }
                onComplete()
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message ?: "Failed to update contact."
            }
        }
    }

    fun deleteContact(contactId: String) {
        val userId = authRepository.currentUser?.uid ?: return
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            val result = contactRepository.deleteContact(userId, contactId)
            _isLoading.value = false
            if (result.isSuccess) {
                _contacts.value = _contacts.value.filterNot { it.id == contactId }
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message ?: "Could not remove the contact."
            }
        }
    }
}
