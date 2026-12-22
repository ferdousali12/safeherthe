package com.example.safeher.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.safeher.data.model.User
import com.example.safeher.data.repository.AuthRepository
import com.example.safeher.data.repository.UserRepository
import com.example.safeher.utils.FirebaseErrorMapper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel : ViewModel() {
    private val authRepository = AuthRepository()
    private val userRepository = UserRepository()

    val currentUser get() = authRepository.currentUser

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _successMessage = MutableStateFlow<String?>(null)
    val successMessage: StateFlow<String?> = _successMessage.asStateFlow()

    fun login(email: String, pass: String, onSuccess: () -> Unit) {
        if (email.isBlank() || pass.isBlank()) {
            _errorMessage.value = "Please fill in all fields"
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _successMessage.value = null
            val result = authRepository.login(email.trim(), pass)
            _isLoading.value = false
            if (result.isSuccess) {
                onSuccess()
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message ?: "Login failed"
            }
        }
    }

    fun register(fullName: String, email: String, pass: String, phone: String, onSuccess: () -> Unit) {
        if (fullName.isBlank() || email.isBlank() || pass.isBlank() || phone.isBlank()) {
            _errorMessage.value = "Please fill in all fields"
            return
        }
        if (!phone.trim().startsWith("+")) {
            _errorMessage.value = "Phone number must include country code starting with '+' (e.g. +923001234567)"
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _successMessage.value = null
            val result = authRepository.register(email.trim(), pass)
            if (result.isSuccess) {
                val firebaseUser = result.getOrNull()
                if (firebaseUser != null) {
                    val newUser = User(
                        uid = firebaseUser.uid,
                        fullName = fullName.trim(),
                        email = email.trim(),
                        phoneNumber = phone.trim()
                    )
                    val savedProfile = userRepository.saveUser(newUser)
                    if (savedProfile.isFailure) {
                        _isLoading.value = false
                        _errorMessage.value = "Account created. Profile setup failed: ${savedProfile.exceptionOrNull()?.message.orEmpty()} Use Sign in to finish your profile."
                        authRepository.logout()
                        return@launch
                    }
                }
                _isLoading.value = false
                onSuccess()
            } else {
                _isLoading.value = false
                _errorMessage.value = result.exceptionOrNull()?.message ?: "Registration failed"
            }
        }
    }

    fun sendPasswordResetEmail(email: String) {
        if (email.isBlank()) {
            _errorMessage.value = "Please enter your email address to reset password"
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _successMessage.value = null
            val result = authRepository.sendPasswordResetEmail(email.trim())
            _isLoading.value = false
            if (result.isSuccess) {
                _successMessage.value = "Password reset email sent! Check your inbox."
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message ?: "Failed to send reset email"
            }
        }
    }

    fun clearMessages() {
        _errorMessage.value = null
        _successMessage.value = null
    }

    fun logout(onSuccess: () -> Unit) {
        authRepository.logout()
        onSuccess()
    }
}
