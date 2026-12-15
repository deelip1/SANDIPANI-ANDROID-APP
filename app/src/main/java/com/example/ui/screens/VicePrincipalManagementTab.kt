package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.util.DynamicRbacEngine
import com.example.util.OWNER_ROLE_DISPLAY
import com.example.util.PrincipalAppointmentStatus
import com.example.util.VicePrincipalAppointmentRecord
import com.example.util.VicePrincipalWingScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Super-Admin-only Vice Principal Appointment & Management panel inside Owner Console.
 * Supports appointing either an Overall School Vice Principal or Wing-Assigned Vice Principal(s),
 * toggling Active/Inactive status, revoking roles, reviewing full appointment history, and
 * jumping directly to Vice Principal permissions in the centralized Role Matrix.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VicePrincipalManagementTab(
    settings: SchoolSettings,
    staffProfiles: List<StaffProfile>,
    isBusy: Boolean,
    defaultNotifyUsers: Boolean,
    onAppointVicePrincipal: (
        targetUid: String,
        targetName: String,
        targetEmail: String,
        employeeId: String,
        designation: String,
        wingScope: VicePrincipalWingScope,
        effectiveFromDate: String,
        effectiveToDate: String,
        remarks: String,
        notifyUsers: Boolean
    ) -> Unit,
    onUpdateVicePrincipalStatus: (
        appointmentId: String,
        targetUid: String,
        newStatus: PrincipalAppointmentStatus,
        remarks: String,
        notifyUsers: Boolean
    ) -> Unit,
    onJumpToVicePrincipalPermissions: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCandidate by remember { mutableStateOf<StaffProfile?>(null) }
    var selectedWingScope by remember { mutableStateOf(VicePrincipalWingScope.ALL_SCHOOL) }
    var effectiveFrom by remember {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
    }
    var effectiveTo by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }
    var showConfirmAppointDialog by remember { mutableStateOf(false) }
    var dialogNotifyUsers by remember(defaultNotifyUsers) { mutableStateOf(defaultNotifyUsers) }
    var statusActionTarget by remember {
        mutableStateOf<Pair<VicePrincipalAppointmentRecord, PrincipalAppointmentStatus>?>(null)
    }
    var statusActionRemark by remember { mutableStateOf("") }

    val eligibleCandidates = remember(staffProfiles, searchQuery, settings.ownerId) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        staffProfiles
            .filter { profile ->
                val email = profile.email.trim().lowercase(Locale.ROOT)
                val uid = profile.userId.ifBlank { profile.id }
                uid != settings.ownerId && !DynamicRbacEngine.isVerifiedOwnerEmail(email)
            }
            .filter { profile ->
                if (q.isBlank()) true
                else profile.displayName.lowercase(Locale.ROOT).contains(q) ||
                    profile.email.lowercase(Locale.ROOT).contains(q) ||
                    profile.employeeId.lowercase(Locale.ROOT).contains(q) ||
                    profile.staffUniqueId.lowercase(Locale.ROOT).contains(q) ||
                    profile.designation.lowercase(Locale.ROOT).contains(q)
            }
            .sortedBy { it.displayName.lowercase(Locale.ROOT) }
    }

    val appointments = remember(settings.vicePrincipalAppointments) {
        settings.parsedVicePrincipalAppointments
    }
    val activeAppointments = remember(appointments) {
        appointments.filter { it.statusEnum == PrincipalAppointmentStatus.ACTIVE }
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("vice_principal_management_tab"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Governance Authority Banner + Active Vice Principals Overview
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.AdminPanelSettings,
                            contentDescription = "Vice Principal Governance",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "उप-प्राचार्य नियुक्ति एवं प्रबंधन (Vice Principal Management)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "केवल $OWNER_ROLE_DISPLAY द्वारा नियंत्रित • सक्रिय उप-प्राचार्य: ${activeAppointments.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }

                    if (activeAppointments.isEmpty()) {
                        Text(
                            text = "वर्तमान में कोई सक्रिय उप-प्राचार्य नियुक्त नहीं है। नीचे स्टाफ/शिक्षक सूची से चयन कर नियुक्ति करें।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        activeAppointments.forEach { appt ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("active_vp_card_${appt.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = appt.userName.ifBlank { appt.userEmail },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${appt.wingScopeEnum.labelHi} • ID: ${appt.employeeId.ifBlank { "-" }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${appt.designation.ifBlank { "Vice Principal" }} • प्रभावी: ${appt.effectiveFromDate.ifBlank { "तत्काल" }}" +
                                                    if (appt.effectiveToDate.isNotBlank()) " से ${appt.effectiveToDate}" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(20.dp)
                                        ) {
                                            Text(
                                                text = "सक्रिय (ACTIVE)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                statusActionRemark = ""
                                                statusActionTarget = appt to PrincipalAppointmentStatus.INACTIVE
                                            },
                                            enabled = !isBusy,
                                            modifier = Modifier.testTag("vp_deactivate_btn_${appt.id}")
                                        ) {
                                            Text("निष्क्रिय करें (Deactivate)")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                statusActionRemark = ""
                                                statusActionTarget = appt to PrincipalAppointmentStatus.REVOKED
                                            },
                                            enabled = !isBusy,
                                            modifier = Modifier.testTag("vp_revoke_btn_${appt.id}")
                                        ) {
                                            Text(
                                                "निरस्त करें (Revoke)",
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onJumpToVicePrincipalPermissions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vp_open_role_matrix_btn")
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("उप-प्राचार्य अनुमतियाँ (Role Matrix) कॉन्फ़िगर करें")
                    }
                }
            }
        }

        // 2. Appoint New Vice Principal Form
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.PersonAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "नया उप-प्राचार्य नियुक्त करें (Appoint Vice Principal)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("स्टाफ / शिक्षक खोजें (नाम, Employee ID, ईमेल, पद)") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vp_candidate_search_input")
                    )

                    if (eligibleCandidates.isEmpty()) {
                        Text(
                            text = "कोई सत्यापित स्टाफ सदस्य नहीं मिला।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            eligibleCandidates.take(8).forEach { candidate ->
                                val candUid = candidate.userId.ifBlank { candidate.id }
                                val isSelected = selectedCandidate?.let {
                                    (it.userId.ifBlank { it.id }) == candUid
                                } == true
                                val wingHint = candidate.assignedClasses.firstOrNull()?.let { cls ->
                                    "कक्षा $cls"
                                } ?: candidate.assignedClass.ifBlank { "विद्यालय स्टाफ" }

                                Surface(
                                    onClick = { selectedCandidate = candidate },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                    border = BorderStroke(
                                        if (isSelected) 1.5.dp else 1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("vp_candidate_card_$candUid")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.Badge,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = candidate.displayName.ifBlank { candidate.email },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "ID: ${candidate.employeeId.ifBlank { candidate.resolvedUniqueId }} • ${candidate.designation.ifBlank { candidate.roleEnum.hindiLabel }} • $wingHint",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (candidate.email.isNotBlank()) {
                                                Text(
                                                    text = candidate.email,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Text(
                        text = "कार्यक्षेत्र चुनें (Overall School या Wing-Assigned)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VicePrincipalWingScope.entries.forEach { scope ->
                            FilterChip(
                                selected = selectedWingScope == scope,
                                onClick = { selectedWingScope = scope },
                                label = { Text(scope.labelEn) },
                                modifier = Modifier.testTag("vp_wing_scope_${scope.name.lowercase(Locale.ROOT)}")
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = effectiveFrom,
                            onValueChange = { effectiveFrom = it.take(20) },
                            label = { Text("प्रभावी दिनांक (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("vp_effective_from_input")
                        )
                        OutlinedTextField(
                            value = effectiveTo,
                            onValueChange = { effectiveTo = it.take(20) },
                            label = { Text("समाप्ति दिनांक (वैकल्पिक)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("vp_effective_to_input")
                        )
                    }

                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it.take(300) },
                        label = { Text("नियुक्ति आदेश / टिप्पणी (Remarks)") },
                        singleLine = false,
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vp_remarks_input")
                    )

                    Button(
                        onClick = { showConfirmAppointDialog = true },
                        enabled = !isBusy && selectedCandidate != null,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("vp_appoint_submit_button")
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("उप-प्राचार्य नियुक्त करें (Confirm Appointment)")
                    }
                }
            }
        }

        // 3. Appointment History Log
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "उप-प्राचार्य नियुक्ति इतिहास (${appointments.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (appointments.isEmpty()) {
            item {
                Text(
                    text = "अभी तक कोई उप-प्राचार्य नियुक्ति इतिहास दर्ज नहीं है।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(appointments, key = { it.id.ifBlank { "${it.userUid}_${it.appointedAtMillis}" } }) { rec ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = rec.userName.ifBlank { rec.userEmail },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = rec.statusEnum.labelHi,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (rec.statusEnum == PrincipalAppointmentStatus.ACTIVE) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                        }
                        Text(
                            text = "${rec.wingScopeEnum.labelHi} • प्रभावी: ${rec.effectiveFromDate.ifBlank { "-" }}" +
                                if (rec.effectiveToDate.isNotBlank()) " से ${rec.effectiveToDate}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (rec.appointedAtMillis > 0L) {
                            Text(
                                text = "नियुक्तकर्ता: ${rec.appointedByName} • ${dateFmt.format(Date(rec.appointedAtMillis))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (rec.remarks.isNotBlank()) {
                            Text(
                                text = "टिप्पणी: ${rec.remarks}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        if (rec.statusEnum != PrincipalAppointmentStatus.ACTIVE) {
                            TextButton(
                                onClick = {
                                    statusActionRemark = ""
                                    statusActionTarget = rec to PrincipalAppointmentStatus.ACTIVE
                                },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("vp_reactivate_btn_${rec.id}")
                            ) {
                                Text("पुनः सक्रिय करें (Re-Activate)")
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirmation Dialog for New Appointment
    val candidate = selectedCandidate
    if (showConfirmAppointDialog && candidate != null) {
        AlertDialog(
            onDismissRequest = { showConfirmAppointDialog = false },
            title = { Text("उप-प्राचार्य नियुक्ति की पुष्टि") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "क्या आप '${candidate.displayName}' (${candidate.employeeId.ifBlank { candidate.resolvedUniqueId }}) को " +
                            "'${selectedWingScope.labelHi}' हेतु उप-प्राचार्य (Vice Principal) नियुक्त करना चाहते हैं?\n\n" +
                            "नोट: यह भूमिका सुपर एडमिन अधिकार नहीं देती; अनुमतियाँ Role Matrix से नियंत्रित होंगी।",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = dialogNotifyUsers,
                            onCheckedChange = { dialogNotifyUsers = it }
                        )
                        Text(
                            text = "नियुक्त यूज़र को नोटिफिकेशन भेजें",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmAppointDialog = false
                        onAppointVicePrincipal(
                            candidate.userId.ifBlank { candidate.id },
                            candidate.displayName,
                            candidate.email,
                            candidate.employeeId.ifBlank { candidate.resolvedUniqueId },
                            candidate.designation.ifBlank { "उप-प्राचार्य (Vice Principal)" },
                            selectedWingScope,
                            effectiveFrom,
                            effectiveTo,
                            remarks,
                            dialogNotifyUsers
                        )
                        selectedCandidate = null
                        remarks = ""
                        effectiveTo = ""
                    },
                    modifier = Modifier.testTag("vp_confirm_appoint_dialog_btn")
                ) {
                    Text("हाँ, नियुक्त करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmAppointDialog = false }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    // Confirmation Dialog for Activate / Deactivate / Revoke
    val statusPair = statusActionTarget
    if (statusPair != null) {
        val (targetRecord, targetStatus) = statusPair
        AlertDialog(
            onDismissRequest = { statusActionTarget = null },
            title = { Text("उप-प्राचार्य स्थिति परिवर्तन: ${targetStatus.labelEn}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${targetRecord.userName} (${targetRecord.wingScopeEnum.labelHi}) की स्थिति '${targetStatus.labelHi}' की जाएगी।",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = statusActionRemark,
                        onValueChange = { statusActionRemark = it.take(250) },
                        label = { Text("कारण / टिप्पणी (वैकल्पिक)") },
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        statusActionTarget = null
                        onUpdateVicePrincipalStatus(
                            targetRecord.id,
                            targetRecord.userUid,
                            targetStatus,
                            statusActionRemark,
                            defaultNotifyUsers
                        )
                    },
                    modifier = Modifier.testTag("vp_confirm_status_dialog_btn")
                ) {
                    Text("पुष्टि करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { statusActionTarget = null }) {
                    Text("रद्द करें")
                }
            }
        )
    }
}
