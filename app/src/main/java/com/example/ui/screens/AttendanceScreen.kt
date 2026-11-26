package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.EffectivePermissions
import com.example.data.model.Student
import com.example.data.model.TransportAttendanceRecord
import com.example.data.repository.BusAttendanceCrossCheckHelper
import com.example.data.repository.ClassBusCrossCheckSummary
import com.example.ui.components.AttendanceClassSelectorPanel
import com.example.ui.components.AttendanceClassSummaryCard
import com.example.ui.components.BusCrossCheckBannerCard
import com.example.ui.components.DateSelectorBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.components.StudentAttendanceRow
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.viewmodel.SchoolViewModel
import com.example.util.AttendanceFilterMode
import com.example.util.AttendanceMarkingHelper

/**
 * Daily attendance marking screen for teachers and the principal.
 * Supports class & section selection with live Firestore marked-status indicators,
 * automatic teacher assigned-class targeting, Present/Absent switches (plus Leave),
 * bus attendance cross-check, search/status filtering, adaptive desktop 2-pane console,
 * and sticky one-tap Cloud Firestore persistence.
 */
@Composable
fun AttendanceScreen(
    dateIso: String,
    initialClass: String?,
    initialSection: String?,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    permissions: EffectivePermissions,
    isBusy: Boolean,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onTodayClick: () -> Unit,
    onSaveAttendance: (className: String, section: String, entries: Map<String, AttendanceStatus>) -> Unit,
    onExportPdf: () -> Unit,
    onOpenSingleAttendanceForm: () -> Unit = {},
    classWhatsAppGroups: Map<String, String> = emptyMap(),
    onOpenClassWhatsAppGroup: (className: String, section: String, summaryMessage: String) -> Unit = { _, _, _ -> },
    transportRecords: List<TransportAttendanceRecord> = emptyList(),
    defaultAssignedClass: String? = null,
    defaultAssignedSection: String? = null,
    onAddStudentClick: (() -> Unit)? = null,
    onOpenPrintableAttendanceExport: ((className: String, section: String) -> Unit)? = null,
    onOpenStudentProfile: ((Student) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val availableClasses = remember(students) {
        AttendanceMarkingHelper.availableClasses(students)
    }

    var userPickedClassManually by remember { mutableStateOf(false) }

    var selectedClass by remember(initialClass, defaultAssignedClass, availableClasses) {
        val preferred = initialClass?.takeIf { it.isNotBlank() }
            ?: defaultAssignedClass?.takeIf { def ->
                def.isNotBlank() && availableClasses.any { it.equals(def, ignoreCase = true) }
            }
            ?: availableClasses.firstOrNull()
            ?: "1"
        mutableStateOf(preferred)
    }

    var selectedSection by remember(initialSection, defaultAssignedSection) {
        val preferredSec = initialSection?.takeIf { it.isNotBlank() }
            ?: defaultAssignedSection?.takeIf { it.isNotBlank() }
            ?: AttendanceMarkingHelper.resolveBestSectionForClass(selectedClass, "A", students)
        mutableStateOf(preferredSec)
    }

    var quickSearch by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(AttendanceFilterMode.ALL) }

    LaunchedEffect(initialClass, initialSection) {
        if (!initialClass.isNullOrBlank()) {
            selectedClass = initialClass
            userPickedClassManually = true
        }
        if (!initialSection.isNullOrBlank()) {
            selectedSection = initialSection
        }
    }

    LaunchedEffect(defaultAssignedClass, defaultAssignedSection, students) {
        if (!userPickedClassManually && initialClass.isNullOrBlank()) {
            val targetClass = defaultAssignedClass?.takeIf { def ->
                def.isNotBlank() && availableClasses.any { it.equals(def, ignoreCase = true) }
            }
            if (targetClass != null) {
                selectedClass = targetClass
                val targetSec = defaultAssignedSection?.takeIf { it.isNotBlank() } ?: selectedSection
                selectedSection = AttendanceMarkingHelper.resolveBestSectionForClass(targetClass, targetSec, students)
            } else {
                selectedSection = AttendanceMarkingHelper.resolveBestSectionForClass(selectedClass, selectedSection, students)
            }
        }
    }

    val recordsForDate = remember(attendanceRecords, dateIso) {
        attendanceRecords.filter { it.dateIso == dateIso }
    }

    val classChips = remember(students, recordsForDate) {
        AttendanceMarkingHelper.buildClassChipInfos(students, recordsForDate)
    }

    val sectionChips = remember(selectedClass, students, recordsForDate) {
        AttendanceMarkingHelper.buildSectionChipInfos(selectedClass, students, recordsForDate)
    }

    val dailyProgress = remember(students, recordsForDate) {
        AttendanceMarkingHelper.computeDailyProgress(students, recordsForDate)
    }

    val classStudents = remember(students, selectedClass, selectedSection) {
        students.filter {
            it.className.equals(selectedClass, ignoreCase = true) &&
                it.section.equals(selectedSection, ignoreCase = true)
        }
    }

    val existingRecord = remember(recordsForDate, selectedClass, selectedSection) {
        recordsForDate.firstOrNull {
            it.className.equals(selectedClass, ignoreCase = true) &&
                it.section.equals(selectedSection, ignoreCase = true)
        }
    }

    val statusMap = remember { mutableStateMapOf<String, AttendanceStatus>() }

    val initialBusBadges = remember(dateIso, classStudents, transportRecords) {
        BusAttendanceCrossCheckHelper.buildClassCrossCheck(
            dateIso = dateIso,
            classStudents = classStudents,
            transportRecords = transportRecords,
            currentClassStatuses = emptyMap()
        ).studentBadges
    }

    LaunchedEffect(dateIso, selectedClass, selectedSection, classStudents, existingRecord, initialBusBadges) {
        statusMap.clear()
        classStudents.forEach { student ->
            val saved = existingRecord?.entries?.get(student.id)
            statusMap[student.id] = when {
                saved != null -> AttendanceStatus.safeValueOf(saved)
                initialBusBadges[student.id] != null -> initialBusBadges[student.id]!!.suggestedClassStatus
                else -> AttendanceStatus.PRESENT
            }
        }
    }

    val busCrossCheck by remember(dateIso, classStudents, transportRecords) {
        derivedStateOf {
            BusAttendanceCrossCheckHelper.buildClassCrossCheck(
                dateIso = dateIso,
                classStudents = classStudents,
                transportRecords = transportRecords,
                currentClassStatuses = statusMap.toMap()
            )
        }
    }

    val presentCount by remember { derivedStateOf { statusMap.values.count { it == AttendanceStatus.PRESENT } } }
    val absentCount by remember { derivedStateOf { statusMap.values.count { it == AttendanceStatus.ABSENT } } }
    val leaveCount by remember { derivedStateOf { statusMap.values.count { it == AttendanceStatus.LEAVE } } }
    val totalCount = classStudents.size

    val hasUnsavedChanges by remember(existingRecord, classStudents) {
        derivedStateOf {
            if (classStudents.isEmpty()) false
            else if (existingRecord == null) true
            else classStudents.any { stu ->
                val saved = existingRecord.entries[stu.id]?.let { AttendanceStatus.safeValueOf(it) }
                val current = statusMap[stu.id] ?: AttendanceStatus.PRESENT
                saved != current
            }
        }
    }

    val visibleStudents by remember(classStudents, quickSearch, statusFilter) {
        derivedStateOf {
            AttendanceMarkingHelper.filterStudents(
                classStudents = classStudents,
                statusMap = statusMap.toMap(),
                query = quickSearch,
                filterMode = statusFilter
            )
        }
    }

    val canMark = permissions.canMarkAttendance || permissions.actingAsPrincipal
    val isToday = dateIso == SchoolViewModel.todayIso()
    val classKey = "$selectedClass-$selectedSection"
    val hasGroupLink = !classWhatsAppGroups[classKey].isNullOrBlank()
    val showQuickActions = canMark || permissions.canSendWhatsApp || hasGroupLink

    val attendanceSummaryText = remember(dateIso, selectedClass, selectedSection, totalCount, presentCount, absentCount, leaveCount) {
        "📋 दैनिक उपस्थिति रिपोर्ट ($dateIso)\n" +
            "कक्षा $selectedClass-$selectedSection\n" +
            "कुल विद्यार्थी: $totalCount\n" +
            "✅ उपस्थित: $presentCount | ❌ अनुपस्थित: $absentCount | 🟡 अवकाश: $leaveCount\n" +
            "— सरदार वल्लभभाई पटेल सांदीपनि विद्यालय शाजापुर"
    }

    val onSelectClassAction: (String) -> Unit = { cls ->
        userPickedClassManually = true
        selectedClass = cls
        selectedSection = AttendanceMarkingHelper.resolveBestSectionForClass(cls, selectedSection, students)
        quickSearch = ""
        statusFilter = AttendanceFilterMode.ALL
    }

    val onSelectSectionAction: (String) -> Unit = { sec ->
        userPickedClassManually = true
        selectedSection = sec
        quickSearch = ""
        statusFilter = AttendanceFilterMode.ALL
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideLayout = maxWidth >= 840.dp

        if (isWideLayout) {
            // Adaptive Desktop / Tablet 2-Pane Attendance Marking Console
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(380.dp)
                        .fillMaxHeight()
                ) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            DateSelectorBar(
                                dateIso = dateIso,
                                isToday = isToday,
                                onPrevDay = onPrevDay,
                                onNextDay = onNextDay,
                                onTodayClick = onTodayClick
                            )
                        }

                        if (!canMark) {
                            item {
                                PermissionLockedBanner("प्रिंसिपल द्वारा शिक्षकों के लिए उपस्थिति दर्ज करने का विकल्प बंद किया गया है।")
                            }
                        }

                        item {
                            AttendanceClassSelectorPanel(
                                dateIso = dateIso,
                                isToday = isToday,
                                progress = dailyProgress,
                                classChips = classChips,
                                sectionChips = sectionChips,
                                selectedClass = selectedClass,
                                selectedSection = selectedSection,
                                onSelectClass = onSelectClassAction,
                                onSelectSection = onSelectSectionAction
                            )
                        }

                        item {
                            AttendanceClassSummaryCard(
                                className = selectedClass,
                                section = selectedSection,
                                existingRecord = existingRecord,
                                actingAsPrincipal = permissions.actingAsPrincipal,
                                canExportReports = permissions.canExportReports,
                                canMark = canMark,
                                totalCount = totalCount,
                                presentCount = presentCount,
                                absentCount = absentCount,
                                leaveCount = leaveCount,
                                onMarkAllPresent = {
                                    classStudents.forEach { statusMap[it.id] = AttendanceStatus.PRESENT }
                                },
                                onMarkAllAbsent = {
                                    classStudents.forEach { statusMap[it.id] = AttendanceStatus.ABSENT }
                                },
                                onExportPdf = {
                                    onOpenPrintableAttendanceExport?.invoke(selectedClass, selectedSection)
                                        ?: onExportPdf()
                                }
                            )
                        }

                        if (busCrossCheck.hasBusAttendance) {
                            item {
                                BusCrossCheckBannerCard(
                                    summary = busCrossCheck,
                                    canMark = canMark,
                                    onSyncWithBus = {
                                        busCrossCheck.studentBadges.forEach { (studentId, badge) ->
                                            statusMap[studentId] = badge.suggestedClassStatus
                                        }
                                    }
                                )
                            }
                        }

                        if (showQuickActions) {
                            item {
                                AttendanceQuickActionsRow(
                                    canMark = canMark,
                                    hasGroupLink = hasGroupLink,
                                    onOpenSingleAttendanceForm = onOpenSingleAttendanceForm,
                                    onShareWhatsApp = {
                                        onOpenClassWhatsAppGroup(selectedClass, selectedSection, attendanceSummaryText)
                                    }
                                )
                            }
                        }
                    }

                    if (classStudents.isNotEmpty() && canMark) {
                        AttendanceSubmitFooter(
                            totalCount = totalCount,
                            presentCount = presentCount,
                            absentCount = absentCount,
                            leaveCount = leaveCount,
                            hasUnsavedChanges = hasUnsavedChanges,
                            isExistingRecord = existingRecord != null,
                            isBusy = isBusy,
                            onSave = {
                                onSaveAttendance(selectedClass, selectedSection, statusMap.toMap())
                            }
                        )
                    }
                }

                VerticalDivider()

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    studentRosterItems(
                        selectedClass = selectedClass,
                        selectedSection = selectedSection,
                        classStudents = classStudents,
                        visibleStudents = visibleStudents,
                        quickSearch = quickSearch,
                        onQuickSearchChange = { quickSearch = it },
                        statusFilter = statusFilter,
                        onStatusFilterChange = { statusFilter = it },
                        totalCount = totalCount,
                        presentCount = presentCount,
                        absentCount = absentCount,
                        leaveCount = leaveCount,
                        canMark = canMark,
                        canAddStudent = permissions.canAddStudent,
                        onAddStudentClick = onAddStudentClick,
                        statusMap = statusMap,
                        busCrossCheck = busCrossCheck,
                        onOpenStudentProfile = onOpenStudentProfile
                    )
                }
            }
        } else {
            // Mobile Single-Column Layout with Sticky Submit Footer
            Column(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        DateSelectorBar(
                            dateIso = dateIso,
                            isToday = isToday,
                            onPrevDay = onPrevDay,
                            onNextDay = onNextDay,
                            onTodayClick = onTodayClick
                        )
                    }

                    if (showQuickActions) {
                        item {
                            AttendanceQuickActionsRow(
                                canMark = canMark,
                                hasGroupLink = hasGroupLink,
                                onOpenSingleAttendanceForm = onOpenSingleAttendanceForm,
                                onShareWhatsApp = {
                                    onOpenClassWhatsAppGroup(selectedClass, selectedSection, attendanceSummaryText)
                                }
                            )
                        }
                    }

                    if (!canMark) {
                        item {
                            PermissionLockedBanner("प्रिंसिपल द्वारा शिक्षकों के लिए उपस्थिति दर्ज करने का विकल्प बंद किया गया है।")
                        }
                    }

                    item {
                        AttendanceClassSelectorPanel(
                            dateIso = dateIso,
                            isToday = isToday,
                            progress = dailyProgress,
                            classChips = classChips,
                            sectionChips = sectionChips,
                            selectedClass = selectedClass,
                            selectedSection = selectedSection,
                            onSelectClass = onSelectClassAction,
                            onSelectSection = onSelectSectionAction
                        )
                    }

                    item {
                        AttendanceClassSummaryCard(
                            className = selectedClass,
                            section = selectedSection,
                            existingRecord = existingRecord,
                            actingAsPrincipal = permissions.actingAsPrincipal,
                            canExportReports = permissions.canExportReports,
                            canMark = canMark,
                            totalCount = totalCount,
                            presentCount = presentCount,
                            absentCount = absentCount,
                            leaveCount = leaveCount,
                            onMarkAllPresent = {
                                classStudents.forEach { statusMap[it.id] = AttendanceStatus.PRESENT }
                            },
                            onMarkAllAbsent = {
                                classStudents.forEach { statusMap[it.id] = AttendanceStatus.ABSENT }
                            },
                            onExportPdf = {
                                onOpenPrintableAttendanceExport?.invoke(selectedClass, selectedSection)
                                    ?: onExportPdf()
                            }
                        )
                    }

                    if (busCrossCheck.hasBusAttendance) {
                        item {
                            BusCrossCheckBannerCard(
                                summary = busCrossCheck,
                                canMark = canMark,
                                onSyncWithBus = {
                                    busCrossCheck.studentBadges.forEach { (studentId, badge) ->
                                        statusMap[studentId] = badge.suggestedClassStatus
                                    }
                                }
                            )
                        }
                    }

                    studentRosterItems(
                        selectedClass = selectedClass,
                        selectedSection = selectedSection,
                        classStudents = classStudents,
                        visibleStudents = visibleStudents,
                        quickSearch = quickSearch,
                        onQuickSearchChange = { quickSearch = it },
                        statusFilter = statusFilter,
                        onStatusFilterChange = { statusFilter = it },
                        totalCount = totalCount,
                        presentCount = presentCount,
                        absentCount = absentCount,
                        leaveCount = leaveCount,
                        canMark = canMark,
                        canAddStudent = permissions.canAddStudent,
                        onAddStudentClick = onAddStudentClick,
                        statusMap = statusMap,
                        busCrossCheck = busCrossCheck,
                        onOpenStudentProfile = onOpenStudentProfile
                    )

                    item { Spacer(Modifier.height(12.dp)) }
                }

                if (classStudents.isNotEmpty() && canMark) {
                    AttendanceSubmitFooter(
                        totalCount = totalCount,
                        presentCount = presentCount,
                        absentCount = absentCount,
                        leaveCount = leaveCount,
                        hasUnsavedChanges = hasUnsavedChanges,
                        isExistingRecord = existingRecord != null,
                        isBusy = isBusy,
                        onSave = {
                            onSaveAttendance(selectedClass, selectedSection, statusMap.toMap())
                        }
                    )
                }
            }
        }
    }
}

