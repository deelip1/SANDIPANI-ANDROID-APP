package com.example

import com.example.data.model.AccountStatus
import com.example.data.model.AppNotification
import com.example.data.model.NotificationExpiryPreset
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.StaffRole
import com.example.data.model.TeacherArrangement
import com.example.data.model.TeacherRegistration
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableEntry
import com.example.data.model.WorkspaceAccessState
import com.example.util.OfflineFastStartHelper
import com.example.util.TeacherActivationStatus
import com.example.util.TeacherRecordSource
import com.example.util.TimetableArrangementEngine
import com.example.util.UnifiedTeacherRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableArrangementAndOfflineTest {

    private fun makeTeacher(
        id: String,
        name: String,
        uid: String = "uid_$id",
        email: String = "${id.lowercase()}@school.edu"
    ) = UnifiedTeacherRecord(
        canonicalKey = "KEY_$id",
        fullName = name,
        normalizedEmail = email,
        mobileNumber = "9876543210",
        staffId = id,
        authUid = uid,
        role = StaffRole.TEACHER,
        designation = "Teacher",
        department = "Academics",
        source = TeacherRecordSource.ADMIN_CREATED,
        approvalStatus = AccountStatus.APPROVED,
        activationStatus = TeacherActivationStatus.ACTIVATED,
        isActive = true,
        classTeacherSections = emptyList(),
        assignedClasses = emptyList(),
        assignedSubjects = emptyList()
    )

    @Test
    fun generateTimetableFromMappings_zeroTeacherOrClassDoubleBooking() {
        val mappings = listOf(
            TeacherSubjectMapping(
                id = "m1",
                teacherUserId = "T001",
                teacherAuthUid = "uid_T001",
                teacherName = "Ramesh Sharma",
                subjectName = "Mathematics",
                className = "6",
                section = "A",
                periodsPerWeek = 6,
                active = true
            ),
            TeacherSubjectMapping(
                id = "m2",
                teacherUserId = "T001",
                teacherAuthUid = "uid_T001",
                teacherName = "Ramesh Sharma",
                subjectName = "Mathematics",
                className = "7",
                section = "A",
                periodsPerWeek = 6,
                active = true
            ),
            TeacherSubjectMapping(
                id = "m3",
                teacherUserId = "T002",
                teacherAuthUid = "uid_T002",
                teacherName = "Sunita Verma",
                subjectName = "Science",
                className = "6",
                section = "A",
                periodsPerWeek = 6,
                active = true
            )
        )

        val plan = TimetableArrangementEngine.generateTimetableFromSubjectMappings(
            mappings = mappings,
            preserveExisting = false
        )

        assertEquals(18, plan.generatedSlots.size)
        assertTrue(plan.unplacedMappings.isEmpty())
        assertEquals(2, plan.classesCovered)
        assertEquals(2, plan.teachersScheduled)

        // Verify zero class double-booking
        val classSlotKeys = plan.generatedSlots.map { Triple("${it.className}-${it.section}", it.dayOfWeek, it.periodNumber) }
        assertEquals(classSlotKeys.size, classSlotKeys.toSet().size)

        // Verify zero teacher double-booking
        val teacherSlotKeys = plan.generatedSlots.map { Triple(it.teacherUserId, it.dayOfWeek, it.periodNumber) }
        assertEquals(teacherSlotKeys.size, teacherSlotKeys.toSet().size)
    }

    @Test
    fun findFreeTeachersForSlot_excludesBusyAbsentAndAlreadyArrangedTeachers() {
        val t1Absent = makeTeacher("T001", "Absent Teacher")
        val t2BusyRegular = makeTeacher("T002", "Regular Busy Teacher")
        val t3BusyArranged = makeTeacher("T003", "Already Arranged Teacher")
        val t4FreeHighLoad = makeTeacher("T004", "Free High Load Teacher")
        val t5FreeZeroLoad = makeTeacher("T005", "Free Zero Load Teacher")

        val regularEntries = listOf(
            // Absent teacher teaches Class 6-A in P1
            TimetableEntry(
                id = "e1", className = "6", section = "A", dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 1, subjectName = "Maths", teacherUserId = "T001", teacherAuthUid = "uid_T001", teacherName = "Absent Teacher"
            ),
            // T002 is busy in Class 7-A in P1
            TimetableEntry(
                id = "e2", className = "7", section = "A", dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 1, subjectName = "English", teacherUserId = "T002", teacherAuthUid = "uid_T002", teacherName = "Regular Busy Teacher"
            ),
            // T004 is FREE in P1, but teaches P2 & P3 today (load = 2)
            TimetableEntry(
                id = "e3", className = "8", section = "A", dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 2, subjectName = "Hindi", teacherUserId = "T004", teacherAuthUid = "uid_T004", teacherName = "Free High Load Teacher"
            ),
            TimetableEntry(
                id = "e4", className = "8", section = "B", dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 3, subjectName = "Hindi", teacherUserId = "T004", teacherAuthUid = "uid_T004", teacherName = "Free High Load Teacher"
            )
        )

        val arrangements = listOf(
            // T003 is already covering another class in P1 on 2026-12-07
            TeacherArrangement(
                id = "a1", dateIso = "2026-12-07", dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 1, className = "5", section = "A", subjectName = "EVS",
                absentTeacherUserId = "T099", absentTeacherName = "Other Absent",
                substituteTeacherUserId = "T003", substituteTeacherAuthUid = "uid_T003",
                substituteTeacherName = "Already Arranged Teacher", active = true
            )
        )

        val free = TimetableArrangementEngine.findFreeTeachersForSlot(
            dateIso = "2026-12-07",
            dayOfWeek = SchoolDayOfWeek.MONDAY,
            periodNumber = 1,
            allApprovedTeachers = listOf(t1Absent, t2BusyRegular, t3BusyArranged, t4FreeHighLoad, t5FreeZeroLoad),
            timetableEntries = regularEntries,
            arrangementsForDate = arrangements,
            absentTeachersForDate = listOf(t1Absent)
        )

        // Only T005 (0 load) and T004 (2 load) should be returned, sorted by lowest load first
        assertEquals(listOf("T005", "T004"), free.map { it.teacher.displayTeacherId })
        assertEquals(0, free[0].totalPeriodsToday)
        assertEquals(2, free[1].totalPeriodsToday)
    }

    @Test
    fun effectiveSchedules_overlayDailyArrangementForTeacherAndClass() {
        val regularEntries = listOf(
            TimetableEntry(
                id = "e1", className = "6", section = "A", dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 2, startTime = "08:50", endTime = "09:30", subjectName = "Science",
                teacherUserId = "T001", teacherAuthUid = "uid_T001", teacherName = "Absent Teacher"
            )
        )
        val arrangements = listOf(
            TeacherArrangement(
                id = "a1", dateIso = "2026-12-07", dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 2, startTime = "08:50", endTime = "09:30",
                className = "6", section = "A", subjectName = "Science",
                absentTeacherUserId = "T001", absentTeacherName = "Absent Teacher",
                substituteTeacherUserId = "T005", substituteTeacherAuthUid = "uid_T005",
                substituteTeacherName = "Free Substitute", active = true
            )
        )

        val teacherDay = TimetableArrangementEngine.buildEffectiveTeacherDaySchedule(
            dateIso = "2026-12-07",
            dayOfWeek = SchoolDayOfWeek.MONDAY,
            teacherUserId = "T005",
            teacherAuthUid = "uid_T005",
            teacherName = "Free Substitute",
            timetableEntries = regularEntries,
            arrangements = arrangements
        )
        assertEquals(1, teacherDay.size)
        assertTrue(teacherDay.first().isArrangement)
        assertEquals("Absent Teacher", teacherDay.first().arrangedForTeacherName)

        val classDay = TimetableArrangementEngine.buildEffectiveClassDaySchedule(
            dateIso = "2026-12-07",
            dayOfWeek = SchoolDayOfWeek.MONDAY,
            className = "6",
            section = "A",
            timetableEntries = regularEntries,
            arrangements = arrangements
        )
        val p2 = classDay[2]
        assertNotNull(p2)
        assertTrue(p2!!.isArrangement)
        assertEquals("Free Substitute", p2.teacherName)
    }

    @Test
    fun appNotification_expiryAndInfiniteBehavior() {
        val now = 1_750_000_000_000L
        val infiniteNotif = AppNotification(id = "n1", isInfinite = true, expiresAtMillis = 0L)
        assertFalse(infiniteNotif.isExpiredAt(now))

        val futureNotif = AppNotification(
            id = "n2",
            isInfinite = false,
            expiresAtMillis = NotificationExpiryPreset.ONE_DAY.computeExpiresAtMillis(now)
        )
        assertFalse(futureNotif.isExpiredAt(now))
        assertTrue(futureNotif.isExpiredAt(now + 2 * 24 * 60 * 60 * 1000L))

        val expiredNotif = AppNotification(id = "n3", isInfinite = false, expiresAtMillis = now - 1000L)
        assertTrue(expiredNotif.isExpiredAt(now))
    }

    @Test
    fun offlineFastStartHelper_returnsInstantApprovedOnlyForMatchingActiveUser() {
        val approvedReg = TeacherRegistration(
            id = "uid_123",
            authUid = "uid_123",
            ownerId = "owner_01",
            fullName = "Verified Teacher",
            email = "teacher@school.edu",
            accountStatus = AccountStatus.APPROVED.name
        )
        val resolved = OfflineFastStartHelper.resolveInstantCachedAccess(
            authUid = "uid_123",
            cachedRegistration = approvedReg
        )
        assertTrue(resolved is WorkspaceAccessState.Approved)
        assertEquals("owner_01", (resolved as WorkspaceAccessState.Approved).centralOwnerId)

        // Mismatched UID must return null
        assertNull(
            OfflineFastStartHelper.resolveInstantCachedAccess(
                authUid = "other_uid",
                cachedRegistration = approvedReg
            )
        )

        // Pending or inactive registration must NOT bypass gate
        assertNull(
            OfflineFastStartHelper.resolveInstantCachedAccess(
                authUid = "uid_123",
                cachedRegistration = approvedReg.copy(accountStatus = AccountStatus.PENDING_APPROVAL.name)
            )
        )
        assertNull(
            OfflineFastStartHelper.resolveInstantCachedAccess(
                authUid = "uid_123",
                cachedRegistration = approvedReg.copy(accountStatus = AccountStatus.INACTIVE.name)
            )
        )
    }
}
