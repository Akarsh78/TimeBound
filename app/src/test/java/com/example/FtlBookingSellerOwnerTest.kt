package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.TimeboundDatabase
import com.example.data.model.FtlLeadStatus
import com.example.data.model.FtlOwnerMetrics
import com.example.data.model.FtlScheduleUtils
import com.example.data.model.RateStatus
import com.example.data.model.SellerPerformanceRow
import com.example.data.model.SellerResponseStatus
import com.example.data.model.UserRole
import com.example.data.model.toVendorView
import com.example.data.repository.DevelopmentOtpProvider
import com.example.data.repository.SessionManager
import com.example.data.repository.TimeboundRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FtlBookingSellerOwnerTest {

    private lateinit var context: Context
    private lateinit var db: TimeboundDatabase
    private lateinit var repo: TimeboundRepository

    private fun dateAhead(days: Int, tz: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")): String {
        val cal = Calendar.getInstance(tz).apply { add(Calendar.DAY_OF_YEAR, days) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }.format(cal.time)
    }

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TimeboundDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        TimeboundDatabase.seedIfEmpty(db)
        repo = TimeboundRepository(
            dao = db.dao(),
            sessionManager = SessionManager(context),
            otpProvider = DevelopmentOtpProvider(allowDevOtp = true)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `FtlScheduleUtils enforces mandatory dates, times, future pickup, and delivery after pickup`() {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val now = FtlScheduleUtils.parseLocalDateTimeEpochMs("2027-01-10", "10:00", ist)!!

        // Missing fields
        assertTrue(FtlScheduleUtils.validatePickupAndDelivery("", "11:00", "2027-01-12", "15:00", now, ist).isFailure)
        assertTrue(FtlScheduleUtils.validatePickupAndDelivery("2027-01-11", "", "2027-01-12", "15:00", now, ist).isFailure)
        assertTrue(FtlScheduleUtils.validatePickupAndDelivery("2027-01-11", "11:00", "", "15:00", now, ist).isFailure)
        assertTrue(FtlScheduleUtils.validatePickupAndDelivery("2027-01-11", "11:00", "2027-01-12", "", now, ist).isFailure)

        // Past pickup
        assertTrue(FtlScheduleUtils.validatePickupAndDelivery("2027-01-09", "09:00", "2027-01-12", "15:00", now, ist).isFailure)

        // Delivery equal to or before pickup
        assertTrue(FtlScheduleUtils.validatePickupAndDelivery("2027-01-11", "11:00", "2027-01-11", "11:00", now, ist).isFailure)
        assertTrue(FtlScheduleUtils.validatePickupAndDelivery("2027-01-11", "11:00", "2027-01-11", "10:59", now, ist).isFailure)

        // Valid schedule formats timezone-aware ISO-8601
        val ok = FtlScheduleUtils.validatePickupAndDelivery("2027-01-11", "09:30", "2027-01-13", "18:45", now, ist).getOrThrow()
        assertEquals("2027-01-11T09:30:00+05:30", ok.pickupDateTimeIso)
        assertEquals("2027-01-13T18:45:00+05:30", ok.deliveryDateTimeIso)
        assertEquals("Asia/Kolkata", ok.timeZoneId)
    }

    @Test
    fun `seed creates two active sellers with employee IDs`() = runBlocking {
        val sellers = repo.activeSellers.first()
        assertEquals(2, sellers.size)
        assertTrue(sellers.all { it.role == UserRole.SELLER && it.isActive && !it.employeeId.isNullOrBlank() })
    }

    @Test
    fun `createFtlLead validates mandatory contacts, GSTIN, and keeps schedule separate from createdAt`() = runBlocking {
        val vendor = db.dao().getUserByMobile("9876543210")!!
        val pickup = dateAhead(3)
        val delivery = dateAhead(5)

        // Missing pickup contact name
        assertTrue(
            repo.ftlEngine.createFtlLead(
                bookingRef = "TB-VAL-01",
                idempotencyKey = "idem_val_001",
                vendorUserId = vendor.id,
                originCity = "Noida",
                originAddress = "Sector 62",
                destCity = "Pune",
                destState = "Maharashtra",
                destAddress = "Chakan",
                extraLoadingStops = emptyList(),
                extraUnloadingStops = emptyList(),
                vehicleTypeName = "Container 32ft",
                goodsName = "Auto Parts",
                distanceKm = 1450,
                pickupDate = pickup,
                pickupTime = "09:00",
                pickupContactName = "",
                pickupContactMobile = "9876543211",
                deliveryDate = delivery,
                deliveryTime = "18:00",
                deliveryContactName = "Anil",
                deliveryContactMobile = "9876543212"
            ).isFailure
        )

        // Invalid GSTIN
        assertTrue(
            repo.ftlEngine.createFtlLead(
                bookingRef = "TB-VAL-02",
                idempotencyKey = "idem_val_002",
                vendorUserId = vendor.id,
                originCity = "Noida",
                originAddress = "Sector 62",
                destCity = "Pune",
                destState = "Maharashtra",
                destAddress = "Chakan",
                extraLoadingStops = emptyList(),
                extraUnloadingStops = emptyList(),
                vehicleTypeName = "Container 32ft",
                goodsName = "Auto Parts",
                distanceKm = 1450,
                pickupDate = pickup,
                pickupTime = "09:00",
                pickupContactName = "Rajesh",
                pickupContactMobile = "9876543211",
                deliveryDate = delivery,
                deliveryTime = "18:00",
                deliveryContactName = "Anil",
                deliveryContactMobile = "9876543212",
                gstNumber = "INVALIDGST"
            ).isFailure
        )

        // Valid full booking
        val created = repo.ftlEngine.createFtlLead(
            bookingRef = "TB-FULL-01",
            idempotencyKey = "idem_full_001",
            vendorUserId = vendor.id,
            originCity = "Noida",
            originAddress = "Sector 62, Block A",
            destCity = "Pune",
            destState = "Maharashtra",
            destAddress = "Chakan Industrial Area",
            extraLoadingStops = emptyList(),
            extraUnloadingStops = emptyList(),
            vehicleTypeName = "Container 32ft",
            goodsName = "Auto Parts",
            materialDescription = "CNC machined brackets",
            weightTons = 16.0,
            distanceKm = 1450,
            pickupDate = pickup,
            pickupTime = "09:00",
            pickupContactName = "Rajesh Kumar",
            pickupContactMobile = "9876543211",
            deliveryDate = delivery,
            deliveryTime = "18:00",
            deliveryContactName = "Anil Gupta",
            deliveryContactMobile = "9876543212",
            numberOfVehicles = 3,
            quantityDescription = "60 wooden crates",
            loadingInstructions = "Forklift at Gate 2",
            unloadingInstructions = "Unloading bay open 8AM-8PM",
            specialRequirements = "GPS lock",
            gstNumber = "07AABCT1234F1ZS",
            supportingDocName = "invoice_001.pdf",
            additionalRemarks = "Urgent shipment"
        ).getOrThrow()

        assertEquals(FtlLeadStatus.NEW_LEAD, created.leadStatus)
        assertEquals(SellerResponseStatus.UNASSIGNED, created.sellerResponseStatus)
        assertEquals(3, created.numberOfVehicles)
        assertEquals("07AABCT1234F1ZS", created.gstNumber)
        assertEquals("invoice_001.pdf", created.supportingDocName)
        assertTrue(created.pickupDateTimeIso.startsWith(pickup))
        assertTrue(created.deliveryDateTimeIso.startsWith(delivery))
        assertTrue("Pickup schedule must be stored separately from createdAt", created.createdAt < System.currentTimeMillis() + 1000)
    }

    @Test
    fun `owner assignment, reassignment history, seller RBAC, coordination, and vendor view sanitization`() = runBlocking {
        val vendor = db.dao().getUserByMobile("9876543210")!!
        val owner = db.dao().getUserByEmail("admin@timebound.in")!!
        val sellers = repo.activeSellers.first()
        val seller1 = sellers[0]
        val seller2 = sellers[1]

        val lead = repo.ftlEngine.createFtlLead(
            bookingRef = "TB-SELL-01",
            idempotencyKey = "idem_sell_001",
            vendorUserId = vendor.id,
            originCity = "Noida",
            originAddress = "Sector 62",
            destCity = "Jaipur",
            destState = "Rajasthan",
            destAddress = "VKIA",
            extraLoadingStops = emptyList(),
            extraUnloadingStops = emptyList(),
            vehicleTypeName = "Container 32ft",
            goodsName = "Electronics",
            distanceKm = 280,
            pickupDate = dateAhead(2),
            pickupTime = "10:00",
            pickupContactName = "Rajesh",
            pickupContactMobile = "9876543211",
            deliveryDate = dateAhead(4),
            deliveryTime = "17:00",
            deliveryContactName = "Anil",
            deliveryContactMobile = "9876543212"
        ).getOrThrow()

        // Non-owner cannot assign a seller
        assertTrue(
            repo.ftlEngine.assignSeller(
                lead.id, seller1.id,
                owner.id, owner.fullName, UserRole.SELLER, "Attempt"
            ).exceptionOrNull() is SecurityException
        )

        // Owner assigns Seller 1
        repo.ftlEngine.assignSeller(
            lead.id, seller1.id,
            owner.id, owner.fullName, owner.role, "Initial owner allocation"
        ).getOrThrow()

        assertEquals(1, repo.ftlEngine.observeLeadsForSeller(seller1.id).first().size)
        assertEquals(0, repo.ftlEngine.observeLeadsForSeller(seller2.id).first().size)

        // Seller 2 cannot act on Seller 1's lead
        assertTrue(
            repo.ftlEngine.sellerRespondToLead(lead.id, seller2.id, seller2.fullName, accept = true, reason = "Hijack")
                .exceptionOrNull() is SecurityException
        )

        // Seller 1 rejecting without reason fails
        assertTrue(
            repo.ftlEngine.sellerRespondToLead(lead.id, seller1.id, seller1.fullName, accept = false, reason = "")
                .isFailure
        )

        // Seller 1 rejects with internal reason -> Vendor view hides internal rejection status/note!
        repo.ftlEngine.sellerRespondToLead(
            lead.id, seller1.id, seller1.fullName, accept = false, reason = "INTERNAL: seller on leave"
        ).getOrThrow()
        val afterReject = repo.ftlEngine.observeVendorLeads(vendor.id).first().first()
        assertEquals("Assigning Coordinator", afterReject.displayStatus)
        assertFalse(afterReject.displayStatus.contains("Reject", ignoreCase = true))

        // Owner reassigns to Seller 2 (reason required for reassignment)
        assertTrue(
            repo.ftlEngine.assignSeller(
                lead.id, seller2.id,
                owner.id, owner.fullName, owner.role, ""
            ).isFailure
        )
        repo.ftlEngine.assignSeller(
            lead.id, seller2.id,
            owner.id, owner.fullName, owner.role, "Reassigned due to leave"
        ).getOrThrow()

        // Immutable history preserves Seller 1 AND records Seller 2 reassignment + Seller 1 rejection
        val history = repo.ftlEngine.observeAssignmentHistoryForLead(lead.id).first()
        assertEquals(3, history.size)
        assertTrue(history.any { it.eventType == "ASSIGNED" && it.newSellerUserId == seller1.id })
        assertTrue(history.any { it.eventType == "SELLER_REJECTED" && it.actorUserId == seller1.id })
        assertTrue(history.any { it.eventType == "REASSIGNED" && it.isReassignment && it.previousSellerUserId == seller1.id && it.newSellerUserId == seller2.id })

        // Seller 2 accepts and coordinates with Supply Team
        repo.ftlEngine.sellerRespondToLead(lead.id, seller2.id, seller2.fullName, accept = true, reason = "On it").getOrThrow()
        repo.ftlEngine.sellerSendToSupplyTeam(lead.id, seller2.id, seller2.fullName, "Urgent rate needed").getOrThrow()

        // Seller 2 cannot confirm booking before Supply shares approved rate
        assertTrue(
            repo.ftlEngine.sellerUpdateProgress(lead.id, seller2.id, seller2.fullName, "Try confirm", confirmBooking = true)
                .isFailure
        )

        // Supply enters, Owner approves, Supply shares -> Seller confirms booking
        val rate = repo.ftlEngine.saveManualRate(
            lead.id, "Supply Lead", UserRole.SUPPLY_TEAM, 28000.0, 1500.0,
            "Container 32ft", "Noida", "Jaipur", dateAhead(10),
            "Public quote", "CONFIDENTIAL cost 24000"
        ).getOrThrow()
        repo.ftlEngine.submitRateForApproval(lead.id, rate.id, "Supply Lead", UserRole.SUPPLY_TEAM).getOrThrow()
        repo.ftlEngine.approveOrRejectRate(lead.id, rate.id, true, owner.fullName, owner.role, "Approved").getOrThrow()
        repo.ftlEngine.shareApprovedRate(lead.id, rate.id, "Supply Lead", UserRole.SUPPLY_TEAM).getOrThrow()

        repo.ftlEngine.sellerUpdateProgress(
            lead.id, seller2.id, seller2.fullName, "Vendor confirmed via call", confirmBooking = true
        ).getOrThrow()

        val updatedLead = db.dao().getFtlLeadById(lead.id)!!
        assertEquals(FtlLeadStatus.ORDER_CONFIRMED, updatedLead.leadStatus)
        val vendorView = updatedLead.toVendorView()
        assertEquals(seller2.fullName, vendorView.assignedSellerName)
        assertTrue(vendorView.rateVisible)
        assertEquals(29500.0, vendorView.sharedTotalAmount!!, 0.01)

        // Verify Owner Metrics & Seller Performance rollup
        val allLeads = listOf(updatedLead)
        val metrics = FtlOwnerMetrics.fromLeads(allLeads)
        assertEquals(1, metrics.totalBookings)
        assertEquals(1, metrics.newBookingsToday)
        assertEquals(0, metrics.unassignedLeads)
        assertEquals(1, metrics.assignedLeads)
        assertEquals(1, metrics.acceptedBySellers)
        assertEquals(1, metrics.confirmedBookings)

        val perf = SellerPerformanceRow.compute(sellers, allLeads, history)
        val row1 = perf.first { it.sellerUserId == seller1.id }
        val row2 = perf.first { it.sellerUserId == seller2.id }
        assertEquals(1, row1.rejectedLeads)
        assertEquals(1, row2.assignedLeads)
        assertEquals(1, row2.acceptedLeads)
        assertEquals(1, row2.confirmedBookings)
        assertTrue(row2.employeeId.isNotBlank())
    }
}
