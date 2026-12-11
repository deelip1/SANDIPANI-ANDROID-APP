package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Lifecycle state of a student early departure event.
 *
 * CRITICAL INVARIANT: Recording an early departure NEVER alters the student's daily
 * attendance status (`PRESENT`). This status tracks only the separate departure /
 * handover / return lifecycle stored in `student_early_departures`.
 */
enum class EarlyDepartureStatus(val hindiLabel: String, val englishLabel: String) {
    LEFT_SCHOOL("अभिभावक के साथ प्रस्थान (वापस नहीं लौटे)", "Left School with Parent (Not Returned)"),
    RETURNED_TO_SCHOOL("विद्यालय वापस लौटे", "Returned to School"),
    PENDING_APPROVAL("प्राचार्य अनुमोदन लंबित", "Pending Principal Approval"),
    REJECTED("अस्वीकृत", "Rejected");

    companion object {
        fun safeValueOf(raw: String?): EarlyDepartureStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LEFT_SCHOOL
    }
}

enum class EarlyDepartureReason(
    val hindiLabel: String,
    val englishLabel: String,
    val requiresExplanation: Boolean = false
) {
    MEDICAL_EMERGENCY("चिकित्सा आपातकाल", "Medical Emergency"),
    ILLNESS("अस्वस्थता / बीमार", "Illness"),
    PARENTS_REQUEST("अभिभावक का अनुरोध", "Parent's Request"),
    FAMILY_EMERGENCY("पारिवारिक आपातकाल", "Family Emergency"),
    PERSONAL_WORK("व्यक्तिगत कार्य", "Personal Work"),
    OTHER("अन्य (विवरण अनिवार्य)", "Other", requiresExplanation = true);

    val bilingualLabel: String
        get() = "$englishLabel ($hindiLabel)"

    companion object {
        fun safeValueOf(raw: String?): EarlyDepartureReason =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PARENTS_REQUEST
    }
}

enum class CollectorRelationship(
    val hindiLabel: String,
    val englishLabel: String,
    val alwaysRequiresPrincipalApproval: Boolean = false
) {
    FATHER("पिता", "Father"),
    MOTHER("माता", "Mother"),
    AUTHORIZED_GUARDIAN("अधिकृत अभिभावक", "Authorized Guardian"),
    OTHER_AUTHORIZED("अन्य अधिकृत व्यक्ति (अनुमोदन आवश्यक)", "Other authorized person", alwaysRequiresPrincipalApproval = true);

    val bilingualLabel: String
        get() = "$englishLabel ($hindiLabel)"

    companion object {
        fun safeValueOf(raw: String?): CollectorRelationship =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: FATHER
    }
}

enum class HandoverVerificationStatus(val hindiLabel: String, val englishLabel: String) {
    VERIFIED_PARENT_LIST("सत्यापित अभिभावक / अधिकृत सूची", "Verified Parent / Authorized List"),
    PENDING_PRINCIPAL_APPROVAL("प्राचार्य सत्यापन लंबित", "Pending Principal Approval"),
    PRINCIPAL_APPROVED("प्राचार्य द्वारा अनुमोदित", "Approved by Principal"),
    PRINCIPAL_REJECTED("प्राचार्य द्वारा अस्वीकृत", "Rejected by Principal");

    companion object {
        fun safeValueOf(raw: String?): HandoverVerificationStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: VERIFIED_PARENT_LIST
    }
}

/**
 * View modes supported by the Daily Student Attendance Register digital report.
 */
enum class DailyRegisterViewMode(val hindiLabel: String, val englishLabel: String) {
    ONE_DAY_REGISTER("एक दिवसीय रजिस्टर", "One-Day Register"),
    FULL_MONTHLY_REGISTER("पूर्ण मासिक रजिस्टर", "Full Monthly Register"),
    CLASS_WISE_MONTHLY_SUMMARY("कक्षावार मासिक सारांश", "Class-wise Monthly Summary"),
    ALL_CLASS_CONSOLIDATED_MONTHLY("समस्त कक्षा समेकित मासिक रिपोर्ट", "All-Class Consolidated Monthly"),
    WING_WISE_MONTHLY_REPORT("विंगवार मासिक रिपोर्ट", "Wing-wise Monthly Report"),
    ACADEMIC_YEAR_SUMMARY("शैक्षणिक सत्र सारांश", "Academic-Year Summary");
}

/**
 * All 7 Early Departure reports required under Part 3.
 */
