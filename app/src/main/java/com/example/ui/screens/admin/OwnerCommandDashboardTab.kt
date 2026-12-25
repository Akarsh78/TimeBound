package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.FtlLeadEntity
import com.example.data.model.FtlLeadStatus
import com.example.data.model.FtlScheduleUtils
import com.example.data.model.RateStatus
import com.example.data.model.SellerPerformanceRow
import com.example.data.model.SellerResponseStatus
import com.example.ui.MainViewModel
import com.example.ui.components.FtlLeadStatusBadge
import com.example.ui.components.RateStatusBadge
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TimeboundAmber
import com.example.ui.theme.TimeboundAmberBg
import com.example.ui.theme.TimeboundBlueDeep
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundCanvas
import com.example.ui.theme.TimeboundGreen
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundRedBg
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.launch

/**
 * Module 5: Owner/Admin Command Center.
 * Displays 11 KPI overview metrics, Seller Performance & Accountability tracking,
 * and clickable booking management with immediate Seller assignment & reassignment.
 */
@Composable
fun OwnerCommandDashboardTab(
    viewModel: MainViewModel,
    actorUserId: Long,
    actorName: String,
    actorRole: String,
    onOpenLeadDetail: (FtlLeadEntity) -> Unit
) {
    val scope = rememberCoroutineScope()
    val metrics by viewModel.ftlOwnerMetrics.collectAsStateWithLifecycle()
    val allLeads by viewModel.allFtlLeads.collectAsStateWithLifecycle()
    val activeSellers by viewModel.activeSellers.collectAsStateWithLifecycle()
    val performanceRows by viewModel.sellerPerformanceRows.collectAsStateWithLifecycle()

    var activeFilter by remember { mutableStateOf("ALL") }
    var assignTarget by remember { mutableStateOf<FtlLeadEntity?>(null) }

    val filteredLeads = remember(allLeads, activeFilter) {
        when (activeFilter) {
            "UNASSIGNED" -> allLeads.filter { (it.assignedSellerUserId == null || it.leadStatus == FtlLeadStatus.NEW_LEAD) && it.leadStatus != FtlLeadStatus.CANCELLED }
            "ASSIGNED" -> allLeads.filter { it.assignedSellerUserId != null && it.leadStatus != FtlLeadStatus.CANCELLED }
            "REJECTED" -> allLeads.filter { it.leadStatus == FtlLeadStatus.SELLER_REJECTED || it.sellerResponseStatus == SellerResponseStatus.REJECTED }
            "AWAITING_RATE" -> allLeads.filter { it.rateStatus in setOf(RateStatus.RATE_PENDING, RateStatus.RATE_REJECTED) && it.leadStatus != FtlLeadStatus.CANCELLED }
            "PENDING_APPROVAL" -> allLeads.filter { it.rateStatus == RateStatus.PENDING_APPROVAL && it.leadStatus != FtlLeadStatus.CANCELLED }
            "CONFIRMED" -> allLeads.filter { it.leadStatus in FtlLeadStatus.CONFIRMED_AND_ACTIVE }
            "CANCELLED" -> allLeads.filter { it.leadStatus == FtlLeadStatus.CANCELLED }
            "COMPLETED" -> allLeads.filter { it.leadStatus in FtlLeadStatus.COMPLETED_STATES }
            else -> allLeads
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    "Owner Command Center",
                    style = MaterialTheme.typography.titleLarge.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold)
                )
                Text(
                    "Live visibility over bookings, seller assignments, manual rate pipeline & deliveries.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                )
            }
        }

        // 11 KPI Overview Cards in scannable rows
        item {
            val kpis = listOf(
                Triple("Total", "${metrics.totalBookings}", TimeboundNavy),
                Triple("New Today", "${metrics.newBookingsToday}", TimeboundBlueDeep),
                Triple("Unassigned", "${metrics.unassignedLeads}", TimeboundAmber),
                Triple("Assigned", "${metrics.assignedLeads}", TimeboundBlueDeep),
                Triple("Seller Accepted", "${metrics.acceptedBySellers}", TimeboundGreen),
                Triple("Seller Rejected", "${metrics.rejectedBySellers}", TimeboundRed),
                Triple("Awaiting Rates", "${metrics.awaitingRates}", TimeboundAmber),
                Triple("Rate Approval", "${metrics.ratesAwaitingApproval}", TimeboundNavy),
                Triple("Confirmed", "${metrics.confirmedBookings}", TimeboundGreen),
                Triple("Cancelled", "${metrics.cancelledBookings}", TimeboundRed),
                Triple("Completed", "${metrics.completedDeliveries}", TimeboundGreen)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(kpis) { (label, count, color) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = TimeboundWhite,
                        border = BorderStroke(1.dp, color.copy(alpha = 0.25f)),
                        modifier = Modifier.testTag("owner_kpi_$label")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(count, style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono, color = color, fontWeight = FontWeight.Bold))
                            Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary))
                        }
                    }
                }
            }
        }

        // Seller Performance & Accountability
        item {
            Text(
                "Seller Performance & Accountability",
                style = MaterialTheme.typography.titleMedium.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        if (performanceRows.isEmpty()) {
            item {
                Text("No active sellers registered yet.", style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary))
            }
        } else {
            items(performanceRows, key = { it.sellerUserId }) { row ->
                SellerPerformanceCard(row)
            }
        }

        // Filter Chips for Booking Oversight
        item {
            Text(
                "All FTL Bookings & Assignment Queue",
                style = MaterialTheme.typography.titleMedium.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 6.dp)
            )
            Spacer(Modifier.height(6.dp))
            val filters = listOf(
                "ALL" to "All (${allLeads.size})",
                "UNASSIGNED" to "Unassigned (${metrics.unassignedLeads})",
                "REJECTED" to "Rejected (${metrics.rejectedBySellers})",
                "ASSIGNED" to "Assigned (${metrics.assignedLeads})",
                "AWAITING_RATE" to "Awaiting Rate (${metrics.awaitingRates})",
                "PENDING_APPROVAL" to "Approval (${metrics.ratesAwaitingApproval})",
                "CONFIRMED" to "Confirmed (${metrics.confirmedBookings})",
                "COMPLETED" to "Completed (${metrics.completedDeliveries})",
                "CANCELLED" to "Cancelled (${metrics.cancelledBookings})"
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters) { (key, label) ->
                    FilterChip(
                        selected = activeFilter == key,
                        onClick = { activeFilter = key },
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        if (filteredLeads.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = TimeboundWhite,
                    border = BorderStroke(1.dp, TimeboundBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "No bookings match this filter.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary),
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }

        items(filteredLeads, key = { it.id }) { lead ->
            OwnerBookingOverviewCard(
                lead = lead,
                onClick = { onOpenLeadDetail(lead) },
                onAssignClick = { assignTarget = lead }
            )
        }
    }

    assignTarget?.let { lead ->
        AssignSellerDialog(
            lead = lead,
            sellers = activeSellers,
            onDismiss = { assignTarget = null },
            onConfirmAssign = { seller, reason ->
                scope.launch {
                    viewModel.repository.ftlEngine.assignSeller(
                        leadId = lead.id,
                        sellerUserId = seller.id,
                        actorUserId = actorUserId,
                        actorName = actorName,
                        actorRole = actorRole,
                        reason = reason
                    ).onSuccess {
                        viewModel.showMessage("${lead.bookingRef} assigned to ${seller.fullName}.")
                        assignTarget = null
                    }.onFailure {
                        viewModel.showMessage(it.message ?: "Assignment failed.")
                    }
                }
            }
        )
    }
}

@Composable
private fun SellerPerformanceCard(row: SellerPerformanceRow) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TimeboundWhite,
        border = BorderStroke(1.dp, TimeboundBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Badge, contentDescription = null, tint = TimeboundBlueDeep, modifier = Modifier.size(20.dp))
                    Column {
                        Text(row.sellerName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = TimeboundInk))
                        Text(row.employeeId, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, color = TimeboundTextSecondary))
                    }
                }
                Surface(shape = RoundedCornerShape(999.dp), color = TimeboundCanvas) {
                    Text(
                        row.currentProgressSummary,
                        style = MaterialTheme.typography.labelSmall.copy(color = TimeboundNavy),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MiniStat("Assigned", "${row.assignedLeads}", TimeboundNavy)
                MiniStat("Accepted", "${row.acceptedLeads}", TimeboundGreen)
                MiniStat("Rejected", "${row.rejectedLeads}", TimeboundRed)
                MiniStat("Confirmed", "${row.confirmedBookings}", TimeboundBlueDeep)
                MiniStat("Pending", "${row.pendingLeads}", TimeboundAmber)
            }
            Text(
                "Latest Assigned: ${row.latestAssignedAt?.let { formatTimestamp(it) } ?: "—"} • Last Activity: ${row.lastActivityAt?.let { formatTimestamp(it) } ?: "—"}",
                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextMuted)
            )
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, color = color))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary))
    }
}

