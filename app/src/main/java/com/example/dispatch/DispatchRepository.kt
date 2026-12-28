package com.example.dispatch

import android.content.Context
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class DispatchRequest(
    val id: String,
    val customerUid: String,
    val bookingRef: String,
    val origin: String,
    val destination: String,
    val vehicleType: String,
    val pickupDate: String,
    val contactPhone: String,
    val status: String,
    val price: Long,
    val driverUid: String,
    val driverName: String,
    val driverPhone: String,
    val vehicleNumber: String,
    val createdAt: Long
)

data class DriverProfile(
    val uid: String,
    val name: String,
    val phone: String,
    val vehicleNumber: String,
    val approved: Boolean
)

object DispatchStatus {
    const val REQUESTED = "REQUESTED"
    const val PRICE_PROPOSED = "PRICE_PROPOSED"
    const val QUOTED = "QUOTED"
    const val CONFIRMED = "CONFIRMED"
    const val ASSIGNED = "ASSIGNED"
    const val ACCEPTED = "ACCEPTED"
    const val PICKUP = "PICKUP"
    const val IN_TRANSIT = "IN_TRANSIT"
    const val DELIVERED = "DELIVERED"
    const val CANCELLED = "CANCELLED"

    val CANCELLABLE = setOf(REQUESTED, PRICE_PROPOSED, QUOTED, CONFIRMED)
    val NEXT_DRIVER_STEP = mapOf(ACCEPTED to PICKUP, PICKUP to IN_TRANSIT, IN_TRANSIT to DELIVERED)
}

/** Booking requests shared between the customer, staff and driver phones. */
class DispatchRepository private constructor(context: Context) {

    private val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    private val auth = FirebaseAuth.getInstance()
    private val requests = db.collection("dispatch_requests")
    private val drivers = db.collection("drivers")

    val uid: String? get() = auth.currentUser?.uid

    private fun requireUid(): String = uid ?: throw IllegalStateException("Sign in with Google first.")

