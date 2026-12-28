package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.model.FtlLeadStatus
import com.example.data.model.RateStatus
import com.example.data.model.UserRole
import com.example.data.model.VendorQuoteResponse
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Central Firestore repository for Supply Team manual FTL rate management.
 * All writes enforce split visibility: internal proposed rates and internal notes
 * are stored exclusively in /ftl_leads/{leadId}/internal_rates/{rateId}.
 */
class FtlRateRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val RATE_SETTINGS_DOC_ID = "rate_settings"
        const val BOOTSTRAP_OWNER_EMAIL = "akarshsrivastava088@gmail.com"
        private val VALID_ROLES = setOf(
            UserRole.OWNER,
            UserRole.SUPER_ADMIN,
            UserRole.ADMIN,
            UserRole.SUPPLY_TEAM,
            UserRole.OPERATIONS,
            UserRole.SELLER,
            UserRole.DRIVER,
            UserRole.CUSTOMER
        )
    }

    private val auth get() = Firebase.auth

    private fun requireSignedInUser(): Triple<String, String, String> {
        val user = auth.currentUser
            ?: throw IllegalStateException("Please sign in with Google to access central FTL operations.")
        val uid = user.uid
        val name = user.displayName?.takeIf { it.isNotBlank() } ?: user.email ?: "TIME BOUND User"
        val email = user.email ?: ""
        return Triple(uid, name, email)
    }

    private fun isBootstrapOwner(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(BOOTSTRAP_OWNER_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    fun currentUidOrNull(): String? = auth.currentUser?.uid

    suspend fun resolveEffectiveRole(uid: String): String {
        if (isBootstrapOwner()) return UserRole.OWNER
        return try {
            val snap = db.collection("roles").document(uid).get().await()
            if (snap.exists() && snap.getBoolean("active") == true) {
                snap.getString("role")?.takeIf { it in VALID_ROLES } ?: UserRole.CUSTOMER
            } else {
                UserRole.CUSTOMER
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            UserRole.CUSTOMER
        }
    }

    private fun isValidDateIso(dateStr: String): Boolean {
        return try {
            val clean = dateStr.trim()
            if (clean.length < 8) return false
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val parsed = sdf.parse(clean) ?: return false
            val todayStr = sdf.format(Date())
            val today = sdf.parse(todayStr) ?: return false
            !parsed.before(today)
        } catch (_: Exception) {
            false
        }
    }

    // --- Role Management ---
    fun observeMyRole(uid: String): Flow<CloudRoleAssignment?> = flow {
        val path = "roles/$uid"
        emitAll(
            db.collection("roles").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(CloudRoleAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    handleFirestoreError(fe ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeAllRoles(): Flow<List<CloudRoleAssignment>> = flow {
        val path = "roles"
        emitAll(
            db.collection("roles")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudRoleAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun assignRole(
        targetUid: String,
        targetEmail: String,
        targetDisplayName: String,
        role: String,
        active: Boolean,
        employeeId: String = ""
    ): Result<Unit> {
        val cleanUid = targetUid.trim()
        val path = "roles/$cleanUid"
        return try {
            val (actorUid, actorName, _) = requireSignedInUser()
            val actorRole = resolveEffectiveRole(actorUid)
            if (actorRole !in setOf(UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN)) {
                throw SecurityException("Only Owner or Admin can assign team roles.")
            }
            if (!cleanUid.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
                throw IllegalArgumentException("Enter a valid Firebase User ID (UID).")
            }
            if (role !in VALID_ROLES) {
                throw IllegalArgumentException("Unsupported role: $role")
            }
            val ref = db.collection("roles").document(cleanUid)
            val existing = ref.get().await()
            val batch = db.batch()
            if (existing.exists()) {
                val updates = buildMap<String, Any> {
                    put("userId", cleanUid)
                    if (targetEmail.isNotBlank()) put("email", targetEmail.trim().take(160))
                    if (targetDisplayName.isNotBlank()) put("displayName", targetDisplayName.trim().take(100))
                    if (employeeId.isNotBlank()) put("employeeId", employeeId.trim().take(40))
                    put("role", role)
                    put("active", active)
                    put("assignedByUid", actorUid)
                    put("assignedByName", actorName.take(100))
                    put("createdAt", existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.update(ref, updates)
            } else {
                val payload = buildMap<String, Any> {
                    put("userId", cleanUid)
                    if (targetEmail.isNotBlank()) put("email", targetEmail.trim().take(160))
                    if (targetDisplayName.isNotBlank()) put("displayName", targetDisplayName.trim().take(100))
                    if (employeeId.isNotBlank()) put("employeeId", employeeId.trim().take(40))
                    put("role", role)
                    put("active", active)
                    put("assignedByUid", actorUid)
                    put("assignedByName", actorName.take(100))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(ref, payload)
            }
            val logRef = db.collection("audit_logs").document()
            batch.set(
                logRef,
                mapOf(
                    "actorUid" to actorUid,
                    "actorName" to actorName.take(100),
                    "actorRole" to actorRole,
                    "action" to "ROLE_ASSIGNED",
                    "entityType" to "ROLE",
                    "entityRef" to cleanUid.take(80),
                    "details" to "Assigned $role (active=$active) to ${targetEmail.ifBlank { cleanUid }}.",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- FTL Rate Settings ---
    fun observeRateSettings(): Flow<CloudFtlRateSettings> = flow {
        val path = "ftl_config/$RATE_SETTINGS_DOC_ID"
        emitAll(
            db.collection("ftl_config").document(RATE_SETTINGS_DOC_ID)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) {
                        CloudFtlRateSettings(approvalRequired = true, negotiationEnabled = true)
                    } else {
                        snap.toObject(CloudFtlRateSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: CloudFtlRateSettings(approvalRequired = true, negotiationEnabled = true)
                    }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    handleFirestoreError(fe ?: error, OperationType.GET, path)
                    emit(CloudFtlRateSettings(approvalRequired = true, negotiationEnabled = true))
                }
        )
    }

    suspend fun updateRateSettings(
        approvalRequired: Boolean,
        negotiationEnabled: Boolean
    ): Result<Unit> {
        val path = "ftl_config/$RATE_SETTINGS_DOC_ID"
        return try {
            val (actorUid, actorName, _) = requireSignedInUser()
            val actorRole = resolveEffectiveRole(actorUid)
            if (actorRole !in setOf(UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN)) {
                throw SecurityException("Only Owner or Admin can modify rate approval or negotiation settings.")
            }
            val batch = db.batch()
            val ref = db.collection("ftl_config").document(RATE_SETTINGS_DOC_ID)
            batch.set(
                ref,
                mapOf(
                    "approvalRequired" to approvalRequired,
                    "negotiationEnabled" to negotiationEnabled,
                    "updatedByUid" to actorUid,
                    "updatedByName" to actorName.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("audit_logs").document(),
                mapOf(
                    "actorUid" to actorUid,
                    "actorName" to actorName.take(100),
                    "actorRole" to actorRole,
                    "action" to "FTL_SETTINGS_UPDATED",
                    "entityType" to "FTL_CONFIG",
                    "entityRef" to RATE_SETTINGS_DOC_ID,
                    "details" to "approvalRequired=$approvalRequired, negotiationEnabled=$negotiationEnabled",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Leads Streams ---
    fun observeAllLeads(): Flow<List<CloudFtlLead>> = flow {
        val path = "ftl_leads"
        emitAll(
            db.collection("ftl_leads")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudFtlLead::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeVendorLeads(vendorUid: String): Flow<List<CloudFtlLead>> = flow {
        val path = "ftl_leads"
        emitAll(
            db.collection("ftl_leads")
                .whereEqualTo("vendorUserId", vendorUid)
                .snapshots()
                .map { snap ->
                    // Sorted here so that no composite Firestore index is needed
                    snap.toObjects(CloudFtlLead::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeInternalRates(leadId: String): Flow<List<CloudInternalRateRevision>> = flow {
        val path = "ftl_leads/$leadId/internal_rates"
        emitAll(
            db.collection("ftl_leads").document(leadId).collection("internal_rates")
                .orderBy("revisionNumber", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudInternalRateRevision::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeRateHistory(leadId: String): Flow<List<CloudRateHistoryEvent>> = flow {
        val path = "ftl_leads/$leadId/rate_history"
        emitAll(
            db.collection("ftl_leads").document(leadId).collection("rate_history")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudRateHistoryEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAuditLogs(): Flow<List<CloudAuditLog>> = flow {
        val path = "audit_logs"
        emitAll(
            db.collection("audit_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(120)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    // --- Create New FTL Lead (Zero Automatic Rate!) ---
    suspend fun createFtlLead(
        idempotencyKey: String,
        bookingRef: String,
        vendorCompany: String,
        originCity: String,
        originAddress: String,
        destCity: String,
        destState: String,
        destAddress: String,
        extraLoadingStops: List<String>,
        extraUnloadingStops: List<String>,
        vehicleTypeName: String,
        goodsName: String,
        materialDescription: String,
        weightTons: Double,
        preferredLoadingDate: String,
        distanceKm: Int,
        pickupDate: String = "",
        pickupTime: String = "",
        pickupDateTimeIso: String = "",
        pickupContactName: String = "",
        pickupContactMobile: String = "",
        deliveryDate: String = "",
        deliveryTime: String = "",
        deliveryDateTimeIso: String = "",
        deliveryContactName: String = "",
        deliveryContactMobile: String = "",
        numberOfVehicles: Int = 1,
        quantityDescription: String = "",
        loadingInstructions: String = "",
        unloadingInstructions: String = "",
        specialRequirements: String = "",
        gstNumber: String = "",
        supportingDocName: String = "",
        additionalRemarks: String = ""
    ): Result<String> {
        val safeKey = idempotencyKey.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "ftl_leads/$safeKey"
        return try {
            val (uid, name, _) = requireSignedInUser()
            if (safeKey.length < 6) {
                throw IllegalArgumentException("Invalid lead idempotency key.")
            }
            if (originCity.isBlank() || destCity.isBlank()) {
                throw IllegalArgumentException("Origin and destination cities are required.")
            }
            if (pickupDate.isBlank() || pickupTime.isBlank() || pickupDateTimeIso.isBlank() ||
                deliveryDate.isBlank() || deliveryTime.isBlank() || deliveryDateTimeIso.isBlank()
            ) {
                throw IllegalArgumentException("Pickup and delivery date/time are mandatory for FTL bookings.")
            }
            val leadRef = db.collection("ftl_leads").document(safeKey)
            val existing = leadRef.get().await()
            if (existing.exists()) {
                // Idempotent duplicate submission guard: return existing booking ref safely
                return Result.success(existing.getString("bookingRef") ?: bookingRef)
            }

            val actorRole = resolveEffectiveRole(uid)
            val payload = buildMap<String, Any> {
                put("bookingRef", bookingRef.take(40))
                put("idempotencyKey", safeKey)
                put("vendorUserId", uid)
                if (name.isNotBlank()) put("vendorName", name.take(120))
                if (vendorCompany.isNotBlank()) put("vendorCompany", vendorCompany.trim().take(140))
                put("originCity", originCity.trim().take(100))
                if (originAddress.isNotBlank()) put("originAddress", originAddress.trim().take(300))
                put("destCity", destCity.trim().take(100))
                if (destState.isNotBlank()) put("destState", destState.trim().take(80))
                if (destAddress.isNotBlank()) put("destAddress", destAddress.trim().take(300))
                val cleanLoad = extraLoadingStops.map { it.trim().take(200) }.filter { it.isNotEmpty() }.take(5)
                val cleanUnload = extraUnloadingStops.map { it.trim().take(200) }.filter { it.isNotEmpty() }.take(5)
                if (cleanLoad.isNotEmpty()) put("extraLoadingStops", cleanLoad)
                if (cleanUnload.isNotEmpty()) put("extraUnloadingStops", cleanUnload)
                put("vehicleTypeName", vehicleTypeName.trim().take(100))
                put("goodsName", goodsName.trim().take(120))
                if (materialDescription.isNotBlank()) put("materialDescription", materialDescription.trim().take(500))
                if (weightTons > 0.0 && weightTons.isFinite()) put("weightTons", weightTons.coerceIn(0.0, 500.0))
                if (preferredLoadingDate.isNotBlank()) put("preferredLoadingDate", preferredLoadingDate.trim().take(30))
                put("pickupDate", pickupDate.trim().take(20))
                put("pickupTime", pickupTime.trim().take(16))
                put("pickupDateTimeIso", pickupDateTimeIso.trim().take(40))
                if (pickupContactName.isNotBlank()) put("pickupContactName", pickupContactName.trim().take(100))
                if (pickupContactMobile.isNotBlank()) put("pickupContactMobile", pickupContactMobile.trim().take(20))
                put("deliveryDate", deliveryDate.trim().take(20))
                put("deliveryTime", deliveryTime.trim().take(16))
                put("deliveryDateTimeIso", deliveryDateTimeIso.trim().take(40))
                if (deliveryContactName.isNotBlank()) put("deliveryContactName", deliveryContactName.trim().take(100))
                if (deliveryContactMobile.isNotBlank()) put("deliveryContactMobile", deliveryContactMobile.trim().take(20))
                put("numberOfVehicles", numberOfVehicles.coerceIn(1, 100).toLong())
                if (quantityDescription.isNotBlank()) put("quantityDescription", quantityDescription.trim().take(160))
                if (loadingInstructions.isNotBlank()) put("loadingInstructions", loadingInstructions.trim().take(500))
                if (unloadingInstructions.isNotBlank()) put("unloadingInstructions", unloadingInstructions.trim().take(500))
                if (specialRequirements.isNotBlank()) put("specialRequirements", specialRequirements.trim().take(500))
                if (gstNumber.isNotBlank()) put("gstNumber", gstNumber.trim().take(20))
                if (supportingDocName.isNotBlank()) put("supportingDocName", supportingDocName.trim().take(180))
                if (additionalRemarks.isNotBlank()) put("additionalRemarks", additionalRemarks.trim().take(1000))
                put("sellerResponseStatus", "UNASSIGNED")
                put("distanceKm", distanceKm.coerceIn(1, 10000).toLong())
                put("leadStatus", FtlLeadStatus.NEW_LEAD)
                put("rateStatus", RateStatus.RATE_PENDING)
                put("activeRevisionNumber", 0L)
                put("vendorResponseStatus", VendorQuoteResponse.NONE)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(leadRef, payload)
            batch.set(
                db.collection("audit_logs").document(),
                mapOf(
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to actorRole,
                    "action" to "FTL_LEAD_CREATED",
                    "entityType" to "FTL_LEAD",
                    "entityRef" to bookingRef.take(80),
                    "details" to "Created FTL lead ${originCity.trim()} -> ${destCity.trim()} ($vehicleTypeName). Rate Pending.",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(bookingRef)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Supply Team: Save Draft or Create New Manual Rate Revision ---
    suspend fun saveManualRate(
        leadId: String,
        proposedFreightRate: Double,
        additionalCharges: Double,
        vehicleType: String,
        origin: String,
        destination: String,
        validUntil: String,
        quotationRemarks: String,
        internalNotes: String,
        forceNewRevision: Boolean = false
    ): Result<String> {
        val path = "ftl_leads/$leadId/internal_rates"
        return try {
            val (uid, name, _) = requireSignedInUser()
            val role = resolveEffectiveRole(uid)
            if (role !in setOf(UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.SUPPLY_TEAM)) {
                throw SecurityException("Only Supply Team or Owner/Admin can enter or revise FTL rates.")
            }
            if (!proposedFreightRate.isFinite() || proposedFreightRate <= 0.0) {
                throw IllegalArgumentException("Proposed freight rate must be greater than zero.")
            }
            if (!additionalCharges.isFinite() || additionalCharges < 0.0) {
                throw IllegalArgumentException("Additional charges cannot be negative.")
            }
            if (vehicleType.isBlank() || origin.isBlank() || destination.isBlank()) {
                throw IllegalArgumentException("Vehicle type, origin, and destination are required.")
            }
            if (!isValidDateIso(validUntil)) {
                throw IllegalArgumentException("Quotation validity date must be today or a future date (YYYY-MM-DD).")
            }

            val totalAmount = proposedFreightRate + additionalCharges
            val leadRef = db.collection("ftl_leads").document(leadId)
            val leadSnap = leadRef.get().await()
            if (!leadSnap.exists()) throw IllegalStateException("FTL lead not found.")
            val bookingRef = leadSnap.getString("bookingRef") ?: leadId
            val currentRateStatus = leadSnap.getString("rateStatus") ?: RateStatus.RATE_PENDING
            val currentLeadStatus = leadSnap.getString("leadStatus") ?: FtlLeadStatus.NEW_LEAD
            val activeRev = leadSnap.getLong("activeRevisionNumber") ?: 0L

            val ratesSnap = leadRef.collection("internal_rates")
                .whereEqualTo("currentRevision", true)
                .get()
                .await()
            val activeDoc = ratesSnap.documents.firstOrNull()
            val activeDocStatus = activeDoc?.getString("rateStatus")
            if (currentLeadStatus == FtlLeadStatus.CANCELLED || currentLeadStatus in FtlLeadStatus.CONFIRMED_AND_ACTIVE) {
                throw IllegalStateException("This order is confirmed or cancelled, so its rate can no longer change.")
            }

            val mustCreateRevision = forceNewRevision || activeDoc == null || activeDocStatus in setOf(
                RateStatus.PENDING_APPROVAL,
                RateStatus.RATE_APPROVED,
                RateStatus.RATE_SHARED,
                RateStatus.RATE_REJECTED
            )

            val batch = db.batch()
            val newRateStatus = if (activeRev > 0 && mustCreateRevision) RateStatus.RATE_REVISED else RateStatus.RATE_ENTERED
            val newLeadStatus = if (currentLeadStatus == FtlLeadStatus.NEGOTIATION) FtlLeadStatus.NEGOTIATION else FtlLeadStatus.RATE_ENTERED
            val targetRevNumber = if (mustCreateRevision) activeRev + 1L else activeRev.coerceAtLeast(1L)

            val targetRateRef = if (mustCreateRevision) {
                activeDoc?.reference?.let { prevRef ->
                    batch.update(
                        prevRef,
                        mapOf(
                            "currentRevision" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                leadRef.collection("internal_rates").document()
            } else {
                activeDoc!!.reference
            }

            if (mustCreateRevision) {
                val payload = buildMap<String, Any> {
                    put("leadId", leadId)
                    put("revisionNumber", targetRevNumber)
                    put("currentRevision", true)
                    put("proposedFreightRate", proposedFreightRate)
                    put("additionalCharges", additionalCharges)
                    put("totalAmount", totalAmount)
                    put("vehicleType", vehicleType.trim().take(100))
                    put("origin", origin.trim().take(140))
                    put("destination", destination.trim().take(140))
                    put("validUntil", validUntil.trim().take(30))
                    if (quotationRemarks.isNotBlank()) put("quotationRemarks", quotationRemarks.trim().take(1000))
                    if (internalNotes.isNotBlank()) put("internalNotes", internalNotes.trim().take(2000))
                    put("rateStatus", newRateStatus)
                    put("enteredByUid", uid)
                    put("enteredByName", name.take(100))
                    put("enteredAt", FieldValue.serverTimestamp())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(targetRateRef, payload)
            } else {
                val updates = buildMap<String, Any> {
                    put("proposedFreightRate", proposedFreightRate)
                    put("additionalCharges", additionalCharges)
                    put("totalAmount", totalAmount)
                    put("vehicleType", vehicleType.trim().take(100))
                    put("origin", origin.trim().take(140))
                    put("destination", destination.trim().take(140))
                    put("validUntil", validUntil.trim().take(30))
                    if (quotationRemarks.isNotBlank()) put("quotationRemarks", quotationRemarks.trim().take(1000))
                    if (internalNotes.isNotBlank()) put("internalNotes", internalNotes.trim().take(2000))
                    put("rateStatus", activeDocStatus ?: RateStatus.RATE_ENTERED)
                    put("currentRevision", true)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.update(targetRateRef, updates)
            }

            // Update ONLY non-confidential status fields on public lead doc
            batch.update(
                leadRef,
                mapOf(
                    "leadStatus" to newLeadStatus,
                    "rateStatus" to newRateStatus,
                    "activeRevisionNumber" to targetRevNumber,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val action = when {
                activeRev == 0L -> "RATE_ENTERED"
                mustCreateRevision -> "RATE_REVISED"
                else -> "RATE_UPDATED"
            }
            batch.set(
                leadRef.collection("rate_history").document(),
                mapOf(
                    "leadId" to leadId,
                    "action" to action,
                    "revisionNumber" to targetRevNumber,
                    "previousStatus" to currentRateStatus,
                    "newStatus" to newRateStatus,
                    "amountSnapshot" to totalAmount,
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to role,
                    "remarks" to quotationRemarks.trim().take(1000).ifBlank { "Manual rate saved (Rev $targetRevNumber)." },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("audit_logs").document(),
                mapOf(
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to role,
                    "action" to action,
                    "entityType" to "FTL_RATE",
                    "entityRef" to bookingRef.take(80),
                    "details" to "Rev $targetRevNumber saved ($newRateStatus) • Total ₹${totalAmount.toLong()}.",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(targetRateRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitRateForApproval(leadId: String, rateId: String): Result<Unit> {
        val path = "ftl_leads/$leadId/internal_rates/$rateId"
        return try {
            val (uid, name, _) = requireSignedInUser()
            val role = resolveEffectiveRole(uid)
            if (role !in setOf(UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.SUPPLY_TEAM)) {
                throw SecurityException("Only Supply Team or Owner/Admin can submit rates for approval.")
            }
            val leadRef = db.collection("ftl_leads").document(leadId)
            val rateRef = leadRef.collection("internal_rates").document(rateId)
            val leadSnap = leadRef.get().await()
            val rateSnap = rateRef.get().await()
            if (!leadSnap.exists() || !rateSnap.exists()) throw IllegalStateException("Lead or rate revision not found.")
            val prevStatus = rateSnap.getString("rateStatus") ?: RateStatus.RATE_ENTERED
            if (prevStatus !in setOf(RateStatus.RATE_ENTERED, RateStatus.RATE_REVISED)) {
                throw IllegalStateException("Only entered or revised rates can be submitted for approval.")
            }
            val revNum = rateSnap.getLong("revisionNumber") ?: 1L
            val total = rateSnap.getDouble("totalAmount") ?: 0.0
            val bookingRef = leadSnap.getString("bookingRef") ?: leadId

            val batch = db.batch()
            batch.update(
                rateRef,
                mapOf(
                    "rateStatus" to RateStatus.PENDING_APPROVAL,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                leadRef,
                mapOf(
                    "leadStatus" to FtlLeadStatus.PENDING_APPROVAL,
                    "rateStatus" to RateStatus.PENDING_APPROVAL,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                leadRef.collection("rate_history").document(),
                mapOf(
                    "leadId" to leadId,
                    "action" to "SUBMITTED_FOR_APPROVAL",
                    "revisionNumber" to revNum,
                    "previousStatus" to prevStatus,
                    "newStatus" to RateStatus.PENDING_APPROVAL,
                    "amountSnapshot" to total,
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to role,
                    "remarks" to "Submitted Rev $revNum for approver sign-off.",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("audit_logs").document(),
                mapOf(
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to role,
                    "action" to "SUBMITTED_FOR_APPROVAL",
                    "entityType" to "FTL_RATE",
                    "entityRef" to bookingRef.take(80),
                    "details" to "Rev $revNum submitted for approval.",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun approveOrRejectRate(
        leadId: String,
        rateId: String,
        approve: Boolean,
        remarks: String
    ): Result<Unit> {
        val path = "ftl_leads/$leadId/internal_rates/$rateId"
        return try {
            val (uid, name, _) = requireSignedInUser()
            val role = resolveEffectiveRole(uid)
            val settingsSnap = db.collection("ftl_config").document(RATE_SETTINGS_DOC_ID).get().await()
            val approvalRequired = if (settingsSnap.exists()) {
                settingsSnap.getBoolean("approvalRequired") ?: true
            } else {
                true
            }
            val isApprover = role in setOf(UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN)
            val canDirectFinalise = approve && !approvalRequired && role == UserRole.SUPPLY_TEAM
            if (!isApprover && !canDirectFinalise) {
                throw SecurityException("Only Owner or Admin can approve or reject rates when approval workflow is enabled.")
            }
            if (!approve && remarks.trim().length < 4) {
                throw IllegalArgumentException("Provide clear rejection remarks.")
            }
            val leadRef = db.collection("ftl_leads").document(leadId)
            val rateRef = leadRef.collection("internal_rates").document(rateId)
            val leadSnap = leadRef.get().await()
            val rateSnap = rateRef.get().await()
            if (!leadSnap.exists() || !rateSnap.exists()) throw IllegalStateException("Lead or rate revision not found.")

            val prevStatus = rateSnap.getString("rateStatus") ?: RateStatus.PENDING_APPROVAL
            if (prevStatus !in setOf(RateStatus.PENDING_APPROVAL, RateStatus.RATE_ENTERED, RateStatus.RATE_REVISED) ||
                rateSnap.getBoolean("currentRevision") != true
            ) {
                throw IllegalStateException("Only the current, unapproved revision can be approved or rejected.")
            }
            val newRateStatus = if (approve) RateStatus.RATE_APPROVED else RateStatus.RATE_REJECTED
            val newLeadStatus = if (approve) FtlLeadStatus.RATE_FINALISED else FtlLeadStatus.SUPPLY_REVIEW
            val revNum = rateSnap.getLong("revisionNumber") ?: 1L
            val total = rateSnap.getDouble("totalAmount") ?: 0.0
            val bookingRef = leadSnap.getString("bookingRef") ?: leadId
            val action = if (approve) "RATE_APPROVED" else "RATE_REJECTED"

            val batch = db.batch()
            val rateUpdates = buildMap<String, Any> {
                put("rateStatus", newRateStatus)
                put("approvedByUid", uid)
                put("approvedByName", name.take(100))
                put("approvedAt", FieldValue.serverTimestamp())
                if (remarks.isNotBlank()) put("approvalRemarks", remarks.trim().take(1000))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            batch.update(rateRef, rateUpdates)
            batch.update(
                leadRef,
                mapOf(
                    "leadStatus" to newLeadStatus,
                    "rateStatus" to newRateStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                leadRef.collection("rate_history").document(),
                mapOf(
                    "leadId" to leadId,
                    "action" to action,
                    "revisionNumber" to revNum,
                    "previousStatus" to prevStatus,
                    "newStatus" to newRateStatus,
                    "amountSnapshot" to total,
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to role,
                    "remarks" to remarks.trim().take(1000).ifBlank { if (approve) "Approved for sharing." else "Rejected." },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("audit_logs").document(),
                mapOf(
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to role,
                    "action" to action,
                    "entityType" to "FTL_RATE",
                    "entityRef" to bookingRef.take(80),
                    "details" to "Rev $revNum $action by $name. ${remarks.trim()}".trim().take(1500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Explicitly publishes ONLY customer-facing approved quotation fields onto /ftl_leads/{leadId}.
     * NEVER copies internalNotes!
     */
    suspend fun shareApprovedRate(leadId: String, rateId: String): Result<Unit> {
        val path = "ftl_leads/$leadId"
        return try {
            val (uid, name, _) = requireSignedInUser()
            val role = resolveEffectiveRole(uid)
            if (role !in setOf(UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.SUPPLY_TEAM)) {
                throw SecurityException("Only authorised Supply Team or Owner/Admin can share approved rates.")
            }
            val leadRef = db.collection("ftl_leads").document(leadId)
            val rateRef = leadRef.collection("internal_rates").document(rateId)
            val leadSnap = leadRef.get().await()
            val rateSnap = rateRef.get().await()
            if (!leadSnap.exists() || !rateSnap.exists()) throw IllegalStateException("Lead or rate revision not found.")

            val currentStatus = rateSnap.getString("rateStatus")
            if (currentStatus != RateStatus.RATE_APPROVED) {
                throw IllegalStateException("Only an approved rate can be shared with the vendor.")
            }
            val revNum = rateSnap.getLong("revisionNumber") ?: 1L
            val freight = rateSnap.getDouble("proposedFreightRate") ?: 0.0
            val extras = rateSnap.getDouble("additionalCharges") ?: 0.0
            val total = rateSnap.getDouble("totalAmount") ?: (freight + extras)
            val vehicleType = rateSnap.getString("vehicleType") ?: ""
            val origin = rateSnap.getString("origin") ?: ""
            val destination = rateSnap.getString("destination") ?: ""
            val validUntil = rateSnap.getString("validUntil") ?: ""
            if (!isValidDateIso(validUntil)) {
                throw IllegalStateException("This quotation has expired. Create a new revision before sharing.")
            }
            val publicRemarks = rateSnap.getString("quotationRemarks") ?: ""
            val bookingRef = leadSnap.getString("bookingRef") ?: leadId

            val batch = db.batch()
            batch.update(
                rateRef,
                mapOf(
                    "rateStatus" to RateStatus.RATE_SHARED,
                    "sharedByUid" to uid,
                    "sharedByName" to name.take(100),
                    "sharedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val publicLeadUpdates = buildMap<String, Any> {
                put("leadStatus", FtlLeadStatus.RATE_SHARED)
                put("rateStatus", RateStatus.RATE_SHARED)
                put("sharedRateId", rateId)
                put("sharedRevisionNumber", revNum)
                put("sharedFreightRate", freight)
                put("sharedAdditionalCharges", extras)
                put("sharedTotalAmount", total)
                put("sharedVehicleType", vehicleType.take(100))
                put("sharedOrigin", origin.take(140))
                put("sharedDestination", destination.take(140))
                put("sharedValidUntil", validUntil.take(30))
                if (publicRemarks.isNotBlank()) put("sharedRemarks", publicRemarks.take(1000))
                put("sharedByUid", uid)
                put("sharedByName", name.take(100))
                put("sharedAt", FieldValue.serverTimestamp())
                put("vendorResponseStatus", VendorQuoteResponse.NONE)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            batch.update(leadRef, publicLeadUpdates)
            batch.set(
                leadRef.collection("rate_history").document(),
                mapOf(
                    "leadId" to leadId,
                    "action" to "RATE_SHARED",
                    "revisionNumber" to revNum,
                    "previousStatus" to RateStatus.RATE_APPROVED,
                    "newStatus" to RateStatus.RATE_SHARED,
                    "amountSnapshot" to total,
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to role,
                    "remarks" to "Approved quotation shared with vendor (internal notes excluded).",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("audit_logs").document(),
                mapOf(
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to role,
                    "action" to "RATE_SHARED",
                    "entityType" to "FTL_RATE",
                    "entityRef" to bookingRef.take(80),
                    "details" to "Shared approved Rev $revNum (₹${total.toLong()}) with vendor.",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Vendor Response to Shared Quotation ---
    suspend fun respondToSharedQuote(
        leadId: String,
        response: String,
        note: String
    ): Result<Unit> {
        val path = "ftl_leads/$leadId"
        return try {
            val (uid, name, _) = requireSignedInUser()
            val leadRef = db.collection("ftl_leads").document(leadId)
            val leadSnap = leadRef.get().await()
            if (!leadSnap.exists()) throw IllegalStateException("FTL lead not found.")
            if (leadSnap.getString("vendorUserId") != uid) {
                throw SecurityException("Only the owning vendor can respond to this quotation.")
            }
            if (leadSnap.getString("rateStatus") != RateStatus.RATE_SHARED ||
                leadSnap.getString("leadStatus") != FtlLeadStatus.RATE_SHARED
            ) {
                throw IllegalStateException("This quotation is not currently open for vendor response.")
            }
            val nextLeadStatus = when (response) {
                VendorQuoteResponse.ACCEPTED -> {
                    val validUntil = leadSnap.getString("sharedValidUntil") ?: ""
                    if (!isValidDateIso(validUntil)) {
                        throw IllegalStateException("This quotation has expired. Ask the Supply Team for a revised quote.")
                    }
                    FtlLeadStatus.ORDER_CONFIRMED
                }
                VendorQuoteResponse.REJECTED -> FtlLeadStatus.SUPPLY_REVIEW
                VendorQuoteResponse.NEGOTIATION_REQUESTED -> {
                    val cfg = db.collection("ftl_config").document(RATE_SETTINGS_DOC_ID).get().await()
                    val negotiationEnabled = if (cfg.exists()) cfg.getBoolean("negotiationEnabled") ?: true else true
                    if (!negotiationEnabled) {
                        throw IllegalStateException("Negotiation requests are currently disabled by company policy.")
                    }
                    FtlLeadStatus.NEGOTIATION
                }
                else -> throw IllegalArgumentException("Invalid vendor response: $response")
            }
            if (response != VendorQuoteResponse.ACCEPTED && note.trim().length < 3) {
                throw IllegalArgumentException("Please add a brief note explaining your response.")
            }
            val revNum = leadSnap.getLong("sharedRevisionNumber") ?: leadSnap.getLong("activeRevisionNumber") ?: 1L
            val sharedTotal = leadSnap.getDouble("sharedTotalAmount") ?: 0.0
            val bookingRef = leadSnap.getString("bookingRef") ?: leadId
            val action = when (response) {
                VendorQuoteResponse.ACCEPTED -> "VENDOR_ACCEPTED"
                VendorQuoteResponse.REJECTED -> "VENDOR_REJECTED"
                else -> "VENDOR_NEGOTIATION_REQUESTED"
            }

            val batch = db.batch()
            val updates = buildMap<String, Any> {
                put("vendorResponseStatus", response)
                if (note.isNotBlank()) put("vendorResponseNote", note.trim().take(1000))
                put("vendorRespondedAt", FieldValue.serverTimestamp())
                put("leadStatus", nextLeadStatus)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            batch.update(leadRef, updates)
            batch.set(
                leadRef.collection("rate_history").document(),
                mapOf(
                    "leadId" to leadId,
                    "action" to action,
                    "revisionNumber" to revNum,
                    "previousStatus" to FtlLeadStatus.RATE_SHARED,
                    "newStatus" to nextLeadStatus,
                    "amountSnapshot" to sharedTotal,
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to UserRole.CUSTOMER,
                    "remarks" to note.trim().take(1000).ifBlank { action },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("audit_logs").document(),
                mapOf(
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to UserRole.CUSTOMER,
                    "action" to action,
                    "entityType" to "FTL_LEAD",
                    "entityRef" to bookingRef.take(80),
                    "details" to "Vendor responded $response to Rev $revNum. ${note.trim()}".trim().take(1500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Advance Fulfillment Lifecycle After Order Confirmed ---
    suspend fun advanceFulfillmentStatus(
        leadId: String,
        nextStatus: String,
        remarks: String
    ): Result<Unit> {
        val path = "ftl_leads/$leadId"
        return try {
            val (uid, name, _) = requireSignedInUser()
            val role = resolveEffectiveRole(uid)
            if (role !in setOf(UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.SUPPLY_TEAM, UserRole.OPERATIONS)) {
                throw SecurityException("Only operations or authorised staff can update trip fulfillment stages.")
            }
            val leadRef = db.collection("ftl_leads").document(leadId)
            val leadSnap = leadRef.get().await()
            if (!leadSnap.exists()) throw IllegalStateException("FTL lead not found.")
            val current = leadSnap.getString("leadStatus") ?: ""
            val allowedNext = FtlLeadStatus.NEXT_FULFILLMENT_STEP[current]
            if (allowedNext != nextStatus) {
                throw IllegalStateException("Cannot move from ${FtlLeadStatus.label(current)} to ${FtlLeadStatus.label(nextStatus)}.")
            }
            val bookingRef = leadSnap.getString("bookingRef") ?: leadId

            val batch = db.batch()
            batch.update(
                leadRef,
                mapOf(
                    "leadStatus" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("audit_logs").document(),
                mapOf(
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to role,
                    "action" to "FTL_STATUS_$nextStatus",
                    "entityType" to "FTL_LEAD",
                    "entityRef" to bookingRef.take(80),
                    "details" to "${FtlLeadStatus.label(current)} -> ${FtlLeadStatus.label(nextStatus)}. ${remarks.trim()}".trim().take(1500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Seller Streams & Actions ---
    fun observeSellerLeads(sellerUid: String): Flow<List<CloudFtlLead>> = flow {
        val path = "ftl_leads"
        emitAll(
            db.collection("ftl_leads")
                .whereEqualTo("assignedSellerUid", sellerUid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudFtlLead::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAssignmentHistory(leadId: String): Flow<List<CloudFtlAssignmentEvent>> = flow {
        val path = "ftl_leads/$leadId/assignment_history"
        emitAll(
            db.collection("ftl_leads").document(leadId).collection("assignment_history")
                .orderBy("assignedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudFtlAssignmentEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun assignSellerToLead(
        leadId: String,
        sellerUid: String,
        sellerName: String,
        sellerEmployeeId: String,
        reason: String
    ): Result<Unit> {
        val path = "ftl_leads/$leadId"
        return try {
            val (uid, name, _) = requireSignedInUser()
            val role = resolveEffectiveRole(uid)
            if (role !in setOf(UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN)) {
                throw SecurityException("Only Owner or Admin can assign Sellers to FTL leads.")
            }
            val leadRef = db.collection("ftl_leads").document(leadId)
            val snap = leadRef.get().await()
            if (!snap.exists()) throw IllegalStateException("FTL lead not found.")
            val prevSellerUid = snap.getString("assignedSellerUid")
            val prevSellerName = snap.getString("assignedSellerName") ?: ""
            val prevEmpId = snap.getString("assignedSellerEmployeeId") ?: ""
            val bookingRef = snap.getString("bookingRef") ?: leadId
            val currentLeadStatus = snap.getString("leadStatus") ?: FtlLeadStatus.NEW_LEAD
            val isReassignment = !prevSellerUid.isNullOrBlank()
            val nextLeadStatus = if (currentLeadStatus in setOf(
                    FtlLeadStatus.NEW_LEAD,
                    FtlLeadStatus.SELLER_ASSIGNED,
                    FtlLeadStatus.SELLER_ACCEPTED,
                    FtlLeadStatus.SELLER_REJECTED
                )
            ) FtlLeadStatus.SELLER_ASSIGNED else currentLeadStatus
            val actionType = if (isReassignment) "REASSIGNED" else "ASSIGNED"

            val batch = db.batch()
            batch.update(
                leadRef,
                mapOf(
                    "assignedSellerUid" to sellerUid.trim(),
                    "assignedSellerName" to sellerName.trim().take(120),
                    "assignedSellerEmployeeId" to sellerEmployeeId.trim().take(40),
                    "assignedByUid" to uid,
                    "assignedByName" to name.take(120),
                    "assignedAt" to FieldValue.serverTimestamp(),
                    "assignmentReason" to reason.trim().take(1000),
                    "sellerResponseStatus" to "PENDING",
                    "sellerResponseNote" to "",
                    "leadStatus" to nextLeadStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val eventPayload = buildMap<String, Any> {
                put("leadId", leadId)
                if (!prevSellerUid.isNullOrBlank()) put("previousSellerUid", prevSellerUid)
                if (prevSellerName.isNotBlank()) put("previousSellerName", prevSellerName.take(120))
                if (prevEmpId.isNotBlank()) put("previousSellerEmployeeId", prevEmpId.take(40))
                put("newSellerUid", sellerUid.trim())
                put("newSellerName", sellerName.trim().take(120))
                if (sellerEmployeeId.isNotBlank()) put("newSellerEmployeeId", sellerEmployeeId.trim().take(40))
                put("assignedByUid", uid)
                put("assignedByName", name.take(120))
                put("actionType", actionType)
                if (reason.isNotBlank()) put("reason", reason.trim().take(1000))
                put("assignedAt", FieldValue.serverTimestamp())
            }
            batch.set(leadRef.collection("assignment_history").document(), eventPayload)
            batch.set(
                db.collection("audit_logs").document(),
                mapOf(
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to role,
                    "action" to "SELLER_$actionType",
                    "entityType" to "FTL_LEAD",
                    "entityRef" to bookingRef.take(80),
                    "details" to "$actionType to $sellerName ($sellerEmployeeId). ${reason.trim()}".trim().take(1500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sellerRespondToLead(
        leadId: String,
        accept: Boolean,
        reason: String
    ): Result<Unit> {
        val path = "ftl_leads/$leadId"
        return try {
            val (uid, name, _) = requireSignedInUser()
            val role = resolveEffectiveRole(uid)
            if (role != UserRole.SELLER) {
                throw SecurityException("Only assigned Sellers can respond to Seller assignments.")
            }
            if (!accept && reason.trim().length < 4) {
                throw IllegalArgumentException("Provide a mandatory rejection reason.")
            }
            val leadRef = db.collection("ftl_leads").document(leadId)
            val snap = leadRef.get().await()
            if (!snap.exists()) throw IllegalStateException("FTL lead not found.")
            if (snap.getString("assignedSellerUid") != uid) {
                throw SecurityException("Access denied. Lead is not assigned to you.")
            }
            val bookingRef = snap.getString("bookingRef") ?: leadId
            val action = if (accept) "SELLER_ACCEPTED" else "SELLER_REJECTED"
            val batch = db.batch()
            batch.update(
                leadRef,
                mapOf(
                    "sellerResponseStatus" to if (accept) "ACCEPTED" else "REJECTED",
                    "sellerResponseNote" to reason.trim().take(1000),
                    "sellerRespondedAt" to FieldValue.serverTimestamp(),
                    "sellerLastActionAt" to FieldValue.serverTimestamp(),
                    "leadStatus" to if (accept) FtlLeadStatus.SELLER_ACCEPTED else FtlLeadStatus.SELLER_REJECTED,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("audit_logs").document(),
                mapOf(
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to role,
                    "action" to action,
                    "entityType" to "FTL_LEAD",
                    "entityRef" to bookingRef.take(80),
                    "details" to reason.trim().take(1500).ifBlank { action },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sellerUpdateProgress(
        leadId: String,
        progressNote: String,
        sendToSupply: Boolean = false,
        confirmBooking: Boolean = false
    ): Result<Unit> {
        val path = "ftl_leads/$leadId"
        return try {
            val (uid, name, _) = requireSignedInUser()
            val role = resolveEffectiveRole(uid)
            if (role != UserRole.SELLER) {
                throw SecurityException("Only assigned Sellers can update Seller progress.")
            }
            val leadRef = db.collection("ftl_leads").document(leadId)
            val snap = leadRef.get().await()
            if (!snap.exists()) throw IllegalStateException("FTL lead not found.")
            if (snap.getString("assignedSellerUid") != uid) {
                throw SecurityException("Access denied. Lead is not assigned to you.")
            }
            val bookingRef = snap.getString("bookingRef") ?: leadId
            val currentStatus = snap.getString("leadStatus") ?: FtlLeadStatus.SELLER_ACCEPTED
            val nextStatus = when {
                confirmBooking -> FtlLeadStatus.ORDER_CONFIRMED
                sendToSupply -> FtlLeadStatus.RATE_PENDING
                else -> currentStatus
            }
            val action = when {
                confirmBooking -> "SELLER_BOOKING_CONFIRMED"
                sendToSupply -> "SELLER_SENT_TO_SUPPLY"
                else -> "SELLER_PROGRESS_UPDATED"
            }
            val batch = db.batch()
            batch.update(
                leadRef,
                mapOf(
                    "leadStatus" to nextStatus,
                    "sellerProgressNote" to progressNote.trim().take(1000),
                    "sellerLastActionAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("audit_logs").document(),
                mapOf(
                    "actorUid" to uid,
                    "actorName" to name.take(100),
                    "actorRole" to role,
                    "action" to action,
                    "entityType" to "FTL_LEAD",
                    "entityRef" to bookingRef.take(80),
                    "details" to progressNote.trim().take(1500).ifBlank { action },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
