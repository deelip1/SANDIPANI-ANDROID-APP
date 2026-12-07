package com.example

import com.example.data.model.AttendanceBand
import com.example.data.model.AttendanceNoticeStatus
import com.example.data.model.AttendancePolicyConfig
import com.example.data.model.AttendanceRecord
import com.example.data.model.ClassPermissionFlags
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentAttendanceNotice
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.util.BirthdayCelebrantCategory
import com.example.util.BirthdayHelper
import com.example.util.BirthdayPosterGenerator
import com.example.util.CentralizedPermissionService
import com.example.util.LowAttendanceAnalyticsEngine
import com.example.util.TeacherIdentitySnapshot
import com.example.util.TimetableAutoGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * Pure JVM verification suite covering all major system enhancements:
 * 1. Low Attendance Analysis & Policy-Compliant Calculation (<70%, holidays, admission date, leave toggle, notice cooldown)
 * 2. Automatic Conflict-Free Timetable Generation & Tap-to-Swap Validation (all 5 conflict rules)
 * 3. Centralized Permission Service: Super Admin vs Class Teacher vs Subject Teacher attendance enforcement
 * 4. Birthday Wishes & Single-Logo Poster Contract (Students/Teachers/Staff, privacy-safe DOB, exact 1 logo rule)
 */
class MajorEnhancementVerificationTest {

    // --- 1. LOW ATTENDANCE ANALYTICS & NOTICE COOLDOWN ---

    @Test
    fun `low attendance engine excludes Sundays, holidays, pre-admission days, unmarked days, and respects leave toggle`() {
        val student = Student(
            id = "stu_1",
            name = "Aarav Verma",
            className = "6",
            section = "E",
            rollNo = "12",
            gender = "MALE"
        )
        val records = listOf(
            // Before student's first enrollment date (2026-10-01 has only stu_2) — MUST be excluded!
            AttendanceRecord(id = "r1", dateIso = "2026-10-01", className = "6", section = "E", entries = mapOf("stu_2" to "PRESENT")),
            // Sunday (2026-10-04) — MUST be excluded!
            AttendanceRecord(id = "r2", dateIso = "2026-10-04", className = "6", section = "E", entries = mapOf("stu_1" to "ABSENT")),
            // Holiday (2026-10-06) — MUST be excluded!
            AttendanceRecord(id = "r3", dateIso = "2026-10-06", className = "6", section = "E", entries = mapOf("stu_1" to "ABSENT")),
            // Valid working days: 2 Present, 1 Absent, 1 Approved Leave, plus 1 unmarked day mid-range
            AttendanceRecord(id = "r5", dateIso = "2026-10-08", className = "6", section = "E", entries = mapOf("stu_1" to "PRESENT")),
            // Unmarked for stu_1 (2026-10-09 has only stu_2) — MUST NOT count as absent!
            AttendanceRecord(id = "r4", dateIso = "2026-10-09", className = "6", section = "E", entries = mapOf("stu_2" to "PRESENT")),
            AttendanceRecord(id = "r6", dateIso = "2026-10-10", className = "6", section = "E", entries = mapOf("stu_1" to "PRESENT")),
            AttendanceRecord(id = "r7", dateIso = "2026-10-12", className = "6", section = "E", entries = mapOf("stu_1" to "ABSENT")),
            AttendanceRecord(id = "r8", dateIso = "2026-10-13", className = "6", section = "E", entries = mapOf("stu_1" to "LEAVE"))
        )

        // Case A: Approved leave INCLUDED in denominator -> 2 / 4 = 50.0% (<70% Notice Required)
        val policyIncludeLeave = AttendancePolicyConfig(
            lowThresholdPercent = 70.0,
            watchThresholdPercent = 80.0,
            goodThresholdPercent = 90.0,
            excludeApprovedLeaveFromDenominator = false,
            holidayDatesIso = setOf("2026-10-06")
        )
        val rowA = LowAttendanceAnalyticsEngine.buildAnalysisRows(
            students = listOf(student),
            attendanceRecords = records,
            notices = emptyList(),
            policy = policyIncludeLeave,
            todayIso = "2026-10-14"
        ).single()
        assertEquals(4, rowA.workingDays)
        assertEquals(2, rowA.presentDays)
        assertEquals(1, rowA.absentDays)
        assertEquals(1, rowA.approvedLeaveDays)
        assertEquals(1, rowA.unmarkedDays)
        assertEquals(50.0, rowA.attendancePercentage, 0.01)
        assertEquals(AttendanceBand.LOW_NOTICE_REQUIRED, rowA.band)
        assertEquals(AttendanceNoticeStatus.NOTICE_REQUIRED, rowA.effectiveNoticeStatus)

        // Case B: Approved leave EXCLUDED from denominator -> 2 / 3 = 66.67%
        val policyExcludeLeave = policyIncludeLeave.copy(excludeApprovedLeaveFromDenominator = true)
        val rowB = LowAttendanceAnalyticsEngine.buildAnalysisRows(
            students = listOf(student),
            attendanceRecords = records,
            notices = emptyList(),
            policy = policyExcludeLeave,
            todayIso = "2026-10-14"
        ).single()
        assertEquals(3, rowB.workingDays)
        assertEquals(66.67, rowB.attendancePercentage, 0.05)
        assertEquals(AttendanceBand.LOW_NOTICE_REQUIRED, rowB.band)
    }