private fun LazyListScope.studentRosterItems(
    selectedClass: String,
    selectedSection: String,
    classStudents: List<Student>,
    visibleStudents: List<Student>,
    quickSearch: String,
    onQuickSearchChange: (String) -> Unit,
    statusFilter: AttendanceFilterMode,
    onStatusFilterChange: (AttendanceFilterMode) -> Unit,
    totalCount: Int,
    presentCount: Int,
    absentCount: Int,
    leaveCount: Int,
    canMark: Boolean,
    canAddStudent: Boolean,
    onAddStudentClick: (() -> Unit)?,
    statusMap: MutableMap<String, AttendanceStatus>,
    busCrossCheck: ClassBusCrossCheckSummary,
    onOpenStudentProfile: ((Student) -> Unit)?
) {
    if (classStudents.isNotEmpty()) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = quickSearch,
                    onValueChange = onQuickSearchChange,
                    placeholder = { Text("रोल नं. या नाम से विद्यार्थी खोजें (टैप कर P/A बदलें)...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "खोजें") },
                    trailingIcon = {
                        if (quickSearch.isNotBlank()) {
                            IconButton(onClick = { onQuickSearchChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "साफ़ करें")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("attendance_student_search")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AttendanceFilterMode.entries) { filter ->
                        val count = when (filter) {
                            AttendanceFilterMode.ALL -> totalCount
                            AttendanceFilterMode.PRESENT -> presentCount
                            AttendanceFilterMode.ABSENT -> absentCount
                            AttendanceFilterMode.LEAVE -> leaveCount
                        }
                        FilterChip(
                            selected = statusFilter == filter,
                            onClick = { onStatusFilterChange(filter) },
                            label = { Text("${filter.hindiLabel} ($count)") },
                            modifier = Modifier.testTag("att_filter_${filter.name}")
                        )
                    }
                }
            }
        }
    }

    if (classStudents.isEmpty()) {
        item {
            EmptyStateCard(
                icon = Icons.Default.Groups,
                title = "कक्षा $selectedClass-$selectedSection में कोई विद्यार्थी नहीं",
                description = "इस कक्षा और सेक्शन में विद्यार्थी जोड़ने के बाद आप दैनिक उपस्थिति दर्ज कर सकते हैं।",
                action = if (canAddStudent && onAddStudentClick != null) {
                    {
                        Button(
                            onClick = onAddStudentClick,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("attendance_empty_add_student_button")
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("विद्यार्थी जोड़ें (Add Student)")
                        }
                    }
                } else null
            )
        }
    } else if (visibleStudents.isEmpty()) {
        item {
            EmptyStateCard(
                icon = Icons.Default.Search,
                title = "इस फ़िल्टर में कोई विद्यार्थी नहीं मिला",
                description = "सभी विद्यार्थियों को देखने के लिए खोज या स्थिति फ़िल्टर बदलें।"
            )
        }
    } else {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "कक्षा $selectedClass-$selectedSection विद्यार्थी सूची (${visibleStudents.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Switch ON = Present (उपस्थित) • OFF = Absent (अनुपस्थित)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "L  |  P / A",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(visibleStudents, key = { it.id }) { student ->
            val currentStatus = statusMap[student.id] ?: AttendanceStatus.PRESENT
            StudentAttendanceRow(
                student = student,
                status = currentStatus,
                enabled = canMark,
                onStatusSelected = { statusMap[student.id] = it },
                busBadge = busCrossCheck.studentBadges[student.id],
                onOpenProfile = onOpenStudentProfile?.let { cb -> { cb(student) } }
            )
        }
    }
}

