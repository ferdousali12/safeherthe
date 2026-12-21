package com.example.safeher.utils

object FirebaseErrorMapper {
    fun mapException(e: Throwable): String {
        val msg = e.message ?: ""
        return when {
            msg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ->
                "Firebase Auth is not enabled. Please enable 'Email/Password' under Authentication -> Sign-in method in your Firebase Console."
            msg.contains("USER_NOT_FOUND", ignoreCase = true) || msg.contains("user-not-found", ignoreCase = true) ->
                "No account found with this email address. Please register first."
            msg.contains("WRONG_PASSWORD", ignoreCase = true) || msg.contains("wrong-password", ignoreCase = true) ||
            msg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) || msg.contains("invalid-credential", ignoreCase = true) ->
                "Incorrect password. Please try again."
            msg.contains("EMAIL_ALREADY_IN_USE", ignoreCase = true) || msg.contains("email-already-in-use", ignoreCase = true) ->
                "An account with this email address already exists. Please login instead."
            msg.contains("INVALID_EMAIL", ignoreCase = true) || msg.contains("invalid-email", ignoreCase = true) ->
                "Please enter a valid email address."
            msg.contains("NETWORK_ERROR", ignoreCase = true) || msg.contains("network", ignoreCase = true) || msg.contains("Unable to resolve host", ignoreCase = true) ->
                "Network error: Please check your internet connection and try again."
            msg.contains("Firebase is not initialized", ignoreCase = true) ->
                "Firebase is not initialized. Please add google-services.json to the app/ directory."
            msg.contains("PERMISSION_DENIED", ignoreCase = true) ->
                "Firestore Permission Denied. Please set up your Cloud Firestore Security Rules."
            else -> e.localizedMessage ?: "An unexpected error occurred. Please try again."
        }
    }
}
