package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import com.example.BuildConfig
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.DocumentType
import com.example.data.security.SavedDocumentFile
import com.example.data.security.SecurityUtils
import com.example.ui.MainViewModel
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
import com.example.ui.theme.TimeboundSkyPill
import com.example.ui.theme.TimeboundTextPrimary
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverRegistrationWizardScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onSubmitted: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val draft by viewModel.driverDraft.collectAsStateWithLifecycle()
    val activeCities by viewModel.activeCities.collectAsStateWithLifecycle()
    val activeVehicles by viewModel.activeVehicleTypes.collectAsStateWithLifecycle()

    var currentStep by remember { mutableIntStateOf(0) } // 0: Owner, 1: Vehicle, 2: Driver, 3: Review
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var activePickerDocType by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraDocType by remember { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val docType = activePickerDocType
        activePickerDocType = null
        if (uri != null && docType != null) {
            SecurityUtils.copyToPrivateStorage(context, uri, docType)
                .onSuccess { file ->
                    viewModel.attachDocument(docType, file)
                    errorMsg = null
                }
                .onFailure { errorMsg = it.message }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        val uri = pendingCameraUri
        val docType = pendingCameraDocType
        if (success && file != null && uri != null && docType != null) {
            SecurityUtils.copyToPrivateStorage(context, uri, docType)
                .onSuccess { saved ->
                    viewModel.attachDocument(docType, saved)
                    errorMsg = null
                }
                .onFailure { errorMsg = it.message }
        }
        file?.delete() // never leave the raw KYC photo in the cache
        pendingCameraFile = null
        pendingCameraUri = null
        pendingCameraDocType = null
    }

    fun launchCameraFor(docType: String) {
        val tempFile = SecurityUtils.createCameraTempFile(context, docType.lowercase())
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        pendingCameraFile = tempFile
        pendingCameraUri = uri
        pendingCameraDocType = docType
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val docType = pendingCameraDocType
        if (granted && docType != null) {
            launchCameraFor(docType)
        } else if (!granted) {
            errorMsg = "Camera permission denied. You can upload from gallery instead."
            pendingCameraDocType = null
        }
    }

    fun requestCamera(docType: String) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCameraFor(docType)
        } else {
            pendingCameraDocType = docType
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val stepTitles = listOf("Owner Details", "Vehicle Details", "Driver Details", "Review & Submit")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        // Header + Progress
        Surface(color = TimeboundWhite, shadowElevation = 1.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (currentStep > 0) currentStep-- else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (draft.existingApplicationId != null) "Resubmit KYC Documents"
                            else "Driver Registration",
                            style = MaterialTheme.typography.titleMedium.copy(color = TimeboundInk)
                        )
                        Text(
                            text = "Step ${currentStep + 2} of 5 • ${stepTitles[currentStep]}",
                            style = MaterialTheme.typography.bodySmall.copy(color = TimeboundBlueDeep)
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { (currentStep + 1) / 4f },
                    color = TimeboundBlue,
                    trackColor = TimeboundSkyPill,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (currentStep) {
                0 -> {
                    // STEP 2: Owner Details
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = TimeboundWhite,
                        border = BorderStroke(1.dp, TimeboundBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Vehicle Owner Information", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = draft.ownerFullName,
                                onValueChange = { v ->
                                    viewModel.updateDriverDraft { it.copy(ownerFullName = v) }
                                    errorMsg = null
                                },
                                label = { Text("Owner Full Name") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("driver_owner_name_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = draft.aadhaarLast4,
                                    onValueChange = { v ->
                                        viewModel.updateDriverDraft { it.copy(aadhaarLast4 = v.filter(Char::isDigit).take(4)) }
                                    },
                                    label = { Text("Aadhaar Last 4") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = draft.panMasked,
                                    onValueChange = { v ->
                                        viewModel.updateDriverDraft { it.copy(panMasked = v.uppercase().take(10)) }
                                    },
                                    label = { Text("PAN (Masked OK)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(
                                "For privacy, full Aadhaar/PAN numbers are masked and documents stay in private storage.",
                                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                            )
                        }
                    }

                    DocumentUploadTile(
                        title = "Aadhaar Card Front",
                        savedFile = draft.documents[DocumentType.AADHAAR_FRONT],
                        onPickClick = { activePickerDocType = DocumentType.AADHAAR_FRONT }
                    )
                    DocumentUploadTile(
                        title = "Aadhaar Card Back",
                        savedFile = draft.documents[DocumentType.AADHAAR_BACK],
                        onPickClick = { activePickerDocType = DocumentType.AADHAAR_BACK }
                    )
                    DocumentUploadTile(
                        title = "PAN Card Front",
                        savedFile = draft.documents[DocumentType.PAN_FRONT],
                        onPickClick = { activePickerDocType = DocumentType.PAN_FRONT }
                    )
                    DocumentUploadTile(
                        title = "PAN Card Back",
                        savedFile = draft.documents[DocumentType.PAN_BACK],
                        onPickClick = { activePickerDocType = DocumentType.PAN_BACK }
                    )
                    DocumentUploadTile(
                        title = "Owner Selfie (Front Camera)",
                        savedFile = draft.documents[DocumentType.OWNER_SELFIE],
                        isSelfie = true,
                        onPickClick = { activePickerDocType = DocumentType.OWNER_SELFIE }
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = TimeboundSkyPill,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .clickable {
                                    viewModel.updateDriverDraft { it.copy(consentAccepted = !it.consentAccepted) }
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = draft.consentAccepted,
                                onCheckedChange = { checked ->
                                    viewModel.updateDriverDraft { it.copy(consentAccepted = checked) }
                                }
                            )
                            Text(
                                "I consent to TIME BOUND securely verifying my identity documents strictly for driver onboarding and compliance.",
                                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundBlueDeep)
                            )
                        }
                    }
                }

                1 -> {
                    // STEP 3: Vehicle Details (Dynamic Cities & Vehicle Types from DB)
                    var cityExpanded by remember { mutableStateOf(false) }
                    var vehicleExpanded by remember { mutableStateOf(false) }
                    val selectedCity = activeCities.firstOrNull { it.id == draft.selectedCityId }
                    val selectedVehicle = activeVehicles.firstOrNull { it.id == draft.selectedVehicleTypeId }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = TimeboundWhite,
                        border = BorderStroke(1.dp, TimeboundBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Vehicle Information", style = MaterialTheme.typography.titleMedium)

                            OutlinedTextField(
                                value = draft.vehicleNumber,
                                onValueChange = { v ->
                                    viewModel.updateDriverDraft { it.copy(vehicleNumber = v.uppercase().take(12)) }
                                    errorMsg = null
                                },
                                label = { Text("Vehicle Registration Number (e.g. UP16KT4821)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("driver_vehicle_number_input")
                            )

                            ExposedDropdownMenuBox(
                                expanded = cityExpanded,
                                onExpandedChange = { cityExpanded = !cityExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedCity?.let { "${it.name}, ${it.state}" } ?: "",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("City of Operation (Active Cities)") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = cityExpanded) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                        .testTag("driver_city_dropdown")
                                )
                                ExposedDropdownMenu(
                                    expanded = cityExpanded,
                                    onDismissRequest = { cityExpanded = false }
                                ) {
                                    activeCities.forEach { city ->
                                        DropdownMenuItem(
                                            text = { Text("${city.name} (${city.state})") },
                                            onClick = {
                                                viewModel.updateDriverDraft { it.copy(selectedCityId = city.id) }
                                                cityExpanded = false
                                                errorMsg = null
                                            }
                                        )
                                    }
                                }
                            }

                            ExposedDropdownMenuBox(
                                expanded = vehicleExpanded,
                                onExpandedChange = { vehicleExpanded = !vehicleExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedVehicle?.let { "${it.name} (${it.weightCapacityTons} ton)" } ?: "",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Vehicle Type (Active Fleet)") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = vehicleExpanded) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                        .testTag("driver_vehicle_dropdown")
                                )
                                ExposedDropdownMenu(
                                    expanded = vehicleExpanded,
                                    onDismissRequest = { vehicleExpanded = false }
                                ) {
                                    activeVehicles.forEach { vt ->
                                        DropdownMenuItem(
                                            text = { Text("${vt.name} • upto ${vt.weightCapacityTons} ton") },
                                            onClick = {
                                                viewModel.updateDriverDraft { it.copy(selectedVehicleTypeId = vt.id) }
                                                vehicleExpanded = false
                                                errorMsg = null
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    DocumentUploadTile(
                        title = "Vehicle RC Front",
                        savedFile = draft.documents[DocumentType.RC_FRONT],
                        onPickClick = { activePickerDocType = DocumentType.RC_FRONT }
                    )
                    DocumentUploadTile(
                        title = "Vehicle RC Back",
                        savedFile = draft.documents[DocumentType.RC_BACK],
                        onPickClick = { activePickerDocType = DocumentType.RC_BACK }
                    )
                }

                2 -> {
                    // STEP 4: Driver Details
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = TimeboundWhite,
                        border = BorderStroke(1.dp, TimeboundBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                "Will you (the vehicle owner) be driving this vehicle yourself?",
                                style = MaterialTheme.typography.titleMedium.copy(color = TimeboundInk)
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf(true to "YES, Self-Driving", false to "NO, Assigned Driver").forEach { (isSelf, label) ->
                                    val selected = draft.isSelfDriving == isSelf
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) TimeboundSkyPill else TimeboundCanvas,
                                        border = BorderStroke(
                                            1.5.dp,
                                            if (selected) TimeboundBlue else TimeboundBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .clickable {
                                                viewModel.updateDriverDraft {
                                                    it.copy(
                                                        isSelfDriving = isSelf,
                                                        driverFullName = if (isSelf) it.ownerFullName else it.driverFullName,
                                                        driverMobile = if (isSelf) (user?.mobileNumber ?: it.mobileNumber) else it.driverMobile
                                                    )
                                                }
                                            }
                                            .testTag(if (isSelf) "driver_self_yes" else "driver_self_no")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                label,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    color = if (selected) TimeboundBlueDeep else TimeboundTextSecondary
                                                ),
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }

                            val shownName = if (draft.isSelfDriving) draft.ownerFullName else draft.driverFullName
                            val shownMobile = if (draft.isSelfDriving) (draft.mobileNumber.ifBlank { user?.mobileNumber ?: "" }) else draft.driverMobile

                            OutlinedTextField(
                                value = shownName,
                                onValueChange = { v ->
                                    viewModel.updateDriverDraft { it.copy(driverFullName = v) }
                                },
                                label = { Text("Driver Full Name") },
                                enabled = !draft.isSelfDriving,
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = shownMobile,
                                onValueChange = { v ->
                                    viewModel.updateDriverDraft { it.copy(driverMobile = v.filter(Char::isDigit).take(10)) }
                                },
                                label = { Text("Driver Mobile Number") },
                                enabled = !draft.isSelfDriving,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    DocumentUploadTile(
                        title = "Driving Licence Front",
                        savedFile = draft.documents[DocumentType.DL_FRONT],
                        onPickClick = { activePickerDocType = DocumentType.DL_FRONT }
                    )
                    DocumentUploadTile(
                        title = "Driving Licence Back",
                        savedFile = draft.documents[DocumentType.DL_BACK],
                        onPickClick = { activePickerDocType = DocumentType.DL_BACK }
                    )
                }

                3 -> {
                    // STEP 5: Registration Review
                    val cityName = activeCities.firstOrNull { it.id == draft.selectedCityId }?.name ?: "Not selected"
                    val vehicleTypeName = activeVehicles.firstOrNull { it.id == draft.selectedVehicleTypeId }?.name ?: "Not selected"
                    val driverName = if (draft.isSelfDriving) draft.ownerFullName else draft.driverFullName
                    val driverMobile = if (draft.isSelfDriving) draft.mobileNumber.ifBlank { user?.mobileNumber ?: "" } else draft.driverMobile

                    ReviewSectionCard(
                        title = "Owner Details",
                        onEdit = { currentStep = 0 },
                        rows = listOf(
                            "Owner Name" to draft.ownerFullName,
                            "Aadhaar (Masked)" to "XXXX-XXXX-${draft.aadhaarLast4.ifBlank { "XXXX" }}",
                            "PAN" to draft.panMasked.ifBlank { "Provided" }
                        )
                    )
                    ReviewSectionCard(
                        title = "Vehicle Details",
                        onEdit = { currentStep = 1 },
                        rows = listOf(
                            "Registration No." to SecurityUtils.normalizeVehicleNumber(draft.vehicleNumber),
                            "Operating City" to cityName,
                            "Vehicle Type" to vehicleTypeName
                        )
                    )
                    ReviewSectionCard(
                        title = "Driver Details",
                        onEdit = { currentStep = 2 },
                        rows = listOf(
                            "Self-Driving Owner" to if (draft.isSelfDriving) "Yes" else "No",
                            "Driver Name" to driverName,
                            "Driver Mobile" to "+91 $driverMobile"
                        )
                    )
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = TimeboundWhite,
                        border = BorderStroke(1.dp, TimeboundBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Uploaded Documents (${draft.documents.size}/9)", style = MaterialTheme.typography.titleMedium)
                            val allDocTypes = listOf(
                                DocumentType.AADHAAR_FRONT, DocumentType.AADHAAR_BACK,
                                DocumentType.PAN_FRONT, DocumentType.PAN_BACK,
                                DocumentType.OWNER_SELFIE, DocumentType.RC_FRONT,
                                DocumentType.RC_BACK, DocumentType.DL_FRONT, DocumentType.DL_BACK
                            )
                            allDocTypes.forEach { docType ->
                                val uploaded = draft.documents[docType] != null
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(DocumentType.label(docType), style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        if (uploaded) "Attached" else "Missing",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (uploaded) TimeboundGreen else TimeboundRed,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFEEEC),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        errorMsg!!,
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Bottom CTA
        Surface(
            color = TimeboundWhite,
            shadowElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (currentStep > 0) {
                    OutlinedButton(
                        onClick = { currentStep--; errorMsg = null },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(0.4f)
                            .height(52.dp)
                    ) {
                        Text("Back")
                    }
                }
                Button(
                    onClick = {
                        when (currentStep) {
                            0 -> {
                                when {
                                    draft.ownerFullName.trim().length < 2 -> errorMsg = "Enter owner full name."
                                    !draft.consentAccepted -> errorMsg = "Please accept the identity document consent checkbox."
                                    draft.existingApplicationId == null && listOf(
                                        DocumentType.AADHAAR_FRONT, DocumentType.AADHAAR_BACK,
                                        DocumentType.PAN_FRONT, DocumentType.PAN_BACK, DocumentType.OWNER_SELFIE
                                    ).any { draft.documents[it] == null } ->
                                        errorMsg = "Upload Aadhaar front/back, PAN front/back, and owner selfie."
                                    else -> { errorMsg = null; currentStep = 1 }
                                }
                            }
                            1 -> {
                                when {
                                    !SecurityUtils.isValidVehicleNumber(draft.vehicleNumber) ->
                                        errorMsg = "Enter a valid vehicle number (e.g. UP16KT4821)."
                                    draft.selectedCityId == null -> errorMsg = "Select an active operating city."
                                    draft.selectedVehicleTypeId == null -> errorMsg = "Select an active vehicle type."
                                    draft.existingApplicationId == null &&
                                        (draft.documents[DocumentType.RC_FRONT] == null || draft.documents[DocumentType.RC_BACK] == null) ->
                                        errorMsg = "Upload both RC front and back images."
                                    else -> { errorMsg = null; currentStep = 2 }
                                }
                            }
                            2 -> {
                                val driverName = if (draft.isSelfDriving) draft.ownerFullName else draft.driverFullName
                                val driverMobile = if (draft.isSelfDriving) draft.mobileNumber.ifBlank { user?.mobileNumber ?: "" } else draft.driverMobile
                                when {
                                    driverName.trim().length < 2 -> errorMsg = "Enter driver full name."
                                    !SecurityUtils.isValidMobile(driverMobile) -> errorMsg = "Enter a valid 10-digit driver mobile number."
                                    draft.existingApplicationId == null &&
                                        (draft.documents[DocumentType.DL_FRONT] == null || draft.documents[DocumentType.DL_BACK] == null) ->
                                        errorMsg = "Upload Driving Licence front and back images."
                                    else -> { errorMsg = null; currentStep = 3 }
                                }
                            }
                            3 -> {
                                val uid = user?.id ?: return@Button
                                scope.launch {
                                    viewModel.repository.submitDriverApplication(
                                        userId = uid,
                                        ownerFullName = draft.ownerFullName,
                                        maskedAadhaar = if (draft.aadhaarLast4.length == 4) "XXXX-XXXX-${draft.aadhaarLast4}" else "NOT-PROVIDED",
                                        maskedPan = draft.panMasked.ifBlank { "NOT-PROVIDED" },
                                        vehicleNumber = draft.vehicleNumber,
                                        cityId = draft.selectedCityId!!,
                                        vehicleTypeId = draft.selectedVehicleTypeId!!,
                                        isSelfDriving = draft.isSelfDriving,
                                        driverFullName = draft.driverFullName,
                                        driverMobile = draft.driverMobile.ifBlank { draft.mobileNumber },
                                        documents = draft.documents,
                                        existingApplicationId = draft.existingApplicationId
                                    ).onSuccess { refId ->
                                        viewModel.updateDriverDraft { it.copy(lastSubmittedRefId = refId) }
                                        onSubmitted(refId)
                                    }.onFailure { errorMsg = it.message }
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                    modifier = Modifier
                        .weight(0.6f)
                        .height(52.dp)
                        .testTag("driver_wizard_next_btn")
                ) {
                    Text(
                        if (currentStep == 3) "Submit Registration" else "Save & Continue",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (activePickerDocType != null) {
        val docType = activePickerDocType!!
        AlertDialog(
            onDismissRequest = { activePickerDocType = null },
            title = { Text("Upload ${DocumentType.label(docType)}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "JPG, PNG, or WEBP up to 5 MB. Files are stored securely in private device storage.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                    )
                    Button(
                        onClick = {
                            activePickerDocType = null
                            requestCamera(docType)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = TimeboundNavy)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Capture with Camera")
                    }
                    OutlinedButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Choose from Gallery")
                    }
                    if (BuildConfig.DEBUG) {
                        TextButton(
                            onClick = {
                                val dummyFile = SavedDocumentFile(
                                    localPath = "sample://$docType",
                                    fileName = "${docType.lowercase()}_dev_sample.jpg",
                                    mimeType = "image/jpeg",
                                    sizeBytes = 184_320L
                                )
                                viewModel.attachDocument(docType, dummyFile)
                                activePickerDocType = null
                                errorMsg = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Attach Dummy Doc (Dev Testing)")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { activePickerDocType = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DocumentUploadTile(
    title: String,
    savedFile: SavedDocumentFile?,
    isSelfie: Boolean = false,
    onPickClick: () -> Unit
) {
    val isUploaded = savedFile != null
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = TimeboundWhite,
        border = BorderStroke(1.dp, if (isUploaded) TimeboundGreen.copy(alpha = 0.45f) else TimeboundBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPickClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (savedFile != null && !savedFile.localPath.startsWith("sample://")) {
                AsyncImage(
                    model = File(savedFile.localPath),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isUploaded) TimeboundGreenBg else TimeboundSkyPill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            isUploaded -> Icons.Rounded.CheckCircle
                            isSelfie -> Icons.Rounded.CameraAlt
                            else -> Icons.Rounded.UploadFile
                        },
                        contentDescription = title,
                        tint = if (isUploaded) TimeboundGreen else TimeboundBlueDeep
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(color = TimeboundInk))
                Text(
                    text = savedFile?.let { "${it.fileName} (${it.sizeBytes / 1024} KB)" }
                        ?: "Tap to capture or upload (max 5 MB)",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = if (isUploaded) TimeboundGreen else TimeboundTextSecondary
                    )
                )
            }
            Icon(
                imageVector = if (isUploaded) Icons.Rounded.Refresh else Icons.Rounded.UploadFile,
                contentDescription = if (isUploaded) "Replace" else "Upload",
                tint = TimeboundBlueDeep,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ReviewSectionCard(
    title: String,
    onEdit: () -> Unit,
    rows: List<Pair<String, String>>
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = TimeboundWhite,
        border = BorderStroke(1.dp, TimeboundBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
            }
            HorizontalDivider(color = TimeboundBorder)
            rows.forEach { (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary))
                    Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}

@Composable
fun DriverSubmissionSuccessScreen(
    referenceId: String,
    onViewStatus: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(TimeboundGreenBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Success",
                tint = TimeboundGreen,
                modifier = Modifier.size(48.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            "Registration Submitted",
            style = MaterialTheme.typography.headlineMedium.copy(color = TimeboundInk),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            "Your registration has been submitted successfully. Our team will verify your documents and update your application status.",
            style = MaterialTheme.typography.bodyLarge.copy(color = TimeboundTextSecondary),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = TimeboundSkyPill,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Application Reference ID", style = MaterialTheme.typography.labelSmall.copy(color = TimeboundBlueDeep))
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    referenceId,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMono,
                        color = TimeboundNavy,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onViewStatus,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("view_driver_status_btn")
        ) {
            Text("View Application Status", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
