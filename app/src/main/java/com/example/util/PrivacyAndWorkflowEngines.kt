package com.example.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BusCrossRouteRequest
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.CrossRouteRequestStatus
import com.example.data.model.DakshataExamConfig
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.MarkEntryStatus
import com.example.data.model.MarksSheetStatus
import com.example.data.model.PublishedStudentResult
import com.example.data.model.SCHOOL_TIMEZONE_ID
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentBusAttendanceRecord
import com.example.data.model.StudentDailyAttendanceRecord
import com.example.data.model.StudentLeaveApplication
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Asia/Kolkata (IST) date & time helpers ensuring consistent Indian Standard Time
 * calculations across attendance dates, leave ranges, bus trips, and absence alerts.
 */
object IstDateTimeHelper {
    val istTimeZone: TimeZone
        get() = TimeZone.getTimeZone(SCHOOL_TIMEZONE_ID)

    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun isValidIsoDate(dateIso: String): Boolean {
        val clean = dateIso.trim()
        if (!ISO_DATE_REGEX.matches(clean)) return false
        return parseCalendarIst(clean) != null
    }

    fun todayIsoIst(nowMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = istTimeZone
        }
        return fmt.format(Date(nowMillis))
    }

    fun formatDateDdMmYyyyIst(dateIso: String): String {
        val cal = parseCalendarIst(dateIso) ?: return dateIso.trim()
        val fmt = SimpleDateFormat("dd-MM-yyyy", Locale.US).apply {
            timeZone = istTimeZone
        }
        return fmt.format(cal.time)
    }

    fun formatTimestampIst(millis: Long): String {
        if (millis <= 0L) return ""
        val fmt = SimpleDateFormat("dd-MM-yyyy hh:mm a 'IST'", Locale.US).apply {
            timeZone = istTimeZone
        }
        return fmt.format(Date(millis))
    }

    fun formatTime12HrIst(millis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("hh:mm a", Locale.US).apply {
            timeZone = istTimeZone
        }
        return fmt.format(Date(millis))
    }

    fun parseCalendarIst(dateIso: String): Calendar? {
        val clean = dateIso.trim()
        if (!ISO_DATE_REGEX.matches(clean)) return null
        val parts = clean.split("-")
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        return Calendar.getInstance(istTimeZone, Locale.US).apply {
            isLenient = false
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            runCatching { timeInMillis }.getOrNull() ?: return null
        }
    }

    fun isSundayIst(dateIso: String): Boolean {
        val cal = parseCalendarIst(dateIso) ?: return false
        return cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
    }

    fun isSchoolWorkingDay(dateIso: String, holidayDatesIso: Set<String> = emptySet()): Boolean {
        if (!isValidIsoDate(dateIso)) return false
        if (isSundayIst(dateIso)) return false
        val normalizedHolidays = holidayDatesIso.map { it.trim() }.toSet()
        return dateIso.trim() !in normalizedHolidays
    }
}

/**
 * Working-day breakdown for a Student Leave Application range.
 */
data class LeaveDurationBreakdown(
    val isValid: Boolean,
    val errorMessage: String = "",
    val totalCalendarDays: Int = 0,
    val workingDaysList: List<String> = emptyList(),
    val excludedSundays: List<String> = emptyList(),
    val excludedHolidays: List<String> = emptyList()
) {
    val totalWorkingDays: Int get() = workingDaysList.size
}

/**
 * Conflict-safe approval plan computed before writing `APPROVED_LEAVE` attendance records.
 */
data class LeaveApprovalPlan(
    val datesToMarkApprovedLeave: List<String>,
    val alreadyLinkedDates: List<String>,
    val conflictDetailsByDate: Map<String, String>
) {
    val conflictDates: List<String> get() = conflictDetailsByDate.keys.sorted()
    val hasConflicts: Boolean get() = conflictDetailsByDate.isNotEmpty()
}

/**
 * Pure Kotlin engine for Student Leave Applications and automatic `APPROVED_LEAVE`
 * attendance integration (excluding Sundays and configured school holidays, and NEVER
 * silently overwriting pre-existing attendance entries).
 */
object LeaveAttendanceIntegrationEngine {
    const val MAX_LEAVE_RANGE_CALENDAR_DAYS = 90

