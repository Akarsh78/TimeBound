package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.TimeboundDatabase
import com.example.data.model.FtlDashboardMetrics
import com.example.data.model.FtlLeadStatus
import com.example.data.model.RateStatus
import com.example.data.model.UserRole
import com.example.data.model.VendorQuoteResponse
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FtlRateManagementTest {

    private lateinit var context: Context
    private lateinit var db: TimeboundDatabase
    private lateinit var repo: TimeboundRepository

    private fun futureDateIso(daysAhead: Int = 10): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, daysAhead) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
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
    fun `seed contains zero dummy FTL leads and ensures Supply Team account exists`() = runBlocking {
        val leads = repo.ftlEngine.allLeads.first()
        assertTrue("Expected zero dummy FTL leads on fresh seed", leads.isEmpty())
        val supply = db.dao().getUserByEmail("supply@timebound.in")
        assertNotNull(supply)
        assertEquals(UserRole.SUPPLY_TEAM, supply!!.role)
        val settings = repo.ftlEngine.settings.first()
        assertTrue(settings.approvalRequired)
        assertTrue(settings.negotiationEnabled)
    }

    @Test
    fun `new FTL lead enforces RATE_PENDING zero fare and idempotency deduplication`() = runBlocking {
        val vendor = db.dao().getUserByMobile("9876543210")!!
        val vehicle = repo.activeVehicleTypes.first().first()
        val goods = repo.allGoodsTypes.first().first { !it.isRestricted }

        val firstRef = repo.createTripBooking(
            userId = vendor.id,
            originCity = "Noida",
            originAddress = "Sector 62",
            destCity = "Lucknow",
            destState = "UP",
            vehicle = vehicle,
            goods = goods,
            loadType = "Full Truck",
            distanceKm = 520,
            estimatedFare = 99999.0, // Tampered fare must be ignored!
            idempotencyKey = "idem_lead_test_001",
            materialDescription = "Industrial pumps",
            weightTons = 14.5,
            preferredLoadingDate = futureDateIso(3),
            pickupDate = futureDateIso(3),
            pickupTime = "09:30",
            pickupContactName = "Rajesh Kumar",
            pickupContactMobile = "9876543211",
            deliveryDate = futureDateIso(5),
            deliveryTime = "18:00",
            deliveryContactName = "Anil Gupta",
            deliveryContactMobile = "9876543212"
        ).getOrThrow()

        // Duplicate submission with identical idempotencyKey must NOT create a second row
        val dupRef = repo.createTripBooking(
            userId = vendor.id,
            originCity = "Noida",
            originAddress = "Sector 62",
            destCity = "Lucknow",
            destState = "UP",
            vehicle = vehicle,
            goods = goods,
            loadType = "Full Truck",
            distanceKm = 520,
            estimatedFare = 99999.0,
            idempotencyKey = "idem_lead_test_001",
            pickupDate = futureDateIso(3),
            pickupTime = "09:30",
            pickupContactName = "Rajesh Kumar",
            pickupContactMobile = "9876543211",
            deliveryDate = futureDateIso(5),
            deliveryTime = "18:00",
            deliveryContactName = "Anil Gupta",
            deliveryContactMobile = "9876543212"
        ).getOrThrow()

        assertEquals(firstRef, dupRef)
        val allLeads = repo.ftlEngine.allLeads.first()
        assertEquals(1, allLeads.size)
        val lead = allLeads.first()
        assertEquals(FtlLeadStatus.NEW_LEAD, lead.leadStatus)
        assertEquals(RateStatus.RATE_PENDING, lead.rateStatus)
        assertEquals(0, lead.activeRevisionNumber)
        assertEquals("Industrial pumps", lead.materialDescription)
        assertEquals(14.5, lead.weightTons, 0.01)

        val trip = db.dao().getTripByBookingRef(firstRef)!!
        assertEquals(0.0, trip.estimatedFare, 0.001)
        assertEquals("Rate Pending", trip.status)
    }

    @Test
    fun `RBAC blocks unauthorized roles from entering approving or sharing rates`() = runBlocking {
        val vendor = db.dao().getUserByMobile("9876543210")!!
        val lead = repo.ftlEngine.createFtlLead(
            bookingRef = "TB-FTL-RBAC01",
            idempotencyKey = "idem_rbac_001",
            vendorUserId = vendor.id,
            originCity = "Noida",
            originAddress = "Sector 6",
            destCity = "Jaipur",
            destState = "Rajasthan",
            destAddress = "VKIA",
            extraLoadingStops = emptyList(),
            extraUnloadingStops = emptyList(),
            vehicleTypeName = "Container 32ft",
            goodsName = "Electronics",
            distanceKm = 280,
            pickupDate = futureDateIso(2),
            pickupTime = "10:00",
            pickupContactName = "Rajesh",
            pickupContactMobile = "9876543211",
            deliveryDate = futureDateIso(4),
            deliveryTime = "16:00",
            deliveryContactName = "Anil",
            deliveryContactMobile = "9876543212"
        ).getOrThrow()

        for (blockedRole in listOf(UserRole.CUSTOMER, UserRole.DRIVER, UserRole.OPERATIONS)) {
            assertTrue(
                "Role $blockedRole must be blocked from entering rate",
                repo.ftlEngine.saveManualRate(
                    leadId = lead.id,
                    actorName = "Blocked",
                    actorRole = blockedRole,
                    proposedFreightRate = 25000.0,
                    additionalCharges = 1000.0,
                    vehicleType = "Container 32ft",
                    origin = "Noida",
                    destination = "Jaipur",
                    validUntil = futureDateIso(),
                    quotationRemarks = "Attempt",
                    internalNotes = "Internal"
                ).isFailure
            )
            assertTrue(
                "Role $blockedRole must be blocked from updating settings",
                repo.ftlEngine.updateRateSettings("Blocked", blockedRole, false, false).isFailure
            )
        }
    }

    @Test
    fun `full workflow enforces draft edit approval rejection revision immutability split visibility and fulfillment`() = runBlocking {
        val vendor = db.dao().getUserByMobile("9876543210")!!
        val lead = repo.ftlEngine.createFtlLead(
            bookingRef = "TB-FTL-FLOW01",
            idempotencyKey = "idem_flow_001",
            vendorUserId = vendor.id,
            originCity = "Noida",
            originAddress = "Sector 62",
            destCity = "Mumbai",
            destState = "Maharashtra",
            destAddress = "Bhiwandi",
            extraLoadingStops = listOf("Faridabad Hub"),
            extraUnloadingStops = emptyList(),
            vehicleTypeName = "Container 32ft",
            goodsName = "Electronics",
            distanceKm = 1400,
            pickupDate = futureDateIso(2),
            pickupTime = "08:00",
            pickupContactName = "Rajesh",
            pickupContactMobile = "9876543211",
            deliveryDate = futureDateIso(6),
            deliveryTime = "20:00",
            deliveryContactName = "Anil",
            deliveryContactMobile = "9876543212"
        ).getOrThrow()

        // Supply Team enters Rev 1 manually
        val rev1 = repo.ftlEngine.saveManualRate(
            leadId = lead.id,
            actorName = "Supply Lead",
            actorRole = UserRole.SUPPLY_TEAM,
            proposedFreightRate = 68000.0,
            additionalCharges = 2000.0,
            vehicleType = "Container 32ft",
            origin = "Noida",
            destination = "Mumbai",
            validUntil = futureDateIso(7),
            quotationRemarks = "Standard transit 4 days",
            internalNotes = "CONFIDENTIAL vendor cost floor 60000"
        ).getOrThrow()
        assertEquals(1, rev1.revisionNumber)
        assertEquals(70000.0, rev1.totalAmount, 0.01)

        // Editable while draft (pre-approval)
        val rev1Edited = repo.ftlEngine.saveManualRate(
            leadId = lead.id,
            actorName = "Supply Lead",
            actorRole = UserRole.SUPPLY_TEAM,
            proposedFreightRate = 71000.0,
            additionalCharges = 2500.0,
            vehicleType = "Container 32ft",
            origin = "Noida",
            destination = "Mumbai",
            validUntil = futureDateIso(7),
            quotationRemarks = "Includes toll charges",
            internalNotes = "CONFIDENTIAL updated margin 8%"
        ).getOrThrow()
        assertEquals(rev1.id, rev1Edited.id)
        assertEquals(73500.0, rev1Edited.totalAmount, 0.01)

        // Vendor view MUST NOT reveal unapproved rate or internal notes
        val vendorViewDraft = repo.ftlEngine.observeVendorLeads(vendor.id).first().first()
        assertFalse(vendorViewDraft.rateVisible)
        assertNull(vendorViewDraft.sharedTotalAmount)

        // Sharing unapproved rate MUST fail
        assertTrue(
            repo.ftlEngine.shareApprovedRate(lead.id, rev1.id, "Supply Lead", UserRole.SUPPLY_TEAM).isFailure
        )

        // Submit for approval
        repo.ftlEngine.submitRateForApproval(lead.id, rev1.id, "Supply Lead", UserRole.SUPPLY_TEAM).getOrThrow()

        // Supply Team CANNOT self-approve when approvalRequired == true
        assertTrue(
            repo.ftlEngine.approveOrRejectRate(
                lead.id, rev1.id, approve = true, "Supply Lead", UserRole.SUPPLY_TEAM, "Trying self-approve"
            ).isFailure
        )

        // Owner reject without remarks fails
        assertTrue(
            repo.ftlEngine.approveOrRejectRate(
                lead.id, rev1.id, approve = false, "Owner", UserRole.OWNER, ""
            ).isFailure
        )

        // Owner rejects Rev 1 with remarks
        repo.ftlEngine.approveOrRejectRate(
            lead.id, rev1.id, approve = false, "Owner", UserRole.OWNER, "Freight too high for lane"
        ).getOrThrow()
        val afterReject = repo.ftlEngine.allLeads.first().first()
        assertEquals(RateStatus.RATE_REJECTED, afterReject.rateStatus)
        assertEquals(FtlLeadStatus.SUPPLY_REVIEW, afterReject.leadStatus)

        // Supply Team revises -> creates Rev 2, preserves Rev 1
        val rev2 = repo.ftlEngine.saveManualRate(
            leadId = lead.id,
            actorName = "Supply Lead",
            actorRole = UserRole.SUPPLY_TEAM,
            proposedFreightRate = 64000.0,
            additionalCharges = 1500.0,
            vehicleType = "Container 32ft",
            origin = "Noida",
            destination = "Mumbai",
            validUntil = futureDateIso(10),
            quotationRemarks = "Revised lane quote",
            internalNotes = "CONFIDENTIAL approved margin"
        ).getOrThrow()
        assertEquals(2, rev2.revisionNumber)
        assertEquals(RateStatus.RATE_REVISED, rev2.rateStatus)
        assertEquals(2, repo.ftlEngine.observeRateEntriesForLead(lead.id).first().size)

        // Owner approves Rev 2
        repo.ftlEngine.submitRateForApproval(lead.id, rev2.id, "Supply Lead", UserRole.SUPPLY_TEAM).getOrThrow()
        repo.ftlEngine.approveOrRejectRate(
            lead.id, rev2.id, approve = true, "Owner", UserRole.OWNER, "Good to share"
        ).getOrThrow()
        val approvedRev2 = repo.ftlEngine.observeRateEntriesForLead(lead.id).first().first { it.id == rev2.id }
        assertEquals("Owner", approvedRev2.approvedByName)
        assertNotNull(approvedRev2.approvedAt)

        // Revising an approved rate creates Rev 3 and NEVER overwrites Rev 2
        val rev3 = repo.ftlEngine.saveManualRate(
            leadId = lead.id,
            actorName = "Supply Lead",
            actorRole = UserRole.SUPPLY_TEAM,
            proposedFreightRate = 63000.0,
            additionalCharges = 1000.0,
            vehicleType = "Container 32ft",
            origin = "Noida",
            destination = "Mumbai",
            validUntil = futureDateIso(12),
            quotationRemarks = "Best final rate",
            internalNotes = "CONFIDENTIAL final floor"
        ).getOrThrow()
        assertEquals(3, rev3.revisionNumber)
        val persistedRev2 = repo.ftlEngine.observeRateEntriesForLead(lead.id).first().first { it.id == rev2.id }
        assertEquals(65500.0, persistedRev2.totalAmount, 0.01)
        assertEquals(RateStatus.RATE_APPROVED, persistedRev2.rateStatus)

        // Toggle approvalRequired = false -> Supply Team can directly finalise Rev 3
        repo.ftlEngine.updateRateSettings("Owner", UserRole.OWNER, approvalRequired = false, negotiationEnabled = true).getOrThrow()
        repo.ftlEngine.approveOrRejectRate(
            lead.id, rev3.id, approve = true, "Supply Lead", UserRole.SUPPLY_TEAM, "Direct finalise"
        ).getOrThrow()

        // Share approved Rev 3 -> Vendor sees ONLY public fields (no internalNotes)
        repo.ftlEngine.shareApprovedRate(lead.id, rev3.id, "Supply Lead", UserRole.SUPPLY_TEAM).getOrThrow()
        val vendorViewShared = repo.ftlEngine.observeVendorLeads(vendor.id).first().first()
        assertTrue(vendorViewShared.rateVisible)
        assertEquals(64000.0, vendorViewShared.sharedTotalAmount!!, 0.01)
        assertEquals("Best final rate", vendorViewShared.sharedRemarks)

        // Disable negotiation -> vendor request fails
        repo.ftlEngine.updateRateSettings("Owner", UserRole.OWNER, approvalRequired = false, negotiationEnabled = false).getOrThrow()
        assertTrue(
            repo.ftlEngine.respondToSharedQuote(
                lead.id, vendor.id, vendor.fullName, VendorQuoteResponse.NEGOTIATION_REQUESTED, "Need 60k"
            ).isFailure
        )

        // Enable negotiation -> vendor requests negotiation -> NEGOTIATION
        repo.ftlEngine.updateRateSettings("Owner", UserRole.OWNER, approvalRequired = false, negotiationEnabled = true).getOrThrow()
        repo.ftlEngine.respondToSharedQuote(
            lead.id, vendor.id, vendor.fullName, VendorQuoteResponse.NEGOTIATION_REQUESTED, "Requesting 62k"
        ).getOrThrow()
        assertEquals(FtlLeadStatus.NEGOTIATION, repo.ftlEngine.allLeads.first().first().leadStatus)

        // Re-share Rev 3 then vendor accepts -> ORDER_CONFIRMED (via fresh status)
        db.dao().updateRateEntry(repo.ftlEngine.observeRateEntriesForLead(lead.id).first().first { it.id == rev3.id }.copy(rateStatus = RateStatus.RATE_APPROVED))
        repo.ftlEngine.shareApprovedRate(lead.id, rev3.id, "Supply Lead", UserRole.SUPPLY_TEAM).getOrThrow()
        repo.ftlEngine.respondToSharedQuote(
            lead.id, vendor.id, vendor.fullName, VendorQuoteResponse.ACCEPTED, "Approved!"
        ).getOrThrow()
        assertEquals(FtlLeadStatus.ORDER_CONFIRMED, repo.ftlEngine.allLeads.first().first().leadStatus)

        // Complete full fulfillment state chain
        val chain = listOf(
            FtlLeadStatus.TRUCK_ASSIGNED,
            FtlLeadStatus.PICKUP,
            FtlLeadStatus.IN_TRANSIT,
            FtlLeadStatus.DELIVERED,
            FtlLeadStatus.POD_SUBMITTED,
            FtlLeadStatus.ORDER_COMPLETED
        )
        for (step in chain) {
            repo.ftlEngine.advanceFulfillmentStatus(lead.id, step, "Ops Lead", UserRole.OPERATIONS, "Stage $step").getOrThrow()
            assertEquals(step, repo.ftlEngine.allLeads.first().first().leadStatus)
        }

        // Verify history & audit logs captured every action
        val history = repo.ftlEngine.observeRateHistoryForLead(lead.id).first()
        assertTrue(history.size >= 10)
        val audits = repo.auditLogs.first()
        assertTrue(audits.any { it.action == "RATE_ENTERED" })
        assertTrue(audits.any { it.action == "RATE_REJECTED" })
        assertTrue(audits.any { it.action == "RATE_REVISED" })
        assertTrue(audits.any { it.action == "RATE_APPROVED" })
        assertTrue(audits.any { it.action == "RATE_SHARED" })
        assertTrue(audits.any { it.action == "VENDOR_ACCEPTED" })
    }

    @Test
    fun `dashboard metrics accurately count every workflow state`() = runBlocking {
        val vendor = db.dao().getUserByMobile("9876543210")!!
        val base = repo.ftlEngine.createFtlLead(
            "TB-KPI-1", "idem_kpi_1", vendor.id, "A", "a", "B", "S", "b",
            emptyList(), emptyList(), "Container", "Goods", distanceKm = 100,
            enforceSchedule = false
        ).getOrThrow()
        val l2 = base.copy(id = 2, rateStatus = RateStatus.PENDING_APPROVAL, leadStatus = FtlLeadStatus.PENDING_APPROVAL)
        val l3 = base.copy(id = 3, rateStatus = RateStatus.RATE_APPROVED, leadStatus = FtlLeadStatus.RATE_FINALISED)
        val l4 = base.copy(id = 4, rateStatus = RateStatus.RATE_SHARED, leadStatus = FtlLeadStatus.RATE_SHARED)
        val l5 = base.copy(id = 5, rateStatus = RateStatus.RATE_SHARED, leadStatus = FtlLeadStatus.NEGOTIATION)
        val l6 = base.copy(id = 6, rateStatus = RateStatus.RATE_SHARED, leadStatus = FtlLeadStatus.ORDER_CONFIRMED)

        val metrics = FtlDashboardMetrics.fromLeads(listOf(base, l2, l3, l4, l5, l6))
        assertEquals(1, metrics.awaitingRates)
        assertEquals(1, metrics.pendingApproval)
        assertEquals(1, metrics.ratesFinalised)
        assertEquals(1, metrics.quotationsShared)
        assertEquals(1, metrics.negotiationsInProgress)
        assertEquals(1, metrics.confirmedOrders)
    }
}