enum class EarlyDepartureReportType(val hindiLabel: String, val englishLabel: String) {
    DAILY_REGISTER("दैनिक अर्ली डिपार्चर रजिस्टर", "Daily Early Departure Register"),
    MONTHLY_REPORT("मासिक अर्ली डिपार्चर रिपोर्ट", "Monthly Early Departure Report"),
    CLASS_WISE("कक्षावार रिपोर्ट", "Class-wise Early Departure"),
    WING_WISE("विंगवार रिपोर्ट", "Wing-wise Early Departure"),
    STUDENT_HISTORY("विद्यार्थीवार इतिहास", "Student-wise Departure History"),
    LEFT_NOT_RETURNED("प्रस्थान किया (वापस नहीं लौटे)", "Left and Did Not Return"),
    RETURNED_AFTER_LEAVING("प्रस्थान के बाद वापस लौटे", "Returned After Leaving");
}

/**
 * Separate, auditable record of a student leaving school early with a verified parent/guardian
 * and optionally returning to school later the same day.
 *
 * Stored in Firestore collection `student_early_departures/{departureId}`.
 * NEVER modifies or overwrites the student's `PRESENT` daily attendance status.
 */
@Keep
@IgnoreExtraProperties
data class StudentEarlyDepartureRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val studentId: String = "",
    val attendanceRecordId: String = "",
    val studentName: String = "",
    val admissionNo: String = "",
    val rollNo: String = "",
    val className: String = "",
    val section: String = "",
    val dateIso: String = "",
    val eventSequence: Int = 1,
    val originalAttendanceStatus: String = AttendanceStatus.PRESENT.name,
    val originalAttendanceTimeLabel: String = "",
    val status: String = EarlyDepartureStatus.LEFT_SCHOOL.name,
    val departureTimeLabel: String = "",
    val departureTimeMillis: Long = 0L,
    val reasonCode: String = EarlyDepartureReason.PARENTS_REQUEST.name,
    val reasonDetail: String = "",
    val parentGuardianName: String = "",
    val collectorRelation: String = CollectorRelationship.FATHER.name,
    val collectorName: String = "",
    val collectorMobile: String = "",
    val remarks: String = "",
    val verificationStatus: String = HandoverVerificationStatus.VERIFIED_PARENT_LIST.name,
    val verifiedOnAuthorizedList: Boolean = false,
    val teacherConfirmedHandover: Boolean = false,
    val verificationNote: String = "",
    val requiresPrincipalApproval: Boolean = false,
    val approvedByUid: String = "",
    val approvedByName: String = "",
    val approvedAtMillis: Long = 0L,
    val approvalRemarks: String = "",
    val returned: Boolean = false,
    val returnDateIso: String = "",
    val returnTimeLabel: String = "",
    val returnTimeMillis: Long = 0L,
    val returnedByPersonName: String = "",
    val returnedByRelation: String = "",
    val returnRecordedByUid: String = "",
    val returnRecordedByName: String = "",
    val returnRemarks: String = "",
    val recordedByUid: String = "",
    val recordedByName: String = "",
    val recordedByRole: String = StaffRole.TEACHER.name,
    val lastModifiedByUid: String = "",
    val lastModifiedByName: String = "",
    val lastModificationReason: String = "",
    val auditTrail: List<Map<String, Any>> = emptyList(),
    val timezone: String = SCHOOL_TIMEZONE_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: EarlyDepartureStatus
        get() = EarlyDepartureStatus.safeValueOf(status)

    val reasonEnum: EarlyDepartureReason
        get() = EarlyDepartureReason.safeValueOf(reasonCode)

    val relationEnum: CollectorRelationship
        get() = CollectorRelationship.safeValueOf(collectorRelation)

    val verificationEnum: HandoverVerificationStatus
        get() = HandoverVerificationStatus.safeValueOf(verificationStatus)

    val isActiveOutOfSchool: Boolean
        get() = statusEnum == EarlyDepartureStatus.LEFT_SCHOOL && !returned

    val isPendingApproval: Boolean
        get() = statusEnum == EarlyDepartureStatus.PENDING_APPROVAL

    val isReturnedToday: Boolean
        get() = statusEnum == EarlyDepartureStatus.RETURNED_TO_SCHOOL || returned

    val displayReason: String
        get() = if (reasonDetail.isNotBlank()) {
            if (reasonEnum == EarlyDepartureReason.OTHER) reasonDetail else "${reasonEnum.englishLabel} – $reasonDetail"
        } else {
            reasonEnum.englishLabel
        }

    fun shortStatusBadge(): String = when (statusEnum) {
        EarlyDepartureStatus.LEFT_SCHOOL ->
            "Present – Left School with ${relationEnum.englishLabel} at ${departureTimeLabel.ifBlank { "--" }} (Not Returned Today)"
        EarlyDepartureStatus.RETURNED_TO_SCHOOL ->
            "Present – Left at ${departureTimeLabel.ifBlank { "--" }} → Returned at ${returnTimeLabel.ifBlank { "--" }}"
        EarlyDepartureStatus.PENDING_APPROVAL ->
            "Pending Principal Approval – Pickup by ${collectorName.ifBlank { relationEnum.englishLabel }}"
        EarlyDepartureStatus.REJECTED ->
            "Early Departure Request Rejected (${approvalRemarks.ifBlank { "Not Approved" }})"
    }

    fun timelineDisplay(): String {
        val startPart = if (originalAttendanceTimeLabel.isNotBlank()) {
            "Present at $originalAttendanceTimeLabel"
        } else {
            "Present"
        }
        return when (statusEnum) {
            EarlyDepartureStatus.PENDING_APPROVAL ->
                "$startPart → Handover Approval Pending (${collectorName.ifBlank { relationEnum.englishLabel }})"
            EarlyDepartureStatus.REJECTED ->
                "$startPart → Early Departure Rejected"
            EarlyDepartureStatus.LEFT_SCHOOL ->
                "$startPart → Left with ${relationEnum.englishLabel} ($collectorName) at ${departureTimeLabel.ifBlank { "--" }} (Not Returned)"
            EarlyDepartureStatus.RETURNED_TO_SCHOOL ->
                "$startPart → Left with ${relationEnum.englishLabel} at ${departureTimeLabel.ifBlank { "--" }} → Returned at ${returnTimeLabel.ifBlank { "--" }}"
        }
    }
}

