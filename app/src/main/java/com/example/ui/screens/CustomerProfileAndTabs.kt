package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.decodeStopList
import com.example.data.security.SecurityUtils
import com.example.ui.MainViewModel
import com.example.ui.components.RouteConnectorLine
import com.example.ui.components.TruckThumbnail
import com.example.ui.components.computeEstimateRange
import com.example.ui.components.formatFareRange
import com.example.ui.components.formatInr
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
import com.example.ui.theme.TimeboundSkyBanner
import com.example.ui.theme.TimeboundSkyPill
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextPrimary
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.launch

/**
 * Matches uploaded image_bcd57175.png closely with TIMEBOUND branding (no WheelsEye copy).
 */
@Composable
fun CustomerProfileScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenLiveTrips: () -> Unit = {},
    onLogout: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val addresses by viewModel.myAddresses.collectAsStateWithLifecycle()
    val kycDone = user?.kycCompleted == true

    var showBusinessDialog by remember { mutableStateOf(false) }
    var showKycDialog by remember { mutableStateOf(false) }
    var showAddressDialog by remember { mutableStateOf(false) }
    var showPolicyDialog by remember { mutableStateOf(false) }
    var showTeamDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .padding(top = 4.dp)
                .testTag("profile_back_btn")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = TimeboundInk
            )
        }

        // Dark Profile Banner Card with subtle arrow watermark matching image_bcd57175.png
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(TimeboundInk)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = Path().apply {
                    moveTo(size.width * 0.72f, size.height * 0.45f)
                    lineTo(size.width * 0.88f, size.height * 0.1f)
                    lineTo(size.width * 0.95f, size.height * 0.2f)
                    lineTo(size.width * 0.83f, size.height * 0.55f)
                    lineTo(size.width * 0.96f, size.height * 0.92f)
                    lineTo(size.width * 0.85f, size.height * 0.98f)
                    close()
                }
                drawPath(path = p, color = Color.White.copy(alpha = 0.08f))
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = size.height * 0.55f,
                    center = Offset(size.width * 0.96f, size.height * 0.25f)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(TimeboundInk),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonOutline,
                            contentDescription = "User avatar",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = user?.fullName ?: "Customer",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    if (!user?.mobileNumber.isNullOrBlank() && !user!!.mobileNumber.startsWith("G-")) {
                        Text(
                            text = "+91 ${user!!.mobileNumber}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Business details + KYC Progress Card matching image_bcd57175.png
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = TimeboundWhite,
            border = BorderStroke(1.dp, TimeboundBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Business Details quick button
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { showBusinessDialog = true }
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(TimeboundCanvas),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BusinessCenter,
                                contentDescription = "Business details",
                                tint = TimeboundInk,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Business details",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = TimeboundInk,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }

                    Spacer(modifier = Modifier.width(24.dp))

                    // KYC quick button with circular progress ring
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { showKycDialog = true }
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .testTag("profile_kyc_btn")
                    ) {
                        Box(
                            modifier = Modifier.size(54.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(
                                    color = if (kycDone) TimeboundGreenBg else TimeboundRedBg,
                                    radius = size.minDimension / 2f
                                )
                                drawArc(
                                    color = if (kycDone) TimeboundGreen else TimeboundRed,
                                    startAngle = -90f,
                                    sweepAngle = if (kycDone) 360f else 170f,
                                    useCenter = false,
                                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                                    topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                                    size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx())
                                )
                            }
                            Icon(
                                imageVector = if (kycDone) Icons.Rounded.CheckCircle else Icons.Outlined.HowToReg,
                                contentDescription = "KYC verification",
                                tint = if (kycDone) TimeboundGreen else TimeboundInk,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "KYC",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = TimeboundInk,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (kycDone) TimeboundGreenBg else TimeboundRedBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showKycDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (kycDone) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (kycDone) TimeboundGreen else TimeboundRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (kycDone) "Your business KYC is verified" else "Your KYC is incomplete",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = if (kycDone) TimeboundGreen else TimeboundInk,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Stacked Profile Menu Cards matching image_bcd57175.png
        ProfileMenuCard(
            icon = Icons.Outlined.LocalShipping,
            title = "Live Trips",
            subtitle = "Real-time cloud dispatch & driver status",
            badgeText = "Live",
            onClick = onOpenLiveTrips
        )
        ProfileMenuCard(
            icon = Icons.Outlined.SupportAgent,
            title = "Manage Profiles",
            subtitle = "Invite your team to use TIME BOUND",
            badgeText = "New",
            onClick = { showTeamDialog = true }
        )
        ProfileMenuCard(
            icon = Icons.Outlined.BookmarkBorder,
            title = "Address book",
            subtitle = "Loading address, Unloading Address (${addresses.size})",
            onClick = { showAddressDialog = true }
        )
        ProfileMenuCard(
            icon = Icons.Outlined.AccountBalanceWallet,
            title = "Wallet",
            subtitle = "Balance ${formatInr(user?.walletBalance ?: 0.0)}, Recharge",
            onClick = onOpenWallet
        )
        ProfileMenuCard(
            icon = Icons.Outlined.Policy,
            title = "Policies",
            subtitle = "Detention, Cancellation, Privacy, T&C",
            onClick = { showPolicyDialog = true }
        )
        ProfileMenuCard(
            icon = Icons.Outlined.ChatBubbleOutline,
            title = "Help & Support",
            subtitle = "Raise & view tickets",
            onClick = onOpenHelp
        )
        ProfileMenuCard(
            icon = Icons.Rounded.Call,
            title = "Contact us",
            subtitle = "24x7 dispatch desk • 1800-120-8463",
            onClick = onOpenHelp
        )
        ProfileMenuCard(
            icon = Icons.AutoMirrored.Rounded.Logout,
            title = "Switch Role / Sign Out",
            subtitle = "Return to TIME BOUND sign in",
            onClick = onLogout
        )

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showBusinessDialog) {
        var name by remember { mutableStateOf(user?.fullName ?: "") }
        var company by remember { mutableStateOf(user?.companyName ?: "") }
        var email by remember { mutableStateOf(user?.email ?: "") }
        var gstNumber by remember { mutableStateOf(user?.gstNumber ?: "") }
        var officialEmail by remember { mutableStateOf(user?.officialEmail ?: "") }
        var accountsEmail by remember { mutableStateOf(user?.accountsEmail ?: "") }
        AlertDialog(
            onDismissRequest = { showBusinessDialog = false },
            title = { Text("Business Details") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val gstCheck = SecurityUtils.verifyGstNumber(gstNumber)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true)
                    OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company Name") }, singleLine = true)
                    OutlinedTextField(
                        value = gstNumber,
                        onValueChange = { gstNumber = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(15) },
                        label = { Text("GST Registration No. (15 chars)") },
                        placeholder = { Text("e.g. 07AABCT1234F1ZS") },
                        isError = gstNumber.isNotEmpty() && !gstCheck.isValid,
                        supportingText = {
                            if (gstNumber.isNotEmpty()) {
                                Text(
                                    if (gstCheck.isValid) "Valid • ${gstCheck.stateName} • ${gstCheck.entityType}"
                                    else gstCheck.error ?: "Invalid GSTIN",
                                    color = if (gstCheck.isValid) TimeboundGreen else TimeboundRed
                                )
                            }
                        },
                        singleLine = true
                    )
                    OutlinedTextField(value = officialEmail, onValueChange = { officialEmail = it }, label = { Text("Official Mail ID") }, singleLine = true)
                    OutlinedTextField(value = accountsEmail, onValueChange = { accountsEmail = it }, label = { Text("Accounts Mail ID") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Login Email") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val uid = user?.id ?: return@Button
                    scope.launch {
                        viewModel.repository.updateProfile(
                            userId = uid,
                            fullName = name,
                            companyName = company,
                            email = email,
                            gstNumber = gstNumber,
                            officialEmail = officialEmail,
                            accountsEmail = accountsEmail
                        )
                            .onSuccess {
                                viewModel.showMessage("Business details updated.")
                                showBusinessDialog = false
                            }
                            .onFailure { err ->
                                viewModel.showMessage(err.message ?: "Could not update profile.")
                            }
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showBusinessDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showKycDialog) {
        AlertDialog(
            onDismissRequest = { showKycDialog = false },
            title = { Text("Business KYC Verification") },
            text = {
                Text(
                    if (kycDone) "Your GST and business KYC records are verified on TIME BOUND."
                    else "Confirm your GSTIN / PAN business verification to unlock credit invoices and priority dispatch."
                )
            },
            confirmButton = {
                if (!kycDone) {
                    Button(
                        onClick = {
                            val uid = user?.id ?: return@Button
                            scope.launch {
                                viewModel.repository.updateCustomerKyc(uid, true)
                                viewModel.showMessage("KYC marked verified.")
                                showKycDialog = false
                            }
                        }
                    ) { Text("Complete KYC") }
                } else {
                    TextButton(onClick = { showKycDialog = false }) { Text("Close") }
                }
            },
            dismissButton = {
                if (!kycDone) {
                    TextButton(onClick = { showKycDialog = false }) { Text("Later") }
                }
            }
        )
    }

    if (showAddressDialog) {
        var label by remember { mutableStateOf("") }
        var fullAddr by remember { mutableStateOf("") }
        var city by remember { mutableStateOf("Lucknow") }
        AlertDialog(
            onDismissRequest = { showAddressDialog = false },
            title = { Text("Address Book") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    addresses.forEach { addr ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(addr.label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text(addr.fullAddress, style = MaterialTheme.typography.bodySmall, color = TimeboundTextSecondary)
                            }
                            IconButton(onClick = {
                                scope.launch { viewModel.repository.deleteAddress(addr.id) }
                            }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = TimeboundRed)
                            }
                        }
                    }
                    HorizontalDivider()
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Location Label") })
                    OutlinedTextField(value = fullAddr, onValueChange = { fullAddr = it }, label = { Text("Full Address") })
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val uid = user?.id ?: return@Button
                    if (label.isNotBlank() && fullAddr.isNotBlank()) {
                        scope.launch {
                            viewModel.repository.addAddress(uid, label, fullAddr, city, "India", "Loading")
                            label = ""; fullAddr = ""
                            viewModel.showMessage("Address added.")
                        }
                    }
                }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            },
            dismissButton = { TextButton(onClick = { showAddressDialog = false }) { Text("Done") } }
        )
    }

    if (showPolicyDialog) {
        AlertDialog(
            onDismissRequest = { showPolicyDialog = false },
            title = { Text("TIME BOUND Policies") },
            text = {
                Text(
                    "• Detention: Free 8 hours at loading/unloading point.\n" +
                        "• Cancellation: Zero charge before truck assignment.\n" +
                        "• Privacy: Identity documents stay in encrypted private storage.\n" +
                        "• Restricted Goods: Flammable chemicals & livestock are prohibited."
                )
            },
            confirmButton = { TextButton(onClick = { showPolicyDialog = false }) { Text("Understood") } }
        )
    }

    if (showTeamDialog) {
        AlertDialog(
            onDismissRequest = { showTeamDialog = false },
            title = { Text("Manage Team Profiles") },
            text = {
                Text("Share bookings and live invoices with dispatch coordinators in your organization. Full multi-user invite flow arrives with backend SMTP setup.")
            },
            confirmButton = { TextButton(onClick = { showTeamDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun ProfileMenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = TimeboundWhite,
        border = BorderStroke(1.dp, TimeboundBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(TimeboundCanvas),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = TimeboundInk,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TimeboundInk,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    if (badgeText != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = TimeboundBlue
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = TimeboundTextSecondary
            )
        }
    }
}

@Composable
fun CustomerTripsScreen(
    viewModel: MainViewModel,
    onBookNew: () -> Unit
) {
    val context = LocalContext.current
    val trips by viewModel.myTrips.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }

    val filteredTrips = remember(trips, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) trips
        else trips.filter { t ->
            t.bookingRef.contains(q, ignoreCase = true) ||
                t.originCity.contains(q, ignoreCase = true) ||
                t.destCity.contains(q, ignoreCase = true) ||
                t.vehicleTypeName.contains(q, ignoreCase = true) ||
                t.goodsName.contains(q, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Text(
            text = "My Trips",
            style = MaterialTheme.typography.headlineMedium.copy(color = TimeboundInk),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )

        if (trips.isNotEmpty()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search booking ref, city, or truck") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 10.dp)
                    .testTag("trips_search_input")
            )
        }

        if (trips.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.LocalShipping,
                        contentDescription = null,
                        tint = TimeboundBlue,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("No bookings yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Compare live route rates and book your first truck.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onBookNew,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk)
                    ) {
                        Text("Search Route Prices", color = Color.White)
                    }
                }
            }
        } else if (filteredTrips.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Text("No matching trips", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Try searching by booking ref, origin, or destination city.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "vendor_ftl_quotes_section") {
                    CustomerFtlQuotesSection(viewModel = viewModel)
                }
                items(filteredTrips, key = { it.id }) { trip ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = TimeboundWhite,
                        border = BorderStroke(1.dp, TimeboundBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    trip.bookingRef,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMono,
                                        color = TimeboundBlueDeep
                                    )
                                )
                                Surface(shape = RoundedCornerShape(999.dp), color = TimeboundGreenBg) {
                                    Text(
                                        trip.status,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TimeboundGreen,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(trip.originCity, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                RouteConnectorLine(modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                                Text(trip.destCity, fontWeight = FontWeight.SemiBold)
                            }
                            val canCancel = (trip.loadType == "Part Load" && trip.status == "Confirmed") ||
                                trip.status in setOf("Rate Pending", "Rate Shared", "Negotiation", "Quote Rejected")
                            if (canCancel) {
                                var confirmCancel by remember { mutableStateOf(false) }
                                val cancelScope = rememberCoroutineScope()
                                TextButton(onClick = { confirmCancel = true }) { Text("Cancel booking") }
                                if (confirmCancel) {
                                    AlertDialog(
                                        onDismissRequest = { confirmCancel = false },
                                        title = { Text("Cancel ${trip.bookingRef}?") },
                                        text = { Text("This cannot be undone.") },
                                        confirmButton = {
                                            TextButton(onClick = {
                                                confirmCancel = false
                                                cancelScope.launch {
                                                    viewModel.repository.cancelBooking(trip.userId, trip.bookingRef, "Cancelled by customer")
                                                        .onSuccess {
                                                            com.example.dispatch.DispatchRepository.get(context).cancelByRef(trip.bookingRef)
                                                                .onSuccess { viewModel.showMessage("Booking cancelled.") }
                                                                .onFailure { viewModel.showMessage("Cancelled on this phone. Check Live Trips: staff may not have been told.") }
                                                        }
                                                        .onFailure { viewModel.showMessage(it.message ?: "Could not cancel.") }
                                                }
                                            }) { Text("Cancel booking") }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = { confirmCancel = false }) { Text("Keep it") }
                                        }
                                    )
                                }
                            }
                            val extraLoad = decodeStopList(trip.extraLoadingStops)
                            val extraUnload = decodeStopList(trip.extraUnloadingStops)
                            if (extraLoad.isNotEmpty() || extraUnload.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = TimeboundSkyPill.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        if (extraLoad.isNotEmpty()) {
                                            Text(
                                                text = "Extra Loading (${extraLoad.size}): ${extraLoad.joinToString(" • ")}",
                                                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundGreen)
                                            )
                                        }
                                        if (extraUnload.isNotEmpty()) {
                                            Text(
                                                text = "Extra Unloading (${extraUnload.size}): ${extraUnload.joinToString(" • ")}",
                                                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundRed)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = TimeboundBorder)
                            Spacer(modifier = Modifier.height(10.dp))
                            val isRatePendingTrip = trip.loadType == "Full Truck" && trip.estimatedFare <= 0.0
                            val hasIndicativeRange = trip.estimatedFareMax > trip.estimatedFareMin && trip.estimatedFareMin > 0.0
                            val (tripMin, tripMax) = if (hasIndicativeRange) {
                                trip.estimatedFareMin to trip.estimatedFareMax
                            } else if (isRatePendingTrip) {
                                0.0 to 0.0
                            } else {
                                computeEstimateRange(trip.estimatedFare)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TruckThumbnail(
                                    imageKey = trip.truckImageKey,
                                    contentDescription = trip.vehicleTypeName,
                                    modifier = Modifier.width(66.dp).height(46.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(trip.vehicleTypeName, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${trip.loadType} • ${trip.goodsName}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                                    )
                                    Text(
                                        "${formatTimestamp(trip.createdAt)} • ${trip.distanceKm} km",
                                        style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextMuted)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    if (isRatePendingTrip) {
                                        if (hasIndicativeRange) {
                                            Text(
                                                "Est. range",
                                                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary)
                                            )
                                            Text(
                                                formatFareRange(tripMin, tripMax),
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    color = TimeboundInk,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                            Text(
                                                "Supply finalises",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = Color(0xFFD97706),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                )
                                            )
                                        } else {
                                            Text(
                                                "Rate Pending",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = Color(0xFFD97706),
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                            Text(
                                                "Supply finalises",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = TimeboundTextMuted,
                                                    fontSize = 10.sp
                                                )
                                            )
                                        }
                                    } else {
                                        Text(
                                            if (trip.loadType == "Full Truck") "Approved quote" else "Est. budget",
                                            style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary)
                                        )
                                        Text(
                                            formatFareRange(tripMin, tripMax),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                color = TimeboundInk,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = TimeboundBorder)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    onClick = {
                                        val origin = trip.originAddress.ifBlank { trip.originCity }
                                        val dest = "${trip.destCity}, ${trip.destState}"
                                        val uri = Uri.parse(
                                            "https://www.google.com/maps/dir/?api=1&origin=${Uri.encode(origin)}&destination=${Uri.encode(dest)}&travelmode=driving"
                                        )
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("trip_directions_btn_${trip.bookingRef}")
                                ) {
                                    Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Route Map")
                                }
                                TextButton(
                                    onClick = {
                                        val stopsLine = buildString {
                                            if (extraLoad.isNotEmpty()) append("\nExtra Loading: ${extraLoad.joinToString(", ")}")
                                            if (extraUnload.isNotEmpty()) append("\nExtra Unloading: ${extraUnload.joinToString(", ")}")
                                        }
                                        val rateLine = when {
                                            isRatePendingTrip && hasIndicativeRange ->
                                                "Est. Range: ${formatFareRange(tripMin, tripMax)} (Indicative — Supply Team finalises)"
                                            isRatePendingTrip -> "Rate: Rate Pending (Supply Team finalises)"
                                            else -> "Quote/Budget: ${formatFareRange(tripMin, tripMax)}"
                                        }
                                        val summary = "TIME BOUND Booking ${trip.bookingRef}\n" +
                                            "Route: ${trip.originCity} → ${trip.destCity} (${trip.distanceKm} km)$stopsLine\n" +
                                            "Truck: ${trip.vehicleTypeName} (${trip.loadType})\n" +
                                            "Goods: ${trip.goodsName}\n" +
                                            "$rateLine\n" +
                                            "Status: ${trip.status}"
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "TIME BOUND Booking ${trip.bookingRef}")
                                            putExtra(Intent.EXTRA_TEXT, summary)
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(send, "Share booking summary"))
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("trip_share_btn_${trip.bookingRef}")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share Details")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerPaymentScreen(viewModel: MainViewModel) {
    val scope = rememberCoroutineScope()
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val trips by viewModel.myTrips.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        val dueTrips = remember(trips) {
            trips.filter {
                it.status in setOf("Confirmed", "In Transit", "Requested", "Order Confirmed", "Truck/Driver Assigned", "Pickup", "Delivered", "POD Submitted") &&
                    it.estimatedFare > 0.0
            }
        }
        val dueMin = remember(dueTrips) {
            dueTrips.sumOf { if (it.estimatedFareMax > it.estimatedFareMin) it.estimatedFareMin else computeEstimateRange(it.estimatedFare).first }
        }
        val dueMax = remember(dueTrips) {
            dueTrips.sumOf { if (it.estimatedFareMax > it.estimatedFareMin) it.estimatedFareMax else computeEstimateRange(it.estimatedFare).second }
        }

        Text("Payments & Due Payments", style = MaterialTheme.typography.headlineMedium.copy(color = TimeboundInk))
        Spacer(modifier = Modifier.height(14.dp))

        // Due Payments Summary Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (dueTrips.isNotEmpty()) TimeboundRedBg else TimeboundGreenBg,
            border = BorderStroke(1.dp, if (dueTrips.isNotEmpty()) TimeboundRed.copy(alpha = 0.25f) else TimeboundGreen.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("due_payments_card")
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (dueTrips.isNotEmpty()) "Due Payments (${dueTrips.size} active)" else "Due Payments",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = if (dueTrips.isNotEmpty()) TimeboundRed else TimeboundGreen,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (dueTrips.isNotEmpty()) "Estimated range • finalized on delivery" else "No pending trip dues",
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                    )
                }
                Text(
                    text = if (dueTrips.isNotEmpty()) formatFareRange(dueMin, dueMax) else "₹0",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = if (dueTrips.isNotEmpty()) TimeboundInk else TimeboundGreen,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = TimeboundNavy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    "TIME BOUND Wallet Balance",
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.7f))
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    formatInr(user?.walletBalance ?: 0.0),
                    style = MaterialTheme.typography.displayLarge.copy(
                        color = Color.White,
                        fontFamily = JetBrainsMono
                    )
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1000.0, 2500.0, 5000.0).forEach { amt ->
                        OutlinedButton(
                            onClick = {
                                val uid = user?.id ?: return@OutlinedButton
                                scope.launch {
                                    viewModel.repository.rechargeWallet(uid, amt)
                                        .onSuccess {
                                            viewModel.showMessage("Added ${formatInr(amt)} to wallet (sandbox).")
                                        }
                                        .onFailure { err ->
                                            viewModel.showMessage(err.message ?: "Recharge failed.")
                                        }
                                }
                            },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+₹${amt.toInt()}", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Text("Freight Estimates Ledger", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        if (trips.isEmpty()) {
            Text(
                "Bookings you place will appear here with estimated budget ranges.",
                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
            )
        } else {
            trips.forEach { trip ->
                val isRatePendingTrip = trip.loadType == "Full Truck" && trip.estimatedFare <= 0.0
                val hasIndicativeRange = trip.estimatedFareMax > trip.estimatedFareMin && trip.estimatedFareMin > 0.0
                val (minF, maxF) = if (hasIndicativeRange) {
                    trip.estimatedFareMin to trip.estimatedFareMax
                } else if (isRatePendingTrip) {
                    0.0 to 0.0
                } else {
                    computeEstimateRange(trip.estimatedFare)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = TimeboundWhite,
                    border = BorderStroke(1.dp, TimeboundBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${trip.originCity} → ${trip.destCity}", fontWeight = FontWeight.SemiBold)
                            Text(
                                "${trip.bookingRef} • ${trip.status}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono, color = TimeboundTextSecondary)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            if (isRatePendingTrip) {
                                if (hasIndicativeRange) {
                                    Text("Est. • Supply finalises", style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFD97706)))
                                    Text(formatFareRange(minF, maxF), fontWeight = FontWeight.Bold, color = TimeboundNavy)
                                } else {
                                    Text("Pending quote", style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFD97706)))
                                    Text("Rate Pending", fontWeight = FontWeight.Bold, color = Color(0xFFD97706))
                                }
                            } else {
                                Text(
                                    if (trip.loadType == "Full Truck") "Approved quote" else "Est. range",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary)
                                )
                                Text(formatFareRange(minF, maxF), fontWeight = FontWeight.Bold, color = TimeboundNavy)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomerHelpScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Help & Support", style = MaterialTheme.typography.headlineMedium.copy(color = TimeboundInk))

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = TimeboundSkyBanner,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("24x7 Dispatch Support", style = MaterialTheme.typography.titleLarge.copy(color = TimeboundBlueDeep))
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Reach our operations desk for urgent truck assignments, POD queries, or invoice help.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = TimeboundNavy)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = RoundedCornerShape(12.dp), color = TimeboundWhite, modifier = Modifier.weight(1f)) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Call, contentDescription = null, tint = TimeboundGreen, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("1800-120-8463", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = TimeboundWhite, modifier = Modifier.weight(1f)) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Email, contentDescription = null, tint = TimeboundBlueDeep, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ops@timebound.in", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        val faqs = listOf(
            "How are route prices calculated?" to "Prices are computed dynamically from the city lane distance and admin-configured vehicle minimum fare, per-km rate, and extra charges.",
            "Which goods are restricted?" to "Hazardous chemicals, flammable fuels, explosives, and live animals are flagged in red and cannot be booked.",
            "How do I register as a driver?" to "Switch role from Profile → Driver / Fleet Owner and complete Mobile OTP (dev: 1234) with owner, vehicle, and licence documents."
        )
        faqs.forEach { (q, a) ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TimeboundWhite,
                border = BorderStroke(1.dp, TimeboundBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(q, style = MaterialTheme.typography.titleSmall.copy(color = TimeboundInk))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(a, style = MaterialTheme.typography.bodyMedium.copy(color = TimeboundTextSecondary))
                }
            }
        }
    }
}
