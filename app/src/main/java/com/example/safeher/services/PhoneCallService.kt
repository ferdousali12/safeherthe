package com.example.safeher.services

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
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

        val uri = Uri.fromParts("tel", cleanNumber, null)
        if (hasCallPermission && !isEmergencyNumber) {
            try {
                context.getSystemService(TelecomManager::class.java)?.let {
                    it.placeCall(uri, Bundle())
                    return
                }
            } catch (_: Exception) {
                // Let the user dial manually if the device rejects the direct call.
            }
        }
        val intent = Intent(Intent.ACTION_DIAL, uri)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }
}