    fun computeWorkingDays(
        startDateIso: String,
        endDateIso: String,
        holidayDatesIso: Collection<String> = emptyList()
    ): LeaveDurationBreakdown {
        val startClean = startDateIso.trim()
        val endClean = endDateIso.trim()
        val startCal = IstDateTimeHelper.parseCalendarIst(startClean)
            ?: return LeaveDurationBreakdown(
                isValid = false,
                errorMessage = "प्रारंभ दिनांक अमान्य है (YYYY-MM-DD आवश्यक)।"
            )
        val endCal = IstDateTimeHelper.parseCalendarIst(endClean)
            ?: return LeaveDurationBreakdown(
                isValid = false,
                errorMessage = "अंतिम दिनांक अमान्य है (YYYY-MM-DD आवश्यक)।"
            )
        if (endCal.before(startCal)) {
            return LeaveDurationBreakdown(
                isValid = false,
                errorMessage = "अंतिम दिनांक प्रारंभ दिनांक से पहले नहीं हो सकती।"
            )
        }

        val holidaySet = holidayDatesIso.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        val working = mutableListOf<String>()
        val sundays = mutableListOf<String>()
        val holidays = mutableListOf<String>()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = IstDateTimeHelper.istTimeZone
        }

        val cursor = startCal.clone() as Calendar
        var calendarCount = 0
        while (!cursor.after(endCal)) {
            calendarCount++
            if (calendarCount > MAX_LEAVE_RANGE_CALENDAR_DAYS) {
                return LeaveDurationBreakdown(
                    isValid = false,
                    errorMessage = "एक आवेदन में अधिकतम $MAX_LEAVE_RANGE_CALENDAR_DAYS दिन का अवकाश मान्य है।"
                )
            }
            val iso = fmt.format(cursor.time)
            when {
                cursor.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY -> sundays.add(iso)
                iso in holidaySet -> holidays.add(iso)
                else -> working.add(iso)
            }
            cursor.add(Calendar.DAY_OF_MONTH, 1)
        }

        if (working.isEmpty()) {
            return LeaveDurationBreakdown(
                isValid = false,
                errorMessage = "चुनी गई तिथियों में कोई कार्यदिवस (रविवार/अवकाश को छोड़कर) नहीं है।",
                totalCalendarDays = calendarCount,
                workingDaysList = emptyList(),
                excludedSundays = sundays,
                excludedHolidays = holidays
            )
        }

