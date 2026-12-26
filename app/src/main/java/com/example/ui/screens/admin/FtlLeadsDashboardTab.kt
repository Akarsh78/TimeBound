package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.FtlDashboardMetrics
import com.example.data.model.FtlLeadEntity
import com.example.data.model.FtlLeadStatus
import com.example.data.model.RateStatus
import com.example.data.model.UserRole
import com.example.firebase.FtlRateRepository
import com.example.ui.MainViewModel
import com.example.ui.components.FtlLeadStatusBadge
import com.example.ui.components.RateStatusBadge
import com.example.ui.components.formatInr
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TimeboundAmber
import com.example.ui.theme.TimeboundAmberBg
import com.example.ui.theme.TimeboundBlue
import com.example.ui.theme.TimeboundBlueDeep
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundCanvas
import com.example.ui.theme.TimeboundGreen
import com.example.ui.theme.TimeboundGreenBg
import com.example.ui.theme.TimeboundIndigo
import com.example.ui.theme.TimeboundIndigoBg
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.launch

/**
 * Central Supply Team & Owner/Admin FTL Leads Dashboard.
 * Displays all 6 required KPIs, approval/negotiation governance toggles,
 * status filter chips, and split-pane (tablet) or modal (phone) rate editor.
 */
@Composable
fun FtlLeadsDashboardTab(
    viewModel: MainViewModel,
    actorName: String,
    actorRole: String,
    isWide: Boolean,
    ftlRateRepository: FtlRateRepository? = null
) {
    val scope = rememberCoroutineScope()
    var showCloudLeads by remember(ftlRateRepository) { mutableStateOf(ftlRateRepository != null) }
    val leads by viewModel.allFtlLeads.collectAsStateWithLifecycle()
    val settings by viewModel.ftlSettings.collectAsStateWithLifecycle()
    val metrics by viewModel.ftlDashboardMetrics.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") }
    var selectedLeadId by remember { mutableStateOf<Long?>(null) }

    val filteredLeads = remember(leads, searchQuery, selectedFilter) {
        leads.filter { lead ->
            val matchesFilter = when (selectedFilter) {
                "ALL" -> true
                "AWAITING" -> lead.rateStatus in setOf(RateStatus.RATE_PENDING, RateStatus.RATE_REJECTED)
                "PENDING_APPROVAL" -> lead.rateStatus == RateStatus.PENDING_APPROVAL
                "FINALISED" -> lead.rateStatus == RateStatus.RATE_APPROVED
                "SHARED" -> lead.rateStatus == RateStatus.RATE_SHARED && lead.leadStatus == FtlLeadStatus.RATE_SHARED
                "NEGOTIATION" -> lead.leadStatus == FtlLeadStatus.NEGOTIATION
                "CONFIRMED" -> lead.leadStatus in FtlLeadStatus.CONFIRMED_AND_ACTIVE
                else -> true
            }
            val q = searchQuery.trim()
            val matchesSearch = q.isEmpty() ||
                lead.bookingRef.contains(q, ignoreCase = true) ||
                lead.originCity.contains(q, ignoreCase = true) ||
                lead.destCity.contains(q, ignoreCase = true) ||
                lead.vendorName.contains(q, ignoreCase = true) ||
                lead.vehicleTypeName.contains(q, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    val selectedLead = remember(leads, selectedLeadId, filteredLeads, isWide) {
        leads.firstOrNull { it.id == selectedLeadId }
            ?: if (isWide) filteredLeads.firstOrNull() else null
    }

    val listContent: @Composable (Modifier) -> Unit = { mod ->
        LazyColumn(
            modifier = mod,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "kpi_grid") {
                FtlKpiGrid(metrics = metrics, onSelectFilter = { selectedFilter = it })
            }

            if (UserRole.isApprover(actorRole)) {
                item(key = "governance_toggles") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = TimeboundWhite,
                        border = BorderStroke(1.dp, TimeboundBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "FTL Rate Governance (Owner/Admin)",
                                style = MaterialTheme.typography.labelLarge.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Require Rate Approval", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("Supply Team rates must be approved before sharing", style = MaterialTheme.typography.labelSmall, color = TimeboundTextSecondary)
                                }
                                Switch(
                                    checked = settings.approvalRequired,
                                    onCheckedChange = { enabled ->
                                        scope.launch {
                                            viewModel.repository.ftlEngine.updateRateSettings(
                                                actorName = actorName,
                                                actorRole = actorRole,
                                                approvalRequired = enabled,
                                                negotiationEnabled = settings.negotiationEnabled
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("ftl_toggle_approval")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Allow Vendor Negotiation", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("Vendors can request negotiation on shared quotations", style = MaterialTheme.typography.labelSmall, color = TimeboundTextSecondary)
                                }
                                Switch(
                                    checked = settings.negotiationEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch {
                                            viewModel.repository.ftlEngine.updateRateSettings(
                                                actorName = actorName,
                                                actorRole = actorRole,
                                                approvalRequired = settings.approvalRequired,
                                                negotiationEnabled = enabled
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("ftl_toggle_negotiation")
                                )
                            }
                        }
                    }
                }
            }

            item(key = "search_bar") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search lead ref, city, vendor, truck...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("ftl_leads_search_input")
                )
            }

            item(key = "filter_chips") {
                val chips = listOf(
                    "ALL" to "All (${leads.size})",
                    "AWAITING" to "Awaiting (${metrics.awaitingRates})",
                    "PENDING_APPROVAL" to "Approval (${metrics.pendingApproval})",
                    "FINALISED" to "Finalised (${metrics.ratesFinalised})",
                    "SHARED" to "Shared (${metrics.quotationsShared})",
                    "NEGOTIATION" to "Negotiation (${metrics.negotiationsInProgress})",
                    "CONFIRMED" to "Confirmed (${metrics.confirmedOrders})"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(chips) { (key, label) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { selectedFilter = key },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.height(48.dp).testTag("ftl_filter_$key")
                        )
                    }
                }
            }

            if (filteredLeads.isEmpty()) {
                item(key = "empty_state") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = TimeboundWhite,
                        border = BorderStroke(1.dp, TimeboundBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = TimeboundBlue, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(10.dp))
                            Text("No FTL leads in this view", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "New Full Truck requirements submitted by vendors will appear here with Rate Pending status.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TimeboundTextSecondary
                            )
                        }
                    }
                }
            } else {
                items(filteredLeads, key = { it.id }) { lead ->
                    FtlLeadListCard(
                        lead = lead,
                        isSelected = isWide && selectedLead?.id == lead.id,
                        onClick = { selectedLeadId = lead.id }
                    )
                }
            }
        }
    }

    val sourceToggleBar: @Composable () -> Unit = {
        if (ftlRateRepository != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TimeboundWhite)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = showCloudLeads,
                    onClick = { showCloudLeads = true },
                    leadingIcon = { Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("Cloud Leads (Live)", maxLines = 1) },
                    modifier = Modifier.height(48.dp).testTag("ftl_source_cloud_chip")
                )
                FilterChip(
                    selected = !showCloudLeads,
                    onClick = { showCloudLeads = false },
                    leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("This Device (${leads.size})", maxLines = 1) },
                    modifier = Modifier.height(48.dp).testTag("ftl_source_local_chip")
                )
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        sourceToggleBar()
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (showCloudLeads && ftlRateRepository != null) {
                CloudFtlLeadsPanel(
                    ftlRateRepository = ftlRateRepository,
                    isWide = isWide,
                    onFeedback = { viewModel.showMessage(it) }
                )
            } else if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    listContent(Modifier.weight(0.52f).fillMaxHeight().background(TimeboundCanvas))
                    Box(
                        modifier = Modifier
                            .weight(0.48f)
                            .fillMaxHeight()
                            .background(TimeboundWhite)
                    ) {
                        if (selectedLead != null) {
                            FtlLeadRateDetailPanel(
                                lead = selectedLead,
                                settings = settings,
                                actorName = actorName,
                                actorRole = actorRole,
                                viewModel = viewModel
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Select an FTL lead to manage manual rates.", color = TimeboundTextSecondary)
                            }
                        }
                    }
                }
            } else {
                listContent(Modifier.fillMaxSize().background(TimeboundCanvas))
                if (selectedLeadId != null) {
                    val modalLead = leads.firstOrNull { it.id == selectedLeadId }
                    if (modalLead != null) {
                        Dialog(
                            onDismissRequest = { selectedLeadId = null },
                            properties = DialogProperties(usePlatformDefaultWidth = false)
                        ) {
                            Surface(modifier = Modifier.fillMaxSize(), color = TimeboundWhite) {
                                FtlLeadRateDetailPanel(
                                    lead = modalLead,
                                    settings = settings,
                                    actorName = actorName,
                                    actorRole = actorRole,
                                    viewModel = viewModel,
                                    onClose = { selectedLeadId = null }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FtlKpiGrid(
    metrics: FtlDashboardMetrics,
    onSelectFilter: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiMetricCard("Awaiting Rates", metrics.awaitingRates, TimeboundAmberBg, TimeboundAmber, Modifier.weight(1f)) { onSelectFilter("AWAITING") }
            KpiMetricCard("Pending Approval", metrics.pendingApproval, TimeboundIndigoBg, TimeboundIndigo, Modifier.weight(1f)) { onSelectFilter("PENDING_APPROVAL") }
            KpiMetricCard("Rates Finalised", metrics.ratesFinalised, TimeboundGreenBg, TimeboundGreen, Modifier.weight(1f)) { onSelectFilter("FINALISED") }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiMetricCard("Quotes Shared", metrics.quotationsShared, Color(0xFFE0F2FE), Color(0xFF0369A1), Modifier.weight(1f)) { onSelectFilter("SHARED") }
            KpiMetricCard("Negotiations", metrics.negotiationsInProgress, TimeboundAmberBg, Color(0xFFB45309), Modifier.weight(1f)) { onSelectFilter("NEGOTIATION") }
            KpiMetricCard("Confirmed FTL", metrics.confirmedOrders, TimeboundGreenBg, TimeboundGreen, Modifier.weight(1f)) { onSelectFilter("CONFIRMED") }
        }
    }
}

@Composable
private fun KpiMetricCard(
    label: String,
    count: Int,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Text(
                count.toString(),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    color = fg
                )
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundInk, fontSize = 11.sp),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FtlLeadListCard(
    lead: FtlLeadEntity,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = TimeboundWhite,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) TimeboundBlueDeep else TimeboundBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("ftl_lead_card_${lead.bookingRef}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(lead.bookingRef, style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono, color = TimeboundNavy, fontWeight = FontWeight.Bold))
                RateStatusBadge(lead.rateStatus)
            }
            Text("${lead.originCity} → ${lead.destCity} (${lead.distanceKm} km)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            Text("${lead.vehicleTypeName} • ${lead.goodsName} • ${lead.vendorName.ifBlank { "Vendor" }}", style = MaterialTheme.typography.bodySmall, color = TimeboundTextSecondary)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                FtlLeadStatusBadge(lead.leadStatus)
                Text(
                    text = lead.sharedTotalAmount?.let { "Shared: ${formatInr(it)}" } ?: formatTimestamp(lead.updatedAt),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (lead.sharedTotalAmount != null) TimeboundBlueDeep else TimeboundTextMuted,
                        fontWeight = if (lead.sharedTotalAmount != null) FontWeight.Bold else FontWeight.Normal
                    )
                )
            }
        }
    }
}
