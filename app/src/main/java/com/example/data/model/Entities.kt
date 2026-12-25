package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object UserRole {
    const val CUSTOMER = "CUSTOMER"
    const val DRIVER = "DRIVER"
    const val SELLER = "SELLER"
    const val SUPPLY_TEAM = "SUPPLY_TEAM"
    const val OWNER = "OWNER"
    const val ADMIN = "ADMIN"
    const val SUPER_ADMIN = "SUPER_ADMIN"
    const val OPERATIONS = "OPERATIONS"

    fun isStaffRole(role: String): Boolean = role in setOf(OWNER, SUPER_ADMIN, ADMIN, SUPPLY_TEAM, OPERATIONS, SELLER)
    fun isSupplyOrApprover(role: String): Boolean = role in setOf(OWNER, SUPER_ADMIN, ADMIN, SUPPLY_TEAM)
    fun isApprover(role: String): Boolean = role in setOf(OWNER, SUPER_ADMIN, ADMIN)
    fun isSeller(role: String): Boolean = role == SELLER
    fun isOpsOrApprover(role: String): Boolean = role in setOf(OWNER, SUPER_ADMIN, ADMIN, SUPPLY_TEAM, OPERATIONS)
}

object ApplicationStatus {
    const val PENDING = "PENDING"
    const val UNDER_REVIEW = "UNDER_REVIEW"
    const val APPROVED = "APPROVED"
    const val REJECTED = "REJECTED"
    const val RESUBMISSION_REQUIRED = "RESUBMISSION_REQUIRED"
    const val SUSPENDED = "SUSPENDED"
    const val DEACTIVATED = "DEACTIVATED"

    val ALL = listOf(
        PENDING,
        UNDER_REVIEW,
        APPROVED,
        REJECTED,
        RESUBMISSION_REQUIRED,
        SUSPENDED,
        DEACTIVATED
    )

    fun label(status: String): String = when (status) {
        PENDING -> "Pending"
        UNDER_REVIEW -> "Under Review"
        APPROVED -> "Approved"
        REJECTED -> "Rejected"
        RESUBMISSION_REQUIRED -> "Resubmission Required"
        SUSPENDED -> "Suspended"
        DEACTIVATED -> "Deactivated"
        else -> status
    }

    fun driverStatusMessage(status: String): String = when (status) {
        PENDING -> "Your application is waiting for verification."
        UNDER_REVIEW -> "Our team is currently reviewing your documents."
        APPROVED -> "Congratulations! Your driver registration has been approved."
        REJECTED -> "Your registration could not be approved. Please review the reason below."
        RESUBMISSION_REQUIRED -> "Some documents need correction before approval."
        SUSPENDED -> "Your driver account is temporarily suspended. Contact TIME BOUND support."
        DEACTIVATED -> "Your driver profile has been deactivated."
        else -> "Application status updated."
    }
}

object DocumentType {
    const val AADHAAR_FRONT = "AADHAAR_FRONT"
    const val AADHAAR_BACK = "AADHAAR_BACK"
    const val PAN_FRONT = "PAN_FRONT"
    const val PAN_BACK = "PAN_BACK"
    const val OWNER_SELFIE = "OWNER_SELFIE"
    const val RC_FRONT = "RC_FRONT"
    const val RC_BACK = "RC_BACK"
    const val DL_FRONT = "DL_FRONT"
    const val DL_BACK = "DL_BACK"

    fun label(type: String): String = when (type) {
        AADHAAR_FRONT -> "Aadhaar Front"
        AADHAAR_BACK -> "Aadhaar Back"
        PAN_FRONT -> "PAN Card Front"
        PAN_BACK -> "PAN Card Back"
        OWNER_SELFIE -> "Owner Selfie"
        RC_FRONT -> "Vehicle RC Front"
        RC_BACK -> "Vehicle RC Back"
        DL_FRONT -> "Driving Licence Front"
        DL_BACK -> "Driving Licence Back"
        else -> type
    }
}