@Composable
private fun OwnerBookingOverviewCard(
    lead: FtlLeadEntity,
    onClick: () -> Unit,
    onAssignClick: () -> Unit
) {
    val isUnassigned = lead.assignedSellerUserId == null
    val isRejected = lead.leadStatus == FtlLeadStatus.SELLER_REJECTED

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = TimeboundWhite,
        border = BorderStroke(
            1.dp,
            when {
                isRejected -> TimeboundRed
                isUnassigned -> TimeboundAmber
                else -> TimeboundBorder
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("owner_lead_card_${lead.bookingRef}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(lead.bookingRef, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, color = TimeboundNavy))
                    Text(
                        "${lead.vendorName.ifBlank { "Vendor" }}${lead.vendorCompany.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""}",
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                    )
                }
                FtlLeadStatusBadge(lead.leadStatus)
            }

            Text("${lead.originCity} → ${lead.destCity} • ${lead.numberOfVehicles}x ${lead.vehicleTypeName}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, color = TimeboundInk))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = TimeboundGreen, modifier = Modifier.size(15.dp))
                Text(
                    "Pickup: ${FtlScheduleUtils.formatDisplayDateTime(lead.pickupDate, lead.pickupTime).ifBlank { lead.preferredLoadingDate }} • Delivery: ${FtlScheduleUtils.formatDisplayDateTime(lead.deliveryDate, lead.deliveryTime).ifBlank { "Pending" }}",
                    style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary)
                )
            }

            // Assignment Banner
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = when {
                    isRejected -> TimeboundRedBg
                    isUnassigned -> TimeboundAmberBg
                    else -> TimeboundCanvas
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        when {
                            isRejected -> "Seller Rejected: ${lead.assignedSellerName ?: "Unknown"} — Reassignment Required"
                            isUnassigned -> "Unassigned Lead — Assign an active Seller"
                            else -> "Seller: ${lead.assignedSellerName} (${lead.assignedSellerEmployeeId.orEmpty()}) • ${SellerResponseStatus.label(lead.sellerResponseStatus)}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isRejected -> TimeboundRed
                                isUnassigned -> TimeboundAmber
                                else -> TimeboundInk
                            }
                        )
                    )
                    if (!isUnassigned && lead.assignedAt != null) {
                        Text(
                            "Assigned by ${lead.assignedByName ?: "Owner"} • ${formatTimestamp(lead.assignedAt)}",
                            style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextMuted)
                        )
                    }
                    if (isRejected && lead.sellerResponseNote.isNotBlank()) {
                        Text("Reason: ${lead.sellerResponseNote}", style = MaterialTheme.typography.labelSmall.copy(color = TimeboundRed))
                    }
                }
            }

            HorizontalDivider(color = TimeboundBorder)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                RateStatusBadge(lead.rateStatus)
                if (lead.leadStatus != FtlLeadStatus.CANCELLED && lead.leadStatus != FtlLeadStatus.ORDER_COMPLETED) {
                    Button(
                        onClick = onAssignClick,
                        colors = ButtonDefaults.buttonColors(containerColor = if (isRejected || isUnassigned) TimeboundNavy else TimeboundBlueDeep),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("owner_assign_btn_${lead.bookingRef}")
                    ) {
                        Icon(
                            if (isUnassigned) Icons.Rounded.PersonAdd else Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isUnassigned) "Assign Seller" else "Reassign")
                    }
                }
            }
        }
    }
}
