package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.FtlLeadEntity
import com.example.data.model.FtlLeadStatus
import com.example.data.model.FtlRateEntryEntity
import com.example.data.model.FtlScheduleUtils
import com.example.data.model.FtlSettingsEntity
import com.example.data.model.RateStatus
import com.example.data.model.SellerResponseStatus
import com.example.data.model.UserRole
import com.example.data.model.VendorQuoteResponse
import com.example.data.model.decodeStopList
import com.example.ui.MainViewModel
import com.example.ui.components.FtlLeadStatusBadge
import com.example.ui.components.RateStatusBadge
import com.example.ui.components.formatInr
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TimeboundAmber
import com.example.ui.theme.TimeboundAmberBg
import com.example.ui.theme.TimeboundBlueDeep
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundCanvas
import com.example.ui.theme.TimeboundGreen
import com.example.ui.theme.TimeboundGreenBg
import com.example.ui.theme.TimeboundIndigo
import com.example.ui.theme.TimeboundIndigoBg
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundRedBg
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.launch

/**
 * Dedicated Supply Team & Approver Rate Management Panel for a single FTL lead.
 * Manual rate inputs start blank for new leads — ZERO automatic freight calculation.
 */
@Composable
fun FtlLeadRateDetailPanel(
    lead: FtlLeadEntity,
    settings: FtlSettingsEntity,
    actorName: String,
    actorRole: String,
    viewModel: MainViewModel,
    onClose: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val rateEntries by remember(lead.id) { viewModel.observeRateEntries(lead.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val rateHistory by remember(lead.id) { viewModel.observeRateHistory(lead.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val assignmentHistory by remember(lead.id) { viewModel.observeAssignmentHistory(lead.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val activeSellers by viewModel.activeSellers.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    var showAssignSellerDialog by remember { mutableStateOf(false) }

    val currentEntry = rateEntries.firstOrNull { it.currentRevision } ?: rateEntries.firstOrNull()
    val canEditRates = UserRole.isSupplyOrApprover(actorRole) &&
        lead.leadStatus != FtlLeadStatus.CANCELLED &&
        lead.leadStatus !in FtlLeadStatus.CONFIRMED_AND_ACTIVE
    val isApprover = UserRole.isApprover(actorRole)
    val canDirectFinalise = !settings.approvalRequired && actorRole == UserRole.SUPPLY_TEAM

    var proposedFreightInput by remember(lead.id) { mutableStateOf("") }
    var additionalChargesInput by remember(lead.id) { mutableStateOf("") }
    var vehicleTypeInput by remember(lead.id) { mutableStateOf(lead.vehicleTypeName) }
    var originInput by remember(lead.id) { mutableStateOf(lead.originCity) }
    var destinationInput by remember(lead.id) { mutableStateOf(lead.destCity) }
    var validUntilInput by remember(lead.id) { mutableStateOf("") }
    var quotationRemarksInput by remember(lead.id) { mutableStateOf("") }
    var internalNotesInput by remember(lead.id) { mutableStateOf("") }
    var forceNewRevision by remember(lead.id) { mutableStateOf(false) }

    var actionError by remember(lead.id) { mutableStateOf<String?>(null) }
    var showRejectDialog by remember { mutableStateOf(false) }
    var rejectRemarks by remember { mutableStateOf("") }
    var showSharePreviewDialog by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }

    // Populate form ONLY from an existing manually entered revision (never auto-calculated!)
    LaunchedEffect(currentEntry?.id, currentEntry?.updatedAt) {
        if (currentEntry != null && !forceNewRevision) {
            proposedFreightInput = currentEntry.proposedFreightRate.toLong().toString()
            additionalChargesInput = currentEntry.additionalCharges.toLong().toString()
            vehicleTypeInput = currentEntry.vehicleType
            originInput = currentEntry.origin
            destinationInput = currentEntry.destination
            validUntilInput = currentEntry.validUntil
            quotationRemarksInput = currentEntry.quotationRemarks
            internalNotesInput = currentEntry.internalNotes
        } else if (currentEntry == null) {
            proposedFreightInput = ""
            additionalChargesInput = ""
            vehicleTypeInput = lead.vehicleTypeName
            originInput = lead.originCity
            destinationInput = lead.destCity
            validUntilInput = ""
            quotationRemarksInput = ""
            internalNotesInput = ""
        }
    }

    val isCurrentRateLocked = currentEntry != null &&
        currentEntry.rateStatus in setOf(RateStatus.RATE_APPROVED, RateStatus.RATE_SHARED, RateStatus.RATE_REJECTED) &&
        !forceNewRevision

    val parsedFreight = proposedFreightInput.toDoubleOrNull() ?: 0.0
    val parsedExtras = additionalChargesInput.toDoubleOrNull() ?: 0.0
    val previewTotal = if (parsedFreight > 0) parsedFreight + parsedExtras.coerceAtLeast(0.0) else 0.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundWhite)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    lead.bookingRef,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMono,
                        color = TimeboundNavy,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    "${lead.originCity} → ${lead.destCity} • ${lead.distanceKm} km",
                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                )
            }
            if (onClose != null) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("ftl_detail_close_btn")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close detail")
                }
            }
        }

        // Status Badges
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FtlLeadStatusBadge(lead.leadStatus)
            RateStatusBadge(lead.rateStatus)
            if (lead.activeRevisionNumber > 0) {
                Surface(shape = RoundedCornerShape(999.dp), color = TimeboundCanvas) {
                    Text(
                        "Rev ${lead.activeRevisionNumber}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Lead Requirement Details
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = TimeboundCanvas,
            border = BorderStroke(1.dp, TimeboundBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Requirement Summary", style = MaterialTheme.typography.labelLarge.copy(color = TimeboundInk, fontWeight = FontWeight.Bold))
                Text(
                    "Created By: ${lead.createdByName.ifBlank { lead.vendorName.ifBlank { "Vendor" } }}${lead.vendorCompany.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""} • ${formatTimestamp(lead.createdAt)}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Vehicle: ${lead.numberOfVehicles}x ${lead.vehicleTypeName} • Goods: ${lead.goodsName}", style = MaterialTheme.typography.bodySmall)
                if (lead.quantityDescription.isNotBlank()) Text("Quantity: ${lead.quantityDescription}", style = MaterialTheme.typography.bodySmall)
                if (lead.weightTons > 0.0) Text("Weight: ${lead.weightTons} tons", style = MaterialTheme.typography.bodySmall)
                Text(
                    "Pickup Schedule: ${FtlScheduleUtils.formatDisplayDateTime(lead.pickupDate, lead.pickupTime).ifBlank { lead.preferredLoadingDate.ifBlank { "Not specified" } }}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, color = TimeboundGreen)
                )
                if (lead.pickupDateTimeIso.isNotBlank()) Text("Pickup ISO: ${lead.pickupDateTimeIso}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, color = TimeboundTextMuted))
                if (lead.pickupContactName.isNotBlank() || lead.pickupContactMobile.isNotBlank()) {
                    Text("Pickup Contact: ${lead.pickupContactName} • ${lead.pickupContactMobile}", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "Delivery Schedule: ${FtlScheduleUtils.formatDisplayDateTime(lead.deliveryDate, lead.deliveryTime).ifBlank { "Not specified" }}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, color = TimeboundRed)
                )
                if (lead.deliveryDateTimeIso.isNotBlank()) Text("Delivery ISO: ${lead.deliveryDateTimeIso}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, color = TimeboundTextMuted))
                if (lead.deliveryContactName.isNotBlank() || lead.deliveryContactMobile.isNotBlank()) {
                    Text("Delivery Contact: ${lead.deliveryContactName} • ${lead.deliveryContactMobile}", style = MaterialTheme.typography.bodySmall)
                }
                if (lead.materialDescription.isNotBlank()) Text("Material Notes: ${lead.materialDescription}", style = MaterialTheme.typography.bodySmall)
                if (lead.loadingInstructions.isNotBlank()) Text("Loading Instructions: ${lead.loadingInstructions}", style = MaterialTheme.typography.bodySmall)
                if (lead.unloadingInstructions.isNotBlank()) Text("Unloading Instructions: ${lead.unloadingInstructions}", style = MaterialTheme.typography.bodySmall)
                if (lead.specialRequirements.isNotBlank()) Text("Special Req: ${lead.specialRequirements}", style = MaterialTheme.typography.bodySmall)
                if (lead.gstNumber.isNotBlank()) Text("GSTIN: ${lead.gstNumber}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
                if (lead.supportingDocName.isNotBlank()) Text("Supporting Doc: ${lead.supportingDocName}", style = MaterialTheme.typography.bodySmall.copy(color = TimeboundBlueDeep, fontWeight = FontWeight.Medium))
                if (lead.additionalRemarks.isNotBlank()) Text("Vendor Remarks: ${lead.additionalRemarks}", style = MaterialTheme.typography.bodySmall)
                if (lead.originAddress.isNotBlank()) Text("Pickup Address: ${lead.originAddress}", style = MaterialTheme.typography.bodySmall, color = TimeboundTextSecondary)
                if (lead.destAddress.isNotBlank()) Text("Drop Address: ${lead.destAddress}", style = MaterialTheme.typography.bodySmall, color = TimeboundTextSecondary)
                val extraL = decodeStopList(lead.extraLoadingStops)
                val extraU = decodeStopList(lead.extraUnloadingStops)
                if (extraL.isNotEmpty()) Text("Extra Loading Stops: ${extraL.joinToString(" • ")}", style = MaterialTheme.typography.labelSmall, color = TimeboundGreen)
                if (extraU.isNotEmpty()) Text("Extra Unloading Stops: ${extraU.joinToString(" • ")}", style = MaterialTheme.typography.labelSmall, color = TimeboundRed)
            }
        }

        // Seller Assignment & Accountability Banner
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = when {
                lead.leadStatus == FtlLeadStatus.SELLER_REJECTED -> TimeboundRedBg
                lead.assignedSellerUserId == null -> TimeboundAmberBg
                else -> TimeboundIndigoBg
            },
            border = BorderStroke(
                1.dp,
                when {
                    lead.leadStatus == FtlLeadStatus.SELLER_REJECTED -> TimeboundRed.copy(alpha = 0.4f)
                    lead.assignedSellerUserId == null -> TimeboundAmber.copy(alpha = 0.4f)
                    else -> TimeboundIndigo.copy(alpha = 0.35f)
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Seller Assignment & Accountability",
                    style = MaterialTheme.typography.labelLarge.copy(color = TimeboundInk, fontWeight = FontWeight.Bold)
                )
                if (lead.assignedSellerUserId == null) {
                    Text("Status: New Lead - Unassigned", style = MaterialTheme.typography.bodySmall.copy(color = TimeboundAmber, fontWeight = FontWeight.SemiBold))
                } else {
                    Text(
                        "Assigned Seller: ${lead.assignedSellerName ?: "Seller"} (${lead.assignedSellerEmployeeId.orEmpty()})",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        "Response: ${SellerResponseStatus.label(lead.sellerResponseStatus)}${lead.assignedByName?.let { " • Assigned by $it" }.orEmpty()}",
                        style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary)
                    )
                    if (lead.assignedAt != null) {
                        Text("Assigned At: ${formatTimestamp(lead.assignedAt)}", style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextMuted))
                    }
                    if (!lead.assignmentReason.isNullOrBlank()) {
                        Text("Assignment Note: ${lead.assignmentReason}", style = MaterialTheme.typography.labelSmall)
                    }
                    if (lead.sellerResponseNote.isNotBlank()) {
                        Text(
                            "Seller Note: ${lead.sellerResponseNote}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (lead.sellerResponseStatus == SellerResponseStatus.REJECTED) TimeboundRed else TimeboundInk
                            )
                        )
                    }
                    if (lead.sellerProgressNote.isNotBlank()) {
                        Text("Latest Seller Progress: ${lead.sellerProgressNote}", style = MaterialTheme.typography.labelSmall.copy(color = TimeboundGreen))
                    }
                }
                if (isApprover && lead.leadStatus != FtlLeadStatus.CANCELLED && lead.leadStatus != FtlLeadStatus.ORDER_COMPLETED) {
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = { showAssignSellerDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = TimeboundNavy),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("detail_assign_seller_btn")
                    ) {
                        Text(
                            if (lead.assignedSellerUserId == null) "Assign Seller" else "Reassign Seller",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Immutable Assignment History Timeline
        if (assignmentHistory.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TimeboundCanvas,
                border = BorderStroke(1.dp, TimeboundBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = TimeboundNavy, modifier = Modifier.size(16.dp))
                        Text(
                            "Seller Assignment History (${assignmentHistory.size})",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, color = TimeboundNavy)
                        )
                    }
                    assignmentHistory.forEach { ev ->
                        Column(modifier = Modifier.padding(vertical = 2.dp)) {
                            Text(
                                "${ev.eventType.replace("_", " ")} • ${ev.newSellerName ?: ev.actorName} (${ev.newSellerEmployeeId.orEmpty()})",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, color = TimeboundInk)
                            )
                            Text(
                                "By ${ev.actorName} (${ev.actorRole}) • ${formatTimestamp(ev.createdAt)}",
                                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary)
                            )
                            if (ev.isReassignment && !ev.previousSellerName.isNullOrBlank()) {
                                Text("Previous Seller: ${ev.previousSellerName} (${ev.previousSellerEmployeeId.orEmpty()})", style = MaterialTheme.typography.labelSmall.copy(color = TimeboundAmber))
                            }
                            if (ev.reason.isNotBlank()) {
                                Text("Reason: ${ev.reason}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        HorizontalDivider(color = TimeboundBorder.copy(alpha = 0.6f))
                    }
                }
            }
        }

        if (showAssignSellerDialog) {
            AssignSellerDialog(
                lead = lead,
                sellers = activeSellers,
                onDismiss = { showAssignSellerDialog = false },
                onConfirmAssign = { seller, reason ->
                    scope.launch {
                        viewModel.repository.ftlEngine.assignSeller(
                            leadId = lead.id,
                            sellerUserId = seller.id,
                            actorUserId = currentUser?.id ?: 0L,
                            actorName = actorName,
                            actorRole = actorRole,
                            reason = reason
                        ).onSuccess {
                            viewModel.showMessage("${lead.bookingRef} assigned to ${seller.fullName}.")
                            showAssignSellerDialog = false
                        }.onFailure {
                            actionError = it.message
                            showAssignSellerDialog = false
                        }
                    }
                }
            )
        }

        // Vendor Response Banner (if any)
        if (lead.vendorResponseStatus != VendorQuoteResponse.NONE) {
            val (bg, fg) = when (lead.vendorResponseStatus) {
                VendorQuoteResponse.ACCEPTED -> TimeboundGreenBg to TimeboundGreen
                VendorQuoteResponse.REJECTED -> TimeboundRedBg to TimeboundRed
                else -> TimeboundAmberBg to TimeboundAmber
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bg,
                border = BorderStroke(1.dp, fg.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "Vendor Response: ${VendorQuoteResponse.label(lead.vendorResponseStatus)}",
                        style = MaterialTheme.typography.labelLarge.copy(color = fg, fontWeight = FontWeight.Bold)
                    )
                    if (lead.vendorResponseNote.isNotBlank()) {
                        Text(lead.vendorResponseNote, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundInk))
                    }
                }
            }
        }

        // Post-Confirmation Fulfillment Stepper
        val nextStep = FtlLeadStatus.NEXT_FULFILLMENT_STEP[lead.leadStatus]
        if (nextStep != null && UserRole.isStaffRole(actorRole)) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TimeboundIndigoBg,
                border = BorderStroke(1.dp, TimeboundIndigo.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("FTL Fulfillment Stage", style = MaterialTheme.typography.labelLarge.copy(color = TimeboundIndigo, fontWeight = FontWeight.Bold))
                        Text("Next: ${FtlLeadStatus.label(nextStep)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        enabled = !isBusy,
                        onClick = {
                            isBusy = true
                            scope.launch {
                                viewModel.repository.ftlEngine.advanceFulfillmentStatus(
                                    leadId = lead.id,
                                    nextStatus = nextStep,
                                    actorName = actorName,
                                    actorRole = actorRole,
                                    remarks = "Advanced by $actorName."
                                ).onSuccess {
                                    viewModel.showMessage("Order moved to ${FtlLeadStatus.label(nextStep)}.")
                                }.onFailure { actionError = it.message }
                                isBusy = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TimeboundIndigo),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp).testTag("ftl_advance_stage_btn")
                    ) {
                        Text("Mark ${FtlLeadStatus.label(nextStep)}", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }

        if (actionError != null) {
            Surface(shape = RoundedCornerShape(10.dp), color = TimeboundRedBg, modifier = Modifier.fillMaxWidth()) {
                Text(actionError!!, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed), modifier = Modifier.padding(10.dp))
            }
        }

        // Dedicated Manual Rate Management Section (Supply Team + Owner/Admin only)
        if (UserRole.isSupplyOrApprover(actorRole)) {
            HorizontalDivider(color = TimeboundBorder)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Supply Team Manual Rate Entry",
                    style = MaterialTheme.typography.titleSmall.copy(color = TimeboundInk, fontWeight = FontWeight.Bold)
                )
                if (isCurrentRateLocked && canEditRates) {
                    TextButton(
                        onClick = {
                            forceNewRevision = true
                            proposedFreightInput = ""
                            additionalChargesInput = ""
                            quotationRemarksInput = ""
                            internalNotesInput = ""
                        },
                        modifier = Modifier.testTag("ftl_create_revision_btn")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Revision")
                    }
                }
            }

            if (forceNewRevision) {
                Surface(shape = RoundedCornerShape(8.dp), color = TimeboundAmberBg, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Creating a new rate revision. Previous approved/shared revisions remain permanently preserved in history.",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF92400E)),
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            if (canEditRates && (!isCurrentRateLocked || forceNewRevision)) {
                OutlinedTextField(
                    value = proposedFreightInput,
                    onValueChange = { proposedFreightInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Proposed Freight Rate (INR) *") },
                    placeholder = { Text("Enter manually") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ftl_rate_freight_input")
                )
                OutlinedTextField(
                    value = additionalChargesInput,
                    onValueChange = { additionalChargesInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Additional Charges (INR, optional)") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ftl_rate_extras_input")
                )
                if (previewTotal > 0.0) {
                    Surface(shape = RoundedCornerShape(10.dp), color = TimeboundCanvas, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total Quotation Amount", style = MaterialTheme.typography.labelLarge)
                            Text(formatInr(previewTotal), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, color = TimeboundNavy))
                        }
                    }
                }
                OutlinedTextField(
                    value = vehicleTypeInput,
                    onValueChange = { vehicleTypeInput = it },
                    label = { Text("Vehicle / Truck Type *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ftl_rate_vehicle_input")
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = originInput,
                        onValueChange = { originInput = it },
                        label = { Text("Origin *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("ftl_rate_origin_input")
                    )
                    OutlinedTextField(
                        value = destinationInput,
                        onValueChange = { destinationInput = it },
                        label = { Text("Destination *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("ftl_rate_dest_input")
                    )
                }
                OutlinedTextField(
                    value = validUntilInput,
                    onValueChange = { validUntilInput = it },
                    label = { Text("Quotation Validity Date (YYYY-MM-DD) *") },
                    placeholder = { Text("e.g., 2027-01-15") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ftl_rate_validity_input")
                )
                OutlinedTextField(
                    value = quotationRemarksInput,
                    onValueChange = { quotationRemarksInput = it },
                    label = { Text("Quotation Remarks (visible when shared)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("ftl_rate_remarks_input")
                )
                OutlinedTextField(
                    value = internalNotesInput,
                    onValueChange = { internalNotesInput = it },
                    label = { Text("Internal Notes (CONFIDENTIAL • Never shown to vendor)") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = TimeboundRed, modifier = Modifier.size(18.dp)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("ftl_rate_internal_notes_input")
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (forceNewRevision) {
                        OutlinedButton(
                            onClick = { forceNewRevision = false; actionError = null },
                            modifier = Modifier.weight(0.35f).height(48.dp)
                        ) { Text("Cancel") }
                    }
                    Button(
                        enabled = !isBusy,
                        onClick = {
                            actionError = null
                            isBusy = true
                            scope.launch {
                                viewModel.repository.ftlEngine.saveManualRate(
                                    leadId = lead.id,
                                    actorName = actorName,
                                    actorRole = actorRole,
                                    proposedFreightRate = parsedFreight,
                                    additionalCharges = if (additionalChargesInput.isBlank()) 0.0 else parsedExtras,
                                    vehicleType = vehicleTypeInput,
                                    origin = originInput,
                                    destination = destinationInput,
                                    validUntil = validUntilInput,
                                    quotationRemarks = quotationRemarksInput,
                                    internalNotes = internalNotesInput,
                                    forceNewRevision = forceNewRevision
                                ).onSuccess {
                                    forceNewRevision = false
                                    viewModel.showMessage("Manual rate saved (Rev ${it.revisionNumber}).")
                                }.onFailure { actionError = it.message }
                                isBusy = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(if (forceNewRevision) 0.65f else 1f).height(48.dp).testTag("ftl_save_rate_btn")
                    ) {
                        Text(
                            if (currentEntry == null || forceNewRevision) "Save Manual Rate" else "Update Draft Rate",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else if (currentEntry != null) {
                CurrentRateReadOnlyCard(currentEntry)
            }

            // Workflow Action Buttons
            if (currentEntry != null && canEditRates) {
                val rStatus = currentEntry.rateStatus
                if (rStatus in setOf(RateStatus.RATE_ENTERED, RateStatus.RATE_REVISED) && settings.approvalRequired) {
                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = {
                            isBusy = true
                            scope.launch {
                                viewModel.repository.ftlEngine.submitRateForApproval(
                                    leadId = lead.id,
                                    rateId = currentEntry.id,
                                    actorName = actorName,
                                    actorRole = actorRole
                                ).onSuccess {
                                    viewModel.showMessage("Submitted Rev ${currentEntry.revisionNumber} for approval.")
                                }.onFailure { actionError = it.message }
                                isBusy = false
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ftl_submit_approval_btn")
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Submit for Approval")
                    }
                }

                if ((isApprover || canDirectFinalise) &&
                    rStatus in setOf(RateStatus.PENDING_APPROVAL, RateStatus.RATE_ENTERED, RateStatus.RATE_REVISED)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isApprover) {
                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = { showRejectDialog = true },
                                border = BorderStroke(1.dp, TimeboundRed.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("ftl_reject_rate_btn")
                            ) {
                                Text("Reject Rate", color = TimeboundRed, fontWeight = FontWeight.Bold)
                            }
                        }
                        Button(
                            enabled = !isBusy,
                            onClick = {
                                isBusy = true
                                scope.launch {
                                    viewModel.repository.ftlEngine.approveOrRejectRate(
                                        leadId = lead.id,
                                        rateId = currentEntry.id,
                                        approve = true,
                                        actorName = actorName,
                                        actorRole = actorRole,
                                        remarks = if (settings.approvalRequired) "Approved for vendor sharing." else "Finalised by Supply Team (approval optional)."
                                    ).onSuccess {
                                        viewModel.showMessage("Rev ${currentEntry.revisionNumber} approved & finalised.")
                                    }.onFailure { actionError = it.message }
                                    isBusy = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TimeboundGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("ftl_approve_rate_btn")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (settings.approvalRequired) "Approve Rate" else "Finalise Rate",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (rStatus == RateStatus.RATE_APPROVED) {
                    Button(
                        enabled = !isBusy,
                        onClick = { showSharePreviewDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = TimeboundBlueDeep),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ftl_share_rate_btn")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share Approved Quote with Vendor", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Revision History
            if (rateEntries.isNotEmpty()) {
                HorizontalDivider(color = TimeboundBorder)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = TimeboundNavy, modifier = Modifier.size(18.dp))
                    Text("Rate Revision History (${rateEntries.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
                rateEntries.forEach { rev ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (rev.currentRevision) TimeboundIndigoBg.copy(alpha = 0.55f) else TimeboundCanvas,
                        border = BorderStroke(1.dp, TimeboundBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Rev ${rev.revisionNumber}${if (rev.currentRevision) " • Current" else " • Archived"}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold)
                                )
                                RateStatusBadge(rev.rateStatus)
                            }
                            Text(
                                "Freight ${formatInr(rev.proposedFreightRate)} + Extra ${formatInr(rev.additionalCharges)} = ${formatInr(rev.totalAmount)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text("Valid until: ${rev.validUntil} • Entered by ${rev.enteredByName} (${formatTimestamp(rev.enteredAt)})", style = MaterialTheme.typography.labelSmall, color = TimeboundTextSecondary)
                            if (!rev.approvedByName.isNullOrBlank()) {
                                Text(
                                    "Decision by ${rev.approvedByName}${rev.approvedAt?.let { " • ${formatTimestamp(it)}" } ?: ""}${rev.approvalRemarks?.let { " — $it" } ?: ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (rev.rateStatus == RateStatus.RATE_REJECTED) TimeboundRed else TimeboundGreen
                                )
                            }
                            if (rev.internalNotes.isNotBlank()) {
                                Text("Internal: ${rev.internalNotes}", style = MaterialTheme.typography.labelSmall, color = TimeboundRed)
                            }
                        }
                    }
                }
            }

            // Audit Event Timeline
            if (rateHistory.isNotEmpty()) {
                HorizontalDivider(color = TimeboundBorder)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = TimeboundNavy, modifier = Modifier.size(18.dp))
                    Text("Rate Audit Trail", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
                rateHistory.forEach { ev ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TimeboundCanvas,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(ev.action, style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, color = TimeboundBlueDeep))
                                Text(formatTimestamp(ev.createdAt), style = MaterialTheme.typography.labelSmall, color = TimeboundTextMuted)
                            }
                            Text("${ev.actorName} (${ev.actorRole}) • Rev ${ev.revisionNumber} • ${ev.previousStatus} → ${ev.newStatus}", style = MaterialTheme.typography.labelSmall, color = TimeboundTextSecondary)
                            if (ev.remarks.isNotBlank()) {
                                Text(ev.remarks, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showRejectDialog && currentEntry != null) {
        AlertDialog(
            onDismissRequest = { showRejectDialog = false },
            title = { Text("Reject Rate Rev ${currentEntry.revisionNumber}") },
            text = {
                OutlinedTextField(
                    value = rejectRemarks,
                    onValueChange = { rejectRemarks = it },
                    label = { Text("Rejection remarks (required)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("ftl_reject_remarks_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            viewModel.repository.ftlEngine.approveOrRejectRate(
                                leadId = lead.id,
                                rateId = currentEntry.id,
                                approve = false,
                                actorName = actorName,
                                actorRole = actorRole,
                                remarks = rejectRemarks
                            ).onSuccess {
                                showRejectDialog = false
                                rejectRemarks = ""
                                viewModel.showMessage("Rate rejected with remarks.")
                            }.onFailure { actionError = it.message }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundRed)
                ) { Text("Reject", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showRejectDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSharePreviewDialog && currentEntry != null) {
        AlertDialog(
            onDismissRequest = { showSharePreviewDialog = false },
            title = { Text("Share Approved Quotation?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("The vendor will see ONLY these approved fields:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Total: ${formatInr(currentEntry.totalAmount)} (Freight ${formatInr(currentEntry.proposedFreightRate)} + Extra ${formatInr(currentEntry.additionalCharges)})")
                    Text("Route: ${currentEntry.origin} → ${currentEntry.destination}")
                    Text("Truck: ${currentEntry.vehicleType}")
                    Text("Valid Until: ${currentEntry.validUntil}")
                    if (currentEntry.quotationRemarks.isNotBlank()) Text("Remarks: ${currentEntry.quotationRemarks}")
                    Surface(shape = RoundedCornerShape(8.dp), color = TimeboundGreenBg, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Internal notes and prior draft revisions are strictly hidden from the vendor.",
                            style = MaterialTheme.typography.labelSmall.copy(color = TimeboundGreen),
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            viewModel.repository.ftlEngine.shareApprovedRate(
                                leadId = lead.id,
                                rateId = currentEntry.id,
                                actorName = actorName,
                                actorRole = actorRole
                            ).onSuccess {
                                showSharePreviewDialog = false
                                viewModel.showMessage("Approved quotation shared with vendor.")
                            }.onFailure { actionError = it.message }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundBlueDeep),
                    modifier = Modifier.testTag("ftl_confirm_share_btn")
                ) { Text("Share Now", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showSharePreviewDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CurrentRateReadOnlyCard(entry: FtlRateEntryEntity) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TimeboundCanvas,
        border = BorderStroke(1.dp, TimeboundBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Locked Rev ${entry.revisionNumber}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                RateStatusBadge(entry.rateStatus)
            }
            Text("Total: ${formatInr(entry.totalAmount)} (Freight ${formatInr(entry.proposedFreightRate)} + Extra ${formatInr(entry.additionalCharges)})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Text("Valid until: ${entry.validUntil} • ${entry.vehicleType}", style = MaterialTheme.typography.bodySmall)
            if (entry.quotationRemarks.isNotBlank()) Text("Remarks: ${entry.quotationRemarks}", style = MaterialTheme.typography.bodySmall)
            if (entry.internalNotes.isNotBlank()) Text("Internal Notes (hidden): ${entry.internalNotes}", style = MaterialTheme.typography.labelSmall, color = TimeboundRed)
        }
    }
}
