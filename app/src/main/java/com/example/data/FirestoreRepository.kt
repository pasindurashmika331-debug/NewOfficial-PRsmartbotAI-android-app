package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Google Sign-In is required before accessing cloud storage.")

    private fun userDocRef(uid: String) = db.collection("users").document(uid)

    suspend fun upsertUserProfile(
        email: String?,
        displayName: String?,
        photoUrl: String?,
        preferredLanguage: String,
        rememberedName: String?,
        themeDark: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = userDocRef(uid)
            val snapshot = docRef.get().await()
            val safeLang = if (preferredLanguage in setOf("en", "si", "ta")) preferredLanguage else "en"
            if (!snapshot.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    if (!email.isNullOrBlank()) put("email", email.take(200))
                    if (!displayName.isNullOrBlank()) put("displayName", displayName.take(120))
                    if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl.take(1000))
                    put("preferredLanguage", safeLang)
                    if (!rememberedName.isNullOrBlank()) put("rememberedName", rememberedName.take(80))
                    put("themeDark", themeDark)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    if (!email.isNullOrBlank()) put("email", email.take(200))
                    if (!displayName.isNullOrBlank()) put("displayName", displayName.take(120))
                    if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl.take(1000))
                    put("preferredLanguage", safeLang)
                    if (!rememberedName.isNullOrBlank()) put("rememberedName", rememberedName.take(80))
                    put("themeDark", themeDark)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveImageHistory(
        prompt: String,
        thumbnailBase64: String?,
        aspectRatio: String,
        imageToImage: Boolean
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/image_history"
        return try {
            val uid = requireUserId()
            val safeRatio = if (aspectRatio in setOf("1:1", "16:9", "9:16", "4:3", "3:4")) aspectRatio else "1:1"
            val docRef = userDocRef(uid).collection("image_history").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("prompt", prompt.trim().ifBlank { "AI Generated Image" }.take(2000))
                if (!thumbnailBase64.isNullOrBlank() && thumbnailBase64.length <= 450_000) {
                    put("thumbnailBase64", thumbnailBase64)
                }
                put("aspectRatio", safeRatio)
                put("imageToImage", imageToImage)
                put("createdAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeImageHistory(uid: String): Flow<List<ImageHistoryDoc>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/image_history"
        emitAll(
            userDocRef(uid)
                .collection("image_history")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ImageHistoryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun deleteImageHistoryItem(imageId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/image_history/$imageId"
        return try {
            val uid = requireUserId()
            require(imageId.isNotBlank()) { "Image ID must not be blank" }
            val docRef = userDocRef(uid).collection("image_history").document(imageId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitContactMessage(
        name: String,
        email: String,
        message: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/contact_messages"
        return try {
            val uid = requireUserId()
            val trimmedName = name.trim().take(120)
            val trimmedEmail = email.trim().take(200)
            val trimmedMessage = message.trim().take(4000)
            require(trimmedName.isNotEmpty()) { "Name is required" }
            require(trimmedEmail.length >= 3) { "Valid email is required" }
            require(trimmedMessage.isNotEmpty()) { "Message is required" }

            val docRef = userDocRef(uid).collection("contact_messages").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to trimmedName,
                "email" to trimmedEmail,
                "message" to trimmedMessage,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
