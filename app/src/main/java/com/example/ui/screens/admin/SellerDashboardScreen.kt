package com.example.ui.screens.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.FtlLeadEntity
import com.example.data.model.FtlLeadStatus
import com.example.data.model.FtlScheduleUtils
import com.example.data.model.RateStatus
import com.example.data.model.SellerResponseStatus
import com.example.ui.MainViewModel
import com.example.ui.components.FtlLeadStatusBadge
import com.example.ui.components.RateStatusBadge
import com.example.ui.components.TimeboundLogo
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TimeboundAmber
import com.example.ui.theme.TimeboundAmberBg
import com.example.ui.theme.TimeboundBlueDeep
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundCanvas
import com.example.ui.theme.TimeboundGreen
import com.example.ui.theme.TimeboundGreenBg
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundRedBg
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.launch

/**
 * Dedicated Module 3 Seller Dashboard.
 * Strictly scoped to leads assigned to the authenticated Seller (ZERO access to unassigned leads,
 * other sellers' leads, or Supply Team internal rate sheets).
 */
@Composable
fun SellerDashboardScreen(
    viewModel: MainViewModel,
    onOpenLiveTrips: () -> Unit = {},
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val assignedLeads by viewModel.myAssignedSellerLeads.collectAsStateWithLifecycle()

    val sellerId = user?.id ?: 0L
    val sellerName = user?.fullName ?: "Seller"
    val employeeId = user?.employeeId?.ifBlank { "EMP-$sellerId" } ?: "EMP"

    var selectedFilter by remember { mutableStateOf("ALL") }
    var rejectTarget by remember { mutableStateOf<FtlLeadEntity?>(null) }
    var supplyTarget by remember { mutableStateOf<FtlLeadEntity?>(null) }
    var progressTarget by remember { mutableStateOf<FtlLeadEntity?>(null) }
    var confirmTarget by remember { mutableStateOf<FtlLeadEntity?>(null) }
    var historyTarget by remember { mutableStateOf<FtlLeadEntity?>(null) }

    val pendingAcceptCount = assignedLeads.count { it.sellerResponseStatus == SellerResponseStatus.PENDING }
    val acceptedCount = assignedLeads.count { it.sellerResponseStatus == SellerResponseStatus.ACCEPTED }
    val ratePendingCount = assignedLeads.count { it.rateStatus == RateStatus.RATE_PENDING && it.leadStatus != FtlLeadStatus.CANCELLED }
    val confirmedCount = assignedLeads.count { it.leadStatus in FtlLeadStatus.CONFIRMED_AND_ACTIVE }

    val filtered = remember(assignedLeads, selectedFilter) {
        when (selectedFilter) {
            "PENDING" -> assignedLeads.filter { it.sellerResponseStatus == SellerResponseStatus.PENDING }
            "ACCEPTED" -> assignedLeads.filter { it.sellerResponseStatus == SellerResponseStatus.ACCEPTED && it.leadStatus !in FtlLeadStatus.CONFIRMED_AND_ACTIVE }
            "RATE_SHARED" -> assignedLeads.filter { it.rateStatus == RateStatus.RATE_SHARED }
            "CONFIRMED" -> assignedLeads.filter { it.leadStatus in FtlLeadStatus.CONFIRMED_AND_ACTIVE }
            else -> assignedLeads
        }
    }

    Scaffold(
        containerColor = TimeboundCanvas,
        topBar = {
            Surface(color = TimeboundNavy, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TimeboundLogo(height = 34.dp)
                        Column {
                            Text("Seller Desk", style = MaterialTheme.typography.titleMedium.copy(color = Color.White, fontWeight = FontWeight.Bold))
                            Text(
                                "$sellerName • $employeeId",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, color = Color(0xFF93C5FD))
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onOpenLiveTrips, modifier = Modifier.testTag("seller_open_live_trips_btn")) {
                            Icon(Icons.Rounded.LocalShipping, contentDescription = "Live Trips", tint = Color.White)
                        }
                        IconButton(onClick = onLogout, modifier = Modifier.testTag("seller_logout_btn")) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out", tint = Color.White)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SellerKpiCard("Assigned", "${assignedLeads.size}", TimeboundBlueDeep, Modifier.weight(1f))
                    SellerKpiCard("Awaiting", "$pendingAcceptCount", TimeboundAmber, Modifier.weight(1f))
                    SellerKpiCard("Accepted", "$acceptedCount", TimeboundGreen, Modifier.weight(1f))
                    SellerKpiCard("Confirmed", "$confirmedCount", TimeboundNavy, Modifier.weight(1f))
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, TimeboundBlueDeep.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Showing strictly leads assigned to you. Internal Supply Team rates remain restricted until approved and shared ($ratePendingCount awaiting Supply rate).",
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundNavy),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val chips = listOf(
                        "ALL" to "All (${assignedLeads.size})",
                        "PENDING" to "Accept Pending ($pendingAcceptCount)",
                        "ACCEPTED" to "Active ($acceptedCount)",
                        "RATE_SHARED" to "Quote Shared",
                        "CONFIRMED" to "Confirmed ($confirmedCount)"
                    )
                    items(chips) { (key, label) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { selectedFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = TimeboundWhite,
                        border = BorderStroke(1.dp, TimeboundBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("No assigned leads here", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = TimeboundInk))
                            Text(
                                "Leads assigned by the Owner/Admin will appear immediately on your Seller Desk.",
                                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                            )
                        }
                    }
                }
            }

            items(filtered, key = { it.id }) { lead ->
                SellerLeadCard(
                    lead = lead,
                    onAccept = {
                        scope.launch {
                            viewModel.repository.ftlEngine.sellerRespondToLead(
                                leadId = lead.id,
                                sellerUserId = sellerId,
                                sellerName = sellerName,
                                accept = true,
                                reason = "Accepted by $sellerName."
                            ).onSuccess {
                                viewModel.showMessage("Accepted ${lead.bookingRef}.")
                            }.onFailure {
                                viewModel.showMessage(it.message ?: "Failed to accept lead.")
                            }
                        }
                    },
                    onReject = { rejectTarget = lead },
                    onCallVendor = {
                        val phone = lead.pickupContactMobile.ifBlank { lead.deliveryContactMobile }
                        if (phone.isNotBlank()) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                            }.onFailure {
                                viewModel.showMessage("Contact: $phone")
                            }
                        } else {
                            viewModel.showMessage("No vendor mobile attached.")
                        }
                    },
                    onSendToSupply = { supplyTarget = lead },
                    onUpdateProgress = { progressTarget = lead },
                    onConfirmBooking = { confirmTarget = lead },
                    onViewHistory = { historyTarget = lead }
                )
            }
        }
    }

    // Reject Lead Dialog (Mandatory Reason)
    rejectTarget?.let { lead ->
        var reason by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Reject Lead ${lead.bookingRef}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "A rejection reason is mandatory. The Owner/Admin will be notified immediately to reassign.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it; err = null },
                        label = { Text("Mandatory Rejection Reason *") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("seller_reject_reason_input")
                    )
                    if (err != null) Text(err!!, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (reason.trim().length < 4) {
                            err = "Enter at least 4 characters explaining why."
                            return@Button
                        }
                        scope.launch {
                            viewModel.repository.ftlEngine.sellerRespondToLead(
                                leadId = lead.id,
                                sellerUserId = sellerId,
                                sellerName = sellerName,
                                accept = false,
                                reason = reason.trim()
                            ).onSuccess {
                                viewModel.showMessage("Lead rejected & Owner notified for reassignment.")
                                rejectTarget = null
                            }.onFailure { err = it.message }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundRed),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("seller_confirm_reject_btn")
                ) { Text("Reject Lead", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text("Cancel") } }
        )
    }

    // Coordinate with Supply Team Dialog
    supplyTarget?.let { lead ->
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { supplyTarget = null },
            title = { Text("Coordinate with Supply Team") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Forward ${lead.bookingRef} (${lead.originCity} → ${lead.destCity}) to Supply Team for manual rate calculation.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Coordination Note") },
                        placeholder = { Text("e.g. Vendor needs closed container + tarpaulin") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("seller_supply_note_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            viewModel.repository.ftlEngine.sellerSendToSupplyTeam(
                                leadId = lead.id,
                                sellerUserId = sellerId,
                                sellerName = sellerName,
                                coordinationNote = note.trim()
                            ).onSuccess {
                                viewModel.showMessage("Sent to Supply Team for manual rate.")
                                supplyTarget = null
                            }.onFailure { viewModel.showMessage(it.message ?: "Failed") }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("seller_confirm_supply_btn")
                ) { Text("Notify Supply Team", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { supplyTarget = null }) { Text("Cancel") } }
        )
    }

    // Progress Update Dialog
    progressTarget?.let { lead ->
        var note by remember { mutableStateOf(lead.sellerProgressNote) }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { progressTarget = null },
            title = { Text("Update Progress • ${lead.bookingRef}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it; err = null },
                        label = { Text("Progress / Vendor Follow-up Note *") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("seller_progress_input")
                    )
                    if (err != null) Text(err!!, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            viewModel.repository.ftlEngine.sellerUpdateProgress(
                                leadId = lead.id,
                                sellerUserId = sellerId,
                                sellerName = sellerName,
                                progressNote = note.trim(),
                                confirmBooking = false
                            ).onSuccess {
                                viewModel.showMessage("Progress saved.")
                                progressTarget = null
                            }.onFailure { err = it.message }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("seller_save_progress_btn")
                ) { Text("Save Update", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { progressTarget = null }) { Text("Cancel") } }
        )
    }

    // Confirm Booking Dialog
    confirmTarget?.let { lead ->
        var note by remember { mutableStateOf("Vendor confirmed approved quotation verbally/written.") }
        AlertDialog(
            onDismissRequest = { confirmTarget = null },
            title = { Text("Submit Booking Confirmation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Confirm ${lead.bookingRef} after Supply Team has shared the approved rate.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Confirmation Note *") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            viewModel.repository.ftlEngine.sellerUpdateProgress(
                                leadId = lead.id,
                                sellerUserId = sellerId,
                                sellerName = sellerName,
                                progressNote = note.trim(),
                                confirmBooking = true
                            ).onSuccess {
                                viewModel.showMessage("Booking ${lead.bookingRef} confirmed!")
                                confirmTarget = null
                            }.onFailure { viewModel.showMessage(it.message ?: "Cannot confirm yet.") }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundGreen),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Confirm Order", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmTarget = null }) { Text("Cancel") } }
        )
    }

    // History Dialog
    historyTarget?.let { lead ->
        val history by remember(lead.id) { viewModel.observeAssignmentHistory(lead.id) }
            .collectAsStateWithLifecycle(initialValue = emptyList())
        AlertDialog(
            onDismissRequest = { historyTarget = null },
            title = { Text("History • ${lead.bookingRef}") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (history.isEmpty()) {
                        Text("No assignment events logged yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        history.forEach { ev ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = TimeboundCanvas,
                                border = BorderStroke(1.dp, TimeboundBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(ev.eventType.replace("_", " "), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, color = TimeboundNavy))
                                    Text("By ${ev.actorName} (${ev.actorRole}) • ${formatTimestamp(ev.createdAt)}", style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary))
                                    if (ev.reason.isNotBlank()) Text(ev.reason, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { historyTarget = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun SellerKpiCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TimeboundWhite,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono, color = accent, fontWeight = FontWeight.Bold))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary))
        }
    }
}

