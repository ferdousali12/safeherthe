package com.example.safeher.presentation.emergency

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.safeher.data.model.Alert
import com.example.safeher.data.repository.AuthRepository
import com.example.safeher.services.EmergencyManager
import com.example.safeher.services.EmergencyService
import com.example.safeher.services.LocationService
import com.example.safeher.services.PhoneCallService
import com.example.safeher.services.SirenService
import com.example.safeher.services.SmsService
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class EmergencyViewModel : ViewModel() {
    private val authRepository = AuthRepository()
    private val firestore: FirebaseFirestore?
        get() = try { FirebaseFirestore.getInstance() } catch (_: Exception) { null }

    private val _sosState = MutableStateFlow<SOSState>(SOSState.Idle)
    val sosState: StateFlow<SOSState> = _sosState.asStateFlow()

    private val _countdown = MutableStateFlow(5)
    val countdown: StateFlow<Int> = _countdown.asStateFlow()

    private val _emergencyHistory = MutableStateFlow<List<Alert>>(emptyList())
    val emergencyHistory: StateFlow<List<Alert>> = _emergencyHistory.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _sirenActive = MutableStateFlow(false)
    val sirenActive: StateFlow<Boolean> = _sirenActive.asStateFlow()

    private var countdownJob: Job? = null
    private var sirenService: SirenService? = null

    init {
        loadEmergencyHistory()
    }

    fun startCountdown(context: Context) {
        if (_sosState.value is SOSState.Countdown || _sosState.value is SOSState.Active) return
        _sosState.value = SOSState.Countdown
        _countdown.value = 5

        toggleSiren(context, true)
        EmergencyService.startProtection(context, "Emergency SOS Countdown")

        countdownJob = viewModelScope.launch {
            for (i in 5 downTo 1) {
                _countdown.value = i
                delay(1000)
            }
            triggerSOS(context)
        }
    }

    fun cancelCountdown(context: Context) {
        countdownJob?.cancel()
        toggleSiren(context, false)
        EmergencyService.stopProtection(context)
        _sosState.value = SOSState.Idle
    }

    fun triggerSOS(context: Context) {
        countdownJob?.cancel()
        _sosState.value = SOSState.Active

        val userId = authRepository.currentUser?.uid ?: "anonymous"
        EmergencyService.startProtection(context, "ACTIVE EMERGENCY SOS")

        viewModelScope.launch {
            toggleSiren(context, true)

            val locationProvider = LocationService(context)
            val smsSender = SmsService()
            val phoneCaller = PhoneCallService()
            val emergencyManager = EmergencyManager(locationProvider, smsSender, phoneCaller)

            val db = firestore
            val preferredContact = fetchPreferredContact(userId)
            val allContacts = fetchAllContacts(userId)

            val recipientList = if (allContacts.isNotEmpty()) allContacts else listOfNotNull(preferredContact)

            emergencyManager.executeSOS(
                context = context,
                recipients = recipientList,
                preferredPhone = preferredContact,
                useDirectSms = false,
                onAlertCreated = { lat, lng, _ ->
                    if (db != null && userId != "anonymous") {
                        try {
                            val alert = Alert(
                                userId = userId,
                                latitude = lat,
                                longitude = lng,
                                timestamp = System.currentTimeMillis(),
                                status = "ACTIVE"
                            )
                            val docRef = db.collection("users").document(userId).collection("alerts").document()
                            val newAlert = alert.copy(id = docRef.id)
                            docRef.set(newAlert.toMap())
                            loadEmergencyHistory()
                        } catch (_: Exception) {
                        }
                    }
                }
            )
        }
    }

    private suspend fun fetchPreferredContact(userId: String): String? {
        val db = firestore ?: return null
        return try {
            val snapshot = db.collection("users").document(userId).collection("contacts")
                .whereEqualTo("isPreferred", true)
                .get()
                .await()
            snapshot.documents.firstOrNull()?.getString("phoneNumber")
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchAllContacts(userId: String): List<String> {
        val db = firestore ?: return emptyList()
        return try {
            val snapshot = db.collection("users").document(userId).collection("contacts")
                .get()
                .await()
            snapshot.documents.mapNotNull { it.getString("phoneNumber") }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun callEmergencyNumber(context: Context, number: String) {
        PhoneCallService().makeCall(context, number)
    }

    fun callPreferredContact(context: Context) {
        val userId = authRepository.currentUser?.uid ?: return
        viewModelScope.launch {
            val preferredNumber = fetchPreferredContact(userId)
            if (!preferredNumber.isNullOrBlank()) {
                PhoneCallService().makeCall(context, preferredNumber)
            }
        }
    }

    fun toggleSiren(context: Context, activate: Boolean) {
        if (sirenService == null) {
            sirenService = SirenService(context)
        }
        if (activate) {
            sirenService?.startSiren()
            _sirenActive.value = true
        } else {
            sirenService?.stopSiren()
            _sirenActive.value = false
        }
    }

    fun loadEmergencyHistory() {
        val userId = authRepository.currentUser?.uid ?: return
        val db = firestore ?: return
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val snapshot = db.collection("users").document(userId).collection("alerts")
                    .get()
                    .await()
                val alerts = snapshot.documents.mapNotNull { it.toObject(Alert::class.java) }
                _emergencyHistory.value = alerts.sortedByDescending { it.timestamp }
            } catch (_: Exception) {
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun cancelSOS(context: Context) {
        toggleSiren(context, false)
        EmergencyService.stopProtection(context)
        _sosState.value = SOSState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        sirenService?.stopSiren()
    }

    sealed class SOSState {
        object Idle : SOSState()
        object Countdown : SOSState()
        object Active : SOSState()
    }
}
