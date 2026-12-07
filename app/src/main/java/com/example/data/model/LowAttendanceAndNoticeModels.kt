package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Configurable school attendance policy thresholds & denominator rules
 * (managed by Super Admin / Principal in SchoolSettings).
 */
data class AttendancePolicyConfig(
    val lowThresholdPercent: Double = 70.0,
    val watchThresholdPercent: Double = 80.0,
    val goodThresholdPercent: Double = 90.0,
    val excludeApprovedLeaveFromDenominator: Boolean = false,
    val holidayDatesIso: Set<String> = emptySet(),
    val noticeFollowUpCooldownDays: Int = 7
) {
    companion object {
        fun fromSettings(settings: SchoolSettings): AttendancePolicyConfig = AttendancePolicyConfig(
            lowThresholdPercent = settings.lowAttendanceThresholdPercent.coerceIn(1.0, 99.0),
            watchThresholdPercent = settings.watchAttendanceThresholdPercent
                .coerceIn(settings.lowAttendanceThresholdPercent + 1.0, 99.0),
            goodThresholdPercent = settings.goodAttendanceThresholdPercent
                .coerceIn(settings.watchAttendanceThresholdPercent + 1.0, 100.0),
            excludeApprovedLeaveFromDenominator = settings.excludeApprovedLeaveFromDenominator,
            holidayDatesIso = settings.holidayDatesIso.map { it.trim() }.filter { it.isNotBlank() }.toSet(),
            noticeFollowUpCooldownDays = settings.noticeFollowUpCooldownDays.coerceIn(0, 90)
        )
    }
}

enum class AttendanceBand(
    val labelEn: String,
    val labelHi: String,
    val shortBadge: String
) {
    EXCELLENT("Excellent (90%+)", "उत्कृष्ट (90%+)", "90%+"),
    GOOD("Good (80–89.99%)", "अच्छा (80–89.99%)", "80-89%"),
    SATISFACTORY_WATCH("Satisfactory / Watch (70–79.99%)", "संतोषजनक / निगरानी (70–79.99%)", "70-79%"),
    LOW_NOTICE_REQUIRED("Low Attendance – Notice Required", "न्यून उपस्थिति – सूचना आवश्यक", "<70%"),
    NOT_ENOUGH_DATA("Not Marked Yet", "उपस्थिति दर्ज नहीं", "N/A")
}

enum class AttendanceNoticeStatus(
    val labelEn: String,
    val labelHi: String
) {
    NOTICE_REQUIRED("Notice Required", "सूचना आवश्यक"),
    DRAFT("Draft", "प्रारूप (Draft)"),
    GENERATED("Generated", "निर्मित (Generated)"),
    APPROVED("Approved", "स्वीकृत (Approved)"),
    ISSUED("Issued", "जारी (Issued)"),
    SHARED_WITH_PARENT("Shared with Parent", "अभिभावक को प्रेषित"),
    ACKNOWLEDGED("Acknowledged", "अभिभावक द्वारा प्राप्त"),
    RESOLVED("Resolved", "निराकृत (Resolved)");

    val isActiveNotice: Boolean
        get() = this in setOf(DRAFT, GENERATED, APPROVED, ISSUED, SHARED_WITH_PARENT, ACKNOWLEDGED)

    val isPendingAction: Boolean
        get() = this in setOf(NOTICE_REQUIRED, DRAFT, GENERATED, APPROVED)

    companion object {
        fun safeValueOf(raw: String?): AttendanceNoticeStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: DRAFT
    }
}

enum class NoticeLanguage(val labelEn: String, val labelHi: String) {
    HINDI("Hindi", "हिन्दी"),
    ENGLISH("English", "English"),
    BILINGUAL("Bilingual", "द्विभाषी (हिन्दी + Eng)");

    companion object {
        fun safeValueOf(raw: String?): NoticeLanguage =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: BILINGUAL
    }
}

/**
 * Firestore document in `/attendance_notices/{noticeId}`.
 * Matches `isValidAttendanceNotice` in `firestore.rules`.
 */
