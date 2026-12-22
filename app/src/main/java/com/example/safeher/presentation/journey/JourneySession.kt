package com.example.safeher.presentation.journey

import android.content.Context
import android.os.SystemClock
import com.example.safeher.utils.DemoManager
import com.example.safeher.data.repository.ContactRepository
import com.example.safeher.services.EmergencyManager
import kotlinx.coroutines.CoroutineScope
import com.example.safeher.data.model.Alert
import com.example.safeher.data.model.Journey
import com.example.safeher.data.repository.AuthRepository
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

class JourneySession {
    private val authRepository = AuthRepository()
    private val firestore: FirebaseFirestore?
        get() = try { FirebaseFirestore.getInstance() } catch (_: Exception) { null }

    enum class JourneyState {
        IDLE, RUNNING, UNSAFE, COUNTDOWN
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

    private val _dispatchStatus = MutableStateFlow("")
    val dispatchStatus = _dispatchStatus.asStateFlow()
    private var scope: CoroutineScope? = null
    private var dispatchJob: Job? = null
    private var deadline = 0L
    private var timerJob: Job? = null
    private var countdownJob: Job? = null
    private var sirenService: SirenService? = null

    fun startJourney(context: Context, serviceScope: CoroutineScope, dest: String, durationMinutes: Int, unsafeNote: String) {
        if (_journeyState.value != JourneyState.IDLE) return
        scope = serviceScope
        deadline = SystemClock.elapsedRealtime() + durationMinutes * 60_000L
        _destination.value = dest
        _unsafePerson.value = unsafeNote
        _timerSecondsRemaining.value = durationMinutes * 60
        _journeyState.value = JourneyState.RUNNING

        val userId = authRepository.currentUser?.uid?.takeUnless { DemoManager.isDemoMode.value } ?: "anonymous"
        val db = firestore
        scope?.launch {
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
                    docRef.set(newJourney.toMap())
                } catch (_: Exception) {
                }
            }
        }

        startTimer(context)
    }

    private fun startTimer(context: Context) {
        timerJob?.cancel()
        timerJob = scope?.launch {
            while (_journeyState.value == JourneyState.RUNNING) {
                val remaining = deadline - SystemClock.elapsedRealtime()
                _timerSecondsRemaining.value = ((remaining.coerceAtLeast(0) + 999) / 1000).toInt()
                if (remaining <= 0) {
                    startUnsafeFlow(context, 10)
                    break
                }
                delay(minOf(1000L, remaining))
            }
        }
    }

    fun triggerUnsafe(context: Context) {
        if (_journeyState.value == JourneyState.RUNNING) startUnsafeFlow(context, 5)
    }

    private fun startUnsafeFlow(context: Context, countdownTime: Int) {
        timerJob?.cancel()
        _journeyState.value = JourneyState.COUNTDOWN
        _countdownSeconds.value = countdownTime

        toggleSiren(context, true)

        countdownJob?.cancel()
        countdownJob = scope?.launch {
            for (i in countdownTime downTo 1) {
                _countdownSeconds.value = i
                delay(1000)
            }
            executeUnsafeEmergencyAction(context)
        }
    }

    fun cancelCountdown(context: Context) {
        if (_journeyState.value != JourneyState.COUNTDOWN) return
        countdownJob?.cancel()
        toggleSiren(context, false)
        if (SystemClock.elapsedRealtime() >= deadline) {
            stopSirenAndEndJourney()
            return
        }
        _journeyState.value = JourneyState.RUNNING
        startTimer(context)
    }

    private fun executeUnsafeEmergencyAction(context: Context) {
        _journeyState.value = JourneyState.UNSAFE
        if (DemoManager.isDemoMode.value) {
            _dispatchStatus.value = "Demo alert complete. No calls or texts were sent."
            return
        }
        _dispatchStatus.value = ""
        dispatchJob = scope?.launch {
            val userId = authRepository.currentUser?.uid
            val contacts = userId?.let { ContactRepository().getEmergencyContacts(it) }.orEmpty()
            val primary = contacts.firstOrNull { it.isPreferred } ?: contacts.firstOrNull()
            _backupPhone.value = contacts.firstOrNull { it.id != primary?.id }?.phoneNumber
            val note = _unsafePerson.value.takeIf { it.isNotBlank() }?.let { " Unsafe about: $it." }.orEmpty()
            val message = "EMERGENCY! I feel unsafe on my journey to ${_destination.value}.$note"
            _dispatchStatus.value = EmergencyManager(
                LocationService(context), SmsService(), PhoneCallService()
            ).executeSOS(context, contacts.map { it.phoneNumber }, primary?.phoneNumber, message) { lat, lng, _ ->
                val db = firestore
                if (db != null && userId != null) {
                    val ref = db.collection("users").document(userId).collection("alerts").document()
                    ref.set(Alert(
                        id = ref.id, userId = userId, latitude = lat, longitude = lng,
                        status = "UNSAFE: ${_destination.value}$note"
                    ).toMap())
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

    fun stopSirenAndEndJourney() {
        timerJob?.cancel()
        countdownJob?.cancel()
        dispatchJob?.cancel()
        sirenService?.stopSiren()
        sirenService = null
        _journeyState.value = JourneyState.IDLE
        _destination.value = ""
        _unsafePerson.value = ""
        _backupPhone.value = null
        _dispatchStatus.value = ""
        scope = null
    }

    private fun toggleSiren(context: Context, activate: Boolean) {
        if (DemoManager.isDemoMode.value) return
        if (sirenService == null) {
            sirenService = SirenService(context.applicationContext)
        }
        if (activate) {
            sirenService?.startSiren()
        } else {
            sirenService?.stopSiren()
        }
    }
}
