package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AddressEntity
import com.example.data.model.ApplicationStatus
import com.example.data.model.ApplicationStatusHistoryEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.CityEntity
import com.example.data.model.DocumentType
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
import com.example.data.model.UserRole
import com.example.data.model.VehicleEntity
import com.example.data.model.VehicleTypeEntity
import com.example.data.security.SecurityUtils

@Database(
    entities = [
        UserEntity::class,
        CityEntity::class,
        VehicleTypeEntity::class,
        GoodsTypeEntity::class,
        OwnerDetailsEntity::class,
        VehicleEntity::class,
        DriverDetailsEntity::class,
        DriverApplicationEntity::class,
        IdentityDocumentEntity::class,
        ApplicationStatusHistoryEntity::class,
        NotificationEntity::class,
        AuditLogEntity::class,
        TripEntity::class,
        AddressEntity::class,
        FtlSettingsEntity::class,
        FtlLeadEntity::class,
        FtlRateEntryEntity::class,
        FtlRateHistoryEntity::class,
        FtlAssignmentHistoryEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class TimeboundDatabase : RoomDatabase() {
    abstract fun dao(): TimeboundDao

    companion object {
        @Volatile
        private var INSTANCE: TimeboundDatabase? = null

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ftl_settings` (
                        `id` INTEGER NOT NULL,
                        `approvalRequired` INTEGER NOT NULL,
                        `negotiationEnabled` INTEGER NOT NULL,
                        `updatedByName` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ftl_leads` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookingRef` TEXT NOT NULL,
                        `idempotencyKey` TEXT NOT NULL,
                        `vendorUserId` INTEGER NOT NULL,
                        `vendorName` TEXT NOT NULL,
                        `vendorCompany` TEXT NOT NULL,
                        `originCity` TEXT NOT NULL,
                        `originAddress` TEXT NOT NULL,
                        `destCity` TEXT NOT NULL,
                        `destState` TEXT NOT NULL,
                        `destAddress` TEXT NOT NULL,
                        `extraLoadingStops` TEXT NOT NULL,
                        `extraUnloadingStops` TEXT NOT NULL,
                        `vehicleTypeName` TEXT NOT NULL,
                        `goodsName` TEXT NOT NULL,
                        `materialDescription` TEXT NOT NULL,
                        `weightTons` REAL NOT NULL,
                        `preferredLoadingDate` TEXT NOT NULL,
                        `distanceKm` INTEGER NOT NULL,
                        `leadStatus` TEXT NOT NULL,
                        `rateStatus` TEXT NOT NULL,
                        `activeRevisionNumber` INTEGER NOT NULL,
                        `sharedRevisionNumber` INTEGER,
                        `sharedFreightRate` REAL,
                        `sharedAdditionalCharges` REAL,
                        `sharedTotalAmount` REAL,
                        `sharedVehicleType` TEXT,
                        `sharedOrigin` TEXT,
                        `sharedDestination` TEXT,
                        `sharedValidUntil` TEXT,
                        `sharedRemarks` TEXT,
                        `sharedByName` TEXT,
                        `sharedAt` INTEGER,
                        `vendorResponseStatus` TEXT NOT NULL,
                        `vendorResponseNote` TEXT NOT NULL,
                        `vendorRespondedAt` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_ftl_leads_bookingRef` ON `ftl_leads` (`bookingRef`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_ftl_leads_idempotencyKey` ON `ftl_leads` (`idempotencyKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ftl_leads_vendorUserId` ON `ftl_leads` (`vendorUserId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ftl_leads_leadStatus` ON `ftl_leads` (`leadStatus`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ftl_leads_rateStatus` ON `ftl_leads` (`rateStatus`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ftl_rate_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `leadId` INTEGER NOT NULL,
                        `revisionNumber` INTEGER NOT NULL,
                        `currentRevision` INTEGER NOT NULL,
                        `proposedFreightRate` REAL NOT NULL,
                        `additionalCharges` REAL NOT NULL,
                        `totalAmount` REAL NOT NULL,
                        `vehicleType` TEXT NOT NULL,
                        `origin` TEXT NOT NULL,
                        `destination` TEXT NOT NULL,
                        `validUntil` TEXT NOT NULL,
                        `quotationRemarks` TEXT NOT NULL,
                        `internalNotes` TEXT NOT NULL,
                        `rateStatus` TEXT NOT NULL,
                        `enteredByName` TEXT NOT NULL,
                        `enteredAt` INTEGER NOT NULL,
                        `approvedByName` TEXT,
                        `approvedAt` INTEGER,
                        `approvalRemarks` TEXT,
                        `sharedByName` TEXT,
                        `sharedAt` INTEGER,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`leadId`) REFERENCES `ftl_leads`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ftl_rate_entries_leadId` ON `ftl_rate_entries` (`leadId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_ftl_rate_entries_leadId_revisionNumber` ON `ftl_rate_entries` (`leadId`, `revisionNumber`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ftl_rate_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `leadId` INTEGER NOT NULL,
                        `action` TEXT NOT NULL,
                        `revisionNumber` INTEGER NOT NULL,
                        `previousStatus` TEXT NOT NULL,
                        `newStatus` TEXT NOT NULL,
                        `amountSnapshot` REAL,
                        `actorName` TEXT NOT NULL,
                        `actorRole` TEXT NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`leadId`) REFERENCES `ftl_leads`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ftl_rate_history_leadId` ON `ftl_rate_history` (`leadId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ftl_rate_history_createdAt` ON `ftl_rate_history` (`createdAt`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Users: employee ID & active status
                db.execSQL("ALTER TABLE `users` ADD COLUMN `employeeId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `isActive` INTEGER NOT NULL DEFAULT 1")

                // FTL Leads: complete Module 1 pickup/delivery schedule, contacts, load, additional & seller fields
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `pickupDate` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `pickupTime` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `pickupDateTimeIso` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `pickupDateTimeEpochMs` INTEGER")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `pickupContactName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `pickupContactMobile` TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `deliveryDate` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `deliveryTime` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `deliveryDateTimeIso` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `deliveryDateTimeEpochMs` INTEGER")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `deliveryContactName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `deliveryContactMobile` TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `numberOfVehicles` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `quantityDescription` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `loadingInstructions` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `unloadingInstructions` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `specialRequirements` TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `createdByName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `gstNumber` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `supportingDocName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `supportingDocUri` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `additionalRemarks` TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `assignedSellerUserId` INTEGER")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `assignedSellerName` TEXT")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `assignedSellerEmployeeId` TEXT")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `assignedByUserId` INTEGER")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `assignedByName` TEXT")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `assignedAt` INTEGER")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `assignmentReason` TEXT")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `sellerResponseStatus` TEXT NOT NULL DEFAULT 'UNASSIGNED'")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `sellerRespondedAt` INTEGER")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `sellerResponseNote` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `sellerProgressNote` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ftl_leads` ADD COLUMN `sellerLastActionAt` INTEGER")

                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ftl_leads_assignedSellerUserId` ON `ftl_leads` (`assignedSellerUserId`)")

                // Append-only FTL Seller Assignment History
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ftl_assignment_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `leadId` INTEGER NOT NULL,
                        `previousSellerUserId` INTEGER,
                        `previousSellerName` TEXT,
                        `previousSellerEmployeeId` TEXT,
                        `newSellerUserId` INTEGER,
                        `newSellerName` TEXT,
                        `newSellerEmployeeId` TEXT,
                        `actorUserId` INTEGER NOT NULL,
                        `actorName` TEXT NOT NULL,
                        `actorRole` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `isReassignment` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`leadId`) REFERENCES `ftl_leads`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ftl_assignment_history_leadId` ON `ftl_assignment_history` (`leadId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ftl_assignment_history_createdAt` ON `ftl_assignment_history` (`createdAt`)")
            }
        }

        fun getInstance(context: Context): TimeboundDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    TimeboundDatabase::class.java,
                    "timebound_logistics.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                INSTANCE = instance
                instance
            }
        }

        suspend fun seedIfEmpty(db: TimeboundDatabase) {
            val dao = db.dao()
            if (dao.getFtlSettings() == null) {
                dao.upsertFtlSettings(
                    FtlSettingsEntity(
                        id = 1,
                        approvalRequired = true,
                        negotiationEnabled = true,
                        updatedByName = "System"
                    )
                )
            }
            // Ensure local Supply Team role account exists on upgraded v2 DBs too
            if (dao.getUserByEmail("supply@timebound.in") == null && dao.countCities() > 0) {
                val supplySalt = SecurityUtils.generateSalt()
                dao.insertUser(
                    UserEntity(
                        fullName = "Supply Team Desk",
                        mobileNumber = "9999000022",
                        email = "supply@timebound.in",
                        passwordHash = SecurityUtils.hashPassword("Supply@123", supplySalt),
                        passwordSalt = supplySalt,
                        role = UserRole.SUPPLY_TEAM,
                        employeeId = "EMP-SP-201",
                        isActive = true,
                        isMobileVerified = true,
                        isEmailVerified = true,
                        kycCompleted = true
                    )
                )
            }
            // Ensure active authorized Seller accounts exist on upgraded DBs too
            if (dao.countCities() > 0) {
                if (dao.getUserByEmail("seller1@timebound.in") == null) {
                    val s1Salt = SecurityUtils.generateSalt()
                    dao.insertUser(
                        UserEntity(
                            fullName = "Rohit Sharma",
                            mobileNumber = "9999000033",
                            email = "seller1@timebound.in",
                            passwordHash = SecurityUtils.hashPassword("Seller@123", s1Salt),
                            passwordSalt = s1Salt,
                            role = UserRole.SELLER,
                            employeeId = "EMP-SL-101",
                            isActive = true,
                            isMobileVerified = true,
                            isEmailVerified = true,
                            kycCompleted = true
                        )
                    )
                }
                if (dao.getUserByEmail("seller2@timebound.in") == null) {
                    val s2Salt = SecurityUtils.generateSalt()
                    dao.insertUser(
                        UserEntity(
                            fullName = "Neha Verma",
                            mobileNumber = "9999000044",
                            email = "seller2@timebound.in",
                            passwordHash = SecurityUtils.hashPassword("Seller@123", s2Salt),
                            passwordSalt = s2Salt,
                            role = UserRole.SELLER,
                            employeeId = "EMP-SL-102",
                            isActive = true,
                            isMobileVerified = true,
                            isEmailVerified = true,
                            kycCompleted = true
                        )
                    )
                }
                // Deactivate discontinued Bolero vehicle type on existing installed databases
                db.openHelper.writableDatabase.execSQL(
                    "UPDATE vehicle_types SET isActive = 0 WHERE LOWER(name) LIKE '%bolero%'"
                )
            }
            if (dao.countCities() > 0) return

            // Seed Operating Cities matching uploaded layout tabs & North/Pan-India lanes
            val lucknowId = dao.insertCity(CityEntity(name = "Lucknow", state = "Uttar Pradesh", distanceFromHubKm = 520))
            val kolkataId = dao.insertCity(CityEntity(name = "Kolkata", state = "West Bengal", distanceFromHubKm = 1480))
            val mumbaiId = dao.insertCity(CityEntity(name = "Mumbai", state = "Maharashtra", distanceFromHubKm = 1410))
            dao.insertCity(CityEntity(name = "Chennai", state = "Tamil Nadu", distanceFromHubKm = 2170))
            val noidaId = dao.insertCity(CityEntity(name = "Gautam Buddha Nagar", state = "Uttar Pradesh", distanceFromHubKm = 55))
            dao.insertCity(CityEntity(name = "Delhi", state = "Delhi NCR", distanceFromHubKm = 40))
            dao.insertCity(CityEntity(name = "Bengaluru", state = "Karnataka", distanceFromHubKm = 2140))
            dao.insertCity(CityEntity(name = "Pune", state = "Maharashtra", distanceFromHubKm = 1440))

            // Seed Vehicle Types dynamically matching uploaded route cards
            val aceId = dao.insertVehicleType(
                VehicleTypeEntity(
                    name = "Tata Ace • 7ft",
                    bodyLength = "7ft",
                    weightCapacityTons = 1.0,
                    dimensions = "7ft x 4.8ft x 4.8ft",
                    description = "Compact mini truck ideal for city & regional FMCG loads.",
                    imageKey = "ace",
                    minimumFare = 1800.0,
                    perKmRate = 16.0,
                    additionalCharges = 480.0
                )
            )
            val containerId = dao.insertVehicleType(
                VehicleTypeEntity(
                    name = "Container • 32ft",
                    bodyLength = "32ft",
                    weightCapacityTons = 18.0,
                    dimensions = "32ft x 8ft x 8.5ft",
                    description = "Weatherproof closed container for electronics & retail freight.",
                    imageKey = "container",
                    minimumFare = 9500.0,
                    perKmRate = 52.0,
                    additionalCharges = 1060.0
                )
            )
            dao.insertVehicleType(
                VehicleTypeEntity(
                    name = "Half Daala • 32ft",
                    bodyLength = "32ft",
                    weightCapacityTons = 9.0,
                    dimensions = "32ft x 8ft x 4ft",
                    description = "High-strength open half-body truck for steel & industrial cargo.",
                    imageKey = "heavy",
                    minimumFare = 10500.0,
                    perKmRate = 58.0,
                    additionalCharges = 840.0
                )
            )
            dao.insertVehicleType(
                VehicleTypeEntity(
                    name = "Low Bed • 40ft",
                    bodyLength = "40ft",
                    weightCapacityTons = 60.0,
                    dimensions = "40ft x 9.5ft",
                    description = "Heavy multi-axle trailer for machinery and oversized loads.",
                    imageKey = "heavy",
                    minimumFare = 12800.0,
                    perKmRate = 67.0,
                    additionalCharges = 1160.0
                )
            )
            dao.insertVehicleType(
                VehicleTypeEntity(
                    name = "14 Feet Truck",
                    bodyLength = "14ft",
                    weightCapacityTons = 4.0,
                    dimensions = "14ft x 6ft x 6ft",
                    description = "Mid-size commercial truck for warehouse replenishment.",
                    imageKey = "container",
                    minimumFare = 4200.0,
                    perKmRate = 28.0,
                    additionalCharges = 650.0
                )
            )

            // Seed Goods Categories (including restricted items per spec)
            dao.insertGoodsType(
                GoodsTypeEntity(
                    name = "FMCG & Packaged Food",
                    description = "Boxed groceries, beverages, and sealed retail supplies.",
                    handlingInstructions = "Keep dry and stack max 4 cartons high.",
                    isRestricted = false
                )
            )
            dao.insertGoodsType(
                GoodsTypeEntity(
                    name = "Industrial Machinery",
                    description = "Motors, tools, generators, and fabrication equipment.",
                    handlingInstructions = "Strapping and wooden skids required.",
                    isRestricted = false
                )
            )
            dao.insertGoodsType(
                GoodsTypeEntity(
                    name = "Electronics & Appliances",
                    description = "TVs, servers, laptops, and boxed consumer electronics.",
                    handlingInstructions = "Closed container mandatory. Handle fragile.",
                    isRestricted = false
                )
            )
            dao.insertGoodsType(
                GoodsTypeEntity(
                    name = "Textiles & Garments",
                    description = "Bales of fabric, apparel boxes, and yarn rolls.",
                    handlingInstructions = "Use waterproof tarpaulin on open trucks.",
                    isRestricted = false
                )
            )
            dao.insertGoodsType(
                GoodsTypeEntity(
                    name = "Flammable Chemicals & Explosives",
                    description = "Fuel drums, fireworks, acid tanks, and combustible gases.",
                    handlingInstructions = "Prohibited under standard freight booking policy.",
                    isRestricted = true
                )
            )
            dao.insertGoodsType(
                GoodsTypeEntity(
                    name = "Live Animals & Livestock",
                    description = "Unpermitted transport of live animals or wildlife.",
                    handlingInstructions = "Not supported by TIME BOUND commercial fleet.",
                    isRestricted = true
                )
            )

            // Demo accounts and sample data exist in debug builds only
            if (com.example.BuildConfig.DEBUG) {
                // Seed Demo Users (Customer, Driver, Admin)
                val custSalt = SecurityUtils.generateSalt()
                val customerId = dao.insertUser(
                    UserEntity(
                        fullName = "Akarsh",
                        mobileNumber = "9876543210",
                        email = "akarsh@timebound.in",
                        passwordHash = SecurityUtils.hashPassword("Timebound@123", custSalt),
                        passwordSalt = custSalt,
                        role = UserRole.CUSTOMER,
                        isMobileVerified = true,
                        isEmailVerified = true,
                        companyName = "Adclan Media Service",
                        kycCompleted = false,
                        walletBalance = 4250.0
                    )
                )

                val drvSalt = SecurityUtils.generateSalt()
                val driverUserId = dao.insertUser(
                    UserEntity(
                        fullName = "Rajesh Kumar",
                        mobileNumber = "9811223344",
                        email = "rajesh.driver@timebound.in",
                        passwordHash = SecurityUtils.hashPassword("Driver@123", drvSalt),
                        passwordSalt = drvSalt,
                        role = UserRole.DRIVER,
                        isMobileVerified = true,
                        isEmailVerified = false
                    )
                )

                val adminSalt = SecurityUtils.generateSalt()
                dao.insertUser(
                    UserEntity(
                        fullName = "Operations Lead",
                        mobileNumber = "9999000011",
                        email = "admin@timebound.in",
                        passwordHash = SecurityUtils.hashPassword("Admin@123", adminSalt),
                        passwordSalt = adminSalt,
                        role = UserRole.SUPER_ADMIN,
                        isMobileVerified = true,
                        isEmailVerified = true,
                        kycCompleted = true
                    )
                )

                val supplySalt = SecurityUtils.generateSalt()
                dao.insertUser(
                    UserEntity(
                        fullName = "Supply Team Desk",
                        mobileNumber = "9999000022",
                        email = "supply@timebound.in",
                        passwordHash = SecurityUtils.hashPassword("Supply@123", supplySalt),
                        passwordSalt = supplySalt,
                        role = UserRole.SUPPLY_TEAM,
                        employeeId = "EMP-SP-201",
                        isActive = true,
                        isMobileVerified = true,
                        isEmailVerified = true,
                        kycCompleted = true
                    )
                )

                val seller1Salt = SecurityUtils.generateSalt()
                dao.insertUser(
                    UserEntity(
                        fullName = "Rohit Sharma",
                        mobileNumber = "9999000033",
                        email = "seller1@timebound.in",
                        passwordHash = SecurityUtils.hashPassword("Seller@123", seller1Salt),
                        passwordSalt = seller1Salt,
                        role = UserRole.SELLER,
                        employeeId = "EMP-SL-101",
                        isActive = true,
                        isMobileVerified = true,
                        isEmailVerified = true,
                        kycCompleted = true
                    )
                )

                val seller2Salt = SecurityUtils.generateSalt()
                dao.insertUser(
                    UserEntity(
                        fullName = "Neha Verma",
                        mobileNumber = "9999000044",
                        email = "seller2@timebound.in",
                        passwordHash = SecurityUtils.hashPassword("Seller@123", seller2Salt),
                        passwordSalt = seller2Salt,
                        role = UserRole.SELLER,
                        employeeId = "EMP-SL-102",
                        isActive = true,
                        isMobileVerified = true,
                        isEmailVerified = true,
                        kycCompleted = true
                    )
                )

                // Seed customer addresses matching uploaded layout
                dao.insertAddress(
                    AddressEntity(
                        userId = customerId,
                        label = "Adclan Media Service",
                        fullAddress = "C-50, Noida Authority, C Block, Sector 6, Noida",
                        cityName = "Gautam Buddha Nagar",
                        stateName = "Uttar Pradesh",
                        addressType = "Loading"
                    )
                )
                dao.insertAddress(
                    AddressEntity(
                        userId = customerId,
                        label = "Transport Nagar Hub",
                        fullAddress = "Plot 18, Phase II, Transport Nagar, Lucknow",
                        cityName = "Lucknow",
                        stateName = "Uttar Pradesh",
                        addressType = "Unloading"
                    )
                )

                // Seed one sample Part Load trip (zero dummy FTL leads or hardcoded FTL rates)
                dao.insertTrip(
                    TripEntity(
                        bookingRef = "TB-PTL-894210",
                        userId = customerId,
                        originCity = "Gautam Buddha Nagar",
                        originAddress = "C-50, Sector 6, Noida",
                        destCity = "Lucknow",
                        destState = "Uttar Pradesh",
                        vehicleTypeName = "Container • 32ft",
                        truckImageKey = "container",
                        goodsName = "Electronics & Appliances",
                        loadType = "Part Load",
                        distanceKm = 520,
                        estimatedFare = 15800.0,
                        estimatedFareMin = 15000.0,
                        estimatedFareMax = 17700.0,
                        status = "In Transit"
                    )
                )

                // Seed one Pending Driver Application so Admin Console shows a real reviewable record immediately
                val ownerId = dao.insertOwnerDetails(
                    OwnerDetailsEntity(
                        userId = driverUserId,
                        fullName = "Rajesh Kumar",
                        maskedAadhaar = "XXXX-XXXX-9012",
                        maskedPan = "BKZPK****M"
                    )
                )
                val vehicleId = dao.insertVehicle(
                    VehicleEntity(
                        ownerId = ownerId,
                        registrationNumber = "UP16KT4821",
                        cityId = noidaId,
                        vehicleTypeId = containerId
                    )
                )
                val driverDetailId = dao.insertDriverDetails(
                    DriverDetailsEntity(
                        ownerId = ownerId,
                        fullName = "Rajesh Kumar",
                        mobileNumber = "9811223344",
                        isSelfDriving = true
                    )
                )
                val appId = dao.insertApplication(
                    DriverApplicationEntity(
                        referenceId = "TB-DRV-401982",
                        userId = driverUserId,
                        ownerId = ownerId,
                        vehicleId = vehicleId,
                        driverId = driverDetailId,
                        cityId = noidaId,
                        vehicleTypeId = containerId,
                        status = ApplicationStatus.UNDER_REVIEW,
                        remarks = "Initial documents received; verifying RC and Driving Licence."
                    )
                )
                dao.insertDocuments(
                    listOf(
                        DocumentType.AADHAAR_FRONT,
                        DocumentType.AADHAAR_BACK,
                        DocumentType.PAN_FRONT,
                        DocumentType.PAN_BACK,
                        DocumentType.OWNER_SELFIE,
                        DocumentType.RC_FRONT,
                        DocumentType.RC_BACK,
                        DocumentType.DL_FRONT,
                        DocumentType.DL_BACK
                    ).map { type ->
                        IdentityDocumentEntity(
                            applicationId = appId,
                            docType = type,
                            localFilePath = "sample://$type",
                            fileName = "${type.lowercase()}_sample.jpg",
                            fileSizeBytes = 248_000L
                        )
                    }
                )
                dao.insertStatusHistory(
                    ApplicationStatusHistoryEntity(
                        applicationId = appId,
                        previousStatus = "NEW",
                        newStatus = ApplicationStatus.PENDING,
                        adminName = "System",
                        remarks = "Application submitted via mobile app."
                    )
                )
                dao.insertStatusHistory(
                    ApplicationStatusHistoryEntity(
                        applicationId = appId,
                        previousStatus = ApplicationStatus.PENDING,
                        newStatus = ApplicationStatus.UNDER_REVIEW,
                        adminName = "Operations Lead",
                        remarks = "Assigned to verification desk."
                    )
                )
                dao.insertNotification(
                    NotificationEntity(
                        userId = driverUserId,
                        title = "Application Under Review",
                        message = "Our team is currently reviewing your documents for TB-DRV-401982."
                    )
                )
            }

            dao.insertAuditLog(
                AuditLogEntity(
                    actorName = "System",
                    action = "SEED_MASTER_DATA",
                    entityType = "PLATFORM",
                    entityRef = "INIT",
                    details = "Initialized ${8} cities, ${6} vehicle types, and ${6} goods categories."
                )
            )
        }
    }
}