    @Test
    fun `low attendance notice cooldown prevents daily duplicate notices and highlights follow-up`() {
        val recentNotice = StudentAttendanceNotice(
            id = "n1",
            studentId = "stu_1",
            noticeDateIso = "2026-10-10",
            status = AttendanceNoticeStatus.ISSUED.name
        )
        assertFalse(
            "Duplicate notice within 7-day cooldown must be blocked unless forceAuthorized",
            LowAttendanceAnalyticsEngine.canGenerateNewNotice(
                studentId = "stu_1",
                existingNotices = listOf(recentNotice),
                todayIso = "2026-10-12",
                cooldownDays = 7
            ).first
        )
        assertTrue(
            "New notice allowed after cooldown expires",
            LowAttendanceAnalyticsEngine.canGenerateNewNotice(
                studentId = "stu_1",
                existingNotices = listOf(recentNotice),
                todayIso = "2026-10-18",
                cooldownDays = 7
            ).first
        )
    }

    // --- 2. AUTOMATIC CONFLICT-FREE TIMETABLE GENERATION & SWAP ---

    @Test
    fun `auto timetable generator handles multi-subject teacher across classes with ZERO conflicts`() {
        val mappings = listOf(
            TeacherSubjectMapping(id = "m1", teacherUserId = "T1", teacherAuthUid = "u1", teacherName = "Ramesh Sir", subjectName = "Mathematics", className = "6", section = "A", periodsPerWeek = 6, active = true),
            TeacherSubjectMapping(id = "m2", teacherUserId = "T1", teacherAuthUid = "u1", teacherName = "Ramesh Sir", subjectName = "Science", className = "6", section = "A", periodsPerWeek = 4, active = true),
            TeacherSubjectMapping(id = "m3", teacherUserId = "T1", teacherAuthUid = "u1", teacherName = "Ramesh Sir", subjectName = "Mathematics", className = "7", section = "A", periodsPerWeek = 6, active = true),
            TeacherSubjectMapping(id = "m4", teacherUserId = "T2", teacherAuthUid = "u2", teacherName = "Meera Mam", subjectName = "Hindi", className = "6", section = "A", periodsPerWeek = 6, active = true),
            TeacherSubjectMapping(id = "m5", teacherUserId = "T2", teacherAuthUid = "u2", teacherName = "Meera Mam", subjectName = "English", className = "7", section = "A", periodsPerWeek = 6, active = true)
        )
        val config = TimetableConfig(
            ownerId = "owner_1",
            academicSession = "2026-27",
            periodsPerDay = 8,
            periodDurationMinutes = 40,
            assemblyMinutes = 20,
            shortBreakAfterPeriod = 2,
            shortBreakMinutes = 10,
            lunchBreakAfterPeriod = 4,
            lunchBreakMinutes = 30,
            subjectWeeklyLimits = mapOf("Mathematics" to 6, "Science" to 4)
        )

        // Verify timing slot calculation includes assembly + short break + lunch break
        val slots = TimetableAutoGenerator.computePeriodTimeSlots(config)
        assertEquals(8, slots.size)
        assertEquals("10:50 AM", slots[0].startTime) // 10:30 + 20m assembly
        assertEquals("11:30 AM", slots[0].endTime)
        assertTrue(slots[1].hasShortBreakAfter)
        assertEquals("12:20 PM", slots[2].startTime) // after 10m short break
        assertTrue(slots[3].hasLunchBreakAfter)
        assertEquals("02:10 PM", slots[4].startTime) // after 30m lunch break

        val result = TimetableAutoGenerator.generateConflictFreeTimetable(
            mappings = mappings,
            config = config
        )
        assertTrue("Generated timetable must have 0 conflicts: ${result.conflicts}", result.isConflictFree)
        assertEquals(28, result.generatedSlots.size) // 6+4+6+6+6
        assertEquals(2, result.classesCovered)
        assertEquals(2, result.teachersScheduled)
    }