@Keep
@IgnoreExtraProperties
data class StudentAttendanceNotice(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val noticeNumber: String = "",
    val studentId: String = "",
    val scholarNo: String = "",
    val rollNo: String = "",
    val studentName: String = "",
    val guardianName: String = "",
    val guardianMobile: String = "",
    val className: String = "",
    val section: String = "",
    val academicSession: String = "2026-27",
    val noticeDateIso: String = "",
    val periodStartIso: String = "",
    val periodEndIso: String = "",
    val workingDays: Int = 0,
    val presentDays: Int = 0,
    val absentDays: Int = 0,
    val leaveDays: Int = 0,
    val attendancePercentage: Double = 0.0,
    val requiredThresholdPercent: Double = 70.0,
    val language: String = NoticeLanguage.BILINGUAL.name,
    val noticeTitleHi: String = "न्यून उपस्थिति के संबंध में सूचना",
    val noticeTitleEn: String = "Notice Regarding Low Attendance",
    val noticeBodyHi: String = "",
    val noticeBodyEn: String = "",
    val status: String = AttendanceNoticeStatus.GENERATED.name,
    val generatedByUid: String = "",
    val generatedByName: String = "",
    val approvedByUid: String = "",
    val approvedByName: String = "",
    val issuedByUid: String = "",
    val issuedByName: String = "",
    val communicationMethod: String = "",
    val parentAcknowledgement: String = "",
    val followUpDateIso: String = "",
    val remarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: AttendanceNoticeStatus
        get() = AttendanceNoticeStatus.safeValueOf(status)

    val languageEnum: NoticeLanguage
        get() = NoticeLanguage.safeValueOf(language)
}

enum class StudentDayAttendanceState(val shortCode: String, val labelHi: String, val labelEn: String) {
    PRESENT("P", "उपस्थित", "Present"),
    ABSENT("A", "अनुपस्थित", "Absent"),
    APPROVED_LEAVE("L", "स्वीकृत अवकाश", "Approved Leave"),
    NOT_MARKED("—", "दर्ज नहीं", "Not Marked")
}

data class StudentAttendanceDayEntry(
    val dateIso: String,
    val state: StudentDayAttendanceState,
    val markedByName: String = "",
    val markedByRole: String = ""
)

data class StudentAttendanceAnalysisRow(
    val student: Student,
    val workingDays: Int,
    val presentDays: Int,
    val absentDays: Int,
    val approvedLeaveDays: Int,
    val unmarkedDays: Int,
    val attendancePercentage: Double,
    val band: AttendanceBand,
    val isTransferredOrWithdrawn: Boolean,
    val effectiveNoticeStatus: AttendanceNoticeStatus?,
    val latestNotice: StudentAttendanceNotice?,
    val noticeHistory: List<StudentAttendanceNotice>,
    val requiresFollowUp: Boolean,
    val dayHistory: List<StudentAttendanceDayEntry>
) {
    val isBelowLowThreshold: Boolean
        get() = band == AttendanceBand.LOW_NOTICE_REQUIRED && !isTransferredOrWithdrawn

    val hasActiveNotice: Boolean
        get() = latestNotice?.statusEnum?.isActiveNotice == true || isBelowLowThreshold
}

data class ClassLowAttendanceStat(
    val className: String,
    val totalStudents: Int,
    val lowAttendanceCount: Int,
    val watchCount: Int,
    val goodCount: Int,
    val excellentCount: Int,
    val averagePercentage: Double
)

data class LowAttendanceDashboardSummary(
    val totalStudents: Int = 0,
    val above90Count: Int = 0,
    val band80To89Count: Int = 0,
    val band70To79Count: Int = 0,
    val below70Count: Int = 0,
    val unmarkedCount: Int = 0,
    val requiringNoticeCount: Int = 0,
    val noticesGeneratedCount: Int = 0,
    val noticesPendingCount: Int = 0,
    val noticesAcknowledgedCount: Int = 0,
    val followUpRequiredCount: Int = 0,
    val classWiseStats: List<ClassLowAttendanceStat> = emptyList()
)

enum class PercentageFilterMode(val labelEn: String, val labelHi: String) {
    ALL("All %", "सभी %"),
    BELOW_70("Below 70%", "70% से कम"),
    BAND_70_79("70% – 79.99%", "70% – 79.99%"),
    BAND_80_89("80% – 89.99%", "80% – 89.99%"),
    ABOVE_90("90% & Above", "90% व अधिक")
}

data class LowAttendanceFilterState(
    val academicSession: String = "2026-27",
    val selectedClass: String = "",
    val selectedSection: String = "",
    val studentNameQuery: String = "",
    val rollNumberQuery: String = "",
    val percentageMode: PercentageFilterMode = PercentageFilterMode.ALL,
    val startDateIso: String = "",
    val endDateIso: String = "",
    val genderFilter: String = "",
    val noticeStatusFilter: String = "",
    val sortLowestFirst: Boolean = true,
    val includeTransferred: Boolean = false
)
