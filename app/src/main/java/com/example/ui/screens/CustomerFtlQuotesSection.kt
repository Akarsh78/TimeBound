package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.FtlLeadStatus
import com.example.data.model.FtlScheduleUtils
import com.example.data.model.FtlVendorLeadView
import com.example.data.model.VendorQuoteResponse
import com.example.ui.MainViewModel
import com.example.ui.components.RouteConnectorLine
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
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.launch

/**
 * Vendor/Customer-facing FTL Leads, Tracking & Shared Quotations section.
 * Strictly consumes sanitized FtlVendorLeadView — NEVER displays internal notes,
 * unapproved proposals, draft rates, internal rejection reasons, or cost calculations.
 */
@Composable
fun CustomerFtlQuotesSection(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val vendorLeads by viewModel.myFtlLeads.collectAsStateWithLifecycle()
    val settings by viewModel.ftlSettings.collectAsStateWithLifecycle()

    var pendingAction by remember { mutableStateOf<Pair<FtlVendorLeadView, String>?>(null) }
    var responseNote by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    if (vendorLeads.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "FTL Bookings & Shared Quotations (${vendorLeads.size})",
            style = MaterialTheme.typography.titleMedium.copy(color = TimeboundInk, fontWeight = FontWeight.Bold)
        )
        vendorLeads.forEach { lead ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = TimeboundWhite,
                border = BorderStroke(
                    1.dp,
                    if (lead.canRespond) TimeboundBlueDeep.copy(alpha = 0.45f) else TimeboundBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vendor_ftl_card_${lead.bookingRef}")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            lead.bookingRef,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMono,
                                color = TimeboundBlueDeep,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = when {
                                lead.leadStatus == FtlLeadStatus.CANCELLED -> Color(0xFFFEE2E2)
                                lead.canRespond -> Color(0xFFE0F2FE)
                                lead.rateVisible -> TimeboundGreenBg
                                else -> TimeboundAmberBg
                            }
                        ) {
                            Text(
                                text = lead.displayStatus,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = when {
                                        lead.leadStatus == FtlLeadStatus.CANCELLED -> TimeboundRed
                                        lead.canRespond -> Color(0xFF0369A1)
                                        lead.rateVisible -> TimeboundGreen
                                        else -> TimeboundAmber
                                    },
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Route
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(lead.originCity, fontWeight = FontWeight.SemiBold, color = TimeboundInk)
                            if (lead.originAddress.isNotBlank()) {
                                Text(
                                    lead.originAddress,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TimeboundTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        RouteConnectorLine(modifier = Modifier.width(64.dp).padding(horizontal = 8.dp))
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text(lead.destCity, fontWeight = FontWeight.SemiBold, color = TimeboundInk)
                            if (lead.destAddress.isNotBlank()) {
                                Text(
                                    lead.destAddress,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TimeboundTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Visual Multi-Stage Order Tracking Bar (hidden for Cancelled)
                    if (lead.leadStatus != FtlLeadStatus.CANCELLED) {
                        VendorOrderProgressTracker(leadStatus = lead.leadStatus)
                    }

                    // Separate Pickup & Delivery Schedule (distinct from booking creation timestamp)
                    if (lead.pickupDate.isNotBlank() || lead.deliveryDate.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TimeboundCanvas,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = TimeboundBlueDeep, modifier = Modifier.size(14.dp))
                                    Text(
                                        "Pickup: ${if (lead.pickupDate.isNotBlank()) FtlScheduleUtils.formatDisplayDateTime(lead.pickupDate, lead.pickupTime) else "Pending"}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = TimeboundInk, fontWeight = FontWeight.SemiBold)
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = TimeboundGreen, modifier = Modifier.size(14.dp))
                                    Text(
                                        "Delivery: ${if (lead.deliveryDate.isNotBlank()) FtlScheduleUtils.formatDisplayDateTime(lead.deliveryDate, lead.deliveryTime) else "Pending"}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = TimeboundInk, fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                    }

                    // Load summary with vehicle count & quantity
                    val truckLabel = if (lead.numberOfVehicles > 1) {
                        "${lead.numberOfVehicles}× ${lead.vehicleTypeName}"
                    } else {
                        lead.vehicleTypeName
                    }
                    val loadParts = buildList {
                        add(truckLabel)
                        add(lead.goodsName)
                        if (lead.quantityDescription.isNotBlank()) add(lead.quantityDescription)
                        if (lead.weightTons > 0) add("${lead.weightTons}T")
                        add("${lead.distanceKm} km")
                    }
                    Text(
                        loadParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = TimeboundTextSecondary
                    )

                    // Assigned Coordinator (Seller) & GST / Supporting Doc badges
                    if (!lead.assignedSellerName.isNullOrBlank() || lead.gstNumber.isNotBlank() || lead.supportingDocName.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!lead.assignedSellerName.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = TimeboundIndigoBg
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = TimeboundIndigo, modifier = Modifier.size(13.dp))
                                        Text(
                                            "Coordinator: ${lead.assignedSellerName}",
                                            style = MaterialTheme.typography.labelSmall.copy(color = TimeboundIndigo, fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (lead.gstNumber.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = TimeboundCanvas
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.Rounded.Badge, contentDescription = null, tint = TimeboundTextSecondary, modifier = Modifier.size(12.dp))
                                        Text("GST", style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary, fontWeight = FontWeight.Bold))
                                    }
                                }
                            }
                            if (lead.supportingDocName.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = TimeboundGreenBg
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.Rounded.Description, contentDescription = null, tint = TimeboundGreen, modifier = Modifier.size(12.dp))
                                        Text("Doc", style = MaterialTheme.typography.labelSmall.copy(color = TimeboundGreen, fontWeight = FontWeight.Bold))
                                    }
                                }
                            }
                        }
                    }

                    if (lead.extraLoadingStops.isNotEmpty()) {
                        Text("Extra Loading: ${lead.extraLoadingStops.joinToString(" • ")}", style = MaterialTheme.typography.labelSmall, color = TimeboundGreen)
                    }
                    if (lead.extraUnloadingStops.isNotEmpty()) {
                        Text("Extra Unloading: ${lead.extraUnloadingStops.joinToString(" • ")}", style = MaterialTheme.typography.labelSmall, color = TimeboundRed)
                    }

                    HorizontalDivider(color = TimeboundBorder)

                    if (lead.rateVisible && lead.sharedTotalAmount != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TimeboundCanvas,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Approved Quotation", style = MaterialTheme.typography.labelLarge.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold))
                                    Text(
                                        formatInr(lead.sharedTotalAmount),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold,
                                            color = TimeboundNavy
                                        )
                                    )
                                }
                                Text(
                                    "Freight ${formatInr(lead.sharedFreightRate ?: 0.0)} + Additional ${formatInr(lead.sharedAdditionalCharges ?: 0.0)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TimeboundTextSecondary
                                )
                                if (!lead.sharedValidUntil.isNullOrBlank()) {
                                    Text("Valid until: ${lead.sharedValidUntil}", style = MaterialTheme.typography.labelSmall, color = TimeboundTextSecondary)
                                }
                                if (!lead.sharedRemarks.isNullOrBlank()) {
                                    Text("Remarks: ${lead.sharedRemarks}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        if (lead.canRespond) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        errorMsg = null
                                        responseNote = ""
                                        pendingAction = lead to VendorQuoteResponse.ACCEPTED
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundGreen),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("vendor_accept_quote_${lead.bookingRef}")
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Accept", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                if (settings.negotiationEnabled) {
                                    OutlinedButton(
                                        onClick = {
                                            errorMsg = null
                                            responseNote = ""
                                            pendingAction = lead to VendorQuoteResponse.NEGOTIATION_REQUESTED
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("vendor_negotiate_quote_${lead.bookingRef}")
                                    ) {
                                        Icon(Icons.Rounded.Handshake, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Negotiate", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        errorMsg = null
                                        responseNote = ""
                                        pendingAction = lead to VendorQuoteResponse.REJECTED
                                    },
                                    border = BorderStroke(1.dp, TimeboundRed.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(0.9f).height(48.dp).testTag("vendor_reject_quote_${lead.bookingRef}")
                                ) {
                                    Text("Reject", color = TimeboundRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        } else if (lead.vendorResponseStatus != VendorQuoteResponse.NONE) {
                            Text(
                                "Your response: ${VendorQuoteResponse.label(lead.vendorResponseStatus)}${lead.vendorResponseNote.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TimeboundTextSecondary
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = TimeboundAmber, modifier = Modifier.size(18.dp))
                            Column {
                                Text(
                                    "Rate Pending — Supply Team Review",
                                    style = MaterialTheme.typography.labelLarge.copy(color = TimeboundAmber, fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    "You will receive the final approved quotation once shared by our team.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TimeboundTextMuted
                                )
                            }
                        }
                    }
                    Text(
                        "Submitted ${formatTimestamp(lead.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TimeboundTextMuted
                    )
                }
            }
        }
    }

    if (pendingAction != null) {
        val (lead, actionType) = pendingAction!!
        val title = when (actionType) {
            VendorQuoteResponse.ACCEPTED -> "Accept Quotation?"
            VendorQuoteResponse.REJECTED -> "Reject Quotation?"
            else -> "Request Negotiation"
        }
        val requiresNote = actionType != VendorQuoteResponse.ACCEPTED
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text(title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${lead.bookingRef} • ${lead.sharedTotalAmount?.let { formatInr(it) } ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = responseNote,
                        onValueChange = { responseNote = it },
                        label = { Text(if (requiresNote) "Reason / counter-rate notes *" else "Optional note for dispatch") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("vendor_response_note_input")
                    )
                    if (errorMsg != null) {
                        Text(errorMsg!!, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val currentUser = user ?: return@Button
                        scope.launch {
                            viewModel.repository.ftlEngine.respondToSharedQuote(
                                leadId = lead.id,
                                vendorUserId = currentUser.id,
                                vendorName = currentUser.fullName,
                                response = actionType,
                                note = responseNote
                            ).onSuccess {
                                pendingAction = null
                                viewModel.showMessage(
                                    when (actionType) {
                                        VendorQuoteResponse.ACCEPTED -> "Order confirmed! Supply Team will assign your truck."
                                        VendorQuoteResponse.REJECTED -> "Quotation rejected. Supply Team notified."
                                        else -> "Negotiation request sent to Supply Team."
                                    }
                                )
                            }.onFailure { errorMsg = it.message }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (actionType == VendorQuoteResponse.REJECTED) TimeboundRed else TimeboundGreen
                    ),
                    modifier = Modifier.testTag("vendor_confirm_response_btn")
                ) {
                    Text("Submit", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingAction = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun VendorOrderProgressTracker(leadStatus: String) {
    val activeStep = when (leadStatus) {
        FtlLeadStatus.NEW_LEAD -> 0
        FtlLeadStatus.SELLER_ASSIGNED,
        FtlLeadStatus.SELLER_ACCEPTED,
        FtlLeadStatus.SELLER_REJECTED -> 1
        FtlLeadStatus.RATE_PENDING,
        FtlLeadStatus.SUPPLY_REVIEW,
        FtlLeadStatus.RATE_ENTERED,
        FtlLeadStatus.PENDING_APPROVAL,
        FtlLeadStatus.RATE_FINALISED -> 2
        FtlLeadStatus.RATE_SHARED,
        FtlLeadStatus.NEGOTIATION -> 3
        FtlLeadStatus.ORDER_CONFIRMED,
        FtlLeadStatus.TRUCK_ASSIGNED -> 4
        FtlLeadStatus.PICKUP,
        FtlLeadStatus.IN_TRANSIT -> 5
        FtlLeadStatus.DELIVERED,
        FtlLeadStatus.POD_SUBMITTED,
        FtlLeadStatus.ORDER_COMPLETED -> 6
        else -> 0
    }
    val labels = listOf("Booked", "Assigned", "Rate", "Quote", "Confirmed", "Transit", "Done")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            labels.forEachIndexed { index, _ ->
                val done = index < activeStep
                val current = index == activeStep
                Box(
                    modifier = Modifier
                        .size(if (current) 12.dp else 9.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                done -> TimeboundGreen
                                current -> TimeboundBlueDeep
                                else -> TimeboundBorder
                            }
                        )
                )
                if (index < labels.lastIndex) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.5.dp)
                            .background(if (index < activeStep) TimeboundGreen else TimeboundBorder)
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labels.forEachIndexed { index, label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        color = when {
                            index < activeStep -> TimeboundGreen
                            index == activeStep -> TimeboundBlueDeep
                            else -> TimeboundTextMuted
                        },
                        fontWeight = if (index == activeStep) FontWeight.Bold else FontWeight.Normal
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

