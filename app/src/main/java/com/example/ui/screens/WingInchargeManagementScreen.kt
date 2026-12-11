package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.example.data.model.SchoolWing
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.WingAccessLevel
import com.example.data.model.WingAccessStatus
import com.example.data.model.WingModuleKey
import com.example.data.model.WingModulePermissionSet
import com.example.data.model.WingPermissionChangeEntry
import com.example.data.model.WingReportScope
import com.example.util.UnifiedTeacherRecord
import com.example.util.WingPermissionEngine

/**
 * Candidate user selectable by Super Admin / Principal for Wing In-charge assignment.
 */
data class WingCandidateUser(
    val uid: String,
    val userId: String,
    val name: String,
    val email: String,
    val currentRole: StaffRole
)

/**
 * Admin / Principal screen for assigning and managing upgraded Wing In-charge custom permissions.
 * Features:
 * - Zero implicit permissions: every wing, class-section, module, action, and report scope is explicit.
 * - Live quick actions: Edit, Switch Viewer Only <-> Limited Access, Suspend, Revoke, Reactivate.
 * - Immutable permission change history per Wing In-charge.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WingInchargeManagementScreen(
    ownerId: String,
    currentActorUid: String,
    currentActorName: String,
    currentActorRole: StaffRole,
    allTeacherGrants: List<TeacherPermissionGrant>,
    schoolStaffProfiles: List<StaffProfile>,
    unifiedTeachers: List<UnifiedTeacherRecord>,
    students: List<Student>,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSaveWingAssignment: (
        targetUid: String,
        targetUserId: String,
        targetName: String,
        targetEmail: String,
        accessLevel: WingAccessLevel,
        accessStatus: WingAccessStatus,
        assignedWings: List<SchoolWing>,
        allowedClassSections: List<String>,
        modulePermissions: Map<WingModuleKey, WingModulePermissionSet>,
        reportScopes: Set<WingReportScope>,
        crossWingReportWings: List<SchoolWing>,
        crossWingReportModules: Set<WingModuleKey>,
        startDateIso: String,
        expiryDateIso: String,
        reason: String,
        onComplete: (Boolean) -> Unit
    ) -> Unit,
    onUpdateWingStatus: (
        grant: TeacherPermissionGrant,
        newStatus: WingAccessStatus,
        newLevel: WingAccessLevel,
        reason: String
    ) -> Unit
) {
    BackHandler { onBack() }

    val canManage = currentActorRole.isAdminOrPrincipal

    // Build deduplicated selectable candidates from existing staff & unified teachers
    val candidates = remember(schoolStaffProfiles, unifiedTeachers, currentActorUid, currentActorRole) {
        val map = linkedMapOf<String, WingCandidateUser>()
        schoolStaffProfiles.forEach { sp ->
            val uid = sp.userId.ifBlank { sp.id }.trim()
            if (uid.isNotBlank() && WingPermissionEngine.canActorManageWingPermissions(currentActorRole, currentActorUid, uid)) {
                map[uid] = WingCandidateUser(
                    uid = uid,
                    userId = sp.resolvedUniqueId,
                    name = sp.displayName.ifBlank { sp.email.substringBefore("@") },
                    email = sp.email.trim(),
                    currentRole = StaffRole.safeValueOf(sp.role)
                )
            }
        }
        unifiedTeachers.forEach { ut ->
            val uid = ut.authUid.trim()
            if (uid.isNotBlank() && uid !in map && WingPermissionEngine.canActorManageWingPermissions(currentActorRole, currentActorUid, uid)) {
                map[uid] = WingCandidateUser(
                    uid = uid,
                    userId = ut.displayTeacherId,
                    name = ut.fullName.ifBlank { ut.normalizedEmail.substringBefore("@") },
                    email = ut.normalizedEmail,
                    currentRole = ut.role
                )
            }
        }
        map.values.sortedBy { it.name.lowercase() }
    }

    // Extract available sections per class from live students (with standard defaults A, B, C)
    val availableSectionsByClass = remember(students) {
        val byClass = mutableMapOf<String, MutableSet<String>>()
        students.forEach { st ->
            val cls = st.className.trim()
            val sec = st.section.trim().ifBlank { "A" }.uppercase()
            if (cls.isNotBlank()) {
                byClass.getOrPut(cls) { linkedSetOf("A", "B") }.add(sec)
            }
        }
        byClass.mapValues { (_, set) -> set.sorted() }
    }

    val wingGrants = remember(allTeacherGrants) {
        allTeacherGrants
            .filter { it.wingAccessEnabled || it.assignedWings.isNotEmpty() || it.wingPermissionHistory.isNotEmpty() }
            .sortedWith(
                compareByDescending<TeacherPermissionGrant> { it.wingStatusEnum == WingAccessStatus.ACTIVE }
                    .thenBy { it.teacherName.lowercase() }
            )
    }

    val activeCount = wingGrants.count { it.wingAccessEnabled && it.wingStatusEnum == WingAccessStatus.ACTIVE }
    val viewerOnlyCount = wingGrants.count {
        it.wingAccessEnabled && it.wingStatusEnum == WingAccessStatus.ACTIVE && it.wingLevelEnum == WingAccessLevel.VIEWER_ONLY
    }
    val inactiveCount = wingGrants.size - activeCount

    var showEditorForGrant by remember { mutableStateOf<TeacherPermissionGrant?>(null) }
    var showNewAssignmentEditor by remember { mutableStateOf(false) }
    var historyDialogGrant by remember { mutableStateOf<TeacherPermissionGrant?>(null) }
    var confirmActionState by remember { mutableStateOf<Triple<TeacherPermissionGrant, WingAccessStatus, WingAccessLevel>?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "विंग प्रभारी परमिशन प्रबंधन",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Wing In-Charge Custom Access Control",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("wing_mgmt_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (canManage) {
                ExtendedFloatingActionButton(
                    onClick = { showNewAssignmentEditor = true },
                    icon = { Icon(Icons.Default.Add, contentDescription = "Assign Wing In-charge") },
                    text = { Text("नया विंग प्रभारी असाइन करें") },
                    modifier = Modifier.testTag("wing_assign_new_fab")
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (!canManage) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "केवल सुपर एडमिन या अधिकृत प्राचार्य ही विंग प्रभारी अनुमतियाँ प्रबंधित कर सकते हैं।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                return@Scaffold
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Zero-Trust Summary Banner
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "सख्त कस्टम अनुमति नीति (Zero-Implicit Access)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "विंग असाइन करने से उस विंग की सभी कक्षाएँ स्वतः नहीं खुलतीं। केवल चयनित कक्षा-सेक्शन, चयनित मॉड्यूल और चयनित क्रियाएँ (View/Add/Edit/PDF) ही लाइव लागू होंगी।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SummaryStatPill("सक्रिय", activeCount.toString(), Modifier.weight(1f))
                                SummaryStatPill("Viewer Only", viewerOnlyCount.toString(), Modifier.weight(1f))
                                SummaryStatPill("निलंबित/निरस्त", inactiveCount.toString(), Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (wingGrants.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(44.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "अभी कोई विंग प्रभारी कॉन्फ़िगर नहीं है",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "नीचे दिए '+' बटन से किसी शिक्षक/उपयोगकर्ता को प्राइमरी, मिडिल या अन्य विंग की कस्टम अनुमतियाँ दें।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                items(wingGrants, key = { it.id.ifBlank { it.teacherUid } }) { grant ->
                    WingGrantCard(
                        grant = grant,
                        onEdit = { showEditorForGrant = grant },
                        onToggleViewerLimited = {
                            val nextLevel = if (grant.wingLevelEnum == WingAccessLevel.VIEWER_ONLY) {
                                WingAccessLevel.LIMITED_CLASS
                            } else {
                                WingAccessLevel.VIEWER_ONLY
                            }
                            confirmActionState = Triple(grant, WingAccessStatus.ACTIVE, nextLevel)
                        },
                        onSuspendOrResume = {
                            val nextStatus = if (grant.wingStatusEnum == WingAccessStatus.ACTIVE) {
                                WingAccessStatus.SUSPENDED
                            } else {
                                WingAccessStatus.ACTIVE
                            }
                            confirmActionState = Triple(grant, nextStatus, grant.wingLevelEnum)
                        },
                        onRevoke = {
                            confirmActionState = Triple(grant, WingAccessStatus.REVOKED, grant.wingLevelEnum)
                        },
                        onOpenHistory = { historyDialogGrant = grant }
                    )
                }
            }
        }
    }

    // Editor dialog for NEW assignment
    if (showNewAssignmentEditor) {
        WingInchargePermissionEditorSheet(
            existingGrant = null,
            candidates = candidates,
            availableSectionsByClass = availableSectionsByClass,
            onDismiss = { showNewAssignmentEditor = false },
            onSave = { uid, userId, name, email, level, status, wings, classSecs, modules, scopes, crossWings, crossMods, startIso, expiryIso, reason ->
                onSaveWingAssignment(
                    uid, userId, name, email, level, status, wings, classSecs, modules, scopes,
                    crossWings, crossMods, startIso, expiryIso, reason
                ) { ok ->
                    if (ok) showNewAssignmentEditor = false
                }
            }
        )
    }

    // Editor dialog for EDITING existing assignment
    showEditorForGrant?.let { editing ->
        WingInchargePermissionEditorSheet(
            existingGrant = editing,
            candidates = candidates,
            availableSectionsByClass = availableSectionsByClass,
            onDismiss = { showEditorForGrant = null },
            onSave = { uid, userId, name, email, level, status, wings, classSecs, modules, scopes, crossWings, crossMods, startIso, expiryIso, reason ->
                onSaveWingAssignment(
                    uid, userId, name, email, level, status, wings, classSecs, modules, scopes,
                    crossWings, crossMods, startIso, expiryIso, reason
                ) { ok ->
                    if (ok) showEditorForGrant = null
                }
            }
        )
    }

    // Quick status/level confirmation dialog
    confirmActionState?.let { (grant, nextStatus, nextLevel) ->
        AlertDialog(
            onDismissRequest = { confirmActionState = null },
            title = { Text("परिवर्तन की पुष्टि करें") },
            text = {
                Text(
                    "${grant.teacherName} की विंग प्रभारी पहुँच को:\n" +
                        "• स्थिति: ${nextStatus.hindiLabel} (${nextStatus.englishLabel})\n" +
                        "• स्तर: ${nextLevel.hindiLabel} (${nextLevel.englishLabel})\n" +
                        "पर तुरंत अपडेट किया जाएगा। क्या आप आगे बढ़ना चाहते हैं?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val reason = when {
                            nextStatus == WingAccessStatus.REVOKED -> "Admin revoked Wing In-charge access"
                            nextStatus == WingAccessStatus.SUSPENDED -> "Admin suspended Wing In-charge access"
                            nextLevel != grant.wingLevelEnum -> "Switched access level to ${nextLevel.englishLabel}"
                            else -> "Admin reactivated Wing In-charge access"
                        }
                        onUpdateWingStatus(grant, nextStatus, nextLevel, reason)
                        confirmActionState = null
                    },
                    modifier = Modifier.testTag("wing_confirm_status_button")
                ) { Text("पुष्टि करें") }
            },
            dismissButton = {
                TextButton(onClick = { confirmActionState = null }) { Text("रद्द करें") }
            }
        )
    }

    // Permission History Dialog
    historyDialogGrant?.let { grant ->
        WingPermissionHistoryDialog(
            teacherName = grant.teacherName,
            entries = grant.parsedWingPermissionHistory,
            onDismiss = { historyDialogGrant = null }
        )
    }
}

@Composable
private fun SummaryStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WingGrantCard(
    grant: TeacherPermissionGrant,
    onEdit: () -> Unit,
    onToggleViewerLimited: () -> Unit,
    onSuspendOrResume: () -> Unit,
    onRevoke: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val resolved = remember(grant) {
        WingPermissionEngine.evaluate(StaffRole.WING_INCHARGE, grant)
    }
    val statusContainerColor = when {
        resolved.isActiveNow && resolved.isViewerOnly -> MaterialTheme.colorScheme.tertiaryContainer
        resolved.isActiveNow -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val statusContentColor = when {
        resolved.isActiveNow && resolved.isViewerOnly -> MaterialTheme.colorScheme.onTertiaryContainer
        resolved.isActiveNow -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onErrorContainer
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wing_grant_card_${grant.teacherUid}"),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = grant.teacherName.ifBlank { "Staff" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (grant.teacherEmail.isNotBlank()) {
                        Text(
                            text = grant.teacherEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusContainerColor
                ) {
                    Text(
                        text = if (resolved.isActiveNow) resolved.primaryBannerLabel else resolved.effectiveStatus.englishLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusContentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = if (resolved.isActiveNow) resolved.detailedAccessLabel else resolved.inactiveReason,
                style = MaterialTheme.typography.bodySmall,
                color = if (resolved.isActiveNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Medium
            )

            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                grant.assignedWingEnums.forEach { wing ->
                    AssistChip(onClick = {}, label = { Text(wing.englishLabel, style = MaterialTheme.typography.labelSmall) })
                }
                if (grant.wingAllowedClassSections.isNotEmpty()) {
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                "कक्षाएँ: ${grant.wingAllowedClassSections.joinToString(", ") { it.replace("_", "-") }}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
                if (grant.crossWingReportWingEnums.isNotEmpty()) {
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                "क्रॉस-विंग रिपोर्ट: ${grant.crossWingReportWingEnums.joinToString(", ") { it.englishLabel.removeSuffix(" Wing") }}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }

            val activeModules = resolved.authorizedModules
            if (activeModules.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "अधिकृत मॉड्यूल (${activeModules.size}): ${activeModules.joinToString(", ") { it.englishLabel }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (grant.wingStartDateIso.isNotBlank() || grant.wingExpiryDateIso.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "अवधि: ${grant.wingStartDateIso.ifBlank { "तुरंत" }} → ${grant.wingExpiryDateIso.ifBlank { "कोई समाप्ति नहीं" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("wing_edit_btn_${grant.teacherUid}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("संपादित करें")
                }

                OutlinedButton(
                    onClick = onToggleViewerLimited,
                    modifier = Modifier.testTag("wing_switch_level_btn_${grant.teacherUid}")
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (grant.wingLevelEnum == WingAccessLevel.VIEWER_ONLY) "Limited करें" else "Viewer Only")
                }

                OutlinedButton(
                    onClick = onSuspendOrResume,
                    modifier = Modifier.testTag("wing_suspend_btn_${grant.teacherUid}")
                ) {
                    Icon(
                        if (grant.wingStatusEnum == WingAccessStatus.ACTIVE) Icons.Default.PauseCircle else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (grant.wingStatusEnum == WingAccessStatus.ACTIVE) "निलंबित" else "पुनः सक्रिय")
                }

                if (grant.wingStatusEnum != WingAccessStatus.REVOKED) {
                    OutlinedButton(
                        onClick = onRevoke,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("wing_revoke_btn_${grant.teacherUid}")
                    ) {
                        Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("निरस्त (Revoke)")
                    }
                }

                TextButton(
                    onClick = onOpenHistory,
                    modifier = Modifier.testTag("wing_history_btn_${grant.teacherUid}")
                ) {
                    Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("इतिहास (${grant.wingPermissionHistory.size})")
                }
            }
        }
    }
}

@Composable
private fun WingPermissionHistoryDialog(
    teacherName: String,
    entries: List<WingPermissionChangeEntry>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.History, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("अनुमति इतिहास — $teacherName", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            if (entries.isEmpty()) {
                Text("अभी कोई अनुमति परिवर्तन इतिहास दर्ज नहीं है।")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(entries) { entry ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${entry.changedByName} (${entry.changedByRole})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = entry.changedDateTimeIst,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (entry.reason.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "कारण: ${entry.reason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "पूर्व: ${entry.previousPermissionsSummary}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "नया: ${entry.newPermissionsSummary}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("बंद करें")
            }
        }
    )
}
