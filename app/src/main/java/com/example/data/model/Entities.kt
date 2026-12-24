package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object UserRole {
    const val CUSTOMER = "CUSTOMER"
    const val DRIVER = "DRIVER"
    const val ADMIN = "ADMIN"
    const val SUPER_ADMIN = "SUPER_ADMIN"
    const val OPERATIONS = "OPERATIONS"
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
