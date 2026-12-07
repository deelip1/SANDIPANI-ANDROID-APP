package com.example.util

import com.example.data.model.AttendanceDelegation
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.ClassSectionAttendanceSummary
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.OverallAttendanceSummary
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableEntry
import com.example.data.model.TransportAttendanceRecord
import com.example.data.repository.BusAttendanceCrossCheckHelper
import com.example.data.repository.StudentBusAttendanceBadge

/**
 * Normalized Class + Section identifier used for scoping teacher access and timetable grids.
 */
data class ClassSectionKey(
    val className: String,
    val section: String
) {
    val normalizedClass: String get() = className.trim()
    val normalizedSection: String get() = section.trim().ifBlank { "A" }
    val displayKey: String get() = "$normalizedClass-$normalizedSection"

    fun matches(otherClass: String, otherSection: String): Boolean =
        normalizedClass.equals(otherClass.trim(), ignoreCase = true) &&
            normalizedSection.equals(otherSection.trim().ifBlank { "A" }, ignoreCase = true)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ClassSectionKey) return false
        return matches(other.className, other.section)
    }

    override fun hashCode(): Int =
        31 * normalizedClass.lowercase().hashCode() + normalizedSection.lowercase().hashCode()
}

/**
 * Identifies the active logged-in teacher across all supported identity methods
 * (Unique Teacher ID like TCH-1001, Firebase Auth UID, and verified email).
 */
data class TeacherIdentitySnapshot(
    val uniqueUserId: String = "",
    val authUid: String = "",
    val email: String = "",
    val fallbackAssignedClass: String = "",
    val fallbackAssignedSection: String = "",
    val approvedAssignedClasses: List<String> = emptyList(),
    val approvedAssignedSections: List<String> = emptyList()
) {
    fun matches(
        targetUserId: String,
        targetAuthUid: String,
        targetEmail: String
    ): Boolean {
        val myUid = uniqueUserId.trim()
        val myAuth = authUid.trim()
        val myEmail = email.trim()

        if (myUid.isNotBlank() && targetUserId.isNotBlank() && myUid.equals(targetUserId.trim(), ignoreCase = true)) {
            return true
        }
        if (myAuth.isNotBlank() && targetAuthUid.isNotBlank() && myAuth == targetAuthUid.trim()) {
            return true
        }
        if (myAuth.isNotBlank() && targetUserId.isNotBlank() && myAuth == targetUserId.trim()) {
            return true
        }
        if (myEmail.isNotBlank() && targetEmail.isNotBlank() && myEmail.equals(targetEmail.trim(), ignoreCase = true)) {
            return true
        }
        return false
    }
}

/**
 * Resolved access scope for the current logged-in session on a given date.
 * - Principal / Admin: unrestricted across all classes & students.
 * - Class Teacher: strictly scoped to their assigned class(es) plus any active substitute delegation(s).
 */
