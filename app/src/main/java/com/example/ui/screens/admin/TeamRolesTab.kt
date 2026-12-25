package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UserRole
import com.example.firebase.FtlRateRepository
import com.example.ui.MainViewModel
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundCanvas
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.launch

/**
 * Owner/Admin central Firestore RBAC role management tab (/roles/{uid}).
 * Assigns SUPPLY_TEAM, OPERATIONS, ADMIN, OWNER, DRIVER, or CUSTOMER roles securely.
 */
@Composable
fun TeamRolesTab(
    viewModel: MainViewModel,
    ftlRateRepository: FtlRateRepository?
) {
    val scope = rememberCoroutineScope()
    var targetUid by remember { mutableStateOf("") }
    var targetEmail by remember { mutableStateOf("") }
    var targetName by remember { mutableStateOf("") }
    var targetEmployeeId by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(UserRole.SELLER) }
    var isActive by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val roles by remember(ftlRateRepository) {
        ftlRateRepository?.observeAllRoles() ?: kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TimeboundWhite,
                border = BorderStroke(1.dp, TimeboundBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Assign Cloud Team Role", style = MaterialTheme.typography.titleMedium.copy(color = TimeboundNavy, fontWeight = FontWeight.Bold))
                    if (ftlRateRepository == null || ftlRateRepository.currentUidOrNull() == null) {
                        Text(
                            "Sign in with Google as the Owner/Admin to manage central Firestore roles (/roles/{uid}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TimeboundTextSecondary
                        )
                    } else {
                        OutlinedTextField(
                            value = targetUid,
                            onValueChange = { targetUid = it },
                            label = { Text("Firebase User UID *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("role_uid_input")
                        )
                        OutlinedTextField(
                            value = targetEmail,
                            onValueChange = { targetEmail = it },
                            label = { Text("Email (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = targetName,
                            onValueChange = { targetName = it },
                            label = { Text("Display Name (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = targetEmployeeId,
                            onValueChange = { targetEmployeeId = it.uppercase() },
                            label = { Text("Employee ID (e.g. EMP-SL-103)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("role_employee_id_input")
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(
                                listOf(UserRole.SELLER, UserRole.SUPPLY_TEAM, UserRole.OPERATIONS, UserRole.ADMIN, UserRole.OWNER, UserRole.CUSTOMER)
                            ) { roleOption ->
                                FilterChip(
                                    selected = selectedRole == roleOption,
                                    onClick = { selectedRole = roleOption },
                                    label = { Text(roleOption) },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Role Active", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = isActive, onCheckedChange = { isActive = it })
                        }
                        if (errorMsg != null) {
                            Text(errorMsg!!, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed))
                        }
                        Button(
                            onClick = {
                                errorMsg = null
                                scope.launch {
                                    ftlRateRepository.assignRole(
                                        targetUid = targetUid,
                                        targetEmail = targetEmail,
                                        targetDisplayName = targetName,
                                        role = selectedRole,
                                        active = isActive,
                                        employeeId = targetEmployeeId
                                    ).onSuccess {
                                        viewModel.showMessage("Role $selectedRole assigned.")
                                        targetUid = ""
                                        targetEmail = ""
                                        targetName = ""
                                        targetEmployeeId = ""
                                    }.onFailure { errorMsg = it.message }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("assign_role_btn")
                        ) {
                            Text("Save Role Assignment", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        items(roles, key = { it.id }) { assignment ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = TimeboundWhite,
                border = BorderStroke(1.dp, TimeboundBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(assignment.displayName.ifBlank { assignment.email.ifBlank { assignment.userId } }, fontWeight = FontWeight.SemiBold)
                        Text(assignment.userId, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, color = TimeboundTextSecondary))
                    }
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Surface(shape = RoundedCornerShape(999.dp), color = if (assignment.active) TimeboundCanvas else Color(0xFFFEE2E2)) {
                        Text(
                            text = "${assignment.role}${if (!assignment.active) " (Off)" else ""}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