        return LeaveDurationBreakdown(
            isValid = true,
            totalCalendarDays = calendarCount,
            workingDaysList = working,
            excludedSundays = sundays,
            excludedHolidays = holidays
        )
    }

    /**
     * Evaluates each applicable school working day in [leave] against existing class-wide
     * attendance records and per-student daily attendance mirrors.
     *
     * Rules:
     * - If the date is ALREADY marked `APPROVED_LEAVE` linked to THIS `leave.id`, treat as deduplicated.
     * - If ANY attendance entry (`PRESENT`, `ABSENT`, `LEAVE`, or `APPROVED_LEAVE` from another leave)
     *   already exists for the student on that date, DO NOT silently overwrite — flag a conflict for review!
     * - Otherwise include the date in [LeaveApprovalPlan.datesToMarkApprovedLeave].
     */
    fun evaluateLeaveApprovalPlan(
        leave: StudentLeaveApplication,
        existingClassRecordsByDate: Map<String, AttendanceRecord>,
        existingStudentDailyByDate: Map<String, StudentDailyAttendanceRecord> = emptyMap(),
        holidayDatesIso: Collection<String> = emptyList()
    ): LeaveApprovalPlan {
        val targetWorkingDays = if (leave.workingDaysList.isNotEmpty()) {
            leave.workingDaysList
                .filter { IstDateTimeHelper.isSchoolWorkingDay(it, holidayDatesIso.toSet()) }
                .distinct()
                .sorted()
        } else {
            computeWorkingDays(leave.startDateIso, leave.endDateIso, holidayDatesIso).workingDaysList
        }

        val toMark = mutableListOf<String>()
        val alreadyLinked = mutableListOf<String>()
        val conflicts = linkedMapOf<String, String>()

        targetWorkingDays.forEach { dateIso ->
            val dailyMirror = existingStudentDailyByDate[dateIso]
            val classRec = existingClassRecordsByDate[dateIso]
            val rawClassStatus = classRec?.entries?.get(leave.studentId)?.trim().orEmpty()

            if (dailyMirror != null &&
                dailyMirror.statusEnum == AttendanceStatus.APPROVED_LEAVE &&
                dailyMirror.leaveApplicationId == leave.id &&
                leave.id.isNotBlank()
            ) {
                alreadyLinked.add(dateIso)
                return@forEach
            }

            if (rawClassStatus.isNotBlank()) {
                val existingEnum = AttendanceStatus.safeValueOf(rawClassStatus)
                if (existingEnum == AttendanceStatus.APPROVED_LEAVE &&
                    dailyMirror?.leaveApplicationId == leave.id &&
                    leave.id.isNotBlank()
                ) {
                    alreadyLinked.add(dateIso)
                } else {
                    val markerInfo = classRec?.markedByName?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    conflicts[dateIso] =
                        "पहले से '${existingEnum.hindiLabel} (${existingEnum.englishLabel})' दर्ज है$markerInfo — स्वचालित ओवरराइट रोका गया।"
                }
            } else if (dailyMirror != null && dailyMirror.status.isNotBlank()) {
                val existingEnum = dailyMirror.statusEnum
                conflicts[dateIso] =
                    "पहले से '${existingEnum.hindiLabel} (${existingEnum.englishLabel})' दर्ज है (${dailyMirror.markedByName}) — स्वचालित ओवरराइट रोका गया।"
            } else {
                toMark.add(dateIso)
            }
        }

        return LeaveApprovalPlan(
            datesToMarkApprovedLeave = toMark,
            alreadyLinkedDates = alreadyLinked,
            conflictDetailsByDate = conflicts
        )
    }

    fun applyApprovedLeaveToEntries(
        existingEntries: Map<String, String>,
        studentId: String
    ): Map<String, String> = existingEntries.toMutableMap().apply {
        put(studentId.trim(), AttendanceStatus.APPROVED_LEAVE.name)
    }

    /**
     * Reverts a student's `APPROVED_LEAVE` entry when an approved leave is cancelled via authorized
     * workflow, without touching `PRESENT` or `ABSENT` entries.
     */
    fun revertApprovedLeaveFromEntries(
        existingEntries: Map<String, String>,
        studentId: String
    ): Map<String, String> {
        val key = studentId.trim()
        val current = existingEntries[key]
        if (current != AttendanceStatus.APPROVED_LEAVE.name) return existingEntries
        return existingEntries.toMutableMap().apply { remove(key) }
    }

    fun buildStudentDailyDocId(ownerId: String, studentId: String, dateIso: String): String =
        "${ownerId.trim()}_${studentId.trim()}_${dateIso.trim()}"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(120)
}

enum class AbsenceNotificationAction {
    CREATE_OR_KEEP_ABSENCE_ALERT,
    EMIT_CORRECTION_AND_SUPERSEDE,
    NO_ACTION
}

/**
 * Pure Kotlin engine for Automatic Absence Notifications (Asia/Kolkata):
 * - Emits exact parent/student message when marked `ABSENT` on a school working day.
 * - Deduplicates via deterministic doc ID `abs_{ownerId}_{studentId}_{dateIso}`.
 * - NEVER sends absence alert for `APPROVED_LEAVE`.
 * - Supersedes & emits correction alert if `ABSENT` is later corrected to `PRESENT` or `APPROVED_LEAVE`.
 */
object AbsenceNotificationEngine {
    fun absenceAlertDocId(ownerId: String, studentId: String, dateIso: String): String =
        "abs_${ownerId.trim()}_${studentId.trim()}_${dateIso.trim()}"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(120)

    fun absenceCorrectionDocId(ownerId: String, studentId: String, dateIso: String): String =
        "abscorr_${ownerId.trim()}_${studentId.trim()}_${dateIso.trim()}"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(120)

