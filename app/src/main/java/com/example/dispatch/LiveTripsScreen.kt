package com.example.dispatch

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private val OPS = setOf(UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN, UserRole.SUPPLY_TEAM, UserRole.OPERATIONS)
private val APPROVERS = setOf(UserRole.OWNER, UserRole.SUPER_ADMIN, UserRole.ADMIN)

@Composable
fun LiveTripsScreen(
    resolveRole: suspend (String) -> String,
    onBack: () -> Unit,
    quotes: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val repo = remember { DispatchRepository.get(context) }
    val scope = rememberCoroutineScope()
    val me: String? = repo.uid
    var role by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("") }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && me != null) {
            scope.launch { repo.registerPushToken() }
        }
    }

    LaunchedEffect(me) {
        if (me != null) {
            role = resolveRole(me)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                repo.registerPushToken()
            }
        }
    }

    fun act(block: suspend () -> Unit) {
        scope.launch {
            message = ""
            runCatching { block() }.onFailure { message = it.message ?: "Action failed." }
        }
    }

    val isStaff = role in OPS
    val requests by remember(me, role) {
        when {
            me == null || role == null -> emptyFlow<List<DispatchRequest>>()
            isStaff -> repo.observeAllRequests()
            else -> repo.observeMyRequests(me)
        }.catch { message = it.message ?: "Could not load requests." }
    }.collectAsState(initial = emptyList())
    val jobs by remember(me) {
        (if (me == null) emptyFlow<List<DispatchRequest>>() else repo.observeMyJobs(me)).catch { message = it.message ?: "Could not load jobs." }
    }.collectAsState(initial = emptyList())
    val drivers by remember(role) {
        (if (isStaff) repo.observeDrivers() else flowOf(emptyList<DriverProfile>())).catch { message = it.message ?: "Could not load drivers." }
    }.collectAsState(initial = emptyList())
    val profile by remember(me) {
        (if (me == null) emptyFlow<DriverProfile?>() else repo.observeMyDriverProfile(me)).catch { message = it.message ?: "Could not load profile." }
    }.collectAsState(initial = null)

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            TextButton(onClick = onBack, modifier = Modifier.testTag("live_trips_back_btn")) { Text("Back") }
            Text("Live Trips", style = MaterialTheme.typography.headlineMedium)
            if (me == null) Text("Sign in with Google to use live trips.")
            if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
        }

        item { quotes() }

        if (jobs.isNotEmpty()) {
            item { Text("My driver jobs", style = MaterialTheme.typography.titleMedium) }
            items(jobs, key = { "job_" + it.id }) { r ->
                TripCard(r) {
                    Text("Customer contact: ${r.contactPhone}")
                    if (r.status == DispatchStatus.ASSIGNED) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { act { repo.setStatus(r.id, DispatchStatus.ACCEPTED) } }) { Text("Accept") }
                            OutlinedButton(onClick = { act { repo.declineJob(r.id) } }) { Text("Decline") }
                        }
                    }
                    DispatchStatus.NEXT_DRIVER_STEP[r.status]?.let { next ->
                        Button(onClick = { act { repo.setStatus(r.id, next) } }) { Text("Mark " + next.replace('_', ' ')) }
                    }
                }
            }
        }

        item { Text(if (isStaff) "All booking requests" else "My booking requests", style = MaterialTheme.typography.titleMedium) }
        if (requests.isEmpty()) item { Text("No requests yet.") }
        items(requests, key = { it.id }) { r ->
            TripCard(r) {
                if (r.driverUid.isNotEmpty()) Text("Driver: ${r.driverName}, ${r.vehicleNumber}, ${r.driverPhone}")
                if (isStaff) {
                    StaffActions(r, role.orEmpty(), drivers, repo, ::act)
                } else if (r.status == DispatchStatus.QUOTED) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { act { repo.setStatus(r.id, DispatchStatus.CONFIRMED) } }) { Text("Accept price") }
                        OutlinedButton(onClick = { act { repo.setStatus(r.id, DispatchStatus.REQUESTED) } }) { Text("Ask again") }
                    }
                }
                if (r.customerUid == me && r.status in DispatchStatus.CANCELLABLE) {
                    TextButton(onClick = { act { repo.cancelByRef(r.bookingRef).getOrThrow() } }) { Text("Cancel request") }
                }
            }
        }

        if (isStaff) {
            val waiting = drivers.filter { !it.approved }
            if (waiting.isNotEmpty()) {
                item { Text("Drivers waiting for approval (check KYC first)", style = MaterialTheme.typography.titleMedium) }
                items(waiting, key = { "drv_" + it.uid }) { d ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("${d.name}, ${d.vehicleNumber}, ${d.phone}")
                            if (role in APPROVERS) Button(onClick = { act { repo.approveDriver(d.uid) } }) { Text("Approve") }
                        }
                    }
                }
            }
        } else if (me != null) {
            item { DriverRegistration(profile, repo, ::act) }
        }
    }
}

