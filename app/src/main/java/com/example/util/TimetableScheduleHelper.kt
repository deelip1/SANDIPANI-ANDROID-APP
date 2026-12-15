package com.example.util

import com.example.data.model.DEFAULT_PERIOD_TIMINGS
import com.example.data.model.DEFAULT_SCHOOL_SUBJECTS
import com.example.data.model.RegisteredUser
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherRegistration
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableEntry
import com.example.data.model.lessonPlanClassSortOrder
import java.util.Calendar
import java.util.Locale

enum class TimetableViewPerspective(
    val hindiLabel: String,
    val englishLabel: String,
    val testTag: String
) {
    MY_SCHEDULE("मेरा शेड्यूल", "My Schedule", "tt_perspective_my_schedule"),
    BY_GRADE("कक्षा अनुसार", "By Grade", "tt_perspective_by_grade"),
    BY_SUBJECT("विषय अनुसार", "By Subject", "tt_perspective_by_subject")
}

enum class PeriodLiveStatus(val hindiLabel: String, val englishLabel: String) {
    ONGOING("अभी चल रहा", "Live Now"),
    UPCOMING("अगला पीरियड", "Up Next"),
    COMPLETED("पूर्ण", "Done"),
    SCHEDULED("निर्धारित", "Scheduled")
}

data class ResolvedTimetableSlot(
    val periodNumber: Int,
    val startTime: String,
    val endTime: String,
    val entry: TimetableEntry?,
    val liveStatus: PeriodLiveStatus,
    val isNextUp: Boolean = false
)

data class DailyScheduleSnapshot(
    val dayOfWeek: SchoolDayOfWeek,
    val isToday: Boolean,
    val isSundayHoliday: Boolean,
    val slots: List<ResolvedTimetableSlot>,
    val scheduledCount: Int,
    val activeSlot: ResolvedTimetableSlot?,
    val nextSlot: ResolvedTimetableSlot?,
    val distinctSubjects: List<String>,
    val distinctGrades: List<String>
)

/**
 * Pure-Kotlin Timetable Schedule Engine.
 * Resolves personalized daily class schedules from live Firestore `timetable_entries`
 * for students (by assigned grade & section), teachers (by assigned teacher ID / subjects),
 * and administrators (by grade or subject across the school).
 */
object TimetableScheduleHelper {

