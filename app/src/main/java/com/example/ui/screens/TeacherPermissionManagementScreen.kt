package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassPermissionFlags
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.TeacherPermissionGrant
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.util.CentralizedPermissionService

/**
 * Principal / Admin Granular Teacher Permission Panel.
 * Allows granting independent teacher-level and class-section-specific permissions
 * (e.g., granting a Subject Teacher attendance marking or mobile-number edit ONLY for Class 8-A).
 * Every save writes to `teacher_permission_grants` + immutable `audit_logs`.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TeacherPermissionManagementScreen(
    ownerId: String,
    teachers: List<StaffProfile>,
    existingGrants: List<TeacherPermissionGrant>,
    availableClasses: List<String>,
    availableSections: List<String>,
    isBusy: Boolean,
    statusBanner: String?,
    onSaveGrant: (TeacherPermissionGrant) -> Unit,
    onBack: () -> Unit,
    classTeacherAssignments: List<ClassTeacherAssignment> = emptyList(),
    settings: SchoolSettings = SchoolSettings()
) {
    BackHandler(onBack = onBack)

    val classes = availableClasses.ifEmpty { SCHOOL_CLASSES }
    val sections = availableSections.ifEmpty { SCHOOL_SECTIONS }
    val grantByUid = remember(existingGrants) { existingGrants.associateBy { it.teacherUid } }
    val attendanceMatrix = remember(settings) {
        CentralizedPermissionService.buildAttendancePermissionMatrix(settings)
    }

    val teacherCandidates = remember(teachers) {
        teachers.filter {
            val r = StaffRole.safeValueOf(it.role)
            r == StaffRole.TEACHER || r == StaffRole.COMPUTER_OPERATOR || r == StaffRole.REPORT_VIEWER
        }
    }

    var selectedTeacherUid by remember(teacherCandidates) {
        mutableStateOf(teacherCandidates.firstOrNull()?.userId.orEmpty())
    }
    val selectedTeacher = teacherCandidates.firstOrNull { it.userId == selectedTeacherUid }

    val activeCtForSelectedTeacher = remember(selectedTeacher, classTeacherAssignments) {
        val t = selectedTeacher ?: return@remember emptyList()
        classTeacherAssignments.filter { ct ->
            ct.active && (
                (ct.teacherAuthUid.isNotBlank() && ct.teacherAuthUid == t.userId) ||
                    ct.teacherUserId.equals(t.resolvedUniqueId, ignoreCase = true) ||
                    (ct.teacherEmail.isNotBlank() && ct.teacherEmail.equals(t.email, ignoreCase = true))
                )
        }
    }

    var draftGrant by remember(selectedTeacherUid, grantByUid[selectedTeacherUid], activeCtForSelectedTeacher) {
        val existing = grantByUid[selectedTeacherUid]
        val primaryLiveCt = activeCtForSelectedTeacher.firstOrNull()
        val liveExtraCt = activeCtForSelectedTeacher.drop(1).map { "${it.className}-${it.section}" }
        val base = if (existing != null) {
            if (primaryLiveCt != null && !existing.isClassTeacher) {
                existing.copy(
                    isClassTeacher = true,
                    classTeacherClass = existing.classTeacherClass.ifBlank { primaryLiveCt.className },
                    classTeacherSection = existing.classTeacherSection.ifBlank { primaryLiveCt.section },
                    additionalClassTeacherSections = (existing.additionalClassTeacherSections + liveExtraCt).distinct()
                )
            } else {
                existing
            }
        } else {
            TeacherPermissionGrant(
                ownerId = ownerId,
                teacherUid = selectedTeacher?.userId.orEmpty(),
                teacherUserId = selectedTeacher?.resolvedUniqueId.orEmpty(),
                teacherName = selectedTeacher?.displayName.orEmpty(),
                teacherEmail = selectedTeacher?.email.orEmpty(),
                isClassTeacher = primaryLiveCt != null || !selectedTeacher?.assignedClass.isNullOrBlank(),
                classTeacherClass = primaryLiveCt?.className ?: selectedTeacher?.assignedClass.orEmpty(),
                classTeacherSection = primaryLiveCt?.section ?: selectedTeacher?.assignedSection.orEmpty(),
                additionalClassTeacherSections = liveExtraCt
            )
        }
        mutableStateOf(base)
    }

    var targetClass by remember(activeCtForSelectedTeacher) {
        mutableStateOf(activeCtForSelectedTeacher.firstOrNull()?.className ?: classes.firstOrNull() ?: "8")
    }
    var targetSection by remember(activeCtForSelectedTeacher) {
        mutableStateOf(activeCtForSelectedTeacher.firstOrNull()?.section ?: sections.firstOrNull() ?: "A")
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("शिक्षक विशेष अनुमतियाँ (Teacher Permissions)", fontWeight = FontWeight.Bold)
                        Text(
                            "Class-Specific RBAC Overrides • Audit Logged",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("perm_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएँ")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!statusBanner.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(statusBanner, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Live Configurable Attendance Permission Matrix Summary
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.testTag("attendance_permission_matrix_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "उपस्थिति अनुमति मैट्रिक्स (Attendance Permission Matrix)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        attendanceMatrix.forEach { row ->
                            val markLabel = when {
                                row.tier == com.example.util.AttendancePermissionTier.SUPER_ADMIN -> "All"
                                row.tier == com.example.util.AttendancePermissionTier.PRINCIPAL -> "Authorized"
                                row.tier == com.example.util.AttendancePermissionTier.CLASS_TEACHER ->
                                    if (row.canMarkAttendance) "Permitted" else "By Grant"
                                row.tier == com.example.util.AttendancePermissionTier.SUBJECT_TEACHER -> "If Granted"
                                else -> "No"
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = row.tier.labelEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1.2f)
                                )
                                Text(
                                    text = "View: ${row.viewScope}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1.3f)
                                )
                                Text(
                                    text = "Mark/Edit: $markLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (markLabel == "No") MaterialTheme.colorScheme.error else EmeraldPresent
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "1. शिक्षक चुनें (Select Approved Teacher)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (teacherCandidates.isEmpty()) {
                            Text(
                                "कोई स्वीकृत शिक्षक नहीं मिला। कृपया पहले Teacher Approval मॉड्यूल से शिक्षक स्वीकृत करें।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                teacherCandidates.forEach { t ->
                                    FilterChip(
                                        selected = t.userId == selectedTeacherUid,
                                        onClick = { selectedTeacherUid = t.userId },
                                        label = { Text("${t.displayName} (${t.resolvedUniqueId})") },
                                        modifier = Modifier.testTag("perm_teacher_${t.userId}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectedTeacher != null) {
                item {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "2. कक्षा शिक्षक पहचान (Class Teacher Assignment)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (activeCtForSelectedTeacher.isNotEmpty()) {
                                Surface(
                                    color = EmeraldPresentContainer,
                                    border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("perm_currently_assigned_ct_banner")
                                ) {
                                    Text(
                                        text = "Currently Assigned as Class Teacher: " +
                                            activeCtForSelectedTeacher.joinToString(", ") { "Class ${it.className}-${it.section}" },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldPresent,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            PermissionToggleRow(
                                title = "कक्षा शिक्षक हैं (Is Class Teacher)",
                                subtitle = "यदि बंद है, तो शिक्षक Subject Teacher (डिफ़ॉल्ट View-Only) रहेंगे।",
                                checked = draftGrant.isClassTeacher,
                                onCheckedChange = { draftGrant = draftGrant.copy(isClassTeacher = it) }
                            )
                            if (draftGrant.isClassTeacher) {
                                Text("कक्षा चुनें:", style = MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    classes.forEach { cls ->
                                        FilterChip(
                                            selected = draftGrant.classTeacherClass == cls,
                                            onClick = { draftGrant = draftGrant.copy(classTeacherClass = cls) },
                                            label = { Text(cls) }
                                        )
                                    }
                                }
                                Text("सेक्शन चुनें:", style = MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    sections.forEach { sec ->
                                        FilterChip(
                                            selected = draftGrant.classTeacherSection == sec,
                                            onClick = { draftGrant = draftGrant.copy(classTeacherSection = sec) },
                                            label = { Text(sec) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Class-Specific Permission Override Card
                item {
                    val scopeKey = TeacherPermissionGrant.normalizeClassSectionKey(targetClass, targetSection)
                    val currentFlags = draftGrant.classSpecificGrants[scopeKey] ?: ClassPermissionFlags.VIEW_ONLY_DEFAULT

                    fun updateScopeFlags(updated: ClassPermissionFlags) {
                        val nextMap = draftGrant.classSpecificGrants.toMutableMap()
                        nextMap[scopeKey] = updated
                        draftGrant = draftGrant.copy(classSpecificGrants = nextMap)
                    }

                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "3. कक्षा-विशेष अनुमतियाँ (Class-Specific Overrides)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                "उदाहरण: किसी Subject Teacher को केवल Class $targetClass-$targetSection के लिए उपस्थिति दर्ज करने या मोबाइल नंबर अपडेट करने की अनुमति दें।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                classes.forEach { cls ->
                                    FilterChip(
                                        selected = targetClass == cls,
                                        onClick = { targetClass = cls },
                                        label = { Text("Class $cls") }
                                    )
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                sections.forEach { sec ->
                                    FilterChip(
                                        selected = targetSection == sec,
                                        onClick = { targetSection = sec },
                                        label = { Text("Sec $sec") }
                                    )
                                }
                            }

                            HorizontalDivider()
                            Text(
                                "Selected Scope: Class $targetClass - Section $targetSection",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            PermissionToggleRow("View Students (विद्यार्थी देखें)", "", currentFlags.canViewStudents) {
                                updateScopeFlags(currentFlags.copy(canViewStudents = it))
                            }
                            PermissionToggleRow("View Attendance (उपस्थिति देखें)", "", currentFlags.canViewAttendance) {
                                updateScopeFlags(currentFlags.copy(canViewAttendance = it))
                            }
                            PermissionToggleRow("Mark Attendance (उपस्थिति दर्ज करें)", "केवल इस कक्षा-सेक्शन हेतु", currentFlags.canMarkAttendance) {
                                updateScopeFlags(currentFlags.copy(canMarkAttendance = it))
                            }
                            PermissionToggleRow("Edit Attendance Before Locking (लॉक से पूर्व संपादन)", "", currentFlags.canEditAttendanceBeforeLock) {
                                updateScopeFlags(currentFlags.copy(canEditAttendanceBeforeLock = it))
                            }
                            PermissionToggleRow("Edit Student Profile (विद्यार्थी प्रोफ़ाइल संपादन)", "", currentFlags.canEditStudentProfile) {
                                updateScopeFlags(currentFlags.copy(canEditStudentProfile = it))
                            }
                            PermissionToggleRow("Update Student Mobile Number (मोबाइल अपडेट)", "", currentFlags.canUpdateStudentMobile) {
                                updateScopeFlags(currentFlags.copy(canUpdateStudentMobile = it))
                            }
                            PermissionToggleRow("Update Student Address (पता अपडेट)", "", currentFlags.canUpdateStudentAddress) {
                                updateScopeFlags(currentFlags.copy(canUpdateStudentAddress = it))
                            }
                            PermissionToggleRow("Update Student Information (जानकारी अपडेट)", "", currentFlags.canUpdateStudentInfo) {
                                updateScopeFlags(currentFlags.copy(canUpdateStudentInfo = it))
                            }
                            PermissionToggleRow("View Student Reports (रिपोर्ट देखें)", "", currentFlags.canViewReports) {
                                updateScopeFlags(currentFlags.copy(canViewReports = it))
                            }
                            PermissionToggleRow("Export Reports (PDF/Excel निर्यात)", "", currentFlags.canExportReports) {
                                updateScopeFlags(currentFlags.copy(canExportReports = it))
                            }
                            PermissionToggleRow("Manage Assigned Classes", "", currentFlags.canManageAssignedClasses) {
                                updateScopeFlags(currentFlags.copy(canManageAssignedClasses = it))
                            }
                        }
                    }
                }

                // Active Overrides Summary
                if (draftGrant.classSpecificGrants.isNotEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "सक्रिय कक्षा-विशेष अनुमति सारांश (Active Overrides)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                draftGrant.classSpecificGrants.forEach { (key, flags) ->
                                    val enabled = buildList {
                                        if (flags.canMarkAttendance) add("Mark Attendance")
                                        if (flags.canEditStudentProfile) add("Edit Profile")
                                        if (flags.canUpdateStudentMobile) add("Update Mobile")
                                        if (flags.canUpdateStudentAddress) add("Update Address")
                                        if (flags.canExportReports) add("Export Reports")
                                    }.ifEmpty { listOf("View-Only") }
                                    Text(
                                        "• ${key.replace('_', '-')}: ${enabled.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            onSaveGrant(
                                draftGrant.copy(
                                    ownerId = ownerId,
                                    teacherUid = selectedTeacher.userId,
                                    teacherUserId = selectedTeacher.resolvedUniqueId,
                                    teacherName = selectedTeacher.displayName,
                                    teacherEmail = selectedTeacher.email
                                )
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_teacher_permissions_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("अनुमतियाँ सेव करें (Save & Audit Log)", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun PermissionToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