@Composable
private fun TripCard(r: DispatchRequest, actions: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${r.bookingRef}  |  ${r.status.replace('_', ' ')}", style = MaterialTheme.typography.labelLarge)
            Text("${r.origin} to ${r.destination}")
            Text("${r.vehicleType}  ${r.pickupDate}")
            if (r.price > 0) Text("Price: ₹${r.price}")
            actions()
        }
    }
}

@Composable
private fun StaffActions(
    r: DispatchRequest,
    role: String,
    drivers: List<DriverProfile>,
    repo: DispatchRepository,
    act: (suspend () -> Unit) -> Unit
) {
    val open = r.status == DispatchStatus.REQUESTED || r.status == DispatchStatus.PRICE_PROPOSED
    if (open && role != UserRole.OPERATIONS) {
        var input by remember(r.id) { mutableStateOf("") }
        var proposed by remember(r.id, r.status) { mutableStateOf<Long?>(null) }
        LaunchedEffect(r.id, r.status) {
            if (r.status == DispatchStatus.PRICE_PROPOSED) proposed = runCatching { repo.proposedPrice(r.id) }.getOrNull()
        }
        proposed?.let { Text("Proposed by Supply Team: ₹$it") }
        OutlinedTextField(
            value = input,
            onValueChange = { v -> input = v.filter { it.isDigit() }.take(8) },
            label = { Text("Price (₹)") },
            singleLine = true
        )
        val price = input.toLongOrNull() ?: proposed
        if (role in APPROVERS) {
            Button(enabled = price != null && price > 0, onClick = { act { repo.quote(r.id, price!!) } }) { Text("Approve and send to customer") }
        } else {
            Button(enabled = (input.toLongOrNull() ?: 0L) > 0, onClick = { act { repo.proposePrice(r.id, input.toLong()) } }) { Text("Send for approval") }
        }
    }
    if (r.status == DispatchStatus.CONFIRMED) {
        val approved = drivers.filter { it.approved }
        if (approved.isEmpty()) Text("No approved drivers yet.")
        approved.forEach { d ->
            OutlinedButton(onClick = { act { repo.assignDriver(r.id, d) } }) { Text("Assign ${d.name} (${d.vehicleNumber})") }
        }
    }
}

@Composable
private fun DriverRegistration(
    profile: DriverProfile?,
    repo: DispatchRepository,
    act: (suspend () -> Unit) -> Unit
) {
    if (profile != null) {
        Text(if (profile.approved) "You are an approved driver." else "Driver request sent. Waiting for approval.")
        return
    }
    var open by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var vehicle by remember { mutableStateOf("") }
    if (!open) {
        TextButton(onClick = { open = true }) { Text("I am a driver") }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(name, { name = it.take(80) }, label = { Text("Full name") }, singleLine = true)
        OutlinedTextField(phone, { v -> phone = v.filter { it.isDigit() }.take(10) }, label = { Text("Mobile") }, singleLine = true)
        OutlinedTextField(vehicle, { vehicle = it.take(15) }, label = { Text("Vehicle number") }, singleLine = true)
        Button(
            enabled = name.isNotBlank() && phone.length == 10 && vehicle.length >= 6,
            onClick = { act { repo.registerDriver(name, phone, vehicle) } }
        ) { Text("Register as driver") }
    }
}
