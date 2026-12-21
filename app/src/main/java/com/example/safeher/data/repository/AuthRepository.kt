package com.example.safeher.data.repository

import com.example.safeher.utils.FirebaseErrorMapper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.tasks.await

class AuthRepository {
    private val auth: FirebaseAuth?
        get() = try { FirebaseAuth.getInstance() } catch (_: Exception) { null }

    val currentUser: FirebaseUser?
        get() = try { auth?.currentUser } catch (_: Exception) { null }

    suspend fun login(email: String, pass: String): Result<FirebaseUser?> {
        return try {
            val instance = auth ?: return Result.failure(Exception("Firebase is not initialized. Please add google-services.json to your project or use Demo Mode."))
            val result = instance.signInWithEmailAndPassword(email, pass).await()
            Result.success(result.user)
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseErrorMapper.mapException(e)))
        }
    }

    suspend fun register(email: String, pass: String): Result<FirebaseUser?> {
        return try {
            val instance = auth ?: return Result.failure(Exception("Firebase is not initialized. Please add google-services.json to your project or use Demo Mode."))
            val result = instance.createUserWithEmailAndPassword(email, pass).await()
            Result.success(result.user)
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseErrorMapper.mapException(e)))
        }
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            val instance = auth ?: return Result.failure(Exception("Firebase is not initialized. Please add google-services.json to your project or use Demo Mode."))
            instance.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseErrorMapper.mapException(e)))
        }
    }

    fun logout() {
        try {
            auth?.signOut()
        } catch (_: Exception) {
        }
    }
}
