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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ApplicationStatus
import com.example.data.model.AuditLogEntity
import com.example.data.model.CityEntity
import com.example.data.model.DriverApplicationSummary
import com.example.data.model.GoodsTypeEntity
import com.example.data.model.TripEntity
import com.example.data.model.VehicleTypeEntity
import com.example.ui.components.TruckThumbnail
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
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundRedBg
import com.example.ui.theme.TimeboundSkyBanner
import com.example.ui.theme.TimeboundSkyPill
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextPrimary
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite

@Composable
fun AdminOverviewTab(
    cities: List<CityEntity>,
    vehicles: List<VehicleTypeEntity>,
    goods: List<GoodsTypeEntity>,
    apps: List<DriverApplicationSummary>,
    trips: List<TripEntity>,
    logs: List<AuditLogEntity>,
    isWide: Boolean,
    onNavigateSection: (Int) -> Unit,
    onQuickAddCity: () -> Unit,
    onQuickAddVehicle: () -> Unit,
    onQuickAddGoods: () -> Unit
) {
    val activeCities = cities.count { it.isActive }
    val activeVehicles = vehicles.count { it.isActive }
    val restrictedGoods = goods.count { it.isRestricted }
    val pendingKyc = apps.count { it.application.status in setOf(ApplicationStatus.PENDING, ApplicationStatus.UNDER_REVIEW) }
    val approvedDrivers = apps.count { it.application.status == ApplicationStatus.APPROVED }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            val cards = listOf(
                KpiCardSpec("Active Cities", "$activeCities / ${cities.size}", Icons.Rounded.LocationCity, TimeboundBlueDeep, TimeboundSkyPill, 2),
                KpiCardSpec("Vehicle Types", "$activeVehicles / ${vehicles.size}", Icons.Rounded.LocalShipping, TimeboundNavy, Color(0xFFEEF2FF), 3),
                KpiCardSpec("Restricted Goods", "$restrictedGoods / ${goods.size}", Icons.Rounded.Category, TimeboundRed, TimeboundRedBg, 4),
                KpiCardSpec("Pending KYC", pendingKyc.toString(), Icons.Rounded.PendingActions, Color(0xFFB45309), TimeboundAmberBg, 1),
                KpiCardSpec("Approved Drivers", approvedDrivers.toString(), Icons.Rounded.VerifiedUser, TimeboundGreen, TimeboundGreenBg, 1),
                KpiCardSpec("Trips Logged", trips.size.toString(), Icons.Rounded.History, TimeboundBlueDeep, TimeboundSkyBanner.copy(alpha = 0.7f), 5)
            )
            if (isWide) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        cards.take(3).forEach { card ->
                            DashboardKpiCard(card, Modifier.weight(1f)) { onNavigateSection(card.targetTab) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        cards.drop(3).forEach { card ->
                            DashboardKpiCard(card, Modifier.weight(1f)) { onNavigateSection(card.targetTab) }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    cards.chunked(2).forEach { rowCards ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowCards.forEach { card ->
                                DashboardKpiCard(card, Modifier.weight(1f)) { onNavigateSection(card.targetTab) }
                            }
                            if (rowCards.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Quick Actions Bar
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = TimeboundWhite,
                border = BorderStroke(1.dp, TimeboundBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Quick Master Configuration",
                        style = MaterialTheme.typography.titleMedium.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            QuickActionButton("Add City", Icons.Rounded.LocationCity, onQuickAddCity)
                        }
                        item {
                            QuickActionButton("Add Vehicle", Icons.Rounded.LocalShipping, onQuickAddVehicle)
                        }
                        item {
                            QuickActionButton("Add Goods Rule", Icons.Rounded.Category, onQuickAddGoods)
                        }
                        item {
                            QuickActionButton("Review KYC ($pendingKyc)", Icons.Rounded.VerifiedUser) { onNavigateSection(1) }
                        }
                    }
                }
            }
        }

        // Split lower summary on wide screens
        if (isWide) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                    KycBreakdownCard(apps, Modifier.weight(1f))
                    RecentActivityCard(logs.take(6), Modifier.weight(1f)) { onNavigateSection(5) }
                }
            }
        } else {
            item { KycBreakdownCard(apps, Modifier.fillMaxWidth()) }
            item { RecentActivityCard(logs.take(6), Modifier.fillMaxWidth()) { onNavigateSection(5) } }
        }
    }
}

