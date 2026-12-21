package com.example.safeher.services

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat

interface PhoneCaller {
    fun makeCall(context: Context, phoneNumber: String)
}

class PhoneCallService : PhoneCaller {
    override fun makeCall(context: Context, phoneNumber: String) {
        val cleanNumber = phoneNumber.trim().replace(" ", "").replace("-", "")
        if (cleanNumber.isBlank()) return

        // National Emergency Numbers (Pakistan: 15 police, 1122 rescue; General: 911, 112)
        val isEmergencyNumber = cleanNumber in listOf("15", "1122", "911", "112")

        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val intent = if (hasCallPermission && !isEmergencyNumber) {
            Intent(Intent.ACTION_CALL, Uri.parse("tel:$cleanNumber"))
        } else {
            // Fallback or National Emergency Numbers use ACTION_DIAL (Google Play friendly)
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanNumber"))
        }
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }
}
