package com.example.safeher.data.repository

import com.example.safeher.data.model.Contact
import com.example.safeher.utils.FirebaseErrorMapper
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class ContactRepository {
    private val firestore: FirebaseFirestore?
        get() = try { FirebaseFirestore.getInstance() } catch (_: Exception) { null }

    suspend fun addContact(contact: Contact): Result<String> {
        return try {
            val instance = firestore ?: return Result.failure(Exception("Firebase is not initialized."))
            val collection = instance.collection("users").document(contact.userId).collection("contacts")
            val snapshot = collection
                .whereEqualTo("phoneNumber", contact.phoneNumber)
                .get()
                .await()

            if (!snapshot.isEmpty) {
                return Result.failure(Exception("Contact with this phone number already exists."))
            }

            val docRef = collection.document()
            val newContact = contact.copy(id = docRef.id)
            docRef.set(newContact.toMap()).await()
            Result.success(newContact.id)
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseErrorMapper.mapException(e)))
        }
    }

    suspend fun updateContact(contact: Contact): Result<Unit> {
        return try {
            val instance = firestore ?: return Result.failure(Exception("Firebase is not initialized."))
            instance.collection("users").document(contact.userId).collection("contacts").document(contact.id).set(contact.toMap()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseErrorMapper.mapException(e)))
        }
    }

    suspend fun getContacts(userId: String): Result<List<Contact>> {
        return try {
            val instance = firestore ?: return Result.failure(Exception("Firebase is not initialized."))
            val snapshot = instance.collection("users").document(userId).collection("contacts").get().await()
            val contacts = snapshot.documents.mapNotNull { it.toObject(Contact::class.java) }
            Result.success(contacts)
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseErrorMapper.mapException(e)))
        }
    }

    suspend fun deleteContact(userId: String, contactId: String): Result<Unit> {
        return try {
            val instance = firestore ?: return Result.failure(Exception("Firebase is not initialized."))
            instance.collection("users").document(userId).collection("contacts").document(contactId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(FirebaseErrorMapper.mapException(e)))
        }
    }
}
