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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.ApplicationStatus
import com.example.data.model.CityEntity
import com.example.data.model.DocumentType
import com.example.data.model.DriverApplicationSummary
import com.example.data.model.GoodsTypeEntity
import com.example.data.model.VehicleTypeEntity
import com.example.ui.MainViewModel
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TimeboundBlue
import com.example.ui.theme.TimeboundBlueDeep
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundCanvas
import com.example.ui.theme.TimeboundGreen
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundSkyBanner
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextPrimary
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AdminDriversKycTab(
    apps: List<DriverApplicationSummary>,
    isWide: Boolean,
    adminName: String,
    viewModel: MainViewModel,
    onOpenModalReview: (DriverApplicationSummary) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var selectedAppId by remember { mutableStateOf<Long?>(null) }

    val filtered = remember(apps, search, statusFilter) {
        apps.filter { s ->
            val matchStatus = statusFilter == "ALL" || s.application.status == statusFilter
            val q = search.trim()
            val matchQuery = q.isEmpty() ||
                s.owner.fullName.contains(q, true) ||
                s.driver.fullName.contains(q, true) ||
                s.driver.mobileNumber.contains(q, true) ||
                s.vehicle.registrationNumber.contains(q, true) ||
                (s.city?.name ?: "").contains(q, true) ||
                s.application.referenceId.contains(q, true)
            matchStatus && matchQuery
        }
    }

    LaunchedEffect(filtered, isWide) {
        if (isWide && filtered.isNotEmpty() && filtered.none { it.application.id == selectedAppId }) {
            selectedAppId = filtered.first().application.id
        }
    }

    val selectedSummary = filtered.firstOrNull { it.application.id == selectedAppId }

    Column(modifier = Modifier.fillMaxSize()) {
        AdminSearchFilterBar(
            query = search,
            onQueryChange = { search = it },
            placeholder = "Search owner, driver, mobile, vehicle, city or Ref ID…",
            chips = buildList {
                add("ALL" to "All (${apps.size})")
                ApplicationStatus.ALL.forEach { st ->
                    val count = apps.count { it.application.status == st }
                    add(st to "${ApplicationStatus.label(st)} ($count)")
                }
            },
            selectedChip = statusFilter,
            onSelectChip = { statusFilter = it },
            searchTag = "admin_driver_search"
        )

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Left Queue Table Pane
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = TimeboundWhite,
                    border = BorderStroke(1.dp, TimeboundBorder),
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight()
                ) {
                    if (filtered.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No applications match this filter.", color = TimeboundTextSecondary)
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filtered, key = { it.application.id }) { summary ->
                                val isSelected = summary.application.id == selectedSummary?.application?.id
                                DriverApplicationRowCard(
                                    summary = summary,
                                    isSelected = isSelected,
                                    onClick = { selectedAppId = summary.application.id }
                                )
                            }
                        }
                    }
                }

                // Right Split-Pane KYC Inspection & Decision Panel
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = TimeboundWhite,
                    border = BorderStroke(1.dp, TimeboundBorder),
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight()
                ) {
                    if (selectedSummary == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = TimeboundBlue, modifier = Modifier.size(40.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("Select a driver application to review KYC documents.", color = TimeboundTextSecondary)
                            }
                        }
                    } else {
                        DriverKycDetailPanel(
                            summary = selectedSummary,
                            adminName = adminName,
                            viewModel = viewModel,
                            onCompleted = { }
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        Text(
                            "No driver applications match this filter.",
                            style = MaterialTheme.typography.bodyMedium.copy(color = TimeboundTextSecondary),
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                } else {
                    items(filtered, key = { it.application.id }) { summary ->
                        DriverApplicationRowCard(
                            summary = summary,
                            isSelected = false,
                            onClick = { onOpenModalReview(summary) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DriverApplicationRowCard(
    summary: DriverApplicationSummary,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) TimeboundSkyBanner.copy(alpha = 0.5f) else TimeboundWhite,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) TimeboundBlue else TimeboundBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    summary.application.referenceId,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono, color = TimeboundNavy)
                )
                StatusBadge(summary.application.status)
            }
            Text(summary.owner.fullName, style = MaterialTheme.typography.titleMedium, color = TimeboundTextPrimary)
            Text(
                "${summary.vehicle.registrationNumber} • ${summary.vehicleType?.name ?: "-"} • ${summary.city?.name ?: "-"}",
                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
            )
            Text(
                "Driver: ${summary.driver.fullName} (+91 ${summary.driver.mobileNumber}) • ${summary.documents.size} docs",
                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundBlueDeep)
            )
        }
    }
}

