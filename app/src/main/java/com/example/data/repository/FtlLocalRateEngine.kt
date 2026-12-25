package com.example.data.repository

import com.example.data.local.TimeboundDao
import com.example.data.model.AuditLogEntity
import com.example.data.model.FtlDashboardMetrics
import com.example.data.model.FtlLeadEntity
import com.example.data.model.FtlLeadStatus
import com.example.data.model.FtlRateEntryEntity
import com.example.data.model.FtlRateHistoryEntity
import com.example.data.model.FtlSettingsEntity
import com.example.data.model.FtlVendorLeadView
import com.example.data.model.NotificationEntity
import com.example.data.model.RateStatus
import com.example.data.model.UserRole
import com.example.data.model.VendorQuoteResponse
import com.example.data.model.encodeStopList
import com.example.data.model.toVendorView
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * RBAC-enforced local mirror & domain workflow engine for Manual FTL Rate Management.
 * Mirrors the exact state machine, split-visibility rules, revision history, and audit
 * logging enforced in central Firestore + firestore.rules.
 */
class FtlLocalRateEngine(private val dao: TimeboundDao) {

    val allLeads: Flow<List<FtlLeadEntity>> = dao.observeAllFtlLeads()
    val settings: Flow<FtlSettingsEntity> = dao.observeFtlSettings().map {
        it ?: FtlSettingsEntity(id = 1, approvalRequired = true, negotiationEnabled = true)
    }
    val dashboardMetrics: Flow<FtlDashboardMetrics> = allLeads.map { FtlDashboardMetrics.fromLeads(it) }

    fun observeVendorLeads(vendorUserId: Long): Flow<List<FtlVendorLeadView>> =
        dao.observeFtlLeadsForVendor(vendorUserId).map { list -> list.map { it.toVendorView() } }

    fun observeRateEntriesForLead(leadId: Long): Flow<List<FtlRateEntryEntity>> =
        dao.observeRateEntriesForLead(leadId)

    fun observeRateHistoryForLead(leadId: Long): Flow<List<FtlRateHistoryEntity>> =
        dao.observeRateHistoryForLead(leadId)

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

    private suspend fun getSettingsOrDefault(): FtlSettingsEntity =
        dao.getFtlSettings() ?: FtlSettingsEntity(id = 1, approvalRequired = true, negotiationEnabled = true)

    suspend fun createFtlLead(
        bookingRef: String,
        idempotencyKey: String,
        vendorUserId: Long,
        originCity: String,
        originAddress: String,
        destCity: String,
        destState: String,
        destAddress: String,
        extraLoadingStops: List<String>,
        extraUnloadingStops: List<String>,
        vehicleTypeName: String,
        goodsName: String,
        materialDescription: String = "",
        weightTons: Double = 0.0,
        preferredLoadingDate: String = "",
        distanceKm: Int
    ): Result<FtlLeadEntity> = runCatching {
        val cleanKey = idempotencyKey.trim()
        if (cleanKey.length < 6) {
            throw IllegalArgumentException("A valid idempotency key is required to prevent duplicate leads.")
        }
        val existing = dao.getFtlLeadByIdempotencyKey(cleanKey)
        if (existing != null) {
            return@runCatching existing
        }
        if (originCity.isBlank() || destCity.isBlank()) {
            throw IllegalArgumentException("Origin and destination cities are required.")
        }
        if (distanceKm !in 1..10_000) {
            throw IllegalArgumentException("Distance must be between 1 km and 10,000 km.")
        }
        val vendor = dao.getUserById(vendorUserId)
        val now = System.currentTimeMillis()
        val lead = FtlLeadEntity(
            bookingRef = bookingRef.trim(),
            idempotencyKey = cleanKey,
            vendorUserId = vendorUserId,
            vendorName = vendor?.fullName ?: "Vendor",
            vendorCompany = vendor?.companyName ?: "",
            originCity = originCity.trim(),
            originAddress = originAddress.trim(),
            destCity = destCity.trim(),
            destState = destState.trim(),
            destAddress = destAddress.trim(),
            extraLoadingStops = encodeStopList(extraLoadingStops.take(5)),
            extraUnloadingStops = encodeStopList(extraUnloadingStops.take(5)),
            vehicleTypeName = vehicleTypeName.trim(),
            goodsName = goodsName.trim(),
            materialDescription = materialDescription.trim(),
            weightTons = weightTons.coerceIn(0.0, 500.0),
            preferredLoadingDate = preferredLoadingDate.trim(),
            distanceKm = distanceKm,
            leadStatus = FtlLeadStatus.NEW_LEAD,
            rateStatus = RateStatus.RATE_PENDING,
            activeRevisionNumber = 0,
            vendorResponseStatus = VendorQuoteResponse.NONE,
            createdAt = now,
            updatedAt = now
        )
        val insertedId = dao.insertFtlLead(lead)
        val saved = lead.copy(id = insertedId)
        dao.insertRateHistory(
            FtlRateHistoryEntity(
                leadId = insertedId,
                action = "FTL_LEAD_CREATED",
                revisionNumber = 0,
                previousStatus = "NONE",
                newStatus = RateStatus.RATE_PENDING,
                amountSnapshot = null,
                actorName = vendor?.fullName ?: "Vendor",
                actorRole = vendor?.role ?: UserRole.CUSTOMER,
                remarks = "New FTL requirement submitted. Awaiting Supply Team manual rate.",
                createdAt = now
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = vendor?.fullName ?: "Vendor",
                action = "FTL_LEAD_CREATED",
                entityType = "FTL_LEAD",
                entityRef = saved.bookingRef,
                details = "Created FTL lead ${saved.originCity} -> ${saved.destCity} (${saved.vehicleTypeName}). Rate Pending.",
                createdAt = now
            )
        )
        saved
    }

