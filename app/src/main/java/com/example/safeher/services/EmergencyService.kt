package com.example.safeher.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.safeher.MainActivity
import com.example.safeher.R

class EmergencyService : Service() {

    companion object {
        const val CHANNEL_ID = "safeher_emergency_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START_JOURNEY = "ACTION_START_JOURNEY"
        const val ACTION_STOP_SERVICE = "ACTION_STOP_SERVICE"
        const val EXTRA_DESTINATION = "EXTRA_DESTINATION"

        fun startProtection(context: Context, destination: String = "Active Safety Monitoring") {
            val intent = Intent(context, EmergencyService::class.java).apply {
                action = ACTION_START_JOURNEY
                putExtra(EXTRA_DESTINATION, destination)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopProtection(context: Context) {
            val intent = Intent(context, EmergencyService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            context.stopService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SERVICE) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
            stopSelf()
            return START_NOT_STICKY
        }

        val destination = intent?.getStringExtra(EXTRA_DESTINATION) ?: "Active Safety Monitoring"
        val notification = createNotification(destination)
        startForeground(NOTIFICATION_ID, notification)

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SafeHer Safety & Protection",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Ongoing protection for emergency SOS alerts and safe journey tracking."
            }
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(destination: String) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("SafeHer Protection Active")
            .setContentText("Monitoring $destination - SOS System Active")
            .setSmallIcon(R.drawable.ic_safeher_logo)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            .build()
}