@Entity(
    tableName = "users",
    indices = [
        Index(value = ["mobileNumber"], unique = true),
        Index(value = ["email"], unique = true)
    ]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val mobileNumber: String,
    val email: String?,
    val passwordHash: String,
    val passwordSalt: String,
    val role: String,
    val isMobileVerified: Boolean = false,
    val isEmailVerified: Boolean = false,
    val companyName: String = "",
    val gstNumber: String = "",
    val officialEmail: String = "",
    val accountsEmail: String = "",
    val kycCompleted: Boolean = false,
    val walletBalance: Double = 2450.0,
    val employeeId: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cities",
    indices = [Index(value = ["name"], unique = true)]
)
data class CityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val state: String,
    val distanceFromHubKm: Int = 500,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "vehicle_types",
    indices = [Index(value = ["name"], unique = true)]
)
data class VehicleTypeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val bodyLength: String,
    val weightCapacityTons: Double,
    val dimensions: String,
    val description: String,
    val imageKey: String,
    val minimumFare: Double,
    val perKmRate: Double,
    val additionalCharges: Double,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "goods_types",
    indices = [Index(value = ["name"], unique = true)]
)
data class GoodsTypeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val handlingInstructions: String,
    val isRestricted: Boolean = false,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "owner_details",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("userId")]
)
data class OwnerDetailsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val fullName: String,
    val maskedAadhaar: String = "XXXX-XXXX-4821",
    val maskedPan: String = "ABCDE****F",
    val consentAcceptedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "vehicles",
    foreignKeys = [
        ForeignKey(
            entity = OwnerDetailsEntity::class,
            parentColumns = ["id"],
            childColumns = ["ownerId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CityEntity::class,
            parentColumns = ["id"],
            childColumns = ["cityId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = VehicleTypeEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicleTypeId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["registrationNumber"], unique = true),
        Index("ownerId"),
        Index("cityId"),
        Index("vehicleTypeId")
    ]
)
data class VehicleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: Long,
    val registrationNumber: String,
    val cityId: Long,
    val vehicleTypeId: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "driver_details",
    foreignKeys = [
        ForeignKey(
            entity = OwnerDetailsEntity::class,
            parentColumns = ["id"],
            childColumns = ["ownerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("ownerId")]
)
data class DriverDetailsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: Long,
    val fullName: String,
    val mobileNumber: String,
    val isSelfDriving: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "driver_applications",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = OwnerDetailsEntity::class,
            parentColumns = ["id"],
            childColumns = ["ownerId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = DriverDetailsEntity::class,
            parentColumns = ["id"],
            childColumns = ["driverId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["referenceId"], unique = true),
        Index("userId"),
        Index("ownerId"),
        Index("vehicleId"),
        Index("driverId"),
        Index("cityId"),
        Index("status")
    ]
)
data class DriverApplicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val referenceId: String,
    val userId: Long,
    val ownerId: Long,
    val vehicleId: Long,
    val driverId: Long,
    val cityId: Long,
    val vehicleTypeId: Long,
    val status: String = ApplicationStatus.PENDING,
    val remarks: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "identity_documents",
    foreignKeys = [
        ForeignKey(
            entity = DriverApplicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["applicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("applicationId")]
)
data class IdentityDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val applicationId: Long,
    val docType: String,
    val localFilePath: String,
    val fileName: String,
    val mimeType: String = "image/jpeg",
    val fileSizeBytes: Long = 0L,
    val needsCorrection: Boolean = false,
    val uploadedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "application_status_history",
    foreignKeys = [
        ForeignKey(
            entity = DriverApplicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["applicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("applicationId")]
)
data class ApplicationStatusHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val applicationId: Long,
    val previousStatus: String,
    val newStatus: String,
    val adminName: String,
    val remarks: String,
    val changedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "notifications",
    indices = [Index("userId")]
)
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val title: String,
    val message: String,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "audit_logs",
    indices = [Index("createdAt")]
)
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actorName: String,
    val action: String,
    val entityType: String,
    val entityRef: String,
    val details: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "trips",
    indices = [Index("userId")]
)
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookingRef: String,
    val userId: Long,
    val originCity: String,
    val originAddress: String,
    val destCity: String,
    val destState: String,
    val vehicleTypeName: String,
    val truckImageKey: String,
    val goodsName: String,
    val loadType: String,
    val distanceKm: Int,
    val estimatedFare: Double,
    val estimatedFareMin: Double = estimatedFare,
    val estimatedFareMax: Double = estimatedFare,
    val extraLoadingStops: String = "",
    val extraUnloadingStops: String = "",
    val status: String = "Requested",
    val createdAt: Long = System.currentTimeMillis()
)

fun encodeStopList(stops: List<String>): String =
    stops.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")

fun decodeStopList(raw: String): List<String> =
    raw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

@Entity(
    tableName = "addresses",
    indices = [Index("userId")]
)
data class AddressEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val label: String,
    val fullAddress: String,
    val cityName: String,
    val stateName: String,
    val addressType: String = "Loading"
)

data class DriverApplicationSummary(
    val application: DriverApplicationEntity,
    val owner: OwnerDetailsEntity,
    val vehicle: VehicleEntity,
    val driver: DriverDetailsEntity,
    val city: CityEntity?,
    val vehicleType: VehicleTypeEntity?,
    val documents: List<IdentityDocumentEntity>,
    val history: List<ApplicationStatusHistoryEntity>
)

// --- Manual FTL Rate Management Domain Constants & Room v3 Entities ---

object RateStatus {
    const val RATE_PENDING = "RATE_PENDING"
    const val RATE_ENTERED = "RATE_ENTERED"
    const val PENDING_APPROVAL = "PENDING_APPROVAL"
    const val RATE_APPROVED = "RATE_APPROVED"
    const val RATE_REJECTED = "RATE_REJECTED"
    const val RATE_REVISED = "RATE_REVISED"
    const val RATE_SHARED = "RATE_SHARED"

    val ALL = listOf(
        RATE_PENDING,
        RATE_ENTERED,
        PENDING_APPROVAL,
        RATE_APPROVED,
        RATE_REJECTED,
        RATE_REVISED,
        RATE_SHARED
    )

    fun label(status: String): String = when (status) {
        RATE_PENDING -> "Rate Pending"
        RATE_ENTERED -> "Rate Entered"
        PENDING_APPROVAL -> "Pending Approval"
        RATE_APPROVED -> "Rate Approved"
        RATE_REJECTED -> "Rate Rejected"
        RATE_REVISED -> "Rate Revised"
        RATE_SHARED -> "Rate Shared"
        else -> status
    }
}

object SellerResponseStatus {
    const val UNASSIGNED = "UNASSIGNED"
    const val PENDING = "PENDING"
    const val ACCEPTED = "ACCEPTED"
    const val REJECTED = "REJECTED"

    fun label(status: String): String = when (status) {
        UNASSIGNED -> "Unassigned"
        PENDING -> "Awaiting Acceptance"
        ACCEPTED -> "Accepted"
        REJECTED -> "Rejected"
        else -> status
    }
}

object FtlLeadStatus {
    const val NEW_LEAD = "NEW_LEAD"
    const val SELLER_ASSIGNED = "SELLER_ASSIGNED"
    const val SELLER_ACCEPTED = "SELLER_ACCEPTED"
    const val SELLER_REJECTED = "SELLER_REJECTED"
    const val RATE_PENDING = "RATE_PENDING"
    const val SUPPLY_REVIEW = "SUPPLY_REVIEW"
    const val RATE_ENTERED = "RATE_ENTERED"
    const val PENDING_APPROVAL = "PENDING_APPROVAL"
    const val RATE_FINALISED = "RATE_FINALISED"
    const val RATE_SHARED = "RATE_SHARED"
    const val NEGOTIATION = "NEGOTIATION"
    const val ORDER_CONFIRMED = "ORDER_CONFIRMED"
    const val TRUCK_ASSIGNED = "TRUCK_ASSIGNED"
    const val PICKUP = "PICKUP"
    const val IN_TRANSIT = "IN_TRANSIT"
    const val DELIVERED = "DELIVERED"
    const val POD_SUBMITTED = "POD_SUBMITTED"
    const val ORDER_COMPLETED = "ORDER_COMPLETED"
    const val CANCELLED = "CANCELLED"

    val NEXT_FULFILLMENT_STEP = mapOf(
        ORDER_CONFIRMED to TRUCK_ASSIGNED,
        TRUCK_ASSIGNED to PICKUP,
        PICKUP to IN_TRANSIT,
        IN_TRANSIT to DELIVERED,
        DELIVERED to POD_SUBMITTED,
        POD_SUBMITTED to ORDER_COMPLETED
    )

    val CONFIRMED_AND_ACTIVE = setOf(
        ORDER_CONFIRMED,
        TRUCK_ASSIGNED,
        PICKUP,
        IN_TRANSIT,
        DELIVERED,
        POD_SUBMITTED,
        ORDER_COMPLETED
    )

    val COMPLETED_STATES = setOf(
        DELIVERED,
        POD_SUBMITTED,
        ORDER_COMPLETED
    )

    fun label(status: String): String = when (status) {
        NEW_LEAD -> "New Lead - Unassigned"
        SELLER_ASSIGNED -> "Seller Assigned"
        SELLER_ACCEPTED -> "Seller Accepted"
        SELLER_REJECTED -> "Seller Rejected - Reassign"
        RATE_PENDING -> "Supply Team Rate Pending"
        SUPPLY_REVIEW -> "Supply Review"
        RATE_ENTERED -> "Rate Entered"
        PENDING_APPROVAL -> "Pending Approval"
        RATE_FINALISED -> "Rate Approved"
        RATE_SHARED -> "Rate Shared"
        NEGOTIATION -> "Negotiation"
        ORDER_CONFIRMED -> "Order Confirmed"
        TRUCK_ASSIGNED -> "Truck/Driver Assigned"
        PICKUP -> "Pickup"
        IN_TRANSIT -> "In Transit"
        DELIVERED -> "Delivered"
        POD_SUBMITTED -> "POD Submitted"
        ORDER_COMPLETED -> "Order Completed"
        CANCELLED -> "Cancelled"
        else -> status
    }
}

object VendorQuoteResponse {
    const val NONE = "NONE"
    const val ACCEPTED = "ACCEPTED"
    const val REJECTED = "REJECTED"
    const val NEGOTIATION_REQUESTED = "NEGOTIATION_REQUESTED"

    fun label(status: String): String = when (status) {
        NONE -> "Awaiting Response"
        ACCEPTED -> "Accepted"
        REJECTED -> "Rejected"
        NEGOTIATION_REQUESTED -> "Negotiation Requested"
        else -> status
    }
}

@Entity(
    tableName = "ftl_settings"
)
data class FtlSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val approvalRequired: Boolean = true,
    val negotiationEnabled: Boolean = true,
    val updatedByName: String = "System",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ftl_leads",
    indices = [
        Index(value = ["bookingRef"], unique = true),
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["vendorUserId"]),
        Index(value = ["assignedSellerUserId"]),
        Index(value = ["leadStatus"]),
        Index(value = ["rateStatus"])
    ]
)
data class FtlLeadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookingRef: String,
    val idempotencyKey: String,
    val vendorUserId: Long,
    val vendorName: String = "",
    val vendorCompany: String = "",
    val createdByName: String = "",
    val originCity: String,
    val originAddress: String = "",
    val pickupDate: String = "",
    val pickupTime: String = "",
    val pickupDateTimeIso: String = "",
    val pickupDateTimeEpochMs: Long? = null,
    val pickupContactName: String = "",
    val pickupContactMobile: String = "",
    val destCity: String,
    val destState: String = "",
    val destAddress: String = "",
    val deliveryDate: String = "",
    val deliveryTime: String = "",
    val deliveryDateTimeIso: String = "",
    val deliveryDateTimeEpochMs: Long? = null,
    val deliveryContactName: String = "",
    val deliveryContactMobile: String = "",
    val extraLoadingStops: String = "",
    val extraUnloadingStops: String = "",
    val vehicleTypeName: String,
    val numberOfVehicles: Int = 1,
    val goodsName: String,
    val materialDescription: String = "",
    val quantityDescription: String = "",
    val weightTons: Double = 0.0,
    val loadingInstructions: String = "",
    val unloadingInstructions: String = "",
    val specialRequirements: String = "",
    val gstNumber: String = "",
    val supportingDocName: String = "",
    val supportingDocUri: String = "",
    val additionalRemarks: String = "",
    val preferredLoadingDate: String = "",
    val distanceKm: Int,
    val leadStatus: String = FtlLeadStatus.NEW_LEAD,
    val rateStatus: String = RateStatus.RATE_PENDING,
    val activeRevisionNumber: Int = 0,
    // Seller / Employee Assignment fields
    val assignedSellerUserId: Long? = null,
    val assignedSellerName: String? = null,
    val assignedSellerEmployeeId: String? = null,
    val assignedByUserId: Long? = null,
    val assignedByName: String? = null,
    val assignedAt: Long? = null,
    val assignmentReason: String? = null,
    val sellerResponseStatus: String = SellerResponseStatus.UNASSIGNED,
    val sellerRespondedAt: Long? = null,
    val sellerResponseNote: String = "",
    val sellerProgressNote: String = "",
    val sellerLastActionAt: Long? = null,
    // Public shared quotation snapshot (populated ONLY when Supply Team explicitly shares an approved rate)
    val sharedRevisionNumber: Int? = null,
    val sharedFreightRate: Double? = null,
    val sharedAdditionalCharges: Double? = null,
    val sharedTotalAmount: Double? = null,
    val sharedVehicleType: String? = null,
    val sharedOrigin: String? = null,
    val sharedDestination: String? = null,
    val sharedValidUntil: String? = null,
    val sharedRemarks: String? = null,
    val sharedByName: String? = null,
    val sharedAt: Long? = null,
    val vendorResponseStatus: String = VendorQuoteResponse.NONE,
    val vendorResponseNote: String = "",
    val vendorRespondedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ftl_rate_entries",
    foreignKeys = [
        ForeignKey(
            entity = FtlLeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["leadId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["leadId"]),
        Index(value = ["leadId", "revisionNumber"], unique = true)
    ]
)
data class FtlRateEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val leadId: Long,
    val revisionNumber: Int,
    val currentRevision: Boolean = true,
    val proposedFreightRate: Double,
    val additionalCharges: Double = 0.0,
    val totalAmount: Double,
    val vehicleType: String,
    val origin: String,
    val destination: String,
    val validUntil: String,
    val quotationRemarks: String = "",
    val internalNotes: String = "",
    val rateStatus: String = RateStatus.RATE_ENTERED,
    val enteredByName: String,
    val enteredAt: Long = System.currentTimeMillis(),
    val approvedByName: String? = null,
    val approvedAt: Long? = null,
    val approvalRemarks: String? = null,
    val sharedByName: String? = null,
    val sharedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ftl_rate_history",
    foreignKeys = [
        ForeignKey(
            entity = FtlLeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["leadId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["leadId"]), Index(value = ["createdAt"])]
)
data class FtlRateHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val leadId: Long,
    val action: String,
    val revisionNumber: Int,
    val previousStatus: String,
    val newStatus: String,
    val amountSnapshot: Double? = null,
    val actorName: String,
    val actorRole: String,
    val remarks: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ftl_assignment_history",
    foreignKeys = [
        ForeignKey(
            entity = FtlLeadEntity::class,
            parentColumns = ["id"],
            childColumns = ["leadId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["leadId"]), Index(value = ["createdAt"])]
)
data class FtlAssignmentHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val leadId: Long,
    val previousSellerUserId: Long? = null,
    val previousSellerName: String? = null,
    val previousSellerEmployeeId: String? = null,
    val newSellerUserId: Long? = null,
    val newSellerName: String? = null,
    val newSellerEmployeeId: String? = null,
    val actorUserId: Long,
    val actorName: String,
    val actorRole: String,
    val eventType: String, // ASSIGNED, REASSIGNED, SELLER_ACCEPTED, SELLER_REJECTED, SENT_TO_SUPPLY, SELLER_PROGRESS, SELLER_CONFIRMED
    val reason: String = "",
    val isReassignment: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Sanitized vendor/customer view model. Guarantees zero exposure of internal notes,
 * draft rates, cost calculations, or unapproved proposals.
 */
data class FtlVendorLeadView(
    val id: Long = 0,
    val bookingRef: String,
    val originCity: String,
    val originAddress: String,
    val pickupDate: String = "",
    val pickupTime: String = "",
    val pickupDateTimeIso: String = "",
    val pickupContactName: String = "",
    val pickupContactMobile: String = "",
    val destCity: String,
    val destState: String,
    val destAddress: String = "",
    val deliveryDate: String = "",
    val deliveryTime: String = "",
    val deliveryDateTimeIso: String = "",
    val deliveryContactName: String = "",
    val deliveryContactMobile: String = "",
    val extraLoadingStops: List<String>,
    val extraUnloadingStops: List<String>,
    val vehicleTypeName: String,
    val numberOfVehicles: Int = 1,
    val goodsName: String,
    val materialDescription: String,
    val quantityDescription: String = "",
    val weightTons: Double,
    val gstNumber: String = "",
    val supportingDocName: String = "",
    val additionalRemarks: String = "",
    val preferredLoadingDate: String,
    val distanceKm: Int,
    val leadStatus: String,
    val displayStatus: String,
    val assignedSellerName: String? = null,
    val rateVisible: Boolean,
    val sharedFreightRate: Double?,
    val sharedAdditionalCharges: Double?,
    val sharedTotalAmount: Double?,
    val sharedVehicleType: String?,
    val sharedOrigin: String?,
    val sharedDestination: String?,
    val sharedValidUntil: String?,
    val sharedRemarks: String?,
    val sharedAt: Long?,
    val vendorResponseStatus: String,
    val vendorResponseNote: String,
    val canRespond: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

fun FtlLeadEntity.toVendorView(): FtlVendorLeadView {
    val showQuote = (rateStatus == RateStatus.RATE_SHARED ||
        leadStatus in FtlLeadStatus.CONFIRMED_AND_ACTIVE ||
        leadStatus == FtlLeadStatus.NEGOTIATION ||
        (leadStatus == FtlLeadStatus.SUPPLY_REVIEW && sharedTotalAmount != null)) &&
        sharedTotalAmount != null && sharedTotalAmount > 0.0
    val safeDisplayStatus = when {
        leadStatus == FtlLeadStatus.SELLER_REJECTED -> "Assigning Coordinator"
        leadStatus in setOf(FtlLeadStatus.RATE_ENTERED, FtlLeadStatus.PENDING_APPROVAL, FtlLeadStatus.RATE_FINALISED) ->
            "Under Supply Review"
        else -> FtlLeadStatus.label(leadStatus)
    }
    return FtlVendorLeadView(
        id = id,
        bookingRef = bookingRef,
        originCity = originCity,
        originAddress = originAddress,
        pickupDate = pickupDate,
        pickupTime = pickupTime,
        pickupDateTimeIso = pickupDateTimeIso,
        pickupContactName = pickupContactName,
        pickupContactMobile = pickupContactMobile,
        destCity = destCity,
        destState = destState,
        destAddress = destAddress,
        deliveryDate = deliveryDate,
        deliveryTime = deliveryTime,
        deliveryDateTimeIso = deliveryDateTimeIso,
        deliveryContactName = deliveryContactName,
        deliveryContactMobile = deliveryContactMobile,
        extraLoadingStops = decodeStopList(extraLoadingStops),
        extraUnloadingStops = decodeStopList(extraUnloadingStops),
        vehicleTypeName = vehicleTypeName,
        numberOfVehicles = numberOfVehicles,
        goodsName = goodsName,
        materialDescription = materialDescription,
        quantityDescription = quantityDescription,
        weightTons = weightTons,
        gstNumber = gstNumber,
        supportingDocName = supportingDocName,
        additionalRemarks = additionalRemarks,
        preferredLoadingDate = preferredLoadingDate.ifBlank { pickupDate },
        distanceKm = distanceKm,
        leadStatus = leadStatus,
        displayStatus = safeDisplayStatus,
        assignedSellerName = assignedSellerName?.takeIf { it.isNotBlank() },
        rateVisible = showQuote,
        sharedFreightRate = if (showQuote) sharedFreightRate else null,
        sharedAdditionalCharges = if (showQuote) sharedAdditionalCharges else null,
        sharedTotalAmount = if (showQuote) sharedTotalAmount else null,
        sharedVehicleType = if (showQuote) sharedVehicleType else null,
        sharedOrigin = if (showQuote) sharedOrigin else null,
        sharedDestination = if (showQuote) sharedDestination else null,
        sharedValidUntil = if (showQuote) sharedValidUntil else null,
        sharedRemarks = if (showQuote) sharedRemarks else null,
        sharedAt = if (showQuote) sharedAt else null,
        vendorResponseStatus = vendorResponseStatus,
        vendorResponseNote = vendorResponseNote,
        canRespond = rateStatus == RateStatus.RATE_SHARED && leadStatus == FtlLeadStatus.RATE_SHARED,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

data class FtlDashboardMetrics(
    val awaitingRates: Int = 0,
    val pendingApproval: Int = 0,
    val ratesFinalised: Int = 0,
    val quotationsShared: Int = 0,
    val negotiationsInProgress: Int = 0,
    val confirmedOrders: Int = 0
) {
    companion object {
        fun fromLeads(leads: List<FtlLeadEntity>): FtlDashboardMetrics = FtlDashboardMetrics(
            awaitingRates = leads.count {
                it.rateStatus in setOf(RateStatus.RATE_PENDING, RateStatus.RATE_REJECTED) &&
                    it.leadStatus != FtlLeadStatus.CANCELLED
            },
            pendingApproval = leads.count {
                it.rateStatus == RateStatus.PENDING_APPROVAL &&
                    it.leadStatus != FtlLeadStatus.CANCELLED
            },
            ratesFinalised = leads.count {
                it.rateStatus == RateStatus.RATE_APPROVED &&
                    it.leadStatus != FtlLeadStatus.CANCELLED
            },
            quotationsShared = leads.count {
                it.rateStatus == RateStatus.RATE_SHARED &&
                    it.leadStatus == FtlLeadStatus.RATE_SHARED
            },
            negotiationsInProgress = leads.count {
                it.leadStatus == FtlLeadStatus.NEGOTIATION ||
                    (it.vendorResponseStatus == VendorQuoteResponse.NEGOTIATION_REQUESTED &&
                        it.leadStatus !in FtlLeadStatus.CONFIRMED_AND_ACTIVE &&
                        it.leadStatus != FtlLeadStatus.CANCELLED)
            },
            confirmedOrders = leads.count { it.leadStatus in FtlLeadStatus.CONFIRMED_AND_ACTIVE }
        )

        fun fromCloudLeads(leads: List<com.example.firebase.CloudFtlLead>): FtlDashboardMetrics = FtlDashboardMetrics(
            awaitingRates = leads.count {
                it.rateStatus in setOf(RateStatus.RATE_PENDING, RateStatus.RATE_REJECTED) &&
                    it.leadStatus != FtlLeadStatus.CANCELLED
            },
            pendingApproval = leads.count {
                it.rateStatus == RateStatus.PENDING_APPROVAL &&
                    it.leadStatus != FtlLeadStatus.CANCELLED
            },
            ratesFinalised = leads.count {
                it.rateStatus == RateStatus.RATE_APPROVED &&
                    it.leadStatus != FtlLeadStatus.CANCELLED
            },
            quotationsShared = leads.count {
                it.rateStatus == RateStatus.RATE_SHARED &&
                    it.leadStatus == FtlLeadStatus.RATE_SHARED
            },
            negotiationsInProgress = leads.count {
                it.leadStatus == FtlLeadStatus.NEGOTIATION ||
                    (it.vendorResponseStatus == VendorQuoteResponse.NEGOTIATION_REQUESTED &&
                        it.leadStatus !in FtlLeadStatus.CONFIRMED_AND_ACTIVE &&
                        it.leadStatus != FtlLeadStatus.CANCELLED)
            },
            confirmedOrders = leads.count { it.leadStatus in FtlLeadStatus.CONFIRMED_AND_ACTIVE }
        )
    }
}

data class FtlOwnerMetrics(
    val totalBookings: Int = 0,
    val newBookingsToday: Int = 0,
    val unassignedLeads: Int = 0,
    val assignedLeads: Int = 0,
    val acceptedBySellers: Int = 0,
    val rejectedBySellers: Int = 0,
    val awaitingRates: Int = 0,
    val ratesAwaitingApproval: Int = 0,
    val confirmedBookings: Int = 0,
    val cancelledBookings: Int = 0,
    val completedDeliveries: Int = 0
) {
    companion object {
        fun fromLeads(leads: List<FtlLeadEntity>, nowMs: Long = System.currentTimeMillis()): FtlOwnerMetrics =
            FtlOwnerMetrics(
                totalBookings = leads.size,
                newBookingsToday = leads.count { FtlScheduleUtils.isSameLocalDay(it.createdAt, nowMs) },
                unassignedLeads = leads.count {
                    (it.assignedSellerUserId == null || it.leadStatus == FtlLeadStatus.NEW_LEAD) &&
                        it.leadStatus != FtlLeadStatus.CANCELLED
                },
                assignedLeads = leads.count {
                    it.assignedSellerUserId != null && it.leadStatus != FtlLeadStatus.CANCELLED
                },
                acceptedBySellers = leads.count {
                    it.sellerResponseStatus == SellerResponseStatus.ACCEPTED &&
                        it.leadStatus != FtlLeadStatus.CANCELLED
                },
                rejectedBySellers = leads.count {
                    it.leadStatus == FtlLeadStatus.SELLER_REJECTED ||
                        it.sellerResponseStatus == SellerResponseStatus.REJECTED
                },
                awaitingRates = leads.count {
                    it.rateStatus in setOf(RateStatus.RATE_PENDING, RateStatus.RATE_REJECTED) &&
                        it.leadStatus != FtlLeadStatus.CANCELLED
                },
                ratesAwaitingApproval = leads.count {
                    it.rateStatus == RateStatus.PENDING_APPROVAL &&
                        it.leadStatus != FtlLeadStatus.CANCELLED
                },
                confirmedBookings = leads.count { it.leadStatus in FtlLeadStatus.CONFIRMED_AND_ACTIVE },
                cancelledBookings = leads.count { it.leadStatus == FtlLeadStatus.CANCELLED },
                completedDeliveries = leads.count { it.leadStatus in FtlLeadStatus.COMPLETED_STATES }
            )
    }
}

data class SellerPerformanceRow(
    val sellerUserId: Long,
    val sellerName: String,
    val employeeId: String,
    val assignedLeads: Int,
    val acceptedLeads: Int,
    val rejectedLeads: Int,
    val confirmedBookings: Int,
    val pendingLeads: Int,
    val lastActivityAt: Long?,
    val latestAssignedAt: Long?,
    val currentProgressSummary: String
) {
    companion object {
        fun compute(
            sellers: List<UserEntity>,
            leads: List<FtlLeadEntity>,
            history: List<FtlAssignmentHistoryEntity>
        ): List<SellerPerformanceRow> {
            return sellers.map { seller ->
                val activeLeads = leads.filter { it.assignedSellerUserId == seller.id }
                val sellerEvents = history.filter {
                    it.newSellerUserId == seller.id ||
                        it.previousSellerUserId == seller.id ||
                        it.actorUserId == seller.id
                }
                val everAssignedLeadIds = sellerEvents
                    .filter { it.eventType in setOf("ASSIGNED", "REASSIGNED") && it.newSellerUserId == seller.id }
                    .map { it.leadId }
                    .toSet() + activeLeads.map { it.id }.toSet()
                val acceptedCount = maxOf(
                    activeLeads.count { it.sellerResponseStatus == SellerResponseStatus.ACCEPTED },
                    sellerEvents.filter { it.eventType == "SELLER_ACCEPTED" && it.actorUserId == seller.id }
                        .map { it.leadId }.distinct().size
                )
                val rejectedCount = sellerEvents
                    .filter { it.eventType == "SELLER_REJECTED" && it.actorUserId == seller.id }
                    .map { it.leadId }.distinct().size
                val confirmedCount = activeLeads.count { it.leadStatus in FtlLeadStatus.CONFIRMED_AND_ACTIVE }
                val pendingCount = activeLeads.count {
                    it.leadStatus !in FtlLeadStatus.CONFIRMED_AND_ACTIVE &&
                        it.leadStatus != FtlLeadStatus.CANCELLED &&
                        it.leadStatus != FtlLeadStatus.SELLER_REJECTED
                }
                val lastActivity = (activeLeads.mapNotNull { it.sellerLastActionAt ?: it.updatedAt } +
                    sellerEvents.map { it.createdAt }).maxOrNull()
                val latestAssigned = (activeLeads.mapNotNull { it.assignedAt } +
                    sellerEvents.filter { it.newSellerUserId == seller.id && it.eventType in setOf("ASSIGNED", "REASSIGNED") }
                        .map { it.createdAt }).maxOrNull()
                val latestLead = activeLeads.maxByOrNull { it.updatedAt }
                val summary = if (latestLead != null) {
                    "${latestLead.bookingRef}: ${FtlLeadStatus.label(latestLead.leadStatus)}"
                } else {
                    "No active leads"
                }
                SellerPerformanceRow(
                    sellerUserId = seller.id,
                    sellerName = seller.fullName,
                    employeeId = seller.employeeId.ifBlank { "EMP-${seller.id}" },
                    assignedLeads = everAssignedLeadIds.size,
                    acceptedLeads = acceptedCount,
                    rejectedLeads = rejectedCount,
                    confirmedBookings = confirmedCount,
                    pendingLeads = pendingCount,
                    lastActivityAt = lastActivity,
                    latestAssignedAt = latestAssigned,
                    currentProgressSummary = summary
                )
            }
        }
    }
}


