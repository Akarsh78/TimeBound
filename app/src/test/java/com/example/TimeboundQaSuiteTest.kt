package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.TimeboundDatabase
import com.example.data.model.ApplicationStatus
import com.example.data.model.CityEntity
import com.example.data.model.DocumentType
import com.example.data.model.GoodsTypeEntity
import com.example.data.model.UserRole
import com.example.data.model.VehicleTypeEntity
import com.example.data.repository.DevelopmentOtpProvider
import com.example.data.repository.SessionManager
import com.example.data.repository.TimeboundRepository
import com.example.data.security.SavedDocumentFile
import com.example.data.security.SecurityUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TimeboundQaSuiteTest {

    private lateinit var context: Context
    private lateinit var db: TimeboundDatabase
    private lateinit var sessionManager: SessionManager
    private lateinit var repo: TimeboundRepository

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TimeboundDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        TimeboundDatabase.seedIfEmpty(db)
        sessionManager = SessionManager(context)
        repo = TimeboundRepository(
            dao = db.dao(),
            sessionManager = sessionManager,
            otpProvider = DevelopmentOtpProvider(allowDevOtp = true)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    // --- 1. SecurityUtils Tests ---

    @Test
    fun `password hashing uses PBKDF2 with unique salt and verifies legacy SHA-256`() {
        val salt1 = SecurityUtils.generateSalt()
        val salt2 = SecurityUtils.generateSalt()
        assertNotEquals(salt1, salt2)

        val hash1 = SecurityUtils.hashPassword("SecurePass@123", salt1)
        val hash2 = SecurityUtils.hashPassword("SecurePass@123", salt2)
        assertTrue(hash1.startsWith("pbkdf2_sha256$"))
        assertNotEquals(hash1, hash2)
        assertTrue(SecurityUtils.verifyPassword("SecurePass@123", salt1, hash1))
        assertFalse(SecurityUtils.verifyPassword("WrongPass@123", salt1, hash1))

        // Backward-compatible legacy SHA-256 check
        val legacyDigest = MessageDigest.getInstance("SHA-256")
            .digest("$salt1:Legacy@123".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        assertTrue(SecurityUtils.verifyPassword("Legacy@123", salt1, legacyDigest))
        assertFalse(SecurityUtils.verifyPassword("Wrong@123", salt1, legacyDigest))
    }

    @Test
    fun `mobile email vehicle validation and masking handle boundary cases`() {
        assertTrue(SecurityUtils.isValidMobile("9876543210"))
        assertTrue(SecurityUtils.isValidMobile("6000000001"))
        assertFalse(SecurityUtils.isValidMobile("5876543210")) // invalid prefix
        assertFalse(SecurityUtils.isValidMobile("987654321"))  // 9 digits
        assertFalse(SecurityUtils.isValidMobile("98765432109")) // 11 digits
        assertFalse(SecurityUtils.isValidMobile("abcdefghij"))

        assertTrue(SecurityUtils.isValidEmail("ops@timebound.in"))
        assertFalse(SecurityUtils.isValidEmail("not-an-email"))
        assertFalse(SecurityUtils.isValidEmail(""))

        assertTrue(SecurityUtils.isValidVehicleNumber("UP16KT4821"))
        assertTrue(SecurityUtils.isValidVehicleNumber("dl-01 ab 1234"))
        assertEquals("DL01AB1234", SecurityUtils.normalizeVehicleNumber("dl-01 ab 1234"))
        assertFalse(SecurityUtils.isValidVehicleNumber("12345"))
        assertFalse(SecurityUtils.isValidVehicleNumber("INVALID"))

        assertEquals("XXXXXX3210", SecurityUtils.maskMobile("9876543210"))
    }

    // --- 2. Auth, Registration & OTP Security Tests ---

    @Test
    fun `registration validates fields rejects duplicates and blocks admin self-escalation`() = runBlocking {
        // Admin self-signup blocked
        val adminAttempt = repo.registerUser(
            fullName = "Mallory",
            mobileNumber = "9123456789",
            email = "mallory@evil.com",
            password = "Password@1",
            role = UserRole.SUPER_ADMIN
        )
        assertTrue(adminAttempt.isFailure)

        // Short password rejected
        assertTrue(
            repo.registerUser("Valid User", "9123456780", "u@test.com", "12345", UserRole.CUSTOMER).isFailure
        )

        // Invalid mobile rejected
        assertTrue(
            repo.registerUser("Valid User", "12345", "u@test.com", "123456", UserRole.CUSTOMER).isFailure
        )

        // Invalid email rejected
        assertTrue(
            repo.registerUser("Valid User", "9123456780", "bad-email", "123456", UserRole.CUSTOMER).isFailure
        )

        // Valid signup succeeds with all authentic customer business fields
        val ok = repo.registerUser(
            fullName = "Priya Sharma",
            mobileNumber = "9123456781",
            email = "priya@logistics.in",
            password = "Strong@123",
            role = UserRole.CUSTOMER,
            companyName = "Sharma Cargo Pvt Ltd",
            gstNumber = "07AABCT1234F1ZS",
            officialEmail = "ops@logistics.in",
            accountsEmail = "accounts@logistics.in"
        )
        assertTrue(ok.isSuccess)
        val user = ok.getOrThrow()
        assertEquals(UserRole.CUSTOMER, user.role)

        // Duplicate mobile rejected
        assertTrue(
            repo.registerUser(
                "Duplicate Mobile", "9123456781", "other@logistics.in", "Strong@123",
                UserRole.CUSTOMER, "Other Cargo Pvt Ltd", "27AAACT5678M1ZO",
                "ops@other.in", "accounts@other.in"
            ).isFailure
        )

        // Duplicate email rejected
        assertTrue(
            repo.registerUser(
                "Duplicate Email", "9123456782", "PRIYA@LOGISTICS.IN", "Strong@123",
                UserRole.CUSTOMER, "Other Cargo Pvt Ltd", "27AAACT5678M1ZO",
                "ops@other.in", "accounts@other.in"
            ).isFailure
        )

        // Duplicate GSTIN rejected
        assertTrue(
            repo.registerUser(
                "Duplicate GST", "9123456783", "fresh@logistics.in", "Strong@123",
                UserRole.CUSTOMER, "Fresh Cargo Pvt Ltd", "07AABCT1234F1ZS",
                "ops@fresh.in", "accounts@fresh.in"
            ).isFailure
        )

        // Fake / placeholder / disposable / weak values rejected
        assertNotNull(SecurityUtils.validateAuthenticMobile("9999999999"))
        assertNotNull(SecurityUtils.validateAuthenticMobile("8000000000"))
        assertNull(SecurityUtils.validateAuthenticMobile("9123456784"))
        assertNotNull(SecurityUtils.validateAuthenticEmail("user@mailinator.com", "Email"))
        assertNotNull(SecurityUtils.validateAuthenticEmail("user@example.com", "Email"))
        assertNotNull(SecurityUtils.validateCompanyName("test"))
        assertNotNull(SecurityUtils.validateCompanyName("NA"))
        assertNotNull(SecurityUtils.validatePasswordError("123456"))
        assertNotNull(SecurityUtils.validatePasswordError("password123"))
        assertNotNull(SecurityUtils.validatePasswordError("StrongPass"))
        assertNull(SecurityUtils.validatePasswordError("FleetOps@2026"))
    }

    @Test
    fun `login authenticates valid credentials and rejects wrong passwords`() = runBlocking {
        val ok = repo.login("admin@timebound.in", "Admin@123")
        assertTrue(ok.isSuccess)
        assertEquals(UserRole.SUPER_ADMIN, ok.getOrThrow().role)

        val byMobile = repo.login("9876543210", "Timebound@123")
        assertTrue(byMobile.isSuccess)

        assertTrue(repo.login("admin@timebound.in", "WrongPassword").isFailure)
        assertTrue(repo.login("nonexistent@timebound.in", "Admin@123").isFailure)
        assertTrue(repo.login("", "Admin@123").isFailure)
    }

    @Test
    fun `otp provider enforces release kill-switch lockout cooldown and blocks admin takeover`() = runBlocking {
        // Production kill-switch
        val prodOtp = DevelopmentOtpProvider(allowDevOtp = false)
        assertTrue(prodOtp.requestOtp("9876543210").isFailure)
        assertTrue(prodOtp.verifyOtp("9876543210", "1234").isFailure)

        // Lockout after 5 failed attempts persists even if requestOtp is called again
        var fakeTime = 1_000_000L
        val devOtp = DevelopmentOtpProvider(allowDevOtp = true, clockMs = { fakeTime })
        assertTrue(devOtp.requestOtp("9876500001").isSuccess)
        repeat(5) {
            assertTrue(devOtp.verifyOtp("9876500001", "0000").isFailure)
        }
        assertTrue(devOtp.requestOtp("9876500001").isFailure) // locked!
        assertTrue(devOtp.verifyOtp("9876500001", "1234").isFailure) // locked even with right code!

        fakeTime += 61_000L // advance past 60s lockout
        assertTrue(devOtp.requestOtp("9876500001").isSuccess)
        assertTrue(devOtp.verifyOtp("9876500001", "1234").isSuccess)

        // Admin account takeover via OTP blocked
        assertTrue(repo.loginOrCreateWithOtp("9999000011", UserRole.CUSTOMER).isFailure)
        assertTrue(repo.ensureOrGetDriverAccount("9999000011").isFailure)

        // New OTP account gets random non-deterministic password (not Otp@<last4>)
        val newUser = repo.loginOrCreateWithOtp("9876500099", UserRole.CUSTOMER).getOrThrow()
        assertFalse(SecurityUtils.verifyPassword("Otp@0099", newUser.passwordSalt, newUser.passwordHash))
    }

    // --- 3. Profile & Wallet Validation Tests ---

    @Test
    fun `profile email validation and wallet recharge bounds are enforced`() = runBlocking {
        val customer = db.dao().getUserByMobile("9876543210")!!
        assertTrue(repo.updateProfile(customer.id, "Akarsh", "Adclan", "bad-email").isFailure)
        assertTrue(
            repo.updateProfile(
                userId = customer.id,
                fullName = "Akarsh K",
                companyName = "Adclan Media",
                email = "akarsh@timebound.in",
                gstNumber = "07AABCT1234F1ZS",
                officialEmail = "ops@adclan.in",
                accountsEmail = "accounts@adclan.in"
            ).isSuccess
        )

        assertTrue(repo.rechargeWallet(customer.id, -500.0).isFailure)
        assertTrue(repo.rechargeWallet(customer.id, 0.0).isFailure)
        assertTrue(repo.rechargeWallet(customer.id, Double.NaN).isFailure)
        assertTrue(repo.rechargeWallet(customer.id, Double.POSITIVE_INFINITY).isFailure)
        assertTrue(repo.rechargeWallet(customer.id, 250_000.0).isFailure)

        val before = customer.walletBalance
        val after = repo.rechargeWallet(customer.id, 2500.0).getOrThrow()
        assertEquals(before + 2500.0, after, 0.01)
    }

    // --- 4. Fare Calculation & Trip Booking Integrity Tests ---

    @Test
    fun `fare calculation handles full truck part load and live road distance override`() = runBlocking {
        val cities = repo.activeCities.first()
        val vehicles = repo.activeVehicleTypes.first()
        val origin = cities.first { it.name == "Gautam Buddha Nagar" }
        val dest = cities.first { it.name == "Lucknow" }
        val container = vehicles.first { it.name.contains("Container") }

        val (distFallback, fullFare) = repo.calculateRouteEstimate(container, origin, dest, isPartLoad = false)
        assertTrue(distFallback > 0)
        assertTrue(fullFare > container.minimumFare)

        val (overrideDist, liveFare) = repo.calculateRouteEstimate(
            container, origin, dest, isPartLoad = false, overrideDistanceKm = 500
        )
        assertEquals(500, overrideDist)
        val expectedRaw = container.minimumFare + (500 * container.perKmRate) + container.additionalCharges
        val expectedRounded = (Math.round(expectedRaw / 100.0) * 100).toDouble()
        assertEquals(expectedRounded, liveFare, 0.01)

        val (_, partLoadFare) = repo.calculateRouteEstimate(
            container, origin, dest, isPartLoad = true, overrideDistanceKm = 500
        )
        assertTrue(partLoadFare < liveFare)
    }

    @Test
    fun `trip booking blocks restricted goods invalid inputs and recomputes tampered fare`() = runBlocking {
        val customer = db.dao().getUserByMobile("9876543210")!!
        val vehicle = repo.activeVehicleTypes.first().first()
        val allGoods = repo.allGoodsTypes.first()
        val restricted = allGoods.first { it.isRestricted }
        val allowed = allGoods.first { !it.isRestricted }

        // Restricted goods blocked
        assertTrue(
            repo.createTripBooking(
                customer.id, "Noida", "Sector 6", "Lucknow", "UP",
                vehicle, restricted, "Full Truck", 500, 1000.0
            ).isFailure
        )

        // Blank address / invalid distance / invalid load type blocked
        assertTrue(
            repo.createTripBooking(
                customer.id, "Noida", "", "Lucknow", "UP",
                vehicle, allowed, "Full Truck", 500, 1000.0
            ).isFailure
        )
        assertTrue(
            repo.createTripBooking(
                customer.id, "Noida", "Sector 6", "Lucknow", "UP",
                vehicle, allowed, "Full Truck", 0, 1000.0
            ).isFailure
        )
        assertTrue(
            repo.createTripBooking(
                customer.id, "Noida", "Sector 6", "Lucknow", "UP",
                vehicle, allowed, "Invalid Load", 500, 1000.0
            ).isFailure
        )

        // Inactive vehicle blocked
        repo.saveVehicleType(vehicle.copy(isActive = false), "Admin")
        assertTrue(
            repo.createTripBooking(
                customer.id, "Noida", "Sector 6", "Lucknow", "UP",
                vehicle, allowed, "Full Truck", 500, 1000.0
            ).isFailure
        )
        repo.saveVehicleType(vehicle.copy(isActive = true), "Admin")

        // Full Truck ignores caller-supplied fare and MUST create Rate Pending FTL lead (zero auto-pricing)
        val cal = java.util.Calendar.getInstance()
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        cal.add(java.util.Calendar.DAY_OF_YEAR, 3)
        val pickupDate = sdf.format(cal.time)
        cal.add(java.util.Calendar.DAY_OF_YEAR, 2)
        val deliveryDate = sdf.format(cal.time)
        val ftlRef = repo.createTripBooking(
            customer.id, "Noida", "Sector 6", "Lucknow", "UP",
            vehicle, allowed, "Full Truck", 500, 1.0,
            pickupDate = pickupDate,
            pickupTime = "09:30",
            pickupContactName = "Rajesh Kumar",
            pickupContactMobile = "9876543211",
            deliveryDate = deliveryDate,
            deliveryTime = "18:00",
            deliveryContactName = "Anil Gupta",
            deliveryContactMobile = "9876543212"
        ).getOrThrow()
        val storedFtlTrip = repo.observeTrips(customer.id).first().first { it.bookingRef == ftlRef }
        assertEquals(0.0, storedFtlTrip.estimatedFare, 0.001)
        assertEquals("Rate Pending", storedFtlTrip.status)
        val createdLead = db.dao().getFtlLeadByBookingRef(ftlRef)
        assertNotNull(createdLead)
        assertEquals("RATE_PENDING", createdLead!!.rateStatus)

        // Part Load recomputes indicative fare from authoritative DB rate (tampered 1.0 ignored)
        val ptlRef = repo.createTripBooking(
            customer.id, "Noida", "Sector 6", "Lucknow", "UP",
            vehicle, allowed, "Part Load", 500, 1.0
        ).getOrThrow()
        val storedPtlTrip = repo.observeTrips(customer.id).first().first { it.bookingRef == ptlRef }
        val expectedPartRaw = (vehicle.minimumFare + (500 * vehicle.perKmRate) + vehicle.additionalCharges) * 0.42
        val expectedPartRounded = (Math.round(expectedPartRaw / 100.0) * 100).toDouble()
        assertEquals(expectedPartRounded, storedPtlTrip.estimatedFare, 0.01)
    }

    // --- 5. Driver Onboarding, Ownership & Admin Status Workflow Tests ---

    @Test
    fun `driver onboarding enforces validations duplicate plates IDOR check and status history`() = runBlocking {
        val driver1 = repo.registerUser("Vikram Singh", "9800000001", "vikram@drv.in", "Pass@123", UserRole.DRIVER).getOrThrow()
        val driver2 = repo.registerUser("Suresh Yadav", "9800000002", "suresh@drv.in", "Pass@123", UserRole.DRIVER).getOrThrow()
        val city = repo.activeCities.first().first()
        val vehicleType = repo.activeVehicleTypes.first().first()
        val docs = mapOf(
            DocumentType.AADHAAR_FRONT to SavedDocumentFile("sample://af", "af.jpg", "image/jpeg", 1024L)
        )

        // Missing docs rejected for new submission
        assertTrue(
            repo.submitDriverApplication(
                driver1.id, "Vikram Singh", "XXXX-XXXX-1234", "ABCDE****F",
                "MH12AB9999", city.id, vehicleType.id, true,
                "Vikram Singh", "9800000001", emptyMap()
            ).isFailure
        )

        // Invalid plate rejected
        assertTrue(
            repo.submitDriverApplication(
                driver1.id, "Vikram Singh", "XXXX-XXXX-1234", "ABCDE****F",
                "BADPLATE", city.id, vehicleType.id, true,
                "Vikram Singh", "9800000001", docs
            ).isFailure
        )

        // Valid submit succeeds
        val refId = repo.submitDriverApplication(
            driver1.id, "Vikram Singh", "XXXX-XXXX-1234", "ABCDE****F",
            "mh-12 ab 9999", city.id, vehicleType.id, true,
            "Vikram Singh", "9800000001", docs
        ).getOrThrow()
        assertTrue(refId.startsWith("TB-DRV-"))

        // Duplicate vehicle registration rejected
        assertTrue(
            repo.submitDriverApplication(
                driver2.id, "Suresh Yadav", "XXXX-XXXX-5678", "FGHIJ****K",
                "MH12AB9999", city.id, vehicleType.id, true,
                "Suresh Yadav", "9800000002", docs
            ).isFailure
        )

        val appSummary = repo.observeDriverApplicationsForUser(driver1.id).first().first()
        val appId = appSummary.application.id

        // IDOR check: driver2 cannot resubmit/overwrite driver1's application
        assertTrue(
            repo.submitDriverApplication(
                driver2.id, "Suresh Yadav", "XXXX-XXXX-5678", "FGHIJ****K",
                "MH12AB9999", city.id, vehicleType.id, true,
                "Suresh Yadav", "9800000002", docs, existingApplicationId = appId
            ).isFailure
        )

        // Admin status workflow: reject without remarks fails; invalid status fails
        assertTrue(repo.updateApplicationStatus(appId, "BOGUS_STATUS", "Admin", "ok").isFailure)
        assertTrue(repo.updateApplicationStatus(appId, ApplicationStatus.REJECTED, "Admin", "").isFailure)
        assertTrue(repo.updateApplicationStatus(appId, ApplicationStatus.RESUBMISSION_REQUIRED, "Admin", "no").isFailure)

        // Valid transition creates history + notification + audit log
        assertTrue(
            repo.updateApplicationStatus(appId, ApplicationStatus.RESUBMISSION_REQUIRED, "Operations Lead", "RC image is blurry, please re-upload.").isSuccess
        )
        assertTrue(
            repo.updateApplicationStatus(appId, ApplicationStatus.APPROVED, "Operations Lead", "All KYC documents verified.").isSuccess
        )
        val updated = repo.observeDriverApplicationsForUser(driver1.id).first().first()
        assertEquals(ApplicationStatus.APPROVED, updated.application.status)
        assertTrue(updated.history.size >= 3)
        val notes = repo.observeNotifications(driver1.id).first()
        assertTrue(notes.size >= 3)
    }

    // --- 6. Admin Master Data Duplicate & Validation Tests ---

    @Test
    fun `master data rejects duplicate names invalid rates and supports edit`() = runBlocking {
        // Duplicate city rejected (case-insensitive)
        assertTrue(repo.saveCity(CityEntity(name = "lucknow", state = "Uttar Pradesh", distanceFromHubKm = 520), "Admin").isFailure)
        // Zero hub distance rejected
        assertTrue(repo.saveCity(CityEntity(name = "Jaipur", state = "Rajasthan", distanceFromHubKm = 0), "Admin").isFailure)
        // Valid new city succeeds
        assertTrue(repo.saveCity(CityEntity(name = "Jaipur", state = "Rajasthan", distanceFromHubKm = 280), "Admin").isSuccess)

        // Duplicate vehicle rejected
        val existingVehicle = repo.allVehicleTypes.first().first()
        assertTrue(repo.saveVehicleType(existingVehicle.copy(id = 0L, name = existingVehicle.name.lowercase()), "Admin").isFailure)
        // Negative extra charges rejected
        assertTrue(
            repo.saveVehicleType(
                VehicleTypeEntity(
                    name = "Test Truck 24ft", bodyLength = "24ft", weightCapacityTons = 10.0,
                    dimensions = "24x7x7", description = "Test", imageKey = "container",
                    minimumFare = 4000.0, perKmRate = 30.0, additionalCharges = -10.0
                ), "Admin"
            ).isFailure
        )

        // Duplicate goods rejected
        val existingGoods = repo.allGoodsTypes.first().first()
        assertTrue(repo.saveGoodsType(existingGoods.copy(id = 0L, name = existingGoods.name.uppercase()), "Admin").isFailure)
        assertTrue(
            repo.saveGoodsType(
                GoodsTypeEntity(name = "Solar Panels", description = "Fragile glass panels", handlingInstructions = "Keep upright"),
                "Admin"
            ).isSuccess
        )

        val logs = repo.auditLogs.first()
        assertNotNull(logs.firstOrNull { it.action == "CREATE_CITY" && it.entityRef == "Jaipur" })
    }

    // --- 7. GST / Business Emails, Multi-Stop & Budget Range Tests ---

    @Test
    fun `customer signup validates and saves GST number official mail and accounts mail`() = runBlocking {
        // Real checksum + state + PAN entity type checks
        val delhiCo = SecurityUtils.verifyGstNumber("07AABCT1234F1ZS")
        assertTrue(delhiCo.isValid)
        assertEquals("Delhi", delhiCo.stateName)
        assertEquals("Company", delhiCo.entityType)

        assertTrue(SecurityUtils.isValidGstNumber("07-aabct-1234f1zs"))
        assertEquals("07AABCT1234F1ZS", SecurityUtils.normalizeGst("07-aabct-1234f1zs"))
        assertFalse(SecurityUtils.isValidGstNumber("INVALIDGST"))
        assertFalse(SecurityUtils.isValidGstNumber("07ABCDE1234F1Z5")) // invalid PAN entity + bad checksum
        assertFalse(SecurityUtils.isValidGstNumber("96AABCT1234F1ZS")) // invalid state code
        assertFalse(SecurityUtils.isValidGstNumber("07AABCT1234F1Z0")) // wrong checksum char
        assertTrue(SecurityUtils.isValidGstNumber("27AAACR5055K1Z7"))
        assertTrue(SecurityUtils.isValidGstNumber("29AAACG0569P1Z3"))

        // Blank GST rejected for Customer
        assertTrue(
            repo.registerUser(
                fullName = "GST Blank", mobileNumber = "9111111100", email = "g0@co.in",
                password = "Valid@2026", role = UserRole.CUSTOMER,
                companyName = "Apex Freight Pvt Ltd", gstNumber = "",
                officialEmail = "ops@co.in", accountsEmail = "billing@co.in"
            ).isFailure
        )
        // Invalid GST rejected
        assertTrue(
            repo.registerUser(
                fullName = "GST Fail", mobileNumber = "9111111101", email = "g1@co.in",
                password = "Valid@2026", role = UserRole.CUSTOMER,
                companyName = "Apex Freight Pvt Ltd", gstNumber = "BADGST",
                officialEmail = "ops@co.in", accountsEmail = "billing@co.in"
            ).isFailure
        )
        // Invalid official mail rejected
        assertTrue(
            repo.registerUser(
                fullName = "Official Fail", mobileNumber = "9111111102", email = "g2@co.in",
                password = "Valid@2026", role = UserRole.CUSTOMER,
                companyName = "Apex Freight Pvt Ltd", gstNumber = "07AABCT1234F1ZS",
                officialEmail = "bad-email", accountsEmail = "billing@co.in"
            ).isFailure
        )
        // Invalid accounts mail rejected
        assertTrue(
            repo.registerUser(
                fullName = "Accounts Fail", mobileNumber = "9111111103", email = "g3@co.in",
                password = "Valid@2026", role = UserRole.CUSTOMER,
                companyName = "Apex Freight Pvt Ltd", gstNumber = "07AABCT1234F1ZS",
                officialEmail = "ops@co.in", accountsEmail = "not-an-email"
            ).isFailure
        )

        // Valid signup persists all three normalized fields
        val created = repo.registerUser(
            fullName = "Vendor Lead", mobileNumber = "9111111104", email = "vendor@co.in",
            password = "Valid@2026", role = UserRole.CUSTOMER,
            companyName = "Vendor Logistics Pvt Ltd",
            gstNumber = "07 aabct1234f1zs",
            officialEmail = "Official@Co.in",
            accountsEmail = "Accounts@Co.in"
        ).getOrThrow()

        assertEquals("07AABCT1234F1ZS", created.gstNumber)
        assertEquals("official@co.in", created.officialEmail)
        assertEquals("accounts@co.in", created.accountsEmail)

        // Profile update validates & saves GST/emails
        assertTrue(repo.updateProfile(created.id, "Vendor Lead", "Vendor Co", "vendor@co.in", "SHORT", null, null).isFailure)
        assertTrue(
            repo.updateProfile(
                created.id, "Vendor Lead", "Vendor Co", "vendor@co.in",
                gstNumber = "27AAACT5678M1ZO",
                officialEmail = "desk@vendor.in",
                accountsEmail = "billing@vendor.in"
            ).isSuccess
        )
        val reloaded = db.dao().getUserById(created.id)!!
        assertEquals("27AAACT5678M1ZO", reloaded.gstNumber)
        assertEquals("desk@vendor.in", reloaded.officialEmail)
        assertEquals("billing@vendor.in", reloaded.accountsEmail)
    }

    @Test
    fun `full truck multi-stop booking persists stops and calculates estimated budget range`() = runBlocking {
        val customer = db.dao().getUserByMobile("9876543210")!!
        val vehicle = repo.activeVehicleTypes.first().first()
        val allowed = repo.allGoodsTypes.first().first { !it.isRestricted }

        val loadingStops = listOf("Sector 62 Warehouse, Noida", "Okhla Phase 2, Delhi")
        val unloadingStops = listOf("Kanpur Industrial Area")

        val cal = java.util.Calendar.getInstance()
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        cal.add(java.util.Calendar.DAY_OF_YEAR, 3)
        val pickupDate = sdf.format(cal.time)
        cal.add(java.util.Calendar.DAY_OF_YEAR, 2)
        val deliveryDate = sdf.format(cal.time)

        val baseRef = repo.createTripBooking(
            customer.id, "Noida", "Sector 6", "Lucknow", "UP",
            vehicle, allowed, "Full Truck", 500, 1000.0,
            pickupDate = pickupDate,
            pickupTime = "09:30",
            pickupContactName = "Rajesh Kumar",
            pickupContactMobile = "9876543211",
            deliveryDate = deliveryDate,
            deliveryTime = "18:00",
            deliveryContactName = "Anil Gupta",
            deliveryContactMobile = "9876543212"
        ).getOrThrow()
        val multiStopRef = repo.createTripBooking(
            customer.id, "Noida", "Sector 6", "Lucknow", "UP",
            vehicle, allowed, "Full Truck", 500, 1000.0,
            extraLoadingStops = loadingStops,
            extraUnloadingStops = unloadingStops,
            pickupDate = pickupDate,
            pickupTime = "09:30",
            pickupContactName = "Rajesh Kumar",
            pickupContactMobile = "9876543211",
            deliveryDate = deliveryDate,
            deliveryTime = "18:00",
            deliveryContactName = "Anil Gupta",
            deliveryContactMobile = "9876543212"
        ).getOrThrow()

        val trips = repo.observeTrips(customer.id).first()
        val baseTrip = trips.first { it.bookingRef == baseRef }
        val multiTrip = trips.first { it.bookingRef == multiStopRef }

        // Full Truck leads never auto-calculate freight rates; stops persist on both trip and FTL lead
        assertEquals(0.0, baseTrip.estimatedFare, 0.001)
        assertEquals(0.0, multiTrip.estimatedFare, 0.001)
        assertEquals("Rate Pending", baseTrip.status)
        assertEquals("Rate Pending", multiTrip.status)
        assertTrue(multiTrip.extraLoadingStops.contains("Sector 62 Warehouse, Noida"))
        assertTrue(multiTrip.extraLoadingStops.contains("Okhla Phase 2, Delhi"))
        assertTrue(multiTrip.extraUnloadingStops.contains("Kanpur Industrial Area"))

        val multiLead = db.dao().getFtlLeadByBookingRef(multiStopRef)!!
        assertTrue(multiLead.extraLoadingStops.contains("Sector 62 Warehouse, Noida"))
        assertTrue(multiLead.extraUnloadingStops.contains("Kanpur Industrial Area"))

        // Verify range helper guarantees min < max (still used by Part Load)
        val (minR, maxR) = repo.calculateFareRange(37600.0)
        assertTrue(minR < 37600.0 && 37600.0 < maxR)

        // Part load ignores extra stops
        val partLoadRef = repo.createTripBooking(
            customer.id, "Noida", "Sector 6", "Lucknow", "UP",
            vehicle, allowed, "Part Load", 500, 1000.0,
            extraLoadingStops = loadingStops,
            extraUnloadingStops = unloadingStops
        ).getOrThrow()
        val partTrip = repo.observeTrips(customer.id).first().first { it.bookingRef == partLoadRef }
        assertTrue(partTrip.extraLoadingStops.isEmpty())
        assertTrue(partTrip.extraUnloadingStops.isEmpty())
        assertTrue(partTrip.estimatedFare > 0.0)
    }
}