data class TeacherClassAccessScope(
    val isRestrictedToAssignedClasses: Boolean,
    val primaryAssignedClasses: List<ClassSectionKey>,
    val delegatedClasses: List<ClassSectionKey>,
    val activeDelegationsForTeacher: List<AttendanceDelegation>,
    val classTeacherClasses: List<ClassSectionKey> = primaryAssignedClasses,
    val periodViewOnlyClasses: List<ClassSectionKey> = emptyList()
) {
    val allowedClasses: Set<ClassSectionKey> = (primaryAssignedClasses + delegatedClasses + periodViewOnlyClasses).toSet()
    val hasAnyAccess: Boolean = !isRestrictedToAssignedClasses || allowedClasses.isNotEmpty()

    fun canAccessClass(className: String, section: String): Boolean {
        if (!isRestrictedToAssignedClasses) return true
        return allowedClasses.any { it.matches(className, section) }
    }

    fun isClassTeacherFor(className: String, section: String): Boolean {
        if (!isRestrictedToAssignedClasses) return true
        return classTeacherClasses.any { it.matches(className, section) }
    }

    fun isPeriodViewOnlyFor(className: String, section: String): Boolean {
        if (!isRestrictedToAssignedClasses) return false
        return !isClassTeacherFor(className, section) &&
            periodViewOnlyClasses.any { it.matches(className, section) }
    }

    fun isDelegatedClass(className: String, section: String): Boolean =
        delegatedClasses.any { it.matches(className, section) } &&
            classTeacherClasses.none { it.matches(className, section) }

    fun delegationFor(className: String, section: String): AttendanceDelegation? =
        activeDelegationsForTeacher.firstOrNull {
            it.className.equals(className.trim(), ignoreCase = true) &&
                it.section.equals(section.trim().ifBlank { "A" }, ignoreCase = true)
        }

    fun filterAccessibleStudents(students: List<Student>): List<Student> {
        if (!isRestrictedToAssignedClasses) return students
        if (allowedClasses.isEmpty()) return emptyList()
        return students.filter { stu -> canAccessClass(stu.className, stu.section) }
    }

    fun filterAccessibleAttendance(records: List<AttendanceRecord>): List<AttendanceRecord> {
        if (!isRestrictedToAssignedClasses) return records
        if (allowedClasses.isEmpty()) return emptyList()
        return records.filter { rec -> canAccessClass(rec.className, rec.section) }
    }

    companion object {
        val UNRESTRICTED = TeacherClassAccessScope(
            isRestrictedToAssignedClasses = false,
            primaryAssignedClasses = emptyList(),
            delegatedClasses = emptyList(),
            activeDelegationsForTeacher = emptyList(),
            classTeacherClasses = emptyList(),
            periodViewOnlyClasses = emptyList()
        )
    }
}

/**
 * Pure business logic helper for:
 * 1) Strict Class Teacher scoping + Substitute Delegation resolution.
 * 2) Auto-honoring Conductor / Driver / Staff marked attendance so Class Teachers & Principal
 *    never need to re-mark students already marked by staff, while keeping full visibility.
 * 3) Teacher-Subject-Class Mapping & Timetable conflict detection.
 */
object ClassAccessAndTimetableHelper {

    fun resolveTeacherClassAccess(
        effectiveRole: StaffRole,
        identity: TeacherIdentitySnapshot,
        dateIso: String,
        assignments: List<ClassTeacherAssignment>,
        delegations: List<AttendanceDelegation>
    ): TeacherClassAccessScope {
        if (effectiveRole.isAdminOrPrincipal || effectiveRole.isTransportCrew) {
            return TeacherClassAccessScope.UNRESTRICTED
        }

        val activeAssignments = assignments.filter { it.active }
        val primary = LinkedHashSet<ClassSectionKey>()

        activeAssignments
            .filter { identity.matches(it.teacherUserId, it.teacherAuthUid, it.teacherEmail) }
            .forEach { primary.add(ClassSectionKey(it.className, it.section)) }

        // Only expand approvedAssignedClasses when unambiguous (1 class or 1 section) and no explicit assignments exist;
        // NEVER create Cartesian product (e.g., [6, 7] x [A, E] leaking 6-A and 7-E).
        if (primary.isEmpty()) {
            val cleanApprovedClasses = identity.approvedAssignedClasses.map { it.trim() }.filter { it.isNotBlank() }
            val cleanApprovedSections = identity.approvedAssignedSections.map { it.trim() }.filter { it.isNotBlank() }
            when {
                cleanApprovedClasses.size == 1 -> {
                    val onlyClass = cleanApprovedClasses.first()
                    val sectionsToUse = cleanApprovedSections.ifEmpty { listOf("A") }
                    sectionsToUse.forEach { sec -> primary.add(ClassSectionKey(onlyClass, sec)) }
                }
                cleanApprovedClasses.isNotEmpty() && cleanApprovedSections.size == 1 -> {
                    val onlySec = cleanApprovedSections.first()
                    cleanApprovedClasses.forEach { cls -> primary.add(ClassSectionKey(cls, onlySec)) }
                }
            }
        }

        // Backward-compatible fallback: if teacher profile / registration has assignedClass set
        // and no OTHER teacher is explicitly assigned to that exact class-section in class_teacher_assignments
        val fallbackClass = identity.fallbackAssignedClass.trim()
        val fallbackSection = identity.fallbackAssignedSection.trim().ifBlank { "A" }
        if (fallbackClass.isNotBlank()) {
            val explicitAssignmentForFallback = activeAssignments.firstOrNull {
                it.className.equals(fallbackClass, ignoreCase = true) &&
                    it.section.equals(fallbackSection, ignoreCase = true)
            }
            if (explicitAssignmentForFallback == null ||
                identity.matches(
                    explicitAssignmentForFallback.teacherUserId,
                    explicitAssignmentForFallback.teacherAuthUid,
                    explicitAssignmentForFallback.teacherEmail
                )
            ) {
                primary.add(ClassSectionKey(fallbackClass, fallbackSection))
            }
        }

        val matchingDelegations = delegations.filter { del ->
            del.isActiveOnDate(dateIso) &&
                identity.matches(
                    del.substituteTeacherUserId,
                    del.substituteTeacherAuthUid,
                    del.substituteTeacherEmail
                )
        }
        val delegated = matchingDelegations
            .map { ClassSectionKey(it.className, it.section) }
            .distinct()

        return TeacherClassAccessScope(
            isRestrictedToAssignedClasses = true,
            primaryAssignedClasses = primary.toList(),
            delegatedClasses = delegated,
            activeDelegationsForTeacher = matchingDelegations
        )
    }