    suspend fun createRequest(
        bookingRef: String,
        origin: String,
        destination: String,
        vehicleType: String,
        pickupDate: String,
        contactPhone: String
    ): Result<Unit> = runCatching {
        val me = requireUid()
        val data = mapOf(
            "customerUid" to me,
            "bookingRef" to bookingRef,
            "origin" to origin.take(140),
            "destination" to destination.take(140),
            "vehicleType" to vehicleType.take(100),
            "pickupDate" to pickupDate.take(40),
            "contactPhone" to contactPhone.take(20),
            "status" to DispatchStatus.REQUESTED,
            "price" to 0L,
            "driverUid" to "",
            "driverName" to "",
            "driverPhone" to "",
            "vehicleNumber" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        withTimeoutOrNull(15_000) { requests.document("${me}_$bookingRef").set(data).await(); true }
            ?: throw IllegalStateException("No connection. The request will be sent when you are online.")
    }

    suspend fun cancelByRef(bookingRef: String): Result<Unit> = runCatching {
        val me = requireUid()
        setStatus("${me}_$bookingRef", DispatchStatus.CANCELLED)
        // Also close the matching Full Truck lead so Supply Team stops quoting it
        db.collection("ftl_leads")
            .whereEqualTo("vendorUserId", me)
            .whereEqualTo("bookingRef", bookingRef)
            .get().await()
            .documents
            .forEach {
                it.reference.update(
                    mapOf("leadStatus" to "CANCELLED", "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
    }

    suspend fun setStatus(id: String, status: String) {
        requests.document(id)
            .update(mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    /** Supply Team suggests a price. The customer cannot read it until it is approved. */
    suspend fun proposePrice(id: String, price: Long) {
        val batch = db.batch()
        batch.set(
            requests.document(id).collection("private").document("price"),
            mapOf("price" to price, "byUid" to requireUid())
        )
        batch.update(
            requests.document(id),
            mapOf("status" to DispatchStatus.PRICE_PROPOSED, "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
    }

    suspend fun proposedPrice(id: String): Long? =
        requests.document(id).collection("private").document("price").get().await().getLong("price")

    suspend fun quote(id: String, price: Long) {
        requests.document(id).update(
            mapOf("status" to DispatchStatus.QUOTED, "price" to price, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    suspend fun assignDriver(id: String, driver: DriverProfile) {
        requests.document(id).update(
            mapOf(
                "status" to DispatchStatus.ASSIGNED,
                "driverUid" to driver.uid,
                "driverName" to driver.name,
                "driverPhone" to driver.phone,
                "vehicleNumber" to driver.vehicleNumber,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun declineJob(id: String) {
        requests.document(id).update(
            mapOf(
                "status" to DispatchStatus.CONFIRMED,
                "driverUid" to "",
                "driverName" to "",
                "driverPhone" to "",
                "vehicleNumber" to "",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun registerDriver(name: String, phone: String, vehicleNumber: String) {
        drivers.document(requireUid()).set(
            mapOf("name" to name.trim(), "phone" to phone.trim(), "vehicleNumber" to vehicleNumber.trim().uppercase(), "approved" to false)
        ).await()
    }

    suspend fun approveDriver(driverUid: String) {
        drivers.document(driverUid).update("approved", true).await()
    }

    fun observeAllRequests() = observe(requests)
    fun observeMyRequests(me: String) = observe(requests.whereEqualTo("customerUid", me))
    fun observeMyJobs(me: String) = observe(requests.whereEqualTo("driverUid", me))

    private fun observe(query: Query): Flow<List<DispatchRequest>> = callbackFlow {
        val registration = query.addSnapshotListener { snap, error ->
            if (error != null) close(error)
            else if (snap != null) trySend(snap.documents.map { it.toRequest() }.sortedByDescending { it.createdAt })
        }
        awaitClose { registration.remove() }
    }

    fun observeDrivers(): Flow<List<DriverProfile>> = callbackFlow {
        val registration = drivers.addSnapshotListener { snap, error ->
            if (error != null) close(error)
            else if (snap != null) trySend(snap.documents.map { it.toDriver() })
        }
        awaitClose { registration.remove() }
    }

    fun observeMyDriverProfile(me: String): Flow<DriverProfile?> = callbackFlow {
        val registration = drivers.document(me).addSnapshotListener { snap, error ->
            if (error != null) close(error)
            else trySend(snap?.takeIf { it.exists() }?.toDriver())
        }
        awaitClose { registration.remove() }
    }

    // --- Push tokens: one per account, removed on sign-out ---
    suspend fun registerPushToken(token: String? = null) {
        val me = uid ?: return
        runCatching {
            val value = token ?: FirebaseMessaging.getInstance().token.await()
            db.collection("device_tokens").document(me).set(mapOf("token" to value)).await()
        }
    }

    suspend fun removePushToken() {
        val me = uid ?: return
        runCatching {
            withTimeoutOrNull(5_000) { db.collection("device_tokens").document(me).delete().await() }
        }
    }

    private fun DocumentSnapshot.toRequest() = DispatchRequest(
        id = id,
        customerUid = getString("customerUid").orEmpty(),
        bookingRef = getString("bookingRef").orEmpty(),
        origin = getString("origin").orEmpty(),
        destination = getString("destination").orEmpty(),
        vehicleType = getString("vehicleType").orEmpty(),
        pickupDate = getString("pickupDate").orEmpty(),
        contactPhone = getString("contactPhone").orEmpty(),
        status = getString("status").orEmpty(),
        price = getLong("price") ?: 0L,
        driverUid = getString("driverUid").orEmpty(),
        driverName = getString("driverName").orEmpty(),
        driverPhone = getString("driverPhone").orEmpty(),
        vehicleNumber = getString("vehicleNumber").orEmpty(),
        createdAt = getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()
    )

    private fun DocumentSnapshot.toDriver() = DriverProfile(
        uid = id,
        name = getString("name").orEmpty(),
        phone = getString("phone").orEmpty(),
        vehicleNumber = getString("vehicleNumber").orEmpty(),
        approved = getBoolean("approved") == true
    )

    companion object {
        @Volatile private var instance: DispatchRepository? = null
        fun get(context: Context): DispatchRepository = instance ?: synchronized(this) {
            instance ?: DispatchRepository(context.applicationContext).also { instance = it }
        }
    }
}
