package com.example.firebase

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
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

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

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
    // Never write user identifiers or emails to Logcat
    Log.e("FirestoreError", "${operationType.value} $path failed: ${rootError.javaClass.simpleName}")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = "CUSTOMER",
    val companyName: String = "",
    val kycDone: Boolean = false,
    val walletBalance: Double = 4250.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudTrip(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookingRef: String = "",
    val originCity: String = "",
    val destCity: String = "",
    val vehicleTypeName: String = "",
    val goodsName: String = "",
    val loadType: String = "Full Truck",
    val distanceKm: Long = 0L,
    val estimatedFare: Double = 0.0,
    val status: String = "Confirmed",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "user",
    val text: String = "",
    val modelName: String = "gemini-4-hydrogen",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudDocAnalysis(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fileName: String = "",
    val mimeType: String = "",
    val question: String = "",
    val summary: String = "",
    val extractedData: String = "",
    val modelName: String = "gemini-4-hydrogen",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudDecisionCheck(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cargoDescription: String = "",
    val originCity: String = "",
    val destCity: String = "",
    val allowed: Boolean = true,
    val decision: String = "APPROVED",
    val riskScore: Long = 0L,
    val recommendedVehicle: String = "",
    val reasoning: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
