package com.example.safeher.services

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat

interface CallManager {
    fun callNumber(context: Context, number: String)
}

class PhoneCallManager : CallManager {
    override fun callNumber(context: Context, number: String) {
        val cleanNumber = number.trim().replace(" ", "").replace("-", "")
        if (cleanNumber.isBlank()) return

        // Emergency numbers always use ACTION_DIAL
        val isEmergencyNumber = cleanNumber in listOf("15", "1122", "115", "911", "112")

        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val intent = if (hasCallPermission && !isEmergencyNumber) {
            Intent(Intent.ACTION_CALL, Uri.parse("tel:$cleanNumber"))
        } else {
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanNumber"))
        }
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }
}
