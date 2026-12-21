package com.example.safeher.services

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager

interface SmsSender {
    fun sendSmsIntent(context: Context, recipients: List<String>, message: String)
    fun sendDirectSms(context: Context, recipients: List<String>, message: String): Boolean
}

class SmsService : SmsSender {
    override fun sendSmsIntent(context: Context, recipients: List<String>, message: String) {
        if (recipients.isEmpty()) return
        val recipientString = recipients.joinToString(";")
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:$recipientString")
            putExtra("sms_body", message)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    override fun sendDirectSms(context: Context, recipients: List<String>, message: String): Boolean {
        return try {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            for (number in recipients) {
                smsManager.sendTextMessage(number, null, message, null, null)
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
