package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.model.DocumentType
import com.example.data.model.EffectivePermissions
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SandipaniSchoolTheme

private val PRIMARY_ROLE_CHOICES: List<StaffRole>
    get() = com.example.ui.components.ALL_CREATED_ASSIGNABLE_ROLES

private data class ManagedSchoolUser(
    val uid: String,
    val staffUniqueId: String,
    val displayName: String,
    val email: String,
    val role: StaffRole,
    val isWorkspaceOwner: Boolean,
    val isCurrentUser: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleAndDocumentAccessScreen(
    settings: SchoolSettings,
    schoolStaffProfiles: List<StaffProfile>,
    currentUserId: String,
    isActualPrincipal: Boolean,
    previewRoleOverride: StaffRole?,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onUpdateSettings: (SchoolSettings) -> Unit,
    onAuthorizeMember: (uid: String, role: StaffRole) -> Unit,
    onUpdateMemberRole: (uid: String, newRole: StaffRole) -> Unit,
    onRevokeMember: (uid: String) -> Unit,
    onSelectPreviewRole: (StaffRole?) -> Unit,
    modifier: Modifier = Modifier,
    isVerifiedSuperAdminOwner: Boolean = false,
    onOpenOwnerSuperAdminConsole: (() -> Unit)? = null,
    onUpdateSettingsWithResult: ((SchoolSettings, (Boolean, String?) -> Unit) -> Unit)? = null,
    onOpenUserPermissionOverrides: (() -> Unit)? = null
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedRoleFilter by remember { mutableStateOf<StaffRole?>(null) }
    var newMemberUid by remember { mutableStateOf("") }
    var newMemberRole by remember { mutableStateOf(StaffRole.TEACHER) }

    var pendingRoleChange by remember { mutableStateOf<Pair<ManagedSchoolUser, StaffRole>?>(null) }
    var pendingRevokeUser by remember { mutableStateOf<ManagedSchoolUser?>(null) }
    var rolePickerTargetUser by remember { mutableStateOf<ManagedSchoolUser?>(null) }

    val managedUsers = remember(settings, schoolStaffProfiles, currentUserId) {
        val profileByUid = schoolStaffProfiles.associateBy { it.userId.ifBlank { it.id } }
        val allUids = buildSet {
            if (settings.ownerId.isNotBlank()) add(settings.ownerId)
            addAll(settings.authorizedUids)
            addAll(settings.roleByUid.keys)
            addAll(profileByUid.keys)
        }
        allUids.map { uid ->
            val profile = profileByUid[uid]
            val isOwner = uid == settings.ownerId ||
                com.example.util.DynamicRbacEngine.isVerifiedOwnerEmail(profile?.email)
            val resolvedRole = when {
                isOwner -> StaffRole.SUPER_ADMIN
                settings.roleByUid.containsKey(uid) -> StaffRole.safeValueOf(settings.roleByUid[uid])
                profile != null -> StaffRole.safeValueOf(profile.role)
                else -> StaffRole.TEACHER
            }
            ManagedSchoolUser(
                uid = uid,
                staffUniqueId = profile?.resolvedUniqueId ?: StaffProfile.generateUniqueId(resolvedRole, uid),
                displayName = profile?.displayName?.ifBlank { null }
                    ?: if (isOwner) com.example.util.OWNER_ROLE_DISPLAY else "पंजीकृत सदस्य",
                email = profile?.email.orEmpty(),
                role = resolvedRole,
                isWorkspaceOwner = isOwner,
                isCurrentUser = uid == currentUserId
            )
        }.sortedWith(
            compareByDescending<ManagedSchoolUser> { it.isWorkspaceOwner }
                .thenBy {
                    when (it.role) {
                        StaffRole.SUPER_ADMIN -> 0
                        StaffRole.PRINCIPAL -> 1
                        StaffRole.ADMIN -> 2
                        StaffRole.VICE_PRINCIPAL -> 3
                        StaffRole.WING_INCHARGE -> 4
                        StaffRole.COUNSELOR -> 5
                        StaffRole.CLASS_TEACHER -> 6
                        StaffRole.TEACHER -> 6
                        StaffRole.COMPUTER_OPERATOR -> 7
                        StaffRole.REPORT_VIEWER -> 8
                        StaffRole.BUS_STAFF -> 9
                        StaffRole.BUS_INCHARGE -> 10
                        StaffRole.DRIVER -> 11
                        StaffRole.CONDUCTOR -> 12
                        StaffRole.STAFF -> 13
                        StaffRole.STUDENT -> 14
                        StaffRole.PARENT -> 15
                    }
                }
                .thenBy { it.displayName.lowercase() }
        )
    }

    val principalCount = remember(managedUsers) {
        managedUsers.count { it.role.isAdminOrPrincipal }
    }
    val teacherCount = remember(managedUsers) {
        managedUsers.count { it.role == StaffRole.TEACHER || it.role == StaffRole.CLASS_TEACHER }
    }
    val studentParentCount = remember(managedUsers) {
        managedUsers.count { it.role == StaffRole.STUDENT || it.role == StaffRole.PARENT }
    }

    val filteredUsers = remember(managedUsers, searchQuery, selectedRoleFilter) {
        val q = searchQuery.trim().lowercase()
        managedUsers.filter { user ->
            val matchesRole = selectedRoleFilter == null || user.role == selectedRoleFilter
            val matchesQuery = q.isEmpty() ||
                user.displayName.lowercase().contains(q) ||
                user.email.lowercase().contains(q) ||
                user.staffUniqueId.lowercase().contains(q) ||
                user.uid.lowercase().contains(q) ||
                user.role.englishLabel.lowercase().contains(q)
            matchesRole && matchesQuery
        }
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
                            text = "रोल व दस्तावेज़ एक्सेस कंसोल",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "User Roles & Firestore Document Security",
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
                        modifier = Modifier.testTag("rbac_console_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!isActualPrincipal) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                PermissionLockedBanner(
                    "एडमिन सुरक्षा नियंत्रण केवल प्राचार्य / एडमिन भूमिका के लिए उपलब्ध है। Firestore सुरक्षा नियम गैर-एडमिन बदलावों को सर्वर पर रोकते हैं।"
                )
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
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
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("यूज़र रोल (${managedUsers.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("rbac_tab_users")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("दस्तावेज़ एक्सेस", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("rbac_tab_documents")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Firestore नियम", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("rbac_tab_rules")
                )
            }

            when (selectedTab) {
                0 -> UserRolesManagementTab(
                    principalCount = principalCount,
                    teacherCount = teacherCount,
                    studentParentCount = studentParentCount,
                    filteredUsers = filteredUsers,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    selectedRoleFilter = selectedRoleFilter,
                    onSelectRoleFilter = { selectedRoleFilter = it },
                    newMemberUid = newMemberUid,
                    onNewMemberUidChange = { newMemberUid = it },
                    newMemberRole = newMemberRole,
                    onNewMemberRoleChange = { newMemberRole = it },
                    isBusy = isBusy,
                    isVerifiedSuperAdminOwner = isVerifiedSuperAdminOwner,
                    onOpenOwnerSuperAdminConsole = onOpenOwnerSuperAdminConsole,
                    onOpenUserPermissionOverrides = onOpenUserPermissionOverrides,
                    onAuthorize = {
                        val cleaned = newMemberUid.trim()
                        if (cleaned.length >= 6) {
                            onAuthorizeMember(cleaned, newMemberRole)
                            newMemberUid = ""
                        }
                    },
                    onRequestRoleSwitch = { user, targetRole ->
                        if (targetRole == StaffRole.PRINCIPAL || targetRole == StaffRole.ADMIN) {
                            pendingRoleChange = user to targetRole
                        } else {
                            onUpdateMemberRole(user.uid, targetRole)
                        }
                    },
                    onOpenRolePicker = { user -> rolePickerTargetUser = user },
                    onRequestRevoke = { user -> pendingRevokeUser = user }
                )

                1 -> DocumentAccessMatrixTab(
                    settings = settings,
                    isBusy = isBusy,
                    onUpdateSettings = onUpdateSettings,
                    onUpdateSettingsWithResult = onUpdateSettingsWithResult
                )

                else -> FirestoreRulesPolicyTab(
                    settings = settings,
                    previewRoleOverride = previewRoleOverride,
                    isVerifiedSuperAdminOwner = isVerifiedSuperAdminOwner,
                    onSelectPreviewRole = onSelectPreviewRole
                )
            }
        }
    }

    // Confirm promotion to Principal / Admin
    val rolePromotion = pendingRoleChange
    if (rolePromotion != null) {
        val (targetUser, newRole) = rolePromotion
        AlertDialog(
            onDismissRequest = { pendingRoleChange = null },
            icon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("उच्च अधिकार पुष्टि (${newRole.englishLabel})") },
            text = {
                Text(
                    "क्या आप '${targetUser.displayName}' (${targetUser.uid}) को ${newRole.hindiLabel} भूमिका देना चाहते हैं? " +
                        "इससे उन्हें Firestore सुरक्षा नियमों के तहत पूर्ण दस्तावेज़ एवं एडमिन अधिकार मिल जाएंगे।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateMemberRole(targetUser.uid, newRole)
                        pendingRoleChange = null
                    },
                    modifier = Modifier.testTag("confirm_promote_role_button")
                ) {
                    Text("पुष्टि करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRoleChange = null }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    // Confirm revoking user access
    val revokingUser = pendingRevokeUser
    if (revokingUser != null) {
        AlertDialog(
            onDismissRequest = { pendingRevokeUser = null },
            icon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = CrimsonAbsent) },
            title = { Text("यूज़र एक्सेस हटाएं?") },
            text = {
                Text(
                    "क्या आप '${revokingUser.displayName}' (${revokingUser.role.englishLabel}) का विद्यालय डेटाबेस और दस्तावेज़ एक्सेस हटाना चाहते हैं?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRevokeMember(revokingUser.uid)
                        pendingRevokeUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAbsent),
                    modifier = Modifier.testTag("confirm_revoke_user_button")
                ) {
                    Text("एक्सेस हटाएं")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRevokeUser = null }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    // Unified Searchable Change-Role Dialog (supports all 14 created roles in app)
    val pickerTarget = rolePickerTargetUser
    if (pickerTarget != null) {
        com.example.ui.components.ChangeUserRoleDialog(
            userName = pickerTarget.displayName,
            userIdentifier = pickerTarget.email.ifBlank { pickerTarget.staffUniqueId },
            currentRole = pickerTarget.role,
            isVerifiedSuperAdminOwner = isVerifiedSuperAdminOwner,
            isBusy = isBusy,
            onConfirmRoleChange = { newRole ->
                rolePickerTargetUser = null
                if (newRole == StaffRole.PRINCIPAL || newRole == StaffRole.ADMIN) {
                    pendingRoleChange = pickerTarget to newRole
                } else {
                    onUpdateMemberRole(pickerTarget.uid, newRole)
                }
            },
            onDismiss = { rolePickerTargetUser = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserRolesManagementTab(
    principalCount: Int,
    teacherCount: Int,
    studentParentCount: Int,
    filteredUsers: List<ManagedSchoolUser>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedRoleFilter: StaffRole?,
    onSelectRoleFilter: (StaffRole?) -> Unit,
    newMemberUid: String,
    onNewMemberUidChange: (String) -> Unit,
    newMemberRole: StaffRole,
    onNewMemberRoleChange: (StaffRole) -> Unit,
    isBusy: Boolean,
    isVerifiedSuperAdminOwner: Boolean = false,
    onOpenOwnerSuperAdminConsole: (() -> Unit)? = null,
    onOpenUserPermissionOverrides: (() -> Unit)? = null,
    onAuthorize: () -> Unit,
    onRequestRoleSwitch: (ManagedSchoolUser, StaffRole) -> Unit,
    onOpenRolePicker: (ManagedSchoolUser) -> Unit,
    onRequestRevoke: (ManagedSchoolUser) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Gradient RBAC Security Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.tertiary
                            )
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.GppGood,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "भूमिका-आधारित सुरक्षा कंसोल (RBAC)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Student, Teacher व Principal भूमिकाएं सीधे Firestore Rules से जुड़ी हैं",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RoleMetricPill(
                            icon = Icons.Default.AdminPanelSettings,
                            label = "Principal",
                            count = principalCount,
                            modifier = Modifier.weight(1f)
                        )
                        RoleMetricPill(
                            icon = Icons.Default.School,
                            label = "Teacher",
                            count = teacherCount,
                            modifier = Modifier.weight(1f)
                        )
                        RoleMetricPill(
                            icon = Icons.Default.Person,
                            label = "Student",
                            count = studentParentCount,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Add & Assign Role Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "नया यूज़र अधिकृत करें (Assign Role by Unique ID)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "भूमिका चुनें और शिक्षक/स्टाफ की यूनिक आईडी (जैसे TCH-4821) जोड़कर तुरंत एक्सेस प्रदान करें",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isVerifiedSuperAdminOwner && onOpenOwnerSuperAdminConsole != null) {
                        Button(
                            onClick = onOpenOwnerSuperAdminConsole,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rbac_open_owner_super_admin_btn")
                        ) {
                            Text("Principal Appointment & Dynamic Permission Matrix (Super Admin)")
                        }
                    }

                    if (onOpenUserPermissionOverrides != null) {
                        OutlinedButton(
                            onClick = onOpenUserPermissionOverrides,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rbac_open_user_permissions_overrides_btn")
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("व्यक्तिगत यूज़र अनुमति ओवरराइड (User Permissions)")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val allowedChoices = if (isVerifiedSuperAdminOwner) {
                            PRIMARY_ROLE_CHOICES
                        } else {
                            PRIMARY_ROLE_CHOICES.filter { it != StaffRole.PRINCIPAL && it != StaffRole.SUPER_ADMIN }
                        }
                        allowedChoices.forEach { role ->
                            FilterChip(
                                selected = newMemberRole == role,
                                onClick = { onNewMemberRoleChange(role) },
                                label = { Text(role.englishLabel) },
                                modifier = Modifier.testTag("rbac_new_role_chip_${role.name}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = newMemberUid,
                        onValueChange = onNewMemberUidChange,
                        label = { Text("यूनिक आईडी या UID (${newMemberRole.englishLabel})") },
                        placeholder = { Text("उदा. TCH-4821 या DRV-2190") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rbac_new_user_uid_input")
                    )

                    Button(
                        onClick = onAuthorize,
                        enabled = !isBusy && newMemberUid.trim().length >= 6,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("rbac_authorize_user_button")
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${newMemberRole.englishLabel} के रूप में अधिकृत करें")
                    }
                }
            }
        }

        // Search & Role Filter Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("नाम, ईमेल या यूनिक आईडी (TCH-XXXX) से खोजें...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "खोजें") },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "साफ़ करें")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rbac_user_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedRoleFilter == null,
                            onClick = { onSelectRoleFilter(null) },
                            label = { Text("सभी भूमिकाएं") },
                            modifier = Modifier.testTag("rbac_filter_ALL")
                        )
                    }
                    items(PRIMARY_ROLE_CHOICES) { role ->
                        FilterChip(
                            selected = selectedRoleFilter == role,
                            onClick = {
                                onSelectRoleFilter(if (selectedRoleFilter == role) null else role)
                            },
                            label = { Text(role.englishLabel) },
                            modifier = Modifier.testTag("rbac_filter_${role.name}")
                        )
                    }
                }
            }
        }

        // User Roster List
        if (filteredUsers.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "इस फ़िल्टर के लिए कोई पंजीकृत यूज़र नहीं मिला। ऊपर नया यूज़र UID जोड़ें।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filteredUsers, key = { it.uid }) { user ->
                ManagedUserRoleCard(
                    user = user,
                    isBusy = isBusy,
                    isVerifiedSuperAdminOwner = isVerifiedSuperAdminOwner,
                    onOpenRolePicker = { onOpenRolePicker(user) },
                    onSelectRole = { targetRole -> onRequestRoleSwitch(user, targetRole) },
                    onRevoke = { onRequestRevoke(user) }
                )
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun RoleMetricPill(
    icon: ImageVector,
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.16f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManagedUserRoleCard(
    user: ManagedSchoolUser,
    isBusy: Boolean,
    isVerifiedSuperAdminOwner: Boolean = false,
    onOpenRolePicker: () -> Unit,
    onSelectRole: (StaffRole) -> Unit,
    onRevoke: () -> Unit
) {
    val (badgeBg, badgeFg) = when (user.role) {
        StaffRole.SUPER_ADMIN, StaffRole.PRINCIPAL, StaffRole.ADMIN, StaffRole.VICE_PRINCIPAL ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        StaffRole.CLASS_TEACHER,
        StaffRole.TEACHER -> EmeraldPresentContainer to EmeraldPresent
        StaffRole.WING_INCHARGE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        StaffRole.COUNSELOR -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
        StaffRole.COMPUTER_OPERATOR, StaffRole.REPORT_VIEWER ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
        StaffRole.BUS_STAFF, StaffRole.BUS_INCHARGE, StaffRole.DRIVER, StaffRole.CONDUCTOR ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
        StaffRole.STAFF -> SaffronContainer to SaffronGold
        StaffRole.STUDENT, StaffRole.PARENT -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rbac_user_card_${user.uid}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = badgeBg,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = user.displayName.take(1).uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = badgeFg
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = user.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (user.isWorkspaceOwner) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = SaffronContainer
                                ) {
                                    Text(
                                        text = "OWNER",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SaffronGold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (user.email.isNotBlank()) {
                            Text(
                                text = user.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = "ID: ${user.staffUniqueId}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                val canRevokeTarget = !user.isWorkspaceOwner &&
                    user.role != StaffRole.SUPER_ADMIN &&
                    (isVerifiedSuperAdminOwner || user.role != StaffRole.PRINCIPAL)
                if (canRevokeTarget) {
                    IconButton(
                        onClick = onRevoke,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("rbac_revoke_user_${user.uid}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "एक्सेस हटाएं",
                            tint = CrimsonAbsent
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeBg
            ) {
                Text(
                    text = "वर्तमान भूमिका: ${user.role.hindiLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            val isProtectedPrincipalForNonOwner = user.role == StaffRole.PRINCIPAL && !isVerifiedSuperAdminOwner
            if (user.isWorkspaceOwner || user.role == StaffRole.SUPER_ADMIN) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${com.example.util.OWNER_ROLE_DISPLAY} खाता स्थायी रूप से सुरक्षित है।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (isProtectedPrincipalForNonOwner) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Principal भूमिका केवल Owner / Super Admin (${com.example.util.OWNER_DISPLAY_NAME}) द्वारा संशोधित की जा सकती है।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Button(
                    onClick = onOpenRolePicker,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rbac_open_change_role_${user.uid}")
                ) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("भूमिका बदलें (Change Role — सभी ${com.example.ui.components.assignableRolesForActor(isVerifiedSuperAdminOwner).size} रोल)")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocumentAccessMatrixTab(
    settings: SchoolSettings,
    isBusy: Boolean,
    onUpdateSettings: (SchoolSettings) -> Unit,
    onUpdateSettingsWithResult: ((SchoolSettings, (Boolean, String?) -> Unit) -> Unit)? = null
) {
    var draftMatrix by remember(
        settings.documentRbacMatrix,
        settings.teacherCanViewDocuments,
        settings.teacherCanUploadDocuments,
        settings.teacherCanDeleteDocuments,
        settings.studentCanViewDocuments,
        settings.studentCanUploadDocuments,
        settings.studentCanDeleteDocuments,
        settings.staffCanViewDocuments,
        settings.staffCanUploadDocuments,
        settings.staffCanDeleteDocuments
    ) {
        mutableStateOf(com.example.util.DocumentRbacEngine.hydrateMatrix(settings))
    }
    var roleSearch by remember { mutableStateOf("") }
    var isSavingBatch by remember { mutableStateOf(false) }
    var saveFeedbackBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val visibleRoles = remember(roleSearch) {
        val q = roleSearch.trim().lowercase()
        if (q.isBlank()) {
            com.example.util.DocumentRbacEngine.ALL_ROLES
        } else {
            com.example.util.DocumentRbacEngine.ALL_ROLES.filter { role ->
                role.labelEn.lowercase().contains(q) ||
                    role.labelHi.lowercase().contains(q) ||
                    role.key.lowercase().contains(q)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Overview Notice
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "दस्तावेज़ RBAC मैट्रिक्स — सभी ${com.example.util.DocumentRbacEngine.ALL_ROLES.size} भूमिकाएँ",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Principal, Vice Principal, Wing In-charge, Counselor सहित सभी ${com.example.util.DocumentRbacEngine.ALL_ROLES.size} भूमिकाओं के View / Upload / Edit / Delete / Download अधिकार एक साथ सेट और सेव करें।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        saveFeedbackBanner?.let { (isSuccess, message) ->
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSuccess) EmeraldPresentContainer else MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("doc_rbac_feedback_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSuccess) EmeraldPresent else MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { saveFeedbackBanner = null }) {
                            Text("बंद करें")
                        }
                    }
                }
            }
        }

        // Quick Search & Batch Save CTA
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = roleSearch,
                    onValueChange = { roleSearch = it },
                    placeholder = { Text("भूमिका खोजें (जैसे Vice Principal, Wing In-charge, Librarian)...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (roleSearch.isNotBlank()) {
                            IconButton(onClick = { roleSearch = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "साफ़ करें")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("doc_rbac_role_search")
                )

                Button(
                    onClick = {
                        saveFeedbackBanner = null
                        val updatedSettings = com.example.util.DocumentRbacEngine.applyMatrixToSettings(
                            settings = settings,
                            matrix = draftMatrix
                        )
                        if (onUpdateSettingsWithResult != null) {
                            isSavingBatch = true
                            onUpdateSettingsWithResult(updatedSettings) { ok, err ->
                                isSavingBatch = false
                                saveFeedbackBanner = if (ok) {
                                    true to "सभी ${com.example.util.DocumentRbacEngine.ALL_ROLES.size} भूमिकाओं की दस्तावेज़ RBAC अनुमतियाँ सफलतापूर्वक सेव की गईं (Saved)।"
                                } else {
                                    false to "सेव विफल: ${err ?: "त्रुटि"}"
                                }
                            }
                        } else {
                            onUpdateSettings(updatedSettings)
                            saveFeedbackBanner = true to "दस्तावेज़ RBAC अनुमतियाँ सेव की जा रही हैं।"
                        }
                    },
                    enabled = !isBusy && !isSavingBatch,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_document_rbac_matrix_btn")
                ) {
                    if (isSavingBatch || isBusy) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("दस्तावेज़ RBAC सेव हो रहा है...")
                    } else {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("सभी ${com.example.util.DocumentRbacEngine.ALL_ROLES.size} भूमिकाओं की दस्तावेज़ RBAC सेव करें (Save Document RBAC)")
                    }
                }
            }
        }

        // All 14 Roles from Central Role Registry
        items(visibleRoles, key = { it.key }) { roleEntry ->
            val rolePerms = draftMatrix[roleEntry.key].orEmpty()
            val lockedFull = roleEntry.lockedFullAccess
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("doc_rbac_role_card_${roleEntry.key.lowercase()}"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (lockedFull) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                )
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${roleEntry.labelHi} (${roleEntry.labelEn})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Role Key: ${roleEntry.key}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (lockedFull) {
                            Surface(
                                color = EmeraldPresentContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "LOCKED FULL ACCESS",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPresent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.example.util.DocumentRbacAction.entries.forEach { action ->
                            val isChecked = if (lockedFull) true else (rolePerms[action.key] == true)
                            FilterChip(
                                selected = isChecked,
                                enabled = !lockedFull && !isBusy && !isSavingBatch,
                                onClick = {
                                    val nextVal = !isChecked
                                    val updatedRoleMap = rolePerms.toMutableMap()
                                    updatedRoleMap[action.key] = nextVal
                                    // Smart consistency: disabling View clears Upload/Edit/Delete/Download;
                                    // enabling Upload/Edit/Delete/Download automatically enables View
                                    if (action == com.example.util.DocumentRbacAction.VIEW && !nextVal) {
                                        com.example.util.DocumentRbacAction.entries.forEach {
                                            updatedRoleMap[it.key] = false
                                        }
                                    } else if (action != com.example.util.DocumentRbacAction.VIEW && nextVal) {
                                        updatedRoleMap[com.example.util.DocumentRbacAction.VIEW.key] = true
                                    }
                                    draftMatrix = draftMatrix + (roleEntry.key to updatedRoleMap)
                                },
                                label = {
                                    Text("${action.labelEn} (${action.labelHi})")
                                },
                                modifier = Modifier.testTag("doc_rbac_${roleEntry.key.lowercase()}_${action.key}")
                            )
                        }
                    }
                }
            }
        }

        // Sensitive Document Category Restrictions for Students
        item {
            DocCategoryRestrictionCard(
                title = "विद्यार्थी / अभिभावक हेतु प्रतिबंधित दस्तावेज़ श्रेणियां",
                subtitle = "लाल (Restricted) श्रेणियां Firestore Rules द्वारा Student/Parent के लिए ब्लॉक रहेंगी",
                restrictedDocTypes = settings.restrictedDocTypesForStudents.toSet(),
                enabled = !isBusy,
                tagPrefix = "restrict_student_doc",
                onToggleDocType = { docTypeName ->
                    val updated = settings.restrictedDocTypesForStudents.toMutableSet().apply {
                        if (contains(docTypeName)) remove(docTypeName) else add(docTypeName)
                    }.toList()
                    onUpdateSettings(settings.copy(restrictedDocTypesForStudents = updated))
                }
            )
        }

        // Sensitive Document Category Restrictions for Teachers
        item {
            DocCategoryRestrictionCard(
                title = "शिक्षक हेतु प्रतिबंधित दस्तावेज़ श्रेणियां (Teacher Category Lock)",
                subtitle = "यदि चाहें तो विशिष्ट गोपनीय दस्तावेज़ श्रेणियां शिक्षकों के लिए भी ब्लॉक करें",
                restrictedDocTypes = settings.restrictedDocTypesForTeachers.toSet(),
                enabled = !isBusy,
                tagPrefix = "restrict_teacher_doc",
                onToggleDocType = { docTypeName ->
                    val updated = settings.restrictedDocTypesForTeachers.toMutableSet().apply {
                        if (contains(docTypeName)) remove(docTypeName) else add(docTypeName)
                    }.toList()
                    onUpdateSettings(settings.copy(restrictedDocTypesForTeachers = updated))
                }
            )
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun RoleDocPermissionCard(
    title: String,
    subtitle: String,
    accentColor: Color,
    canView: Boolean,
    canUpload: Boolean,
    canDelete: Boolean,
    enabled: Boolean,
    tagPrefix: String,
    onViewChange: (Boolean) -> Unit,
    onUploadChange: (Boolean) -> Unit,
    onDeleteChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            DocSwitchRow(
                label = "दस्तावेज़ देखें / सूची (View & List)",
                description = "Firestore allow get, list",
                checked = canView,
                enabled = enabled,
                tag = "${tagPrefix}_view",
                onCheckedChange = onViewChange
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            DocSwitchRow(
                label = "दस्तावेज़ अपलोड / एडिट (Upload & Edit)",
                description = "Firestore allow create, update",
                checked = canUpload,
                enabled = enabled,
                tag = "${tagPrefix}_upload",
                onCheckedChange = onUploadChange
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            DocSwitchRow(
                label = "दस्तावेज़ स्थायी हटाएं (Delete)",
                description = "Firestore allow delete",
                checked = canDelete,
                enabled = enabled,
                tag = "${tagPrefix}_delete",
                onCheckedChange = onDeleteChange
            )
        }
    }
}

@Composable
private fun DocSwitchRow(
    label: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(tag)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocCategoryRestrictionCard(
    title: String,
    subtitle: String,
    restrictedDocTypes: Set<String>,
    enabled: Boolean,
    tagPrefix: String,
    onToggleDocType: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DocumentType.entries.forEach { docType ->
                    val isRestricted = docType.name in restrictedDocTypes
                    FilterChip(
                        selected = isRestricted,
                        enabled = enabled,
                        onClick = { onToggleDocType(docType.name) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isRestricted) Icons.Default.Block else Icons.Default.CheckCircle,
                                contentDescription = if (isRestricted) "प्रतिबंधित" else "अनुमत",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (isRestricted) "${docType.hindiLabel} (ब्लॉक)" else docType.hindiLabel,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CrimsonAbsentContainer,
                            selectedLabelColor = CrimsonAbsent,
                            selectedLeadingIconColor = CrimsonAbsent
                        ),
                        modifier = Modifier.testTag("${tagPrefix}_${docType.name}")
                    )
                }
            }
        }
    }
}

@Composable
private fun FirestoreRulesPolicyTab(
    settings: SchoolSettings,
    previewRoleOverride: StaffRole?,
    isVerifiedSuperAdminOwner: Boolean = false,
    onSelectPreviewRole: (StaffRole?) -> Unit
) {
    val principalPerms = remember(settings) { EffectivePermissions.from(settings, StaffRole.PRINCIPAL) }
    val counselorPerms = remember(settings) { EffectivePermissions.from(settings, StaffRole.COUNSELOR) }
    val teacherPerms = remember(settings) { EffectivePermissions.from(settings, StaffRole.TEACHER) }
    val studentPerms = remember(settings) { EffectivePermissions.from(settings, StaffRole.STUDENT) }
    val staffPerms = remember(settings) { EffectivePermissions.from(settings, StaffRole.STAFF) }
    val previewableRoles = remember(isVerifiedSuperAdminOwner) {
        com.example.ui.components.previewableRolesFor(
            if (isVerifiedSuperAdminOwner) StaffRole.SUPER_ADMIN else StaffRole.PRINCIPAL
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live Sandbox Role Tester
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "लाइव भूमिका प्रीव्यू (Live Role Experience — सभी ${previewableRoles.size} रोल)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "किसी भी भूमिका को चुनकर पूरे ऐप का वास्तविक अनुभव देखें। ऊपर बने प्रीव्यू बैनर से कभी भी सामान्य मोड पर लौटें:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = previewRoleOverride == null,
                                onClick = { onSelectPreviewRole(null) },
                                label = { Text(if (isVerifiedSuperAdminOwner) "Super Admin (Actual)" else "Principal (Actual)") },
                                modifier = Modifier.testTag("rbac_preview_ACTUAL")
                            )
                        }
                        items(previewableRoles, key = { it.name }) { role ->
                            FilterChip(
                                selected = previewRoleOverride == role,
                                onClick = { onSelectPreviewRole(role) },
                                label = { Text("${role.englishLabel} Preview") },
                                modifier = Modifier.testTag("rbac_preview_${role.name}")
                            )
                        }
                    }
                }
            }
        }

        // Effective Matrix Summary Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "सक्रिय सर्वर नीति सारांश (/student_documents/{docId})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    PolicyMatrixRow("Principal / Admin", principalPerms)
                    HorizontalDivider()
                    PolicyMatrixRow("Counselor / Mentor (परामर्शदाता)", counselorPerms)
                    HorizontalDivider()
                    PolicyMatrixRow("Teacher", teacherPerms)
                    HorizontalDivider()
                    PolicyMatrixRow("Student / Parent", studentPerms)
                    HorizontalDivider()
                    PolicyMatrixRow("Other Staff", staffPerms)
                }
            }
        }

        // Server Rules Enforcement Inspector
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Deployed Firestore Rules Enforcement",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = buildString {
                                appendLine("match /student_documents/{docId} {")
                                appendLine("  allow get: isAdminOrPrincipal(ownerId) ||")
                                appendLine("    (uid in authorizedUids &&")
                                appendLine("     canRoleListDocuments(ownerId) &&")
                                appendLine("     isDocTypeAllowedForRole(ownerId, docType));")
                                appendLine("  allow list: isBootstrapPrincipal() || ownerId == uid ||")
                                appendLine("    (uid in authorizedUids && canRoleListDocuments(ownerId));")
                                appendLine("  allow create: canRoleUploadDocument(ownerId, docType);")
                                appendLine("  allow update: canRoleUploadDocument(ownerId, docType);")
                                appendLine("  allow delete: canRoleDeleteDocument(ownerId, docType);")
                                append("}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Text(
                        text = "Role resolution order: (1) Workspace Owner / Bootstrap Principal -> PRINCIPAL, " +
                            "(2) school_settings.roleByUid[uid], (3) staff_profiles[uid].role, (4) Default least-privilege STUDENT.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun PolicyMatrixRow(
    roleTitle: String,
    perms: EffectivePermissions
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = roleTitle,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VerdictPill("GET/LIST", perms.canViewDocuments, Modifier.weight(1f))
            VerdictPill("UPLOAD", perms.canUploadDocuments, Modifier.weight(1f))
            VerdictPill("DELETE", perms.canDeleteDocuments, Modifier.weight(1f))
        }
        if (perms.restrictedDocTypes.isNotEmpty()) {
            val labels = perms.restrictedDocTypes.joinToString(", ") {
                DocumentType.safeValueOf(it).englishLabel
            }
            Text(
                text = "Blocked categories: $labels",
                style = MaterialTheme.typography.labelSmall,
                color = CrimsonAbsent
            )
        }
    }
}

@Composable
private fun VerdictPill(
    op: String,
    allowed: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (allowed) EmeraldPresentContainer else CrimsonAbsentContainer,
        modifier = modifier
    ) {
        Text(
            text = if (allowed) "$op: ALLOW" else "$op: DENY",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (allowed) EmeraldPresent else CrimsonAbsent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RoleAndDocumentAccessScreenPreview() {
    SandipaniSchoolTheme {
        RoleAndDocumentAccessScreen(
            settings = SchoolSettings(
                ownerId = "principal_001",
                authorizedUids = listOf("principal_001", "teacher_101", "student_202"),
                roleByUid = mapOf(
                    "principal_001" to StaffRole.PRINCIPAL.name,
                    "teacher_101" to StaffRole.TEACHER.name,
                    "student_202" to StaffRole.STUDENT.name
                )
            ),
            schoolStaffProfiles = listOf(
                StaffProfile(userId = "principal_001", displayName = "दिलीप जायसवाल", email = "jaiswaldilip8@gmail.com", role = StaffRole.PRINCIPAL.name),
                StaffProfile(userId = "teacher_101", displayName = "राकेश शर्मा", email = "rakesh@school.edu", role = StaffRole.TEACHER.name),
                StaffProfile(userId = "student_202", displayName = "आरव वर्मा", email = "aarav@student.edu", role = StaffRole.STUDENT.name)
            ),
            currentUserId = "principal_001",
            isActualPrincipal = true,
            previewRoleOverride = null,
            isBusy = false,
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onUpdateSettings = {},
            onAuthorizeMember = { _, _ -> },
            onUpdateMemberRole = { _, _ -> },
            onRevokeMember = {},
            onSelectPreviewRole = {}
        )
    }
}