private data class KpiCardSpec(
    val label: String,
    val value: String,
    val icon: ImageVector,
    val tint: Color,
    val bg: Color,
    val targetTab: Int
)

@Composable
private fun DashboardKpiCard(spec: KpiCardSpec, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = TimeboundWhite,
        border = BorderStroke(1.dp, TimeboundBorder),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(spec.bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(spec.icon, contentDescription = spec.label, tint = spec.tint, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    spec.value,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        color = TimeboundInk
                    )
                )
                Text(
                    spec.label,
                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickActionButton(label: String, icon: ImageVector, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
        modifier = Modifier.height(48.dp)
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun KycBreakdownCard(apps: List<DriverApplicationSummary>, modifier: Modifier = Modifier) {
    val total = apps.size.coerceAtLeast(1)
    val statuses = listOf(
        Triple("Pending / Review", apps.count { it.application.status in setOf(ApplicationStatus.PENDING, ApplicationStatus.UNDER_REVIEW) }, TimeboundAmber),
        Triple("Approved", apps.count { it.application.status == ApplicationStatus.APPROVED }, TimeboundGreen),
        Triple("Resubmission", apps.count { it.application.status == ApplicationStatus.RESUBMISSION_REQUIRED }, TimeboundBlue),
        Triple("Rejected / Suspended", apps.count { it.application.status in setOf(ApplicationStatus.REJECTED, ApplicationStatus.SUSPENDED, ApplicationStatus.DEACTIVATED) }, TimeboundRed)
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = TimeboundWhite,
        border = BorderStroke(1.dp, TimeboundBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Driver KYC Pipeline (${apps.size})",
                style = MaterialTheme.typography.titleMedium.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold)
            )
            statuses.forEach { (label, count, color) ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextPrimary))
                        Text(
                            count.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono, color = color, fontWeight = FontWeight.Bold)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (count.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                        color = color,
                        trackColor = TimeboundCanvas,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentActivityCard(
    logs: List<AuditLogEntity>,
    modifier: Modifier = Modifier,
    onViewAll: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = TimeboundWhite,
        border = BorderStroke(1.dp, TimeboundBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Recent Audit Activity",
                    style = MaterialTheme.typography.titleMedium.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold)
                )
                Text(
                    "View all",
                    style = MaterialTheme.typography.labelLarge.copy(color = TimeboundBlueDeep),
                    modifier = Modifier
                        .clickable(onClick = onViewAll)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
            if (logs.isEmpty()) {
                Text("No audit entries yet.", style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary))
            } else {
                logs.forEach { log ->
                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.action, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, color = TimeboundNavy, fontWeight = FontWeight.Bold))
                            Text(log.entityRef, style = MaterialTheme.typography.labelSmall.copy(color = TimeboundBlueDeep))
                        }
                        Text(log.details, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    HorizontalDivider(color = TimeboundBorder.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
fun AdminCitiesTab(
    cities: List<CityEntity>,
    isWide: Boolean,
    onEdit: (CityEntity) -> Unit,
    onToggleActive: (CityEntity) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }

    val filtered = remember(cities, search, filter) {
        cities.filter { c ->
            val matchFilter = when (filter) {
                "ACTIVE" -> c.isActive
                "INACTIVE" -> !c.isActive
                else -> true
            }
            val q = search.trim()
            val matchQ = q.isEmpty() || c.name.contains(q, true) || c.state.contains(q, true)
            matchFilter && matchQ
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AdminSearchFilterBar(
            query = search,
            onQueryChange = { search = it },
            placeholder = "Search city or state…",
            chips = listOf("ALL" to "All (${cities.size})", "ACTIVE" to "Active (${cities.count { it.isActive }})", "INACTIVE" to "Inactive (${cities.count { !it.isActive }})"),
            selectedChip = filter,
            onSelectChip = { filter = it },
            searchTag = "admin_city_search"
        )

        if (isWide) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TimeboundWhite,
                border = BorderStroke(1.dp, TimeboundBorder),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Column {
                    TableHeaderRow(listOf("City Name" to 1.6f, "State" to 1.2f, "Hub Distance" to 0.9f, "Status" to 0.9f, "Actions" to 0.9f))
                    LazyColumn(contentPadding = PaddingValues(bottom = 80.dp)) {
                        items(filtered, key = { it.id }) { city ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(city.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.6f))
                                Text(city.state, color = TimeboundTextSecondary, modifier = Modifier.weight(1.2f))
                                Text("${city.distanceFromHubKm} km", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono), modifier = Modifier.weight(0.9f))
                                Box(Modifier.weight(0.9f)) { ActivePill(city.isActive) }
                                Row(Modifier.weight(0.9f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                                    IconButton(onClick = { onEdit(city) }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${city.name}", tint = TimeboundBlueDeep)
                                    }
                                    Switch(checked = city.isActive, onCheckedChange = { onToggleActive(city) })
                                }
                            }
                            HorizontalDivider(color = TimeboundBorder.copy(alpha = 0.7f))
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { city ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = TimeboundWhite,
                        border = BorderStroke(1.dp, TimeboundBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(city.name, style = MaterialTheme.typography.titleMedium)
                                    ActivePill(city.isActive)
                                }
                                Text(
                                    "${city.state} • Hub Dist: ${city.distanceFromHubKm} km",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                                )
                            }
                            IconButton(onClick = { onEdit(city) }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit ${city.name}", tint = TimeboundBlueDeep)
                            }
                            Switch(checked = city.isActive, onCheckedChange = { onToggleActive(city) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminVehiclesTab(
    vehicles: List<VehicleTypeEntity>,
    isWide: Boolean,
    onEdit: (VehicleTypeEntity) -> Unit,
    onToggleActive: (VehicleTypeEntity) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }

    val filtered = remember(vehicles, search, filter) {
        vehicles.filter { v ->
            val matchFilter = when (filter) {
                "ACTIVE" -> v.isActive
                "INACTIVE" -> !v.isActive
                else -> true
            }
            val q = search.trim()
            val matchQ = q.isEmpty() || v.name.contains(q, true) || v.dimensions.contains(q, true) || v.bodyLength.contains(q, true)
            matchFilter && matchQ
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AdminSearchFilterBar(
            query = search,
            onQueryChange = { search = it },
            placeholder = "Search vehicle type, length or specs…",
            chips = listOf("ALL" to "All (${vehicles.size})", "ACTIVE" to "Active (${vehicles.count { it.isActive }})", "INACTIVE" to "Inactive (${vehicles.count { !it.isActive }})"),
            selectedChip = filter,
            onSelectChip = { filter = it },
            searchTag = "admin_vehicle_search"
        )

        if (isWide) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TimeboundWhite,
                border = BorderStroke(1.dp, TimeboundBorder),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Column {
                    TableHeaderRow(listOf("Vehicle" to 1.8f, "Capacity / Dims" to 1.2f, "Min Fare" to 0.8f, "Rate / km" to 0.8f, "Extra" to 0.7f, "Status" to 0.8f, "Actions" to 0.9f))
                    LazyColumn(contentPadding = PaddingValues(bottom = 80.dp)) {
                        items(filtered, key = { it.id }) { vt ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(Modifier.weight(1.8f), verticalAlignment = Alignment.CenterVertically) {
                                    TruckThumbnail(vt.imageKey, vt.name, Modifier.width(56.dp).height(40.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(vt.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(vt.bodyLength, style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary))
                                    }
                                }
                                Column(Modifier.weight(1.2f)) {
                                    Text("${vt.weightCapacityTons} tons", fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodySmall)
                                    Text(vt.dimensions, style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextMuted), maxLines = 1)
                                }
                                Text(formatInr(vt.minimumFare), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono), modifier = Modifier.weight(0.8f))
                                Text("₹${vt.perKmRate.toInt()}/km", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono), modifier = Modifier.weight(0.8f))
                                Text(formatInr(vt.additionalCharges), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono), modifier = Modifier.weight(0.7f))
                                Box(Modifier.weight(0.8f)) { ActivePill(vt.isActive) }
                                Row(Modifier.weight(0.9f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                                    IconButton(onClick = { onEdit(vt) }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${vt.name}", tint = TimeboundBlueDeep)
                                    }
                                    Switch(checked = vt.isActive, onCheckedChange = { onToggleActive(vt) })
                                }
                            }
                            HorizontalDivider(color = TimeboundBorder.copy(alpha = 0.7f))
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { vt ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = TimeboundWhite,
                        border = BorderStroke(1.dp, TimeboundBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            TruckThumbnail(vt.imageKey, vt.name, Modifier.width(64.dp).height(46.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(vt.name, style = MaterialTheme.typography.titleSmall.copy(color = TimeboundInk))
                                Text(
                                    "${vt.weightCapacityTons}t • ${vt.dimensions}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextMuted)
                                )
                                Text(
                                    "Min ${formatInr(vt.minimumFare)} + ₹${vt.perKmRate.toInt()}/km (+${formatInr(vt.additionalCharges)})",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                                )
                            }
                            IconButton(onClick = { onEdit(vt) }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit ${vt.name}", tint = TimeboundBlueDeep)
                            }
                            Switch(checked = vt.isActive, onCheckedChange = { onToggleActive(vt) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminGoodsTab(
    goodsList: List<GoodsTypeEntity>,
    isWide: Boolean,
    onEdit: (GoodsTypeEntity) -> Unit,
    onToggleActive: (GoodsTypeEntity) -> Unit,
    onToggleRestricted: (GoodsTypeEntity) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }

    val filtered = remember(goodsList, search, filter) {
        goodsList.filter { g ->
            val matchFilter = when (filter) {
                "ALLOWED" -> !g.isRestricted
                "RESTRICTED" -> g.isRestricted
                "INACTIVE" -> !g.isActive
                else -> true
            }
            val q = search.trim()
            val matchQ = q.isEmpty() || g.name.contains(q, true) || g.handlingInstructions.contains(q, true)
            matchFilter && matchQ
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AdminSearchFilterBar(
            query = search,
            onQueryChange = { search = it },
            placeholder = "Search goods category or handling note…",
            chips = listOf(
                "ALL" to "All (${goodsList.size})",
                "ALLOWED" to "Allowed (${goodsList.count { !it.isRestricted }})",
                "RESTRICTED" to "Restricted (${goodsList.count { it.isRestricted }})",
                "INACTIVE" to "Inactive (${goodsList.count { !it.isActive }})"
            ),
            selectedChip = filter,
            onSelectChip = { filter = it },
            searchTag = "admin_goods_search"
        )

        if (isWide) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TimeboundWhite,
                border = BorderStroke(1.dp, TimeboundBorder),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Column {
                    TableHeaderRow(listOf("Category" to 1.4f, "Handling Instructions" to 2.0f, "Policy" to 1.0f, "Active" to 0.7f, "Actions" to 0.9f))
                    LazyColumn(contentPadding = PaddingValues(bottom = 80.dp)) {
                        items(filtered, key = { it.id }) { goods ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (goods.isRestricted) TimeboundRedBg.copy(alpha = 0.45f) else Color.Transparent)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(goods.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.4f))
                                Text(goods.handlingInstructions, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary), modifier = Modifier.weight(2.0f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Box(Modifier.weight(1.0f)) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (goods.isRestricted) TimeboundRedBg else TimeboundGreenBg,
                                        modifier = Modifier.clickable { onToggleRestricted(goods) }
                                    ) {
                                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                if (goods.isRestricted) Icons.Rounded.Block else Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = if (goods.isRestricted) TimeboundRed else TimeboundGreen,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                if (goods.isRestricted) "Restricted" else "Allowed",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = if (goods.isRestricted) TimeboundRed else TimeboundGreen,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                }
                                Box(Modifier.weight(0.7f)) { ActivePill(goods.isActive) }
                                Row(Modifier.weight(0.9f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                                    IconButton(onClick = { onEdit(goods) }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${goods.name}", tint = TimeboundBlueDeep)
                                    }
                                    Switch(checked = goods.isActive, onCheckedChange = { onToggleActive(goods) })
                                }
                            }
                            HorizontalDivider(color = TimeboundBorder.copy(alpha = 0.7f))
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { goods ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (goods.isRestricted) TimeboundRedBg else TimeboundWhite,
                        border = BorderStroke(1.dp, if (goods.isRestricted) TimeboundRed.copy(0.3f) else TimeboundBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (goods.isRestricted) Icons.Rounded.Block else Icons.Rounded.CheckCircle,
                                contentDescription = if (goods.isRestricted) "Restricted" else "Allowed",
                                tint = if (goods.isRestricted) TimeboundRed else TimeboundGreen,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(goods.name, style = MaterialTheme.typography.titleSmall.copy(color = TimeboundInk))
                                Text(
                                    if (goods.isRestricted) "RESTRICTED • ${goods.handlingInstructions}" else "Allowed • ${goods.handlingInstructions}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = if (goods.isRestricted) TimeboundRed else TimeboundTextSecondary)
                                )
                            }
                            IconButton(onClick = { onEdit(goods) }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit ${goods.name}", tint = TimeboundBlueDeep)
                            }
                            Switch(checked = goods.isActive, onCheckedChange = { onToggleActive(goods) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminAuditLogsTab(logs: List<AuditLogEntity>) {
    var search by remember { mutableStateOf("") }
    var entityFilter by remember { mutableStateOf("ALL") }

    val filtered = remember(logs, search, entityFilter) {
        logs.filter { log ->
            val matchType = entityFilter == "ALL" || log.entityType == entityFilter
            val q = search.trim()
            val matchQ = q.isEmpty() || log.action.contains(q, true) || log.actorName.contains(q, true) ||
                log.entityRef.contains(q, true) || log.details.contains(q, true)
            matchType && matchQ
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AdminSearchFilterBar(
            query = search,
            onQueryChange = { search = it },
            placeholder = "Search action, actor, or reference…",
            chips = listOf(
                "ALL" to "All (${logs.size})",
                "DRIVER_APPLICATION" to "Driver KYC",
                "CITY" to "Cities",
                "VEHICLE_TYPE" to "Vehicles",
                "GOODS_TYPE" to "Goods"
            ),
            selectedChip = entityFilter,
            onSelectChip = { entityFilter = it },
            searchTag = "admin_audit_search"
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Text(
                        "No audit logs match this filter.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TimeboundTextSecondary),
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            } else {
                items(filtered, key = { it.id }) { log ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = TimeboundWhite,
                        border = BorderStroke(1.dp, TimeboundBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(log.action, style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono, color = TimeboundNavy))
                                Surface(shape = RoundedCornerShape(6.dp), color = TimeboundSkyPill) {
                                    Text(
                                        log.entityRef,
                                        style = MaterialTheme.typography.labelSmall.copy(color = TimeboundBlueDeep, fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(log.details, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextPrimary))
                            Text(
                                "${log.actorName} • ${formatTimestamp(log.createdAt)}",
                                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextMuted)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminSearchFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    chips: List<Pair<String, String>>,
    selectedChip: String,
    onSelectChip: (String) -> Unit,
    searchTag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(placeholder) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = TimeboundWhite,
                unfocusedContainerColor = TimeboundWhite,
                focusedBorderColor = TimeboundBlue,
                unfocusedBorderColor = TimeboundBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(searchTag)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(chips) { (key, label) ->
                FilterChip(
                    selected = selectedChip == key,
                    onClick = { onSelectChip(key) },
                    label = { Text(label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TimeboundSkyBanner,
                        selectedLabelColor = TimeboundBlueDeep
                    )
                )
            }
        }
    }
}

@Composable
private fun TableHeaderRow(columns: List<Pair<String, Float>>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(TimeboundCanvas)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        columns.forEach { (title, weight) ->
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TimeboundTextSecondary,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.weight(weight)
            )
        }
    }
    HorizontalDivider(color = TimeboundBorder)
}

@Composable
fun ActivePill(isActive: Boolean) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isActive) TimeboundGreenBg else TimeboundCanvas
    ) {
        Text(
            text = if (isActive) "Active" else "Inactive",
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (isActive) TimeboundGreen else TimeboundTextMuted,
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
