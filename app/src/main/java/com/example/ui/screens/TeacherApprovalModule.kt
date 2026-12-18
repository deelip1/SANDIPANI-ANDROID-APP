package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountStatus
import com.example.data.model.AuditLog
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.StaffRole
import com.example.data.model.TeacherApprovalAssignment
import com.example.data.model.TeacherApprovalSummary
import com.example.data.model.TeacherClassIdMapper
import com.example.data.model.TeacherRegistration
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnSaffronContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.viewmodel.UiState
import com.example.util.TeacherActivationStatus
import com.example.util.TeacherRecordSource
import com.example.util.TestLabRegistrationDetector
import com.example.util.UnifiedTeacherRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Principal Dashboard `TeacherApprovalModule`:
 * - Live Firestore query for `teacher_registrations` where `accountStatus == 'PENDING_APPROVAL'`
 *   (surfaced via [pendingRegistrationsState] with Loading / Success / Error + Retry handling).
 * - Inline multi-select `class_id` & `section_id` mapper on every pending applicant card plus
 *   one-tap APPROVE (writes `accountStatus = 'APPROVED'`, `class_ids`, `section_ids`) and
 *   REJECT (writes `accountStatus = 'REJECTED'` with reason).
 * - Full Approved & Rejected teacher lifecycle management (edit mapping, activate/deactivate, delete).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherApprovalModule(
    pendingRegistrationsState: UiState<List<TeacherRegistration>>,
    pendingRegistrations: List<TeacherRegistration>,
    approvedRegistrations: List<TeacherRegistration>,
    rejectedRegistrations: List<TeacherRegistration>,
    summary: TeacherApprovalSummary,
    availableClasses: List<String>,
    availableSections: List<String>,
    adminNotificationEmails: List<String>,
    auditLogs: List<AuditLog>,
    isBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onRetryPendingQuery: () -> Unit,
    onApproveWithAssignment: (TeacherRegistration, TeacherApprovalAssignment) -> Unit,
    onRejectWithReason: (TeacherRegistration, String) -> Unit,
    onToggleActive: (TeacherRegistration, Boolean) -> Unit,
    onToggleAttendancePermission: (TeacherRegistration, Boolean) -> Unit = { _, _ -> },
    onDeleteRegistration: (TeacherRegistration) -> Unit,
    onSaveNotificationEmails: (String) -> Unit,
    onBack: () -> Unit,
    unifiedTeachers: List<UnifiedTeacherRecord> = emptyList(),
    onOpenAssignClasses: (UnifiedTeacherRecord) -> Unit = {},
    onToggleImportedTeacherActive: (UnifiedTeacherRecord, Boolean) -> Unit = { _, _ -> },
    onEditImportedTeacher: (UnifiedTeacherRecord) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(if (pendingRegistrations.isNotEmpty()) 1 else 2) }
    var searchQuery by remember { mutableStateOf("") }
    var viewingProfile by remember { mutableStateOf<TeacherRegistration?>(null) }
    var viewingUnifiedProfile by remember { mutableStateOf<UnifiedTeacherRecord?>(null) }
    var advancedApproveTarget by remember { mutableStateOf<Triple<TeacherRegistration, Set<String>, Set<String>>?>(null) }
    var rejectingTarget by remember { mutableStateOf<TeacherRegistration?>(null) }
    var deletingTarget by remember { mutableStateOf<TeacherRegistration?>(null) }
    var showEmailSettingsDialog by remember { mutableStateOf(false) }
    var showAuditLogsDialog by remember { mutableStateOf(false) }

    val classList = remember(availableClasses) { availableClasses.ifEmpty { SCHOOL_CLASSES } }
    val sectionList = remember(availableSections) { availableSections.ifEmpty { SCHOOL_SECTIONS } }

    val filterList: (List<TeacherRegistration>) -> List<TeacherRegistration> = { items ->
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) {
            items
        } else {
            items.filter { reg ->
                reg.fullName.lowercase(Locale.ROOT).contains(q) ||
                    reg.email.lowercase(Locale.ROOT).contains(q) ||
                    reg.mobileNumber.contains(q) ||
                    reg.designation.lowercase(Locale.ROOT).contains(q) ||
                    reg.requestedSubject.lowercase(Locale.ROOT).contains(q) ||
                    reg.resolvedClassIds.any { it.lowercase(Locale.ROOT).contains(q) } ||
                    reg.resolvedSectionIds.any { it.lowercase(Locale.ROOT).contains(q) }
            }
        }
    }

    val filterUnified: (List<UnifiedTeacherRecord>) -> List<UnifiedTeacherRecord> = { items ->
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) {
            items
        } else {
            items.filter { rec ->
                rec.fullName.lowercase(Locale.ROOT).contains(q) ||
                    rec.normalizedEmail.contains(q) ||
                    rec.mobileNumber.contains(q) ||
                    rec.displayTeacherId.lowercase(Locale.ROOT).contains(q) ||
                    rec.designation.lowercase(Locale.ROOT).contains(q) ||
                    rec.assignedClasses.any { it.lowercase(Locale.ROOT).contains(q) } ||
                    rec.assignedSubjects.any { it.lowercase(Locale.ROOT).contains(q) }
            }
        }
    }

    val livePendingList = remember(pendingRegistrationsState, pendingRegistrations) {
        val fromQuery = (pendingRegistrationsState as? UiState.Success)?.data.orEmpty()
        (fromQuery + pendingRegistrations)
            .distinctBy { it.resolvedUid.ifBlank { it.id } }
            .sortedByDescending { it.registeredAtMillis }
    }
    val allUnifiedTeachers = remember(unifiedTeachers, searchQuery) { filterUnified(unifiedTeachers) }
    val approvedUnifiedTeachers = remember(unifiedTeachers, searchQuery) {
        filterUnified(unifiedTeachers.filter { it.approvalStatus == AccountStatus.APPROVED && it.isActive })
    }
    val inactiveOrRejectedUnified = remember(unifiedTeachers, searchQuery) {
        filterUnified(unifiedTeachers.filter { it.approvalStatus == AccountStatus.REJECTED || !it.isActive })
    }
    val filteredPending = remember(livePendingList, searchQuery) { filterList(livePendingList) }
    val filteredApproved = remember(approvedRegistrations, searchQuery) { filterList(approvedRegistrations) }
    val filteredRejected = remember(rejectedRegistrations, searchQuery) { filterList(rejectedRegistrations) }
    val totalApprovedDisplayCount = remember(unifiedTeachers, approvedRegistrations) {
        if (unifiedTeachers.isNotEmpty()) {
            unifiedTeachers.count { it.approvalStatus == AccountStatus.APPROVED && it.isActive }
        } else {
            approvedRegistrations.size
        }
    }
    val totalRejectedOrInactiveCount = remember(unifiedTeachers, rejectedRegistrations) {
        if (unifiedTeachers.isNotEmpty()) {
            unifiedTeachers.count { it.approvalStatus == AccountStatus.REJECTED || !it.isActive }
        } else {
            rejectedRegistrations.size
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "शिक्षक पंजीयन एवं अनुमोदन",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "TeacherApprovalModule • Principal Queue",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("approval_panel_back")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRetryPendingQuery,
                        modifier = Modifier.testTag("approval_refresh_query_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Pending Query")
                    }
                    IconButton(
                        onClick = { showEmailSettingsDialog = true },
                        modifier = Modifier.testTag("approval_email_settings_button")
                    ) {
                        Icon(Icons.Default.Email, contentDescription = "Notification Email Settings")
                    }
                    IconButton(
                        onClick = { showAuditLogsDialog = true },
                        modifier = Modifier.testTag("approval_audit_logs_button")
                    ) {
                        Icon(Icons.Default.History, contentDescription = "Audit Logs")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("teacher_approval_module_root")
        ) {
            // Live Firestore Query Status Ribbon + Metrics Summary
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (pendingRegistrationsState) {
                                            is UiState.Success -> EmeraldPresent
                                            is UiState.Loading -> SaffronGold
                                            is UiState.Error -> CrimsonAbsent
                                        }
                                    )
                            )
                            Text(
                                text = "Firestore Live: accountStatus == 'PENDING_APPROVAL'",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (livePendingList.isNotEmpty()) SaffronContainer else EmeraldPresentContainer
                        ) {
                            Text(
                                text = "${livePendingList.size} लंबित",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (livePendingList.isNotEmpty()) OnSaffronContainer else EmeraldPresent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ModuleMetricTile("कुल", summary.totalTeachers, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        ModuleMetricTile("लंबित", livePendingList.size, SaffronGold, Modifier.weight(1f))
                        ModuleMetricTile("स्वीकृत", summary.approvedActive, EmeraldPresent, Modifier.weight(1f))
                        ModuleMetricTile("अस्वीकृत", summary.rejected, CrimsonAbsent, Modifier.weight(1f))
                        ModuleMetricTile("निष्क्रिय", summary.inactive, MaterialTheme.colorScheme.outline, Modifier.weight(1f))
                    }
                }
            }

            // Feedback banners
            if (!statusMessage.isNullOrBlank()) {
                Surface(
                    color = EmeraldPresentContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldPresent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            // Four Tabs: All Teachers / Pending Approval / Approved Teachers / Rejected-Inactive
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 8.dp
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("All (${unifiedTeachers.size.takeIf { it > 0 } ?: summary.totalTeachers})", maxLines = 1) },
                    modifier = Modifier.testTag("tab_all_teachers")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Pending (${livePendingList.size})", maxLines = 1) },
                    modifier = Modifier.testTag("tab_pending_registrations")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Approved ($totalApprovedDisplayCount)", maxLines = 1) },
                    modifier = Modifier.testTag("tab_approved_teachers")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Rejected/Inactive ($totalRejectedOrInactiveCount)", maxLines = 1) },
                    modifier = Modifier.testTag("tab_rejected_registrations")
                )
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("शिक्षक नाम, ईमेल, मोबाइल या CLASS_ID खोजें...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "खोज साफ़ करें")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("approval_module_search_input")
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("approval_module_list"),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        if (allUnifiedTeachers.isEmpty()) {
                            item {
                                EmptyApprovalTabCard(
                                    title = "कोई शिक्षक रिकॉर्ड नहीं मिला",
                                    subtitle = "Imported teachers from Staff Master File and manually registered teachers appear here."
                                )
                            }
                        } else {
                            itemsIndexed(allUnifiedTeachers, key = { _, it -> "all_${it.canonicalKey}" }) { _, teacher ->
                                UnifiedTeacherDirectoryCard(
                                    teacher = teacher,
                                    isBusy = isBusy,
                                    onViewProfile = {
                                        if (teacher.teacherRegistration != null) {
                                            viewingProfile = teacher.teacherRegistration
                                        } else {
                                            viewingUnifiedProfile = teacher
                                        }
                                    },
                                    onEdit = {
                                        if (teacher.staffRecord != null) {
                                            onEditImportedTeacher(teacher)
                                        } else if (teacher.teacherRegistration != null) {
                                            val reg = teacher.teacherRegistration
                                            advancedApproveTarget = Triple(
                                                reg,
                                                reg.assignedClasses.ifEmpty { TeacherClassIdMapper.fromClassIds(reg.classIds) }.toSet(),
                                                reg.assignedSections.ifEmpty { TeacherClassIdMapper.fromSectionIds(reg.sectionIds) }.toSet()
                                            )
                                        } else {
                                            onEditImportedTeacher(teacher)
                                        }
                                    },
                                    onAssignClasses = { onOpenAssignClasses(teacher) },
                                    onToggleActive = { enable ->
                                        onToggleImportedTeacherActive(teacher, enable)
                                    }
                                )
                            }
                        }
                    }

                    1 -> {
                        when (pendingRegistrationsState) {
                            is UiState.Loading -> {
                                item {
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(32.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(32.dp))
                                            Text(
                                                text = "लंबित शिक्षक पंजीयन लोड हो रहे हैं...\nQuerying PENDING_APPROVAL records from Firestore",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            is UiState.Error -> {
                                item {
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(20.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ErrorOutline,
                                                    contentDescription = "त्रुटि",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                                Text(
                                                    text = "Firestore Query त्रुटि",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                            Text(
                                                text = pendingRegistrationsState.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            Button(
                                                onClick = onRetryPendingQuery,
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("pending_query_retry_button")
                                            ) {
                                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("पुनः प्रयास करें (Retry)")
                                            }
                                        }
                                    }
                                }
                            }

                            is UiState.Success -> {
                                if (filteredPending.isEmpty()) {
                                    item {
                                        EmptyApprovalTabCard(
                                            title = "कोई लंबित शिक्षक पंजीयन नहीं है",
                                            subtitle = "No users currently match accountStatus == 'PENDING_APPROVAL'."
                                        )
                                    }
                                } else {
                                    itemsIndexed(filteredPending, key = { _, it -> it.resolvedUid }) { idx, reg ->
                                        PendingTeacherApprovalCard(
                                            registration = reg,
                                            availableClasses = classList,
                                            availableSections = sectionList,
                                            defaultExpanded = idx == 0,
                                            isBusy = isBusy,
                                            onQuickApprove = { assignment ->
                                                onApproveWithAssignment(reg, assignment)
                                            },
                                            onToggleApproved = { approved ->
                                                onToggleActive(reg, approved)
                                            },
                                            onOpenAdvancedDialog = { pickedClasses, pickedSections ->
                                                advancedApproveTarget = Triple(reg, pickedClasses, pickedSections)
                                            },
                                            onReject = { rejectingTarget = reg },
                                            onViewProfile = { viewingProfile = reg },
                                            onDelete = { deletingTarget = reg }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        if (unifiedTeachers.isNotEmpty()) {
                            if (approvedUnifiedTeachers.isEmpty()) {
                                item {
                                    EmptyApprovalTabCard(
                                        title = "कोई स्वीकृत शिक्षक नहीं है",
                                        subtitle = "All approved imported staff and approved registered teachers appear here, even before first login activation."
                                    )
                                }
                            } else {
                                itemsIndexed(approvedUnifiedTeachers, key = { _, it -> "approved_${it.canonicalKey}" }) { _, teacher ->
                                    UnifiedTeacherDirectoryCard(
                                        teacher = teacher,
                                        isBusy = isBusy,
                                        onViewProfile = {
                                            if (teacher.teacherRegistration != null) {
                                                viewingProfile = teacher.teacherRegistration
                                            } else {
                                                viewingUnifiedProfile = teacher
                                            }
                                        },
                                        onEdit = {
                                            if (teacher.staffRecord != null) {
                                                onEditImportedTeacher(teacher)
                                            } else if (teacher.teacherRegistration != null) {
                                                val reg = teacher.teacherRegistration
                                                advancedApproveTarget = Triple(
                                                    reg,
                                                    reg.assignedClasses.ifEmpty { TeacherClassIdMapper.fromClassIds(reg.classIds) }.toSet(),
                                                    reg.assignedSections.ifEmpty { TeacherClassIdMapper.fromSectionIds(reg.sectionIds) }.toSet()
                                                )
                                            } else {
                                                onEditImportedTeacher(teacher)
                                            }
                                        },
                                        onAssignClasses = { onOpenAssignClasses(teacher) },
                                        onToggleActive = { enable ->
                                            onToggleImportedTeacherActive(teacher, enable)
                                        }
                                    )
                                }
                            }
                        } else if (filteredApproved.isEmpty()) {
                            item {
                                EmptyApprovalTabCard(
                                    title = "कोई स्वीकृत शिक्षक नहीं है",
                                    subtitle = "Approved teachers with mapped class_ids & section_ids will appear here."
                                )
                            }
                        } else {
                            itemsIndexed(filteredApproved, key = { _, it -> it.resolvedUid }) { _, reg ->
                                ProcessedTeacherCard(
                                    registration = reg,
                                    isBusy = isBusy,
                                    onViewProfile = { viewingProfile = reg },
                                    onEditMapping = {
                                        advancedApproveTarget = Triple(
                                            reg,
                                            reg.assignedClasses.ifEmpty { TeacherClassIdMapper.fromClassIds(reg.classIds) }.toSet(),
                                            reg.assignedSections.ifEmpty { TeacherClassIdMapper.fromSectionIds(reg.sectionIds) }.toSet()
                                        )
                                    },
                                    onToggleActive = { active -> onToggleActive(reg, active) },
                                    onToggleAttendancePermission = { canMark ->
                                        onToggleAttendancePermission(reg, canMark)
                                    },
                                    onDelete = { deletingTarget = reg }
                                )
                            }
                        }
                    }

                    else -> {
                        if (unifiedTeachers.isNotEmpty()) {
                            if (inactiveOrRejectedUnified.isEmpty() && filteredRejected.isEmpty()) {
                                item {
                                    EmptyApprovalTabCard(
                                        title = "कोई अस्वीकृत या निष्क्रिय शिक्षक नहीं है",
                                        subtitle = "Rejected teacher applications or disabled staff accounts appear here."
                                    )
                                }
                            } else {
                                itemsIndexed(inactiveOrRejectedUnified, key = { _, it -> "inact_${it.canonicalKey}" }) { _, teacher ->
                                    UnifiedTeacherDirectoryCard(
                                        teacher = teacher,
                                        isBusy = isBusy,
                                        onViewProfile = {
                                            if (teacher.teacherRegistration != null) {
                                                viewingProfile = teacher.teacherRegistration
                                            } else {
                                                viewingUnifiedProfile = teacher
                                            }
                                        },
                                        onEdit = {
                                            if (teacher.staffRecord != null) {
                                                onEditImportedTeacher(teacher)
                                            } else if (teacher.teacherRegistration != null) {
                                                advancedApproveTarget = Triple(teacher.teacherRegistration, emptySet(), setOf("A"))
                                            }
                                        },
                                        onAssignClasses = { onOpenAssignClasses(teacher) },
                                        onToggleActive = { enable ->
                                            onToggleImportedTeacherActive(teacher, enable)
                                        }
                                    )
                                }
                            }
                        } else if (filteredRejected.isEmpty()) {
                            item {
                                EmptyApprovalTabCard(
                                    title = "कोई अस्वीकृत पंजीयन नहीं है",
                                    subtitle = "Rejected teacher applications can be reconsidered here."
                                )
                            }
                        } else {
                            itemsIndexed(filteredRejected, key = { _, it -> it.resolvedUid }) { _, reg ->
                                ProcessedTeacherCard(
                                    registration = reg,
                                    isBusy = isBusy,
                                    onViewProfile = { viewingProfile = reg },
                                    onEditMapping = {
                                        advancedApproveTarget = Triple(reg, emptySet(), setOf("A"))
                                    },
                                    onToggleActive = { active -> onToggleActive(reg, active) },
                                    onToggleAttendancePermission = { canMark ->
                                        onToggleAttendancePermission(reg, canMark)
                                    },
                                    onDelete = { deletingTarget = reg }
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(28.dp)) }
            }
        }
    }

    // Dialogs
    viewingProfile?.let { reg ->
        TeacherProfileDetailDialog(
            registration = reg,
            onEditOrApprove = {
                viewingProfile = null
                advancedApproveTarget = Triple(
                    reg,
                    reg.assignedClasses.ifEmpty { TeacherClassIdMapper.fromClassIds(reg.classIds) }.toSet(),
                    reg.assignedSections.ifEmpty { TeacherClassIdMapper.fromSectionIds(reg.sectionIds) }.toSet()
                )
            },
            onDismiss = { viewingProfile = null }
        )
    }

    advancedApproveTarget?.let { (reg, initialClasses, initialSections) ->
        AdvancedApproveAndMapDialog(
            registration = reg,
            availableClasses = classList,
            availableSections = sectionList,
            initialSelectedClasses = initialClasses,
            initialSelectedSections = initialSections,
            onConfirm = { assignment ->
                onApproveWithAssignment(reg, assignment)
                advancedApproveTarget = null
            },
            onDismiss = { advancedApproveTarget = null }
        )
    }

    rejectingTarget?.let { reg ->
        RejectRegistrationDialog(
            registration = reg,
            onConfirmReject = { reason ->
                onRejectWithReason(reg, reason)
                rejectingTarget = null
            },
            onDismiss = { rejectingTarget = null }
        )
    }

    deletingTarget?.let { reg ->
        DeleteRegistrationDialog(
            registration = reg,
            onConfirmDelete = {
                onDeleteRegistration(reg)
                deletingTarget = null
            },
            onDismiss = { deletingTarget = null }
        )
    }

    if (showEmailSettingsDialog) {
        AdminNotificationEmailsDialog(
            adminNotificationEmails = adminNotificationEmails,
            onSave = { emails ->
                onSaveNotificationEmails(emails)
                showEmailSettingsDialog = false
            },
            onDismiss = { showEmailSettingsDialog = false }
        )
    }

    if (showAuditLogsDialog) {
        SecurityAuditLogsDialog(
            auditLogs = auditLogs,
            onDismiss = { showAuditLogsDialog = false }
        )
    }

    viewingUnifiedProfile?.let { teacher ->
        UnifiedTeacherProfileDialog(
            teacher = teacher,
            onAssignClasses = {
                viewingUnifiedProfile = null
                onOpenAssignClasses(teacher)
            },
            onEdit = {
                viewingUnifiedProfile = null
                onEditImportedTeacher(teacher)
            },
            onDismiss = { viewingUnifiedProfile = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PendingTeacherApprovalCard(
    registration: TeacherRegistration,
    availableClasses: List<String>,
    availableSections: List<String>,
    defaultExpanded: Boolean,
    isBusy: Boolean,
    onQuickApprove: (TeacherApprovalAssignment) -> Unit,
    onToggleApproved: (Boolean) -> Unit,
    onOpenAdvancedDialog: (Set<String>, Set<String>) -> Unit,
    onReject: () -> Unit,
    onViewProfile: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    var isMappingExpanded by remember(registration.resolvedUid) { mutableStateOf(defaultExpanded) }

    var selectedRole by remember(registration.resolvedUid) {
        mutableStateOf(registration.resolvedRequestedRole)
    }
    var selectedClasses by remember(registration.resolvedUid) {
        mutableStateOf(
            when {
                registration.requestedClasses.isNotEmpty() -> registration.requestedClasses.toSet()
                registration.requestedClass.isNotBlank() -> setOf(registration.requestedClass)
                else -> emptySet()
            }
        )
    }
    var selectedSections by remember(registration.resolvedUid) {
        mutableStateOf(
            when {
                registration.requestedSections.isNotEmpty() -> registration.requestedSections.toSet()
                registration.requestedSection.isNotBlank() -> setOf(registration.requestedSection)
                else -> setOf("A")
            }
        )
    }
    var isClassTeacher by remember(registration.resolvedUid) {
        mutableStateOf(registration.requestedIsClassTeacher || registration.isClassTeacher)
    }
    var canMarkAttendance by remember(registration.resolvedUid) { mutableStateOf(true) }
    var canAccessStudents by remember(registration.resolvedUid) { mutableStateOf(true) }

    val mappedClassIds = remember(selectedClasses) {
        TeacherClassIdMapper.toClassIds(selectedClasses.toList())
    }
    val mappedSectionIds = remember(selectedSections) {
        TeacherClassIdMapper.toSectionIds(selectedSections.toList())
    }
    val initials = remember(registration.fullName) {
        registration.fullName.trim().split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifBlank { "T" }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_teacher_card_${registration.resolvedUid}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Identity Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column {
                        Text(
                            text = registration.fullName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${registration.designation} • अनुरोधित भूमिका: ${registration.resolvedRequestedRole.hindiLabel} (${registration.resolvedRequestedRole.englishLabel})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (TestLabRegistrationDetector.isAutomatedTestLabRegistration(registration)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.testTag("pending_teacher_test_lab_bot_badge_${registration.resolvedUid}")
                        ) {
                            Text(
                                text = TestLabRegistrationDetector.TEST_LAB_BOT_TAG,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SaffronContainer
                    ) {
                        Text(
                            text = "PENDING_APPROVAL",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = OnSaffronContainer,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Dynamic One-Tap Approved Status Switch (syncs Firestore immediately)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EmeraldPresentContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "तुरंत स्वीकृत करें (Approved Toggle)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPresent
                        )
                        Text(
                            text = "ऑन करते ही Firestore में खाता स्वीकृत व उपस्थिति अनुमति सक्रिय होगी",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = registration.statusEnum == AccountStatus.APPROVED,
                        enabled = !isBusy,
                        onCheckedChange = { checked -> onToggleApproved(checked) },
                        modifier = Modifier.testTag("pending_approved_switch_${registration.resolvedUid}")
                    )
                }
            }

            // Contact & Applicant Request Metadata
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "${registration.email}  •  ${registration.mobileNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (registration.requestedSubject.isNotBlank() || registration.requestedClass.isNotBlank() || registration.employeeId.isNotBlank()) {
                    val emp = if (registration.employeeId.isNotBlank()) "ID: ${registration.employeeId} | " else ""
                    Text(
                        text = "${emp}विषय: ${registration.requestedSubject.ifBlank { "—" }} | अनुरोधित कक्षा: ${registration.requestedClass.ifBlank { "—" }} ${registration.requestedSection}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (registration.registeredAtMillis > 0L) {
                    Text(
                        text = "पंजीयन समय: ${dateFmt.format(Date(registration.registeredAtMillis))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Inline Class/Section ID Mapper Header Toggle
            Surface(
                onClick = { isMappingExpanded = !isMappingExpanded },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("toggle_mapping_panel_${registration.resolvedUid}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "कक्षा व सेक्शन मैपिंग (Map class_ids & section_ids)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (mappedClassIds.isEmpty()) {
                                "चयनित: अभी कोई कक्षा चयनित नहीं • टैप करके चुनें"
                            } else {
                                "class_ids: ${mappedClassIds.joinToString(", ")} • section_ids: ${mappedSectionIds.joinToString(", ")}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (isMappingExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isMappingExpanded) "संक्षिप्त करें" else "विस्तृत करें",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Expandable Inline class_id & section_id Multi-Select Mapping Panel
            AnimatedVisibility(visible = isMappingExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "0. अंतिम भूमिका चुनें (Assign Role — Admin/Principal)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StaffRole.ASSIGNABLE_SCHOOL_ROLES.forEach { roleOption ->
                            FilterChip(
                                selected = selectedRole == roleOption,
                                onClick = { selectedRole = roleOption },
                                label = {
                                    Text(
                                        text = roleOption.englishLabel,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("inline_role_chip_${registration.resolvedUid}_${roleOption.name}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "1. class_id सूची चुनें (Select Classes)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (selectedClasses.isNotEmpty()) {
                            TextButton(
                                onClick = { selectedClasses = emptySet() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("साफ़ करें", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        availableClasses.forEach { cls ->
                            val picked = cls in selectedClasses
                            val classId = TeacherClassIdMapper.toClassId(cls)
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedClasses = if (picked) selectedClasses - cls else selectedClasses + cls
                                },
                                label = {
                                    Text(
                                        text = "$cls • $classId",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("inline_class_chip_${registration.resolvedUid}_$classId")
                            )
                        }
                    }

                    Text(
                        text = "2. section_id सूची चुनें (Select Sections)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        availableSections.forEach { sec ->
                            val picked = sec in selectedSections
                            val sectionId = TeacherClassIdMapper.toSectionId(sec)
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedSections = if (picked) selectedSections - sec else selectedSections + sec
                                },
                                label = {
                                    Text(
                                        text = "Sec $sec • $sectionId",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("inline_section_chip_${registration.resolvedUid}_$sectionId")
                            )
                        }
                    }

                    // Compact Permission Toggles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "कक्षा शिक्षक (Class Teacher)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(checked = isClassTeacher, onCheckedChange = { isClassTeacher = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("उपस्थिति (Attendance)", style = MaterialTheme.typography.labelSmall)
                            Switch(checked = canMarkAttendance, onCheckedChange = { canMarkAttendance = it })
                        }
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("छात्र रिकॉर्ड", style = MaterialTheme.typography.labelSmall)
                            Switch(checked = canAccessStudents, onCheckedChange = { canAccessStudents = it })
                        }
                    }

                    // Advanced Role/Subject button
                    TextButton(
                        onClick = { onOpenAdvancedDialog(selectedClasses, selectedSections) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("advanced_mapping_btn_${registration.resolvedUid}")
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("भूमिका / विषय / अतिरिक्त जिम्मेदारी सेट करें (Advanced Options)")
                    }
                }
            }

            HorizontalDivider()

            // Primary Approve / Reject Actions (48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val classesOut = selectedClasses.toList()
                        val sectionsOut = selectedSections.toList().ifEmpty { listOf("A") }
                        val subjectsOut = listOfNotNull(registration.requestedSubject.takeIf { it.isNotBlank() })
                        onQuickApprove(
                            TeacherApprovalAssignment(
                                role = selectedRole,
                                assignedClasses = classesOut,
                                assignedSections = sectionsOut,
                                classIds = TeacherClassIdMapper.toClassIds(classesOut),
                                sectionIds = TeacherClassIdMapper.toSectionIds(sectionsOut),
                                assignedSubjects = subjectsOut,
                                isClassTeacher = isClassTeacher,
                                classTeacherClass = registration.requestedClassTeacherClass.ifBlank { classesOut.firstOrNull().orEmpty() },
                                classTeacherSection = registration.requestedClassTeacherSection.ifBlank { sectionsOut.firstOrNull().orEmpty() },
                                canMarkAttendance = canMarkAttendance,
                                canAccessStudents = canAccessStudents
                            )
                        )
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("approve_btn_${registration.resolvedUid}")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("APPROVE", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onReject,
                    enabled = !isBusy,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("reject_btn_${registration.resolvedUid}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("REJECT", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            }

            // Secondary Profile / Delete Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onViewProfile,
                    enabled = !isBusy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("view_profile_btn_${registration.resolvedUid}")
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("प्रोफ़ाइल देखें (Profile)")
                }
                TextButton(
                    onClick = onDelete,
                    enabled = !isBusy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("delete_btn_${registration.resolvedUid}")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(4.dp))
                    Text("हटाएं (Delete)", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProcessedTeacherCard(
    registration: TeacherRegistration,
    isBusy: Boolean,
    onViewProfile: () -> Unit,
    onEditMapping: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onToggleAttendancePermission: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val status = registration.statusEnum
    val badgeColor = when (status) {
        AccountStatus.APPROVED -> EmeraldPresent
        AccountStatus.REJECTED -> CrimsonAbsent
        AccountStatus.INACTIVE -> MaterialTheme.colorScheme.outline
        AccountStatus.PENDING_APPROVAL -> SaffronGold
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("teacher_reg_card_${registration.resolvedUid}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.HowToReg,
                        contentDescription = null,
                        tint = badgeColor
                    )
                    Column {
                        Text(
                            text = registration.fullName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${registration.designation} • ${registration.staffRole.englishLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = registration.accountStatus,
                        color = badgeColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "${registration.email}  •  ${registration.mobileNumber}",
                style = MaterialTheme.typography.bodySmall
            )

            // Mapped class_ids & section_ids chips
            if (registration.resolvedClassIds.isNotEmpty() || registration.resolvedSectionIds.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    registration.resolvedClassIds.forEach { cid ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = cid,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    registration.resolvedSectionIds.forEach { sid ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = sid,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            if (registration.rejectionReason.isNotBlank() && status == AccountStatus.REJECTED) {
                Text(
                    text = "अस्वीकृति कारण: ${registration.rejectionReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Dynamic Principal Permission Switches (Approved Status + Mark Attendance)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "स्वीकृत स्थिति (Approved)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (status == AccountStatus.APPROVED) {
                                    "सक्रिय — विद्यालय डेटा व लॉगिन अनुमत"
                                } else {
                                    "निष्क्रिय/अस्वीकृत — स्विच ऑन कर तुरंत स्वीकृत करें"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = status == AccountStatus.APPROVED,
                            enabled = !isBusy,
                            onCheckedChange = { checked -> onToggleActive(checked) },
                            modifier = Modifier.testTag("approved_status_switch_${registration.resolvedUid}")
                        )
                    }

                    if (status == AccountStatus.APPROVED) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "उपस्थिति दर्ज करने की अनुमति (Mark Attendance)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (registration.canMarkAttendance) {
                                        if (registration.assignedClasses.isEmpty()) {
                                            "सक्रिय • सभी विद्यालय कक्षाओं में उपस्थिति की अनुमति"
                                        } else {
                                            "सक्रिय • आवंटित कक्षाएं: ${registration.assignedClasses.joinToString(", ")}"
                                        }
                                    } else {
                                        "बंद • केवल देखने की अनुमति (सेव प्रतिबंधित)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (registration.canMarkAttendance) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = registration.canMarkAttendance,
                                enabled = !isBusy,
                                onCheckedChange = { enabled -> onToggleAttendancePermission(enabled) },
                                modifier = Modifier.testTag("attendance_perm_switch_${registration.resolvedUid}")
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onViewProfile,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PROFILE", style = MaterialTheme.typography.labelSmall)
                }

                when (status) {
                    AccountStatus.APPROVED -> {
                        Button(
                            onClick = onEditMapping,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("change_role_mapping_btn_${registration.resolvedUid}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("भूमिका / मैपिंग बदलें", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { onToggleActive(false) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("DEACTIVATE", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    AccountStatus.INACTIVE -> {
                        Button(
                            onClick = { onToggleActive(true) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ACTIVATE", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    AccountStatus.REJECTED -> {
                        Button(
                            onClick = onEditMapping,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("RECONSIDER & APPROVE", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    AccountStatus.PENDING_APPROVAL -> Unit
                }

                OutlinedButton(
                    onClick = onDelete,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("DELETE", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun EmptyApprovalTabCard(title: String, subtitle: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AdminPanelSettings,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
    }
}

@Composable
private fun ModuleMetricTile(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnifiedTeacherDirectoryCard(
    teacher: UnifiedTeacherRecord,
    isBusy: Boolean,
    onViewProfile: () -> Unit,
    onEdit: () -> Unit,
    onAssignClasses: () -> Unit,
    onToggleActive: (Boolean) -> Unit
) {
    val approvalBg = when {
        !teacher.isActive -> MaterialTheme.colorScheme.errorContainer
        teacher.approvalStatus == AccountStatus.APPROVED -> EmeraldPresentContainer
        teacher.approvalStatus == AccountStatus.PENDING_APPROVAL -> SaffronContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val approvalFg = when {
        !teacher.isActive -> MaterialTheme.colorScheme.onErrorContainer
        teacher.approvalStatus == AccountStatus.APPROVED -> EmeraldPresent
        teacher.approvalStatus == AccountStatus.PENDING_APPROVAL -> OnSaffronContainer
        else -> MaterialTheme.colorScheme.onErrorContainer
    }
    val approvalText = when {
        !teacher.isActive -> "निष्क्रिय (Disabled)"
        teacher.approvalStatus == AccountStatus.APPROVED -> "स्वीकृत (Approved)"
        teacher.approvalStatus == AccountStatus.PENDING_APPROVAL -> "लंबित (Pending)"
        else -> "अस्वीकृत (Rejected)"
    }
    val isActivated = teacher.activationStatus == TeacherActivationStatus.ACTIVATED

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("unified_teacher_card_${teacher.canonicalKey}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = teacher.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = listOfNotNull(
                            teacher.designation.takeIf { it.isNotBlank() },
                            teacher.displayTeacherId.takeIf { it.isNotBlank() }?.let { "ID: $it" }
                        ).joinToString(" • ").ifBlank { teacher.role.hindiLabel },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (teacher.normalizedEmail.isNotBlank()) {
                        Text(
                            text = teacher.normalizedEmail,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (teacher.mobileNumber.isNotBlank()) {
                        Text(
                            text = "मोबाइल: ${teacher.mobileNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(999.dp), color = approvalBg) {
                    Text(
                        text = approvalText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = approvalFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Separate Badges: Source + Login Activation Status
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = teacher.source.englishLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isActivated) EmeraldPresentContainer else SaffronContainer
                ) {
                    Text(
                        text = if (isActivated) "Login: Activated" else "Login: Pending Activation",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isActivated) EmeraldPresent else OnSaffronContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Assigned Classes & Subjects
            val classSummary = buildString {
                if (teacher.classTeacherSections.isNotEmpty()) {
                    append("कक्षा शिक्षक: ${teacher.classTeacherSections.joinToString(", ")}")
                }
                val otherClasses = teacher.assignedClasses.filter { it !in teacher.classTeacherSections }
                if (otherClasses.isNotEmpty()) {
                    if (isNotEmpty()) append(" • ")
                    append("कक्षाएं: ${otherClasses.joinToString(", ")}")
                }
            }.ifBlank { "अभी कक्षा आवंटित नहीं (No classes assigned)" }

            Text(
                text = classSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (teacher.assignedSubjects.isNotEmpty()) {
                Text(
                    text = "विषय: ${teacher.assignedSubjects.joinToString(", ")}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            // Actions: View Profile, Edit, Assign Classes, Disable/Enable
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onViewProfile,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Profile", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onEdit,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onAssignClasses,
                    enabled = !isBusy && teacher.isApprovedAndActive,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("assign_classes_btn_${teacher.canonicalKey}")
                ) {
                    Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Assign Classes", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onToggleActive(!teacher.isActive) },
                    enabled = !isBusy,
                    border = BorderStroke(
                        1.dp,
                        if (teacher.isActive) MaterialTheme.colorScheme.error else EmeraldPresent
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PowerSettingsNew,
                        contentDescription = null,
                        tint = if (teacher.isActive) MaterialTheme.colorScheme.error else EmeraldPresent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (teacher.isActive) "Disable" else "Enable",
                        color = if (teacher.isActive) MaterialTheme.colorScheme.error else EmeraldPresent,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun UnifiedTeacherProfileDialog(
    teacher: UnifiedTeacherRecord,
    onAssignClasses: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(teacher.fullName, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ईमेल (Email): ${teacher.normalizedEmail.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                Text("मोबाइल (Mobile): ${teacher.mobileNumber.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                Text("स्टाफ आईडी (Staff ID): ${teacher.displayTeacherId.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                Text("पद (Designation): ${teacher.designation.ifBlank { teacher.role.hindiLabel }}", style = MaterialTheme.typography.bodySmall)
                Text("स्रोत (Source): ${teacher.source.hindiLabel} (${teacher.source.englishLabel})", style = MaterialTheme.typography.bodySmall)
                Text("अनुमोदन (Approval): ${teacher.approvalStatus.name}", style = MaterialTheme.typography.bodySmall)
                Text("लॉगिन सक्रियण (Activation): ${teacher.activationStatus.hindiLabel}", style = MaterialTheme.typography.bodySmall)
                if (teacher.classTeacherSections.isNotEmpty()) {
                    Text("कक्षा शिक्षक: ${teacher.classTeacherSections.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
                if (teacher.assignedClasses.isNotEmpty()) {
                    Text("आवंटित कक्षाएं: ${teacher.assignedClasses.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                }
                if (teacher.assignedSubjects.isNotEmpty()) {
                    Text("आवंटित विषय: ${teacher.assignedSubjects.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            if (teacher.isApprovedAndActive) {
                Button(onClick = onAssignClasses) {
                    Text("Assign Classes")
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDismiss) { Text("बंद करें") }
            }
        }
    )
}
