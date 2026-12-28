package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AddressEntity
import com.example.data.model.ApplicationStatusHistoryEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.CityEntity
import com.example.data.model.DriverApplicationEntity
import com.example.data.model.DriverDetailsEntity
import com.example.data.model.FtlAssignmentHistoryEntity
import com.example.data.model.FtlLeadEntity
import com.example.data.model.FtlRateEntryEntity
import com.example.data.model.FtlRateHistoryEntity
import com.example.data.model.FtlSettingsEntity
import com.example.data.model.GoodsTypeEntity
import com.example.data.model.IdentityDocumentEntity
import com.example.data.model.NotificationEntity
import com.example.data.model.OwnerDetailsEntity
import com.example.data.model.TripEntity
import com.example.data.model.UserEntity
import com.example.data.model.VehicleEntity
import com.example.data.model.VehicleTypeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TimeboundDao {

    // --- Users ---
    @Query("SELECT * FROM users WHERE mobileNumber = :mobile LIMIT 1")
    suspend fun getUserByMobile(mobile: String): UserEntity?

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE gstNumber = :gstNumber AND gstNumber != '' LIMIT 1")
    suspend fun getUserByGstNumber(gstNumber: String): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(fullName) = LOWER(:name) LIMIT 1")
    suspend fun getUserByUsername(name: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: Long): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    fun observeUserById(id: Long): Flow<UserEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: UserEntity): Long

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("SELECT * FROM users WHERE role = 'SELLER' AND isActive = 1 ORDER BY fullName ASC")
    fun observeActiveSellers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE role = 'SELLER' AND isActive = 1 ORDER BY fullName ASC")
    suspend fun getActiveSellers(): List<UserEntity>

    @Query("SELECT * FROM users WHERE role = :role ORDER BY fullName ASC")
    suspend fun getUsersByRole(role: String): List<UserEntity>

    @Query("SELECT * FROM users WHERE role IN ('OWNER', 'SUPER_ADMIN', 'ADMIN') AND isActive = 1 ORDER BY id ASC")
    suspend fun getOwnerAndAdminUsers(): List<UserEntity>

    // --- Cities ---
    @Query("SELECT * FROM cities ORDER BY name ASC")
    fun observeAllCities(): Flow<List<CityEntity>>

    @Query("SELECT * FROM cities WHERE isActive = 1 ORDER BY id ASC")
    fun observeActiveCities(): Flow<List<CityEntity>>

    @Query("SELECT * FROM cities WHERE id = :id LIMIT 1")
    suspend fun getCityById(id: Long): CityEntity?

    @Query("SELECT * FROM cities WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getCityByName(name: String): CityEntity?

    @Query("SELECT COUNT(*) FROM cities")
    suspend fun countCities(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCity(city: CityEntity): Long

    @Update
    suspend fun updateCity(city: CityEntity)

    // --- Vehicle Types ---
    @Query("SELECT * FROM vehicle_types ORDER BY minimumFare ASC")
    fun observeAllVehicleTypes(): Flow<List<VehicleTypeEntity>>

    @Query("SELECT * FROM vehicle_types WHERE isActive = 1 ORDER BY minimumFare ASC")
    fun observeActiveVehicleTypes(): Flow<List<VehicleTypeEntity>>

    @Query("SELECT * FROM vehicle_types WHERE id = :id LIMIT 1")
    suspend fun getVehicleTypeById(id: Long): VehicleTypeEntity?

    @Query("SELECT * FROM vehicle_types WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getVehicleTypeByName(name: String): VehicleTypeEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVehicleType(vehicleType: VehicleTypeEntity): Long

    @Update
    suspend fun updateVehicleType(vehicleType: VehicleTypeEntity)

    // --- Goods Types ---
    @Query("SELECT * FROM goods_types ORDER BY isRestricted ASC, name ASC")
    fun observeAllGoodsTypes(): Flow<List<GoodsTypeEntity>>

    @Query("SELECT * FROM goods_types WHERE isActive = 1 ORDER BY isRestricted ASC, name ASC")
    fun observeActiveGoodsTypes(): Flow<List<GoodsTypeEntity>>

    @Query("SELECT * FROM goods_types WHERE id = :id LIMIT 1")
    suspend fun getGoodsTypeById(id: Long): GoodsTypeEntity?

    @Query("SELECT * FROM goods_types WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getGoodsTypeByName(name: String): GoodsTypeEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGoodsType(goodsType: GoodsTypeEntity): Long

    @Update
    suspend fun updateGoodsType(goodsType: GoodsTypeEntity)

    // --- Owner, Vehicle, Driver ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOwnerDetails(owner: OwnerDetailsEntity): Long

    @Query("SELECT * FROM owner_details WHERE id = :id LIMIT 1")
    suspend fun getOwnerById(id: Long): OwnerDetailsEntity?

    @Query("SELECT * FROM vehicles WHERE registrationNumber = :regNo LIMIT 1")
    suspend fun getVehicleByRegNumber(regNo: String): VehicleEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVehicle(vehicle: VehicleEntity): Long

    @Query("SELECT * FROM vehicles WHERE id = :id LIMIT 1")
    suspend fun getVehicleById(id: Long): VehicleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDriverDetails(driver: DriverDetailsEntity): Long

    @Query("SELECT * FROM driver_details WHERE id = :id LIMIT 1")
    suspend fun getDriverById(id: Long): DriverDetailsEntity?

    @Update
    suspend fun updateOwnerDetails(owner: OwnerDetailsEntity)

    @Update
    suspend fun updateVehicle(vehicle: VehicleEntity)

    @Update
    suspend fun updateDriverDetails(driver: DriverDetailsEntity)

    // --- Driver Applications ---
    @Query("SELECT * FROM driver_applications ORDER BY updatedAt DESC")
    fun observeAllApplications(): Flow<List<DriverApplicationEntity>>

    @Query("SELECT * FROM driver_applications WHERE userId = :userId ORDER BY updatedAt DESC")
    fun observeApplicationsByUser(userId: Long): Flow<List<DriverApplicationEntity>>

    @Query("SELECT * FROM driver_applications WHERE id = :id LIMIT 1")
    suspend fun getApplicationById(id: Long): DriverApplicationEntity?

    @Query("SELECT * FROM driver_applications WHERE userId = :userId LIMIT 1")
    suspend fun getLatestApplicationForUser(userId: Long): DriverApplicationEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertApplication(application: DriverApplicationEntity): Long

    @Update
    suspend fun updateApplication(application: DriverApplicationEntity)

    @Query("DELETE FROM driver_applications WHERE id = :id")
    suspend fun deleteApplicationById(id: Long)

    // --- Identity Documents ---
    @Query("SELECT * FROM identity_documents WHERE applicationId = :appId ORDER BY docType ASC")
    suspend fun getDocumentsForApplication(appId: Long): List<IdentityDocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocuments(docs: List<IdentityDocumentEntity>)

    @Query("DELETE FROM identity_documents WHERE applicationId = :appId AND docType = :docType")
    suspend fun deleteDocumentByType(appId: Long, docType: String)

    // --- Application Status History ---
    @Query("SELECT * FROM application_status_history WHERE applicationId = :appId ORDER BY changedAt DESC")
    suspend fun getHistoryForApplication(appId: Long): List<ApplicationStatusHistoryEntity>

    @Insert
    suspend fun insertStatusHistory(history: ApplicationStatusHistoryEntity)

    // --- Notifications ---
    @Query("SELECT * FROM notifications WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeNotificationsForUser(userId: Long): Flow<List<NotificationEntity>>

    @Insert
    suspend fun insertNotification(notification: NotificationEntity)

    @Query("UPDATE notifications SET isRead = 1 WHERE userId = :userId")
    suspend fun markAllNotificationsRead(userId: Long)

    // --- Audit Logs ---
    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT 100")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert
    suspend fun insertAuditLog(log: AuditLogEntity)

    // --- Trips & Bookings ---
    @Query("SELECT * FROM trips WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeTripsForUser(userId: Long): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips ORDER BY createdAt DESC")
    fun observeAllTrips(): Flow<List<TripEntity>>

    @Insert
    suspend fun insertTrip(trip: TripEntity): Long

    // --- Addresses ---
    @Query("SELECT * FROM addresses WHERE userId = :userId ORDER BY id ASC")
    fun observeAddressesForUser(userId: Long): Flow<List<AddressEntity>>

    @Insert
    suspend fun insertAddress(address: AddressEntity): Long

    @Query("DELETE FROM addresses WHERE id = :id")
    suspend fun deleteAddressById(id: Long)

    // --- Trip lookup/update for FTL quote sync ---
    @Query("SELECT * FROM trips WHERE bookingRef = :bookingRef LIMIT 1")
    suspend fun getTripByBookingRef(bookingRef: String): TripEntity?

    @Update
    suspend fun updateTrip(trip: TripEntity)

    // --- FTL Rate Settings ---
    @Query("SELECT * FROM ftl_settings WHERE id = 1 LIMIT 1")
    fun observeFtlSettings(): Flow<FtlSettingsEntity?>

    @Query("SELECT * FROM ftl_settings WHERE id = 1 LIMIT 1")
    suspend fun getFtlSettings(): FtlSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFtlSettings(settings: FtlSettingsEntity)

    // --- FTL Leads ---
    @Query("SELECT * FROM ftl_leads ORDER BY updatedAt DESC")
    fun observeAllFtlLeads(): Flow<List<FtlLeadEntity>>

    @Query("SELECT * FROM ftl_leads WHERE vendorUserId = :vendorUserId ORDER BY updatedAt DESC")
    fun observeFtlLeadsForVendor(vendorUserId: Long): Flow<List<FtlLeadEntity>>

    @Query("SELECT * FROM ftl_leads WHERE assignedSellerUserId = :sellerUserId ORDER BY updatedAt DESC")
    fun observeFtlLeadsForSeller(sellerUserId: Long): Flow<List<FtlLeadEntity>>

    @Query("SELECT * FROM ftl_leads WHERE id = :leadId LIMIT 1")
    suspend fun getFtlLeadById(leadId: Long): FtlLeadEntity?

    @Query("SELECT * FROM ftl_leads WHERE idempotencyKey = :idempotencyKey LIMIT 1")
    suspend fun getFtlLeadByIdempotencyKey(idempotencyKey: String): FtlLeadEntity?

    @Query("SELECT * FROM ftl_leads WHERE bookingRef = :bookingRef LIMIT 1")
    suspend fun getFtlLeadByBookingRef(bookingRef: String): FtlLeadEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFtlLead(lead: FtlLeadEntity): Long

    @Update
    suspend fun updateFtlLead(lead: FtlLeadEntity)

    // --- FTL Manual Rate Revisions (Internal Only) ---
    @Query("SELECT * FROM ftl_rate_entries WHERE leadId = :leadId ORDER BY revisionNumber DESC")
    fun observeRateEntriesForLead(leadId: Long): Flow<List<FtlRateEntryEntity>>

    @Query("SELECT * FROM ftl_rate_entries WHERE leadId = :leadId ORDER BY revisionNumber DESC")
    suspend fun getRateEntriesForLead(leadId: Long): List<FtlRateEntryEntity>

    @Query("SELECT * FROM ftl_rate_entries WHERE leadId = :leadId AND currentRevision = 1 LIMIT 1")
    suspend fun getCurrentRateEntryForLead(leadId: Long): FtlRateEntryEntity?

    @Query("SELECT * FROM ftl_rate_entries WHERE id = :rateId LIMIT 1")
    suspend fun getRateEntryById(rateId: Long): FtlRateEntryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRateEntry(entry: FtlRateEntryEntity): Long

    @Update
    suspend fun updateRateEntry(entry: FtlRateEntryEntity)

    // --- FTL Rate Revision & Audit History (Append-Only) ---
    @Query("SELECT * FROM ftl_rate_history WHERE leadId = :leadId ORDER BY createdAt DESC, id DESC")
    fun observeRateHistoryForLead(leadId: Long): Flow<List<FtlRateHistoryEntity>>

    @Query("SELECT * FROM ftl_rate_history WHERE leadId = :leadId ORDER BY createdAt DESC, id DESC")
    suspend fun getRateHistoryForLead(leadId: Long): List<FtlRateHistoryEntity>

    @Insert
    suspend fun insertRateHistory(event: FtlRateHistoryEntity)

    // --- FTL Seller Assignment History (Append-Only) ---
    @Query("SELECT * FROM ftl_assignment_history WHERE leadId = :leadId ORDER BY createdAt DESC, id DESC")
    fun observeAssignmentHistoryForLead(leadId: Long): Flow<List<FtlAssignmentHistoryEntity>>

    @Query("SELECT * FROM ftl_assignment_history WHERE leadId = :leadId ORDER BY createdAt DESC, id DESC")
    suspend fun getAssignmentHistoryForLead(leadId: Long): List<FtlAssignmentHistoryEntity>

    @Query("SELECT * FROM ftl_assignment_history ORDER BY createdAt DESC, id DESC")
    fun observeAllAssignmentHistory(): Flow<List<FtlAssignmentHistoryEntity>>

    @Insert
    suspend fun insertAssignmentHistory(event: FtlAssignmentHistoryEntity)
}
