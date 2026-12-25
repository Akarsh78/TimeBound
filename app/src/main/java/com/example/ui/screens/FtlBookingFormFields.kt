package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FtlScheduleUtils
import com.example.data.model.ValidatedFtlSchedule
import com.example.data.security.SecurityUtils
import com.example.ui.theme.TimeboundBlue
import com.example.ui.theme.TimeboundBlueDeep
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundCanvas
import com.example.ui.theme.TimeboundGreen
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundRedBg
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextPrimary
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite

/**
 * Complete Module 1 Vendor FTL booking form state.
 * Stores pickup and delivery dates/times separately from booking creation time.
 */
data class FtlBookingFormState(
    val pickupDate: String = "",
    val pickupTime: String = "",
    val pickupContactName: String = "",
    val pickupContactMobile: String = "",
    val pickupFullAddress: String = "",
    val deliveryDate: String = "",
    val deliveryTime: String = "",
    val deliveryContactName: String = "",
    val deliveryContactMobile: String = "",
    val deliveryFullAddress: String = "",
    val materialDescription: String = "",
    val quantityDescription: String = "",
    val weightTonsInput: String = "",
    val numberOfVehicles: Int = 1,
    val loadingInstructions: String = "",
    val unloadingInstructions: String = "",
    val specialRequirements: String = "",
    val vendorCompany: String = "",
    val gstNumber: String = "",
    val supportingDocName: String = "",
    val supportingDocUri: String = "",
    val additionalRemarks: String = ""
) {
    fun validate(nowMs: Long = System.currentTimeMillis()): Result<ValidatedFtlSchedule> {
        if (pickupFullAddress.trim().length < 5) {
            return Result.failure(IllegalArgumentException("Complete pickup address is mandatory."))
        }
        if (pickupContactName.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Pickup contact person name is mandatory."))
        }
        if (!SecurityUtils.isValidMobile(pickupContactMobile)) {
            return Result.failure(IllegalArgumentException("Enter a valid 10-digit pickup contact mobile number."))
        }
        if (deliveryFullAddress.trim().length < 5) {
            return Result.failure(IllegalArgumentException("Complete delivery address is mandatory."))
        }
        if (deliveryContactName.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Delivery contact person name is mandatory."))
        }
        if (!SecurityUtils.isValidMobile(deliveryContactMobile)) {
            return Result.failure(IllegalArgumentException("Enter a valid 10-digit delivery contact mobile number."))
        }
        if (materialDescription.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Material / goods description is mandatory."))
        }
        if (numberOfVehicles !in 1..100) {
            return Result.failure(IllegalArgumentException("Number of vehicles must be between 1 and 100."))
        }
        val cleanGst = SecurityUtils.normalizeGst(gstNumber)
        if (cleanGst.isNotEmpty() && !SecurityUtils.isValidGstNumber(cleanGst)) {
            return Result.failure(IllegalArgumentException("Enter a valid 15-character GSTIN or leave blank."))
        }
        return FtlScheduleUtils.validatePickupAndDelivery(
            pickupDate = pickupDate,
            pickupTime = pickupTime,
            deliveryDate = deliveryDate,
            deliveryTime = deliveryTime,
            nowEpochMs = nowMs
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FtlCompleteBookingFormSection(
    state: FtlBookingFormState,
    onStateChange: (FtlBookingFormState) -> Unit,
    showValidationErrors: Boolean
) {
    val context = LocalContext.current
    var activeDatePicker by remember { mutableStateOf<String?>(null) } // "pickup" | "delivery"
    var activeTimePicker by remember { mutableStateOf<String?>(null) } // "pickup" | "delivery"

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val fileName = resolveDisplayFileName(context, uri) ?: "supporting_doc.pdf"
            onStateChange(
                state.copy(
                    supportingDocName = fileName,
                    supportingDocUri = uri.toString()
                )
            )
        }
    }

    val scheduleCheck = remember(state.pickupDate, state.pickupTime, state.deliveryDate, state.deliveryTime) {
        if (state.pickupDate.isNotBlank() && state.pickupTime.isNotBlank() &&
            state.deliveryDate.isNotBlank() && state.deliveryTime.isNotBlank()
        ) {
            FtlScheduleUtils.validatePickupAndDelivery(
                state.pickupDate, state.pickupTime, state.deliveryDate, state.deliveryTime
            )
        } else {
            null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Section A: Pickup Information
        FormSectionCard(
            title = "A. Pickup / Loading Details",
            subtitle = "Date, time & site contact are mandatory",
            icon = Icons.Rounded.LocationOn,
            iconTint = TimeboundGreen
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PickerChipField(
                    label = "Pickup Date *",
                    value = state.pickupDate.ifBlank { "Select date" },
                    isEmpty = state.pickupDate.isBlank(),
                    isError = showValidationErrors && state.pickupDate.isBlank(),
                    icon = Icons.Rounded.CalendarMonth,
                    testTag = "ftl_pickup_date_btn",
                    modifier = Modifier.weight(1f),
                    onClick = { activeDatePicker = "pickup" }
                )
                PickerChipField(
                    label = "Pickup Time *",
                    value = state.pickupTime.ifBlank { "Select time" },
                    isEmpty = state.pickupTime.isBlank(),
                    isError = showValidationErrors && state.pickupTime.isBlank(),
                    icon = Icons.Rounded.Schedule,
                    testTag = "ftl_pickup_time_btn",
                    modifier = Modifier.weight(1f),
                    onClick = { activeTimePicker = "pickup" }
                )
            }
            OutlinedTextField(
                value = state.pickupContactName,
                onValueChange = { onStateChange(state.copy(pickupContactName = it)) },
                label = { Text("Pickup Contact Person *") },
                isError = showValidationErrors && state.pickupContactName.trim().length < 2,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("ftl_pickup_contact_name")
            )
            OutlinedTextField(
                value = state.pickupContactMobile,
                onValueChange = { v -> onStateChange(state.copy(pickupContactMobile = v.filter { it.isDigit() }.take(10))) },
                label = { Text("Pickup Contact Mobile (10-digit) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                isError = showValidationErrors && !SecurityUtils.isValidMobile(state.pickupContactMobile),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("ftl_pickup_contact_mobile")
            )
            OutlinedTextField(
                value = state.pickupFullAddress,
                onValueChange = { onStateChange(state.copy(pickupFullAddress = it)) },
                label = { Text("Complete Pickup Address *") },
                isError = showValidationErrors && state.pickupFullAddress.trim().length < 5,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("ftl_pickup_full_address")
            )
        }

        // Section B: Delivery Information
        FormSectionCard(
            title = "B. Unloading / Delivery Details",
            subtitle = "Must be scheduled strictly after pickup date & time",
            icon = Icons.Rounded.LocationOn,
            iconTint = TimeboundRed
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PickerChipField(
                    label = "Delivery Date *",
                    value = state.deliveryDate.ifBlank { "Select date" },
                    isEmpty = state.deliveryDate.isBlank(),
                    isError = showValidationErrors && state.deliveryDate.isBlank(),
                    icon = Icons.Rounded.CalendarMonth,
                    testTag = "ftl_delivery_date_btn",
                    modifier = Modifier.weight(1f),
                    onClick = { activeDatePicker = "delivery" }
                )
                PickerChipField(
                    label = "Delivery Time *",
                    value = state.deliveryTime.ifBlank { "Select time" },
                    isEmpty = state.deliveryTime.isBlank(),
                    isError = showValidationErrors && state.deliveryTime.isBlank(),
                    icon = Icons.Rounded.Schedule,
                    testTag = "ftl_delivery_time_btn",
                    modifier = Modifier.weight(1f),
                    onClick = { activeTimePicker = "delivery" }
                )
            }
            if (scheduleCheck != null) {
                scheduleCheck.onFailure { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TimeboundRedBg,
                        modifier = Modifier.fillMaxWidth().testTag("ftl_schedule_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = TimeboundRed, modifier = Modifier.size(18.dp))
                            Text(
                                err.message ?: "Invalid schedule",
                                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed, fontWeight = FontWeight.Medium)
                            )
                        }
                    }
                }.onSuccess { validated ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFECFDF5),
                        border = BorderStroke(1.dp, TimeboundGreen.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = TimeboundGreen, modifier = Modifier.size(18.dp))
                            Text(
                                "Schedule valid (${validated.timeZoneId}): ${FtlScheduleUtils.formatDisplayDateTime(validated.pickupDate, validated.pickupTime)} → ${FtlScheduleUtils.formatDisplayDateTime(validated.deliveryDate, validated.deliveryTime)}",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF065F46))
                            )
                        }
                    }
                }
            }
            OutlinedTextField(
                value = state.deliveryContactName,
                onValueChange = { onStateChange(state.copy(deliveryContactName = it)) },
                label = { Text("Delivery Contact Person *") },
                isError = showValidationErrors && state.deliveryContactName.trim().length < 2,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("ftl_delivery_contact_name")
            )
            OutlinedTextField(
                value = state.deliveryContactMobile,
                onValueChange = { v -> onStateChange(state.copy(deliveryContactMobile = v.filter { it.isDigit() }.take(10))) },
                label = { Text("Delivery Contact Mobile (10-digit) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                isError = showValidationErrors && !SecurityUtils.isValidMobile(state.deliveryContactMobile),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("ftl_delivery_contact_mobile")
            )
            OutlinedTextField(
                value = state.deliveryFullAddress,
                onValueChange = { onStateChange(state.copy(deliveryFullAddress = it)) },
                label = { Text("Complete Delivery Address *") },
                isError = showValidationErrors && state.deliveryFullAddress.trim().length < 5,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("ftl_delivery_full_address")
            )
        }

        // Section C: Load Information
        FormSectionCard(
            title = "C. Load & Instructions",
            subtitle = "Goods details, vehicle count & handling notes",
            icon = Icons.Rounded.LocalShipping,
            iconTint = TimeboundBlueDeep
        ) {
            OutlinedTextField(
                value = state.materialDescription,
                onValueChange = { onStateChange(state.copy(materialDescription = it)) },
                label = { Text("Material / Goods Description *") },
                isError = showValidationErrors && state.materialDescription.trim().length < 3,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("ftl_material_notes_input")
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.quantityDescription,
                    onValueChange = { onStateChange(state.copy(quantityDescription = it)) },
                    label = { Text("Quantity (e.g. 240 boxes)") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f).testTag("ftl_quantity_input")
                )
                OutlinedTextField(
                    value = state.weightTonsInput,
                    onValueChange = { onStateChange(state.copy(weightTonsInput = it.filter { ch -> ch.isDigit() || ch == '.' })) },
                    label = { Text("Weight (Tons)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f).testTag("ftl_weight_tons_input")
                )
            }
            // Number of Vehicles stepper (48dp touch targets)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TimeboundCanvas,
                border = BorderStroke(1.dp, TimeboundBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Number of Vehicles *", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, color = TimeboundInk))
                        Text("Req. multiple trucks if needed", style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (state.numberOfVehicles > 1) onStateChange(state.copy(numberOfVehicles = state.numberOfVehicles - 1)) },
                            modifier = Modifier.testTag("ftl_vehicle_count_minus")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease vehicles")
                        }
                        Text(
                            text = "${state.numberOfVehicles}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = TimeboundInk),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(
                            onClick = { if (state.numberOfVehicles < 100) onStateChange(state.copy(numberOfVehicles = state.numberOfVehicles + 1)) },
                            modifier = Modifier.testTag("ftl_vehicle_count_plus")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase vehicles")
                        }
                    }
                }
            }
            OutlinedTextField(
                value = state.loadingInstructions,
                onValueChange = { onStateChange(state.copy(loadingInstructions = it)) },
                label = { Text("Loading Instructions (optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("ftl_loading_instructions")
            )
            OutlinedTextField(
                value = state.unloadingInstructions,
                onValueChange = { onStateChange(state.copy(unloadingInstructions = it)) },
                label = { Text("Unloading Instructions (optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("ftl_unloading_instructions")
            )
            OutlinedTextField(
                value = state.specialRequirements,
                onValueChange = { onStateChange(state.copy(specialRequirements = it)) },
                label = { Text("Special Requirements (e.g. Tarpaulin, GPS, Seal)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("ftl_special_requirements")
            )
        }

        // Section D: Additional Information
        FormSectionCard(
            title = "D. Company, GST & Supporting Doc",
            subtitle = "System generates a unique FTL Booking Ref upon submit",
            icon = Icons.Rounded.Description,
            iconTint = TimeboundInk
        ) {
            OutlinedTextField(
                value = state.vendorCompany,
                onValueChange = { onStateChange(state.copy(vendorCompany = it)) },
                label = { Text("Vendor / Company Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("ftl_vendor_company_input")
            )
            OutlinedTextField(
                value = state.gstNumber,
                onValueChange = { onStateChange(state.copy(gstNumber = it.uppercase().take(15))) },
                label = { Text("GST Number (optional, 15 chars)") },
                isError = showValidationErrors && state.gstNumber.isNotBlank() && !SecurityUtils.isValidGstNumber(SecurityUtils.normalizeGst(state.gstNumber)),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("ftl_gst_input")
            )
            // Zero-permission document picker (OpenDocument)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TimeboundCanvas,
                border = BorderStroke(1.dp, TimeboundBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = TimeboundBlueDeep, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.supportingDocName.ifBlank { "Supporting Document (optional)" },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (state.supportingDocName.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (state.supportingDocName.isNotBlank()) TimeboundInk else TimeboundTextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "PO / Packing list / E-way draft (PDF or Image)",
                            style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextMuted)
                        )
                    }
                    if (state.supportingDocName.isNotBlank()) {
                        IconButton(
                            onClick = { onStateChange(state.copy(supportingDocName = "", supportingDocUri = "")) },
                            modifier = Modifier.testTag("ftl_remove_doc_btn")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove document", tint = TimeboundRed)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { docPicker.launch(arrayOf("application/pdf", "image/*")) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ftl_attach_doc_btn")
                        ) {
                            Text("Attach", maxLines = 1)
                        }
                    }
                }
            }
            OutlinedTextField(
                value = state.additionalRemarks,
                onValueChange = { onStateChange(state.copy(additionalRemarks = it)) },
                label = { Text("Additional Remarks (optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("ftl_additional_remarks")
            )
        }
    }

    // M3 DatePickerDialog (blocks past dates)
    if (activeDatePicker != null) {
        val todayUtc = remember { FtlScheduleUtils.todayUtcMidnightMillis() }
        val datePickerState = rememberDatePickerState(
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= todayUtc
            }
        )
        DatePickerDialog(
            onDismissRequest = { activeDatePicker = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ms = datePickerState.selectedDateMillis
                        if (ms != null) {
                            val formatted = FtlScheduleUtils.formatDateFromPickerUtcMillis(ms)
                            if (activeDatePicker == "pickup") {
                                onStateChange(state.copy(pickupDate = formatted))
                            } else {
                                onStateChange(state.copy(deliveryDate = formatted))
                            }
                        }
                        activeDatePicker = null
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { activeDatePicker = null }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // M3 TimePicker Dialog
    if (activeTimePicker != null) {
        val timePickerState = rememberTimePickerState(is24Hour = false)
        AlertDialog(
            onDismissRequest = { activeTimePicker = null },
            title = {
                Text(if (activeTimePicker == "pickup") "Select Pickup Time" else "Select Delivery Time")
            },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val formatted = FtlScheduleUtils.formatTime(timePickerState.hour, timePickerState.minute)
                        if (activeTimePicker == "pickup") {
                            onStateChange(state.copy(pickupTime = formatted))
                        } else {
                            onStateChange(state.copy(deliveryTime = formatted))
                        }
                        activeTimePicker = null
                    }
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { activeTimePicker = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FormSectionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TimeboundWhite,
        border = BorderStroke(1.dp, TimeboundBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = TimeboundInk))
                    Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary))
                }
            }
            content()
        }
    }
}

@Composable
private fun PickerChipField(
    label: String,
    value: String,
    isEmpty: Boolean,
    isError: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isError) TimeboundRedBg else TimeboundCanvas,
        border = BorderStroke(1.dp, if (isError) TimeboundRed else if (!isEmpty) TimeboundBlue else TimeboundBorder),
        modifier = modifier
            .heightIn(min = 54.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isError) TimeboundRed else if (!isEmpty) TimeboundBlueDeep else TimeboundTextMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall.copy(color = if (isError) TimeboundRed else TimeboundTextSecondary))
                Text(
                    value,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (!isEmpty) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isError) TimeboundRed else if (!isEmpty) TimeboundTextPrimary else TimeboundTextMuted
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun resolveDisplayFileName(context: android.content.Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (_: Exception) {
        uri.lastPathSegment
    }
}
