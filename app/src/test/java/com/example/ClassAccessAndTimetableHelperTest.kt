package com.example

import com.example.data.model.AttendanceDelegation
import com.example.data.model.AttendanceRecord
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableEntry
import com.example.data.model.TransportAttendanceRecord
import com.example.data.repository.BusAttendanceCrossCheckHelper
import com.example.util.ClassAccessAndTimetableHelper
import com.example.util.TeacherIdentitySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassAccessAndTimetableHelperTest {

    private val stu8A1 = Student(id = "s1", name = "Aarav", className = "8", section = "A")
    private val stu8A2 = Student(id = "s2", name = "Diya", className = "8", section = "A")
    private val stu9B1 = Student(id = "s3", name = "Kabir", className = "9", section = "B")

    private val assignment8A = ClassTeacherAssignment(
        id = "asgn_8_A",
        className = "8",
        section = "A",
        teacherUserId = "TCH-1001",
        teacherAuthUid = "uid_sunita",
        teacherName = "Sunita Sharma",
        teacherEmail = "sunita@school.edu",
        active = true
    )

    private val assignment9B = ClassTeacherAssignment(
        id = "asgn_9_B",
        className = "9",
        section = "B",
        teacherUserId = "TCH-1002",
        teacherAuthUid = "uid_rajesh",
        teacherName = "Rajesh Joshi",
        teacherEmail = "rajesh@school.edu",
        active = true
    )

    @Test
    fun classTeacherStrictlyAccessesOnlyAssignedClassStudents() {
        val scope = ClassAccessAndTimetableHelper.resolveTeacherClassAccess(
            effectiveRole = StaffRole.TEACHER,
            identity = TeacherIdentitySnapshot(
                uniqueUserId = "TCH-1001",
                authUid = "uid_sunita",
                email = "sunita@school.edu"
            ),
            dateIso = "2026-11-26",
            assignments = listOf(assignment8A, assignment9B),
            delegations = emptyList()
        )

        assertTrue(scope.isRestrictedToAssignedClasses)
        assertTrue(scope.canAccessClass("8", "A"))
        assertFalse(scope.canAccessClass("9", "B"))
        assertFalse(scope.canAccessClass("10", "A"))

        val visibleStudents = scope.filterAccessibleStudents(listOf(stu8A1, stu8A2, stu9B1))
        assertEquals(listOf("s1", "s2"), visibleStudents.map { it.id })
    }

    @Test
    fun unassignedTeacherHasZeroClassAccessUntilPrincipalAssignsOrDelegates() {
        val scope = ClassAccessAndTimetableHelper.resolveTeacherClassAccess(
            effectiveRole = StaffRole.TEACHER,
            identity = TeacherIdentitySnapshot(uniqueUserId = "TCH-9999", email = "new@school.edu"),
            dateIso = "2026-11-26",
            assignments = listOf(assignment8A, assignment9B),
            delegations = emptyList()
        )

        assertTrue(scope.isRestrictedToAssignedClasses)
        assertFalse(scope.hasAnyAccess)
        assertTrue(scope.filterAccessibleStudents(listOf(stu8A1, stu9B1)).isEmpty())
    }

    @Test
    fun substituteDelegationGrantsTemporaryClassAccessForDateRangeAndExpiresOutsideRange() {
        val delegation = AttendanceDelegation(
            id = "del_1",
            className = "8",
            section = "A",
            dateIso = "2026-11-26",
            endDateIso = "2026-11-27",
            absentTeacherUserId = "TCH-1001",
            absentTeacherName = "Sunita Sharma",
            substituteTeacherUserId = "TCH-1002",
            substituteTeacherAuthUid = "uid_rajesh",
            substituteTeacherName = "Rajesh Joshi",
            substituteTeacherEmail = "rajesh@school.edu",
            reason = "Medical leave",
            active = true
        )

        val rajeshIdentity = TeacherIdentitySnapshot(
            uniqueUserId = "TCH-1002",
            authUid = "uid_rajesh",
            email = "rajesh@school.edu"
        )

        val scopeOnActiveDay = ClassAccessAndTimetableHelper.resolveTeacherClassAccess(
            effectiveRole = StaffRole.TEACHER,
            identity = rajeshIdentity,
            dateIso = "2026-11-26",
            assignments = listOf(assignment8A, assignment9B),
            delegations = listOf(delegation)
        )
        assertTrue(scopeOnActiveDay.canAccessClass("9", "B"))
        assertTrue(scopeOnActiveDay.canAccessClass("8", "A"))
        assertTrue(scopeOnActiveDay.isDelegatedClass("8", "A"))
        assertFalse(scopeOnActiveDay.isDelegatedClass("9", "B"))
        assertEquals("Medical leave", scopeOnActiveDay.delegationFor("8", "A")?.reason)

        // Next week (expired): Rajesh loses access to 8-A automatically
        val scopeAfterExpiry = ClassAccessAndTimetableHelper.resolveTeacherClassAccess(
            effectiveRole = StaffRole.TEACHER,
            identity = rajeshIdentity,
            dateIso = "2026-11-28",
            assignments = listOf(assignment8A, assignment9B),
            delegations = listOf(delegation)
        )
        assertFalse(scopeAfterExpiry.canAccessClass("8", "A"))
        assertTrue(scopeAfterExpiry.canAccessClass("9", "B"))

        // Revoked delegation denies access even on the same date
        val scopeRevoked = ClassAccessAndTimetableHelper.resolveTeacherClassAccess(
            effectiveRole = StaffRole.TEACHER,
            identity = rajeshIdentity,
            dateIso = "2026-11-26",
            assignments = listOf(assignment8A, assignment9B),
            delegations = listOf(delegation.copy(active = false))
        )
        assertFalse(scopeRevoked.canAccessClass("8", "A"))
    }

    @Test
    fun principalHasUnrestrictedSchoolWideAccess() {
        val scope = ClassAccessAndTimetableHelper.resolveTeacherClassAccess(
            effectiveRole = StaffRole.PRINCIPAL,
            identity = TeacherIdentitySnapshot(uniqueUserId = "PRN-0001"),
            dateIso = "2026-11-26",
            assignments = listOf(assignment8A),
            delegations = emptyList()
        )
        assertFalse(scope.isRestrictedToAssignedClasses)
        assertTrue(scope.canAccessClass("8", "A"))
        assertTrue(scope.canAccessClass("12", "C"))
        assertEquals(3, scope.filterAccessibleStudents(listOf(stu8A1, stu8A2, stu9B1)).size)
    }

    @Test
    fun conductorMarkedAttendanceAutoMergesSoClassTeacherAndPrincipalDoNotNeedToReMark() {
        val dateIso = "2026-11-26"
        val conductorRecord = TransportAttendanceRecord(
            id = "tr_1",
            dateIso = dateIso,
            routeId = "r1",
            routeNo = "Route-01",
            busNumber = "MP-42-P-1024",
            tripType = "MORNING_PICKUP",
            totalStudents = 2,
            boardedCount = 1,
            absentCount = 1,
            entries = mapOf("s1" to "BOARDED", "s2" to "ABSENT"),
            entryTimestamps = mapOf("s1" to "08:05 AM", "s2" to "08:05 AM"),
            markedByUid = "conductor_uid_1",
            markedByName = "Suresh Verma",
            markedByRole = "CONDUCTOR"
        )

        // No manual class attendance submitted yet by class teacher or principal
        val mergedSummary = ClassAccessAndTimetableHelper.buildMergedOverallAttendanceSummary(
            dateIso = dateIso,
            students = listOf(stu8A1, stu8A2, stu9B1),
            classRecordsForDate = emptyList(),
            transportRecordsForDate = listOf(conductorRecord)
        )

        val class8ASummary = mergedSummary.classSummaries.first { it.className == "8" && it.section == "A" }
        assertTrue(class8ASummary.attendanceMarked)
        assertEquals(1, class8ASummary.presentCount)
        assertEquals(1, class8ASummary.absentCount)
        assertTrue(class8ASummary.markedByName.contains("Suresh Verma"))
        assertEquals(1, mergedSummary.markedSectionsCount)

        // Breakdown confirms zero remaining unmarked students in Class 8-A
        val busBadges = BusAttendanceCrossCheckHelper.buildClassCrossCheck(
            dateIso = dateIso,
            classStudents = listOf(stu8A1, stu8A2),
            transportRecords = listOf(conductorRecord),
            currentClassStatuses = emptyMap()
        ).studentBadges

        val breakdown = ClassAccessAndTimetableHelper.computePreMarkedStaffBreakdown(
            classStudents = listOf(stu8A1, stu8A2),
            existingClassRecord = null,
            busBadges = busBadges
        )
        assertEquals(2, breakdown.preMarkedByStaffCount)
        assertEquals(0, breakdown.remainingUnmarkedCount)
        assertTrue(breakdown.allCoveredWithoutManualReEntry)
    }

    @Test
    fun timetableDetectsTeacherDoubleBookingConflictsAndCountsMappedPeriods() {
        val entries = listOf(
            TimetableEntry(
                id = "tt_8A_MON_1",
                className = "8",
                section = "A",
                dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 1,
                subjectName = "गणित (Mathematics)",
                teacherUserId = "TCH-1001",
                teacherAuthUid = "uid_sunita",
                teacherName = "Sunita Sharma"
            ),
            TimetableEntry(
                id = "tt_8A_TUE_1",
                className = "8",
                section = "A",
                dayOfWeek = SchoolDayOfWeek.TUESDAY.name,
                periodNumber = 1,
                subjectName = "गणित (Mathematics)",
                teacherUserId = "TCH-1001",
                teacherAuthUid = "uid_sunita",
                teacherName = "Sunita Sharma"
            )
        )

        // Scheduling Sunita in Class 9-B on Monday Period 1 MUST report a conflict with Class 8-A
        val conflict = ClassAccessAndTimetableHelper.findTeacherTimetableConflict(
            entries = entries,
            dayOfWeek = SchoolDayOfWeek.MONDAY,
            periodNumber = 1,
            teacherUserId = "TCH-1001",
            teacherAuthUid = "uid_sunita",
            targetClassName = "9",
            targetSection = "B"
        )
        assertNotNull(conflict)
        assertEquals("8-A", conflict?.classSectionKey)

        // Updating the SAME slot (Class 8-A Monday Period 1) is NOT a conflict
        val sameSlotEdit = ClassAccessAndTimetableHelper.findTeacherTimetableConflict(
            entries = entries,
            dayOfWeek = SchoolDayOfWeek.MONDAY,
            periodNumber = 1,
            teacherUserId = "TCH-1001",
            teacherAuthUid = "uid_sunita",
            targetClassName = "8",
            targetSection = "A"
        )
        assertNull(sameSlotEdit)

        // Scheduling Sunita in Class 9-B on Monday Period 2 has NO conflict
        val freeSlot = ClassAccessAndTimetableHelper.findTeacherTimetableConflict(
            entries = entries,
            dayOfWeek = SchoolDayOfWeek.MONDAY,
            periodNumber = 2,
            teacherUserId = "TCH-1001",
            teacherAuthUid = "uid_sunita",
            targetClassName = "9",
            targetSection = "B"
        )
        assertNull(freeSlot)

        // Scheduled period counting for mapping
        val mapping = TeacherSubjectMapping(
            id = "m1",
            teacherUserId = "TCH-1001",
            teacherName = "Sunita Sharma",
            subjectName = "गणित (Mathematics)",
            className = "8",
            section = "A",
            periodsPerWeek = 6
        )
        assertEquals(2, ClassAccessAndTimetableHelper.countScheduledPeriodsForMapping(entries, mapping))
    }
}