    suspend fun updateRateSettings(
        actorName: String,
        actorRole: String,
        approvalRequired: Boolean,
        negotiationEnabled: Boolean
    ): Result<Unit> = runCatching {
        if (!UserRole.isApprover(actorRole)) {
            throw SecurityException("Only Owner or Admin can modify FTL rate approval settings.")
        }
        val now = System.currentTimeMillis()
        dao.upsertFtlSettings(
            FtlSettingsEntity(
                id = 1,
                approvalRequired = approvalRequired,
                negotiationEnabled = negotiationEnabled,
                updatedByName = actorName,
                updatedAt = now
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = actorName,
                action = "FTL_SETTINGS_UPDATED",
                entityType = "FTL_CONFIG",
                entityRef = "rate_settings",
                details = "approvalRequired=$approvalRequired, negotiationEnabled=$negotiationEnabled",
                createdAt = now
            )
        )
    }

    /**
     * Supply Team or Owner/Admin enters or edits a manual freight rate.
     * Approved, shared, or rejected revisions are NEVER overwritten; a new revision is created instead.
     */
    suspend fun saveManualRate(
        leadId: Long,
        actorName: String,
        actorRole: String,
        proposedFreightRate: Double,
        additionalCharges: Double,
        vehicleType: String,
        origin: String,
        destination: String,
        validUntil: String,
        quotationRemarks: String,
        internalNotes: String,
        forceNewRevision: Boolean = false
    ): Result<FtlRateEntryEntity> = runCatching {
        if (!UserRole.isSupplyOrApprover(actorRole)) {
            throw SecurityException("Only Supply Team or Owner/Admin can enter or modify FTL rates.")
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
        val lead = dao.getFtlLeadById(leadId) ?: throw IllegalStateException("FTL lead not found.")
        if (lead.leadStatus == FtlLeadStatus.CANCELLED || lead.leadStatus in FtlLeadStatus.CONFIRMED_AND_ACTIVE) {
            throw IllegalStateException("Cannot modify rates for a confirmed or cancelled FTL order.")
        }

        val current = dao.getCurrentRateEntryForLead(leadId)
        val mustCreateRevision = forceNewRevision || current == null || current.rateStatus in setOf(
            RateStatus.RATE_APPROVED,
            RateStatus.RATE_SHARED,
            RateStatus.RATE_REJECTED
        )
        val total = proposedFreightRate + additionalCharges
        val now = System.currentTimeMillis()
        val prevStatus = lead.rateStatus

        val savedEntry: FtlRateEntryEntity
        val newRateStatus: String
        val action: String

        if (mustCreateRevision) {
            if (current != null) {
                dao.updateRateEntry(current.copy(currentRevision = false, updatedAt = now))
            }
            val nextRev = lead.activeRevisionNumber + 1
            newRateStatus = if (lead.activeRevisionNumber > 0) RateStatus.RATE_REVISED else RateStatus.RATE_ENTERED
            action = if (lead.activeRevisionNumber > 0) "RATE_REVISED" else "RATE_ENTERED"
            val entry = FtlRateEntryEntity(
                leadId = leadId,
                revisionNumber = nextRev,
                currentRevision = true,
                proposedFreightRate = proposedFreightRate,
                additionalCharges = additionalCharges,
                totalAmount = total,
                vehicleType = vehicleType.trim(),
                origin = origin.trim(),
                destination = destination.trim(),
                validUntil = validUntil.trim(),
                quotationRemarks = quotationRemarks.trim(),
                internalNotes = internalNotes.trim(),
                rateStatus = newRateStatus,
                enteredByName = actorName,
                enteredAt = now,
                updatedAt = now
            )
            val id = dao.insertRateEntry(entry)
            savedEntry = entry.copy(id = id)
        } else {
            val active = current!!
            newRateStatus = active.rateStatus
            action = "RATE_UPDATED"
            savedEntry = active.copy(
                proposedFreightRate = proposedFreightRate,
                additionalCharges = additionalCharges,
                totalAmount = total,
                vehicleType = vehicleType.trim(),
                origin = origin.trim(),
                destination = destination.trim(),
                validUntil = validUntil.trim(),
                quotationRemarks = quotationRemarks.trim(),
                internalNotes = internalNotes.trim(),
                enteredByName = actorName,
                enteredAt = now,
                updatedAt = now
            )
            dao.updateRateEntry(savedEntry)
        }

        val nextLeadStatus = if (lead.leadStatus == FtlLeadStatus.NEGOTIATION) {
            FtlLeadStatus.NEGOTIATION
        } else {
            FtlLeadStatus.RATE_ENTERED
        }
        dao.updateFtlLead(
            lead.copy(
                leadStatus = nextLeadStatus,
                rateStatus = newRateStatus,
                activeRevisionNumber = savedEntry.revisionNumber,
                updatedAt = now
            )
        )
        dao.insertRateHistory(
            FtlRateHistoryEntity(
                leadId = leadId,
                action = action,
                revisionNumber = savedEntry.revisionNumber,
                previousStatus = prevStatus,
                newStatus = newRateStatus,
                amountSnapshot = total,
                actorName = actorName,
                actorRole = actorRole,
                remarks = quotationRemarks.trim().ifBlank { "Manual rate saved (Rev ${savedEntry.revisionNumber})." },
                createdAt = now
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = actorName,
                action = action,
                entityType = "FTL_RATE",
                entityRef = lead.bookingRef,
                details = "Rev ${savedEntry.revisionNumber} saved ($newRateStatus) • Freight ₹${proposedFreightRate.toLong()} + Extra ₹${additionalCharges.toLong()}.",
                createdAt = now
            )
        )
        savedEntry
    }

    suspend fun submitRateForApproval(
        leadId: Long,
        rateId: Long,
        actorName: String,
        actorRole: String
    ): Result<Unit> = runCatching {
        if (!UserRole.isSupplyOrApprover(actorRole)) {
            throw SecurityException("Only Supply Team or Owner/Admin can submit rates for approval.")
        }
        val lead = dao.getFtlLeadById(leadId) ?: throw IllegalStateException("FTL lead not found.")
        val rate = dao.getRateEntryById(rateId) ?: throw IllegalStateException("Rate revision not found.")
        if (rate.leadId != leadId) throw SecurityException("Rate entry does not belong to this lead.")
        if (rate.rateStatus !in setOf(RateStatus.RATE_ENTERED, RateStatus.RATE_REVISED)) {
            throw IllegalStateException("Only entered or revised rates can be submitted for approval.")
        }
        val now = System.currentTimeMillis()
        dao.updateRateEntry(rate.copy(rateStatus = RateStatus.PENDING_APPROVAL, updatedAt = now))
        dao.updateFtlLead(
            lead.copy(
                leadStatus = FtlLeadStatus.PENDING_APPROVAL,
                rateStatus = RateStatus.PENDING_APPROVAL,
                updatedAt = now
            )
        )
        dao.insertRateHistory(
            FtlRateHistoryEntity(
                leadId = leadId,
                action = "SUBMITTED_FOR_APPROVAL",
                revisionNumber = rate.revisionNumber,
                previousStatus = rate.rateStatus,
                newStatus = RateStatus.PENDING_APPROVAL,
                amountSnapshot = rate.totalAmount,
                actorName = actorName,
                actorRole = actorRole,
                remarks = "Submitted Rev ${rate.revisionNumber} for approval.",
                createdAt = now
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = actorName,
                action = "SUBMITTED_FOR_APPROVAL",
                entityType = "FTL_RATE",
                entityRef = lead.bookingRef,
                details = "Rev ${rate.revisionNumber} submitted for Owner/Admin approval.",
                createdAt = now
            )
        )
    }

    suspend fun approveOrRejectRate(
        leadId: Long,
        rateId: Long,
        approve: Boolean,
        actorName: String,
        actorRole: String,
        remarks: String
    ): Result<Unit> = runCatching {
        val settings = getSettingsOrDefault()
        val isApprover = UserRole.isApprover(actorRole)
        val canDirectFinalise = approve && !settings.approvalRequired && actorRole == UserRole.SUPPLY_TEAM
        if (!isApprover && !canDirectFinalise) {
            throw SecurityException("Only Owner or Admin can approve or reject rates when approval workflow is enabled.")
        }
        if (!approve && remarks.trim().length < 4) {
            throw IllegalArgumentException("Provide clear rejection remarks (minimum 4 characters).")
        }
        val lead = dao.getFtlLeadById(leadId) ?: throw IllegalStateException("FTL lead not found.")
        val rate = dao.getRateEntryById(rateId) ?: throw IllegalStateException("Rate revision not found.")
        if (rate.leadId != leadId) throw SecurityException("Rate entry does not belong to this lead.")
        if (approve && rate.rateStatus !in setOf(RateStatus.PENDING_APPROVAL, RateStatus.RATE_ENTERED, RateStatus.RATE_REVISED)) {
            throw IllegalStateException("Rate cannot be approved from status ${RateStatus.label(rate.rateStatus)}.")
        }
        if (!approve && rate.rateStatus != RateStatus.PENDING_APPROVAL && rate.rateStatus !in setOf(RateStatus.RATE_ENTERED, RateStatus.RATE_REVISED)) {
            throw IllegalStateException("Only draft or pending rates can be rejected.")
        }

        val now = System.currentTimeMillis()
        val newRateStatus = if (approve) RateStatus.RATE_APPROVED else RateStatus.RATE_REJECTED
        val newLeadStatus = if (approve) FtlLeadStatus.RATE_FINALISED else FtlLeadStatus.SUPPLY_REVIEW
        val action = if (approve) "RATE_APPROVED" else "RATE_REJECTED"

        dao.updateRateEntry(
            rate.copy(
                rateStatus = newRateStatus,
                approvedByName = actorName,
                approvedAt = now,
                approvalRemarks = remarks.trim().ifBlank { null },
                updatedAt = now
            )
        )
        dao.updateFtlLead(
            lead.copy(
                leadStatus = newLeadStatus,
                rateStatus = newRateStatus,
                updatedAt = now
            )
        )
        dao.insertRateHistory(
            FtlRateHistoryEntity(
                leadId = leadId,
                action = action,
                revisionNumber = rate.revisionNumber,
                previousStatus = rate.rateStatus,
                newStatus = newRateStatus,
                amountSnapshot = rate.totalAmount,
                actorName = actorName,
                actorRole = actorRole,
                remarks = remarks.trim().ifBlank { if (approve) "Rate approved." else "Rate rejected." },
                createdAt = now
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = actorName,
                action = action,
                entityType = "FTL_RATE",
                entityRef = lead.bookingRef,
                details = "Rev ${rate.revisionNumber} $action by $actorName. ${remarks.trim()}".trim(),
                createdAt = now
            )
        )
    }

    /**
     * Publishes ONLY approved customer-facing quotation details to the lead.
     * NEVER exposes internalNotes!
     */
    suspend fun shareApprovedRate(
        leadId: Long,
        rateId: Long,
        actorName: String,
        actorRole: String
    ): Result<Unit> = runCatching {
        if (!UserRole.isSupplyOrApprover(actorRole)) {
            throw SecurityException("Only authorised Supply Team or Owner/Admin can share approved rates.")
        }
        val lead = dao.getFtlLeadById(leadId) ?: throw IllegalStateException("FTL lead not found.")
        val rate = dao.getRateEntryById(rateId) ?: throw IllegalStateException("Rate revision not found.")
        if (rate.leadId != leadId) throw SecurityException("Rate entry does not belong to this lead.")
        if (rate.rateStatus != RateStatus.RATE_APPROVED) {
            throw IllegalStateException("Only an approved rate can be shared with the vendor.")
        }
        val now = System.currentTimeMillis()
        dao.updateRateEntry(
            rate.copy(
                rateStatus = RateStatus.RATE_SHARED,
                sharedByName = actorName,
                sharedAt = now,
                updatedAt = now
            )
        )
        dao.updateFtlLead(
            lead.copy(
                leadStatus = FtlLeadStatus.RATE_SHARED,
                rateStatus = RateStatus.RATE_SHARED,
                sharedRevisionNumber = rate.revisionNumber,
                sharedFreightRate = rate.proposedFreightRate,
                sharedAdditionalCharges = rate.additionalCharges,
                sharedTotalAmount = rate.totalAmount,
                sharedVehicleType = rate.vehicleType,
                sharedOrigin = rate.origin,
                sharedDestination = rate.destination,
                sharedValidUntil = rate.validUntil,
                sharedRemarks = rate.quotationRemarks.ifBlank { null },
                sharedByName = actorName,
                sharedAt = now,
                vendorResponseStatus = VendorQuoteResponse.NONE,
                updatedAt = now
            )
        )
        // Mirror shared status onto customer's trip list (without exposing internal notes)
        dao.getTripByBookingRef(lead.bookingRef)?.let { trip ->
            dao.updateTrip(
                trip.copy(
                    estimatedFare = rate.totalAmount,
                    estimatedFareMin = rate.totalAmount,
                    estimatedFareMax = rate.totalAmount,
                    status = "Rate Shared"
                )
            )
        }
        dao.insertNotification(
            NotificationEntity(
                userId = lead.vendorUserId,
                title = "FTL Quotation Shared",
                message = "Quotation of ₹${rate.totalAmount.toLong()} is ready for ${lead.bookingRef} (${lead.originCity} -> ${lead.destCity}).",
                createdAt = now
            )
        )
        dao.insertRateHistory(
            FtlRateHistoryEntity(
                leadId = leadId,
                action = "RATE_SHARED",
                revisionNumber = rate.revisionNumber,
                previousStatus = RateStatus.RATE_APPROVED,
                newStatus = RateStatus.RATE_SHARED,
                amountSnapshot = rate.totalAmount,
                actorName = actorName,
                actorRole = actorRole,
                remarks = "Approved quotation shared with vendor (internal notes excluded).",
                createdAt = now
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = actorName,
                action = "RATE_SHARED",
                entityType = "FTL_RATE",
                entityRef = lead.bookingRef,
                details = "Shared approved Rev ${rate.revisionNumber} (₹${rate.totalAmount.toLong()}) with vendor.",
                createdAt = now
            )
        )
    }

    suspend fun respondToSharedQuote(
        leadId: Long,
        vendorUserId: Long,
        vendorName: String,
        response: String,
        note: String
    ): Result<Unit> = runCatching {
        val lead = dao.getFtlLeadById(leadId) ?: throw IllegalStateException("FTL lead not found.")
        if (lead.vendorUserId != vendorUserId) {
            throw SecurityException("You can only respond to your own FTL quotations.")
        }
        if (lead.rateStatus != RateStatus.RATE_SHARED || lead.leadStatus != FtlLeadStatus.RATE_SHARED) {
            throw IllegalStateException("This quotation is not currently open for vendor response.")
        }
        val settings = getSettingsOrDefault()
        val nextLeadStatus = when (response) {
            VendorQuoteResponse.ACCEPTED -> FtlLeadStatus.ORDER_CONFIRMED
            VendorQuoteResponse.REJECTED -> FtlLeadStatus.SUPPLY_REVIEW
            VendorQuoteResponse.NEGOTIATION_REQUESTED -> {
                if (!settings.negotiationEnabled) {
                    throw IllegalStateException("Negotiation requests are currently disabled by company policy.")
                }
                FtlLeadStatus.NEGOTIATION
            }
            else -> throw IllegalArgumentException("Invalid vendor response: $response")
        }
        if (response != VendorQuoteResponse.ACCEPTED && note.trim().length < 3) {
            throw IllegalArgumentException("Add a brief remark explaining your response.")
        }
        val now = System.currentTimeMillis()
        val action = when (response) {
            VendorQuoteResponse.ACCEPTED -> "VENDOR_ACCEPTED"
            VendorQuoteResponse.REJECTED -> "VENDOR_REJECTED"
            else -> "VENDOR_NEGOTIATION_REQUESTED"
        }
        dao.updateFtlLead(
            lead.copy(
                leadStatus = nextLeadStatus,
                vendorResponseStatus = response,
                vendorResponseNote = note.trim(),
                vendorRespondedAt = now,
                updatedAt = now
            )
        )
        dao.getTripByBookingRef(lead.bookingRef)?.let { trip ->
            val tripStatus = when (response) {
                VendorQuoteResponse.ACCEPTED -> "Confirmed"
                VendorQuoteResponse.REJECTED -> "Quote Rejected"
                else -> "Negotiation"
            }
            dao.updateTrip(trip.copy(status = tripStatus))
        }
        dao.insertRateHistory(
            FtlRateHistoryEntity(
                leadId = leadId,
                action = action,
                revisionNumber = lead.sharedRevisionNumber ?: lead.activeRevisionNumber,
                previousStatus = FtlLeadStatus.RATE_SHARED,
                newStatus = nextLeadStatus,
                amountSnapshot = lead.sharedTotalAmount,
                actorName = vendorName,
                actorRole = UserRole.CUSTOMER,
                remarks = note.trim().ifBlank { action },
                createdAt = now
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = vendorName,
                action = action,
                entityType = "FTL_LEAD",
                entityRef = lead.bookingRef,
                details = "Vendor responded $response. ${note.trim()}".trim(),
                createdAt = now
            )
        )
    }

    suspend fun advanceFulfillmentStatus(
        leadId: Long,
        nextStatus: String,
        actorName: String,
        actorRole: String,
        remarks: String
    ): Result<Unit> = runCatching {
        if (!UserRole.isStaffRole(actorRole)) {
            throw SecurityException("Only authorised staff can advance FTL fulfillment stages.")
        }
        val lead = dao.getFtlLeadById(leadId) ?: throw IllegalStateException("FTL lead not found.")
        val allowedNext = FtlLeadStatus.NEXT_FULFILLMENT_STEP[lead.leadStatus]
        if (allowedNext != nextStatus) {
            throw IllegalStateException("Cannot transition from ${FtlLeadStatus.label(lead.leadStatus)} to ${FtlLeadStatus.label(nextStatus)}.")
        }
        val now = System.currentTimeMillis()
        dao.updateFtlLead(lead.copy(leadStatus = nextStatus, updatedAt = now))
        dao.getTripByBookingRef(lead.bookingRef)?.let { trip ->
            dao.updateTrip(trip.copy(status = FtlLeadStatus.label(nextStatus)))
        }
        dao.insertNotification(
            NotificationEntity(
                userId = lead.vendorUserId,
                title = "Order Update: ${FtlLeadStatus.label(nextStatus)}",
                message = "${lead.bookingRef} moved to ${FtlLeadStatus.label(nextStatus)}.",
                createdAt = now
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = actorName,
                action = "FTL_STATUS_$nextStatus",
                entityType = "FTL_LEAD",
                entityRef = lead.bookingRef,
                details = "${FtlLeadStatus.label(lead.leadStatus)} -> ${FtlLeadStatus.label(nextStatus)}. ${remarks.trim()}".trim(),
                createdAt = now
            )
        )
    }
}