    fun buildOfficialAbsenceMessage(
        studentName: String,
        className: String,
        section: String,
        dateIso: String
    ): String {
        val classLabel = if (section.isNotBlank()) "${className.trim()}-${section.trim()}" else className.trim()
        val dateDisplay = IstDateTimeHelper.formatDateDdMmYyyyIst(dateIso)
        return "Dear Parent, your child ${studentName.trim()} of Class $classLabel has been marked ABSENT on $dateDisplay. If your child is on leave, please submit a leave application through the school application."
    }

    fun buildCorrectionMessage(
        studentName: String,
        className: String,
        section: String,
        dateIso: String,
        correctedStatus: AttendanceStatus
    ): String {
        val classLabel = if (section.isNotBlank()) "${className.trim()}-${section.trim()}" else className.trim()
        val dateDisplay = IstDateTimeHelper.formatDateDdMmYyyyIst(dateIso)
        return "Attendance Update: ${studentName.trim()} (Class $classLabel) attendance for $dateDisplay has been corrected from ABSENT to ${correctedStatus.englishLabel} (${correctedStatus.hindiLabel})."
    }

    fun evaluateTransition(
        previousStatus: AttendanceStatus?,
        newStatus: AttendanceStatus,
        dateIso: String,
        holidayDatesIso: Set<String> = emptySet()
    ): AbsenceNotificationAction {
        if (newStatus == AttendanceStatus.ABSENT) {
            // Only notify on school working days (excluding Sundays & configured holidays)
            if (!IstDateTimeHelper.isSchoolWorkingDay(dateIso, holidayDatesIso)) {
                return AbsenceNotificationAction.NO_ACTION
            }
            return AbsenceNotificationAction.CREATE_OR_KEEP_ABSENCE_ALERT
        }
        // Never send absence alerts for APPROVED_LEAVE or PRESENT; if correcting a prior ABSENT, emit correction!
        if (previousStatus == AttendanceStatus.ABSENT &&
            (newStatus == AttendanceStatus.PRESENT || newStatus == AttendanceStatus.APPROVED_LEAVE)
        ) {
            return AbsenceNotificationAction.EMIT_CORRECTION_AND_SUPERSEDE
        }
        return AbsenceNotificationAction.NO_ACTION
    }
}

data class BusDuplicateCheckResult(
    val hasConflict: Boolean,
    val allowOverwrite: Boolean,
    val provenanceSummary: String = "",
    val existingRecord: StudentBusAttendanceRecord? = null
)

/**
 * Pure Kotlin engine for Bus Route-Based Attendance authorization, Special Cross-Route
 * Single-Trip Approval lifecycle, and Duplicate/Overwrite prevention.
 */
object BusCrossRouteAndDuplicateEngine {
    const val MIN_CROSS_ROUTE_REASON_LENGTH = 5

    fun buildStudentBusDocId(
        ownerId: String,
        studentId: String,
        dateIso: String,
        eventCode: String
    ): String {
        val cleanEvent = if (eventCode.equals("DEPARTURE", ignoreCase = true)) "DEPARTURE" else "ARRIVAL"
        return "${ownerId.trim()}_${studentId.trim()}_${dateIso.trim()}_$cleanEvent"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(120)
    }

    fun validateCrossRouteRequestInput(
        student: Student?,
        requestedRoute: BusRoute?,
        dateIso: String,
        reason: String
    ): String? {
        if (student == null || student.id.isBlank()) return "कृपया विद्यार्थी चुनें। (Select a student.)"
        if (requestedRoute == null || requestedRoute.routeNo.isBlank()) return "कृपया अपना अधिकृत बस रूट चुनें।"
        if (!IstDateTimeHelper.isValidIsoDate(dateIso)) return "अमान्य दिनांक प्रारूप।"
        if (student.busRouteNo.trim().equals(requestedRoute.routeNo.trim(), ignoreCase = true)) {
            return "यह विद्यार्थी पहले से इसी बस रूट (${requestedRoute.routeNo}) पर आवंटित है।"
        }
        return validateRequestReason(reason)
    }

    fun validateRequestReason(reason: String): String? {
        if (reason.trim().length < MIN_CROSS_ROUTE_REASON_LENGTH) {
            return "अन्य रूट की बस उपयोग करने का स्पष्ट कारण दर्ज करना अनिवार्य है (कम से कम $MIN_CROSS_ROUTE_REASON_LENGTH अक्षर)।"
        }
        return null
    }

