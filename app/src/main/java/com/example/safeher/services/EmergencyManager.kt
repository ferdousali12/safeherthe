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
        useDirectSms: Boolean = false,
        onAlertCreated: (Double, Double, String) -> Unit
    ) {
        val location = locationProvider.getCurrentLocation()
        val lat = location?.latitude ?: 0.0
        val lng = location?.longitude ?: 0.0
        val mapsUrl = locationProvider.getGoogleMapsUrl(lat, lng)

        onAlertCreated(lat, lng, mapsUrl)

        val alertMessage = "EMERGENCY ALERT! I need immediate help. My live location: $mapsUrl"

        if (recipients.isNotEmpty()) {
            if (useDirectSms) {
                val sent = smsSender.sendDirectSms(context, recipients, alertMessage)
                if (!sent) {
                    smsSender.sendSmsIntent(context, recipients, alertMessage)
                }
            } else {
                smsSender.sendSmsIntent(context, recipients, alertMessage)
            }
        }

        if (!preferredPhone.isNullOrBlank()) {
            phoneCaller.makeCall(context, preferredPhone)
        }
    }
}
