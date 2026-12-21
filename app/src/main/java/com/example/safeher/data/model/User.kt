package com.example.safeher.data.model

data class User(
    val uid: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val bloodGroup: String = "",
    val allergies: String = "",
    val medicalConditions: String = "",
    val medicalNotes: String = "",
    val dateOfBirth: String = "",
    val gender: String = "",
    val address: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "uid" to uid,
        "fullName" to fullName,
        "email" to email,
        "phoneNumber" to phoneNumber,
        "bloodGroup" to bloodGroup,
        "allergies" to allergies,
        "medicalConditions" to medicalConditions,
        "medicalNotes" to medicalNotes,
        "dateOfBirth" to dateOfBirth,
        "gender" to gender,
        "address" to address,
        "createdAt" to createdAt
    )
}