    fun findActiveApprovedRequest(
        requests: List<BusCrossRouteRequest>,
        studentId: String,
        routeId: String,
        routeNo: String,
        tripType: BusTripType,
        dateIso: String
    ): BusCrossRouteRequest? = requests.firstOrNull { req ->
        req.studentId == studentId &&
            req.isUsableForTrip(
                routeId = routeId,
                routeNo = routeNo,
                targetTrip = tripType,
                targetDateIso = dateIso
            )
    }

    fun isStudentAuthorizedForRouteOrCrossRoute(
        student: Student,
        route: BusRoute,
        tripType: BusTripType,
        dateIso: String,
        approvedCrossRouteRequests: List<BusCrossRouteRequest>
    ): Boolean {
        if (student.busRouteNo.trim().equals(route.routeNo.trim(), ignoreCase = true)) return true
        return findActiveApprovedRequest(
            requests = approvedCrossRouteRequests,
            studentId = student.id,
            routeId = route.id,
            routeNo = route.routeNo,
            tripType = tripType,
            dateIso = dateIso
        ) != null
    }

    /**
     * Checks whether a student already has bus attendance recorded for the same date & trip event.
     * Prevents duplicate marking or unauthorized overwriting by another driver/conductor while
     * surfacing complete provenance (marker name, role, bus/route, date, time, reason).
     */
    fun checkExistingBusAttendanceConflict(
        existingRecord: StudentBusAttendanceRecord?,
        targetRouteId: String,
        targetRouteNo: String,
        actorRole: StaffRole
    ): BusDuplicateCheckResult {
        if (existingRecord == null) {
            return BusDuplicateCheckResult(hasConflict = false, allowOverwrite = true)
        }
        val roleLabel = StaffRole.safeValueOf(existingRecord.markedByRole).hindiLabel
        val dateDisplay = IstDateTimeHelper.formatDateDdMmYyyyIst(existingRecord.dateIso)
        val timeDisplay = existingRecord.markedTimeLabel.ifBlank {
            IstDateTimeHelper.formatTime12HrIst(existingRecord.markedAtMillis)
        }
        val reasonSuffix = existingRecord.reason.takeIf { it.isNotBlank() }?.let { " | कारण: $it" }.orEmpty()
        val provenance = "उपस्थिति पहले से दर्ज: ${existingRecord.markedByName} ($roleLabel) • बस ${existingRecord.busNumber} (${existingRecord.busRouteNo}) • $dateDisplay $timeDisplay • स्थिति: ${existingRecord.boardingStatusEnum.hindiLabel}$reasonSuffix"

        val sameRoute = (existingRecord.busRouteId.isNotBlank() && existingRecord.busRouteId == targetRouteId) ||
            (existingRecord.busRouteNo.isNotBlank() && existingRecord.busRouteNo.equals(targetRouteNo, ignoreCase = true))

        // Only Principal/Admin can overwrite an already-recorded bus attendance (with mandatory audit reason).
        // Non-admin drivers/conductors can NEVER overwrite attendance marked on another route or already recorded.
        val allowOverwrite = actorRole.isAdminOrPrincipal
        return BusDuplicateCheckResult(
            hasConflict = true,
            allowOverwrite = allowOverwrite && sameRoute || actorRole.isAdminOrPrincipal,
            provenanceSummary = provenance,
            existingRecord = existingRecord
        )
    }
}

/**
 * Pure Kotlin engine for Examination Result Approval & Publication Workflow:
 * - Teachers can enter/edit/submit ONLY for their assigned class-section & subject.
 * - Teachers can NEVER approve, reject, return, publish, or lock marks sheets.
 * - Students & Parents see ONLY `PUBLISHED` results (never DRAFT/SUBMITTED/APPROVED/REJECTED/RETURNED).
 * - Post-publication edits preserve version numbers and immutable correction history.
 */
