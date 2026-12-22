package com.example.safeher.presentation.emergency

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.safeher.data.model.Alert
import com.example.safeher.data.repository.AuthRepository
import com.example.safeher.services.EmergencyManager
import com.example.safeher.data.repository.ContactRepository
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

    private val _dispatchStatus = MutableStateFlow("")
    val dispatchStatus = _dispatchStatus.asStateFlow()
    private var dispatchJob: Job? = null
    private var countdownJob: Job? = null
    private var sirenService: SirenService? = null

    init {
        loadEmergencyHistory()
    }

    fun startCountdown(context: Context) {
        if (_sosState.value is SOSState.Countdown || _sosState.value is SOSState.Active) return
        _sosState.value = SOSState.Countdown
        _countdown.value = 5

        _dispatchStatus.value = ""
        toggleSiren(context, true)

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
        _sosState.value = SOSState.Idle
    }

    fun triggerSOS(context: Context) {
        countdownJob?.cancel()
        _sosState.value = SOSState.Active

        val userId = authRepository.currentUser?.uid ?: "anonymous"

        dispatchJob = viewModelScope.launch {
            toggleSiren(context, true)

            val locationProvider = LocationService(context)
            val smsSender = SmsService()
            val phoneCaller = PhoneCallService()
            val emergencyManager = EmergencyManager(locationProvider, smsSender, phoneCaller)

            val db = firestore
            val contacts = authRepository.currentUser?.uid?.let {
                ContactRepository().getEmergencyContacts(it)
            }.orEmpty()
            val preferredContact = (contacts.firstOrNull { it.isPreferred } ?: contacts.firstOrNull())?.phoneNumber

            _dispatchStatus.value = emergencyManager.executeSOS(
                context = context,
                recipients = contacts.map { it.phoneNumber },
                preferredPhone = preferredContact,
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

    fun callEmergencyNumber(context: Context, number: String) {
        PhoneCallService().makeCall(context, number)
    }

    fun callPreferredContact(context: Context) {
        val userId = authRepository.currentUser?.uid ?: return
        viewModelScope.launch {
            val preferredNumber = ContactRepository().getEmergencyContacts(userId)
                .firstOrNull { it.isPreferred }?.phoneNumber
            if (!preferredNumber.isNullOrBlank()) {
                PhoneCallService().makeCall(context, preferredNumber)
            }
        }
    }

    fun toggleSiren(context: Context, activate: Boolean) {
        if (sirenService == null) {
            sirenService = SirenService(context.applicationContext)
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
        dispatchJob?.cancel()
        toggleSiren(context, false)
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