@Composable
private fun SellerLeadCard(
    lead: FtlLeadEntity,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onCallVendor: () -> Unit,
    onSendToSupply: () -> Unit,
    onUpdateProgress: () -> Unit,
    onConfirmBooking: () -> Unit,
    onViewHistory: () -> Unit
) {
    val isPending = lead.sellerResponseStatus == SellerResponseStatus.PENDING
    val isRejected = lead.sellerResponseStatus == SellerResponseStatus.REJECTED
    val isAccepted = lead.sellerResponseStatus == SellerResponseStatus.ACCEPTED

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = TimeboundWhite,
        border = BorderStroke(1.dp, if (isPending) TimeboundAmber else TimeboundBorder),
        modifier = Modifier.fillMaxWidth().testTag("seller_lead_card_${lead.bookingRef}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(lead.bookingRef, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, color = TimeboundNavy))
                    Text(
                        "${lead.vendorName.ifBlank { "Vendor" }}${lead.vendorCompany.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""}",
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                    )
                }
                FtlLeadStatusBadge(lead.leadStatus)
            }

            Text(
                "${lead.originCity} → ${lead.destCity} (${lead.distanceKm} km)",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, color = TimeboundInk)
            )
            Text(
                "${lead.numberOfVehicles}x ${lead.vehicleTypeName} • ${lead.goodsName}${lead.quantityDescription.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""}",
                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
            )

            // Distinct Pickup & Delivery Schedules
            Surface(shape = RoundedCornerShape(10.dp), color = TimeboundCanvas, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = TimeboundGreen, modifier = Modifier.size(16.dp))
                        Text(
                            "Pickup: ${FtlScheduleUtils.formatDisplayDateTime(lead.pickupDate, lead.pickupTime).ifBlank { lead.preferredLoadingDate }}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = TimeboundRed, modifier = Modifier.size(16.dp))
                        Text(
                            "Delivery: ${FtlScheduleUtils.formatDisplayDateTime(lead.deliveryDate, lead.deliveryTime).ifBlank { "Pending" }}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    if (lead.assignedAt != null) {
                        Text(
                            "Assigned by ${lead.assignedByName ?: "Owner"} • ${formatTimestamp(lead.assignedAt)}",
                            style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextMuted)
                        )
                    }
                }
            }

            if (lead.sellerProgressNote.isNotBlank()) {
                Surface(shape = RoundedCornerShape(8.dp), color = TimeboundGreenBg, modifier = Modifier.fillMaxWidth()) {
                    Text("Progress: ${lead.sellerProgressNote}", style = MaterialTheme.typography.labelSmall.copy(color = TimeboundGreen), modifier = Modifier.padding(8.dp))
                }
            }
            if (isRejected && lead.sellerResponseNote.isNotBlank()) {
                Surface(shape = RoundedCornerShape(8.dp), color = TimeboundRedBg, modifier = Modifier.fillMaxWidth()) {
                    Text("Rejection Reason: ${lead.sellerResponseNote}", style = MaterialTheme.typography.labelSmall.copy(color = TimeboundRed), modifier = Modifier.padding(8.dp))
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RateStatusBadge(lead.rateStatus)
                if (lead.supportingDocName.isNotBlank()) {
                    Text("Doc: ${lead.supportingDocName}", style = MaterialTheme.typography.labelSmall.copy(color = TimeboundBlueDeep))
                }
            }

            HorizontalDivider(color = TimeboundBorder)

            // Primary Seller Actions (48dp touch targets)
            if (isPending) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAccept,
                        colors = ButtonDefaults.buttonColors(containerColor = TimeboundGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("seller_accept_btn_${lead.bookingRef}")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Accept", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onReject,
                        border = BorderStroke(1.dp, TimeboundRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("seller_reject_btn_${lead.bookingRef}")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = TimeboundRed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reject", color = TimeboundRed, fontWeight = FontWeight.Bold)
                    }
                }
            } else if (isAccepted && lead.leadStatus != FtlLeadStatus.CANCELLED) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onCallVendor,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Call")
                    }
                    Button(
                        onClick = onSendToSupply,
                        colors = ButtonDefaults.buttonColors(containerColor = TimeboundBlueDeep),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.3f).heightIn(min = 48.dp).testTag("seller_send_supply_btn_${lead.bookingRef}")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Supply Team", maxLines = 1)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onUpdateProgress,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Progress")
                    }
                    if (lead.rateStatus == RateStatus.RATE_SHARED && lead.leadStatus == FtlLeadStatus.RATE_SHARED &&
                        lead.vendorResponseStatus == com.example.data.model.VendorQuoteResponse.NONE) {
                        Button(
                            onClick = onConfirmBooking,
                            colors = ButtonDefaults.buttonColors(containerColor = TimeboundGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1.2f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Confirm", maxLines = 1)
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onViewHistory, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Assignment & History")
                }
            }
        }
    }
}