@Composable
fun DriverKycDetailPanel(
    summary: DriverApplicationSummary,
    adminName: String,
    viewModel: MainViewModel,
    onCompleted: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var remarks by remember(summary.application.id) { mutableStateOf(summary.application.remarks.orEmpty()) }
    var errorMsg by remember(summary.application.id) { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember(summary.application.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    summary.application.referenceId,
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono, color = TimeboundNavy, fontWeight = FontWeight.Bold)
                )
                Text(
                    "Updated ${formatTimestamp(summary.application.updatedAt)}",
                    style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextMuted)
                )
            }
            StatusBadge(summary.application.status)
        }

        HorizontalDivider(color = TimeboundBorder)

        Surface(shape = RoundedCornerShape(14.dp), color = TimeboundCanvas, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DetailLine(Icons.Rounded.Person, "Owner", "${summary.owner.fullName} (Aadhaar: ${summary.owner.maskedAadhaar}, PAN: ${summary.owner.maskedPan})")
                DetailLine(Icons.Rounded.Badge, "Driver", "${summary.driver.fullName} • +91 ${summary.driver.mobileNumber} (${if (summary.driver.isSelfDriving) "Self-driving" else "Assigned"})")
                DetailLine(Icons.Rounded.DirectionsCar, "Vehicle", "${summary.vehicle.registrationNumber} • ${summary.vehicleType?.name ?: "-"}")
                DetailLine(Icons.Rounded.LocationOn, "Operating City", summary.city?.let { "${it.name}, ${it.state}" } ?: "-")
            }
        }

        Text("Uploaded Identity & Vehicle Documents (${summary.documents.size})", style = MaterialTheme.typography.titleSmall.copy(color = TimeboundNavy))
        if (summary.documents.isEmpty()) {
            Text("No documents uploaded yet.", style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary))
        } else {
            summary.documents.forEach { doc ->
                Surface(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, TimeboundBorder), color = TimeboundWhite, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!doc.localFilePath.startsWith("sample://") && File(doc.localFilePath).exists()) {
                            AsyncImage(
                                model = File(doc.localFilePath),
                                contentDescription = DocumentType.label(doc.docType),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(8.dp)).background(TimeboundSkyBanner),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Badge, contentDescription = null, tint = TimeboundBlueDeep)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(DocumentType.label(doc.docType), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text("${doc.fileName} • ${doc.fileSizeBytes / 1024} KB", style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary))
                        }
                    }
                }
            }
        }

        if (summary.history.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = TimeboundBlueDeep, modifier = Modifier.size(16.dp))
                Text("Verification History", style = MaterialTheme.typography.titleSmall.copy(color = TimeboundNavy))
            }
            summary.history.forEach { h ->
                Text(
                    "• ${ApplicationStatus.label(h.newStatus)} by ${h.adminName}: ${h.remarks}",
                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                )
            }
        }

        HorizontalDivider(color = TimeboundBorder)

        OutlinedTextField(
            value = remarks,
            onValueChange = { remarks = it; errorMsg = null },
            label = { Text("Verification Remarks (required for Reject / Resubmit / Suspend)") },
            minLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        if (errorMsg != null) {
            Text(errorMsg!!, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed))
        }

        val applyStatus: (String) -> Unit = { newStatus ->
            scope.launch {
                viewModel.repository.updateApplicationStatus(
                    applicationId = summary.application.id,
                    newStatus = newStatus,
                    adminName = adminName,
                    remarks = remarks
                ).onSuccess {
                    viewModel.showMessage("Status updated to ${ApplicationStatus.label(newStatus)}.")
                    onCompleted()
                }.onFailure { errorMsg = it.message }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { applyStatus(ApplicationStatus.APPROVED) },
                colors = ButtonDefaults.buttonColors(containerColor = TimeboundGreen),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) { Text("Approve", color = Color.White, fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = { applyStatus(ApplicationStatus.UNDER_REVIEW) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) { Text("Under Review") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { applyStatus(ApplicationStatus.RESUBMISSION_REQUIRED) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) { Text("Request Resubmit") }
            OutlinedButton(
                onClick = { applyStatus(ApplicationStatus.REJECTED) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) { Text("Reject", color = TimeboundRed) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { applyStatus(ApplicationStatus.SUSPENDED) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) { Text("Suspend", color = TimeboundRed) }
            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = TimeboundRed, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Delete", color = TimeboundRed)
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Application?") },
            text = { Text("This will permanently delete driver application ${summary.application.referenceId} and log the action.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundRed),
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            viewModel.repository.deleteApplication(summary.application.id, adminName)
                            viewModel.showMessage("Application deleted per retention policy.")
                            onCompleted()
                        }
                    }
                ) { Text("Delete", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DetailLine(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = TimeboundBlueDeep, modifier = Modifier.size(16.dp).padding(top = 2.dp))
        Text("$label: ", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall, color = TimeboundInk)
        Text(value, style = MaterialTheme.typography.bodySmall, color = TimeboundTextSecondary)
    }
}

@Composable
fun DriverReviewDialog(
    summary: DriverApplicationSummary,
    adminName: String,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(summary.application.referenceId, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono))
                StatusBadge(summary.application.status)
            }
        },
        text = {
            Box(modifier = Modifier.height(420.dp)) {
                DriverKycDetailPanel(
                    summary = summary,
                    adminName = adminName,
                    viewModel = viewModel,
                    onCompleted = onDismiss
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun CityEditorDialog(
    initial: CityEntity,
    onDismiss: () -> Unit,
    onSave: (CityEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var state by remember { mutableStateOf(initial.state) }
    var distance by remember { mutableStateOf(initial.distanceFromHubKm.toString()) }
    var active by remember { mutableStateOf(initial.isActive) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Add Operating City" else "Edit Operating City") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it; validationError = null }, label = { Text("City Name") }, singleLine = true)
                OutlinedTextField(value = state, onValueChange = { state = it; validationError = null }, label = { Text("State") }, singleLine = true)
                OutlinedTextField(
                    value = distance,
                    onValueChange = { distance = it.filter(Char::isDigit) },
                    label = { Text("Distance from NCR Hub (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Active for registrations & bookings")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                if (validationError != null) Text(validationError!!, color = TimeboundRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank() || state.isBlank()) {
                    validationError = "City name and state are required."
                } else {
                    onSave(initial.copy(name = name, state = state, distanceFromHubKm = distance.toIntOrNull() ?: 500, isActive = active))
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun VehicleEditorDialog(
    initial: VehicleTypeEntity,
    onDismiss: () -> Unit,
    onSave: (VehicleTypeEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var length by remember { mutableStateOf(initial.bodyLength) }
    var dimensions by remember { mutableStateOf(initial.dimensions) }
    var description by remember { mutableStateOf(initial.description) }
    var capacity by remember { mutableStateOf(initial.weightCapacityTons.toString()) }
    var minFare by remember { mutableStateOf(initial.minimumFare.toInt().toString()) }
    var perKm by remember { mutableStateOf(initial.perKmRate.toInt().toString()) }
    var extra by remember { mutableStateOf(initial.additionalCharges.toInt().toString()) }
    var imageKey by remember { mutableStateOf(initial.imageKey) }
    var active by remember { mutableStateOf(initial.isActive) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Add Vehicle Type" else "Edit Vehicle Type") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it; validationError = null }, label = { Text("Vehicle Name") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = length, onValueChange = { length = it }, label = { Text("Length") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = capacity, onValueChange = { capacity = it }, label = { Text("Tons") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = dimensions, onValueChange = { dimensions = it }, label = { Text("Dimensions (L × W × H)") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = minFare, onValueChange = { minFare = it.filter(Char::isDigit) }, label = { Text("Min ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = perKm, onValueChange = { perKm = it.filter(Char::isDigit) }, label = { Text("₹/km") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = extra, onValueChange = { extra = it.filter(Char::isDigit) }, label = { Text("Additional Charges (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ace", "container", "heavy").forEach { key ->
                        FilterChip(selected = imageKey == key, onClick = { imageKey = key }, label = { Text(key) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Active for quotes & drivers")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                if (validationError != null) Text(validationError!!, color = TimeboundRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                val minVal = minFare.toDoubleOrNull() ?: 0.0
                val kmVal = perKm.toDoubleOrNull() ?: 0.0
                if (name.isBlank() || minVal <= 0 || kmVal <= 0) {
                    validationError = "Enter a name, min fare (>0), and per-km rate (>0)."
                } else {
                    onSave(
                        initial.copy(
                            name = name,
                            bodyLength = length,
                            dimensions = dimensions,
                            description = description,
                            weightCapacityTons = capacity.toDoubleOrNull() ?: 1.0,
                            minimumFare = minVal,
                            perKmRate = kmVal,
                            additionalCharges = extra.toDoubleOrNull() ?: 0.0,
                            imageKey = imageKey,
                            isActive = active
                        )
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun GoodsEditorDialog(
    initial: GoodsTypeEntity,
    onDismiss: () -> Unit,
    onSave: (GoodsTypeEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var description by remember { mutableStateOf(initial.description) }
    var instructions by remember { mutableStateOf(initial.handlingInstructions) }
    var restricted by remember { mutableStateOf(initial.isRestricted) }
    var active by remember { mutableStateOf(initial.isActive) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Add Goods Category" else "Edit Goods Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it; validationError = null }, label = { Text("Category Name") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, maxLines = 2)
                OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("Handling Instructions") }, maxLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Mark as Restricted (Block booking)")
                    Switch(checked = restricted, onCheckedChange = { restricted = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Active")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                if (validationError != null) Text(validationError!!, color = TimeboundRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) {
                    validationError = "Category name is required."
                } else {
                    onSave(initial.copy(name = name, description = description, handlingInstructions = instructions, isRestricted = restricted, isActive = active))
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
