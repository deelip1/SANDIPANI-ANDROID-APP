package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.PersonPin
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceDelegation
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.viewmodel.SchoolViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Principal / Admin console for:
 * 1) Assigning Class Teachers to specific Classes & Sections (enforces strict class-only teacher access).
 * 2) Granting temporary Substitute Attendance Access to another teacher when a Class Teacher is absent.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassTeacherAndDelegationScreen(
    classes: List<String>,
    sections: List<String>,
    staffDirectory: List<StaffProfile>,
    assignments: List<ClassTeacherAssignment>,
    delegations: List<AttendanceDelegation>,
    todayDateIso: String,
    isPrincipalOrAdmin: Boolean,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onAssignClassTeacher: (
        className: String,
        section: String,
        teacher: StaffProfile,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onRemoveAssignment: (ClassTeacherAssignment) -> Unit,
    onGrantDelegation: (
        className: String,
        section: String,
        dateIso: String,
        endDateIso: String,
        absentTeacherUserId: String,
        absentTeacherName: String,
        substitute: StaffProfile,
        reason: String,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onToggleDelegationActive: (AttendanceDelegation, Boolean) -> Unit,
    onDeleteDelegation: (AttendanceDelegation) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    val effectiveClasses = remember(classes) { classes.ifEmpty { SCHOOL_CLASSES } }
    val effectiveSections = remember(sections) { sections.ifEmpty { SCHOOL_SECTIONS } }
    val teacherCandidates = remember(staffDirectory) {
        staffDirectory.filter {
            val r = StaffRole.safeValueOf(it.role)
            r == StaffRole.TEACHER || r == StaffRole.PRINCIPAL || r == StaffRole.ADMIN || r == StaffRole.STAFF
        }.sortedBy { it.displayName.lowercase() }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "कक्षा शिक्षक एवं वैकल्पिक अनुमति",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Class Teacher Assignment & Substitute Attendance Access",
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
                        modifier = Modifier.testTag("class_teacher_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("कक्षा शिक्षक (${assignments.count { it.active }})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Default.PersonPin, contentDescription = null) },
                    modifier = Modifier.testTag("tab_class_teacher_assign")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        val activeCount = delegations.count { it.isActiveOnDate(todayDateIso) }
                        Text("वैकल्पिक अनुमति ($activeCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    icon = { Icon(Icons.Default.SwapHoriz, contentDescription = null) },
                    modifier = Modifier.testTag("tab_substitute_delegation")
                )
            }

            if (selectedTab == 0) {
                ClassTeacherAssignmentTab(
                    classes = effectiveClasses,
                    sections = effectiveSections,
                    teacherCandidates = teacherCandidates,
                    assignments = assignments,
                    isPrincipalOrAdmin = isPrincipalOrAdmin,
                    isBusy = isBusy,
                    onAssign = onAssignClassTeacher,
                    onRemove = onRemoveAssignment
                )
            } else {
                SubstituteDelegationTab(
                    classes = effectiveClasses,
                    sections = effectiveSections,
                    teacherCandidates = teacherCandidates,
                    assignments = assignments,
                    delegations = delegations,
                    todayDateIso = todayDateIso,
                    isPrincipalOrAdmin = isPrincipalOrAdmin,
                    isBusy = isBusy,
                    onGrant = onGrantDelegation,
                    onToggleActive = onToggleDelegationActive,
                    onDelete = onDeleteDelegation
                )
            }
        }
    }
}

