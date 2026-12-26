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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.FtlLeadStatus
import com.example.data.model.RateStatus
import com.example.data.model.UserRole
import com.example.firebase.CloudFtlLead
import com.example.firebase.CloudFtlRateSettings
import com.example.firebase.CloudInternalRateRevision
import com.example.firebase.CloudRoleAssignment
import com.example.firebase.FtlRateRepository
import com.example.ui.components.FtlLeadStatusBadge
import com.example.ui.components.RateStatusBadge
import com.example.ui.components.formatInr
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TimeboundAmber
import com.example.ui.theme.TimeboundAmberBg
import com.example.ui.theme.TimeboundBlue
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
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val CLOUD_OPS_ROLES = setOf(
    UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.SUPPLY_TEAM, UserRole.OPERATIONS
)
private val CLOUD_SUPPLY_ROLES = setOf(
    UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.SUPPLY_TEAM
)
private val CLOUD_APPROVER_ROLES = setOf(
    UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN
)

@Composable
fun CloudFtlLeadsPanel(
    ftlRateRepository: FtlRateRepository,
    isWide: Boolean,
    onFeedback: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val uid = ftlRateRepository.currentUidOrNull()
    var cloudRole by remember(uid) { mutableStateOf<String?>(null) }
    var leads by remember(uid) { mutableStateOf<List<CloudFtlLead>>(emptyList()) }
    var roles by remember(uid) { mutableStateOf<List<CloudRoleAssignment>>(emptyList()) }
    var settings by remember { mutableStateOf(CloudFtlRateSettings(approvalRequired = true, negotiationEnabled = true)) }
    var loadError by remember(uid) { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") }
    var selectedLeadId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uid) {
        if (uid == null) {
            cloudRole = null
            loadError = "Sign in with Google to view live cloud bookings."
            return@LaunchedEffect
        }
        val resolved = ftlRateRepository.resolveEffectiveRole(uid)
        cloudRole = resolved
        if (resolved !in CLOUD_OPS_ROLES) {
            loadError = "Your Google account has role $resolved. Ask the Owner to grant SUPPLY_TEAM, OPERATIONS, or ADMIN access in Team Roles."
            return@LaunchedEffect
        }
        loadError = null
        launch {
            ftlRateRepository.observeAllLeads()
                .catch { e -> loadError = e.message ?: "Could not load cloud FTL leads." }
                .collect { leads = it }
        }
        launch {
            ftlRateRepository.observeRateSettings()
                .catch { /* defaults apply */ }
                .collect { settings = it }
        }
        if (resolved in CLOUD_APPROVER_ROLES) {
            launch {
                ftlRateRepository.observeAllRoles()
                    .catch { /* ignore if denied */ }
                    .collect { roles = it }
            }
        }
    }

    val filtered = remember(leads, searchQuery, selectedFilter) {
        val q = searchQuery.trim()
        leads.filter { lead ->
            val matchFilter = when (selectedFilter) {
                "AWAITING" -> lead.rateStatus in setOf(RateStatus.RATE_PENDING, RateStatus.RATE_REJECTED)
                "PENDING_APPROVAL" -> lead.rateStatus == RateStatus.PENDING_APPROVAL
                "FINALISED" -> lead.rateStatus == RateStatus.RATE_APPROVED
                "SHARED" -> lead.rateStatus == RateStatus.RATE_SHARED && lead.leadStatus == FtlLeadStatus.RATE_SHARED
                "NEGOTIATION" -> lead.leadStatus == FtlLeadStatus.NEGOTIATION
                "CONFIRMED" -> lead.leadStatus in FtlLeadStatus.CONFIRMED_AND_ACTIVE
                else -> true
            }
            val matchSearch = q.isEmpty() ||
                lead.bookingRef.contains(q, ignoreCase = true) ||
                lead.originCity.contains(q, ignoreCase = true) ||
                lead.destCity.contains(q, ignoreCase = true) ||
                lead.vendorName.contains(q, ignoreCase = true) ||
                lead.vendorCompany.contains(q, ignoreCase = true) ||
                lead.vehicleTypeName.contains(q, ignoreCase = true)
            matchFilter && matchSearch
        }
    }

    val selectedLead = remember(leads, selectedLeadId, filtered, isWide) {
        leads.firstOrNull { it.id == selectedLeadId }
            ?: if (isWide) filtered.firstOrNull() else null
    }
    val sellers = remember(roles) { roles.filter { it.role == UserRole.SELLER && it.active } }

    val listContent: @Composable (Modifier) -> Unit = { mod ->
        LazyColumn(
            modifier = mod,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "cloud_banner") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (loadError == null) TimeboundGreenBg else TimeboundRedBg,
                    border = BorderStroke(1.dp, (if (loadError == null) TimeboundGreen else TimeboundRed).copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (loadError == null) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (loadError == null) TimeboundGreen else TimeboundRed,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (loadError == null) "Live Cloud Sync Active (${cloudRole ?: "..."})" else "Cloud Sync Unavailable",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (loadError == null) TimeboundGreen else TimeboundRed,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = loadError ?: "Showing ${leads.size} live FTL bookings from all customer phones in real time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TimeboundInk
                            )
                        }
                    }
                }
            }

            if (loadError == null) {
                item(key = "cloud_search") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search booking ref, city, company, truck...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("cloud_ftl_search_input")
                    )
                }

                item(key = "cloud_chips") {
                    val chips = listOf(
                        "ALL" to "All (${leads.size})",
                        "AWAITING" to "Awaiting (${leads.count { it.rateStatus in setOf(RateStatus.RATE_PENDING, RateStatus.RATE_REJECTED) }})",
                        "PENDING_APPROVAL" to "Approval (${leads.count { it.rateStatus == RateStatus.PENDING_APPROVAL }})",
                        "FINALISED" to "Finalised (${leads.count { it.rateStatus == RateStatus.RATE_APPROVED }})",
                        "SHARED" to "Shared (${leads.count { it.rateStatus == RateStatus.RATE_SHARED && it.leadStatus == FtlLeadStatus.RATE_SHARED }})",
                        "NEGOTIATION" to "Negotiation (${leads.count { it.leadStatus == FtlLeadStatus.NEGOTIATION }})",
                        "CONFIRMED" to "Confirmed (${leads.count { it.leadStatus in FtlLeadStatus.CONFIRMED_AND_ACTIVE }})"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(chips) { (key, label) ->
                            FilterChip(
                                selected = selectedFilter == key,
                                onClick = { selectedFilter = key },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.height(48.dp).testTag("cloud_ftl_filter_$key")
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "cloud_empty") {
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
                                Text("No cloud FTL leads yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "When a customer submits a Full Truck booking while signed in with Google, it appears here automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TimeboundTextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { lead ->
                        CloudLeadCard(
                            lead = lead,
                            isSelected = isWide && selectedLead?.id == lead.id,
                            onClick = { selectedLeadId = lead.id }
                        )
                    }
                }
            }
        }
    }

    if (isWide) {
        Row(modifier = Modifier.fillMaxSize()) {
            listContent(Modifier.weight(0.50f).fillMaxHeight().background(TimeboundCanvas))
            Box(modifier = Modifier.weight(0.50f).fillMaxHeight().background(TimeboundWhite)) {
                if (selectedLead != null && cloudRole in CLOUD_OPS_ROLES) {
                    CloudFtlLeadDetailPanel(
                        lead = selectedLead,
                        cloudRole = cloudRole.orEmpty(),
                        settings = settings,
                        sellers = sellers,
                        repo = ftlRateRepository,
                        onFeedback = onFeedback,
                        onClose = null
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Select a cloud FTL lead to review details and rates.", color = TimeboundTextSecondary)
                    }
                }
            }
        }
    } else {
        listContent(Modifier.fillMaxSize().background(TimeboundCanvas))
        val modalLead = selectedLeadId?.let { id -> leads.firstOrNull { it.id == id } }
        if (modalLead != null && cloudRole in CLOUD_OPS_ROLES) {
            Dialog(
                onDismissRequest = { selectedLeadId = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = TimeboundWhite) {
                    CloudFtlLeadDetailPanel(
                        lead = modalLead,
                        cloudRole = cloudRole.orEmpty(),
                        settings = settings,
                        sellers = sellers,
                        repo = ftlRateRepository,
                        onFeedback = onFeedback,
                        onClose = { selectedLeadId = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun CloudLeadCard(
    lead: CloudFtlLead,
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
            .testTag("cloud_lead_card_${lead.bookingRef}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(lead.bookingRef, style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono, color = TimeboundNavy, fontWeight = FontWeight.Bold))
                RateStatusBadge(lead.rateStatus)
            }
            Text("${lead.originCity} → ${lead.destCity} (${lead.distanceKm} km)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            Text(
                "${lead.vehicleTypeName} • ${lead.goodsName} • ${lead.vendorCompany.ifBlank { lead.vendorName.ifBlank { "Customer" } }}",
                style = MaterialTheme.typography.bodySmall,
                color = TimeboundTextSecondary
            )
            if (lead.pickupDate.isNotBlank()) {
                Text(
                    "Pickup: ${lead.pickupDate} ${lead.pickupTime}  •  Delivery: ${lead.deliveryDate} ${lead.deliveryTime}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TimeboundTextMuted
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                FtlLeadStatusBadge(lead.leadStatus)
                Text(
                    text = lead.sharedTotalAmount?.let { "Shared: ${formatInr(it)}" }
                        ?: if (lead.assignedSellerName.isNotBlank()) "Seller: ${lead.assignedSellerName}" else "Unassigned",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (lead.sharedTotalAmount != null) TimeboundBlueDeep else TimeboundTextMuted,
                        fontWeight = if (lead.sharedTotalAmount != null) FontWeight.Bold else FontWeight.Normal
                    )
                )
            }
        }
    }
}

@Composable
private fun CloudFtlLeadDetailPanel(
    lead: CloudFtlLead,
    cloudRole: String,
    settings: CloudFtlRateSettings,
    sellers: List<CloudRoleAssignment>,
    repo: FtlRateRepository,
    onFeedback: (String) -> Unit,
    onClose: (() -> Unit)?
) {
    val scope = rememberCoroutineScope()
    val canManageRates = cloudRole in CLOUD_SUPPLY_ROLES
    val isApprover = cloudRole in CLOUD_APPROVER_ROLES
    val canDirectApprove = !settings.approvalRequired && cloudRole == UserRole.SUPPLY_TEAM

    var revisions by remember(lead.id) { mutableStateOf<List<CloudInternalRateRevision>>(emptyList()) }
    var freightInput by remember(lead.id) { mutableStateOf("") }
    var extrasInput by remember(lead.id) { mutableStateOf("0") }
    var validUntilInput by remember(lead.id) {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 3) }
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time))
    }
    var publicRemarks by remember(lead.id) { mutableStateOf("") }
    var internalNotes by remember(lead.id) { mutableStateOf("") }
    var approvalRemarks by remember(lead.id) { mutableStateOf("") }
    var actionBusy by remember { mutableStateOf(false) }

    LaunchedEffect(lead.id, canManageRates) {
        if (canManageRates) {
            repo.observeInternalRates(lead.id)
                .catch { /* keep empty on permission error */ }
                .collect { list ->
                    revisions = list
                    val current = list.firstOrNull { it.currentRevision }
                    if (current != null && freightInput.isBlank()) {
                        freightInput = current.proposedFreightRate.toLong().toString()
                        extrasInput = current.additionalCharges.toLong().toString()
                        validUntilInput = current.validUntil
                        publicRemarks = current.quotationRemarks
                        internalNotes = current.internalNotes
                    }
                }
        }
    }

    val currentRev = revisions.firstOrNull { it.currentRevision }

    fun runAction(block: suspend () -> Result<Any?>, successMsg: String) {
        scope.launch {
            actionBusy = true
            block()
                .onSuccess { onFeedback(successMsg) }
                .onFailure { onFeedback(it.message ?: "Action failed.") }
            actionBusy = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onClose != null) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("cloud_lead_close_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TimeboundInk)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(lead.bookingRef, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, color = TimeboundNavy))
                Text("${lead.originCity} → ${lead.destCity} • ${lead.distanceKm} km", style = MaterialTheme.typography.bodySmall, color = TimeboundTextSecondary)
            }
            RateStatusBadge(lead.rateStatus)
        }

        Surface(shape = RoundedCornerShape(14.dp), color = TimeboundCanvas, border = BorderStroke(1.dp, TimeboundBorder), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Customer & Schedule", style = MaterialTheme.typography.labelLarge.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold))
                Text("${lead.vendorCompany.ifBlank { lead.vendorName }} • ${lead.vehicleTypeName} × ${lead.numberOfVehicles}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text("${lead.goodsName} • ${lead.weightTons} ton • ${lead.quantityDescription}", style = MaterialTheme.typography.bodySmall, color = TimeboundTextSecondary)
                if (lead.gstNumber.isNotBlank()) Text("GST: ${lead.gstNumber}", style = MaterialTheme.typography.bodySmall, color = TimeboundTextSecondary)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = TimeboundBorder)
                Text("Pickup: ${lead.pickupDate} ${lead.pickupTime} • ${lead.pickupContactName} (${lead.pickupContactMobile})", style = MaterialTheme.typography.bodySmall)
                if (lead.originAddress.isNotBlank()) Text(lead.originAddress, style = MaterialTheme.typography.labelSmall, color = TimeboundTextMuted)
                Text("Delivery: ${lead.deliveryDate} ${lead.deliveryTime} • ${lead.deliveryContactName} (${lead.deliveryContactMobile})", style = MaterialTheme.typography.bodySmall)
                if (lead.destAddress.isNotBlank()) Text(lead.destAddress, style = MaterialTheme.typography.labelSmall, color = TimeboundTextMuted)
                if (lead.extraLoadingStops.isNotEmpty()) Text("Extra Loading Stops: ${lead.extraLoadingStops.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = TimeboundTextSecondary)
                if (lead.extraUnloadingStops.isNotEmpty()) Text("Extra Unloading Stops: ${lead.extraUnloadingStops.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = TimeboundTextSecondary)
                if (lead.loadingInstructions.isNotBlank()) Text("Loading: ${lead.loadingInstructions}", style = MaterialTheme.typography.labelSmall, color = TimeboundTextSecondary)
                if (lead.unloadingInstructions.isNotBlank()) Text("Unloading: ${lead.unloadingInstructions}", style = MaterialTheme.typography.labelSmall, color = TimeboundTextSecondary)
                if (lead.specialRequirements.isNotBlank()) Text("Special Requirements: ${lead.specialRequirements}", style = MaterialTheme.typography.labelSmall, color = TimeboundTextSecondary)
                if (lead.additionalRemarks.isNotBlank()) Text("Remarks: ${lead.additionalRemarks}", style = MaterialTheme.typography.labelSmall, color = TimeboundTextSecondary)
            }
        }

        if (isApprover && sellers.isNotEmpty() && lead.leadStatus !in setOf(FtlLeadStatus.CANCELLED, FtlLeadStatus.ORDER_COMPLETED)) {
            Surface(shape = RoundedCornerShape(14.dp), color = TimeboundWhite, border = BorderStroke(1.dp, TimeboundBorder), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (lead.assignedSellerName.isNotBlank()) "Assigned Seller: ${lead.assignedSellerName} (${lead.sellerResponseStatus})" else "Assign Cloud Seller",
                        style = MaterialTheme.typography.labelLarge.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold)
                    )
                    sellers.forEach { seller ->
                        OutlinedButton(
                            enabled = !actionBusy,
                            onClick = {
                                runAction(
                                    block = {
                                        repo.assignSellerToLead(
                                            leadId = lead.id,
                                            sellerUid = seller.userId,
                                            sellerName = seller.displayName.ifBlank { seller.email },
                                            sellerEmployeeId = seller.employeeId,
                                            reason = "Assigned from Cloud Leads console"
                                        )
                                    },
                                    successMsg = "Assigned to ${seller.displayName.ifBlank { seller.email }}"
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Assign ${seller.displayName.ifBlank { seller.email }}")
                        }
                    }
                }
            }
        }

        if (canManageRates && lead.leadStatus != FtlLeadStatus.CANCELLED && lead.leadStatus !in FtlLeadStatus.CONFIRMED_AND_ACTIVE) {
            Surface(shape = RoundedCornerShape(14.dp), color = TimeboundWhite, border = BorderStroke(1.dp, TimeboundBorder), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Manual Rate Entry (Confidential)", style = MaterialTheme.typography.labelLarge.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold))
                    currentRev?.let {
                        Text(
                            "Current Rev #${it.revisionNumber}: ${formatInr(it.totalAmount)} • ${it.rateStatus.replace('_', ' ')}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TimeboundBlueDeep,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = freightInput,
                            onValueChange = { v -> freightInput = v.filter { it.isDigit() || it == '.' }.take(10) },
                            label = { Text("Freight Rate (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("cloud_rate_freight_input")
                        )
                        OutlinedTextField(
                            value = extrasInput,
                            onValueChange = { v -> extrasInput = v.filter { it.isDigit() || it == '.' }.take(9) },
                            label = { Text("Extras (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("cloud_rate_extras_input")
                        )
                    }
                    OutlinedTextField(
                        value = validUntilInput,
                        onValueChange = { validUntilInput = it.take(10) },
                        label = { Text("Valid Until (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = publicRemarks,
                        onValueChange = { publicRemarks = it.take(500) },
                        label = { Text("Customer Quotation Remarks") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = internalNotes,
                        onValueChange = { internalNotes = it.take(800) },
                        label = { Text("Internal Margin Notes (Hidden from Customer)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = !actionBusy && (freightInput.toDoubleOrNull() ?: 0.0) > 0.0,
                        onClick = {
                            runAction(
                                block = {
                                    repo.saveManualRate(
                                        leadId = lead.id,
                                        proposedFreightRate = freightInput.toDoubleOrNull() ?: 0.0,
                                        additionalCharges = extrasInput.toDoubleOrNull() ?: 0.0,
                                        vehicleType = lead.vehicleTypeName,
                                        origin = lead.originCity,
                                        destination = lead.destCity,
                                        validUntil = validUntilInput,
                                        quotationRemarks = publicRemarks,
                                        internalNotes = internalNotes
                                    )
                                },
                                successMsg = "Manual rate saved to cloud."
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cloud_save_rate_btn")
                    ) {
                        Text("Save Rate Revision", color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    if (currentRev != null && currentRev.rateStatus in setOf(RateStatus.RATE_ENTERED, RateStatus.RATE_REVISED)) {
                        OutlinedButton(
                            enabled = !actionBusy,
                            onClick = {
                                runAction(
                                    block = { repo.submitRateForApproval(lead.id, currentRev.id) },
                                    successMsg = "Rate submitted for approval."
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Submit for Approval")
                        }
                    }

                    if (currentRev != null && currentRev.rateStatus in setOf(RateStatus.PENDING_APPROVAL, RateStatus.RATE_ENTERED, RateStatus.RATE_REVISED) && (isApprover || canDirectApprove)) {
                        OutlinedTextField(
                            value = approvalRemarks,
                            onValueChange = { approvalRemarks = it.take(400) },
                            label = { Text("Approval / Rejection Remarks") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                enabled = !actionBusy,
                                onClick = {
                                    runAction(
                                        block = { repo.approveOrRejectRate(lead.id, currentRev.id, true, approvalRemarks) },
                                        successMsg = "Rate approved."
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = TimeboundGreen),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Approve", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            if (isApprover) {
                                OutlinedButton(
                                    enabled = !actionBusy,
                                    onClick = {
                                        runAction(
                                            block = { repo.approveOrRejectRate(lead.id, currentRev.id, false, approvalRemarks) },
                                            successMsg = "Rate rejected."
                                        )
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Reject", color = TimeboundRed)
                                }
                            }
                        }
                    }

                    if (currentRev != null && currentRev.rateStatus == RateStatus.RATE_APPROVED) {
                        Button(
                            enabled = !actionBusy,
                            onClick = {
                                runAction(
                                    block = { repo.shareApprovedRate(lead.id, currentRev.id) },
                                    successMsg = "Approved quote shared with customer!"
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TimeboundBlueDeep),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cloud_share_rate_btn")
                        ) {
                            Text("Share Approved Quote with Customer", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        val nextStep = FtlLeadStatus.NEXT_FULFILLMENT_STEP[lead.leadStatus]
        if (nextStep != null) {
            Button(
                enabled = !actionBusy,
                onClick = {
                    runAction(
                        block = { repo.advanceFulfillmentStatus(lead.id, nextStep, "Updated from Cloud Leads console") },
                        successMsg = "Moved to ${FtlLeadStatus.label(nextStep)}"
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Mark ${FtlLeadStatus.label(nextStep)}", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
