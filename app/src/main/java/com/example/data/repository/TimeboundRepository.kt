package com.example.data.repository

import com.example.BuildConfig
import com.example.data.local.TimeboundDao
import com.example.data.model.AddressEntity
import com.example.data.model.ApplicationStatus
import com.example.data.model.ApplicationStatusHistoryEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.CityEntity
import com.example.data.model.DriverApplicationEntity
import com.example.data.model.DriverApplicationSummary
import com.example.data.model.DriverDetailsEntity
import com.example.data.model.GoodsTypeEntity
import com.example.data.model.IdentityDocumentEntity
import com.example.data.model.NotificationEntity
import com.example.data.model.OwnerDetailsEntity
import com.example.data.model.TripEntity
import com.example.data.model.UserEntity
import com.example.data.model.UserRole
import com.example.data.model.VehicleEntity
import com.example.data.model.VehicleTypeEntity
import com.example.data.model.encodeStopList
import com.example.data.security.SavedDocumentFile
import com.example.data.security.SecurityUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Modular OTP verifier keeping SMS gateway integration decoupled for future DLT approval.
 */
interface OtpProvider {
    suspend fun requestOtp(mobileNumber: String): Result<String>
    suspend fun verifyOtp(mobileNumber: String, code: String): Result<Boolean>
}

class DevelopmentOtpProvider(
    private val allowDevOtp: Boolean = BuildConfig.DEBUG,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) : OtpProvider {
    private val defaultDevOtp = "1234"
    private val attemptCounters = mutableMapOf<String, Int>()
    private val lockoutUntil = mutableMapOf<String, Long>()
    private val maxAttempts = 5
    private val lockoutDurationMs = 60_000L

    override suspend fun requestOtp(mobileNumber: String): Result<String> {
        if (!allowDevOtp) {
            return Result.failure(IllegalStateException("SMS OTP gateway is not configured for production."))
        }
        val clean = mobileNumber.trim()
        if (!SecurityUtils.isValidMobile(clean)) {
            return Result.failure(IllegalArgumentException("Enter a valid 10-digit Indian mobile number."))
        }
        val lockedUntil = lockoutUntil[clean] ?: 0L
        if (clockMs() < lockedUntil) {
            val remainingSec = ((lockedUntil - clockMs()) / 1000L).coerceAtLeast(1L)
            return Result.failure(IllegalStateException("Too many attempts. Try again in ${remainingSec}s."))
        }
        if (lockedUntil > 0L) {
            // The lockout has expired, so start a fresh window
            attemptCounters.remove(clean)
            lockoutUntil.remove(clean)
        }
        return Result.success("Development OTP ready. Use 1234 (no SMS sent).")
    }

    override suspend fun verifyOtp(mobileNumber: String, code: String): Result<Boolean> {
        if (!allowDevOtp) {
            return Result.failure(IllegalStateException("SMS OTP gateway is not configured for production."))
        }
        val clean = mobileNumber.trim()
        val now = clockMs()
        val lockedUntil = lockoutUntil[clean] ?: 0L
        if (now < lockedUntil) {
            val remainingSec = ((lockedUntil - now) / 1000L).coerceAtLeast(1L)
            return Result.failure(IllegalStateException("Too many attempts. Try again in ${remainingSec}s."))
        }
        val current = attemptCounters[clean] ?: 0
        if (current >= maxAttempts) {
            lockoutUntil[clean] = now + lockoutDurationMs
            return Result.failure(IllegalStateException("Too many attempts. Please wait 60 seconds before retrying."))
        }
        attemptCounters[clean] = current + 1
        val matches = MessageDigest.isEqual(
            code.trim().toByteArray(Charsets.UTF_8),
            defaultDevOtp.toByteArray(Charsets.UTF_8)
        )
        return if (matches) {
            attemptCounters.remove(clean)
            lockoutUntil.remove(clean)
            Result.success(true)
        } else {
            if (current + 1 >= maxAttempts) {
                lockoutUntil[clean] = now + lockoutDurationMs
            }
            Result.failure(IllegalArgumentException("Invalid OTP. In development mode, enter 1234."))
        }
    }
}