@Composable
private fun ClassTeacherAssignmentTab(
    classes: List<String>,
    sections: List<String>,
    teacherCandidates: List<StaffProfile>,
    assignments: List<ClassTeacherAssignment>,
    isPrincipalOrAdmin: Boolean,
    isBusy: Boolean,
    onAssign: (String, String, StaffProfile, (Boolean) -> Unit) -> Unit,
    onRemove: (ClassTeacherAssignment) -> Unit
) {
    var selectedClass by remember(classes) { mutableStateOf(classes.firstOrNull() ?: "1") }
    var selectedSection by remember(sections) { mutableStateOf(sections.firstOrNull() ?: "A") }
    var selectedTeacherId by remember(teacherCandidates) {
        mutableStateOf(teacherCandidates.firstOrNull()?.resolvedUniqueId.orEmpty())
    }
    var teacherSearch by remember { mutableStateOf("") }
    var pendingReplaceConfirm by remember { mutableStateOf<Pair<ClassTeacherAssignment, StaffProfile>?>(null) }
    var keepExistingInfoBanner by remember { mutableStateOf<String?>(null) }

    val filteredTeachers = remember(teacherCandidates, teacherSearch) {
        val q = teacherSearch.trim().lowercase()
        if (q.isBlank()) teacherCandidates
        else teacherCandidates.filter {
            it.displayName.lowercase().contains(q) ||
                it.resolvedUniqueId.lowercase().contains(q) ||
                it.email.lowercase().contains(q)
        }
    }
    val selectedTeacher = teacherCandidates.firstOrNull {
        it.resolvedUniqueId.equals(selectedTeacherId, ignoreCase = true)
    } ?: filteredTeachers.firstOrNull()

    // Authoritative saved assignment for the currently selected Class & Section
    val currentAssignmentForSelection = remember(assignments, selectedClass, selectedSection) {
        assignments.firstOrNull {
            it.active &&
                it.className.equals(selectedClass, ignoreCase = true) &&
                it.section.equals(selectedSection, ignoreCase = true)
        }
    }
    val isSelectedTeacherAlreadyCt = remember(currentAssignmentForSelection, selectedTeacher) {
        val existing = currentAssignmentForSelection ?: return@remember false
        val teacher = selectedTeacher ?: return@remember false
        (existing.teacherAuthUid.isNotBlank() && existing.teacherAuthUid == teacher.userId) ||
            existing.teacherUserId.equals(teacher.resolvedUniqueId, ignoreCase = true) ||
            (existing.teacherEmail.isNotBlank() && existing.teacherEmail.equals(teacher.email, ignoreCase = true))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!isPrincipalOrAdmin) {
            item {
                PermissionLockedBanner("केवल प्राचार्य / एडमिन कक्षा शिक्षक आवंटित या बदल सकते हैं।")
            }
        } else {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "नया कक्षा शिक्षक आवंटन (Assign Class Teacher)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "आवंटन के बाद शिक्षक अपने लॉगिन में केवल अपनी आवंटित कक्षा के विद्यार्थियों की सूची व उपस्थिति देख व दर्ज कर सकेंगे।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text("1. कक्षा चुनें (Select Class)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(classes) { cls ->
                                FilterChip(
                                    selected = selectedClass == cls,
                                    onClick = { selectedClass = cls },
                                    label = { Text("कक्षा $cls") },
                                    modifier = Modifier.testTag("assign_class_chip_$cls")
                                )
                            }
                        }

                        Text("2. सेक्शन चुनें (Select Section)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(sections) { sec ->
                                FilterChip(
                                    selected = selectedSection == sec,
                                    onClick = { selectedSection = sec },
                                    label = { Text("सेक्शन $sec") },
                                    modifier = Modifier.testTag("assign_sec_chip_$sec")
                                )
                            }
                        }

                        Text("3. शिक्षक चुनें (Select Teacher by Unique ID / Name)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = teacherSearch,
                            onValueChange = { teacherSearch = it },
                            placeholder = { Text("शिक्षक नाम या यूनिक ID (जैसे TCH-1001) खोजें...") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (filteredTeachers.isEmpty()) {
                            Text(
                                text = "कोई पंजीकृत शिक्षक नहीं मिला — पहले 'यूज़र पंजीकरण (User Registration)' से शिक्षक जोड़ें।",
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonAbsent
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(filteredTeachers, key = { it.resolvedUniqueId + "_" + it.id }) { teacher ->
                                    val isChosen = selectedTeacher?.resolvedUniqueId == teacher.resolvedUniqueId
                                    FilterChip(
                                        selected = isChosen,
                                        onClick = { selectedTeacherId = teacher.resolvedUniqueId },
                                        label = {
                                            Text(
                                                "${teacher.displayName} (${teacher.resolvedUniqueId})",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag("assign_teacher_chip_${teacher.resolvedUniqueId}")
                                    )
                                }
                            }
                        }

                        if (keepExistingInfoBanner != null) {
                            Surface(
                                color = EmeraldPresentContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = keepExistingInfoBanner.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OnEmeraldPresentContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (isSelectedTeacherAlreadyCt && currentAssignmentForSelection != null) {
                            Surface(
                                color = EmeraldPresentContainer,
                                border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ct_currently_assigned_status_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = EmeraldPresent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Currently Assigned as Class Teacher — कक्षा $selectedClass-$selectedSection",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = OnEmeraldPresentContainer
                                        )
                                    }
                                    Text(
                                        text = "${currentAssignmentForSelection.teacherName} (${currentAssignmentForSelection.teacherUserId}) पहले से इस कक्षा-सेक्शन के सक्रिय कक्षा शिक्षक हैं।",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnEmeraldPresentContainer
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        keepExistingInfoBanner = "कक्षा $selectedClass-$selectedSection के वर्तमान कक्षा शिक्षक (${currentAssignmentForSelection.teacherName}) सुरक्षित रखे गए हैं।"
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("keep_class_teacher_assignment_button")
                                ) {
                                    Text("Keep Existing", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = {
                                        keepExistingInfoBanner = null
                                        onRemove(currentAssignmentForSelection)
                                    },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAbsent),
                                    border = BorderStroke(1.dp, CrimsonAbsent),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("remove_class_teacher_assignment_button")
                                ) {
                                    Text("Remove CT", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        } else {
                            if (currentAssignmentForSelection != null) {
                                Surface(
                                    color = AmberLeaveContainer.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "वर्तमान कक्षा शिक्षक (कक्षा $selectedClass-$selectedSection): ${currentAssignmentForSelection.teacherName} (${currentAssignmentForSelection.teacherUserId}) — बदलने हेतु पुष्टि आवश्यक होगी।",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AmberLeave,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    keepExistingInfoBanner = null
                                    val chosen = selectedTeacher ?: return@Button
                                    if (currentAssignmentForSelection != null) {
                                        pendingReplaceConfirm = currentAssignmentForSelection to chosen
                                    } else {
                                        onAssign(selectedClass, selectedSection, chosen) {}
                                    }
                                },
                                enabled = !isBusy && selectedTeacher != null,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("save_class_teacher_assignment_button")
                            ) {
                                Icon(Icons.Default.HowToReg, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (currentAssignmentForSelection != null) {
                                        "कक्षा $selectedClass-$selectedSection का कक्षा शिक्षक बदलें (Change CT)"
                                    } else {
                                        "कक्षा $selectedClass-$selectedSection हेतु कक्षा शिक्षक सेव करें"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "सक्रिय कक्षा शिक्षक सूची (${assignments.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (assignments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.PersonPin,
                    title = "अभी कोई कक्षा शिक्षक आवंटित नहीं है",
                    description = "ऊपर दिए गए फॉर्म से प्रत्येक कक्षा-सेक्शन के लिए कक्षा शिक्षक नियुक्त करें।"
                )
            }
        } else {
            items(assignments, key = { it.id }) { assignment ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("assignment_card_${assignment.classSectionKey}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Surface(
                                color = EmeraldPresentContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "कक्षा ${assignment.className} - सेक्शन ${assignment.section}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = OnEmeraldPresentContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "${assignment.teacherName} (${assignment.teacherUserId})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (assignment.teacherEmail.isNotBlank() || assignment.teacherMobile.isNotBlank()) {
                                Text(
                                    text = listOf(assignment.teacherEmail, assignment.teacherMobile)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (isPrincipalOrAdmin) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        keepExistingInfoBanner = null
                                        selectedClass = assignment.className
                                        selectedSection = assignment.section
                                        val matched = teacherCandidates.firstOrNull { cand ->
                                            (assignment.teacherAuthUid.isNotBlank() && cand.userId == assignment.teacherAuthUid) ||
                                                cand.resolvedUniqueId.equals(assignment.teacherUserId, ignoreCase = true) ||
                                                (assignment.teacherEmail.isNotBlank() && cand.email.equals(assignment.teacherEmail, ignoreCase = true))
                                        }
                                        if (matched != null) {
                                            selectedTeacherId = matched.resolvedUniqueId
                                        }
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("edit_assignment_${assignment.classSectionKey}")
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "आवंटन संपादित करें",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { onRemove(assignment) },
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("delete_assignment_${assignment.classSectionKey}")
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "आवंटन हटाएं",
                                        tint = CrimsonAbsent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingReplaceConfirm?.let { (existing, replacement) ->
        AlertDialog(
            onDismissRequest = { pendingReplaceConfirm = null },
            icon = { Icon(Icons.Default.WarningAmber, contentDescription = null, tint = AmberLeave) },
            title = { Text("कक्षा शिक्षक बदलने की पुष्टि (Replace Class Teacher?)") },
            text = {
                Text(
                    text = "कक्षा ${existing.className}-${existing.section} के वर्तमान कक्षा शिक्षक ${existing.teacherName} (${existing.teacherUserId}) हैं। क्या आप उन्हें बदलकर ${replacement.displayName} (${replacement.resolvedUniqueId}) को कक्षा शिक्षक बनाना चाहते हैं? पुराने शिक्षक के अन्य विषय आवंटन सुरक्षित रहेंगे।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingReplaceConfirm = null
                        onAssign(existing.className, existing.section, replacement) {}
                    },
                    modifier = Modifier.testTag("confirm_ct_replace_button")
                ) {
                    Text("हाँ, बदलें (Replace)")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingReplaceConfirm = null }) {
                    Text("रद्द करें")
                }
            }
        )
    }
}

@Composable
private fun SubstituteDelegationTab(
    classes: List<String>,
    sections: List<String>,
    teacherCandidates: List<StaffProfile>,
    assignments: List<ClassTeacherAssignment>,
    delegations: List<AttendanceDelegation>,
    todayDateIso: String,
    isPrincipalOrAdmin: Boolean,
    isBusy: Boolean,
    onGrant: (
        className: String,
        section: String,
        dateIso: String,
        endDateIso: String,
        absentTeacherUserId: String,
        absentTeacherName: String,
        substitute: StaffProfile,
        reason: String,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onToggleActive: (AttendanceDelegation, Boolean) -> Unit,
    onDelete: (AttendanceDelegation) -> Unit
) {
    var selectedClass by remember(classes) { mutableStateOf(classes.firstOrNull() ?: "1") }
    var selectedSection by remember(sections) { mutableStateOf(sections.firstOrNull() ?: "A") }
    var startDateIso by remember(todayDateIso) { mutableStateOf(todayDateIso.ifBlank { SchoolViewModel.todayIso() }) }
    var endDateIso by remember(todayDateIso) { mutableStateOf(todayDateIso.ifBlank { SchoolViewModel.todayIso() }) }
    var reason by remember { mutableStateOf("कक्षा शिक्षक अवकाश / अनुपस्थित") }
    var selectedSubTeacherId by remember(teacherCandidates) {
        mutableStateOf(teacherCandidates.firstOrNull()?.resolvedUniqueId.orEmpty())
    }

    val currentClassTeacher = remember(assignments, selectedClass, selectedSection) {
        assignments.firstOrNull {
            it.active &&
                it.className.equals(selectedClass, ignoreCase = true) &&
                it.section.equals(selectedSection, ignoreCase = true)
        }
    }

    val substituteCandidates = remember(teacherCandidates, currentClassTeacher) {
        val absentId = currentClassTeacher?.teacherUserId.orEmpty()
        val others = teacherCandidates.filter { !it.resolvedUniqueId.equals(absentId, ignoreCase = true) }
        others.ifEmpty { teacherCandidates }
    }

    val selectedSubstitute = substituteCandidates.firstOrNull {
        it.resolvedUniqueId.equals(selectedSubTeacherId, ignoreCase = true)
    } ?: substituteCandidates.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!isPrincipalOrAdmin) {
            item {
                PermissionLockedBanner("केवल प्राचार्य / एडमिन अनुपस्थित कक्षा शिक्षक के स्थान पर वैकल्पिक अनुमति दे सकते हैं।")
            }
        } else {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "अनुपस्थित शिक्षक हेतु वैकल्पिक अनुमति (Substitute Attendance Access)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "यदि किसी कक्षा के मुख्य कक्षा शिक्षक अनुपस्थित हैं, तो प्राचार्य किसी अन्य शिक्षक को निर्धारित दिनांक के लिए उस कक्षा की उपस्थिति दर्ज करने की अस्थायी अनुमति दे सकते हैं।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text("1. कक्षा व सेक्शन चुनें", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(classes) { cls ->
                                FilterChip(
                                    selected = selectedClass == cls,
                                    onClick = { selectedClass = cls },
                                    label = { Text("कक्षा $cls") }
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(sections) { sec ->
                                FilterChip(
                                    selected = selectedSection == sec,
                                    onClick = { selectedSection = sec },
                                    label = { Text("सेक्शन $sec") }
                                )
                            }
                        }

                        if (currentClassTeacher != null) {
                            Surface(
                                color = AmberLeaveContainer.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "नियमित कक्षा शिक्षक: ${currentClassTeacher.teacherName} (${currentClassTeacher.teacherUserId})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AmberLeave,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Text("2. वैकल्पिक शिक्षक चुनें (Substitute Teacher)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        if (substituteCandidates.isEmpty()) {
                            Text(
                                text = "कोई शिक्षक उपलब्ध नहीं है।",
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonAbsent
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(substituteCandidates, key = { it.resolvedUniqueId + "_" + it.id }) { teacher ->
                                    FilterChip(
                                        selected = selectedSubstitute?.resolvedUniqueId == teacher.resolvedUniqueId,
                                        onClick = { selectedSubTeacherId = teacher.resolvedUniqueId },
                                        label = { Text("${teacher.displayName} (${teacher.resolvedUniqueId})") },
                                        modifier = Modifier.testTag("sub_teacher_chip_${teacher.resolvedUniqueId}")
                                    )
                                }
                            }
                        }

                        Text("3. अवधि चुनें (Duration)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = startDateIso == todayDateIso && endDateIso == todayDateIso,
                                    onClick = {
                                        startDateIso = todayDateIso
                                        endDateIso = todayDateIso
                                    },
                                    label = { Text("केवल आज") }
                                )
                            }
                            item {
                                val tomorrow = addDaysIso(todayDateIso, 1)
                                FilterChip(
                                    selected = startDateIso == todayDateIso && endDateIso == tomorrow,
                                    onClick = {
                                        startDateIso = todayDateIso
                                        endDateIso = tomorrow
                                    },
                                    label = { Text("आज + कल (2 दिन)") }
                                )
                            }
                            item {
                                val threeDays = addDaysIso(todayDateIso, 2)
                                FilterChip(
                                    selected = startDateIso == todayDateIso && endDateIso == threeDays,
                                    onClick = {
                                        startDateIso = todayDateIso
                                        endDateIso = threeDays
                                    },
                                    label = { Text("3 दिन") }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = startDateIso,
                                onValueChange = { startDateIso = it },
                                label = { Text("प्रारंभ दिनांक") },
                                placeholder = { Text("YYYY-MM-DD") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = endDateIso,
                                onValueChange = { endDateIso = it },
                                label = { Text("अंतिम दिनांक") },
                                placeholder = { Text("YYYY-MM-DD") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it },
                            label = { Text("कारण / नोट (Reason)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                val sub = selectedSubstitute ?: return@Button
                                onGrant(
                                    selectedClass,
                                    selectedSection,
                                    startDateIso,
                                    endDateIso,
                                    currentClassTeacher?.teacherUserId.orEmpty(),
                                    currentClassTeacher?.teacherName.orEmpty(),
                                    sub,
                                    reason
                                ) {}
                            },
                            enabled = !isBusy && selectedSubstitute != null,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("grant_substitute_access_button")
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("वैकल्पिक उपस्थिति अनुमति दें", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "वैकल्पिक अनुमतियों की सूची (${delegations.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (delegations.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.SwapHoriz,
                    title = "कोई वैकल्पिक अनुमति दर्ज नहीं",
                    description = "जब कोई कक्षा शिक्षक अवकाश पर हों, तब यहाँ से दूसरे शिक्षक को अस्थायी अनुमति दें।"
                )
            }
        } else {
            items(delegations, key = { it.id }) { del ->
                val activeToday = del.isActiveOnDate(todayDateIso)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delegation_card_${del.id}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (activeToday) EmeraldPresent else MaterialTheme.colorScheme.outlineVariant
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
                            Surface(
                                color = if (activeToday) EmeraldPresentContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (activeToday) "सक्रिय • कक्षा ${del.classSectionKey}"
                                    else if (!del.active) "निरस्त (Revoked) • कक्षा ${del.classSectionKey}"
                                    else "निर्धारित / समाप्त • कक्षा ${del.classSectionKey}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeToday) OnEmeraldPresentContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = if (del.dateIso == del.endDateIso || del.endDateIso.isBlank()) del.dateIso
                                else "${del.dateIso} → ${del.endDateIso}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = "वैकल्पिक शिक्षक: ${del.substituteTeacherName} (${del.substituteTeacherUserId})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (del.absentTeacherName.isNotBlank()) {
                            Text(
                                text = "अनुपस्थित कक्षा शिक्षक: ${del.absentTeacherName} (${del.absentTeacherUserId})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (del.reason.isNotBlank()) {
                            Text(
                                text = "कारण: ${del.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (isPrincipalOrAdmin) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onToggleActive(del, !del.active) },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (del.active) Icons.Default.Block else Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (del.active) "अनुमति बंद करें" else "पुनः सक्रिय करें")
                                }
                                IconButton(
                                    onClick = { onDelete(del) },
                                    enabled = !isBusy
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "हटाएं", tint = CrimsonAbsent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun addDaysIso(baseIso: String, deltaDays: Int): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = Calendar.getInstance()
    runCatching { sdf.parse(baseIso) }.getOrNull()?.let { cal.time = it }
    cal.add(Calendar.DAY_OF_MONTH, deltaDays)
    return sdf.format(cal.time)
}
