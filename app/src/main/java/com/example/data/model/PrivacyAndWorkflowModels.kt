package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val SCHOOL_TIMEZONE_ID = "Asia/Kolkata"

/**
 * Per-student daily classroom attendance mirror stored in
 * `student_attendance_records/{ownerId}_{studentId}_{dateIso}`.
 *
 * Enforces 100% database-level privacy: Parents and Students can ONLY read records
 * where `studentId` belongs to their verified `linkedStudentIds`, and are strictly
 * denied access to class-wide `attendance_records` documents containing classmates.
 */
@Keep
@IgnoreExtraProperties
data class StudentDailyAttendanceRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "",
    val section: String = "",
    val dateIso: String = "",
    val status: String = AttendanceStatus.PRESENT.name,
    val leaveApplicationId: String = "",
    val markedByUid: String = "",
    val markedByName: String = "",
    val markedByRole: String = StaffRole.TEACHER.name,
    val markedAtMillis: Long = 0L,
    val remark: String = "",
    val timezone: String = SCHOOL_TIMEZONE_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: AttendanceStatus
        get() = AttendanceStatus.safeValueOf(status)
}

/**
 * Per-student bus trip attendance record stored in
 * `student_bus_attendance_records/{ownerId}_{studentId}_{dateIso}_{eventCode}`.
 *
 * Serves two critical security & operational roles:
 * 1) Parents and Students read ONLY their own verified linked child's bus attendance.
 * 2) Drivers & Conductors check whether a student was already marked on any route/trip,
 *    preventing duplicate attendance and unauthorized overwriting, while surfacing exact
 *    provenance (who marked it, role, bus/route, date, time, reason).
 */
@Keep
@IgnoreExtraProperties
data class StudentBusAttendanceRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "",
    val section: String = "",
    val dateIso: String = "",
    val tripType: String = BusTripType.MORNING_PICKUP.name,
    val eventCode: String = "ARRIVAL",
    val status: String = BusBoardingStatus.BOARDED.name,
    val busRouteId: String = "",
    val busRouteNo: String = "",
    val busNumber: String = "",
    val markedByUid: String = "",
    val markedByName: String = "",
    val markedByRole: String = StaffRole.DRIVER.name,
    val markedAtMillis: Long = 0L,
    val markedTimeLabel: String = "",
    val reason: String = "",
    val crossRoute: Boolean = false,
    val crossRouteRequestId: String = "",
    val correctedByUid: String = "",
    val correctedByName: String = "",
    val correctionReason: String = "",
    val timezone: String = SCHOOL_TIMEZONE_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val boardingStatusEnum: BusBoardingStatus
        get() = BusBoardingStatus.safeValueOf(status)

    val tripTypeEnum: BusTripType
        get() = BusTripType.safeValueOf(tripType)
}

enum class CrossRouteRequestStatus(val hindiLabel: String, val englishLabel: String) {
    PENDING("अनुमोदन लंबित", "Pending Approval"),
    APPROVED("स्वीकृत (एकल यात्रा)", "Approved (Single Trip)"),
    REJECTED("अस्वीकृत", "Rejected"),
    USED("उपयोग पूर्ण (समाप्त)", "Used (Completed)"),
    EXPIRED("अवधि समाप्त", "Expired");