    /**
     * Merges class attendance records with Conductor / Driver / Bus In-Charge / Staff transport
     * attendance for [dateIso] so any student already marked by staff is immediately visible and
     * counted as marked — without requiring the Class Teacher or Principal to mark them again.
     */
    fun buildMergedOverallAttendanceSummary(
        dateIso: String,
        students: List<Student>,
        classRecordsForDate: List<AttendanceRecord>,
        transportRecordsForDate: List<TransportAttendanceRecord>
    ): OverallAttendanceSummary {
        val groupedStudents = students.groupBy { it.className.trim() to it.section.trim().ifBlank { "A" } }
        val recordByClassSec = classRecordsForDate.associateBy { it.className.trim() to it.section.trim().ifBlank { "A" } }
        val allKeys = (groupedStudents.keys + recordByClassSec.keys)
            .sortedWith(compareBy({ it.first.toIntOrNull() ?: 99 }, { it.first }, { it.second }))

        val summaries = allKeys.map { (cls, sec) ->
            val classStudents = groupedStudents[cls to sec].orEmpty()
            val enrolled = classStudents.size
            val classRec = recordByClassSec[cls to sec]
            val busSummary = BusAttendanceCrossCheckHelper.buildClassCrossCheck(
                dateIso = dateIso,
                classStudents = classStudents,
                transportRecords = transportRecordsForDate,
                currentClassStatuses = classRec?.entries?.mapValues { AttendanceStatus.safeValueOf(it.value) }.orEmpty()
            )

            if (classRec != null) {
                // Merge any student marked by conductor/staff who wasn't in classRec.entries yet
                val mergedEntries = LinkedHashMap<String, AttendanceStatus>()
                classRec.entries.forEach { (sid, raw) ->
                    mergedEntries[sid] = AttendanceStatus.safeValueOf(raw)
                }
                busSummary.studentBadges.forEach { (sid, badge) ->
                    if (sid !in mergedEntries) {
                        mergedEntries[sid] = badge.suggestedClassStatus
                    }
                }
                val total = maxOf(enrolled, classRec.totalStudents.toInt(), mergedEntries.size)
                val present = mergedEntries.values.count { it == AttendanceStatus.PRESENT }
                val absent = mergedEntries.values.count { it == AttendanceStatus.ABSENT }
                val leave = mergedEntries.values.count { it == AttendanceStatus.LEAVE }
                val markerLabel = buildString {
                    append(classRec.markedByName.ifBlank { "शिक्षक" })
                    if (busSummary.hasBusAttendance) {
                        append(" + स्टाफ/बस (${busSummary.totalBusMarkedInClass})")
                    }
                }
                ClassSectionAttendanceSummary(
                    className = cls,
                    section = sec,
                    totalStudents = total,
                    presentCount = present,
                    absentCount = absent,
                    leaveCount = leave,
                    attendanceMarked = true,
                    markedByName = markerLabel,
                    markedByRole = classRec.markedByRole,
                    record = classRec,
                    markedByUid = classRec.resolvedMarkedByUid,
                    attendanceSourceRole = classRec.resolvedAttendanceSourceRole
                )
            } else if (busSummary.hasBusAttendance) {
                // Bus Staff / Conductor / Driver / Bus In-Charge already marked students in this class!
                // Immediately visible to Class Teacher & Principal without re-marking.
                val autoMarkedCount = busSummary.totalBusMarkedInClass
                val allCoveredByStaff = enrolled > 0 && autoMarkedCount >= enrolled
                val markerNames = busSummary.markedByLabels.joinToString(", ")
                val suffix = if (allCoveredByStaff) " (पूर्ण)" else " ($autoMarkedCount/$enrolled ऑटो-दर्ज)"
                val firstBadge = busSummary.studentBadges.values.firstOrNull()
                ClassSectionAttendanceSummary(
                    className = cls,
                    section = sec,
                    totalStudents = enrolled,
                    presentCount = busSummary.busPresentCount,
                    absentCount = busSummary.busAbsentCount,
                    leaveCount = 0,
                    attendanceMarked = true,
                    markedByName = "$markerNames$suffix",
                    markedByRole = firstBadge?.markedByRole?.name ?: StaffRole.BUS_STAFF.name,
                    record = null,
                    markedByUid = firstBadge?.markedByUid.orEmpty(),
                    attendanceSourceRole = firstBadge?.sourceRole ?: StaffRole.ATTENDANCE_SOURCE_BUS_STAFF
                )
            } else {
                ClassSectionAttendanceSummary(
                    className = cls,
                    section = sec,
                    totalStudents = enrolled,
                    presentCount = 0,
                    absentCount = 0,
                    leaveCount = 0,
                    attendanceMarked = false,
                    markedByName = "",
                    markedByRole = "",
                    record = null
                )
            }
        }

        val totalEnrolled = summaries.sumOf { it.totalStudents }
        val markedSummaries = summaries.filter { it.attendanceMarked }
        val totalMarkedStudents = markedSummaries.sumOf { it.presentCount + it.absentCount + it.leaveCount }
        val totalPresent = markedSummaries.sumOf { it.presentCount }
        val totalAbsent = markedSummaries.sumOf { it.absentCount }
        val totalLeave = markedSummaries.sumOf { it.leaveCount }

        return OverallAttendanceSummary(
            dateIso = dateIso,
            totalEnrolled = totalEnrolled,
            totalMarkedStudents = totalMarkedStudents,
            totalPresent = totalPresent,
            totalAbsent = totalAbsent,
            totalLeave = totalLeave,
            markedSectionsCount = markedSummaries.size,
            totalSectionsCount = summaries.size,
            classSummaries = summaries
        )
    }

