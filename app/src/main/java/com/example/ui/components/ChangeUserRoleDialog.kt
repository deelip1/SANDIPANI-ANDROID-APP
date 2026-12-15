package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.StaffRole
import com.example.ui.theme.RoyalIndigo

/**
 * All assignable roles created in the application, ordered logically for administrators.
 * Note: SUPER_ADMIN is permanently reserved for the verified Owner (Deelip Jaiswal).
 */
val ALL_CREATED_ASSIGNABLE_ROLES: List<StaffRole> = listOf(
    StaffRole.PRINCIPAL,
    StaffRole.VICE_PRINCIPAL,
    StaffRole.ADMIN,
    StaffRole.WING_INCHARGE,
    StaffRole.COUNSELOR,
    StaffRole.TEACHER,
    StaffRole.COMPUTER_OPERATOR,
    StaffRole.REPORT_VIEWER,
    StaffRole.STAFF,
    StaffRole.BUS_INCHARGE,
    StaffRole.BUS_STAFF,
    StaffRole.DRIVER,
    StaffRole.CONDUCTOR,
    StaffRole.PARENT,
    StaffRole.STUDENT
)

fun assignableRolesForActor(isVerifiedSuperAdminOwner: Boolean): List<StaffRole> =
    if (isVerifiedSuperAdminOwner) {
        ALL_CREATED_ASSIGNABLE_ROLES
    } else {
        ALL_CREATED_ASSIGNABLE_ROLES.filter { it != StaffRole.PRINCIPAL && it != StaffRole.SUPER_ADMIN }
    }

/**
 * Unified searchable dialog allowing Super Admin / Principal to change ANY user's role
 * into ANY present created role in the application.
 */
@Composable
fun ChangeUserRoleDialog(
    userName: String,
    userIdentifier: String,
    currentRole: StaffRole,
    isVerifiedSuperAdminOwner: Boolean,
    isBusy: Boolean = false,
    onConfirmRoleChange: (StaffRole) -> Unit,
    onDismiss: () -> Unit
) {
    val allowedRoles = remember(isVerifiedSuperAdminOwner) {
        assignableRolesForActor(isVerifiedSuperAdminOwner)
    }
    var selectedRole by remember(currentRole) { mutableStateOf(currentRole) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredRoles = remember(allowedRoles, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) allowedRoles else allowedRoles.filter { role ->
            role.englishLabel.lowercase().contains(q) ||
                role.hindiLabel.lowercase().contains(q) ||
                role.name.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.AdminPanelSettings,
                contentDescription = null,
                tint = RoyalIndigo,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "यूज़र की भूमिका बदलें (Change User Role)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$userName • $userIdentifier",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "वर्तमान भूमिका: ${currentRole.hindiLabel} (${currentRole.englishLabel})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("कोई भी भूमिका खोजें (जैसे Vice Principal, Wing In-charge)...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "साफ़ करें")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_user_role_search")
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredRoles, key = { it.name }) { role ->
                        val isSelected = selectedRole == role
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) RoyalIndigo else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedRole = role }
                                .testTag("change_role_option_${role.name}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedRole = role }
                                )
                                Spacer(Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${role.hindiLabel} (${role.englishLabel})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Role Key: ${role.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmRoleChange(selectedRole) },
                enabled = !isBusy && selectedRole != currentRole,
                modifier = Modifier.testTag("confirm_change_user_role_btn")
            ) {
                Text("रोल अपडेट करें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("रद्द करें")
            }
        }
    )
}
