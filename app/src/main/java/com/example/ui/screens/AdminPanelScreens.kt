package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ApplicationStatus
import com.example.data.model.CityEntity
import com.example.data.model.DriverApplicationSummary
import com.example.data.model.GoodsTypeEntity
import com.example.data.model.VehicleTypeEntity
import com.example.ui.MainViewModel
import com.example.ui.components.TimeboundLogo
import com.example.ui.screens.admin.AdminAuditLogsTab
import com.example.ui.screens.admin.AdminCitiesTab
import com.example.ui.screens.admin.AdminDriversKycTab
import com.example.ui.screens.admin.AdminGoodsTab
import com.example.ui.screens.admin.AdminOverviewTab
import com.example.ui.screens.admin.AdminVehiclesTab
import com.example.ui.screens.admin.CityEditorDialog
import com.example.ui.screens.admin.DriverReviewDialog
import com.example.ui.screens.admin.GoodsEditorDialog
import com.example.ui.screens.admin.VehicleEditorDialog
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TimeboundBlue
import com.example.ui.theme.TimeboundBlueDeep
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundCanvas
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundSkyBanner
import com.example.ui.theme.TimeboundSkyPill
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.launch

private data class AdminNavSection(
    val index: Int,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

/**
 * Responsive Admin Master Data Console:
 * - Expanded / Tablet / ChromeOS (>= 840.dp): Persistent navy sidebar, command header, data tables & split-pane KYC review.
 * - Compact / Phone (< 840.dp): Compact header, KPI strip, scrollable tabs, cards & modal KYC review.
 */
@Composable
fun AdminPanelScreen(
    viewModel: MainViewModel,
    onLogout: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val apps by viewModel.allDriverApplications.collectAsStateWithLifecycle()
    val cities by viewModel.allCities.collectAsStateWithLifecycle()
    val vehicles by viewModel.allVehicleTypes.collectAsStateWithLifecycle()
    val goods by viewModel.allGoodsTypes.collectAsStateWithLifecycle()
    val logs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val allTrips by viewModel.allTrips.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var reviewApp by remember { mutableStateOf<DriverApplicationSummary?>(null) }
    var editingCity by remember { mutableStateOf<CityEntity?>(null) }
    var editingVehicle by remember { mutableStateOf<VehicleTypeEntity?>(null) }
    var editingGoods by remember { mutableStateOf<GoodsTypeEntity?>(null) }

    val adminName = user?.fullName ?: "Operations Lead"
    val pendingKycCount = apps.count {
        it.application.status in setOf(ApplicationStatus.PENDING, ApplicationStatus.UNDER_REVIEW)
    }

    val sections = remember(pendingKycCount) {
        listOf(
            AdminNavSection(0, "Overview", Icons.Rounded.Dashboard),
            AdminNavSection(1, "Driver KYC", Icons.Rounded.VerifiedUser, pendingKycCount),
            AdminNavSection(2, "Cities", Icons.Rounded.LocationCity),
            AdminNavSection(3, "Vehicles", Icons.Rounded.LocalShipping),
            AdminNavSection(4, "Goods", Icons.Rounded.Category),
            AdminNavSection(5, "Audit Logs", Icons.Rounded.History)
        )
    }

    val openNewCity = { editingCity = CityEntity(name = "", state = "", distanceFromHubKm = 550, isActive = true) }
    val openNewVehicle = {
        editingVehicle = VehicleTypeEntity(
            name = "",
            bodyLength = "19ft",
            weightCapacityTons = 7.0,
            dimensions = "19ft x 7ft x 7ft",
            description = "Commercial freight truck",
            imageKey = "container",
            minimumFare = 5500.0,
            perKmRate = 36.0,
            additionalCharges = 750.0,
            isActive = true
        )
    }
    val openNewGoods = {
        editingGoods = GoodsTypeEntity(
            name = "",
            description = "",
            handlingInstructions = "Standard dry cargo handling.",
            isRestricted = false,
            isActive = true
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas)
    ) {
        val isWide = maxWidth >= 840.dp

        val sectionBody: @Composable () -> Unit = {
            when (selectedTab) {
                0 -> AdminOverviewTab(
                    cities = cities,
                    vehicles = vehicles,
                    goods = goods,
                    apps = apps,
                    trips = allTrips,
                    logs = logs,
                    isWide = isWide,
                    onNavigateSection = { selectedTab = it },
                    onQuickAddCity = openNewCity,
                    onQuickAddVehicle = openNewVehicle,
                    onQuickAddGoods = openNewGoods
                )
                1 -> AdminDriversKycTab(
                    apps = apps,
                    isWide = isWide,
                    adminName = adminName,
                    viewModel = viewModel,
                    onOpenModalReview = { reviewApp = it }
                )
                2 -> AdminCitiesTab(
                    cities = cities,
                    isWide = isWide,
                    onEdit = { editingCity = it },
                    onToggleActive = { city ->
                        scope.launch {
                            viewModel.repository.saveCity(city.copy(isActive = !city.isActive), adminName)
                            viewModel.showMessage("${city.name} updated.")
                        }
                    }
                )
                3 -> AdminVehiclesTab(
                    vehicles = vehicles,
                    isWide = isWide,
                    onEdit = { editingVehicle = it },
                    onToggleActive = { vt ->
                        scope.launch {
                            viewModel.repository.saveVehicleType(vt.copy(isActive = !vt.isActive), adminName)
                            viewModel.showMessage("${vt.name} updated.")
                        }
                    }
                )
                4 -> AdminGoodsTab(
                    goodsList = goods,
                    isWide = isWide,
                    onEdit = { editingGoods = it },
                    onToggleActive = { g ->
                        scope.launch {
                            viewModel.repository.saveGoodsType(g.copy(isActive = !g.isActive), adminName)
                        }
                    },
                    onToggleRestricted = { g ->
                        scope.launch {
                            viewModel.repository.saveGoodsType(g.copy(isRestricted = !g.isRestricted), adminName)
                            viewModel.showMessage("${g.name} policy updated.")
                        }
                    }
                )
                else -> AdminAuditLogsTab(logs = logs)
            }
        }

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Desktop / Tablet Command Sidebar
                Column(
                    modifier = Modifier
                        .width(236.dp)
                        .fillMaxHeight()
                        .background(TimeboundNavy)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 14.dp, vertical = 16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TimeboundWhite,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TimeboundLogo(height = 28.dp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "ADMIN CONSOLE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TimeboundSkyBanner,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    Spacer(Modifier.height(22.dp))

                    sections.forEach { section ->
                        val active = selectedTab == section.index
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) TimeboundBlue.copy(alpha = 0.24f) else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clickable { selectedTab = section.index }
                                .testTag("admin_nav_${section.label.lowercase().replace(" ", "_")}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = section.icon,
                                    contentDescription = section.label,
                                    tint = if (active) Color.White else Color.White.copy(alpha = 0.65f),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = section.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (active) Color.White else Color.White.copy(alpha = 0.78f),
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                if (section.badgeCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFFF59E0B))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            section.badgeCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = Color.Black,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                    Spacer(Modifier.height(12.dp))
                    Text(
                        adminName,
                        style = MaterialTheme.typography.labelLarge.copy(color = Color.White),
                        maxLines = 1
                    )
                    Text(
                        user?.role ?: "SUPER_ADMIN",
                        style = MaterialTheme.typography.labelSmall.copy(color = TimeboundSkyBanner.copy(alpha = 0.8f), fontFamily = JetBrainsMono)
                    )
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onLogout)
                            .testTag("admin_logout_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out", tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign Out", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // Main Content Area
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    Surface(color = TimeboundWhite, shadowElevation = 1.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    sections[selectedTab].label,
                                    style = MaterialTheme.typography.headlineSmall.copy(color = TimeboundInk, fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    "${cities.count { it.isActive }} active cities • ${vehicles.count { it.isActive }} trucks • $pendingKycCount pending KYC",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                                )
                            }
                            if (selectedTab in 2..4) {
                                val ctaLabel = when (selectedTab) {
                                    2 -> "Add City"
                                    3 -> "Add Vehicle"
                                    else -> "Add Goods Category"
                                }
                                Button(
                                    onClick = {
                                        when (selectedTab) {
                                            2 -> openNewCity()
                                            3 -> openNewVehicle()
                                            else -> openNewGoods()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                                    modifier = Modifier.height(48.dp).testTag("admin_add_primary_btn")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White)
                                    Spacer(Modifier.width(6.dp))
                                    Text(ctaLabel, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        sectionBody()
                    }
                }
            }
        } else {
            // Compact / Phone Layout
            Scaffold(
                containerColor = TimeboundCanvas,
                floatingActionButton = {
                    if (selectedTab in 2..4) {
                        FloatingActionButton(
                            onClick = {
                                when (selectedTab) {
                                    2 -> openNewCity()
                                    3 -> openNewVehicle()
                                    else -> openNewGoods()
                                }
                            },
                            containerColor = TimeboundInk,
                            contentColor = Color.White,
                            modifier = Modifier.testTag("admin_fab_add")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add master record")
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    Surface(color = TimeboundWhite, shadowElevation = 1.dp) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TimeboundLogo(height = 28.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Surface(shape = RoundedCornerShape(6.dp), color = TimeboundNavy) {
                                        Text(
                                            "ADMIN",
                                            style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                IconButton(onClick = onLogout, modifier = Modifier.testTag("admin_logout_btn")) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out", tint = TimeboundInk)
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CompactKpiPill("Pending", pendingKycCount.toString(), Modifier.weight(1f))
                                CompactKpiPill("Cities", cities.count { it.isActive }.toString(), Modifier.weight(1f))
                                CompactKpiPill("Vehicles", vehicles.count { it.isActive }.toString(), Modifier.weight(1f))
                                CompactKpiPill("Trips", allTrips.size.toString(), Modifier.weight(1f))
                            }

                            ScrollableTabRow(
                                selectedTabIndex = selectedTab,
                                containerColor = TimeboundWhite,
                                contentColor = TimeboundBlueDeep,
                                edgePadding = 12.dp
                            ) {
                                sections.forEach { section ->
                                    Tab(
                                        selected = selectedTab == section.index,
                                        onClick = { selectedTab = section.index },
                                        text = {
                                            Text(
                                                section.label,
                                                fontWeight = if (selectedTab == section.index) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        sectionBody()
                    }
                }
            }
        }
    }

    if (reviewApp != null) {
        DriverReviewDialog(
            summary = reviewApp!!,
            adminName = adminName,
            viewModel = viewModel,
            onDismiss = { reviewApp = null }
        )
    }

    if (editingCity != null) {
        CityEditorDialog(
            initial = editingCity!!,
            onDismiss = { editingCity = null },
            onSave = { updated ->
                scope.launch {
                    viewModel.repository.saveCity(updated, adminName)
                        .onSuccess {
                            viewModel.showMessage("City saved.")
                            editingCity = null
                        }
                        .onFailure { viewModel.showMessage(it.message ?: "Error saving city") }
                }
            }
        )
    }

    if (editingVehicle != null) {
        VehicleEditorDialog(
            initial = editingVehicle!!,
            onDismiss = { editingVehicle = null },
            onSave = { updated ->
                scope.launch {
                    viewModel.repository.saveVehicleType(updated, adminName)
                        .onSuccess {
                            viewModel.showMessage("Vehicle pricing saved.")
                            editingVehicle = null
                        }
                        .onFailure { viewModel.showMessage(it.message ?: "Error saving vehicle") }
                }
            }
        )
    }

    if (editingGoods != null) {
        GoodsEditorDialog(
            initial = editingGoods!!,
            onDismiss = { editingGoods = null },
            onSave = { updated ->
                scope.launch {
                    viewModel.repository.saveGoodsType(updated, adminName)
                        .onSuccess {
                            viewModel.showMessage("Goods category saved.")
                            editingGoods = null
                        }
                        .onFailure { viewModel.showMessage(it.message ?: "Error saving goods") }
                }
            }
        )
    }
}

@Composable
private fun CompactKpiPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TimeboundSkyPill,
        border = BorderStroke(1.dp, TimeboundBorder.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                value,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TimeboundNavy,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMono
                )
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundBlueDeep)
            )
        }
    }
}