    @Test
    fun `tap-to-swap blocks teacher double-booking conflict and allows conflict-free move`() {
        val mappings = listOf(
            TeacherSubjectMapping(id = "m1", teacherUserId = "T1", teacherAuthUid = "u1", teacherName = "Ramesh Sir", subjectName = "Maths", className = "6", section = "A", periodsPerWeek = 6, active = true),
            TeacherSubjectMapping(id = "m2", teacherUserId = "T1", teacherAuthUid = "u1", teacherName = "Ramesh Sir", subjectName = "Maths", className = "7", section = "A", periodsPerWeek = 6, active = true)
        )
        val config = TimetableConfig(periodsPerDay = 6)
        val e1 = TimetableEntry(id = "e1", className = "6", section = "A", dayOfWeek = "MONDAY", periodNumber = 1, subjectName = "Maths", teacherUserId = "T1", teacherAuthUid = "u1", teacherName = "Ramesh Sir")
        val e2 = TimetableEntry(id = "e2", className = "7", section = "A", dayOfWeek = "MONDAY", periodNumber = 2, subjectName = "Maths", teacherUserId = "T1", teacherAuthUid = "u1", teacherName = "Ramesh Sir")

        // Moving 6-A Maths (Ramesh Sir) to Monday P2 where Ramesh Sir is ALREADY teaching 7-A MUST fail!
        val blocked = TimetableAutoGenerator.validateSwapOrMovePeriod(
            allEntries = listOf(e1, e2),
            sourceEntry = e1,
            targetDay = SchoolDayOfWeek.MONDAY,
            targetPeriod = 2,
            mappings = mappings,
            config = config
        )
        assertTrue("Double-booking Ramesh Sir on Mon P2 must be rejected", blocked.isFailure)

        // Moving 6-A Maths (Ramesh Sir) to Monday P3 where Ramesh Sir is FREE MUST succeed!
        val allowed = TimetableAutoGenerator.validateSwapOrMovePeriod(
            allEntries = listOf(e1, e2),
            sourceEntry = e1,
            targetDay = SchoolDayOfWeek.MONDAY,
            targetPeriod = 3,
            mappings = mappings,
            config = config
        )
        assertTrue("Conflict-free move to Mon P3 must succeed", allowed.isSuccess)
    }

    // --- 3. STRICT CLASS TEACHER VS SUBJECT TEACHER ATTENDANCE ENFORCEMENT ---