    companion object {
        fun safeValueOf(raw: String?): CrossRouteRequestStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

/**
 * Special cross-route bus attendance authorization request stored in
 * `bus_cross_route_requests/{requestId}`.
 *
 * Drivers/Conductors submit a request with a mandatory reason when a student must
 * travel on another bus route due to emergency or missed bus. Attendance CANNOT be
 * marked until Principal/Admin approves, and approval expires automatically after
 * that single trip (`USED`) or once the date passes (`EXPIRED`).
 */
@Keep
@IgnoreExtraProperties
data class BusCrossRouteRequest(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val studentId: String = "",
    val studentName: String = "",
    val admissionNo: String = "",
    val className: String = "",
    val section: String = "",
    val assignedBusRouteNo: String = "",
    val requestedBusRouteId: String = "",
    val requestedBusRouteNo: String = "",
    val requestedBusNumber: String = "",
    val tripType: String = BusTripType.MORNING_PICKUP.name,
    val dateIso: String = "",
    val reason: String = "",
    val requestedByUid: String = "",
    val requestedByName: String = "",
    val requestedByRole: String = StaffRole.DRIVER.name,
    val requestedAtMillis: Long = 0L,
    val status: String = CrossRouteRequestStatus.PENDING.name,
    val reviewedByUid: String = "",
    val reviewedByName: String = "",
    val reviewedAtMillis: Long = 0L,
    val reviewerRemarks: String = "",
    val usedAtMillis: Long = 0L,
    val usedAttendanceDocId: String = "",
    val timezone: String = SCHOOL_TIMEZONE_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: CrossRouteRequestStatus
        get() = CrossRouteRequestStatus.safeValueOf(status)

    val tripTypeEnum: BusTripType
        get() = BusTripType.safeValueOf(tripType)

    fun effectiveStatusForDate(todayIst: String): CrossRouteRequestStatus {
        val base = statusEnum
        return if ((base == CrossRouteRequestStatus.APPROVED || base == CrossRouteRequestStatus.PENDING) &&
            dateIso.isNotBlank() && dateIso < todayIst
        ) {
            CrossRouteRequestStatus.EXPIRED
        } else base
    }

    fun isUsableForTrip(routeId: String, routeNo: String, targetTrip: BusTripType, targetDateIso: String): Boolean {
        if (statusEnum != CrossRouteRequestStatus.APPROVED) return false
        if (usedAtMillis > 0L) return false
        if (dateIso != targetDateIso) return false
        if (tripTypeEnum != targetTrip) return false
        return (requestedBusRouteId.isNotBlank() && requestedBusRouteId == routeId) ||
            (requestedBusRouteNo.isNotBlank() && requestedBusRouteNo.equals(routeNo, ignoreCase = true))
    }
}

/**
 * Per-student published examination result projection stored in
 * `published_student_results/{ownerId}_{examId}_{studentId}`.
 *
 * Written EXCLUSIVELY by Principal/Admin upon official publication (`PUBLISHED`).
 * Students and Parents ONLY read this collection (with `published == true` and verified
 * `linkedStudentIds` check) — never raw `dakshata_marks_sheets`.
 */
@Keep
@IgnoreExtraProperties
data class PublishedStudentResult(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val examId: String = "",
    val examName: String = "",
    val examType: String = DakshataExamType.UNIT_TEST.name,
    val sheetId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val admissionNo: String = "",
    val className: String = "",
    val section: String = "",
    val subjectName: String = "",
    val markStatus: String = MarkEntryStatus.PRESENT.name,
    val marksObtained: Double = 0.0,
    val maxMarks: Double = 100.0,
    val passingMarks: Double = 33.0,
    val percentage: Double = 0.0,
    val grade: String = "",
    val remark: String = "",
    val published: Boolean = true,
    val versionNumber: Int = 1,
    val approvedByUid: String = "",
    val approvedByName: String = "",
    val publishedByUid: String = "",
    val publishedByName: String = "",
    val publishedAtMillis: Long = 0L,
    val correctionHistory: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val markStatusEnum: MarkEntryStatus
        get() = MarkEntryStatus.safeValueOf(markStatus)

    val examTypeEnum: DakshataExamType
        get() = DakshataExamType.safeValueOf(examType)

    val isPassing: Boolean
        get() = markStatusEnum == MarkEntryStatus.EX ||
            (markStatusEnum == MarkEntryStatus.PRESENT && marksObtained >= passingMarks)
}

enum class LeaveApplicationStatus(val hindiLabel: String, val englishLabel: String) {
    PENDING("लंबित (Pending)", "Pending"),
    APPROVED("स्वीकृत (Approved)", "Approved"),
    REJECTED("अस्वीकृत (Rejected)", "Rejected"),
    CANCELLED("रद्द (Cancelled)", "Cancelled");

    companion object {
        fun safeValueOf(raw: String?): LeaveApplicationStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

/**
 * Student Leave Application stored in `student_leave_applications/{leaveId}`.
 *
 * Submitted by a Student (for self) or verified Parent (for linked child), reviewed
 * by the assigned Class Teacher / active Substitute (or Principal/Admin), and
 * automatically integrated with `APPROVED_LEAVE` working-day attendance without
 * silently overwriting existing attendance entries.
 */
@Keep
@IgnoreExtraProperties
data class StudentLeaveApplication(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val studentId: String = "",
    val studentName: String = "",
    val admissionNo: String = "",
    val className: String = "",
    val section: String = "",
    val applicantUid: String = "",
    val applicantName: String = "",
    val applicantRole: String = StaffRole.PARENT.name,
    val startDateIso: String = "",
    val endDateIso: String = "",
    val totalCalendarDays: Int = 1,
    val workingDaysList: List<String> = emptyList(),
    val totalWorkingDays: Int = 1,
    val reason: String = "",
    val attachmentName: String = "",
    val attachmentMimeType: String = "",
    val attachmentBase64: String = "",
    val submittedAtMillis: Long = 0L,
    val submittedDateTimeIst: String = "",
    val status: String = LeaveApplicationStatus.PENDING.name,
    val assignedClassTeacherUid: String = "",
    val assignedClassTeacherName: String = "",
    val reviewedByUid: String = "",
    val reviewedByName: String = "",
    val reviewedByRole: String = "",
    val reviewedAtMillis: Long = 0L,
    val reviewerRemarks: String = "",
    val generatedAttendanceIds: List<String> = emptyList(),
    val conflictDates: List<String> = emptyList(),
    val conflictDetails: Map<String, String> = emptyMap(),
    val auditHistory: List<Map<String, Any>> = emptyList(),
    val timezone: String = SCHOOL_TIMEZONE_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: LeaveApplicationStatus
        get() = LeaveApplicationStatus.safeValueOf(status)

    val hasAttendanceConflicts: Boolean
        get() = conflictDates.isNotEmpty()
}

enum class FamilyNotificationType(val hindiLabel: String, val englishLabel: String) {
    ABSENCE_ALERT("अनुपस्थिति सूचना", "Absence Alert"),
    ABSENCE_CORRECTED("उपस्थिति सुधार सूचना", "Attendance Corrected"),
    LEAVE_APPROVED("अवकाश स्वीकृत", "Leave Approved"),
    LEAVE_REJECTED("अवकाश अस्वीकृत", "Leave Rejected"),
    LEAVE_CANCELLED("अवकाश रद्द", "Leave Cancelled"),
    RESULT_PUBLISHED("परीक्षा परिणाम प्रकाशित", "Result Published"),
    CROSS_ROUTE_UPDATE("बस यात्रा अपडेट", "Bus Route Update"),
    EARLY_DEPARTURE("अभिभावक के साथ प्रस्थान", "Early Departure with Parent"),
    EARLY_RETURN("विद्यालय वापसी सूचना", "Returned to School");

    companion object {
        fun safeValueOf(raw: String?): FamilyNotificationType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ABSENCE_ALERT
    }
}

/**
 * Persistent student/parent notification stored in `student_family_notifications/{notifId}`.
 *
 * Strictly scoped to verified `studentId` and `recipientUids` (linked parent UIDs +
 * student auth UID). Absence alerts use deterministic IDs (`abs_{ownerId}_{studentId}_{dateIso}`)
 * to prevent duplicate notifications for the same student and date.
 */
@Keep
@IgnoreExtraProperties
data class StudentFamilyNotification(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "",
    val section: String = "",
    val dateIso: String = "",
    val eventType: String = FamilyNotificationType.ABSENCE_ALERT.name,
    val title: String = "",
    val message: String = "",
    val attendanceStatus: String = "",
    val supersededStatus: String = "",
    val recipientUids: List<String> = emptyList(),
    val readByUids: List<String> = emptyList(),
    val timezone: String = SCHOOL_TIMEZONE_ID,
    val dateTimeIst: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: FamilyNotificationType
        get() = FamilyNotificationType.safeValueOf(eventType)

    fun isReadBy(uid: String): Boolean = uid.isNotBlank() && uid in readByUids
}
