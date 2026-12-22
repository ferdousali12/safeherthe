package com.example.safeher.services

import android.content.Context

class EmergencyManager(
    private val locationProvider: LocationProvider,
    private val smsSender: SmsSender,
    private val phoneCaller: PhoneCaller
) {
    suspend fun executeSOS(
        context: Context,
        recipients: List<String>,
        preferredPhone: String?,
        message: String = "EMERGENCY ALERT! I need immediate help.",
        onAlertCreated: (Double?, Double?, String) -> Unit
    ): String {
        if (!preferredPhone.isNullOrBlank()) phoneCaller.makeCall(context, preferredPhone)

        val location = locationProvider.getCurrentLocation()
        val locationText = location?.let {
            "My location: ${locationProvider.getGoogleMapsUrl(it.latitude, it.longitude)}"
        } ?: "Location unavailable"
        val numbers = recipients.distinct()
        val status = if (numbers.isEmpty()) {
            "No trusted contacts available."
        } else {
            val pending = smsSender.sendDirectSms(context, numbers, "$message $locationText")
            when {
                pending.isEmpty() -> "SMS submitted to the phone for sending."
                smsSender.sendSmsIntent(context, pending, "$message $locationText") ->
                    "Open your messaging app to confirm any unsent texts."
                else -> "Some texts could not be submitted. Call your trusted contacts."
            }
        }
        onAlertCreated(location?.latitude, location?.longitude, locationText)
        return status
    }
}