/**
 * Filter state for the Daily Student Attendance Register report.
 */
data class DailyRegisterFilter(
    val viewMode: DailyRegisterViewMode = DailyRegisterViewMode.ONE_DAY_REGISTER,
    val academicYear: String = "2026-27",
    val monthNumber: Int = 1, // 1..12
    val year: Int = 2026,
    val singleDateIso: String = "",
    val startDateIso: String = "",
    val endDateIso: String = "",
    val selectedWing: SchoolWing? = null,
    val selectedClass: String = "",
    val selectedSection: String = "",
    val selectedTeacherName: String = "",
    val excludeApprovedLeaveFromDenominator: Boolean = true
)

/**
 * One row of the 17-column Daily Student Attendance Register, matching the printed
 * school register exactly. All numeric columns default to `0` (never blank).
 */
data class DailyAttendanceRegisterRow(
    val dateIso: String,
    val dateDisplay: String,
    val classAndSection: String,
    val className: String,
    val section: String,
    val wingLabel: String,
    val totalOnRoll: Int = 0,
    val admissionCount: Int = 0,
    val struckOffCount: Int = 0,
    val presentCount: Int = 0,
    val absentCount: Int = 0,
    val leaveCount: Int = 0,
    val sickCount: Int = 0,
    val approvedLeaveCount: Int = 0,
    val totalAttendanceMarked: Int = 0,
    val scStudents: Int = 0,
    val stStudents: Int = 0,
    val obcStudents: Int = 0,
    val otherCategoryStudents: Int = 0,
    val totalByCategory: Int = 0,
    val percentagePresent: Double = 0.0,
    val teacherSignatureLabel: String = "",
    val earlyDepartureCount: Int = 0,
    val earlyReturnCount: Int = 0
) {
    val categoryReconciled: Boolean
        get() = totalByCategory == (scStudents + stStudents + obcStudents + otherCategoryStudents) &&
            totalByCategory == totalOnRoll
}

data class DailyAttendanceRegisterReport(
    val schoolNameHi: String,
    val schoolNameEn: String,
    val schoolAddress: String,
    val academicYear: String,
    val monthYearLabel: String,
    val generatedOnDisplay: String,
    val scopeLabel: String,
    val wingLabel: String,
    val viewMode: DailyRegisterViewMode,
    val percentageFormulaNote: String,
    val rows: List<DailyAttendanceRegisterRow>,
    val grandTotal: DailyAttendanceRegisterRow,
    val hasAttendanceData: Boolean
)

/**
 * Live summary metrics for the Principal & Class Teacher Attendance + Early Departure dashboard card.
 */
data class EarlyDepartureDashboardSummary(
    val dateIso: String,
    val dateDisplay: String,
    val totalStudentsInScope: Int = 0,
    val presentToday: Int = 0,
    val absentToday: Int = 0,
    val approvedLeaveToday: Int = 0,
    val sickToday: Int = 0,
    val leftEarlyToday: Int = 0,
    val returnedAfterLeavingToday: Int = 0,
    val leftAndNotReturnedToday: Int = 0,
    val pendingPrincipalApprovals: Int = 0
)
