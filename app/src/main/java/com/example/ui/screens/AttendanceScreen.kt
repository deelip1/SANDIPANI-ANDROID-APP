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
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.viewmodel.SchoolViewModel
import com.example.util.AttendanceFilterMode
import com.example.util.AttendanceMarkingHelper
import com.example.util.ClassAccessAndTimetableHelper
import com.example.util.TeacherClassAccessScope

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
    teacherAccessScope: TeacherClassAccessScope = TeacherClassAccessScope.UNRESTRICTED,
    modifier: Modifier = Modifier
) {
    val scopedStudents = remember(students, teacherAccessScope) {
        teacherAccessScope.filterAccessibleStudents(students)
    }

    val availableClasses = remember(scopedStudents, teacherAccessScope) {
        if (teacherAccessScope.isRestrictedToAssignedClasses) {
            teacherAccessScope.allowedClasses
                .map { it.normalizedClass }
                .distinct()
                .sortedWith(compareBy({ it.toIntOrNull() ?: 99 }, { it }))
        } else {
            AttendanceMarkingHelper.availableClasses(scopedStudents)
        }
    }

    var userPickedClassManually by remember { mutableStateOf(false) }

    var selectedClass by remember(initialClass, defaultAssignedClass, availableClasses) {
        val preferred = initialClass?.takeIf { cls ->
            cls.isNotBlank() && (!teacherAccessScope.isRestrictedToAssignedClasses || availableClasses.any { it.equals(cls, ignoreCase = true) })
        }
            ?: defaultAssignedClass?.takeIf { def ->
                def.isNotBlank() && availableClasses.any { it.equals(def, ignoreCase = true) }
            }
            ?: availableClasses.firstOrNull()
            ?: "1"
        mutableStateOf(preferred)
    }

    var selectedSection by remember(initialSection, defaultAssignedSection, selectedClass, teacherAccessScope) {
        val allowedSecsForClass = if (teacherAccessScope.isRestrictedToAssignedClasses) {
            teacherAccessScope.allowedClasses
                .filter { it.normalizedClass.equals(selectedClass, ignoreCase = true) }
                .map { it.normalizedSection }
                .distinct()
        } else emptyList()

        val preferredSec = initialSection?.takeIf { sec ->
            sec.isNotBlank() && (allowedSecsForClass.isEmpty() || allowedSecsForClass.any { it.equals(sec, ignoreCase = true) })
        }
            ?: defaultAssignedSection?.takeIf { sec ->
                sec.isNotBlank() && (allowedSecsForClass.isEmpty() || allowedSecsForClass.any { it.equals(sec, ignoreCase = true) })
            }
            ?: allowedSecsForClass.firstOrNull()
            ?: AttendanceMarkingHelper.resolveBestSectionForClass(selectedClass, "A", scopedStudents)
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

    val recordsForDate = remember(attendanceRecords, dateIso, teacherAccessScope) {
        teacherAccessScope.filterAccessibleAttendance(attendanceRecords.filter { it.dateIso == dateIso })
    }

    val classChips = remember(scopedStudents, recordsForDate, teacherAccessScope) {
        val baseChips = AttendanceMarkingHelper.buildClassChipInfos(scopedStudents, recordsForDate)
        if (!teacherAccessScope.isRestrictedToAssignedClasses) baseChips
        else {
            val allowedClassNames = teacherAccessScope.allowedClasses.map { it.normalizedClass.lowercase() }.toSet()
            baseChips.filter { it.className.lowercase() in allowedClassNames }
        }
    }

    val sectionChips = remember(selectedClass, scopedStudents, recordsForDate, teacherAccessScope) {
        val baseChips = AttendanceMarkingHelper.buildSectionChipInfos(selectedClass, scopedStudents, recordsForDate)
        if (!teacherAccessScope.isRestrictedToAssignedClasses) baseChips
        else {
            val allowedSecs = teacherAccessScope.allowedClasses
                .filter { it.normalizedClass.equals(selectedClass, ignoreCase = true) }
                .map { it.normalizedSection.lowercase() }
                .toSet()
            baseChips.filter { it.section.lowercase() in allowedSecs }
        }
    }

    val dailyProgress = remember(scopedStudents, recordsForDate) {
        AttendanceMarkingHelper.computeDailyProgress(scopedStudents, recordsForDate)
    }

    val classStudents = remember(scopedStudents, selectedClass, selectedSection) {
        scopedStudents.filter {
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

    val preMarkedBreakdown by remember(classStudents, existingRecord, busCrossCheck) {
        derivedStateOf {
            ClassAccessAndTimetableHelper.computePreMarkedStaffBreakdown(
                classStudents = classStudents,
                existingClassRecord = existingRecord,
                busBadges = busCrossCheck.studentBadges
            )
        }
    }

    val hasUnsavedChanges by remember(existingRecord, classStudents, preMarkedBreakdown, busCrossCheck) {
        derivedStateOf {
            if (classStudents.isEmpty()) false
            else if (existingRecord == null) {
                if (preMarkedBreakdown.allCoveredWithoutManualReEntry) {
                    // Already completely marked by Conductor/Staff — only mark dirty if teacher overrode a student
                    busCrossCheck.mismatchCount > 0
                } else {
                    true
                }
            } else {
                classStudents.any { stu ->
                    val saved = existingRecord.entries[stu.id]?.let { AttendanceStatus.safeValueOf(it) }
                    val current = statusMap[stu.id] ?: AttendanceStatus.PRESENT
                    saved != current
                }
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

    val activeDelegation = remember(teacherAccessScope, selectedClass, selectedSection) {
        teacherAccessScope.delegationFor(selectedClass, selectedSection)
    }

    if (teacherAccessScope.isRestrictedToAssignedClasses && !teacherAccessScope.hasAnyAccess) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DateSelectorBar(
                dateIso = dateIso,
                isToday = isToday,
                onPrevDay = onPrevDay,
                onNextDay = onNextDay,
                onTodayClick = onTodayClick
            )
            PermissionLockedBanner(
                "आपकी लॉगिन आईडी पर अभी कोई कक्षा आवंटित नहीं है। प्राचार्य / एडमिन द्वारा कक्षा शिक्षक आवंटन या वैकल्पिक अनुमति (Substitute Access) मिलने पर ही उपस्थिति दर्ज की जा सकेगी।"
            )
            EmptyStateCard(
                icon = Icons.Default.Groups,
                title = "कोई कक्षा आवंटित नहीं (No Assigned Class)",
                description = "कृपया प्राचार्य से अपनी कक्षा-सेक्शन आवंटित करवाएं अथवा अनुपस्थित कक्षा शिक्षक के स्थान पर वैकल्पिक अनुमति प्राप्त करें।"
            )
        }
        return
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

                        if (teacherAccessScope.isRestrictedToAssignedClasses) {
                            item {
                                TeacherScopeAccessBanner(
                                    scope = teacherAccessScope,
                                    selectedClass = selectedClass,
                                    selectedSection = selectedSection,
                                    activeDelegationReason = activeDelegation?.reason,
                                    absentTeacherName = activeDelegation?.absentTeacherName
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
                                    classStudents.forEach { stu ->
                                        if (existingRecord != null || stu.id !in busCrossCheck.studentBadges) {
                                            statusMap[stu.id] = AttendanceStatus.PRESENT
                                        }
                                    }
                                },
                                onMarkAllAbsent = {
                                    classStudents.forEach { stu ->
                                        if (existingRecord != null || stu.id !in busCrossCheck.studentBadges) {
                                            statusMap[stu.id] = AttendanceStatus.ABSENT
                                        }
                                    }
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
                                    remainingUnmarkedCount = preMarkedBreakdown.remainingUnmarkedCount,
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
                            preMarkedByStaffCount = preMarkedBreakdown.preMarkedByStaffCount,
                            remainingUnmarkedCount = preMarkedBreakdown.remainingUnmarkedCount,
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

                    if (teacherAccessScope.isRestrictedToAssignedClasses) {
                        item {
                            TeacherScopeAccessBanner(
                                scope = teacherAccessScope,
                                selectedClass = selectedClass,
                                selectedSection = selectedSection,
                                activeDelegationReason = activeDelegation?.reason,
                                absentTeacherName = activeDelegation?.absentTeacherName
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
                                classStudents.forEach { stu ->
                                    if (existingRecord != null || stu.id !in busCrossCheck.studentBadges) {
                                        statusMap[stu.id] = AttendanceStatus.PRESENT
                                    }
                                }
                            },
                            onMarkAllAbsent = {
                                classStudents.forEach { stu ->
                                    if (existingRecord != null || stu.id !in busCrossCheck.studentBadges) {
                                        statusMap[stu.id] = AttendanceStatus.ABSENT
                                    }
                                }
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
                                remainingUnmarkedCount = preMarkedBreakdown.remainingUnmarkedCount,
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
                        preMarkedByStaffCount = preMarkedBreakdown.preMarkedByStaffCount,
                        remainingUnmarkedCount = preMarkedBreakdown.remainingUnmarkedCount,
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
private fun TeacherScopeAccessBanner(
    scope: TeacherClassAccessScope,
    selectedClass: String,
    selectedSection: String,
    activeDelegationReason: String?,
    absentTeacherName: String?
) {
    val isDelegated = scope.isDelegatedClass(selectedClass, selectedSection)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDelegated) AmberLeaveContainer.copy(alpha = 0.7f) else EmeraldPresentContainer.copy(alpha = 0.65f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("teacher_scope_access_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = if (isDelegated) {
                    "वैकल्पिक उपस्थिति अनुमति (Substitute Access): कक्षा $selectedClass-$selectedSection"
                } else {
                    "आवंटित कक्षा शिक्षक एक्सेस: ${scope.allowedClasses.joinToString(", ") { "कक्षा ${it.displayKey}" }}"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isDelegated) AmberLeave else OnEmeraldPresentContainer
            )
            Text(
                text = if (isDelegated) {
                    buildString {
                        if (!absentTeacherName.isNullOrBlank()) append("अनुपस्थित कक्षा शिक्षक: $absentTeacherName • ")
                        append(activeDelegationReason?.ifBlank { "प्राचार्य द्वारा अस्थायी अनुमति" } ?: "प्राचार्य द्वारा अस्थायी अनुमति")
                    }
                } else {
                    "सुरक्षा नियम: शिक्षक केवल अपनी आवंटित अथवा प्राचार्य द्वारा प्रदत्त वैकल्पिक कक्षा की उपस्थिति दर्ज कर सकते हैं।"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
    preMarkedByStaffCount: Int,
    remainingUnmarkedCount: Int,
    hasUnsavedChanges: Boolean,
    isExistingRecord: Boolean,
    isBusy: Boolean,
    onSave: () -> Unit
) {
    val allPreMarkedByStaff = !isExistingRecord && preMarkedByStaffCount > 0 && remainingUnmarkedCount == 0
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
                    text = buildString {
                        append("कुल $totalCount • P: $presentCount • A: $absentCount • L: $leaveCount")
                        if (preMarkedByStaffCount > 0) {
                            append(" • स्टाफ-दर्ज: $preMarkedByStaffCount")
                        }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (allPreMarkedByStaff && !hasUnsavedChanges) {
                    Surface(
                        color = EmeraldPresentContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "✓ पहले से दर्ज",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnEmeraldPresentContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                } else if (hasUnsavedChanges) {
                    Surface(
                        color = SaffronContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (preMarkedByStaffCount > 0 && remainingUnmarkedCount > 0) {
                                "$remainingUnmarkedCount शेष"
                            } else {
                                "सबमिट बाकी"
                            },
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
                        text = when {
                            isExistingRecord -> "उपस्थिति अपडेट करें (Update Attendance)"
                            allPreMarkedByStaff && !hasUnsavedChanges -> "स्टाफ-दर्ज उपस्थिति पुष्टि / सिंक करें"
                            preMarkedByStaffCount > 0 && remainingUnmarkedCount > 0 -> "शेष $remainingUnmarkedCount छात्र सेव करें (Submit)"
                            else -> "उपस्थिति सबमिट करें (Submit Attendance)"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