object ExamResultApprovalEngine {
    fun canTeacherEnterMarks(
        role: StaffRole,
        assignedClassSections: Set<String>,
        assignedSubjects: Set<String>,
        className: String,
        section: String,
        subjectName: String
    ): Boolean {
        if (role.isAdminOrPrincipal) return true
        if (role.isStudentOrParent || role.isTransportStaff) return false
        val key = "${className.trim().uppercase(Locale.ROOT)}_${section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)}"
        val altKey = "${className.trim().uppercase(Locale.ROOT)}-${section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)}"
        val classAllowed = assignedClassSections.isEmpty() ||
            assignedClassSections.any { it.equals(key, ignoreCase = true) || it.equals(altKey, ignoreCase = true) }
        val subjectAllowed = assignedSubjects.isEmpty() ||
            assignedSubjects.any { it.trim().equals(subjectName.trim(), ignoreCase = true) }
        return classAllowed && subjectAllowed
    }

    fun canRoleTransitionSheet(role: StaffRole, targetStatus: MarksSheetStatus): Boolean {
        if (role.isAdminOrPrincipal) return true
        if (role.isStudentOrParent || role.isTransportStaff) return false
        return targetStatus == MarksSheetStatus.DRAFT || targetStatus == MarksSheetStatus.SUBMITTED
    }

    fun isResultVisibleToStudentOrParent(status: MarksSheetStatus): Boolean =
        status == MarksSheetStatus.PUBLISHED

    fun buildPublishedResultDocId(
        ownerId: String,
        examId: String,
        subjectName: String,
        studentId: String
    ): String = "${ownerId.trim()}_${examId.trim()}_${subjectName.trim()}_${studentId.trim()}"
        .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        .take(120)

    fun buildPublishedResultsForSheet(
        ownerId: String,
        sheet: DakshataMarksSheet,
        studentsById: Map<String, Student>,
        examConfig: DakshataExamConfig,
        publisherUid: String,
        publisherName: String,
        publishedAtMillis: Long,
        nextVersionNumber: Int,
        correctionNote: String = ""
    ): List<PublishedStudentResult> {
        val gradeBands = examConfig.resolvedGradeBands
        return sheet.entries.map { (studentId, rawCell) ->
            val cell = com.example.data.model.StudentMarkCell.fromMap(rawCell)
            val student = studentsById[studentId]
            val marksVal = cell.marks ?: 0.0
            val pct = if (sheet.maxMarks > 0.0 && cell.status == MarkEntryStatus.PRESENT) {
                ((marksVal / sheet.maxMarks) * 100.0).coerceIn(0.0, 100.0)
            } else 0.0
            val grade = if (cell.status == MarkEntryStatus.PRESENT) {
                gradeBands.firstOrNull { pct >= it.minPercent && pct <= it.maxPercent }?.grade
                    ?: gradeBands.lastOrNull()?.grade.orEmpty()
            } else {
                cell.status.name
            }
            val historyEntry: List<Map<String, Any>> = if (correctionNote.isNotBlank() && nextVersionNumber > 1) {
                listOf(
                    mapOf(
                        "version" to nextVersionNumber,
                        "marksObtained" to marksVal,
                        "status" to cell.status.name,
                        "correctedByUid" to publisherUid,
                        "correctedByName" to publisherName,
                        "reason" to correctionNote.take(300),
                        "timestampMillis" to publishedAtMillis
                    )
                )
            } else emptyList()

            PublishedStudentResult(
                id = buildPublishedResultDocId(ownerId, sheet.examId, sheet.subjectName, studentId),
                ownerId = ownerId.trim(),
                academicSession = sheet.academicSession.ifBlank { "2026-27" },
                examId = sheet.examId,
                examName = sheet.examName,
                examType = sheet.examType,
                sheetId = sheet.id,
                studentId = studentId,
                studentName = student?.name.orEmpty(),
                admissionNo = student?.scholarNo.orEmpty(),
                className = sheet.className,
                section = sheet.section,
                subjectName = sheet.subjectName,
                markStatus = cell.status.name,
                marksObtained = marksVal,
                maxMarks = sheet.maxMarks,
                passingMarks = sheet.passingMarks,
                percentage = pct,
                grade = grade,
                remark = cell.remark,
                published = true,
                versionNumber = nextVersionNumber,
                approvedByUid = sheet.reviewedByUid.ifBlank { publisherUid },
                approvedByName = sheet.reviewedByName.ifBlank { publisherName },
                publishedByUid = publisherUid,
                publishedByName = publisherName,
                publishedAtMillis = publishedAtMillis,
                correctionHistory = historyEntry
            )
        }
    }
}