@Composable
private fun AttendanceQuickActionsRow(
    canMark: Boolean,
    hasGroupLink: Boolean,
    onOpenSingleAttendanceForm: () -> Unit,
    onShareWhatsApp: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (canMark) {
            OutlinedButton(
                onClick = onOpenSingleAttendanceForm,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("open_single_attendance_form_button")
            ) {
                Icon(
                    imageVector = Icons.Default.EditCalendar,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "एकल फॉर्म",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
        OutlinedButton(
            onClick = onShareWhatsApp,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("attendance_whatsapp_group_button")
        ) {
            Icon(
                imageVector = Icons.Default.Share,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (hasGroupLink) "WhatsApp ग्रुप शेयर" else "ग्रुप लिंक जोड़ें",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun AttendanceSubmitFooter(
    totalCount: Int,
    presentCount: Int,
    absentCount: Int,
    leaveCount: Int,
    hasUnsavedChanges: Boolean,
    isExistingRecord: Boolean,
    isBusy: Boolean,
    onSave: () -> Unit
) {
    Surface(
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "कुल $totalCount • P: $presentCount • A: $absentCount • L: $leaveCount",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hasUnsavedChanges) {
                    Surface(
                        color = SaffronContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "सबमिट बाकी",
                            style = MaterialTheme.typography.labelSmall,
                            color = SaffronGold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Button(
                onClick = onSave,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_attendance_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Firestore में सेव हो रहा है...")
                } else {
                    Icon(Icons.Default.CloudUpload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isExistingRecord)
                            "उपस्थिति अपडेट करें (Update Attendance)"
                        else
                            "उपस्थिति सबमिट करें (Submit Attendance)",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