class TimeboundRepository(
    val dao: TimeboundDao,
    val sessionManager: SessionManager,
    val otpProvider: OtpProvider = DevelopmentOtpProvider()
) {
    val ftlEngine = FtlLocalRateEngine(dao)

    companion object {
        const val EXTRA_STOP_SURCHARGE = 800.0
    }

    // Master Data Streams
    val allCities: Flow<List<CityEntity>> = dao.observeAllCities()
    val activeCities: Flow<List<CityEntity>> = dao.observeActiveCities()
    val allVehicleTypes: Flow<List<VehicleTypeEntity>> = dao.observeAllVehicleTypes()
    val activeVehicleTypes: Flow<List<VehicleTypeEntity>> = dao.observeActiveVehicleTypes()
    val allGoodsTypes: Flow<List<GoodsTypeEntity>> = dao.observeAllGoodsTypes()
    val activeGoodsTypes: Flow<List<GoodsTypeEntity>> = dao.observeActiveGoodsTypes()
    val auditLogs: Flow<List<AuditLogEntity>> = dao.observeAuditLogs()
    val allTrips: Flow<List<TripEntity>> = dao.observeAllTrips()
    val activeSellers: Flow<List<UserEntity>> = dao.observeActiveSellers()

    fun observeUser(userId: Long): Flow<UserEntity?> = dao.observeUserById(userId)
    fun observeTrips(userId: Long): Flow<List<TripEntity>> = dao.observeTripsForUser(userId)
    fun observeAddresses(userId: Long): Flow<List<AddressEntity>> = dao.observeAddressesForUser(userId)
    fun observeNotifications(userId: Long): Flow<List<NotificationEntity>> =
        dao.observeNotificationsForUser(userId)

    val allDriverApplicationSummaries: Flow<List<DriverApplicationSummary>> =
        combine(
            dao.observeAllApplications(),
            dao.observeAllCities(),
            dao.observeAllVehicleTypes()
        ) { apps, cities, vehicles ->
            val cityMap = cities.associateBy { it.id }
            val vehicleTypeMap = vehicles.associateBy { it.id }
            apps.mapNotNull { app ->
                buildSummary(app, cityMap[app.cityId], vehicleTypeMap[app.vehicleTypeId])
            }
        }

    fun observeDriverApplicationsForUser(userId: Long): Flow<List<DriverApplicationSummary>> =
        combine(
            dao.observeApplicationsByUser(userId),
            dao.observeAllCities(),
            dao.observeAllVehicleTypes()
        ) { apps, cities, vehicles ->
            val cityMap = cities.associateBy { it.id }
            val vehicleTypeMap = vehicles.associateBy { it.id }
            apps.mapNotNull { app ->
                buildSummary(app, cityMap[app.cityId], vehicleTypeMap[app.vehicleTypeId])
            }
        }

    private suspend fun buildSummary(
        app: DriverApplicationEntity,
        city: CityEntity?,
        vehicleType: VehicleTypeEntity?
    ): DriverApplicationSummary? {
        val owner = dao.getOwnerById(app.ownerId) ?: return null
        val vehicle = dao.getVehicleById(app.vehicleId) ?: return null
        val driver = dao.getDriverById(app.driverId) ?: return null
        val docs = dao.getDocumentsForApplication(app.id)
        val history = dao.getHistoryForApplication(app.id)
        return DriverApplicationSummary(app, owner, vehicle, driver, city, vehicleType, docs, history)
    }

    /**
     * Dynamic freight calculation computed strictly from database-configured pricing.
     * Never hard-codes rates in UI screens.
     */
    fun calculateRouteEstimate(
        vehicle: VehicleTypeEntity,
        originCity: CityEntity?,
        destCity: CityEntity,
        isPartLoad: Boolean,
        overrideDistanceKm: Int? = null,
        extraStopsCount: Int = 0
    ): Pair<Int, Double> {
        val baseDistance = overrideDistanceKm?.takeIf { it > 0 } ?: if (originCity == null || originCity.id == destCity.id) {
            maxOf(120, destCity.distanceFromHubKm)
        } else {
            val delta = abs(destCity.distanceFromHubKm - originCity.distanceFromHubKm)
            if (delta < 80) 420 else delta + 180
        }
        val stopsCharge = if (!isPartLoad) extraStopsCount.coerceAtLeast(0) * EXTRA_STOP_SURCHARGE else 0.0
        val rawFare = vehicle.minimumFare + (baseDistance * vehicle.perKmRate) + vehicle.additionalCharges + stopsCharge
        val adjustedFare = if (isPartLoad) rawFare * 0.42 else rawFare
        val roundedFare = ((adjustedFare / 100.0).roundToInt() * 100).toDouble()
        return baseDistance to roundedFare
    }

    /**
     * Converts a midpoint estimated fare into a realistic budget range so the app
     * shows an estimate range instead of a single exact quote.
     */
    fun calculateFareRange(estimatedFare: Double): Pair<Double, Double> {
        val minFare = (((estimatedFare * 0.95) / 100.0).roundToInt() * 100).toDouble().coerceAtLeast(100.0)
        val maxFare = (((estimatedFare * 1.12) / 100.0).roundToInt() * 100).toDouble().coerceAtLeast(minFare + 200.0)
        return minFare to maxFare
    }

    // --- Authentication ---
    suspend fun login(identifier: String, password: String): Result<UserEntity> {
        val clean = identifier.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your username, mobile number, or email."))
        }
        val numericId = clean.toLongOrNull()
        val user = when {
            clean.contains("@") -> dao.getUserByEmail(clean.lowercase())
            SecurityUtils.isValidMobile(clean) -> dao.getUserByMobile(clean)
            numericId != null -> dao.getUserById(numericId) ?: dao.getUserByMobile(clean)
            else -> dao.getUserByUsername(clean) ?: dao.getUserByEmail(clean.lowercase())
        } ?: return Result.failure(IllegalArgumentException("Account not found. Please create an account or try Mobile OTP."))

        if (!SecurityUtils.verifyPassword(password, user.passwordSalt, user.passwordHash)) {
            return Result.failure(IllegalArgumentException("Incorrect password. Please try again."))
        }
        sessionManager.saveSession(user.id, user.role)
        return Result.success(user)
    }

    suspend fun loginDemoRole(role: String): Result<UserEntity> {
        if (!BuildConfig.DEBUG) {
            return Result.failure(IllegalStateException("Please sign in to continue."))
        }
        val mobile = when (role) {
            UserRole.CUSTOMER -> "9876543210"
            UserRole.DRIVER -> "9811223344"
            UserRole.SUPPLY_TEAM -> "9999000022"
            UserRole.SELLER -> "9999000033"
            else -> "9999000011"
        }
        val user = dao.getUserByMobile(mobile)
            ?: return Result.failure(IllegalStateException("Demo user unavailable."))
        sessionManager.saveSession(user.id, user.role)
        return Result.success(user)
    }

    /**
     * Signs in the local record that belongs to a verified Google identity, creating it if needed.
     * [cloudRole] comes from the Owner/Admin-controlled /roles/{uid} document.
     */
    suspend fun signInWithGoogleIdentity(
        uid: String,
        email: String,
        displayName: String,
        cloudRole: String
    ): Result<UserEntity> = runCatching {
        val cleanEmail = email.trim().lowercase()
        require(uid.isNotBlank() && cleanEmail.isNotBlank()) { "Google account has no verified email." }
        val salt = SecurityUtils.generateSalt()
        val unusableHash = SecurityUtils.hashPassword(SecurityUtils.generateRandomSecret(), salt)
        val existing = dao.getUserByEmail(cleanEmail)
        val user = if (existing != null) {
            // A password set before the email was verified must not keep access to this account
            val updated = existing.copy(
                role = cloudRole,
                isEmailVerified = true,
                passwordHash = if (existing.isEmailVerified) existing.passwordHash else unusableHash,
                passwordSalt = if (existing.isEmailVerified) existing.passwordSalt else salt,
                updatedAt = System.currentTimeMillis()
            )
            dao.updateUser(updated)
            updated
        } else {
            val created = UserEntity(
                fullName = displayName.ifBlank { "TIME BOUND User" },
                mobileNumber = "G-$uid",
                email = cleanEmail,
                passwordHash = unusableHash,
                passwordSalt = salt,
                role = cloudRole,
                isEmailVerified = true
            )
            created.copy(id = dao.insertUser(created))
        }
        sessionManager.saveSession(user.id, user.role)
        user
    }

    suspend fun registerUser(
        fullName: String,
        mobileNumber: String,
        email: String?,
        password: String,
        role: String,
        companyName: String = "",
        gstNumber: String = "",
        officialEmail: String? = null,
        accountsEmail: String? = null
    ): Result<UserEntity> {
        if (role !in setOf(UserRole.CUSTOMER, UserRole.DRIVER)) {
            return Result.failure(IllegalArgumentException("Self-registration is allowed for Customer or Driver accounts only."))
        }
        if (fullName.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Enter your full name."))
        }
        val cleanMobile = mobileNumber.trim()
        SecurityUtils.validateAuthenticMobile(cleanMobile)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        val normalizedEmail = email?.trim()?.lowercase().orEmpty()
        SecurityUtils.validateAuthenticEmail(normalizedEmail, "Email / User ID")?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        val cleanCompanyName = companyName.trim()
        val normalizedGst = SecurityUtils.normalizeGst(gstNumber)
        val normalizedOfficialEmail = officialEmail?.trim()?.lowercase().orEmpty()
        val normalizedAccountsEmail = accountsEmail?.trim()?.lowercase().orEmpty()

        if (role == UserRole.CUSTOMER) {
            SecurityUtils.validateCompanyName(cleanCompanyName)?.let {
                return Result.failure(IllegalArgumentException(it))
            }
            SecurityUtils.validateGstError(normalizedGst)?.let {
                return Result.failure(IllegalArgumentException(it))
            }
            SecurityUtils.validateAuthenticEmail(normalizedOfficialEmail, "Official Mail ID")?.let {
                return Result.failure(IllegalArgumentException(it))
            }
            SecurityUtils.validateAuthenticEmail(normalizedAccountsEmail, "Accounts Mail ID")?.let {
                return Result.failure(IllegalArgumentException(it))
            }
        } else {
            if (cleanCompanyName.isNotEmpty()) {
                SecurityUtils.validateCompanyName(cleanCompanyName)?.let {
                    return Result.failure(IllegalArgumentException(it))
                }
            }
            if (normalizedGst.isNotEmpty()) {
                SecurityUtils.validateGstError(normalizedGst)?.let {
                    return Result.failure(IllegalArgumentException(it))
                }
            }
            if (normalizedOfficialEmail.isNotEmpty()) {
                SecurityUtils.validateAuthenticEmail(normalizedOfficialEmail, "Official Mail ID")?.let {
                    return Result.failure(IllegalArgumentException(it))
                }
            }
            if (normalizedAccountsEmail.isNotEmpty()) {
                SecurityUtils.validateAuthenticEmail(normalizedAccountsEmail, "Accounts Mail ID")?.let {
                    return Result.failure(IllegalArgumentException(it))
                }
            }
        }
        SecurityUtils.validatePasswordError(password)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        if (dao.getUserByMobile(cleanMobile) != null) {
            return Result.failure(IllegalStateException("An account with this mobile number already exists."))
        }
        if (dao.getUserByEmail(normalizedEmail) != null) {
            return Result.failure(IllegalStateException("An account with this email already exists."))
        }
        if (normalizedGst.isNotEmpty() && dao.getUserByGstNumber(normalizedGst) != null) {
            return Result.failure(IllegalStateException("An account with this GST Registration No. already exists."))
        }

        val salt = SecurityUtils.generateSalt()
        val user = UserEntity(
            fullName = fullName.trim(),
            mobileNumber = cleanMobile,
            email = normalizedEmail,
            passwordHash = SecurityUtils.hashPassword(password, salt),
            passwordSalt = salt,
            role = role,
            isMobileVerified = false,
            isEmailVerified = false,
            companyName = companyName.trim(),
            gstNumber = normalizedGst,
            officialEmail = normalizedOfficialEmail,
            accountsEmail = normalizedAccountsEmail
        )
        val id = dao.insertUser(user)
        val saved = user.copy(id = id)
        sessionManager.saveSession(id, role)
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = saved.fullName,
                action = "REGISTER_USER",
                entityType = "USER",
                entityRef = SecurityUtils.maskMobile(saved.mobileNumber),
                details = "Created $role account."
            )
        )
        return Result.success(saved)
    }

    suspend fun ensureOrGetDriverAccount(mobileNumber: String): Result<UserEntity> {
        val clean = mobileNumber.trim()
        if (!SecurityUtils.isValidMobile(clean)) {
            return Result.failure(IllegalArgumentException("Enter a valid 10-digit Indian mobile number."))
        }
        val existing = dao.getUserByMobile(clean)
        if (existing != null) {
            if (existing.role !in setOf(UserRole.CUSTOMER, UserRole.DRIVER)) {
                return Result.failure(IllegalStateException("Admin accounts must sign in with email and password."))
            }
            val verified = existing.copy(isMobileVerified = true, updatedAt = System.currentTimeMillis())
            dao.updateUser(verified)
            sessionManager.saveSession(verified.id, verified.role)
            return Result.success(verified)
        }
        val salt = SecurityUtils.generateSalt()
        val user = UserEntity(
            fullName = "Driver Partner",
            mobileNumber = clean,
            email = null,
            passwordHash = SecurityUtils.hashPassword(SecurityUtils.generateRandomSecret(), salt),
            passwordSalt = salt,
            role = UserRole.DRIVER,
            isMobileVerified = true
        )
        val id = dao.insertUser(user)
        val saved = user.copy(id = id)
        sessionManager.saveSession(id, UserRole.DRIVER)
        return Result.success(saved)
    }

    suspend fun loginOrCreateWithOtp(mobileNumber: String, role: String): Result<UserEntity> {
        val clean = mobileNumber.trim()
        if (!SecurityUtils.isValidMobile(clean)) {
            return Result.failure(IllegalArgumentException("Enter a valid 10-digit Indian mobile number."))
        }
        val existing = dao.getUserByMobile(clean)
        if (existing != null) {
            if (existing.role !in setOf(UserRole.CUSTOMER, UserRole.DRIVER)) {
                return Result.failure(IllegalStateException("Admin accounts must sign in with email and password."))
            }
            val verified = existing.copy(isMobileVerified = true, updatedAt = System.currentTimeMillis())
            dao.updateUser(verified)
            sessionManager.saveSession(verified.id, verified.role)
            return Result.success(verified)
        }
        val safeRole = when (role) {
            UserRole.DRIVER -> UserRole.DRIVER
            else -> UserRole.CUSTOMER
        }
        val salt = SecurityUtils.generateSalt()
        val defaultName = if (safeRole == UserRole.DRIVER) "Driver Partner" else "TIME BOUND Customer"
        val user = UserEntity(
            fullName = defaultName,
            mobileNumber = clean,
            email = null,
            passwordHash = SecurityUtils.hashPassword(SecurityUtils.generateRandomSecret(), salt),
            passwordSalt = salt,
            role = safeRole,
            isMobileVerified = true
        )
        val id = dao.insertUser(user)
        val saved = user.copy(id = id)
        sessionManager.saveSession(id, safeRole)
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = defaultName,
                action = "OTP_SIGN_IN",
                entityType = "USER",
                entityRef = SecurityUtils.maskMobile(clean),
                details = "Signed in with mobile OTP as $safeRole."
            )
        )
        return Result.success(saved)
    }

    suspend fun markMobileVerified(userId: Long) {
        val user = dao.getUserById(userId) ?: return
        dao.updateUser(user.copy(isMobileVerified = true, updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateProfile(
        userId: Long,
        fullName: String,
        companyName: String,
        email: String?,
        gstNumber: String? = null,
        officialEmail: String? = null,
        accountsEmail: String? = null
    ): Result<Unit> {
        val user = dao.getUserById(userId)
            ?: return Result.failure(IllegalStateException("User not found."))
        val normalizedEmail = email?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        if (normalizedEmail != null) {
            SecurityUtils.validateAuthenticEmail(normalizedEmail, "Login Email")?.let {
                return Result.failure(IllegalArgumentException(it))
            }
            val existingByEmail = dao.getUserByEmail(normalizedEmail)
            if (existingByEmail != null && existingByEmail.id != userId) {
                return Result.failure(IllegalStateException("Another account already uses this email."))
            }
        }
        val cleanCompany = companyName.trim()
        if (user.role == UserRole.CUSTOMER || cleanCompany.isNotEmpty()) {
            SecurityUtils.validateCompanyName(cleanCompany)?.let {
                return Result.failure(IllegalArgumentException(it))
            }
        }
        val normalizedGst = gstNumber?.let { SecurityUtils.normalizeGst(it) } ?: user.gstNumber
        if (user.role == UserRole.CUSTOMER || normalizedGst.isNotEmpty()) {
            SecurityUtils.validateGstError(normalizedGst)?.let {
                return Result.failure(IllegalArgumentException(it))
            }
            val existingByGst = dao.getUserByGstNumber(normalizedGst)
            if (existingByGst != null && existingByGst.id != userId) {
                return Result.failure(IllegalStateException("Another account already uses this GST Registration No."))
            }
        }
        val normalizedOfficial = officialEmail?.trim()?.lowercase() ?: user.officialEmail
        if (user.role == UserRole.CUSTOMER || normalizedOfficial.isNotEmpty()) {
            SecurityUtils.validateAuthenticEmail(normalizedOfficial, "Official Mail ID")?.let {
                return Result.failure(IllegalArgumentException(it))
            }
        }
        val normalizedAccounts = accountsEmail?.trim()?.lowercase() ?: user.accountsEmail
        if (user.role == UserRole.CUSTOMER || normalizedAccounts.isNotEmpty()) {
            SecurityUtils.validateAuthenticEmail(normalizedAccounts, "Accounts Mail ID")?.let {
                return Result.failure(IllegalArgumentException(it))
            }
        }
        dao.updateUser(
            user.copy(
                fullName = fullName.trim().ifEmpty { user.fullName },
                companyName = companyName.trim(),
                email = normalizedEmail,
                gstNumber = normalizedGst,
                officialEmail = normalizedOfficial,
                accountsEmail = normalizedAccounts,
                updatedAt = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    suspend fun updateCustomerKyc(userId: Long, completed: Boolean) {
        if (!BuildConfig.DEBUG) return // Self-verification is not allowed; KYC needs a reviewer
        val user = dao.getUserById(userId) ?: return
        dao.updateUser(user.copy(kycCompleted = completed, updatedAt = System.currentTimeMillis()))
    }

    suspend fun rechargeWallet(userId: Long, amount: Double): Result<Double> {
        if (!amount.isFinite() || amount <= 0.0) {
            return Result.failure(IllegalArgumentException("Recharge amount must be greater than zero."))
        }
        if (!BuildConfig.DEBUG) {
            return Result.failure(IllegalStateException("Online wallet recharge is not available yet."))
        }
        if (amount > 100_000.0) {
            return Result.failure(IllegalArgumentException("Maximum single wallet recharge is ₹1,00,000."))
        }
        val user = dao.getUserById(userId)
            ?: return Result.failure(IllegalStateException("User not found."))
        val newBalance = user.walletBalance + amount
        dao.updateUser(user.copy(walletBalance = newBalance, updatedAt = System.currentTimeMillis()))
        return Result.success(newBalance)
    }

    // --- Driver Registration Submission ---
    suspend fun submitDriverApplication(
        userId: Long,
        ownerFullName: String,
        maskedAadhaar: String,
        maskedPan: String,
        vehicleNumber: String,
        cityId: Long,
        vehicleTypeId: Long,
        isSelfDriving: Boolean,
        driverFullName: String,
        driverMobile: String,
        documents: Map<String, SavedDocumentFile>,
        existingApplicationId: Long? = null
    ): Result<String> {
        if (ownerFullName.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Enter owner full name."))
        }
        val normalizedPlate = SecurityUtils.normalizeVehicleNumber(vehicleNumber)
        if (!SecurityUtils.isValidVehicleNumber(normalizedPlate)) {
            return Result.failure(IllegalArgumentException("Enter a valid vehicle number (e.g., UP16KT4821)."))
        }
        if (!isSelfDriving) {
            if (driverFullName.trim().length < 2) {
                return Result.failure(IllegalArgumentException("Enter assigned driver's full name."))
            }
            if (!SecurityUtils.isValidMobile(driverMobile)) {
                return Result.failure(IllegalArgumentException("Enter a valid 10-digit driver mobile number."))
            }
        }
        val city = dao.getCityById(cityId)
        if (city == null || !city.isActive) {
            return Result.failure(IllegalStateException("Selected operating city is inactive or unavailable."))
        }
        val vehicleType = dao.getVehicleTypeById(vehicleTypeId)
        if (vehicleType == null || !vehicleType.isActive) {
            return Result.failure(IllegalStateException("Selected vehicle type is inactive or unavailable."))
        }

        if (existingApplicationId == null) {
            val duplicate = dao.getVehicleByRegNumber(normalizedPlate)
            if (duplicate != null) {
                return Result.failure(IllegalStateException("Vehicle $normalizedPlate is already registered."))
            }
            if (documents.isEmpty()) {
                return Result.failure(IllegalArgumentException("Upload at least one required KYC document."))
            }
        }

        val now = System.currentTimeMillis()
        if (existingApplicationId != null) {
            val existing = dao.getApplicationById(existingApplicationId)
                ?: return Result.failure(IllegalStateException("Application not found."))
            if (existing.userId != userId) {
                return Result.failure(SecurityException("You do not have permission to edit this application."))
            }
            val sameNumber = dao.getVehicleByRegNumber(normalizedPlate)
            if (sameNumber != null && sameNumber.id != existing.vehicleId) {
                return Result.failure(IllegalStateException("Vehicle $normalizedPlate is already registered."))
            }
            val user = dao.getUserById(userId)
            if (user != null) {
                dao.updateUser(
                    user.copy(
                        fullName = ownerFullName.trim(),
                        isMobileVerified = true,
                        updatedAt = now
                    )
                )
            }
            // Save corrected owner, vehicle and driver details, not only the documents
            dao.getOwnerById(existing.ownerId)?.let {
                dao.updateOwnerDetails(it.copy(fullName = ownerFullName.trim(), maskedAadhaar = maskedAadhaar, maskedPan = maskedPan))
            }
            dao.getVehicleById(existing.vehicleId)?.let {
                dao.updateVehicle(it.copy(registrationNumber = normalizedPlate, cityId = cityId, vehicleTypeId = vehicleTypeId))
            }
            dao.getDriverById(existing.driverId)?.let {
                dao.updateDriverDetails(
                    it.copy(
                        fullName = if (isSelfDriving) ownerFullName.trim() else driverFullName.trim(),
                        mobileNumber = if (isSelfDriving) (user?.mobileNumber ?: driverMobile.trim()) else driverMobile.trim(),
                        isSelfDriving = isSelfDriving
                    )
                )
            }
            val updatedApp = existing.copy(
                cityId = cityId,
                vehicleTypeId = vehicleTypeId,
                status = ApplicationStatus.PENDING,
                remarks = "Resubmitted with updated documents.",
                updatedAt = now
            )
            dao.updateApplication(updatedApp)
            documents.forEach { (docType, file) ->
                dao.deleteDocumentByType(existing.id, docType)
                dao.insertDocuments(
                    listOf(
                        IdentityDocumentEntity(
                            applicationId = existing.id,
                            docType = docType,
                            localFilePath = file.localPath,
                            fileName = file.fileName,
                            mimeType = file.mimeType,
                            fileSizeBytes = file.sizeBytes,
                            needsCorrection = false,
                            uploadedAt = now
                        )
                    )
                )
            }
            dao.insertStatusHistory(
                ApplicationStatusHistoryEntity(
                    applicationId = existing.id,
                    previousStatus = existing.status,
                    newStatus = ApplicationStatus.PENDING,
                    adminName = ownerFullName.trim(),
                    remarks = "Documents resubmitted by driver."
                )
            )
            dao.insertNotification(
                NotificationEntity(
                    userId = userId,
                    title = "Resubmission Received",
                    message = "Application ${existing.referenceId} is back in queue for verification."
                )
            )
            return Result.success(existing.referenceId)
        }

        val user = dao.getUserById(userId)
        if (user != null) {
            dao.updateUser(
                user.copy(
                    fullName = ownerFullName.trim(),
                    isMobileVerified = true,
                    updatedAt = now
                )
            )
        }
        val ownerId = dao.insertOwnerDetails(
            OwnerDetailsEntity(
                userId = userId,
                fullName = ownerFullName.trim(),
                maskedAadhaar = maskedAadhaar,
                maskedPan = maskedPan,
                consentAcceptedAt = now
            )
        )
        val vehicleId = dao.insertVehicle(
            VehicleEntity(
                ownerId = ownerId,
                registrationNumber = normalizedPlate,
                cityId = cityId,
                vehicleTypeId = vehicleTypeId,
                createdAt = now
            )
        )
        val finalDriverName = if (isSelfDriving) ownerFullName.trim() else driverFullName.trim()
        val finalDriverMobile = if (isSelfDriving) (user?.mobileNumber ?: driverMobile.trim()) else driverMobile.trim()
        val driverId = dao.insertDriverDetails(
            DriverDetailsEntity(
                ownerId = ownerId,
                fullName = finalDriverName,
                mobileNumber = finalDriverMobile,
                isSelfDriving = isSelfDriving,
                createdAt = now
            )
        )

        val refId = SecurityUtils.generateApplicationReference()
        val appId = dao.insertApplication(
            DriverApplicationEntity(
                referenceId = refId,
                userId = userId,
                ownerId = ownerId,
                vehicleId = vehicleId,
                driverId = driverId,
                cityId = cityId,
                vehicleTypeId = vehicleTypeId,
                status = ApplicationStatus.PENDING,
                remarks = null,
                createdAt = now,
                updatedAt = now
            )
        )

        val docEntities = documents.map { (docType, file) ->
            IdentityDocumentEntity(
                applicationId = appId,
                docType = docType,
                localFilePath = file.localPath,
                fileName = file.fileName,
                mimeType = file.mimeType,
                fileSizeBytes = file.sizeBytes,
                uploadedAt = now
            )
        }
        dao.insertDocuments(docEntities)

        dao.insertStatusHistory(
            ApplicationStatusHistoryEntity(
                applicationId = appId,
                previousStatus = "NEW",
                newStatus = ApplicationStatus.PENDING,
                adminName = "System",
                remarks = "Initial driver registration submitted."
            )
        )
        dao.insertNotification(
            NotificationEntity(
                userId = userId,
                title = "Registration Submitted",
                message = "Application $refId is waiting for verification."
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = ownerFullName.trim(),
                action = "SUBMIT_DRIVER_APPLICATION",
                entityType = "DRIVER_APPLICATION",
                entityRef = refId,
                details = "Submitted vehicle $normalizedPlate in ${city.name} (${vehicleType.name})."
            )
        )
        return Result.success(refId)
    }

    // --- Admin Driver Status Workflow ---
    suspend fun updateApplicationStatus(
        applicationId: Long,
        newStatus: String,
        adminName: String,
        remarks: String
    ): Result<Unit> {
        if (newStatus !in ApplicationStatus.ALL) {
            return Result.failure(IllegalArgumentException("Invalid application status: $newStatus"))
        }
        if (adminName.isBlank()) {
            return Result.failure(IllegalArgumentException("Admin actor name is required."))
        }
        val requiresReason = newStatus in setOf(
            ApplicationStatus.REJECTED,
            ApplicationStatus.RESUBMISSION_REQUIRED,
            ApplicationStatus.SUSPENDED
        )
        if (requiresReason && remarks.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Provide a clear reason or remark for this status change."))
        }
        val app = dao.getApplicationById(applicationId)
            ?: return Result.failure(IllegalStateException("Application not found."))

        val now = System.currentTimeMillis()
        dao.updateApplication(
            app.copy(
                status = newStatus,
                remarks = remarks.trim().ifEmpty { null },
                updatedAt = now
            )
        )
        dao.insertStatusHistory(
            ApplicationStatusHistoryEntity(
                applicationId = app.id,
                previousStatus = app.status,
                newStatus = newStatus,
                adminName = adminName,
                remarks = remarks.trim().ifEmpty { "Status updated to ${ApplicationStatus.label(newStatus)}." },
                changedAt = now
            )
        )
        dao.insertNotification(
            NotificationEntity(
                userId = app.userId,
                title = "Status: ${ApplicationStatus.label(newStatus)}",
                message = remarks.trim().ifEmpty { ApplicationStatus.driverStatusMessage(newStatus) },
                createdAt = now
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = adminName,
                action = "UPDATE_STATUS_$newStatus",
                entityType = "DRIVER_APPLICATION",
                entityRef = app.referenceId,
                details = "${ApplicationStatus.label(app.status)} -> ${ApplicationStatus.label(newStatus)}. $remarks".trim()
            )
        )
        return Result.success(Unit)
    }

    suspend fun deleteApplication(applicationId: Long, adminName: String) {
        val app = dao.getApplicationById(applicationId) ?: return
        dao.getDocumentsForApplication(applicationId).forEach { java.io.File(it.localFilePath).delete() }
        dao.deleteApplicationById(applicationId)
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = adminName,
                action = "DELETE_APPLICATION",
                entityType = "DRIVER_APPLICATION",
                entityRef = app.referenceId,
                details = "Deleted per retention policy."
            )
        )
    }

    // --- Admin Master Configuration ---
    suspend fun saveCity(city: CityEntity, actorName: String): Result<Unit> = runCatching {
        val cleanName = city.name.trim()
        val cleanState = city.state.trim()
        if (cleanName.isBlank() || cleanState.isBlank()) {
            throw IllegalArgumentException("City name and state are required.")
        }
        if (city.distanceFromHubKm <= 0) {
            throw IllegalArgumentException("Distance from hub must be greater than zero.")
        }
        val duplicate = dao.getCityByName(cleanName)
        if (duplicate != null && duplicate.id != city.id) {
            throw IllegalStateException("City '$cleanName' already exists.")
        }
        val now = System.currentTimeMillis()
        if (city.id == 0L) {
            dao.insertCity(city.copy(name = cleanName, state = cleanState, createdAt = now, updatedAt = now))
        } else {
            dao.updateCity(city.copy(name = cleanName, state = cleanState, updatedAt = now))
        }
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = actorName,
                action = if (city.id == 0L) "CREATE_CITY" else "UPDATE_CITY",
                entityType = "CITY",
                entityRef = cleanName,
                details = "State: $cleanState, Active: ${city.isActive}"
            )
        )
    }

    suspend fun saveVehicleType(vehicle: VehicleTypeEntity, actorName: String): Result<Unit> = runCatching {
        val cleanName = vehicle.name.trim()
        if (cleanName.isBlank()) throw IllegalArgumentException("Vehicle name is required.")
        if (!vehicle.minimumFare.isFinite() || vehicle.minimumFare <= 0 ||
            !vehicle.perKmRate.isFinite() || vehicle.perKmRate <= 0
        ) {
            throw IllegalArgumentException("Minimum fare and per-km rate must be greater than zero.")
        }
        if (!vehicle.additionalCharges.isFinite() || vehicle.additionalCharges < 0) {
            throw IllegalArgumentException("Additional charges cannot be negative.")
        }
        if (!vehicle.weightCapacityTons.isFinite() || vehicle.weightCapacityTons <= 0) {
            throw IllegalArgumentException("Weight capacity must be greater than zero.")
        }
        val duplicate = dao.getVehicleTypeByName(cleanName)
        if (duplicate != null && duplicate.id != vehicle.id) {
            throw IllegalStateException("Vehicle type '$cleanName' already exists.")
        }
        val now = System.currentTimeMillis()
        if (vehicle.id == 0L) {
            dao.insertVehicleType(vehicle.copy(name = cleanName, createdAt = now, updatedAt = now))
        } else {
            dao.updateVehicleType(vehicle.copy(name = cleanName, updatedAt = now))
        }
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = actorName,
                action = if (vehicle.id == 0L) "CREATE_VEHICLE_TYPE" else "UPDATE_VEHICLE_TYPE",
                entityType = "VEHICLE_TYPE",
                entityRef = cleanName,
                details = "Min ₹${vehicle.minimumFare.toInt()}, ₹${vehicle.perKmRate}/km, Active: ${vehicle.isActive}"
            )
        )
    }

    suspend fun saveGoodsType(goods: GoodsTypeEntity, actorName: String): Result<Unit> = runCatching {
        val cleanName = goods.name.trim()
        if (cleanName.isBlank()) throw IllegalArgumentException("Goods category name is required.")
        val duplicate = dao.getGoodsTypeByName(cleanName)
        if (duplicate != null && duplicate.id != goods.id) {
            throw IllegalStateException("Goods category '$cleanName' already exists.")
        }
        val now = System.currentTimeMillis()
        if (goods.id == 0L) {
            dao.insertGoodsType(goods.copy(name = cleanName, createdAt = now, updatedAt = now))
        } else {
            dao.updateGoodsType(goods.copy(name = cleanName, updatedAt = now))
        }
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = actorName,
                action = if (goods.id == 0L) "CREATE_GOODS_TYPE" else "UPDATE_GOODS_TYPE",
                entityType = "GOODS_TYPE",
                entityRef = cleanName,
                details = "Restricted: ${goods.isRestricted}, Active: ${goods.isActive}"
            )
        )
    }

    // --- Customer Bookings & Addresses ---
    suspend fun createTripBooking(
        userId: Long,
        originCity: String,
        originAddress: String,
        destCity: String,
        destState: String,
        vehicle: VehicleTypeEntity,
        goods: GoodsTypeEntity,
        loadType: String,
        distanceKm: Int,
        estimatedFare: Double,
        extraLoadingStops: List<String> = emptyList(),
        extraUnloadingStops: List<String> = emptyList(),
        destAddress: String = "",
        materialDescription: String = "",
        weightTons: Double = 0.0,
        preferredLoadingDate: String = "",
        idempotencyKey: String? = null,
        pickupDate: String = "",
        pickupTime: String = "",
        pickupContactName: String = "",
        pickupContactMobile: String = "",
        deliveryDate: String = "",
        deliveryTime: String = "",
        deliveryContactName: String = "",
        deliveryContactMobile: String = "",
        numberOfVehicles: Int = 1,
        quantityDescription: String = "",
        loadingInstructions: String = "",
        unloadingInstructions: String = "",
        specialRequirements: String = "",
        vendorCompany: String = "",
        gstNumber: String = "",
        supportingDocName: String = "",
        supportingDocUri: String = "",
        additionalRemarks: String = ""
    ): Result<String> {
        if (originCity.isBlank() || originAddress.isBlank() || destCity.isBlank()) {
            return Result.failure(IllegalArgumentException("Pickup city, pickup address, and destination city are required."))
        }
        if (distanceKm !in 1..10_000) {
            return Result.failure(IllegalArgumentException("Route distance must be between 1 km and 10,000 km."))
        }
        if (loadType !in setOf("Full Truck", "Part Load")) {
            return Result.failure(IllegalArgumentException("Invalid load type selected."))
        }
        val dbVehicle = if (vehicle.id > 0L) dao.getVehicleTypeById(vehicle.id) else vehicle
        if (dbVehicle == null || !dbVehicle.isActive) {
            return Result.failure(IllegalStateException("Selected vehicle type is inactive or unavailable."))
        }
        val dbGoods = if (goods.id > 0L) dao.getGoodsTypeById(goods.id) else goods
        if (dbGoods == null || !dbGoods.isActive) {
            return Result.failure(IllegalStateException("Selected goods category is inactive or unavailable."))
        }
        if (dbGoods.isRestricted) {
            return Result.failure(IllegalArgumentException("Restricted goods cannot be booked."))
        }
        val isFullTruck = loadType == "Full Truck"
        val cleanLoadingStops = if (isFullTruck) {
            extraLoadingStops.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
        } else {
            emptyList()
        }
        val cleanUnloadingStops = if (isFullTruck) {
            extraUnloadingStops.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
        } else {
            emptyList()
        }

        if (isFullTruck) {
            // FTL Manual Rate Management: NEVER auto-calculate or finalize freight rate!
            val safeKey = idempotencyKey?.trim()?.takeIf { it.length >= 6 }
                ?: "ftl_${userId}_${java.util.UUID.randomUUID().toString().replace("-", "").take(16)}"
            val existingLead = dao.getFtlLeadByIdempotencyKey(safeKey)
            if (existingLead != null) {
                return Result.success(existingLead.bookingRef)
            }
            val ref = SecurityUtils.generateBookingReference()
            // Validate & create central lead FIRST so invalid schedules never insert orphan trip rows
            ftlEngine.createFtlLead(
                bookingRef = ref,
                idempotencyKey = safeKey,
                vendorUserId = userId,
                originCity = originCity,
                originAddress = originAddress,
                destCity = destCity,
                destState = destState,
                destAddress = destAddress,
                extraLoadingStops = cleanLoadingStops,
                extraUnloadingStops = cleanUnloadingStops,
                vehicleTypeName = dbVehicle.name,
                goodsName = dbGoods.name,
                materialDescription = materialDescription,
                weightTons = weightTons,
                preferredLoadingDate = preferredLoadingDate.ifBlank { pickupDate },
                distanceKm = distanceKm,
                pickupDate = pickupDate,
                pickupTime = pickupTime,
                pickupContactName = pickupContactName,
                pickupContactMobile = pickupContactMobile,
                deliveryDate = deliveryDate,
                deliveryTime = deliveryTime,
                deliveryContactName = deliveryContactName,
                deliveryContactMobile = deliveryContactMobile,
                numberOfVehicles = numberOfVehicles,
                quantityDescription = quantityDescription,
                loadingInstructions = loadingInstructions,
                unloadingInstructions = unloadingInstructions,
                specialRequirements = specialRequirements,
                vendorCompanyOverride = vendorCompany,
                gstNumber = gstNumber,
                supportingDocName = supportingDocName,
                supportingDocUri = supportingDocUri,
                additionalRemarks = additionalRemarks,
                enforceSchedule = true
            ).onFailure { return Result.failure(it) }
            val extraStopsCount = cleanLoadingStops.size + cleanUnloadingStops.size
            val indicativeUnitRaw = dbVehicle.minimumFare + (distanceKm * dbVehicle.perKmRate) + dbVehicle.additionalCharges + (extraStopsCount * 1500.0)
            val indicativeUnitFare = ((indicativeUnitRaw / 100.0).roundToInt() * 100).toDouble()
            val (unitMin, unitMax) = calculateFareRange(indicativeUnitFare)
            val truckCount = numberOfVehicles.coerceAtLeast(1)
            dao.insertTrip(
                TripEntity(
                    bookingRef = ref,
                    userId = userId,
                    originCity = originCity.trim(),
                    originAddress = originAddress.trim(),
                    destCity = destCity.trim(),
                    destState = destState.trim(),
                    vehicleTypeName = dbVehicle.name,
                    truckImageKey = dbVehicle.imageKey,
                    goodsName = dbGoods.name,
                    loadType = loadType,
                    distanceKm = distanceKm,
                    estimatedFare = 0.0, // Strictly unfinalised until Supply Team approves & shares
                    estimatedFareMin = unitMin * truckCount,
                    estimatedFareMax = unitMax * truckCount,
                    extraLoadingStops = encodeStopList(cleanLoadingStops),
                    extraUnloadingStops = encodeStopList(cleanUnloadingStops),
                    status = "Rate Pending"
                )
            )
            return Result.success(ref)
        }

        // Part Load keeps indicative DB-configured estimates
        val rawFare = dbVehicle.minimumFare + (distanceKm * dbVehicle.perKmRate) + dbVehicle.additionalCharges
        val adjustedFare = rawFare * 0.42
        val authoritativeFare = ((adjustedFare / 100.0).roundToInt() * 100).toDouble()
        val (minFare, maxFare) = calculateFareRange(authoritativeFare)

        val ref = SecurityUtils.generateBookingReference()
        dao.insertTrip(
            TripEntity(
                bookingRef = ref,
                userId = userId,
                originCity = originCity.trim(),
                originAddress = originAddress.trim(),
                destCity = destCity.trim(),
                destState = destState.trim(),
                vehicleTypeName = dbVehicle.name,
                truckImageKey = dbVehicle.imageKey,
                goodsName = dbGoods.name,
                loadType = loadType,
                distanceKm = distanceKm,
                estimatedFare = authoritativeFare,
                estimatedFareMin = minFare,
                estimatedFareMax = maxFare,
                extraLoadingStops = "",
                extraUnloadingStops = "",
                status = "Confirmed"
            )
        )
        return Result.success(ref)
    }

    /** Cancels a booking owned by this user, only before it is confirmed (Part Load: before transit). */
    suspend fun cancelBooking(userId: Long, bookingRef: String, reason: String): Result<Unit> {
        val user = dao.getUserById(userId)
            ?: return Result.failure(IllegalStateException("User not found."))
        val lead = dao.getFtlLeadByBookingRef(bookingRef)
        if (lead != null) {
            if (lead.vendorUserId != userId) return Result.failure(SecurityException("This is not your booking."))
            return ftlEngine.cancelLead(lead.id, userId, user.fullName, user.role, reason)
        }
        val trip = dao.getTripByBookingRef(bookingRef)
            ?: return Result.failure(IllegalStateException("Booking not found."))
        if (trip.userId != userId) return Result.failure(SecurityException("This is not your booking."))
        if (trip.status != "Confirmed") {
            return Result.failure(IllegalStateException("This booking can no longer be cancelled."))
        }
        dao.updateTrip(trip.copy(status = "Cancelled"))
        dao.insertAuditLog(
            AuditLogEntity(
                actorName = user.fullName,
                action = "BOOKING_CANCELLED",
                entityType = "TRIP",
                entityRef = bookingRef,
                details = reason.trim()
            )
        )
        return Result.success(Unit)
    }

    suspend fun addAddress(
        userId: Long,
        label: String,
        fullAddress: String,
        cityName: String,
        stateName: String,
        type: String
    ) {
        dao.insertAddress(
            AddressEntity(
                userId = userId,
                label = label.trim(),
                fullAddress = fullAddress.trim(),
                cityName = cityName.trim(),
                stateName = stateName.trim(),
                addressType = type
            )
        )
    }

    suspend fun deleteAddress(addressId: Long) {
        dao.deleteAddressById(addressId)
    }

    suspend fun markNotificationsRead(userId: Long) {
        dao.markAllNotificationsRead(userId)
    }
}
