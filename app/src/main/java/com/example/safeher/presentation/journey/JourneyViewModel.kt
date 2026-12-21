package com.example.safeher.presentation.journey

import android.content.Context
import android.os.Vibrator
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.safeher.data.model.Alert
import com.example.safeher.data.model.Contact
import com.example.safeher.data.model.Journey
import com.example.safeher.data.repository.AuthRepository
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

class JourneyViewModel : ViewModel() {
    private val authRepository = AuthRepository()
    private val firestore: FirebaseFirestore?
        get() = try { FirebaseFirestore.getInstance() } catch (_: Exception) { null }

    enum class JourneyState {
        IDLE, RUNNING, EXPIRED, UNSAFE, COUNTDOWN
    }

    private val _journeyState = MutableStateFlow(JourneyState.IDLE)
    val journeyState: StateFlow<JourneyState> = _journeyState.asStateFlow()

    private val _destination = MutableStateFlow("")
    val destination: StateFlow<String> = _destination.asStateFlow()

    private val _unsafePerson = MutableStateFlow("")
    val unsafePerson: StateFlow<String> = _unsafePerson.asStateFlow()

    private val _timerSecondsRemaining = MutableStateFlow(0)
    val timerSecondsRemaining: StateFlow<Int> = _timerSecondsRemaining.asStateFlow()

    private val _countdownSeconds = MutableStateFlow(5)
    val countdownSeconds: StateFlow<Int> = _countdownSeconds.asStateFlow()

    private val _backupPhone = MutableStateFlow<String?>(null)
    val backupPhone: StateFlow<String?> = _backupPhone.asStateFlow()

    private val _sirenActive = MutableStateFlow(false)
    val sirenActive: StateFlow<Boolean> = _sirenActive.asStateFlow()

    private val _journeyHistory = MutableStateFlow<List<Journey>>(emptyList())
    val journeyHistory: StateFlow<List<Journey>> = _journeyHistory.asStateFlow()

    private var timerJob: Job? = null
    private var countdownJob: Job? = null
    private var sirenService: SirenService? = null

    init {
        loadJourneyHistory()
    }

    fun startJourney(context: Context, dest: String, durationMinutes: Int, unsafeNote: String) {
        if (dest.isBlank()) return
        _destination.value = dest
        _unsafePerson.value = unsafeNote
        _timerSecondsRemaining.value = durationMinutes * 60
        _journeyState.value = JourneyState.RUNNING

        EmergencyService.startProtection(context, "Safe Journey to $dest")

        val userId = authRepository.currentUser?.uid ?: "anonymous"
        val db = firestore
        viewModelScope.launch {
            if (db != null && userId != "anonymous") {
                try {
                    val journey = Journey(
                        userId = userId,
                        destination = dest,
                        startTime = System.currentTimeMillis(),
                        expectedDurationMinutes = durationMinutes,
                        status = "IN_PROGRESS"
                    )
                    val docRef = db.collection("users").document(userId).collection("journeys").document()
                    val newJourney = journey.copy(id = docRef.id)
                    docRef.set(newJourney.toMap()).await()
                    loadJourneyHistory()
                } catch (_: Exception) {
                }
            }
        }

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_timerSecondsRemaining.value > 0) {
                delay(1000)
                _timerSecondsRemaining.value -= 1
            }
            if (_journeyState.value == JourneyState.RUNNING) {
                _journeyState.value = JourneyState.EXPIRED
                startUnsafeFlow(context, 10) // 10-second cancel window when expired
            }
        }
    }

    fun triggerUnsafe(context: Context) {
        startUnsafeFlow(context, 5) // 5-second countdown for manual unsafe
    }

    private fun startUnsafeFlow(context: Context, countdownTime: Int) {
        _journeyState.value = JourneyState.COUNTDOWN
        _countdownSeconds.value = countdownTime

        toggleSiren(context, true)

        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (i in countdownTime downTo 1) {
                _countdownSeconds.value = i
                delay(1000)
            }
            executeUnsafeEmergencyAction(context)
        }
    }

    fun cancelCountdown(context: Context) {
        countdownJob?.cancel()
        toggleSiren(context, false)
        _journeyState.value = JourneyState.RUNNING
    }

    private fun executeUnsafeEmergencyAction(context: Context) {
        _journeyState.value = JourneyState.UNSAFE
        val userId = authRepository.currentUser?.uid ?: "anonymous"

        viewModelScope.launch {
            val locationProvider = LocationService(context)
            val loc = locationProvider.getCurrentLocation()
            val lat = loc?.latitude ?: 0.0
            val lng = loc?.longitude ?: 0.0
            val mapsUrl = locationProvider.getGoogleMapsUrl(lat, lng)

            val db = firestore
            val contacts = if (db != null && userId != "anonymous") {
                try {
                    val snap = db.collection("users").document(userId).collection("contacts").get().await()
                    snap.documents.mapNotNull { it.toObject(Contact::class.java) }
                } catch (_: Exception) {
                    emptyList()
                }
            } else {
                emptyList()
            }

            val primary = contacts.firstOrNull { it.isPreferred } ?: contacts.getOrNull(0)
            val backup = contacts.firstOrNull { !it.isPreferred && it != primary } ?: contacts.getOrNull(1)

            _backupPhone.value = backup?.phoneNumber

            // 1. Call Primary contact automatically
            if (primary != null) {
                PhoneCallService().makeCall(context, primary.phoneNumber)
            }

            // 2. Open pre-filled SMS to both contacts
            val allPhones = contacts.map { it.phoneNumber }
            if (allPhones.isNotEmpty()) {
                val notePart = if (_unsafePerson.value.isNotBlank()) " Unsafe about: ${_unsafePerson.value}." else ""
                val msg = "EMERGENCY! I feel unsafe on my journey to ${_destination.value}.$notePart My location: $mapsUrl"
                SmsService().sendSmsIntent(context, allPhones, msg)
            }

            // 3. Save alert to Firestore
            if (db != null && userId != "anonymous") {
                try {
                    val alert = Alert(
                        userId = userId,
                        latitude = lat,
                        longitude = lng,
                        timestamp = System.currentTimeMillis(),
                        status = "UNSAFE: ${_destination.value} (Note: ${_unsafePerson.value}, Called: ${primary?.name ?: "None"})"
                    )
                    val docRef = db.collection("users").document(userId).collection("alerts").document()
                    docRef.set(alert.copy(id = docRef.id).toMap())
                } catch (_: Exception) {
                }
            }
        }
    }

    fun callBackupContact(context: Context) {
        val phone = _backupPhone.value
        if (!phone.isNullOrBlank()) {
            PhoneCallService().makeCall(context, phone)
        }
    }

    fun stopSirenAndEndJourney(context: Context) {
        timerJob?.cancel()
        countdownJob?.cancel()
        toggleSiren(context, false)
        _journeyState.value = JourneyState.IDLE
        _destination.value = ""
        _unsafePerson.value = ""
        EmergencyService.stopProtection(context)
    }

    private fun toggleSiren(context: Context, activate: Boolean) {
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

    fun loadJourneyHistory() {
        val userId = authRepository.currentUser?.uid ?: return
        val db = firestore ?: return
        viewModelScope.launch {
            try {
                val snapshot = db.collection("users").document(userId).collection("journeys")
                    .get()
                    .await()
                val journeys = snapshot.documents.mapNotNull { it.toObject(Journey::class.java) }
                _journeyHistory.value = journeys.sortedByDescending { it.startTime }
            } catch (_: Exception) {
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        sirenService?.stopSiren()
    }
}
