package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AppModuleKey
import com.example.data.model.EffectivePermissions
import com.example.data.model.ModuleActionKey
import com.example.data.model.PermissionAuditLogDoc
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.TriStateOverride
import com.example.data.model.UserPermissionOverrideDoc
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.ModulePermissionResolver
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class OverrideExpiryPreset(val labelHi: String, val days: Int?) {
    NEVER("कोई समय-सीमा नहीं", 0),
    DAYS_7("7 दिन", 7),
    DAYS_30("30 दिन", 30),
    DAYS_90("90 दिन", 90),
    CUSTOM("कस्टम तिथि", null)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserPermissionOverridesScreen(
    canManageUserPermissions: Boolean,
    actorRole: StaffRole,
    actorEmail: String,
    actorPermissions: EffectivePermissions,
    settings: SchoolSettings,
    staffDirectory: List<StaffProfile>,
    existingOverrides: List<UserPermissionOverrideDoc>,
    auditLogs: List<PermissionAuditLogDoc>,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onSaveOverride: (
        targetProfile: StaffProfile,
        modules: Map<AppModuleKey, Map<ModuleActionKey, TriStateOverride>>,
        dataScope: AcademicDataScopeOverride,
        note: String,
        expiresAtMillis: Long,
        onComplete: (Boolean, String?) -> Unit
    ) -> Unit,
    onResetOverride: (
        targetProfile: StaffProfile,
        note: String,
        onComplete: (Boolean, String?) -> Unit
    ) -> Unit,
    onBack: () -> Unit,
    hasMoreAuditLogs: Boolean = false,
    isLoadingMoreAuditLogs: Boolean = false,
    onLoadMoreAuditLogs: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var userSearchQuery by remember { mutableStateOf("") }
    var selectedRoleFilter by remember { mutableStateOf<StaffRole?>(null) }
    var moduleSearchQuery by remember { mutableStateOf("") }
    var selectedModuleCategory by remember { mutableStateOf("ALL") }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    val overridesByUid = remember(existingOverrides) {
        existingOverrides.associateBy { it.userId.ifBlank { it.id }.trim() }
    }

    val selectableUsers = remember(staffDirectory, settings) {
        val byUid = linkedMapOf<String, StaffProfile>()
        staffDirectory.forEach { profile ->
            val uid = profile.userId.ifBlank { profile.id }.trim()
            if (uid.isNotBlank() && !byUid.containsKey(uid)) {
                byUid[uid] = profile
            }
        }
        settings.authorizedUids.forEach { uid ->
            val clean = uid.trim()
            if (clean.isNotBlank() && !byUid.containsKey(clean)) {
                val r = StaffRole.safeValueOf(settings.roleByUid[clean])
                byUid[clean] = StaffProfile(
                    id = clean,
                    userId = clean,
                    ownerId = settings.ownerId,
                    staffUniqueId = StaffProfile.generateUniqueId(r, clean),
                    displayName = if (clean == settings.ownerId) "संस्थापक / Super Admin" else "पंजीकृत सदस्य ($clean)",
                    role = r.name,
                    designation = r.hindiLabel
                )
            }
        }
        byUid.values.sortedWith(
            compareBy<StaffProfile> {
                ModulePermissionResolver.isProtectedSuperAdmin(it.roleEnum, it.email, it.userId, settings.ownerId)
            }.thenBy { it.displayName.lowercase(Locale.ROOT) }
        )
    }

    val filteredUsers = remember(selectableUsers, userSearchQuery, selectedRoleFilter) {
        val q = userSearchQuery.trim().lowercase(Locale.ROOT)
        selectableUsers.filter { user ->
            val roleOk = selectedRoleFilter == null || user.roleEnum == selectedRoleFilter
            val queryOk = q.isEmpty() ||
                user.displayName.lowercase(Locale.ROOT).contains(q) ||
                user.email.lowercase(Locale.ROOT).contains(q) ||
                user.designation.lowercase(Locale.ROOT).contains(q) ||
                user.resolvedUniqueId.lowercase(Locale.ROOT).contains(q) ||
                user.userId.lowercase(Locale.ROOT).contains(q) ||
                user.roleEnum.englishLabel.lowercase(Locale.ROOT).contains(q)
            roleOk && queryOk
        }
    }

    var selectedTargetUid by remember(selectableUsers) {
        val firstEditable = selectableUsers.firstOrNull {
            !ModulePermissionResolver.isProtectedSuperAdmin(it.roleEnum, it.email, it.userId, settings.ownerId)
        } ?: selectableUsers.firstOrNull()
        mutableStateOf(firstEditable?.userId?.ifBlank { firstEditable.id }.orEmpty())
    }

    val selectedTargetUser = remember(selectableUsers, selectedTargetUid) {
        selectableUsers.firstOrNull { it.userId.ifBlank { it.id } == selectedTargetUid }
    }
    val selectedTargetOverride = remember(selectedTargetUid, overridesByUid) {
        overridesByUid[selectedTargetUid]
    }
    val canEditSelectedTarget = remember(selectedTargetUser, actorRole, actorEmail, actorPermissions) {
        selectedTargetUser != null && ModulePermissionResolver.canEditTargetUserPermissions(
            actorRole = actorRole,
            actorEmail = actorEmail,
            actorPermissions = actorPermissions,
            targetRole = selectedTargetUser.roleEnum,
            targetEmail = selectedTargetUser.email
        )
    }

    var draftModules by remember(selectedTargetUid, selectedTargetOverride) {
        val initial = AppModuleKey.entries.associateWith { mod ->
            ModuleActionKey.entries.associateWith { act ->
                selectedTargetOverride?.actionOverride(mod, act) ?: TriStateOverride.INHERIT
            }
        }
        mutableStateOf(initial)
    }
    var draftDataScope by remember(selectedTargetUid, selectedTargetOverride) {
        mutableStateOf(selectedTargetOverride?.dataScopeEnum ?: AcademicDataScopeOverride.INHERIT)
    }
    var draftNote by remember(selectedTargetUid, selectedTargetOverride) {
        mutableStateOf(selectedTargetOverride?.note.orEmpty())
    }
    var draftExpiresAtMillis by remember(selectedTargetUid, selectedTargetOverride) {
        mutableStateOf(selectedTargetOverride?.expiresAtMillis ?: 0L)
    }
    var selectedExpiryPreset by remember(selectedTargetUid, selectedTargetOverride) {
        val exp = selectedTargetOverride?.expiresAtMillis ?: 0L
        mutableStateOf(if (exp > 0L) OverrideExpiryPreset.CUSTOM else OverrideExpiryPreset.NEVER)
    }
    var customExpiryDateText by remember(selectedTargetUid, selectedTargetOverride) {
        val exp = selectedTargetOverride?.expiresAtMillis ?: 0L
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        mutableStateOf(if (exp > 0L) fmt.format(Date(exp)) else "")
    }

    val moduleCategories = remember {
        listOf("ALL") + AppModuleKey.entries.map { it.category }.distinct()
    }
    val filteredModules = remember(moduleSearchQuery, selectedModuleCategory) {
        val q = moduleSearchQuery.trim().lowercase(Locale.ROOT)
        AppModuleKey.entries.filter { mod ->
            val catOk = selectedModuleCategory == "ALL" || mod.category == selectedModuleCategory
            val qOk = q.isEmpty() ||
                mod.labelHi.lowercase(Locale.ROOT).contains(q) ||
                mod.labelEn.lowercase(Locale.ROOT).contains(q) ||
                mod.key.lowercase(Locale.ROOT).contains(q)
            catOk && qOk
        }
    }

    val activeDraftOverrideCount = remember(draftModules, draftDataScope) {
        val actionCount = draftModules.values.sumOf { map -> map.values.count { it != TriStateOverride.INHERIT } }
        actionCount + if (draftDataScope != AcademicDataScopeOverride.INHERIT) 1 else 0
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "व्यक्तिगत यूज़र अनुमतियाँ (User Permissions)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Individual Module & Data Scope Overrides • Admin / Principal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("user_permissions_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                }
            )
        },
        bottomBar = {
            if (canManageUserPermissions && selectedTab == 0 && selectedTargetUser != null && canEditSelectedTarget) {
                Surface(
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showResetConfirmDialog = true },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("reset_user_permissions_btn")
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("रीसेट")
                        }
                        Button(
                            onClick = {
                                val resolvedExpiry = when (selectedExpiryPreset) {
                                    OverrideExpiryPreset.NEVER -> 0L
                                    OverrideExpiryPreset.CUSTOM -> parseIsoEndOfDayMillis(customExpiryDateText)
                                        ?: draftExpiresAtMillis
                                    else -> draftExpiresAtMillis
                                }
                                onSaveOverride(
                                    selectedTargetUser,
                                    draftModules,
                                    draftDataScope,
                                    draftNote.trim(),
                                    resolvedExpiry
                                ) { _, _ -> }
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_user_permission_overrides_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("ओवरराइड सेव करें ($activeDraftOverrideCount सक्रिय)")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (!canManageUserPermissions) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                PermissionLockedBanner(
                    "व्यक्तिगत यूज़र अनुमति ओवरराइड प्रबंधन केवल Super Admin, Admin, Principal या User Permissions प्रबंधक के लिए उपलब्ध है।"
                )
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("वापस लौटें")
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("अनुमति मैट्रिक्स (${selectableUsers.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("user_perms_tab_matrix")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("ऑडिट इतिहास (${auditLogs.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("user_perms_tab_audit")
                )
            }

            if (selectedTab == 1) {
                PermissionAuditLogsList(
                    auditLogs = auditLogs,
                    hasMoreAuditLogs = hasMoreAuditLogs,
                    isLoadingMoreAuditLogs = isLoadingMoreAuditLogs,
                    onLoadMoreAuditLogs = onLoadMoreAuditLogs
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header info banner
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                                    )
                                )
                                .padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.2f),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Security, contentDescription = null, tint = Color.White)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "व्यक्तिगत मॉड्यूल व डेटा स्कोप ओवरराइड",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "ग्लोबल Role Matrix सुरक्षित रहता है — केवल चुने गए उपयोगकर्ता पर ALLOW / DENY व कक्षा स्कोप तुरंत लागू होता है।",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }

                    // Step 1: Search & Pick User
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "1. उपयोगकर्ता चुनें (Select Staff / User)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedTextField(
                                    value = userSearchQuery,
                                    onValueChange = { userSearchQuery = it },
                                    placeholder = { Text("नाम, ईमेल, पदनाम या Staff ID से खोजें...") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    trailingIcon = {
                                        if (userSearchQuery.isNotBlank()) {
                                            IconButton(onClick = { userSearchQuery = "" }) {
                                                Icon(Icons.Default.Close, contentDescription = "साफ़ करें")
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("user_perms_search_input")
                                )

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item {
                                        FilterChip(
                                            selected = selectedRoleFilter == null,
                                            onClick = { selectedRoleFilter = null },
                                            label = { Text("सभी (${selectableUsers.size})") },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                    val roleBuckets = listOf(
                                        StaffRole.TEACHER,
                                        StaffRole.CLASS_TEACHER,
                                        StaffRole.WING_INCHARGE,
                                        StaffRole.PRINCIPAL,
                                        StaffRole.VICE_PRINCIPAL,
                                        StaffRole.ADMIN,
                                        StaffRole.COMPUTER_OPERATOR,
                                        StaffRole.COUNSELOR
                                    )
                                    items(roleBuckets) { r ->
                                        FilterChip(
                                            selected = selectedRoleFilter == r,
                                            onClick = {
                                                selectedRoleFilter = if (selectedRoleFilter == r) null else r
                                            },
                                            label = { Text(r.englishLabel) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(filteredUsers, key = { it.userId.ifBlank { it.id } }) { user ->
                                        val uid = user.userId.ifBlank { user.id }
                                        val isSelected = uid == selectedTargetUid
                                        val savedOverride = overridesByUid[uid]
                                        val overrideCount = savedOverride?.activeOverrideCount() ?: 0
                                        val isProtected = ModulePermissionResolver.isProtectedSuperAdmin(
                                            user.roleEnum, user.email, user.userId, settings.ownerId
                                        )
                                        Surface(
                                            onClick = { selectedTargetUid = uid },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                            },
                                            border = BorderStroke(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("user_perms_pick_$uid")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = user.displayName.ifBlank { uid },
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (isProtected) {
                                                        Icon(
                                                            Icons.Default.Lock,
                                                            contentDescription = "Protected",
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    } else if (overrideCount > 0) {
                                                        Surface(
                                                            shape = RoundedCornerShape(50),
                                                            color = MaterialTheme.colorScheme.primary
                                                        ) {
                                                            Text(
                                                                text = "$overrideCount",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onPrimary,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Text(
                                                    text = "${user.roleEnum.englishLabel} • ${user.resolvedUniqueId}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                                if (user.email.isNotBlank()) {
                                                    Text(
                                                        text = user.email,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Selected user summary & Super Admin protection guard
                    if (selectedTargetUser != null) {
                        val isProtectedTarget = ModulePermissionResolver.isProtectedSuperAdmin(
                            selectedTargetUser.roleEnum,
                            selectedTargetUser.email,
                            selectedTargetUser.userId,
                            settings.ownerId
                        )

                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isProtectedTarget) {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isProtectedTarget) Icons.Default.Lock else Icons.Default.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = if (isProtectedTarget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${selectedTargetUser.displayName} (${selectedTargetUser.roleEnum.hindiLabel})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = buildString {
                                                    append("ID: ${selectedTargetUser.resolvedUniqueId}")
                                                    if (selectedTargetUser.designation.isNotBlank()) {
                                                        append(" • ${selectedTargetUser.designation}")
                                                    }
                                                    if (selectedTargetUser.email.isNotBlank()) {
                                                        append(" • ${selectedTargetUser.email}")
                                                    }
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (isProtectedTarget) {
                                        Text(
                                            text = "🔒 Super Admin खाता (Deelip Jaiswal) पूर्णतः सुरक्षित है — इसे कोई भी Admin या Principal सीमित या संपादित नहीं कर सकता।",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    } else if (selectedTargetOverride?.isExpiredAt() == true) {
                                        Text(
                                            text = "⚠️ पिछला ओवरराइड समय-सीमा समाप्त (Expired) हो चुका है — वर्तमान में भूमिका डिफ़ॉल्ट सक्रिय हैं।",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }

                        if (!isProtectedTarget && canEditSelectedTarget) {
                            // Step 2: Academic Data Scope Override + Note + Expiry
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "2. शैक्षणिक डेटा दायरा (Academic Data Scope)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "परीक्षा, प्रतिभा पर्व व रिपोर्ट में शिक्षक केवल आवंटित कक्षा/विषय देखें या सभी कक्षाएँ व विषय:",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            AcademicDataScopeOverride.entries.forEach { scopeOpt ->
                                                val chosen = draftDataScope == scopeOpt
                                                Surface(
                                                    onClick = { draftDataScope = scopeOpt },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (chosen) {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                                    },
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp)
                                                        .testTag("user_perms_scope_${scopeOpt.wireValue}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = scopeOpt.labelHi,
                                                                style = MaterialTheme.typography.labelLarge,
                                                                fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium
                                                            )
                                                            Text(
                                                                text = scopeOpt.labelEn,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                        if (chosen) {
                                                            Icon(
                                                                Icons.Default.CheckCircle,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        HorizontalDivider()

                                        OutlinedTextField(
                                            value = draftNote,
                                            onValueChange = { draftNote = it },
                                            label = { Text("कारण / असाइनमेंट नोट (Reason / Note - वैकल्पिक)") },
                                            placeholder = { Text("उदा. परीक्षा समन्वयक प्रभार — त्रैमासिक परीक्षा तक") },
                                            singleLine = false,
                                            maxLines = 2,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("user_perms_note_input")
                                        )

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Event,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "समय-सीमा समाप्ति (Expires On — वैकल्पिक)",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            OverrideExpiryPreset.entries.forEach { preset ->
                                                FilterChip(
                                                    selected = selectedExpiryPreset == preset,
                                                    onClick = {
                                                        selectedExpiryPreset = preset
                                                        val d = preset.days
                                                        if (d != null) {
                                                            draftExpiresAtMillis = if (d == 0) 0L else {
                                                                System.currentTimeMillis() + d * 86_400_000L
                                                            }
                                                        }
                                                    },
                                                    label = { Text(preset.labelHi) },
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                )
                                            }
                                        }

                                        if (selectedExpiryPreset == OverrideExpiryPreset.CUSTOM) {
                                            OutlinedTextField(
                                                value = customExpiryDateText,
                                                onValueChange = { customExpiryDateText = it },
                                                label = { Text("समाप्ति तिथि (YYYY-MM-DD)") },
                                                placeholder = { Text("2026-12-31") },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("user_perms_expiry_date_input")
                                            )
                                        } else if (draftExpiresAtMillis > 0L) {
                                            val fmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                                            Text(
                                                text = "समाप्ति दिनांक: ${fmt.format(Date(draftExpiresAtMillis))}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            // Step 3: Filter Modules
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "3. मॉड्यूल-वार अनुमति मैट्रिक्स (18 मॉड्यूल × 6 क्रियाएँ)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedTextField(
                                        value = moduleSearchQuery,
                                        onValueChange = { moduleSearchQuery = it },
                                        placeholder = { Text("मॉड्यूल खोजें (जैसे: Pratibha Parv, MP Board, Attendance)...") },
                                        leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(moduleCategories) { cat ->
                                            FilterChip(
                                                selected = selectedModuleCategory == cat,
                                                onClick = { selectedModuleCategory = cat },
                                                label = { Text(if (cat == "ALL") "सभी श्रेणियाँ" else cat) },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Module Cards
                            items(filteredModules, key = { it.key }) { module ->
                                val moduleActionsMap = draftModules[module].orEmpty()
                                val isFullAccessOn = ModuleActionKey.entries.all { act ->
                                    moduleActionsMap[act] == TriStateOverride.ALLOW
                                }
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("user_perms_module_${module.key}"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(
                                                    text = module.labelHi,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${module.labelEn} • ${module.category}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "Full",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Switch(
                                                    checked = isFullAccessOn,
                                                    onCheckedChange = { enableAll ->
                                                        val targetState = if (enableAll) TriStateOverride.ALLOW else TriStateOverride.INHERIT
                                                        val updatedMap = ModuleActionKey.entries.associateWith { targetState }
                                                        draftModules = draftModules + (module to updatedMap)
                                                    },
                                                    modifier = Modifier.testTag("user_perms_full_${module.key}")
                                                )
                                            }
                                        }

                                        HorizontalDivider()

                                        ModuleActionKey.entries.forEach { action ->
                                            val roleDefault = remember(selectedTargetUser, settings, module, action) {
                                                ModulePermissionResolver.resolveRoleDefaultAction(
                                                    module = module,
                                                    action = action,
                                                    role = selectedTargetUser.roleEnum,
                                                    settings = settings,
                                                    staffProfile = selectedTargetUser,
                                                    userUid = selectedTargetUser.userId.ifBlank { selectedTargetUser.id },
                                                    userEmail = selectedTargetUser.email
                                                )
                                            }
                                            val currentTri = moduleActionsMap[action] ?: TriStateOverride.INHERIT
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                                    Text(
                                                        text = "${action.labelHi} (${action.labelEn})",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Text(
                                                        text = if (roleDefault) "डिफ़ॉल्ट: ✓ अनुमति" else "डिफ़ॉल्ट: ✕ बंद",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (roleDefault) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    TriStateOverride.entries.forEach { stateOption ->
                                                        val selected = currentTri == stateOption
                                                        val (bgColor, textColor) = when {
                                                            !selected -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) to MaterialTheme.colorScheme.onSurfaceVariant
                                                            stateOption == TriStateOverride.ALLOW -> EmeraldPresentContainer to EmeraldPresent
                                                            stateOption == TriStateOverride.DENY -> CrimsonAbsentContainer to CrimsonAbsent
                                                            else -> SaffronContainer to SaffronGold
                                                        }
                                                        val shortLabel = when (stateOption) {
                                                            TriStateOverride.INHERIT -> "Inherit"
                                                            TriStateOverride.ALLOW -> "Allow"
                                                            TriStateOverride.DENY -> "Deny"
                                                        }
                                                        Surface(
                                                            onClick = {
                                                                val nextMap = moduleActionsMap.toMutableMap()
                                                                nextMap[action] = stateOption
                                                                draftModules = draftModules + (module to nextMap)
                                                            },
                                                            shape = RoundedCornerShape(8.dp),
                                                            color = bgColor,
                                                            border = if (selected) BorderStroke(1.dp, textColor) else null,
                                                            modifier = Modifier
                                                                .minimumInteractiveComponentSize()
                                                                .testTag("tri_${module.key}_${action.key}_${stateOption.wireValue}")
                                                        ) {
                                                            Text(
                                                                text = shortLabel,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                                color = textColor,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item { Spacer(Modifier.height(72.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (showResetConfirmDialog && selectedTargetUser != null) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            icon = { Icon(Icons.Default.RestartAlt, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("सभी ओवरराइड रीसेट करें?") },
            text = {
                Text(
                    "क्या आप '${selectedTargetUser.displayName}' के सभी कस्टम मॉड्यूल एवं डेटा स्कोप ओवरराइड हटाकर उनके भूमिका डिफ़ॉल्ट (${selectedTargetUser.roleEnum.hindiLabel}) लागू करना चाहते हैं?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirmDialog = false
                        onResetOverride(
                            selectedTargetUser,
                            "Admin / Principal द्वारा भूमिका डिफ़ॉल्ट पर रीसेट"
                        ) { _, _ -> }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAbsent)
                ) {
                    Text("रीसेट करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("रद्द करें")
                }
            }
        )
    }
}

@Composable
private fun PermissionAuditLogsList(
    auditLogs: List<PermissionAuditLogDoc>,
    hasMoreAuditLogs: Boolean = false,
    isLoadingMoreAuditLogs: Boolean = false,
    onLoadMoreAuditLogs: (() -> Unit)? = null
) {
    if (auditLogs.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = "अभी तक कोई अनुमति ओवरराइड परिवर्तन दर्ज नहीं है",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "जब भी Admin या Principal किसी उपयोगकर्ता की अनुमति बदलते हैं, उसका अपरिवर्तनीय रिकॉर्ड यहाँ दिखाई देगा।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(auditLogs, key = { it.id.ifBlank { "${it.targetUserId}_${it.timestampMillis}" } }) { log ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = log.targetUserName.ifBlank { log.targetUserId },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = log.actionType,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = log.actionSummary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (log.previousDataScope != log.newDataScope) {
                        Text(
                            text = "Data Scope: ${log.previousDataScope} → ${log.newDataScope}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (log.reasonNote.isNotBlank()) {
                        Text(
                            text = "नोट: ${log.reasonNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "बदलावकर्ता: ${log.actorName.ifBlank { log.actorUid }} (${log.actorRole}) • " +
                            if (log.timestampMillis > 0L) fmt.format(Date(log.timestampMillis)) else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (hasMoreAuditLogs && onLoadMoreAuditLogs != null) {
            item(key = "load_more_permission_audit_logs") {
                OutlinedButton(
                    onClick = onLoadMoreAuditLogs,
                    enabled = !isLoadingMoreAuditLogs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("permission_audit_load_more_button")
                ) {
                    if (isLoadingMoreAuditLogs) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("लोड हो रहा है...")
                    } else {
                        Text("और लॉग लोड करें (Load More)")
                    }
                }
            }
        }
    }
}

private fun parseIsoEndOfDayMillis(raw: String): Long? {
    val clean = raw.trim()
    if (clean.isBlank()) return null
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val date = runCatching { sdf.parse(clean) }.getOrNull() ?: return null
    val cal = Calendar.getInstance().apply {
        time = date
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
    }
    return cal.timeInMillis
}
