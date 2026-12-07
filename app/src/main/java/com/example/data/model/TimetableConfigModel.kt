package com.example.data.model

import androidx.annotation.Keep
import com.example.util.GeneratedTimetableSlot
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * School-level configurable Timetable Setup persisted in Firestore `/timetable_configs/{ownerId}`.
 * Matches `isValidTimetableConfig` in `firestore.rules` field-for-field.
 */
@Keep
@IgnoreExtraProperties
data class TimetableConfig(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val workingDays: List<String> = listOf(
        SchoolDayOfWeek.MONDAY.name,
        SchoolDayOfWeek.TUESDAY.name,
        SchoolDayOfWeek.WEDNESDAY.name,
        SchoolDayOfWeek.THURSDAY.name,
        SchoolDayOfWeek.FRIDAY.name,
        SchoolDayOfWeek.SATURDAY.name
    ),
    val schoolStartTime: String = "10:30",
    val schoolEndTime: String = "16:30",
    val periodsPerDay: Int = 8,
    val periodDurationMinutes: Int = 40,
    val assemblyMinutes: Int = 20,
    val shortBreakAfterPeriod: Int = 2,
    val shortBreakMinutes: Int = 10,
    val lunchBreakAfterPeriod: Int = 4,
    val lunchBreakMinutes: Int = 30,
    val subjectWeeklyLimits: Map<String, Int> = emptyMap(),
    val maxTeacherPeriodsPerWeek: Int = 32,
    val maxTeacherPeriodsPerDay: Int = 6,
    val allowTeamTeaching: Boolean = false,
    val published: Boolean = true,
    val updatedByUid: String = "",
    val updatedByName: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val activeDayEnums: List<SchoolDayOfWeek>
        get() = workingDays.mapNotNull { raw ->
            SchoolDayOfWeek.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        }.ifEmpty { SchoolDayOfWeek.entries.toList() }
}

/**
 * Computed timing slot for a single period (or break/assembly banner) in the school day.
 */
data class PeriodTimeSlot(
    val periodNumber: Int,
    val startTime: String,
    val endTime: String,
    val label: String = "Period $periodNumber",
    val hasShortBreakAfter: Boolean = false,
    val hasLunchBreakAfter: Boolean = false
)

enum class TimetableConflictType(val hindiLabel: String, val englishLabel: String) {
    TEACHER_DOUBLE_BOOKED("शिक्षक समय टकराव", "Teacher Double-Booked"),
    CLASS_SUBJECT_OVERLAP("कक्षा में दो विषय टकराव", "Class-Section Double Subject"),
    CLASS_TEACHER_OVERLAP("कक्षा में दो शिक्षक टकराव", "Class-Section Double Teacher"),
    UNMAPPED_SUBJECT_TEACHER("असंबद्ध विषय-शिक्षक", "Teacher Not Assigned to Subject/Class"),
    WEEKLY_LIMIT_EXCEEDED("साप्ताहिक सीमा अधिक", "Weekly Subject Limit Exceeded")
}

data class TimetableConflict(
    val type: TimetableConflictType,
    val dayOfWeek: SchoolDayOfWeek,
    val periodNumber: Int,
    val classSectionKey: String,
    val teacherName: String,
    val subjectName: String,
    val message: String
)

data class UnplacedPeriodReport(
    val mapping: TeacherSubjectMapping,
    val remainingPeriods: Int,
    val reason: String
)

data class TimetableGenerationResult(
    val generatedSlots: List<GeneratedTimetableSlot>,
    val conflicts: List<TimetableConflict>,
    val unplacedRequests: List<Pair<TeacherSubjectMapping, Int>>,
    val classesCovered: Int,
    val teachersScheduled: Int,
    val unplacedReports: List<UnplacedPeriodReport> = emptyList()
) {
    val isConflictFree: Boolean get() = conflicts.isEmpty()
}

/**
 * Per class-section multi-subject entry used by the Guided Multi-Subject Teacher Allocation Wizard.
 * Allows a single teacher to teach multiple subjects in the SAME or DIFFERENT classes/sections
 * and supports transactional updates without creating duplicate records.
 */
data class ClassSectionSubjectBatchItem(
    val className: String,
    val section: String,
    val subjectName: String,
    val periodsPerWeek: Int = 6,
    val maxPeriodsPerDay: Int = 2,
    val preferredDays: List<String> = emptyList(),
    val preferredPeriods: List<Int> = emptyList(),
    val constraintsNote: String = "",
    val existingMappingId: String = ""
)
