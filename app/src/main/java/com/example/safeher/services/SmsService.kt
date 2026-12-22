package com.example.safeher.services

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager

interface SmsSender {
    fun sendSmsIntent(context: Context, recipients: List<String>, message: String): Boolean
    fun sendDirectSms(context: Context, recipients: List<String>, message: String): List<String>
}

class SmsService : SmsSender {
    override fun sendSmsIntent(context: Context, recipients: List<String>, message: String): Boolean {
        if (recipients.isEmpty()) return false
        val recipientString = recipients.joinToString(";")
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:$recipientString")
            putExtra("sms_body", message)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun sendDirectSms(context: Context, recipients: List<String>, message: String): List<String> {
        val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        } ?: return recipients

        return recipients.filter { number ->
            try {
                val parts = smsManager.divideMessage(message)
                if (parts.size == 1) {
                    smsManager.sendTextMessage(number, null, message, null, null)
                } else {
                    smsManager.sendMultipartTextMessage(number, null, parts, null, null)
                }
                false
            } catch (_: Exception) {
                true
            }
        }
    }
}
