package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLog
import com.example.data.model.AuditLogAction
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.util.DynamicPermissionKey
import com.example.util.DynamicRbacEngine
import com.example.util.OWNER_ROLE_DISPLAY
import com.example.util.PrincipalAppointmentRecord
import com.example.util.PrincipalAppointmentStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class OwnerConsoleTab(val labelHi: String, val labelEn: String) {
    PRINCIPAL_MGMT("प्राचार्य नियुक्ति", "Principal Management"),
    ROLE_MATRIX("रोल अनुमति मैट्रिक्स", "Role Matrix"),
    USER_OVERRIDES("यूज़र ओवरराइड", "User Overrides"),
    AUDIT_TRAIL("ऑडिट लॉग", "Audit Trail")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerSuperAdminConsoleScreen(
    isVerifiedSuperAdminOwner: Boolean,
    settings: SchoolSettings,
    staffProfiles: List<StaffProfile>,
    auditLogs: List<AuditLog>,
    isBusy: Boolean,
    onSaveDynamicPermissionMatrix: (
        roleMatrix: Map<String, Map<String, Boolean>>,
        userOverrides: Map<String, Map<String, Boolean>>,
        summary: String
    ) -> Unit,
    onAppointPrincipal: (
        targetUid: String,
        targetName: String,
        targetEmail: String,
        employeeId: String,
        designation: String,
        effectiveFromDate: String,
        effectiveToDate: String,
        remarks: String
    ) -> Unit,
    onUpdatePrincipalStatus: (
        appointmentId: String,
        targetUid: String,
        newStatus: PrincipalAppointmentStatus,
        remarks: String
    ) -> Unit,
    onBack: () -> Unit,
    onSaveDynamicPermissionMatrixWithResult: ((
        roleMatrix: Map<String, Map<String, Boolean>>,
        userOverrides: Map<String, Map<String, Boolean>>,
        summary: String,
        notifyUsers: Boolean,
        broadcastToAll: Boolean,
        affectedUids: List<String>,
        onResult: (Boolean, String?) -> Unit
    ) -> Unit)? = null,
    onToggleSuperAdminNotifications: ((Boolean) -> Unit)? = null,
    onSetSchoolDefaultTheme: ((com.example.util.AppThemeOption, Boolean) -> Unit)? = null,
    onAppointPrincipalWithNotify: ((
        targetUid: String,
        targetName: String,
        targetEmail: String,
        employeeId: String,
        designation: String,
        effectiveFromDate: String,
        effectiveToDate: String,
        remarks: String,
        notifyUsers: Boolean
    ) -> Unit)? = null,
    onUpdatePrincipalStatusWithNotify: ((
        appointmentId: String,
        targetUid: String,
        newStatus: PrincipalAppointmentStatus,
        remarks: String,
        notifyUsers: Boolean
    ) -> Unit)? = null,
    onOpenLiveRolePreview: (() -> Unit)? = null
) {
    BackHandler { onBack() }

    if (!isVerifiedSuperAdminOwner) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Owner / Super Admin Console") },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("owner_console_back")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { inner ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = "Locked",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            "Access Restricted — Owner / Super Admin Only",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            "केवल सत्यापित Owner / Super Admin ($OWNER_ROLE_DISPLAY) ही प्राचार्य नियुक्ति तथा डायनामिक भूमिका-अनुमति मैट्रिक्स का प्रबंधन कर सकते हैं।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Button(onClick = onBack) { Text("वापस जाएँ") }
                    }
                }
            }
        }
        return
    }

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var focusedMatrixRole by remember { mutableStateOf(StaffRole.PRINCIPAL) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var isSavingMatrix by remember { mutableStateOf(false) }
    var matrixErrorBanner by remember { mutableStateOf<String?>(null) }

    // Hydrate sensible defaults (including Wing In-charge) without overwriting saved Super Admin edits
    var draftRoleMatrix by remember(settings.rolePermissionsMatrix) {
        mutableStateOf(
            DynamicRbacEngine.hydrateMissingRoleDefaults(settings.rolePermissionsMatrix)
        )
    }
    var draftUserOverrides by remember(settings.userPermissionOverrides) {
        mutableStateOf(
            settings.userPermissionOverrides.mapValues { (_, perms) -> perms.toMap() }
        )
    }

    var masterNotifyEnabled by remember(settings.superAdminNotificationsEnabled) {
        mutableStateOf(settings.superAdminNotificationsEnabled)
    }
    var matrixNotifyUsers by remember(settings.superAdminNotificationsEnabled) {
        mutableStateOf(settings.superAdminNotificationsEnabled)
    }
    var matrixBroadcastAll by remember { mutableStateOf(false) }
    var userOverrideNotifyTarget by remember(settings.superAdminNotificationsEnabled) {
        mutableStateOf(settings.superAdminNotificationsEnabled)
    }

    val performFastMatrixSave: (String, Boolean, Boolean, List<String>) -> Unit = { summary, notifyUsers, broadcastAll, affectedUids ->
        matrixErrorBanner = null
        if (onSaveDynamicPermissionMatrixWithResult != null) {
            isSavingMatrix = true
            onSaveDynamicPermissionMatrixWithResult(
                draftRoleMatrix,
                draftUserOverrides,
                summary,
                notifyUsers,
                broadcastAll,
                affectedUids
            ) { success, errMsg ->
                isSavingMatrix = false
                if (success) {
                    matrixErrorBanner = null
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (notifyUsers) {
                                "अनुमतियाँ सेव की गईं व प्रभावित यूज़र्स को सूचित किया गया।"
                            } else {
                                "अनुमतियाँ साइलेंट सेव की गईं (यूज़र नोटिफिकेशन OFF)।"
                            }
                        )
                    }
                } else {
                    matrixErrorBanner = errMsg ?: "Firestore में अनुमतियाँ सेव करने में त्रुटि हुई।"
                }
            }
        } else {
            onSaveDynamicPermissionMatrix(draftRoleMatrix, draftUserOverrides, summary)
            scope.launch {
                snackbarHostState.showSnackbar("अनुमतियाँ सेव करने का अनुरोध भेजा गया।")
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Super Admin Governance Console",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            OWNER_ROLE_DISPLAY,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("owner_console_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (onOpenLiveRolePreview != null) {
                        TextButton(
                            onClick = onOpenLiveRolePreview,
                            modifier = Modifier.testTag("owner_console_live_preview_btn")
                        ) {
                            Text(
                                text = "लाइव प्रीव्यू",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Visible Firestore Save Error Banner (never hangs silently)
            matrixErrorBanner?.let { errText ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("role_matrix_error_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "सेव त्रुटि: $errText",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { matrixErrorBanner = null }) {
                            Text("बंद करें", color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }
            // Verified Owner Identity Strip + Master Super Admin Notification Toggle + School Default Theme
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Filled.GppGood,
                            contentDescription = "Verified Owner",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                OWNER_ROLE_DISPLAY,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                "सत्यापित ओनर खाता (Protected) • सभी अनुमतियाँ लाइव लागू होती हैं",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }

                    // PART 3: Master Toggle — Send Notifications for Super Admin Actions (ON / OFF)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        border = BorderStroke(
                            1.dp,
                            if (masterNotifyEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (masterNotifyEnabled) {
                                        "Super Admin कार्य नोटिफिकेशन: ON"
                                    } else {
                                        "Super Admin कार्य नोटिफिकेशन: OFF (Silent Mode)"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (masterNotifyEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (masterNotifyEnabled) {
                                        "ON: अनुमति/रोल बदलाव पर प्रभावित यूज़र्स को नोटिफिकेशन व बेल बैज मिलेगा।"
                                    } else {
                                        "OFF: बदलाव चुपचाप सेव होंगे (कोई यूज़र अलर्ट नहीं, केवल निजी ऑडिट लॉग)।"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = masterNotifyEnabled,
                                onCheckedChange = { enabled ->
                                    masterNotifyEnabled = enabled
                                    matrixNotifyUsers = enabled
                                    userOverrideNotifyTarget = enabled
                                    onToggleSuperAdminNotifications?.invoke(enabled)
                                },
                                modifier = Modifier.testTag("super_admin_master_notification_switch")
                            )
                        }
                    }

                    // PART 1: School-Wide Default Theme Quick Strip
                    if (onSetSchoolDefaultTheme != null) {
                        val currentDefaultTheme = remember(settings.defaultSchoolTheme) {
                            com.example.util.AppThemeOption.fromName(settings.defaultSchoolTheme)
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item {
                                Text(
                                    text = "डिफ़ॉल्ट थीम:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            items(com.example.util.AppThemeOption.entries, key = { it.name }) { themeOpt ->
                                FilterChip(
                                    selected = themeOpt == currentDefaultTheme,
                                    onClick = {
                                        onSetSchoolDefaultTheme(themeOpt, masterNotifyEnabled)
                                    },
                                    label = { Text(themeOpt.titleEn.substringBefore(" (")) },
                                    modifier = Modifier.testTag("school_default_theme_chip_${themeOpt.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTabIndex,
                edgePadding = 12.dp
            ) {
                OwnerConsoleTab.entries.forEachIndexed { idx, tab ->
                    Tab(
                        selected = selectedTabIndex == idx,
                        onClick = { selectedTabIndex = idx },
                        modifier = Modifier.testTag("owner_tab_${tab.name.lowercase()}"),
                        text = {
                            Text(
                                "${tab.labelHi}\n${tab.labelEn}",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 2
                            )
                        }
                    )
                }
            }

            when (OwnerConsoleTab.entries[selectedTabIndex]) {
                OwnerConsoleTab.PRINCIPAL_MGMT -> PrincipalManagementTab(
                    settings = settings,
                    staffProfiles = staffProfiles,
                    isBusy = isBusy,
                    defaultNotifyUsers = masterNotifyEnabled,
                    onAppointPrincipal = { uid, name, email, empId, desig, fromDate, toDate, rem, notify ->
                        if (onAppointPrincipalWithNotify != null) {
                            onAppointPrincipalWithNotify(uid, name, email, empId, desig, fromDate, toDate, rem, notify)
                        } else {
                            onAppointPrincipal(uid, name, email, empId, desig, fromDate, toDate, rem)
                        }
                    },
                    onUpdatePrincipalStatus = { apptId, targetUid, newStatus, rem, notify ->
                        if (onUpdatePrincipalStatusWithNotify != null) {
                            onUpdatePrincipalStatusWithNotify(apptId, targetUid, newStatus, rem, notify)
                        } else {
                            onUpdatePrincipalStatus(apptId, targetUid, newStatus, rem)
                        }
                    },
                    onJumpToPrincipalPermissions = {
                        focusedMatrixRole = StaffRole.PRINCIPAL
                        selectedTabIndex = OwnerConsoleTab.ROLE_MATRIX.ordinal
                    }
                )

                OwnerConsoleTab.ROLE_MATRIX -> RolePermissionMatrixTab(
                    selectedRole = focusedMatrixRole,
                    onSelectRole = { focusedMatrixRole = it },
                    draftRoleMatrix = draftRoleMatrix,
                    onTogglePermission = { role, perm, enabled ->
                        val updatedRoleMap = (draftRoleMatrix[role.name].orEmpty() + (perm.key to enabled))
                        draftRoleMatrix = draftRoleMatrix + (role.name to updatedRoleMap)
                    },
                    onResetRoleDefaults = { role ->
                        val defaults = DynamicRbacEngine.defaultPermissionsForRole(role)
                            .mapKeys { it.key.key }
                        draftRoleMatrix = draftRoleMatrix + (role.name to defaults)
                    },
                    notifyUsers = matrixNotifyUsers,
                    onToggleNotifyUsers = { matrixNotifyUsers = it },
                    broadcastToAll = matrixBroadcastAll,
                    onToggleBroadcastToAll = { matrixBroadcastAll = it },
                    isBusy = isBusy || isSavingMatrix,
                    onSaveMatrix = {
                        val affectedRoleUids = staffProfiles
                            .filter {
                                val u = it.userId.ifBlank { it.id }
                                u.isNotBlank() && settings.roleForUser(u, it.email) == focusedMatrixRole
                            }
                            .map { it.userId.ifBlank { it.id } }
                        performFastMatrixSave(
                            "Super Admin updated live Role Permission Matrix (focused role: ${focusedMatrixRole.hindiLabel})",
                            matrixNotifyUsers,
                            matrixBroadcastAll,
                            affectedRoleUids
                        )
                    }
                )

                OwnerConsoleTab.USER_OVERRIDES -> UserPermissionOverridesTab(
                    settings = settings,
                    staffProfiles = staffProfiles,
                    draftRoleMatrix = draftRoleMatrix,
                    draftUserOverrides = draftUserOverrides,
                    onSetUserOverride = { uid, permKey, value ->
                        val current = draftUserOverrides[uid].orEmpty().toMutableMap()
                        if (value == null) {
                            current.remove(permKey)
                        } else {
                            current[permKey] = value
                        }
                        draftUserOverrides = if (current.isEmpty()) {
                            draftUserOverrides - uid
                        } else {
                            draftUserOverrides + (uid to current)
                        }
                    },
                    notifyAffectedUser = userOverrideNotifyTarget,
                    onToggleNotifyAffectedUser = { userOverrideNotifyTarget = it },
                    isBusy = isBusy || isSavingMatrix,
                    onSaveOverrides = { targetLabel, targetUid ->
                        performFastMatrixSave(
                            "Super Admin updated individual permission overrides ($targetLabel)",
                            userOverrideNotifyTarget,
                            false,
                            listOfNotNull(targetUid.takeIf { it.isNotBlank() })
                        )
                    }
                )

                OwnerConsoleTab.AUDIT_TRAIL -> GovernanceAuditTrailTab(auditLogs = auditLogs)
            }
        }
    }
}

@Composable
private fun PrincipalManagementTab(
    settings: SchoolSettings,
    staffProfiles: List<StaffProfile>,
    isBusy: Boolean,
    defaultNotifyUsers: Boolean,
    onAppointPrincipal: (String, String, String, String, String, String, String, String, Boolean) -> Unit,
    onUpdatePrincipalStatus: (String, String, PrincipalAppointmentStatus, String, Boolean) -> Unit,
    onJumpToPrincipalPermissions: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCandidate by remember { mutableStateOf<StaffProfile?>(null) }
    var effectiveFrom by remember {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
    }
    var effectiveTo by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }
    var showConfirmAppointDialog by remember { mutableStateOf(false) }
    var dialogNotifyUsers by remember(defaultNotifyUsers) { mutableStateOf(defaultNotifyUsers) }
    var statusActionTarget by remember { mutableStateOf<Pair<PrincipalAppointmentRecord, PrincipalAppointmentStatus>?>(null) }
    var statusActionRemark by remember { mutableStateOf("") }

    val eligibleCandidates = remember(staffProfiles, searchQuery, settings.ownerId) {
        val q = searchQuery.trim().lowercase()
        staffProfiles
            .filter { profile ->
                val uid = profile.userId.ifBlank { profile.id }
                uid.isNotBlank() &&
                    uid != settings.ownerId &&
                    !DynamicRbacEngine.isVerifiedOwnerEmail(profile.email)
            }
            .filter { profile ->
                if (q.isBlank()) true
                else profile.displayName.lowercase().contains(q) ||
                    profile.email.lowercase().contains(q) ||
                    profile.employeeId.lowercase().contains(q) ||
                    profile.resolvedUniqueId.lowercase().contains(q) ||
                    profile.designation.lowercase().contains(q)
            }
            .sortedBy { it.displayName.lowercase() }
    }

    val appointments = remember(settings.principalAppointments) {
        settings.parsedPrincipalAppointments.sortedByDescending { it.appointedAtMillis }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "नया प्राचार्य नियुक्त करें (Appoint Principal)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        "केवल Owner / Super Admin ही किसी सत्यापित स्टाफ सदस्य को प्राचार्य भूमिका सौंप सकते हैं। Admin या Principal इस भूमिका को बना या बदल नहीं सकते।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = onJumpToPrincipalPermissions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("jump_principal_permissions_btn")
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Principal की लाइव अनुमतियाँ (Print/PDF/Excel/Approval) सेट करें")
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("स्टाफ खोजें (नाम / Employee ID / ईमेल / पदनाम)") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("principal_candidate_search")
                    )

                    if (eligibleCandidates.isEmpty()) {
                        Text(
                            "कोई सत्यापित स्टाफ प्रोफ़ाइल नहीं मिली।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(eligibleCandidates.take(20), key = { it.userId.ifBlank { it.id } }) { prof ->
                                val isSelected = selectedCandidate?.id == prof.id
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedCandidate = prof },
                                    label = {
                                        val emp = prof.employeeId.ifBlank { prof.resolvedUniqueId }
                                        Text("${prof.displayName.ifBlank { prof.email }} ($emp)")
                                    }
                                )
                            }
                        }
                    }

                    selectedCandidate?.let { cand ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    cand.displayName.ifBlank { cand.email },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Employee ID: ${cand.employeeId.ifBlank { cand.resolvedUniqueId }} • पदनाम: ${cand.designation.ifBlank { "Staff" }}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "Email: ${cand.email.ifBlank { "-" }} • वर्तमान भूमिका: ${StaffRole.safeValueOf(cand.role).hindiLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = effectiveFrom,
                                onValueChange = { effectiveFrom = it },
                                label = { Text("प्रभावी दिनांक (From)") },
                                placeholder = { Text("YYYY-MM-DD") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = effectiveTo,
                                onValueChange = { effectiveTo = it },
                                label = { Text("समाप्ति दिनांक (Optional)") },
                                placeholder = { Text("YYYY-MM-DD") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = remarks,
                            onValueChange = { remarks = it },
                            label = { Text("नियुक्ति टिप्पणी / आदेश संख्या (Remarks)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { showConfirmAppointDialog = true },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("appoint_principal_btn")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("प्राचार्य (Principal) के रूप में नियुक्त करें")
                        }
                    }
                }
            }
        }

        item {
            Text(
                "प्राचार्य नियुक्ति इतिहास एवं प्रबंधन (${appointments.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (appointments.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Text(
                        "अभी तक कोई औपचारिक प्राचार्य नियुक्ति दर्ज नहीं की गई है। ऊपर से किसी सत्यापित स्टाफ सदस्य का चयन कर नियुक्ति करें।",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(appointments, key = { it.id.ifBlank { "${it.userUid}_${it.appointedAtMillis}" } }) { appt ->
                val isActive = appt.statusEnum == PrincipalAppointmentStatus.ACTIVE
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                appt.userName.ifBlank { appt.userEmail },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            AssistChip(
                                onClick = {},
                                label = { Text(appt.statusEnum.labelHi) }
                            )
                        }
                        Text(
                            "Emp ID: ${appt.employeeId.ifBlank { "-" }} • ${appt.designation.ifBlank { "Principal" }} • ${appt.userEmail}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "अवधि: ${appt.effectiveFromDate.ifBlank { "तत्काल" }} → ${appt.effectiveToDate.ifBlank { "निरंतर" }} • नियुक्तकर्ता: ${appt.appointedByName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (appt.remarks.isNotBlank()) {
                            Text(
                                "टिप्पणी: ${appt.remarks}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!isActive) {
                                Button(
                                    onClick = {
                                        statusActionRemark = ""
                                        statusActionTarget = appt to PrincipalAppointmentStatus.ACTIVE
                                    },
                                    enabled = !isBusy
                                ) { Text("सक्रिय करें") }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        statusActionRemark = ""
                                        statusActionTarget = appt to PrincipalAppointmentStatus.INACTIVE
                                    },
                                    enabled = !isBusy
                                ) { Text("निष्क्रिय करें") }
                                Button(
                                    onClick = {
                                        statusActionRemark = ""
                                        statusActionTarget = appt to PrincipalAppointmentStatus.REVOKED
                                    },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                ) { Text("निरस्त (Revoke)") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirmAppointDialog && selectedCandidate != null) {
        val cand = selectedCandidate!!
        AlertDialog(
            onDismissRequest = { showConfirmAppointDialog = false },
            icon = { Icon(Icons.Filled.Security, contentDescription = null) },
            title = { Text("प्राचार्य नियुक्ति की पुष्टि करें") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "क्या आप '${cand.displayName.ifBlank { cand.email }}' (${cand.employeeId.ifBlank { cand.resolvedUniqueId }}) को Principal के रूप में नियुक्त करना चाहते हैं?\n\nप्रभावी दिनांक: ${effectiveFrom.ifBlank { "आज से" }}\nयह क्रिया ऑडिट लॉग में स्थायी रूप से दर्ज होगी।"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "प्रभावित यूज़र को सूचित करें (Notify user)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = dialogNotifyUsers,
                            onCheckedChange = { dialogNotifyUsers = it },
                            modifier = Modifier.testTag("appoint_principal_notify_switch")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmAppointDialog = false
                        onAppointPrincipal(
                            cand.userId.ifBlank { cand.id },
                            cand.displayName.ifBlank { cand.email },
                            cand.email,
                            cand.employeeId.ifBlank { cand.resolvedUniqueId },
                            cand.designation.ifBlank { "Principal" },
                            effectiveFrom,
                            effectiveTo,
                            remarks,
                            dialogNotifyUsers
                        )
                        selectedCandidate = null
                        remarks = ""
                    }
                ) { Text("हाँ, नियुक्त करें") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmAppointDialog = false }) { Text("रद्द करें") }
            }
        )
    }

    statusActionTarget?.let { (appt, targetStatus) ->
        AlertDialog(
            onDismissRequest = { statusActionTarget = null },
            title = { Text("प्राचार्य स्थिति बदलें: ${targetStatus.labelHi}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${appt.userName} की प्राचार्य नियुक्ति स्थिति '${targetStatus.labelEn}' की जाएगी।")
                    OutlinedTextField(
                        value = statusActionRemark,
                        onValueChange = { statusActionRemark = it },
                        label = { Text("कारण / टिप्पणी (Remark)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "प्रभावित यूज़र को सूचित करें (Notify user)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = dialogNotifyUsers,
                            onCheckedChange = { dialogNotifyUsers = it },
                            modifier = Modifier.testTag("principal_status_notify_switch")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdatePrincipalStatus(appt.id, appt.userUid, targetStatus, statusActionRemark, dialogNotifyUsers)
                        statusActionTarget = null
                    }
                ) { Text("पुष्टि करें") }
            },
            dismissButton = {
                TextButton(onClick = { statusActionTarget = null }) { Text("रद्द करें") }
            }
        )
    }
}

@Composable
private fun RolePermissionMatrixTab(
    selectedRole: StaffRole,
    onSelectRole: (StaffRole) -> Unit,
    draftRoleMatrix: Map<String, Map<String, Boolean>>,
    onTogglePermission: (StaffRole, DynamicPermissionKey, Boolean) -> Unit,
    onResetRoleDefaults: (StaffRole) -> Unit,
    notifyUsers: Boolean,
    onToggleNotifyUsers: (Boolean) -> Unit,
    broadcastToAll: Boolean,
    onToggleBroadcastToAll: (Boolean) -> Unit,
    isBusy: Boolean,
    onSaveMatrix: () -> Unit
) {
    val currentMap = draftRoleMatrix[selectedRole.name].orEmpty()
    val groupedPerms = remember { DynamicPermissionKey.entries.groupBy { it.group } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "भूमिका चुनें (Select Role to Configure Live Permissions)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DynamicRbacEngine.MATRIX_ROLES, key = { it.name }) { role ->
                    FilterChip(
                        selected = role == selectedRole,
                        onClick = { onSelectRole(role) },
                        modifier = Modifier.testTag("matrix_role_chip_${role.name.lowercase()}"),
                        label = { Text(role.hindiLabel) }
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${selectedRole.hindiLabel} (${selectedRole.name})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            when (selectedRole) {
                                StaffRole.PRINCIPAL ->
                                    "डिफ़ॉल्ट: View Reports = ON, Print / PDF / Excel = OFF — आप नीचे से कभी भी ON/OFF कर सकते हैं।"
                                StaffRole.WING_INCHARGE ->
                                    "डिफ़ॉल्ट (विंग प्रभारी): Wing Dashboard, Master Timetable & Cross-Wing Assignment, Attendance/Rubric View = ON • Approve/Print/PDF/Excel/Governance = OFF (कभी भी संपादन योग्य)।"
                                else ->
                                    "नीचे किसी भी अनुमति को ON/OFF करें और Save दबाते ही यह लाइव लागू हो जाएगी।"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    IconButton(
                        onClick = { onResetRoleDefaults(selectedRole) },
                        modifier = Modifier.testTag("reset_role_defaults_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reset Role Defaults")
                    }
                }
            }
        }

        groupedPerms.forEach { (groupName, keys) ->
            item(key = "group_$groupName") {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            groupName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        keys.forEachIndexed { index, perm ->
                            val checked = currentMap[perm.key] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${perm.labelHi} (${perm.labelEn})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        perm.key,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = checked,
                                    onCheckedChange = { onTogglePermission(selectedRole, perm, it) },
                                    modifier = Modifier.testTag("perm_switch_${selectedRole.name.lowercase()}_${perm.key}")
                                )
                            }
                            if (index < keys.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "प्रभावित यूज़र्स को सूचित करें (Notify affected users)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                if (notifyUsers) "सेव होने पर यूज़र्स को नोटिफिकेशन बेल में सूचना दिखेगी"
                                else "साइलेंट सेव — कोई यूज़र नोटिफिकेशन नहीं भेजा जाएगा",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = notifyUsers,
                            onCheckedChange = onToggleNotifyUsers,
                            modifier = Modifier.testTag("role_matrix_notify_users_switch")
                        )
                    }
                    if (notifyUsers) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !broadcastToAll,
                                onClick = { onToggleBroadcastToAll(false) },
                                label = { Text("केवल प्रभावित भूमिका (${selectedRole.hindiLabel})") }
                            )
                            FilterChip(
                                selected = broadcastToAll,
                                onClick = { onToggleBroadcastToAll(true) },
                                label = { Text("सभी यूज़र्स को ब्रॉडकास्ट") }
                            )
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = onSaveMatrix,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_permission_matrix_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("अनुमतियाँ सेव हो रही हैं (Saving...)")
                } else {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("अनुमतियाँ सेव करें और लाइव लागू करें (Save Permissions)")
                }
            }
        }
    }
}

@Composable
private fun UserPermissionOverridesTab(
    settings: SchoolSettings,
    staffProfiles: List<StaffProfile>,
    draftRoleMatrix: Map<String, Map<String, Boolean>>,
    draftUserOverrides: Map<String, Map<String, Boolean>>,
    onSetUserOverride: (uid: String, permKey: String, value: Boolean?) -> Unit,
    notifyAffectedUser: Boolean,
    onToggleNotifyAffectedUser: (Boolean) -> Unit,
    isBusy: Boolean,
    onSaveOverrides: (targetLabel: String, targetUid: String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedUser by remember { mutableStateOf<StaffProfile?>(null) }

    val users = remember(staffProfiles, query, settings.ownerId) {
        val q = query.trim().lowercase()
        staffProfiles
            .filter {
                val uid = it.userId.ifBlank { it.id }
                uid.isNotBlank() && uid != settings.ownerId && !DynamicRbacEngine.isVerifiedOwnerEmail(it.email)
            }
            .filter {
                q.isBlank() || it.displayName.lowercase().contains(q) ||
                    it.email.lowercase().contains(q) ||
                    it.employeeId.lowercase().contains(q)
            }
            .sortedBy { it.displayName.lowercase() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("व्यक्तिगत यूज़र खोजें (नाम / ईमेल / Emp ID)") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(users.take(25), key = { it.userId.ifBlank { it.id } }) { profile ->
                    val uid = profile.userId.ifBlank { profile.id }
                    val overrideCount = draftUserOverrides[uid]?.size ?: 0
                    FilterChip(
                        selected = selectedUser?.id == profile.id,
                        onClick = { selectedUser = profile },
                        label = {
                            val badge = if (overrideCount > 0) " • $overrideCount" else ""
                            Text("${profile.displayName.ifBlank { profile.email }}$badge")
                        }
                    )
                }
            }
        }

        val target = selectedUser
        if (target == null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Text(
                        "किसी भी यूज़र को चुनें और उसकी बेस भूमिका (Base Role) के ऊपर व्यक्तिगत अनुमति ओवरराइड (Inherit / Allow / Deny) सेट करें।",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            val uid = target.userId.ifBlank { target.id }
            val userRole = settings.roleForUser(uid, target.email)
            val baseMatrix = draftRoleMatrix[userRole.name].orEmpty()
            val userOverridesMap = draftUserOverrides[uid].orEmpty()

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            target.displayName.ifBlank { target.email },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "भूमिका: ${userRole.hindiLabel} • ${target.email}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            items(DynamicPermissionKey.entries, key = { it.key }) { perm ->
                val baseVal = baseMatrix[perm.key] ?: DynamicRbacEngine.defaultPermissionsForRole(userRole)[perm] ?: false
                val overrideVal: Boolean? = userOverridesMap[perm.key]
                val effective = overrideVal ?: baseVal

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${perm.labelHi} (${perm.labelEn})", fontWeight = FontWeight.Medium)
                                Text(
                                    "Base Role: ${if (baseVal) "Allow" else "Deny"} → Effective: ${if (effective) "ALLOWED" else "DENIED"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (effective) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = overrideVal == null,
                                onClick = { onSetUserOverride(uid, perm.key, null) },
                                label = { Text("Inherit") }
                            )
                            FilterChip(
                                selected = overrideVal == true,
                                onClick = { onSetUserOverride(uid, perm.key, true) },
                                label = { Text("Allow") }
                            )
                            FilterChip(
                                selected = overrideVal == false,
                                onClick = { onSetUserOverride(uid, perm.key, false) },
                                label = { Text("Deny") }
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "प्रभावित यूज़र को सूचित करें (Notify user)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                if (notifyAffectedUser) "${target.displayName.ifBlank { target.email }} को तुरंत नोटिफिकेशन मिलेगा"
                                else "साइलेंट अपडेट — यूज़र को कोई नोटिफिकेशन नहीं मिलेगा",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = notifyAffectedUser,
                            onCheckedChange = onToggleNotifyAffectedUser,
                            modifier = Modifier.testTag("user_override_notify_switch")
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = { onSaveOverrides(target.displayName.ifBlank { target.email }, uid) },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_user_overrides_btn")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("व्यक्तिगत ओवरराइड सेव करें (Apply Live)")
                }
            }
        }
    }
}

@Composable
private fun GovernanceAuditTrailTab(auditLogs: List<AuditLog>) {
    var filterKey by remember { mutableStateOf("ALL") }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    val filteredLogs = remember(auditLogs, filterKey) {
        auditLogs.filter { log ->
            when (filterKey) {
                "PRINCIPAL" -> log.actionEnum == AuditLogAction.PRINCIPAL_APPOINTED ||
                    log.actionEnum == AuditLogAction.PRINCIPAL_REVOKED ||
                    log.actionEnum == AuditLogAction.ROLE_CHANGED
                "PERMS" -> log.actionEnum == AuditLogAction.PERMISSIONS_UPDATED ||
                    log.actionEnum == AuditLogAction.REPORT_EXPORT_DENIED
                "ATTENDANCE" -> log.actionEnum == AuditLogAction.ATTENDANCE_APPROVED ||
                    log.actionEnum == AuditLogAction.ATTENDANCE_RETURNED ||
                    log.actionEnum == AuditLogAction.ATTENDANCE_REJECTED
                "SECURITY" -> log.actionEnum == AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT ||
                    log.actionEnum == AuditLogAction.REPORT_EXPORT_DENIED
                else -> true
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = listOf(
                    "ALL" to "सभी (${auditLogs.size})",
                    "PRINCIPAL" to "प्राचार्य/भूमिका",
                    "PERMS" to "अनुमति बदलाव",
                    "ATTENDANCE" to "उपस्थिति अनुमोदन",
                    "SECURITY" to "सुरक्षा अवरोध"
                )
                items(options, key = { it.first }) { (key, label) ->
                    FilterChip(
                        selected = filterKey == key,
                        onClick = { filterKey = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null)
                        Text("चयनित श्रेणी में कोई ऑडिट लॉग उपलब्ध नहीं है।")
                    }
                }
            }
        } else {
            items(filteredLogs.take(100), key = { it.id.ifBlank { "${it.action}_${it.timestampMillis}_${it.targetUid}" } }) { log ->
                val tsMillis = log.createdAt?.toDate()?.time ?: log.timestampMillis
                val isSecurityAlert = log.actionEnum == AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT ||
                    log.actionEnum == AuditLogAction.REPORT_EXPORT_DENIED
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSecurityAlert) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    )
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
                                log.actionEnum.hindiLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSecurityAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (tsMillis > 0L) {
                                Text(
                                    fmt.format(Date(tsMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            "कर्ता: ${log.actorName.ifBlank { log.actorUid }} (${log.actorRole}) → लक्ष्य: ${log.targetName.ifBlank { log.targetUid }}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        if (log.details.isNotBlank()) {
                            Text(
                                log.details,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
