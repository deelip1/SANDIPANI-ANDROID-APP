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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.model.AttendanceLockStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.ClassTeacherBusConfirmation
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
import com.example.data.model.StudentEarlyDepartureRecord
import com.example.util.ClassAccessAndTimetableHelper
import com.example.util.ResolvedClassCapabilities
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
    resolveClassCapabilities: ((className: String, section: String) -> ResolvedClassCapabilities)? = null,
    onSubmitAndLockAttendance: ((className: String, section: String, entries: Map<String, AttendanceStatus>, lockImmediately: Boolean) -> Unit)? = null,
    onAdminModifyLockedAttendance: ((record: AttendanceRecord, newEntries: Map<String, AttendanceStatus>, reason: String) -> Unit)? = null,
    classTeacherConfirmations: List<ClassTeacherBusConfirmation> = emptyList(),
    onConfirmBusAttendanceReviewed: ((className: String, section: String, eventCode: String, discrepancyCount: Int, remarks: String) -> Unit)? = null,
    onOpenQrScanner: (() -> Unit)? = null,
    onOpenMonthlyAttendancePdfExport: ((className: String, section: String) -> Unit)? = null,
    earlyDepartures: List<com.example.data.model.StudentEarlyDepartureRecord> = emptyList(),
    canRecordEarlyDeparture: Boolean = false,
    canEditEarlyDepartureTime: Boolean = false,
    isExecutiveAdmin: Boolean = false,
    onRecordEarlyDeparture: ((
        student: Student,
        dateIso: String,
        attendanceRecordId: String,
        currentStatus: AttendanceStatus,
        originalTimeLabel: String,
        departureTimeMillis: Long,
        departureTimeLabel: String,
        reason: com.example.data.model.EarlyDepartureReason,
        reasonDetail: String,
        parentGuardianName: String,
        collectorRelation: com.example.data.model.CollectorRelationship,
        collectorName: String,
        collectorMobile: String,
        remarks: String,
        teacherConfirmedHandover: Boolean,
        onSaved: (com.example.data.model.StudentEarlyDepartureRecord) -> Unit
    ) -> Unit)? = null,
    onRecordStudentReturn: ((
        record: com.example.data.model.StudentEarlyDepartureRecord,
        student: Student,
        returnDateIso: String,
        returnTimeMillis: Long,
        returnTimeLabel: String,
        returnedByPersonName: String,
        returnedByRelation: String,
        returnRemarks: String
    ) -> Unit)? = null,
    onOpenEarlyDepartureReports: (() -> Unit)? = null,
    schoolNameHi: String = com.example.data.model.SCHOOL_FULL_NAME_HI,
    resolvedAcademicDataScope: com.example.data.model.AcademicDataScopeOverride? = null,
    holidayDatesIso: Set<String> = emptySet(),
    onOpenHolidayCalendar: (() -> Unit)? = null,
    onShowMessage: (String) -> Unit = {},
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

    LaunchedEffect(defaultAssignedClass, defaultAssignedSection, students, teacherAccessScope) {
        if (!userPickedClassManually && initialClass.isNullOrBlank()) {
            val targetClass = defaultAssignedClass?.takeIf { def ->
                def.isNotBlank() && availableClasses.any { it.equals(def, ignoreCase = true) }
            }
            if (targetClass != null) {
                selectedClass = targetClass
            }
            val activeCls = targetClass ?: selectedClass
            val allowedSecsForClass = if (teacherAccessScope.isRestrictedToAssignedClasses) {
                teacherAccessScope.allowedClasses
                    .filter { it.normalizedClass.equals(activeCls, ignoreCase = true) }
                    .map { it.normalizedSection }
                    .distinct()
            } else {
                emptyList()
            }
            val preferredSec = defaultAssignedSection?.takeIf { it.isNotBlank() } ?: selectedSection
            selectedSection = if (allowedSecsForClass.isNotEmpty()) {
                allowedSecsForClass.firstOrNull { it.equals(preferredSec, ignoreCase = true) }
                    ?: allowedSecsForClass.first()
            } else {
                AttendanceMarkingHelper.resolveBestSectionForClass(activeCls, preferredSec, students)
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
        }.distinctBy { it.id }
    }

    val existingRecord = remember(recordsForDate, selectedClass, selectedSection) {
        recordsForDate.firstOrNull {
            it.className.equals(selectedClass, ignoreCase = true) &&
                it.section.equals(selectedSection, ignoreCase = true)
        }
    }

    var earlyDepTargetStudent by remember { mutableStateOf<Student?>(null) }
    var earlyReturnTarget by remember { mutableStateOf<Pair<Student, com.example.data.model.StudentEarlyDepartureRecord>?>(null) }
    var shareAfterSaveRecord by remember { mutableStateOf<com.example.data.model.StudentEarlyDepartureRecord?>(null) }

    val earlyDeparturesByStudentForDate = remember(earlyDepartures, dateIso) {
        earlyDepartures.filter { it.dateIso == dateIso }.groupBy { it.studentId }
    }

    earlyDepTargetStudent?.let { stu ->
        EarlyDepartureEntryDialog(
            student = stu,
            dateIso = dateIso,
            canEditTime = canEditEarlyDepartureTime,
            isExecutiveAdmin = isExecutiveAdmin,
            onDismiss = { earlyDepTargetStudent = null },
            onConfirmSubmit = { depMillis, depLabel, reason, detail, parentName, rel, colName, colMob, rem, confirmed ->
                earlyDepTargetStudent = null
                val recId = existingRecord?.id.orEmpty()
                val origTime = existingRecord?.updatedAt?.toDate()?.time?.let {
                    com.example.util.IstDateTimeHelper.formatTime12HrIst(it)
                }.orEmpty()
                onRecordEarlyDeparture?.invoke(
                    stu,
                    dateIso,
                    recId,
                    AttendanceStatus.PRESENT,
                    origTime,
                    depMillis,
                    depLabel,
                    reason,
                    detail,
                    parentName,
                    rel,
                    colName,
                    colMob,
                    rem,
                    confirmed
                ) { saved ->
                    if (!saved.isPendingApproval) {
                        shareAfterSaveRecord = saved
                    }
                }
            }
        )
    }

    earlyReturnTarget?.let { (stu, depRec) ->
        StudentReturnDialog(
            record = depRec,
            canEditTime = canEditEarlyDepartureTime,
            onDismiss = { earlyReturnTarget = null },
            onConfirmReturn = { retDate, retMillis, retLabel, retPerson, retRel, retRemarks ->
                earlyReturnTarget = null
                onRecordStudentReturn?.invoke(depRec, stu, retDate, retMillis, retLabel, retPerson, retRel, retRemarks)
            }
        )
    }

    shareAfterSaveRecord?.let { savedRec ->
        EarlyDepartureShareParentDialog(
            record = savedRec,
            onDismiss = { shareAfterSaveRecord = null }
        )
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

    val presentCount by remember(classStudents) {
        derivedStateOf {
            classStudents.count { (statusMap[it.id] ?: AttendanceStatus.PRESENT) == AttendanceStatus.PRESENT }
        }
    }
    val absentCount by remember(classStudents) {
        derivedStateOf {
            classStudents.count { (statusMap[it.id] ?: AttendanceStatus.PRESENT) == AttendanceStatus.ABSENT }
        }
    }
    val leaveCount by remember(classStudents) {
        derivedStateOf {
            classStudents.count {
                val status = statusMap[it.id] ?: AttendanceStatus.PRESENT
                status == AttendanceStatus.LEAVE || status == AttendanceStatus.APPROVED_LEAVE
            }
        }
    }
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

    val activeCapabilities = remember(resolveClassCapabilities, selectedClass, selectedSection) {
        resolveClassCapabilities?.invoke(selectedClass, selectedSection)
    }
    val isSelectedSectionInScope = remember(teacherAccessScope, selectedClass, selectedSection) {
        !teacherAccessScope.isRestrictedToAssignedClasses ||
            teacherAccessScope.canAccessClass(selectedClass, selectedSection)
    }
    val isRecordLocked = existingRecord?.isLocked == true
    val canMarkBase = when {
        permissions.actingAsPrincipal -> true
        !isSelectedSectionInScope -> false
        activeCapabilities != null -> activeCapabilities.canMarkAttendance &&
            (activeCapabilities.isClassTeacherForThisClass ||
                activeCapabilities.isDelegatedSubstituteForThisClass ||
                permissions.canMarkAttendance)
        else -> permissions.canMarkAttendance &&
            teacherAccessScope.isClassTeacherFor(selectedClass, selectedSection)
    }
    val nonWorkingReason = remember(dateIso, holidayDatesIso) {
        com.example.util.SchoolHolidayCalendarHelper.nonWorkingReasonHi(dateIso, holidayDatesIso)
    }
    val isNonWorkingDay = nonWorkingReason != null
    // Non-admin users CANNOT edit locked attendance, and NO user can mark on Sundays/Holidays.
    val canMark = canMarkBase && !isNonWorkingDay && (!isRecordLocked || permissions.actingAsPrincipal)
    val isViewOnlySubjectTeacher = !permissions.actingAsPrincipal && !canMarkBase

    var showLockConfirmDialog by remember { mutableStateOf(false) }
    var showAdminModifyReasonDialog by remember { mutableStateOf(false) }
    var adminModifyReason by remember { mutableStateOf("") }
    var showBusConfirmDialog by remember { mutableStateOf(false) }
    var busConfirmRemarks by remember { mutableStateOf("") }
    var busConfirmEventCode by remember { mutableStateOf("ARRIVAL") }

    val matchingConfirmations = remember(classTeacherConfirmations, dateIso, selectedClass, selectedSection) {
        classTeacherConfirmations.filter {
            it.dateIso == dateIso &&
                it.className.equals(selectedClass, ignoreCase = true) &&
                it.section.equals(selectedSection, ignoreCase = true)
        }
    }
    val canConfirmBusReview = onConfirmBusAttendanceReviewed != null &&
        (permissions.actingAsPrincipal ||
            activeCapabilities?.isClassTeacherForThisClass == true ||
            activeCapabilities?.isDelegatedSubstituteForThisClass == true ||
            canMarkBase)

    val triggerSaveAction: () -> Unit = {
        val blockedMsg = com.example.util.SchoolHolidayCalendarHelper.validateAttendanceDateAllowed(dateIso, holidayDatesIso)
        when {
            blockedMsg != null -> onShowMessage(blockedMsg)
            isRecordLocked && permissions.actingAsPrincipal && existingRecord != null && onAdminModifyLockedAttendance != null -> {
                adminModifyReason = ""
                showAdminModifyReasonDialog = true
            }
            onSubmitAndLockAttendance != null -> {
                showLockConfirmDialog = true
            }
            else -> {
                onSaveAttendance(selectedClass, selectedSection, statusMap.toMap())
            }
        }
    }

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
            if (nonWorkingReason != null) {
                com.example.ui.components.NonWorkingDayAttendanceBanner(
                    reasonHi = nonWorkingReason,
                    onOpenHolidayCalendar = onOpenHolidayCalendar
                )
            } else if (onOpenHolidayCalendar != null) {
                OutlinedButton(
                    onClick = onOpenHolidayCalendar,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("attendance_open_holiday_calendar_button")
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("अवकाश कैलेंडर (Holiday / Leave Calendar)")
                }
            }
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

                        if (nonWorkingReason != null) {
                            item {
                                com.example.ui.components.NonWorkingDayAttendanceBanner(
                                    reasonHi = nonWorkingReason,
                                    onOpenHolidayCalendar = onOpenHolidayCalendar
                                )
                            }
                        } else if (onOpenHolidayCalendar != null) {
                            item {
                                OutlinedButton(
                                    onClick = onOpenHolidayCalendar,
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("attendance_open_holiday_calendar_wide_button")
                                ) {
                                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("अवकाश कैलेंडर (Holiday Calendar)")
                                }
                            }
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

                        if (isViewOnlySubjectTeacher) {
                            item {
                                PermissionLockedBanner(
                                    "विषय शिक्षक — केवल देखने की अनुमति (Subject Teacher View-Only Mode): कक्षा $selectedClass-$selectedSection की उपस्थिति दर्ज करने की अनुमति केवल कक्षा शिक्षक या प्राचार्य द्वारा विशेष अनुमति मिलने पर उपलब्ध है।"
                                )
                            }
                        } else if (!canMarkBase) {
                            item {
                                PermissionLockedBanner("प्रिंसिपल द्वारा शिक्षकों के लिए उपस्थिति दर्ज करने का विकल्प बंद किया गया है।")
                            }
                        }

                        if (isRecordLocked && existingRecord != null) {
                            item {
                                ClassAttendanceLockStatusCard(
                                    record = existingRecord,
                                    isAdminOrPrincipal = permissions.actingAsPrincipal,
                                    onAdminModifyClick = if (permissions.actingAsPrincipal && onAdminModifyLockedAttendance != null) {
                                        {
                                            adminModifyReason = ""
                                            showAdminModifyReasonDialog = true
                                        }
                                    } else null
                                )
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
                            if (canConfirmBusReview) {
                                item {
                                    ClassTeacherBusReviewCard(
                                        className = selectedClass,
                                        section = selectedSection,
                                        confirmations = matchingConfirmations,
                                        discrepancyCount = busCrossCheck.mismatchCount,
                                        isBusy = isBusy,
                                        onConfirmClick = { ev ->
                                            busConfirmEventCode = ev
                                            busConfirmRemarks = ""
                                            showBusConfirmDialog = true
                                        }
                                    )
                                }
                            }
                        }

                        if (showQuickActions) {
                            item {
                                AttendanceQuickActionsRow(
                                    canMark = canMark,
                                    canExportMonthlyPdf = permissions.canExportReports && onOpenMonthlyAttendancePdfExport != null,
                                    hasGroupLink = hasGroupLink,
                                    onOpenQrScanner = onOpenQrScanner,
                                    onOpenSingleAttendanceForm = onOpenSingleAttendanceForm,
                                    onOpenMonthlyPdf = {
                                        onOpenMonthlyAttendancePdfExport?.invoke(selectedClass, selectedSection)
                                    },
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
                            isLocked = isRecordLocked,
                            isAdminOrPrincipal = permissions.actingAsPrincipal,
                            isBusy = isBusy,
                            onSave = triggerSaveAction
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
                        onOpenStudentProfile = onOpenStudentProfile,
                        earlyDeparturesByStudentForDate = earlyDeparturesByStudentForDate,
                        canRecordEarlyDeparture = canRecordEarlyDeparture && canMark && onRecordEarlyDeparture != null,
                        onMarkEarlyDeparture = { earlyDepTargetStudent = it },
                        onMarkStudentReturned = { stu, dep -> earlyReturnTarget = stu to dep },
                        canWhatsAppStudent = { stu ->
                            com.example.util.StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                                student = stu,
                                permissions = permissions,
                                teacherClassAccessScope = teacherAccessScope,
                                resolvedAcademicDataScope = resolvedAcademicDataScope
                            )
                        },
                        schoolNameHi = schoolNameHi,
                        onShowMessage = onShowMessage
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

                    if (nonWorkingReason != null) {
                        item {
                            com.example.ui.components.NonWorkingDayAttendanceBanner(
                                reasonHi = nonWorkingReason,
                                onOpenHolidayCalendar = onOpenHolidayCalendar
                            )
                        }
                    } else if (onOpenHolidayCalendar != null) {
                        item {
                            OutlinedButton(
                                onClick = onOpenHolidayCalendar,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("attendance_open_holiday_calendar_mobile_button")
                            ) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("अवकाश कैलेंडर (Holiday Calendar)")
                            }
                        }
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
                                canExportMonthlyPdf = permissions.canExportReports && onOpenMonthlyAttendancePdfExport != null,
                                hasGroupLink = hasGroupLink,
                                onOpenQrScanner = onOpenQrScanner,
                                onOpenSingleAttendanceForm = onOpenSingleAttendanceForm,
                                onOpenMonthlyPdf = {
                                    onOpenMonthlyAttendancePdfExport?.invoke(selectedClass, selectedSection)
                                },
                                onShareWhatsApp = {
                                    onOpenClassWhatsAppGroup(selectedClass, selectedSection, attendanceSummaryText)
                                }
                            )
                        }
                    }

                    if (isViewOnlySubjectTeacher) {
                        item {
                            PermissionLockedBanner(
                                "विषय शिक्षक — केवल देखने की अनुमति (Subject Teacher View-Only Mode): कक्षा $selectedClass-$selectedSection की उपस्थिति दर्ज करने की अनुमति केवल कक्षा शिक्षक या प्राचार्य द्वारा विशेष अनुमति मिलने पर उपलब्ध है।"
                            )
                        }
                    } else if (!canMarkBase) {
                        item {
                            PermissionLockedBanner("प्रिंसिपल द्वारा शिक्षकों के लिए उपस्थिति दर्ज करने का विकल्प बंद किया गया है।")
                        }
                    }

                    if (isRecordLocked && existingRecord != null) {
                        item {
                            ClassAttendanceLockStatusCard(
                                record = existingRecord,
                                isAdminOrPrincipal = permissions.actingAsPrincipal,
                                onAdminModifyClick = if (permissions.actingAsPrincipal && onAdminModifyLockedAttendance != null) {
                                    {
                                        adminModifyReason = ""
                                        showAdminModifyReasonDialog = true
                                    }
                                } else null
                            )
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
                        if (canConfirmBusReview) {
                            item {
                                ClassTeacherBusReviewCard(
                                    className = selectedClass,
                                    section = selectedSection,
                                    confirmations = matchingConfirmations,
                                    discrepancyCount = busCrossCheck.mismatchCount,
                                    isBusy = isBusy,
                                    onConfirmClick = { ev ->
                                        busConfirmEventCode = ev
                                        busConfirmRemarks = ""
                                        showBusConfirmDialog = true
                                    }
                                )
                            }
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
                        onOpenStudentProfile = onOpenStudentProfile,
                        earlyDeparturesByStudentForDate = earlyDeparturesByStudentForDate,
                        canRecordEarlyDeparture = canRecordEarlyDeparture && canMark && onRecordEarlyDeparture != null,
                        onMarkEarlyDeparture = { earlyDepTargetStudent = it },
                        onMarkStudentReturned = { stu, dep -> earlyReturnTarget = stu to dep },
                        canWhatsAppStudent = { stu ->
                            com.example.util.StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                                student = stu,
                                permissions = permissions,
                                teacherClassAccessScope = teacherAccessScope,
                                resolvedAcademicDataScope = resolvedAcademicDataScope
                            )
                        },
                        schoolNameHi = schoolNameHi,
                        onShowMessage = onShowMessage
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
                        isLocked = isRecordLocked,
                        isAdminOrPrincipal = permissions.actingAsPrincipal,
                        isBusy = isBusy,
                        onSave = triggerSaveAction
                    )
                }
            }
        }
    }

    // Submit & Lock Confirmation Dialog (Class Attendance)
    if (showLockConfirmDialog && onSubmitAndLockAttendance != null) {
        AlertDialog(
            onDismissRequest = { showLockConfirmDialog = false },
            icon = { Icon(Icons.Default.Lock, contentDescription = null) },
            title = { Text("उपस्थिति सबमिट व लॉक की पुष्टि (Submit & Lock)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "कक्षा $selectedClass-$selectedSection • दिनांक $dateIso",
                        fontWeight = FontWeight.Bold
                    )
                    Text("कुल छात्र: $totalCount • उपस्थित: $presentCount • अनुपस्थित: $absentCount • अवकाश: $leaveCount")
                    Text(
                        text = "एक बार लॉक करने के बाद शिक्षक इसमें परिवर्तन नहीं कर पाएंगे। केवल प्राचार्य/एडमिन ही अनिवार्य कारण दर्ज करके लॉक्ड उपस्थिति संशोधित कर सकेंगे।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLockConfirmDialog = false
                        onSubmitAndLockAttendance(selectedClass, selectedSection, statusMap.toMap(), true)
                    },
                    modifier = Modifier.testTag("confirm_submit_and_lock_class_attendance_button")
                ) {
                    Text("सबमिट व लॉक करें (Submit & Lock)")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { showLockConfirmDialog = false }) {
                        Text("समीक्षा करें (Review)")
                    }
                    OutlinedButton(
                        onClick = {
                            showLockConfirmDialog = false
                            onSubmitAndLockAttendance(selectedClass, selectedSection, statusMap.toMap(), false)
                        }
                    ) {
                        Text("ड्राफ्ट")
                    }
                }
            }
        )
    }

    // Principal/Admin Mandatory-Reason Dialog for Modifying Locked Attendance
    if (showAdminModifyReasonDialog && existingRecord != null && onAdminModifyLockedAttendance != null) {
        AlertDialog(
            onDismissRequest = { showAdminModifyReasonDialog = false },
            icon = { Icon(Icons.Default.Edit, contentDescription = null) },
            title = { Text("लॉक्ड उपस्थिति संशोधन (Admin Audit)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "कक्षा $selectedClass-$selectedSection ($dateIso) की उपस्थिति लॉक है। संशोधन का कारण दर्ज करना अनिवार्य है — मूल रिकॉर्ड ऑडिट लॉग में सुरक्षित रहेगा।",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = adminModifyReason,
                        onValueChange = { adminModifyReason = it },
                        label = { Text("संशोधन का कारण (Mandatory Reason)") },
                        placeholder = { Text("उदा. छात्र देर से आया / अभिभावक सूचना") },
                        singleLine = false,
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_modify_class_attendance_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val reason = adminModifyReason.trim()
                        if (reason.length >= 3) {
                            showAdminModifyReasonDialog = false
                            onAdminModifyLockedAttendance(existingRecord, statusMap.toMap(), reason)
                        }
                    },
                    enabled = adminModifyReason.trim().length >= 3 && !isBusy,
                    modifier = Modifier.testTag("confirm_admin_modify_class_attendance_button")
                ) {
                    Text("कारण सहित अपडेट करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdminModifyReasonDialog = false }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    // Class Teacher Bus Attendance Review Confirmation Dialog (Test K: never modifies bus record!)
    if (showBusConfirmDialog && onConfirmBusAttendanceReviewed != null) {
        AlertDialog(
            onDismissRequest = { showBusConfirmDialog = false },
            icon = { Icon(Icons.Default.VerifiedUser, contentDescription = null) },
            title = { Text("बस उपस्थिति समीक्षा पुष्टि (Confirm Bus Review)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "कक्षा $selectedClass-$selectedSection ($dateIso • $busConfirmEventCode) के बस छात्रों की उपस्थिति की समीक्षा पुष्टि दर्ज की जा रही है। इससे मूल बस रिकॉर्ड नहीं बदलेगा।",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (busCrossCheck.mismatchCount > 0) {
                        Text(
                            text = "ध्यान दें: कक्षा व बस उपस्थिति में ${busCrossCheck.mismatchCount} अंतर (discrepancy) चिन्हित हैं।",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    OutlinedTextField(
                        value = busConfirmRemarks,
                        onValueChange = { busConfirmRemarks = it },
                        label = { Text("टिप्पणी (Optional Remarks)") },
                        placeholder = { Text("उदा. सभी बस छात्रों का मिलान पूर्ण") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bus_review_confirm_remarks_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBusConfirmDialog = false
                        onConfirmBusAttendanceReviewed(
                            selectedClass,
                            selectedSection,
                            busConfirmEventCode,
                            busCrossCheck.mismatchCount,
                            busConfirmRemarks.trim()
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier.testTag("confirm_bus_review_submit_button")
                ) {
                    Text("पुष्टि दर्ज करें (Confirm)")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBusConfirmDialog = false }) {
                    Text("रद्द करें")
                }
            }
        )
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
    onOpenStudentProfile: ((Student) -> Unit)?,
    earlyDeparturesByStudentForDate: Map<String, List<StudentEarlyDepartureRecord>>,
    canRecordEarlyDeparture: Boolean,
    onMarkEarlyDeparture: (Student) -> Unit,
    onMarkStudentReturned: (Student, StudentEarlyDepartureRecord) -> Unit,
    canWhatsAppStudent: (Student) -> Boolean = { false },
    schoolNameHi: String = com.example.data.model.SCHOOL_FULL_NAME_HI,
    onShowMessage: (String) -> Unit = {}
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
                        text = if (visibleStudents.size == classStudents.size) {
                            "कक्षा $selectedClass-$selectedSection विद्यार्थी सूची (${classStudents.size})"
                        } else {
                            "कक्षा $selectedClass-$selectedSection विद्यार्थी सूची (${visibleStudents.size} / कुल ${classStudents.size})"
                        },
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
            val stuDepsToday = earlyDeparturesByStudentForDate[student.id].orEmpty()
            StudentAttendanceRow(
                student = student,
                status = currentStatus,
                enabled = canMark,
                onStatusSelected = { statusMap[student.id] = it },
                busBadge = busCrossCheck.studentBadges[student.id],
                onOpenProfile = onOpenStudentProfile?.let { cb -> { cb(student) } },
                earlyDeparturesToday = stuDepsToday,
                canRecordEarlyDeparture = canRecordEarlyDeparture,
                onMarkEarlyDeparture = { onMarkEarlyDeparture(student) },
                onMarkStudentReturned = { dep -> onMarkStudentReturned(student, dep) },
                canContactWhatsApp = canWhatsAppStudent(student),
                schoolNameHi = schoolNameHi,
                onWhatsAppMessage = onShowMessage
            )
        }
    }
}

@Composable
private fun AttendanceQuickActionsRow(
    canMark: Boolean,
    canExportMonthlyPdf: Boolean,
    hasGroupLink: Boolean,
    onOpenQrScanner: (() -> Unit)?,
    onOpenSingleAttendanceForm: () -> Unit,
    onOpenMonthlyPdf: () -> Unit,
    onShareWhatsApp: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (canMark && onOpenQrScanner != null) {
            Button(
                onClick = onOpenQrScanner,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_qr_attendance_scanner_button")
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = "QR स्कैनर खोलें",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "ID कार्ड QR स्कैन से उपस्थिति दर्ज करें (Scan QR Attendance)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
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
            if (canExportMonthlyPdf) {
                OutlinedButton(
                    onClick = onOpenMonthlyPdf,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("attendance_monthly_pdf_export_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = "मासिक उपस्थिति PDF",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "मासिक PDF",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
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
                    text = if (hasGroupLink) "WhatsApp" else "ग्रुप लिंक",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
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
private fun ClassAttendanceLockStatusCard(
    record: AttendanceRecord,
    isAdminOrPrincipal: Boolean,
    onAdminModifyClick: (() -> Unit)?
) {
    val isAdminEdited = record.resolvedLockStatus == AttendanceLockStatus.ADMIN_EDITED
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("class_attendance_lock_status_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isAdminEdited) AmberLeaveContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "लॉक्ड उपस्थिति",
                    tint = if (isAdminEdited) AmberLeave else MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isAdminEdited) {
                            "एडमिन संशोधित व लॉक्ड (Admin Edited & Locked)"
                        } else {
                            "उपस्थिति लॉक है (Attendance Locked)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val lockedBy = record.lockedByName.ifBlank { record.markedByName }.ifBlank { "स्टाफ" }
                    Text(
                        text = if (isAdminEdited && record.lastEditReason.isNotBlank()) {
                            "अंतिम संशोधन: ${record.lastEditedByName} • कारण: ${record.lastEditReason}"
                        } else if (isAdminOrPrincipal) {
                            "लॉक करने वाले: $lockedBy • प्राचार्य/एडमिन कारण दर्ज करके संशोधन कर सकते हैं।"
                        } else {
                            "लॉक करने वाले: $lockedBy • लॉक के बाद शिक्षक बदलाव नहीं कर सकते।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isAdminOrPrincipal && onAdminModifyClick != null) {
                OutlinedButton(
                    onClick = onAdminModifyClick,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_unlock_edit_class_attendance_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("कारण सहित संशोधित करें (Admin Edit with Reason)")
                }
            }
        }
    }
}

@Composable
private fun ClassTeacherBusReviewCard(
    className: String,
    section: String,
    confirmations: List<ClassTeacherBusConfirmation>,
    discrepancyCount: Int,
    isBusy: Boolean,
    onConfirmClick: (eventCode: String) -> Unit
) {
    val arrivalDone = confirmations.firstOrNull { it.attendanceEvent.equals("ARRIVAL", ignoreCase = true) }
    val departureDone = confirmations.firstOrNull { it.attendanceEvent.equals("DEPARTURE", ignoreCase = true) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("class_teacher_bus_review_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = EmeraldPresent
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "कक्षा शिक्षक बस उपस्थिति समीक्षा पुष्टि (Bus Review)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "कक्षा $className-$section की बस उपस्थिति जांचें व अलग समीक्षा पुष्टि दर्ज करें (मूल बस रिकॉर्ड सुरक्षित रहेगा)।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (arrivalDone != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPresent, modifier = Modifier.size(16.dp))
                    Text(
                        text = "आगमन (Arrival) सत्यापित: ${arrivalDone.teacherName}" +
                            if (arrivalDone.remarks.isNotBlank()) " • ${arrivalDone.remarks}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnEmeraldPresentContainer
                    )
                }
            }
            if (departureDone != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPresent, modifier = Modifier.size(16.dp))
                    Text(
                        text = "प्रस्थान (Departure) सत्यापित: ${departureDone.teacherName}" +
                            if (departureDone.remarks.isNotBlank()) " • ${departureDone.remarks}" else "",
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
                    onClick = { onConfirmClick("ARRIVAL") },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("confirm_arrival_bus_review_button")
                ) {
                    Text(
                        text = if (arrivalDone != null) "✓ आगमन पुनः पुष्टि" else "आगमन पुष्टि (Arrival)",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                OutlinedButton(
                    onClick = { onConfirmClick("DEPARTURE") },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("confirm_departure_bus_review_button")
                ) {
                    Text(
                        text = if (departureDone != null) "✓ प्रस्थान पुनः पुष्टि" else "प्रस्थान पुष्टि (Departure)",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            if (discrepancyCount > 0) {
                Text(
                    text = "नोट: मिलान में $discrepancyCount अंतर पाया गया — पुष्टि के साथ टिप्पणी दर्ज कर सकते हैं।",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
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
    isLocked: Boolean = false,
    isAdminOrPrincipal: Boolean = false,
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
                colors = if (isLocked && isAdminOrPrincipal) {
                    ButtonDefaults.buttonColors(containerColor = AmberLeave)
                } else {
                    ButtonDefaults.buttonColors()
                },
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
                    Icon(
                        imageVector = if (isLocked && isAdminOrPrincipal) Icons.Default.Edit else Icons.Default.Lock,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            isLocked && isAdminOrPrincipal -> "लॉक्ड उपस्थिति संशोधित करें (Admin Edit)"
                            isExistingRecord -> "उपस्थिति अपडेट व लॉक करें (Submit & Lock)"
                            allPreMarkedByStaff && !hasUnsavedChanges -> "स्टाफ-दर्ज उपस्थिति पुष्टि व लॉक करें"
                            preMarkedByStaffCount > 0 && remainingUnmarkedCount > 0 -> "शेष $remainingUnmarkedCount छात्र सेव व लॉक करें"
                            else -> "उपस्थिति सबमिट व लॉक करें (Submit & Lock)"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
