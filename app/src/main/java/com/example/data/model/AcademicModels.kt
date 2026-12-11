package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * Days of the working school week (Monday through Saturday) for timetable scheduling.
 */
enum class SchoolDayOfWeek(
    val hindiLabel: String,
    val shortHindi: String,
    val shortEnglish: String,
    val sortOrder: Int
) {
    MONDAY("सोमवार", "सोम", "Mon", 1),
    TUESDAY("मंगलवार", "मंगल", "Tue", 2),
    WEDNESDAY("बुधवार", "बुध", "Wed", 3),
    THURSDAY("गुरुवार", "गुरु", "Thu", 4),
    FRIDAY("शुक्रवार", "शुक्र", "Fri", 5),
    SATURDAY("शनिवार", "शनि", "Sat", 6);

    companion object {
        fun safeValueOf(raw: String?): SchoolDayOfWeek =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MONDAY
    }
}

data class PeriodTiming(
    val periodNumber: Int,
    val startTime: String,
    val endTime: String,
    val label: String = "पीरियड $periodNumber"
)

val DEFAULT_PERIOD_TIMINGS: List<PeriodTiming> = listOf(
    PeriodTiming(1, "08:00", "08:40"),
    PeriodTiming(2, "08:40", "09:20"),
    PeriodTiming(3, "09:20", "10:00"),
    PeriodTiming(4, "10:00", "10:40"),
    PeriodTiming(5, "11:05", "11:45"),
    PeriodTiming(6, "11:45", "12:25"),
    PeriodTiming(7, "12:25", "13:05"),
    PeriodTiming(8, "13:05", "13:45")
)

val DEFAULT_SCHOOL_SUBJECTS: List<String> = listOf(
    "हिंदी (Hindi)",
    "अंग्रेज़ी (English)",
    "गणित (Mathematics)",
    "विज्ञान (Science)",
    "सामाजिक विज्ञान (Social Science)",
    "संस्कृत (Sanskrit)",
    "कंप्यूटर (Computer)",
    "पर्यावरण (EVS)",
    "भौतिकी (Physics)",
    "रसायन विज्ञान (Chemistry)",
    "जीव विज्ञान (Biology)",
    "अर्थशास्त्र (Economics)",
    "वाणिज्य (Commerce)",
    "कला / चित्रकला (Art)",
    "खेल / योग (Sports & PT)"
)

/**
 * Maps a specific Class & Section to its designated Class Teacher.
 * Enforces that logged-in teachers only access and mark attendance for their assigned class(es).
 */
@Keep
@IgnoreExtraProperties
data class ClassTeacherAssignment(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val className: String = "",
    val section: String = "A",
    val teacherUserId: String = "",
    val teacherAuthUid: String = "",
    val teacherName: String = "",
    val teacherEmail: String = "",
    val teacherMobile: String = "",
    val academicSession: String = "",
    val assignmentType: String = "CLASS_TEACHER",
    val active: Boolean = true,
    val assignedByUid: String = "",
    val assignedByName: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val classSectionKey: String get() = "${className.trim()}-${section.trim()}"
}

/**
 * Temporary substitute attendance permission granted by Principal/Admin to another teacher
 * when the designated Class Teacher is absent on a date or date range.
 */
@Keep
@IgnoreExtraProperties
data class AttendanceDelegation(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val className: String = "",
    val section: String = "A",
    val dateIso: String = "",
    val endDateIso: String = "",
    val absentTeacherUserId: String = "",
    val absentTeacherName: String = "",
    val substituteTeacherUserId: String = "",
    val substituteTeacherAuthUid: String = "",
    val substituteTeacherName: String = "",
    val substituteTeacherEmail: String = "",
    val reason: String = "",
    val active: Boolean = true,
    val grantedByUid: String = "",
    val grantedByName: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val classSectionKey: String get() = "${className.trim()}-${section.trim()}"

    fun isActiveOnDate(targetDateIso: String): Boolean {
        if (!active || dateIso.isBlank()) return false
        val effectiveEnd = endDateIso.ifBlank { dateIso }
        return targetDateIso >= dateIso && targetDateIso <= effectiveEnd
    }
}

/**
 * Maps a Teacher to a teaching Subject and Class-Section with weekly periods quota.
 * Used by Admin/Principal to build conflict-free school timetables.
 */
@Keep
@IgnoreExtraProperties
data class TeacherSubjectMapping(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val teacherUserId: String = "",
    val teacherAuthUid: String = "",
    val teacherName: String = "",
    val teacherEmail: String = "",
    val subjectName: String = "",
    val className: String = "",
    val section: String = "A",
    val periodsPerWeek: Int = 6,
    val maxPeriodsPerDay: Int = 2,
    val preferredDays: List<String> = emptyList(),
    val preferredPeriods: List<Int> = emptyList(),
    val constraintsNote: String = "",
    val academicSession: String = "2026-27",
    val assignmentStatus: String = "ACTIVE",
    val active: Boolean = true,
    val createdByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val classSectionKey: String get() = "${className.trim()}-${section.trim()}"
}