    /**
     * Maps `Calendar.DAY_OF_WEEK` to [SchoolDayOfWeek] plus a boolean indicating
     * whether today is Sunday (in which case Monday is returned as the preview day).
     */
    fun resolveTodaySchoolDay(calendarDayOfWeek: Int = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)): Pair<SchoolDayOfWeek, Boolean> {
        return when (calendarDayOfWeek) {
            Calendar.MONDAY -> SchoolDayOfWeek.MONDAY to false
            Calendar.TUESDAY -> SchoolDayOfWeek.TUESDAY to false
            Calendar.WEDNESDAY -> SchoolDayOfWeek.WEDNESDAY to false
            Calendar.THURSDAY -> SchoolDayOfWeek.THURSDAY to false
            Calendar.FRIDAY -> SchoolDayOfWeek.FRIDAY to false
            Calendar.SATURDAY -> SchoolDayOfWeek.SATURDAY to false
            else -> SchoolDayOfWeek.MONDAY to true // Sunday holiday -> preview Monday
        }
    }

    fun currentMinutesOfDay(calendar: Calendar = Calendar.getInstance()): Int =
        calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)

    /**
     * Parses time strings like "08:00", "8:40", "13:05", "01:15 PM", "9:30 AM" into minutes since midnight.
     */
    fun parseTimeToMinutes(raw: String): Int? {
        val cleaned = raw.trim().uppercase(Locale.US)
        if (cleaned.isBlank()) return null
        val isPm = cleaned.endsWith("PM")
        val isAm = cleaned.endsWith("AM")
        val timePart = cleaned
            .removeSuffix("AM")
            .removeSuffix("PM")
            .trim()
        val parts = timePart.split(":")
        if (parts.size < 2) return null
        var hour = parts[0].trim().toIntOrNull() ?: return null
        val minute = parts[1].trim().take(2).toIntOrNull() ?: return null
        if (minute !in 0..59) return null
        if (isPm && hour in 1..11) hour += 12
        if (isAm && hour == 12) hour = 0
        if (hour !in 0..23) return null
        return hour * 60 + minute
    }

    /**
     * Resolves a Student/Parent user's assigned grade & section from their StaffProfile,
     * active RegisteredUser session, or matching Firestore Student record (by email/mobile).
     */
    fun resolveAssignedGradeForUser(
        staffProfile: StaffProfile?,
        registeredUser: RegisteredUser?,
        students: List<Student>,
        userEmail: String,
        fallbackPrimaryClass: ClassSectionKey? = null
    ): ClassSectionKey? {
        val regClass = registeredUser?.assignedClass?.trim().orEmpty()
        if (regClass.isNotBlank()) {
            return ClassSectionKey(regClass, registeredUser?.assignedSection?.trim().ifNullOrBlank { "A" })
        }
        val profClass = staffProfile?.assignedClass?.trim().orEmpty()
        if (profClass.isNotBlank()) {
            return ClassSectionKey(profClass, staffProfile?.assignedSection?.trim().ifNullOrBlank { "A" })
        }
        val firstMulti = staffProfile?.assignedClasses?.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        if (firstMulti.isNotBlank()) {
            val sec = staffProfile?.assignedSections?.firstOrNull { it.isNotBlank() }?.trim().ifNullOrBlank { "A" }
            return ClassSectionKey(firstMulti, sec)
        }
        val cleanEmail = userEmail.trim()
        if (cleanEmail.isNotBlank()) {
            val matchedByEmail = students.firstOrNull {
                it.email.equals(cleanEmail, ignoreCase = true)
            }
            if (matchedByEmail != null && matchedByEmail.className.isNotBlank()) {
                return ClassSectionKey(matchedByEmail.className, matchedByEmail.section.ifBlank { "A" })
            }
        }
        val mobile = staffProfile?.mobileNumber?.trim().orEmpty().ifBlank { registeredUser?.mobileNumber?.trim().orEmpty() }
        if (mobile.length >= 10) {
            val suffix = mobile.takeLast(10)
            val matchedByPhone = students.firstOrNull {
                it.mobileNumber.takeLast(10) == suffix || it.alternateMobile.takeLast(10) == suffix
            }
            if (matchedByPhone != null && matchedByPhone.className.isNotBlank()) {
                return ClassSectionKey(matchedByPhone.className, matchedByPhone.section.ifBlank { "A" })
            }
        }
        return fallbackPrimaryClass
    }

    /**
     * Collects all subjects assigned to the logged-in teacher across their StaffProfile,
     * TeacherRegistration, Firestore TeacherSubjectMappings, and scheduled TimetableEntries.
     */
    fun resolveAssignedSubjectsForTeacher(
        staffProfile: StaffProfile?,
        ownRegistration: TeacherRegistration?,
        mappings: List<TeacherSubjectMapping>,
        timetableEntries: List<TimetableEntry>,
        identity: TeacherIdentitySnapshot
    ): List<String> {
        val result = LinkedHashSet<String>()
        staffProfile?.assignedSubjects.orEmpty()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { result.add(it) }
        ownRegistration?.assignedSubjects.orEmpty()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { result.add(it) }
        mappings.filter { m ->
            m.active && identity.matches(m.teacherUserId, m.teacherAuthUid, m.teacherEmail)
        }.forEach { m ->
            if (m.subjectName.isNotBlank()) result.add(m.subjectName.trim())
        }
        timetableEntries.filter { entry ->
            matchesTeacher(entry, identity)
        }.forEach { entry ->
            if (entry.subjectName.isNotBlank()) result.add(entry.subjectName.trim())
        }
        return result.toList()
    }

    /**
     * Collects ALL assigned class-sections for a user across:
     * 1. [teacherAccessScope] (Class Teacher + Delegated + Subject-Mapped + Granted classes),
     * 2. Active [mappings] matching the teacher identity,
     * 3. Scheduled [timetableEntries] matching the teacher identity/name,
     * 4. [assignedGradeForUser] (for Students/Parents or fallback profile class).
     */
    fun resolveAllAssignedClassSections(
        teacherAccessScope: TeacherClassAccessScope,
        mappings: List<TeacherSubjectMapping>,
        timetableEntries: List<TimetableEntry>,
        teacherIdentity: TeacherIdentitySnapshot,
        teacherDisplayName: String = "",
        assignedGradeForUser: ClassSectionKey? = null
    ): List<ClassSectionKey> {
        val keys = LinkedHashSet<ClassSectionKey>()
        if (teacherAccessScope.isRestrictedToAssignedClasses) {
            keys.addAll(teacherAccessScope.allowedClasses)
        }
        mappings.filter { m ->
            m.active && teacherIdentity.matches(m.teacherUserId, m.teacherAuthUid, m.teacherEmail)
        }.forEach { m ->
            if (m.className.isNotBlank()) {
                keys.add(ClassSectionKey(m.className, m.section.ifBlank { "A" }))
            }
        }
        timetableEntries.filter { entry ->
            matchesTeacher(entry, teacherIdentity, teacherDisplayName)
        }.forEach { entry ->
            if (entry.className.isNotBlank()) {
                keys.add(ClassSectionKey(entry.className, entry.section.ifBlank { "A" }))
            }
        }
        if (assignedGradeForUser != null && assignedGradeForUser.normalizedClass.isNotBlank()) {
            keys.add(assignedGradeForUser)
        }
        return keys.sortedWith(
            compareBy<ClassSectionKey> { lessonPlanClassSortOrder(it.normalizedClass) }
                .thenBy { it.normalizedClass }
                .thenBy { it.normalizedSection }
        )
    }

    /**
     * Collects all available subjects for the Subject filter bar — prioritizing the user's
     * assigned subjects, then subjects actually present in Firestore timetable entries & mappings.
     */
    fun collectAvailableSubjects(
        assignedSubjects: List<String>,
        timetableEntries: List<TimetableEntry>,
        mappings: List<TeacherSubjectMapping>
    ): List<String> {
        val ordered = LinkedHashSet<String>()
        assignedSubjects.map { it.trim() }.filter { it.isNotBlank() }.forEach { ordered.add(it) }
        timetableEntries.map { it.subjectName.trim() }.filter { it.isNotBlank() }.sorted().forEach { ordered.add(it) }
        mappings.filter { it.active }.map { it.subjectName.trim() }.filter { it.isNotBlank() }.sorted().forEach { ordered.add(it) }
        if (ordered.isEmpty()) {
            ordered.addAll(DEFAULT_SCHOOL_SUBJECTS)
        }
        return ordered.toList()
    }

    /**
     * Matches whether a [TimetableEntry] belongs to the given [TeacherIdentitySnapshot]
     * (by unique teacher ID, auth UID, or assigned subject+class combination).
     */
    fun matchesTeacher(
        entry: TimetableEntry,
        identity: TeacherIdentitySnapshot,
        teacherDisplayName: String = ""
    ): Boolean {
        if (identity.matches(entry.teacherUserId, entry.teacherAuthUid, "")) return true
        val cleanName = teacherDisplayName.trim()
        if (cleanName.length >= 3 && entry.teacherName.equals(cleanName, ignoreCase = true)) {
            return true
        }
        return false
    }

    /**
     * Matches a subject filter query against a TimetableEntry's subject name, supporting
     * bilingual names like "गणित (Mathematics)" matching "Mathematics" or "गणित".
     */
    fun subjectMatches(entrySubject: String, filterSubject: String): Boolean {
        val e = entrySubject.trim()
        val f = filterSubject.trim()
        if (f.isBlank() || f.equals("ALL", ignoreCase = true)) return true
        if (e.equals(f, ignoreCase = true)) return true
        return e.contains(f, ignoreCase = true) || f.contains(e, ignoreCase = true)
    }

    /**
     * Filters all Firestore [TimetableEntry] items for the chosen perspective (My Schedule / By Grade / By Subject),
     * across the full Mon–Sat week.
     */
    fun filterEntriesForPerspective(
        entries: List<TimetableEntry>,
        perspective: TimetableViewPerspective,
        effectiveRole: StaffRole,
        selectedClass: String,
        selectedSection: String,
        selectedSubject: String,
        teacherIdentity: TeacherIdentitySnapshot,
        teacherDisplayName: String = "",
        teacherAssignedSubjects: List<String> = emptyList(),
        teacherAccessScope: TeacherClassAccessScope = TeacherClassAccessScope.UNRESTRICTED,
        assignedGradeForUser: ClassSectionKey? = null
    ): List<TimetableEntry> {
        return when (perspective) {
            TimetableViewPerspective.MY_SCHEDULE -> {
                when {
                    effectiveRole == StaffRole.TEACHER || effectiveRole == StaffRole.CLASS_TEACHER -> {
                        val direct = entries.filter { matchesTeacher(it, teacherIdentity, teacherDisplayName) }
                        val subjectScoped = if (teacherAssignedSubjects.isNotEmpty()) {
                            entries.filter { entry ->
                                val subjMatch = teacherAssignedSubjects.any { subjectMatches(entry.subjectName, it) }
                                val classMatch = !teacherAccessScope.isRestrictedToAssignedClasses ||
                                    teacherAccessScope.allowedClasses.isEmpty() ||
                                    teacherAccessScope.canAccessClass(entry.className, entry.section)
                                subjMatch && classMatch && entry.teacherName.isBlank()
                            }
                        } else emptyList()
                        val combined = (direct + subjectScoped).distinctBy { entry ->
                            entry.id.ifBlank {
                                "${entry.dayOfWeek}|${entry.periodNumber}|${entry.className}|${entry.section}|${entry.subjectName}"
                            }
                        }
                        when {
                            combined.isNotEmpty() -> combined
                            teacherAssignedSubjects.isNotEmpty() -> entries.filter { entry ->
                                val subjMatch = teacherAssignedSubjects.any { subjectMatches(entry.subjectName, it) }
                                val classMatch = !teacherAccessScope.isRestrictedToAssignedClasses ||
                                    teacherAccessScope.allowedClasses.isEmpty() ||
                                    teacherAccessScope.canAccessClass(entry.className, entry.section)
                                subjMatch && classMatch
                            }
                            teacherAccessScope.isRestrictedToAssignedClasses && teacherAccessScope.allowedClasses.isNotEmpty() ->
                                entries.filter { teacherAccessScope.canAccessClass(it.className, it.section) }
                            assignedGradeForUser != null ->
                                entries.filter { assignedGradeForUser.matches(it.className, it.section) }
                            else -> emptyList()
                        }
                    }

                    effectiveRole == StaffRole.STUDENT || effectiveRole == StaffRole.PARENT -> {
                        val targetGrade = assignedGradeForUser
                            ?: ClassSectionKey(selectedClass, selectedSection)
                        entries.filter { targetGrade.matches(it.className, it.section) }
                    }

                    else -> {
                        // Principal / Admin / Staff: show selected class-section in My Schedule if set, else all
                        if (selectedClass.isNotBlank()) {
                            entries.filter {
                                it.className.equals(selectedClass.trim(), ignoreCase = true) &&
                                    (selectedSection.isBlank() || it.section.equals(selectedSection.trim(), ignoreCase = true))
                            }
                        } else {
                            entries
                        }
                    }
                }
            }

            TimetableViewPerspective.BY_GRADE -> {
                entries.filter { entry ->
                    val clsMatch = selectedClass.isBlank() || entry.className.equals(selectedClass.trim(), ignoreCase = true)
                    val secMatch = selectedSection.isBlank() || selectedSection.equals("ALL", ignoreCase = true) ||
                        entry.section.equals(selectedSection.trim(), ignoreCase = true)
                    clsMatch && secMatch
                }
            }

            TimetableViewPerspective.BY_SUBJECT -> {
                entries.filter { entry ->
                    val subjMatch = subjectMatches(entry.subjectName, selectedSubject)
                    val clsMatch = selectedClass.isBlank() || selectedClass.equals("ALL", ignoreCase = true) ||
                        entry.className.equals(selectedClass.trim(), ignoreCase = true)
                    subjMatch && clsMatch
                }
            }
        }
    }

    /**
     * Counts scheduled periods per day (Mon–Sat) for the active filtered set so day pills show live badges.
     */
    fun countWeeklyPeriodsByDay(filteredWeekEntries: List<TimetableEntry>): Map<SchoolDayOfWeek, Int> {
        return SchoolDayOfWeek.entries.associateWith { day ->
            filteredWeekEntries.count { it.dayEnum == day }
        }
    }

    /**
     * Builds the resolved daily timeline snapshot for [selectedDay], computing live status
     * (`ONGOING` / `UPCOMING` / `COMPLETED` / `SCHEDULED`) when viewing Today.
     */
    fun buildDailySchedule(
        filteredWeekEntries: List<TimetableEntry>,
        selectedDay: SchoolDayOfWeek,
        isToday: Boolean,
        isSundayHoliday: Boolean,
        includeEmptyGradePeriods: Boolean,
        nowMinutes: Int = currentMinutesOfDay()
    ): DailyScheduleSnapshot {
        val dayEntries = filteredWeekEntries
            .filter { it.dayEnum == selectedDay }
            .sortedWith(
                compareBy(
                    { it.periodNumber },
                    { parseTimeToMinutes(it.startTime) ?: (it.periodNumber * 60) },
                    { it.className.toIntOrNull() ?: 999 },
                    { it.section }
                )
            )

        val rawSlots: List<ResolvedTimetableSlot> = if (includeEmptyGradePeriods && dayEntries.groupBy { it.periodNumber }.values.all { it.size <= 1 }) {
            val byPeriod = dayEntries.associateBy { it.periodNumber }
            val maxPeriod = maxOf(
                DEFAULT_PERIOD_TIMINGS.maxOf { it.periodNumber },
                dayEntries.maxOfOrNull { it.periodNumber } ?: 0
            )
            (1..maxPeriod).map { pNo ->
                val defaultTiming = DEFAULT_PERIOD_TIMINGS.firstOrNull { it.periodNumber == pNo }
                val entry = byPeriod[pNo]
                val start = entry?.startTime?.ifBlank { defaultTiming?.startTime ?: "" } ?: defaultTiming?.startTime.orEmpty()
                val end = entry?.endTime?.ifBlank { defaultTiming?.endTime ?: "" } ?: defaultTiming?.endTime.orEmpty()
                ResolvedTimetableSlot(
                    periodNumber = pNo,
                    startTime = start,
                    endTime = end,
                    entry = entry,
                    liveStatus = computeSlotStatus(start, end, isToday && !isSundayHoliday && entry != null, nowMinutes)
                )
            }
        } else {
            dayEntries.map { entry ->
                val defaultTiming = DEFAULT_PERIOD_TIMINGS.firstOrNull { it.periodNumber == entry.periodNumber }
                val start = entry.startTime.ifBlank { defaultTiming?.startTime.orEmpty() }
                val end = entry.endTime.ifBlank { defaultTiming?.endTime.orEmpty() }
                ResolvedTimetableSlot(
                    periodNumber = entry.periodNumber,
                    startTime = start,
                    endTime = end,
                    entry = entry,
                    liveStatus = computeSlotStatus(start, end, isToday && !isSundayHoliday, nowMinutes)
                )
            }
        }

        // Identify the single immediate "Up Next" slot when viewing today
        val firstUpcomingIdx = if (isToday && !isSundayHoliday) {
            rawSlots.indexOfFirst { it.entry != null && it.liveStatus == PeriodLiveStatus.UPCOMING }
        } else {
            -1
        }
        val finalizedSlots = rawSlots.mapIndexed { idx, slot ->
            if (idx == firstUpcomingIdx) slot.copy(isNextUp = true) else slot
        }

        val activeSlot = finalizedSlots.firstOrNull { it.entry != null && it.liveStatus == PeriodLiveStatus.ONGOING }
        val nextSlot = finalizedSlots.firstOrNull { it.isNextUp }
        val distinctSubjects = dayEntries.map { it.subjectName.trim() }.filter { it.isNotBlank() }.distinct()
        val distinctGrades = dayEntries.map { it.classSectionKey }.filter { it.isNotBlank() }.distinct()

        return DailyScheduleSnapshot(
            dayOfWeek = selectedDay,
            isToday = isToday,
            isSundayHoliday = isSundayHoliday,
            slots = finalizedSlots,
            scheduledCount = dayEntries.size,
            activeSlot = activeSlot,
            nextSlot = nextSlot,
            distinctSubjects = distinctSubjects,
            distinctGrades = distinctGrades
        )
    }

    private fun computeSlotStatus(
        startTime: String,
        endTime: String,
        evaluateLive: Boolean,
        nowMinutes: Int
    ): PeriodLiveStatus {
        if (!evaluateLive) return PeriodLiveStatus.SCHEDULED
        val startMin = parseTimeToMinutes(startTime) ?: return PeriodLiveStatus.SCHEDULED
        val endMin = parseTimeToMinutes(endTime) ?: (startMin + 40)
        return when {
            nowMinutes in startMin until endMin -> PeriodLiveStatus.ONGOING
            nowMinutes >= endMin -> PeriodLiveStatus.COMPLETED
            else -> PeriodLiveStatus.UPCOMING
        }
    }

    private inline fun String?.ifNullOrBlank(defaultValue: () -> String): String =
        if (this.isNullOrBlank()) defaultValue() else this
}
