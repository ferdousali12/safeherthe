package com.example.safeher.data.repository

import com.example.safeher.data.model.User
import com.example.safeher.utils.FirebaseErrorMapper
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class UserRepository {
    private val firestore: FirebaseFirestore?
        get() = try { FirebaseFirestore.getInstance() } catch (_: Exception) { null }

    suspend fun saveUser(user: User): Result<Unit> {
        return try {
            val instance = firestore ?: return Result.failure(Exception("Firebase is not initialized."))
            instance.collection("users").document(user.uid).set(user.toMap()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseErrorMapper.mapException(e)))
        }
    }

    suspend fun getUser(uid: String): Result<User?> {
        return try {
            val instance = firestore ?: return Result.failure(Exception("Firebase is not initialized."))
            val doc = instance.collection("users").document(uid).get().await()
            val user = doc.toObject(User::class.java)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseErrorMapper.mapException(e)))
        }
    }
}
