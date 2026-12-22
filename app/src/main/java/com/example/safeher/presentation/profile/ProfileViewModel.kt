package com.example.safeher.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.safeher.data.model.User
import com.example.safeher.data.repository.AuthRepository
import com.example.safeher.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProfileViewModel : ViewModel() {
    private val authRepository = AuthRepository()
    private val userRepository = UserRepository()

    private val _user = MutableStateFlow<User?>(null)
    val user: StateFlow<User?> = _user.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _successMessage = MutableStateFlow<String?>(null)
    val successMessage: StateFlow<String?> = _successMessage.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    init {
        loadProfile()
    }

    fun loadProfile() {
        val account = authRepository.currentUser ?: return
        val uid = account.uid
        viewModelScope.launch {
            _error.value = null
            _isLoading.value = true
            val result = userRepository.getUser(uid)
            _isLoading.value = false
            if (result.isSuccess) {
                _user.value = result.getOrNull() ?: User(uid = uid, email = account.email.orEmpty())
            } else {
                _error.value = result.exceptionOrNull()?.message ?: "Could not load your profile."
            }
        }
    }

    fun updateProfile(updatedUser: User, onComplete: () -> Unit) {
        viewModelScope.launch {
            _error.value = null
            _isLoading.value = true
            _successMessage.value = null
            val result = userRepository.saveUser(updatedUser)
            _isLoading.value = false
            if (result.isSuccess) {
                _user.value = updatedUser
                _successMessage.value = "Profile updated successfully"
                onComplete()
            } else {
                _error.value = result.exceptionOrNull()?.message ?: "Could not save your profile."
            }
        }
    }
}
