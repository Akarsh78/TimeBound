package com.example.ui.screens.admin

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.FtlLeadEntity
import com.example.data.model.UserEntity
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TimeboundBlue
import com.example.ui.theme.TimeboundBlueDeep
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundCanvas
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundSkyBanner
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextSecondary

@Composable
fun AssignSellerDialog(
    lead: FtlLeadEntity,
    sellers: List<UserEntity>,
    onDismiss: () -> Unit,
    onConfirmAssign: (seller: UserEntity, reason: String) -> Unit
) {
    val isReassign = lead.assignedSellerUserId != null
    var selectedSellerId by remember(lead.id, sellers) {
        mutableStateOf(
            sellers.firstOrNull { it.id != lead.assignedSellerUserId }?.id
                ?: sellers.firstOrNull()?.id
        )
    }
    var reason by remember(lead.id) { mutableStateOf("") }
    var errorMsg by remember(lead.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    if (isReassign) "Reassign Seller" else "Assign Seller",
                    style = MaterialTheme.typography.titleMedium.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold)
                )
                Text(
                    "${lead.bookingRef} • ${lead.originCity} → ${lead.destCity}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, color = TimeboundTextSecondary)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isReassign) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFFF8E1),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                "Current Seller: ${lead.assignedSellerName ?: "Unknown"} (${lead.assignedSellerEmployeeId.orEmpty()})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = Color(0xFF92400E))
                            )
                            Text(
                                "Previous seller history will be preserved in the immutable assignment log.",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF78350F))
                            )
                        }
                    }
                }

                if (sellers.isEmpty()) {
                    Text(
                        "No active authorised Sellers available. Create or activate a SELLER account first.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed)
                    )
                } else {
                    Text(
                        "Select Authorised Seller",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, color = TimeboundInk)
                    )
                    sellers.forEach { seller ->
                        val isSelected = selectedSellerId == seller.id
                        val isCurrent = seller.id == lead.assignedSellerUserId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) TimeboundSkyBanner.copy(alpha = 0.55f) else TimeboundCanvas,
                            border = BorderStroke(1.dp, if (isSelected) TimeboundBlue else TimeboundBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    selectedSellerId = seller.id
                                    errorMsg = null
                                }
                                .testTag("seller_option_${seller.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isSelected) TimeboundBlueDeep else TimeboundTextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        seller.fullName + if (isCurrent) " (Current)" else "",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, color = TimeboundInk)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Rounded.Badge, contentDescription = null, tint = TimeboundTextSecondary, modifier = Modifier.size(14.dp))
                                        Text(
                                            "${seller.employeeId.ifBlank { "EMP-${seller.id}" }} • ${seller.mobileNumber}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, color = TimeboundTextSecondary)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it
                        errorMsg = null
                    },
                    label = {
                        Text(if (isReassign) "Reassignment Reason (mandatory) *" else "Assignment Note (optional)")
                    },
                    placeholder = {
                        Text(if (isReassign) "e.g. Prior seller rejected due to lane capacity" else "e.g. North India lane specialist")
                    },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("assign_seller_reason_input")
                )

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = sellers.firstOrNull { it.id == selectedSellerId }
                    if (chosen == null) {
                        errorMsg = "Select an active Seller."
                        return@Button
                    }
                    if (isReassign && reason.trim().length < 3) {
                        errorMsg = "Provide a reassignment reason (min 3 characters)."
                        return@Button
                    }
                    onConfirmAssign(chosen, reason.trim())
                },
                enabled = sellers.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_assign_seller_btn")
            ) {
                Text(if (isReassign) "Reassign Now" else "Assign Seller", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}
