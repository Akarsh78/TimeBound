package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ApplicationStatus
import com.example.ui.MainViewModel
import com.example.ui.components.StatusBadge
import com.example.ui.components.TimeboundLogo
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMono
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
import com.example.ui.theme.TimeboundSkyPill
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextPrimary
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite

@Composable
fun DriverStatusDashboardScreen(
    viewModel: MainViewModel,
    onStartNewVehicle: () -> Unit,
    onResubmit: () -> Unit,
    onOpenDriverMap: () -> Unit = {},
    onOpenLiveTrips: () -> Unit = {},
    onLogout: () -> Unit
) {
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val applications by viewModel.myDriverApplications.collectAsStateWithLifecycle()
    val notifications by viewModel.myNotifications.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TimeboundLogo(height = 34.dp)
                IconButton(onClick = onLogout, modifier = Modifier.testTag("driver_logout_btn")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Switch role or sign out",
                        tint = TimeboundInk
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Welcome, ${user?.fullName ?: "Driver Partner"}",
                style = MaterialTheme.typography.headlineMedium.copy(color = TimeboundInk)
            )
            Text(
                text = "Driver Portal • Track verification & vehicle approvals",
                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
            )
        }

        // Driver Pickup & Delivery Map Readiness Card (No continuous background GPS yet)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = TimeboundWhite,
                border = BorderStroke(1.dp, TimeboundBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Map,
                            contentDescription = null,
                            tint = TimeboundBlueDeep,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pickup & Delivery Route Map",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = TimeboundNavy,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = if (session.hasValidRoute) {
                                    "${session.loadingAddressLabel} → ${session.unloadingAddressLabel}"
                                } else {
                                    "Preview assigned pickup/delivery pins on map"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                            )
                        }
                    }
                    Text(
                        text = "Prepared for future live driver GPS tracking (background tracking is disabled).",
                        style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextMuted)
                    )
                    OutlinedButton(
                        onClick = onOpenDriverMap,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, TimeboundBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("driver_open_map_btn")
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, tint = TimeboundBlueDeep, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("View Pickup & Delivery Map", color = TimeboundBlueDeep, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = onOpenLiveTrips,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("driver_open_live_trips_btn")
                    ) {
                        Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Live Trips & Jobs", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (applications.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = TimeboundWhite,
                    border = BorderStroke(1.dp, TimeboundBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalShipping,
                            contentDescription = null,
                            tint = TimeboundBlue,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("No Vehicle Registered Yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Submit owner KYC, RC, and driving licence documents to start receiving freight loads.",
                            style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                viewModel.resetDriverDraft()
                                onStartNewVehicle()
                            },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("Register Your Vehicle", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            items(applications, key = { it.application.id }) { summary ->
                val app = summary.application
                val isApproved = app.status == ApplicationStatus.APPROVED
                val needsAction = app.status in setOf(
                    ApplicationStatus.RESUBMISSION_REQUIRED,
                    ApplicationStatus.REJECTED
                )
                val isSuspended = app.status == ApplicationStatus.SUSPENDED

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = TimeboundWhite,
                    border = BorderStroke(1.dp, TimeboundBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                app.referenceId,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMono,
                                    color = TimeboundNavy,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            StatusBadge(app.status)
                        }

                        // Status banner matching exact prompt copy
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                isApproved -> TimeboundGreenBg
                                needsAction || isSuspended -> TimeboundRedBg
                                else -> TimeboundSkyPill
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when {
                                        isApproved -> Icons.Rounded.CheckCircle
                                        needsAction || isSuspended -> Icons.Rounded.Warning
                                        else -> Icons.Rounded.LocalShipping
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        isApproved -> TimeboundGreen
                                        needsAction || isSuspended -> TimeboundRed
                                        else -> TimeboundBlueDeep
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        ApplicationStatus.driverStatusMessage(app.status),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = TimeboundTextPrimary
                                        )
                                    )
                                    if (!app.remarks.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            "Remark: ${app.remarks}",
                                            style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = TimeboundBorder)

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Vehicle", style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary))
                            Text(
                                "${summary.vehicle.registrationNumber} • ${summary.vehicleType?.name ?: "-"}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Operating City", style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary))
                            Text(
                                summary.city?.name ?: "-",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Assigned Driver", style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary))
                            Text(
                                "${summary.driver.fullName} (${if (summary.driver.isSelfDriving) "Owner" else "Hired"})",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }

                        if (needsAction) {
                            Button(
                                onClick = {
                                    viewModel.loadApplicationForResubmission(summary)
                                    onResubmit()
                                },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Correct & Resubmit Documents", color = Color.White)
                            }
                        }

                        if (summary.history.isNotEmpty()) {
                            HorizontalDivider(color = TimeboundBorder)
                            Text("Status History", style = MaterialTheme.typography.labelLarge.copy(color = TimeboundNavy))
                            summary.history.forEach { h ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 5.dp)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(TimeboundBlue)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            "${ApplicationStatus.label(h.newStatus)} • by ${h.adminName}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(h.remarks, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary))
                                        Text(formatTimestamp(h.changedAt), style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextMuted))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        viewModel.resetDriverDraft()
                        onStartNewVehicle()
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Register Another Vehicle")
                }
            }
        }

        // In-App Notifications
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Notifications, contentDescription = null, tint = TimeboundNavy, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("In-App Notifications (${notifications.size})", style = MaterialTheme.typography.titleMedium)
                }
                if (notifications.any { !it.isRead }) {
                    TextButton(onClick = { viewModel.markNotificationsRead() }) {
                        Text("Mark all read")
                    }
                }
            }
        }

        if (notifications.isEmpty()) {
            item {
                Text(
                    "Status updates from the Admin desk will appear here.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                )
            }
        } else {
            items(notifications, key = { it.id }) { notif ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (notif.isRead) TimeboundWhite else TimeboundSkyPill,
                    border = BorderStroke(1.dp, TimeboundBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(notif.title, style = MaterialTheme.typography.titleSmall.copy(color = TimeboundInk))
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(notif.message, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(formatTimestamp(notif.createdAt), style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextMuted))
                    }
                }
            }
        }
    }
}
