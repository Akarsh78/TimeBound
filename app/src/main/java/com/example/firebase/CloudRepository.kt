package com.example.firebase

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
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

/**
 * Cloud persistence repository backed by the provisioned named Firestore database.
 * Strictly scopes all reads/writes under /users/{uid}/... matching firestore.rules.
 */
class CloudRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync cloud data.")

    fun currentUidOrNull(): String? = auth.currentUser?.uid

    // --- Profile ---
    suspend fun ensureCloudProfile(displayName: String, role: String): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.take(100).ifBlank { "TIME BOUND User" },
                    "role" to role.takeIf { it in setOf("CUSTOMER", "DRIVER", "SUPER_ADMIN") }.let { it ?: "CUSTOMER" },
                    "kycDone" to false,
                    "walletBalance" to 4250.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Trips ---
    fun observeCloudTrips(userId: String): Flow<List<CloudTrip>> = flow {
        val path = "users/$userId/trips"
        emitAll(
            db.collection("users").document(userId).collection("trips")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(CloudTrip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveCloudTrip(
        bookingRef: String,
        originCity: String,
        destCity: String,
        vehicleTypeName: String,
        goodsName: String,
        loadType: String,
        distanceKm: Int,
        estimatedFare: Double,
        status: String = "Confirmed"
    ): Result<Unit> {
        var path = "users/unauthenticated/trips"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("trips").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "bookingRef" to bookingRef.take(40),
                "originCity" to originCity.take(80),
                "destCity" to destCity.take(80),
                "vehicleTypeName" to vehicleTypeName.take(80),
                "goodsName" to goodsName.take(120),
                "loadType" to if (loadType == "Part Load") "Part Load" else "Full Truck",
                "distanceKm" to distanceKm.coerceIn(1, 10000).toLong(),
                "estimatedFare" to estimatedFare.coerceIn(0.0, 5000000.0),
                "status" to status,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Chat History ---
    fun observeChatMessages(userId: String): Flow<List<CloudChatMessage>> = flow {
        val path = "users/$userId/chat_messages"
        emitAll(
            db.collection("users").document(userId).collection("chat_messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(CloudChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveChatMessage(sender: String, text: String, modelName: String): Result<Unit> {
        var path = "users/unauthenticated/chat_messages"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("chat_messages").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "sender" to if (sender == "model") "model" else "user",
                "text" to text.take(20000).ifBlank { "(empty)" },
                "modelName" to modelName.take(80),
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Document Analyses ---
    fun observeDocAnalyses(userId: String): Flow<List<CloudDocAnalysis>> = flow {
        val path = "users/$userId/doc_analyses"
        emitAll(
            db.collection("users").document(userId).collection("doc_analyses")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(CloudDocAnalysis::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveDocAnalysis(
        fileName: String,
        mimeType: String,
        question: String?,
        summary: String,
        extractedData: String?,
        modelName: String
    ): Result<Unit> {
        var path = "users/unauthenticated/doc_analyses"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("doc_analyses").document()
            path = ref.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("fileName", fileName.take(180).ifBlank { "document" })
                put("mimeType", mimeType.take(120).ifBlank { "application/octet-stream" })
                if (!question.isNullOrBlank()) put("question", question.take(1000))
                put("summary", summary.take(20000).ifBlank { "No summary returned." })
                if (!extractedData.isNullOrBlank()) put("extractedData", extractedData.take(20000))
                put("modelName", modelName.take(80))
                put("createdAt", FieldValue.serverTimestamp())
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Decision Checks ---
    fun observeDecisionChecks(userId: String): Flow<List<CloudDecisionCheck>> = flow {
        val path = "users/$userId/decision_checks"
        emitAll(
            db.collection("users").document(userId).collection("decision_checks")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(CloudDecisionCheck::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveDecisionCheck(
        cargoDescription: String,
        originCity: String,
        destCity: String,
        allowed: Boolean,
        decision: String,
        riskScore: Int,
        recommendedVehicle: String,
        reasoning: String
    ): Result<Unit> {
        var path = "users/unauthenticated/decision_checks"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("decision_checks").document()
            path = ref.path
            val safeDecision = decision.takeIf { it in setOf("APPROVED", "RESTRICTED", "REVIEW_REQUIRED") } ?: "REVIEW_REQUIRED"
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("cargoDescription", cargoDescription.take(1000))
                if (originCity.isNotBlank()) put("originCity", originCity.take(80))
                if (destCity.isNotBlank()) put("destCity", destCity.take(80))
                put("allowed", allowed)
                put("decision", safeDecision)
                put("riskScore", riskScore.coerceIn(0, 100).toLong())
                put("recommendedVehicle", recommendedVehicle.take(120).ifBlank { "Container • 32ft" })
                put("reasoning", reasoning.take(5000).ifBlank { "Evaluated." })
                put("createdAt", FieldValue.serverTimestamp())
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
