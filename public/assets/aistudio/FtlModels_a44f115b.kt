package com.example.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Trusted RBAC role assignment stored in /roles/{userId}.
 * Only Owner/Admin can create or update documents in this collection.
 */
@Keep
@IgnoreExtraProperties
data class CloudRoleAssignment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "CUSTOMER",
    val employeeId: String = "",
    val active: Boolean = true,
    val assignedByUid: String = "",
    val assignedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Global FTL rate governance settings stored in /ftl_config/rate_settings.
 * Note: No `is`-prefixed boolean names so Firestore serialization stays exact.
 */
@Keep
@IgnoreExtraProperties
data class CloudFtlRateSettings(
    @DocumentId val id: String = "",
    val approvalRequired: Boolean = true,
    val negotiationEnabled: Boolean = true,
    val updatedByUid: String = "",
    val updatedByName: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Central FTL Lead record stored in /ftl_leads/{leadId}.
 * Strict zero-leakage design: NEVER contains internal proposed rates, cost breakdowns,
 * or internal notes. Only explicitly shared final quotation fields are populated here.
 */
@Keep
@IgnoreExtraProperties
data class CloudFtlLead(
    @DocumentId val id: String = "",
    val bookingRef: String = "",
    val idempotencyKey: String = "",
    val vendorUserId: String = "",
    val vendorName: String = "",
    val vendorCompany: String = "",
    val originCity: String = "",
    val originAddress: String = "",
    val destCity: String = "",
    val destState: String = "",
    val destAddress: String = "",
    val extraLoadingStops: List<String> = emptyList(),
    val extraUnloadingStops: List<String> = emptyList(),
    val vehicleTypeName: String = "",
    val goodsName: String = "",
    val materialDescription: String = "",
    val weightTons: Double = 0.0,
    val preferredLoadingDate: String = "",
    val distanceKm: Long = 0L,
    // Module 1: Complete Pickup Schedule & Contact
    val pickupDate: String = "",
    val pickupTime: String = "",
    val pickupDateTimeIso: String = "",
    val pickupContactName: String = "",
    val pickupContactMobile: String = "",
    // Module 1: Complete Delivery Schedule & Contact
    val deliveryDate: String = "",
    val deliveryTime: String = "",
    val deliveryDateTimeIso: String = "",
    val deliveryContactName: String = "",
    val deliveryContactMobile: String = "",
    // Module 1: Load & Additional Info
    val numberOfVehicles: Long = 1L,
    val quantityDescription: String = "",
    val loadingInstructions: String = "",
    val unloadingInstructions: String = "",
    val specialRequirements: String = "",
    val gstNumber: String = "",
    val supportingDocName: String = "",
    val additionalRemarks: String = "",
    // Module 2 & 3: Seller Assignment & Workflow
    val assignedSellerUid: String? = null,
    val assignedSellerName: String = "",
    val assignedSellerEmployeeId: String = "",
    val assignedByUid: String? = null,
    val assignedByName: String = "",
    val assignedAt: Timestamp? = null,
    val assignmentReason: String = "",
    val sellerResponseStatus: String = "UNASSIGNED",
    val sellerResponseNote: String = "",
    val sellerRespondedAt: Timestamp? = null,
    val sellerProgressNote: String = "",
    val sellerLastActionAt: Timestamp? = null,
    val leadStatus: String = "NEW_LEAD",
    val rateStatus: String = "RATE_PENDING",
    val activeRevisionNumber: Long = 0L,
    val sharedRevisionNumber: Long? = null,
    val sharedFreightRate: Double? = null,
    val sharedAdditionalCharges: Double? = null,
    val sharedTotalAmount: Double? = null,
    val sharedVehicleType: String? = null,
    val sharedOrigin: String? = null,
    val sharedDestination: String? = null,
    val sharedValidUntil: String? = null,
    val sharedRemarks: String? = null,
    val sharedByUid: String? = null,
    val sharedByName: String? = null,
    val sharedAt: Timestamp? = null,
    val vendorResponseStatus: String = "NONE",
    val vendorResponseNote: String = "",
    val vendorRespondedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Confidential Supply Team manual rate revision stored in
 * /ftl_leads/{leadId}/internal_rates/{rateId}.
 * Strictly blocked from vendor/customer read access by firestore.rules.
 */
@Keep
@IgnoreExtraProperties
data class CloudInternalRateRevision(
    @DocumentId val id: String = "",
    val leadId: String = "",
    val revisionNumber: Long = 1L,
    val currentRevision: Boolean = true,
    val proposedFreightRate: Double = 0.0,
    val additionalCharges: Double = 0.0,
    val totalAmount: Double = 0.0,
    val vehicleType: String = "",
    val origin: String = "",
    val destination: String = "",
    val validUntil: String = "",
    val quotationRemarks: String = "",
    val internalNotes: String = "",
    val rateStatus: String = "RATE_ENTERED",
    val enteredByUid: String = "",
    val enteredByName: String = "",
    @ServerTimestamp val enteredAt: Timestamp? = null,
    val approvedByUid: String? = null,
    val approvedByName: String? = null,
    val approvedAt: Timestamp? = null,
    val approvalRemarks: String? = null,
    val sharedByUid: String? = null,
    val sharedByName: String? = null,
    val sharedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Append-only rate history event stored in /ftl_leads/{leadId}/rate_history/{eventId}.
 * Never readable by vendors, never updated or deleted.
 */
@Keep
@IgnoreExtraProperties
data class CloudRateHistoryEvent(
    @DocumentId val id: String = "",
    val leadId: String = "",
    val action: String = "",
    val revisionNumber: Long = 0L,
    val previousStatus: String = "",
    val newStatus: String = "",
    val amountSnapshot: Double? = null,
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val remarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

/**
 * Central append-only audit log stored in /audit_logs/{logId}.
 */
@Keep
@IgnoreExtraProperties
data class CloudAuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityRef: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

/**
 * Append-only seller assignment/reassignment history stored in
 * /ftl_leads/{leadId}/assignment_history/{eventId}.
 */
@Keep
@IgnoreExtraProperties
data class CloudFtlAssignmentEvent(
    @DocumentId val id: String = "",
    val leadId: String = "",
    val previousSellerUid: String? = null,
    val previousSellerName: String = "",
    val previousSellerEmployeeId: String = "",
    val newSellerUid: String = "",
    val newSellerName: String = "",
    val newSellerEmployeeId: String = "",
    val assignedByUid: String = "",
    val assignedByName: String = "",
    val actionType: String = "ASSIGNED",
    val reason: String = "",
    @ServerTimestamp val assignedAt: Timestamp? = null
)