/**
 * Represents a single scheduled period slot in the weekly school timetable.
 */
@Keep
@IgnoreExtraProperties
data class TimetableEntry(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val className: String = "",
    val section: String = "A",
    val dayOfWeek: String = SchoolDayOfWeek.MONDAY.name,
    val periodNumber: Int = 1,
    val startTime: String = "08:00",
    val endTime: String = "08:40",
    val subjectName: String = "",
    val teacherUserId: String = "",
    val teacherAuthUid: String = "",
    val teacherName: String = "",
    val roomNo: String = "",
    val activityTags: String = "",
    val assignmentId: String = "",
    val syncStatus: String = "VALID",
    val syncNote: String = "",
    val createdByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val classSectionKey: String get() = "${className.trim()}-${section.trim()}"
    val dayEnum: SchoolDayOfWeek get() = SchoolDayOfWeek.safeValueOf(dayOfWeek)
    val needsSyncReview: Boolean get() = syncStatus.equals("REVIEW_REQUIRED", ignoreCase = true) ||
        syncStatus.equals("CONFLICT", ignoreCase = true)
}

/**
 * Official class-wise WhatsApp group invite link stored in Firestore by a Class Teacher or
 * Principal/Admin and displayed on Student & Parent dashboards for one-tap group joining.
 */
@Keep
@IgnoreExtraProperties
data class ClassWhatsAppGroup(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val className: String = "",
    val section: String = "A",
    val groupTitle: String = "",
    val inviteUrl: String = "",
    val description: String = "",
    val teacherUserId: String = "",
    val teacherName: String = "",
    val updatedByUid: String = "",
    val updatedByName: String = "",
    val active: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val classSectionKey: String get() = "${className.trim()}-${section.trim()}"
}

/**
 * Daily substitute/arrangement period assignment (`daily_teacher_arrangements/{arrangementId}`)
 * when a regular teacher is absent on a specific date. Strictly assigned to FREE teachers only.
 */
@Keep
@IgnoreExtraProperties
data class TeacherArrangement(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val dateIso: String = "",
    val dayOfWeek: String = SchoolDayOfWeek.MONDAY.name,
    val periodNumber: Int = 1,
    val startTime: String = "08:00",
    val endTime: String = "08:40",
    val className: String = "",
    val section: String = "A",
    val subjectName: String = "",
    val absentTeacherUserId: String = "",
    val absentTeacherAuthUid: String = "",
    val absentTeacherName: String = "",
    val substituteTeacherUserId: String = "",
    val substituteTeacherAuthUid: String = "",
    val substituteTeacherName: String = "",
    val substituteTeacherEmail: String = "",
    val reason: String = "",
    val active: Boolean = true,
    val createdByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val classSectionKey: String get() = "${className.trim()}-${section.trim()}"
    val dayEnum: SchoolDayOfWeek get() = SchoolDayOfWeek.safeValueOf(dayOfWeek)
}

enum class TeacherDailyAttendanceStatus(
    val hindiLabel: String,
    val englishLabel: String,
    val requiresProxy: Boolean
) {
    PRESENT("उपस्थित", "Present", false),
    ABSENT("अनुपस्थित", "Absent", true),
    LATE("विलंबित", "Late", false),
    ON_LEAVE("अवकाश पर", "On Leave", true),
    HALF_DAY("अर्ध-दिवस", "Half-Day", true);

    companion object {
        fun safeValueOf(raw: String?): TeacherDailyAttendanceStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PRESENT
    }
}

/**
 * Daily Teacher Attendance Record persisted in Firestore `staff_daily_attendance/{docId}`.
 * Directly linked with the Fixed 6-Day Master Timetable so marking a teacher Absent / On Leave / Half-Day
 * immediately flags all of their scheduled periods for today's Proxy Arrangement engine.
 */
@Keep
@IgnoreExtraProperties
data class DailyTeacherAttendanceRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val dateIso: String = "",
    val teacherKey: String = "",
    val teacherUserId: String = "",
    val teacherAuthUid: String = "",
    val teacherName: String = "",
    val status: String = TeacherDailyAttendanceStatus.PRESENT.name,
    val remark: String = "",
    val markedByUid: String = "",
    val markedByName: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val statusEnum: TeacherDailyAttendanceStatus
        get() = TeacherDailyAttendanceStatus.safeValueOf(status)
}