    /**
     * Computes how many students in the active class are already marked by Conductor/Driver/Staff
     * vs how many remaining students still need Class Teacher marking.
     */
    fun computePreMarkedStaffBreakdown(
        classStudents: List<Student>,
        existingClassRecord: AttendanceRecord?,
        busBadges: Map<String, StudentBusAttendanceBadge>
    ): StaffPreMarkedBreakdown {
        var preMarkedByStaff = 0
        var markedByClassTeacher = 0
        var remainingUnmarked = 0

        classStudents.forEach { student ->
            val inClassRecord = existingClassRecord?.entries?.containsKey(student.id) == true
            val inStaffRecord = busBadges.containsKey(student.id)
            when {
                inStaffRecord && !inClassRecord -> preMarkedByStaff++
                inClassRecord -> markedByClassTeacher++
                else -> remainingUnmarked++
            }
        }

        return StaffPreMarkedBreakdown(
            totalStudents = classStudents.size,
            preMarkedByStaffCount = preMarkedByStaff,
            markedByClassTeacherCount = markedByClassTeacher,
            remainingUnmarkedCount = remainingUnmarked
        )
    }

    // --- TIMETABLE & TEACHER-SUBJECT MAPPING HELPERS ---

    /**
     * Detects if assigning [teacherUserId] / [teacherAuthUid] to [dayOfWeek] & [periodNumber]
     * conflicts with another class already scheduled for that teacher at the same time.
     */
    fun findTeacherTimetableConflict(
        entries: List<TimetableEntry>,
        dayOfWeek: SchoolDayOfWeek,
        periodNumber: Int,
        teacherUserId: String,
        teacherAuthUid: String = "",
        targetClassName: String,
        targetSection: String
    ): TimetableEntry? {
        return entries.firstOrNull { entry ->
            val sameSlot = entry.dayEnum == dayOfWeek && entry.periodNumber == periodNumber
            val differentClass = !(entry.className.equals(targetClassName.trim(), ignoreCase = true) &&
                entry.section.equals(targetSection.trim().ifBlank { "A" }, ignoreCase = true))
            val sameTeacher = (teacherUserId.isNotBlank() && entry.teacherUserId.equals(teacherUserId.trim(), ignoreCase = true)) ||
                (teacherAuthUid.isNotBlank() && entry.teacherAuthUid == teacherAuthUid.trim())
            sameSlot && differentClass && sameTeacher
        }
    }