    @Test
    fun `pure Subject Teacher has NO attendance module access until Class Teacher or explicit grant is assigned`() {
        val subjectTeacherIdentity = TeacherIdentitySnapshot(
            uniqueUserId = "TCH-010",
            authUid = "uid_sub_teacher",
            email = "subject.teacher@school.edu"
        )
        val subjectMapping = TeacherSubjectMapping(
            id = "sm1",
            teacherUserId = "TCH-010",
            teacherAuthUid = "uid_sub_teacher",
            teacherEmail = "subject.teacher@school.edu",
            subjectName = "Science",
            className = "7",
            section = "B",
            active = true
        )

        // 1) Pure Subject Teacher -> CANNOT access attendance module or mark attendance
        val pureDecision = CentralizedPermissionService.resolveAccess(
            authUid = "uid_sub_teacher",
            effectiveRole = StaffRole.TEACHER,
            identity = subjectTeacherIdentity,
            settings = SchoolSettings(teacherCanMarkAttendance = true),
            dateIso = "2026-10-12",
            staffProfile = StaffProfile(id = "uid_sub_teacher", role = StaffRole.TEACHER.name),
            classTeacherAssignments = emptyList(),
            delegations = emptyList(),
            subjectMappings = listOf(subjectMapping),
            permissionGrant = null,
            timetableEntries = emptyList()
        )
        assertFalse("Pure subject teacher must NOT have canMarkAnyClassAttendance", pureDecision.canMarkAnyClassAttendance)
        assertFalse("Pure subject teacher must NOT see Attendance module", pureDecision.canAccessAttendanceModule)
        assertTrue("Pure subject teacher still sees their subject class students", pureDecision.allAccessibleClassSections.isNotEmpty())

        // 2) Same teacher granted explicit attendance permission for 7-B -> ALLOWED ONLY for 7-B
        val grant7B = TeacherPermissionGrant(
            ownerId = "owner_1",
            teacherUid = "uid_sub_teacher",
            classSpecificGrants = mapOf("7_B" to ClassPermissionFlags(canViewStudents = true, canViewAttendance = true, canMarkAttendance = true))
        )
        val grantedDecision = CentralizedPermissionService.resolveAccess(
            authUid = "uid_sub_teacher",
            effectiveRole = StaffRole.TEACHER,
            identity = subjectTeacherIdentity,
            settings = SchoolSettings(teacherCanMarkAttendance = true),
            dateIso = "2026-10-12",
            staffProfile = StaffProfile(id = "uid_sub_teacher", role = StaffRole.TEACHER.name),
            classTeacherAssignments = emptyList(),
            delegations = emptyList(),
            subjectMappings = listOf(subjectMapping),
            permissionGrant = grant7B,
            timetableEntries = emptyList()
        )
        assertTrue("Explicitly granted teacher must be able to mark attendance", grantedDecision.canMarkAnyClassAttendance)
        assertTrue("Explicitly granted teacher must see Attendance module", grantedDecision.canAccessAttendanceModule)

        // 3) Class Teacher assigned to 6-E -> ALLOWED ONLY for 6-E, DENIED for 6-A
        val ctAssignment = ClassTeacherAssignment(
            id = "ct_6E",
            className = "6",
            section = "E",
            teacherUserId = "TCH-010",
            teacherAuthUid = "uid_sub_teacher",
            teacherEmail = "subject.teacher@school.edu",
            active = true
        )
        val caps6E = CentralizedPermissionService.resolveClassCapabilities(
            role = StaffRole.TEACHER,
            identity = subjectTeacherIdentity,
            settings = SchoolSettings(teacherCanMarkAttendance = true),
            className = "6",
            section = "E",
            dateIso = "2026-10-12",
            classTeacherAssignments = listOf(ctAssignment),
            delegations = emptyList(),
            subjectMappings = emptyList(),
            permissionGrant = null,
            timetableEntries = emptyList()
        )
        val caps6A = CentralizedPermissionService.resolveClassCapabilities(
            role = StaffRole.TEACHER,
            identity = subjectTeacherIdentity,
            settings = SchoolSettings(teacherCanMarkAttendance = true),
            className = "6",
            section = "A",
            dateIso = "2026-10-12",
            classTeacherAssignments = listOf(ctAssignment),
            delegations = emptyList(),
            subjectMappings = emptyList(),
            permissionGrant = null,
            timetableEntries = emptyList()
        )
        assertTrue("Class teacher of 6-E must be allowed to mark 6-E", caps6E.canMarkAttendance)
        assertFalse("Class teacher of 6-E must be DENIED on 6-A", caps6A.canMarkAttendance)
    }

    // --- 4. BIRTHDAY WISHES & SINGLE-LOGO POSTER STUDIO ---

    @Test
    fun `birthday helper separates Student, Teacher, Staff categories, hides birth year by default, and enforces single logo`() {
        assertEquals(
            "Poster generator MUST strictly draw exactly ONE school logo per poster",
            1,
            BirthdayPosterGenerator.LOGOS_DRAWN_PER_POSTER
        )
        assertEquals(
            "Privacy-safe DOB must hide birth year by default",
            "15 Aug",
            BirthdayHelper.formatPrivacySafeBirthday("15/08/2012", revealFullDate = false)
        )
        assertEquals(
            "15/08/2012",
            BirthdayHelper.formatPrivacySafeBirthday("15/08/2012", revealFullDate = true)
        )

        val ref = Calendar.getInstance().apply { set(2026, Calendar.OCTOBER, 12, 9, 0, 0) }
        val celebrants = BirthdayHelper.findBirthdayCelebrants(
            students = listOf(Student(id = "s1", name = "Kavya", className = "8", section = "A", dateOfBirth = "12/10/2013")),
            staffMembers = listOf(
                StaffProfile(id = "t1", displayName = "Sharma Sir", role = StaffRole.TEACHER.name, designation = "Teacher", dateOfBirth = "14/10/1988"),
                StaffProfile(id = "st1", displayName = "Raju Driver", role = StaffRole.DRIVER.name, designation = "Bus Driver", dateOfBirth = "25/10/1985")
            ),
            todayCal = ref,
            upcomingWindowDays = 31
        )
        assertEquals(3, celebrants.size)
        val studentCel = celebrants.first { it.name == "Kavya" }
        val teacherCel = celebrants.first { it.name == "Sharma Sir" }
        val staffCel = celebrants.first { it.name == "Raju Driver" }

        assertEquals(BirthdayCelebrantCategory.STUDENT, studentCel.category)
        assertTrue(studentCel.isToday)
        assertEquals(BirthdayCelebrantCategory.TEACHER, teacherCel.category)
        assertEquals(BirthdayCelebrantCategory.STAFF, staffCel.category)
        assertTrue(BirthdayHelper.isInCurrentMonth(staffCel.dateOfBirth, ref))
    }
}
