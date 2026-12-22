package com.example.safeher.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.safeher.MainActivity
import com.example.safeher.R
import com.example.safeher.presentation.journey.JourneySession
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class EmergencyService : Service() {
    companion object {
        private const val CHANNEL_ID = "safeher_emergency_channel"
        private const val NOTIFICATION_ID = 1001
        private const val DESTINATION = "destination"
        private const val DURATION = "duration"
        private const val NOTE = "note"
        const val MAX_JOURNEY_MINUTES = 24 * 60

        val journey = JourneySession()

        fun startJourney(context: Context, destination: String, duration: Int, note: String): Boolean {
            val intent = Intent(context, EmergencyService::class.java).apply {
                putExtra(DESTINATION, destination)
                putExtra(DURATION, duration)
                putExtra(NOTE, note)
            }
            return try {
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (_: IllegalStateException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }
    }

    private val scope = MainScope()
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (journey.journeyState.value != JourneySession.JourneyState.IDLE) return START_NOT_STICKY

        val destination = intent?.getStringExtra(DESTINATION).orEmpty()
        val duration = intent?.getIntExtra(DURATION, 0) ?: 0
        if (destination.isBlank() || duration !in 1..MAX_JOURNEY_MINUTES) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        createNotificationChannel()
        val foregroundType = when {
            Build.VERSION.SDK_INT >= 29 && hasLocationAccess() -> ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            Build.VERSION.SDK_INT >= 34 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            else -> 0
        }
        val notification = createNotification(destination)
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, foregroundType)
        } catch (_: SecurityException) {
            if (Build.VERSION.SDK_INT >= 34 && foregroundType == ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION) {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                stopSelf(startId)
                return START_NOT_STICKY
            }
        }

        // A locked screen can let the CPU sleep. Bound the lock to the journey and its alert window.
        val power = getSystemService(PowerManager::class.java)
        wakeLock = power?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SafeHer:Journey")?.apply {
            setReferenceCounted(false)
            acquire(duration * 60_000L + 30_000L)
        }

        journey.startJourney(applicationContext, scope, destination, duration, intent?.getStringExtra(NOTE).orEmpty())
        scope.launch {
            journey.journeyState.collect { state ->
                if (state == JourneySession.JourneyState.IDLE) stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun hasLocationAccess(): Boolean {
        val granted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
        val manager = getSystemService(LocationManager::class.java) ?: return false
        return granted && LocationManagerCompat.isLocationEnabled(manager)
    }

    override fun onDestroy() {
        scope.cancel()
        journey.stopSirenAndEndJourney()
        wakeLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "SafeHer Journey", NotificationManager.IMPORTANCE_HIGH)
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun createNotification(destination: String) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Safe Journey active")
            .setContentText("Check-in timer running for $destination")
            .setSmallIcon(R.drawable.ic_safeher_logo)
            .setOngoing(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 0, Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            .build()
}