    /**
     * Builds a Day -> PeriodNumber -> TimetableEntry lookup map for a specific Class & Section.
     */
    fun buildClassWeeklyTimetable(
        entries: List<TimetableEntry>,
        className: String,
        section: String
    ): Map<SchoolDayOfWeek, Map<Int, TimetableEntry>> {
        val filtered = entries.filter {
            it.className.equals(className.trim(), ignoreCase = true) &&
                it.section.equals(section.trim().ifBlank { "A" }, ignoreCase = true)
        }
        return SchoolDayOfWeek.entries.associateWith { day ->
            filtered.filter { it.dayEnum == day }.associateBy { it.periodNumber }
        }
    }

    /**
     * Builds a Day -> PeriodNumber -> TimetableEntry lookup map for a specific Teacher.
     */
    fun buildTeacherWeeklyTimetable(
        entries: List<TimetableEntry>,
        teacherUserId: String,
        teacherAuthUid: String = ""
    ): Map<SchoolDayOfWeek, Map<Int, TimetableEntry>> {
        val filtered = entries.filter { entry ->
            (teacherUserId.isNotBlank() && entry.teacherUserId.equals(teacherUserId.trim(), ignoreCase = true)) ||
                (teacherAuthUid.isNotBlank() && entry.teacherAuthUid == teacherAuthUid.trim())
        }
        return SchoolDayOfWeek.entries.associateWith { day ->
            filtered.filter { it.dayEnum == day }.associateBy { it.periodNumber }
        }
    }

    /**
     * Counts how many weekly timetable periods are already scheduled for a Teacher-Subject-Class mapping.
     */
    fun countScheduledPeriodsForMapping(
        entries: List<TimetableEntry>,
        mapping: TeacherSubjectMapping
    ): Int = entries.count { entry ->
        entry.className.equals(mapping.className.trim(), ignoreCase = true) &&
            entry.section.equals(mapping.section.trim().ifBlank { "A" }, ignoreCase = true) &&
            entry.subjectName.equals(mapping.subjectName.trim(), ignoreCase = true) &&
            entry.teacherUserId.equals(mapping.teacherUserId.trim(), ignoreCase = true)
    }

    /**
     * Returns active mappings for a specific Class & Section sorted by subject name.
     */
    fun mappingsForClass(
        mappings: List<TeacherSubjectMapping>,
        className: String,
        section: String
    ): List<TeacherSubjectMapping> = mappings
        .filter {
            it.active &&
                it.className.equals(className.trim(), ignoreCase = true) &&
                it.section.equals(section.trim().ifBlank { "A" }, ignoreCase = true)
        }
        .sortedBy { it.subjectName.lowercase() }
}

data class StaffPreMarkedBreakdown(
    val totalStudents: Int,
    val preMarkedByStaffCount: Int,
    val markedByClassTeacherCount: Int,
    val remainingUnmarkedCount: Int
) {
    val allCoveredWithoutManualReEntry: Boolean
        get() = totalStudents > 0 && remainingUnmarkedCount == 0
}
