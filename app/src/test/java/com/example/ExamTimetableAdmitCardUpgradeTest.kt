package com.example

import com.example.data.model.AdmitCardEligibilityStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.EffectivePermissions
import com.example.data.model.ExamAdmitCardPolicy
import com.example.data.model.ExamShift
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.MpbseSubjectCatalog
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentExamAdmitCardRecord
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TermExamSchedule
import com.example.util.DynamicPermissionKey
import com.example.util.DynamicRbacEngine
import com.example.util.ExamTimetableAndAdmitCardEngine
import com.example.util.IstDateTimeHelper
import com.example.util.ReportOutputAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamTimetableAdmitCardUpgradeTest {

    @Test
    fun sampleLocalAnnualTimetable_skipsSundaysAndConfiguredHolidays() {
        // 2026-03-04 is Wednesday (configured holiday), 2026-03-08 is Sunday, 2026-03-14 is configured holiday
        val holidays = setOf("2026-03-04", "2026-03-14")
        val schedules = ExamTimetableAndAdmitCardEngine.generateSampleLocalAnnualTimetable(
            ownerId = "owner_svbp",
            academicSession = "2026-27",
            startDateIso = "2026-03-02",
            holidayDatesIso = holidays,
            actorName = "Deelip Jaiswal"
        )

        assertTrue("Expected multi-class schedules across 6–12", schedules.size >= 40)
        // Verify classes 6..12 all present
        val scheduledClasses = schedules.map { it.className }.toSet()
        listOf("6", "7", "8", "9", "10", "11", "12").forEach { cls ->
            assertTrue("Class $cls missing from sample timetable", cls in scheduledClasses)
        }
        // Verify ZERO Sundays and ZERO holidays scheduled
        schedules.forEach { sc ->
            assertFalse("Sunday scheduled: ${sc.examDateIso}", IstDateTimeHelper.isSundayIst(sc.examDateIso))
            assertFalse("Holiday scheduled: ${sc.examDateIso}", sc.examDateIso in holidays)
        }
        // Verify Notice-Board rows & CSV build cleanly
        val noticeRows = ExamTimetableAndAdmitCardEngine.buildNoticeBoardRows(schedules, ExamTermType.LOCAL_ANNUAL)
        assertTrue(noticeRows.isNotEmpty())
        val csv = ExamTimetableAndAdmitCardEngine.buildNoticeBoardCsv(noticeRows, ExamTermType.LOCAL_ANNUAL, "2026-27")
        assertTrue(csv.contains("SVBP SANDIPANI HSS SHAJAPUR"))
        assertTrue(csv.contains("EXAMINATION TIME TABLE"))
    }

    @Test
    fun studentSubjectCombinationClash_blocksSameStudentMainAndNsqfOnSameDateShift() {
        val pcbStudent = Student(id = "stu_pcb_1", name = "Ananya Verma", className = "11", section = "A", rollNo = "1101")
        val pcbStream = StudentStreamAssignment(
            studentId = pcbStudent.id,
            studentName = pcbStudent.name,
            className = "11",
            section = "A",
            streamCode = MpbseStreamGroup.SCIENCE_PCB.code,
            mainSubjects = listOf("051", "052", "210", "220", "231"),
            additionalSubject = "801" // IT/ITeS NSQF
        )

        val bioExam = TermExamSchedule(
            id = "sched_bio",
            termType = ExamTermType.LOCAL_ANNUAL.name,
            className = "11",
            section = "A",
            subjectCode = "231",
            subjectName = "जीव विज्ञान (Biology)",
            streamCode = MpbseStreamGroup.SCIENCE_PCB.code,
            examDateIso = "2026-03-10",
            shift = ExamShift.AFTERNOON.name
        )

        // Attempt to put IT/ITeS (801) on same date & shift -> MUST clash for pcbStudent!
        val nsqfCandidate = TermExamSchedule(
            id = "sched_nsqf",
            termType = ExamTermType.LOCAL_ANNUAL.name,
            className = "11",
            section = "A",
            subjectCode = "801",
            subjectName = "व्यावसायिक: IT/ITeS (IT/ITeS (NSQF))",
            examDateIso = "2026-03-10",
            shift = ExamShift.AFTERNOON.name,
            isNsqfVocational = true,
            isAdditionalSubject = true
        )
        val clashMsg = ExamTimetableAndAdmitCardEngine.detectComprehensiveClash(
            candidate = nsqfCandidate,
            existingSchedules = listOf(bioExam),
            studentStreams = listOf(pcbStream),
            students = listOf(pcbStudent)
        )
        assertNotNull("Expected clash when student's Biology & NSQF are on same date/shift", clashMsg)
        assertTrue(clashMsg!!.contains("Ananya Verma"))

        // Accountancy (320) for Commerce stream on same date/shift does NOT clash with PCB student!
        val commerceCandidate = TermExamSchedule(
            id = "sched_acc",
            termType = ExamTermType.LOCAL_ANNUAL.name,
            className = "11",
            section = "A",
            subjectCode = "320",
            subjectName = "लेखाशास्त्र (Accountancy)",
            streamCode = MpbseStreamGroup.COMMERCE.code,
            examDateIso = "2026-03-10",
            shift = ExamShift.AFTERNOON.name
        )
        val noClash = ExamTimetableAndAdmitCardEngine.detectComprehensiveClash(
            candidate = commerceCandidate,
            existingSchedules = listOf(bioExam),
            studentStreams = listOf(pcbStream),
            students = listOf(pcbStudent)
        )
        assertNull("Different stream non-overlapping subject should be allowed: $noClash", noClash)

        // Sunday date check must warn immediately
        val sundayWarn = ExamTimetableAndAdmitCardEngine.validateSundayOrHoliday("2026-03-08", emptySet())
        assertNotNull("Sunday 2026-03-08 must be flagged", sundayWarn)
    }

    @Test
    fun personalizedAdmitCard_forClass11PcbShowsOnlyEnrolledSubjects() {
        val schedules = ExamTimetableAndAdmitCardEngine.generateSampleLocalAnnualTimetable(
            ownerId = "owner_svbp",
            academicSession = "2026-27",
            startDateIso = "2026-03-02"
        )
        // Add an optional NSQF IT/ITeS schedule for Class 11
        val itExam = TermExamSchedule(
            id = "sched_11_801",
            ownerId = "owner_svbp",
            termType = ExamTermType.LOCAL_ANNUAL.name,
            className = "11",
            section = "A",
            subjectCode = "801",
            subjectName = "व्यावसायिक: IT/ITeS (IT/ITeS (NSQF))",
            examDateIso = "2026-03-30",
            shift = ExamShift.AFTERNOON.name,
            isNsqfVocational = true,
            isAdditionalSubject = true
        )
        val allSchedules = schedules + itExam

        val pcbStudent = Student(
            id = "stu_pcb_11",
            name = "Riya Sharma",
            fatherName = "Rajesh Sharma",
            motherName = "Sunita Sharma",
            className = "11",
            section = "A",
            rollNo = "204",
            samagraId = "123456789"
        )
        val pcbAssignment = StudentStreamAssignment(
            studentId = pcbStudent.id,
            studentName = pcbStudent.name,
            className = "11",
            section = "A",
            streamCode = MpbseStreamGroup.SCIENCE_PCB.code,
            mainSubjects = listOf("051", "052", "210", "220", "231"),
            additionalSubject = "801"
        )

        val admitData = ExamTimetableAndAdmitCardEngine.buildPersonalizedAdmitCardData(
            student = pcbStudent,
            record = null,
            streamAssignment = pcbAssignment,
            allSchedules = allSchedules,
            attendanceRecords = emptyList(),
            termType = ExamTermType.LOCAL_ANNUAL,
            policy = ExamAdmitCardPolicy()
        )

        val subjectCodes = admitData.entries.map { it.subjectCode }.toSet()
        assertEquals(setOf("051", "052", "210", "220", "231", "801"), subjectCodes)
        assertFalse("PCB student must NOT see Maths (150)", "150" in subjectCodes)
        assertFalse("PCB student must NOT see Accountancy (320)", "320" in subjectCodes)
        assertFalse("PCB student must NOT see History (110)", "110" in subjectCodes)
        assertTrue(admitData.qrPayload.contains("ID=stu_pcb_11"))
        assertTrue(admitData.qrPayload.contains("EXAM=LOCAL_ANNUAL"))
    }

    @Test
    fun rollNumberRoomAllocationAnd75PercentAttendanceEligibility_workAccurately() {
        val students = listOf(
            Student(id = "s1", name = "Aarav Patel", className = "10", section = "A", rollNo = "1"),
            Student(id = "s2", name = "Bhavna Joshi", className = "10", section = "A", rollNo = "2"),
            Student(id = "s3", name = "Chetan Malviya", className = "10", section = "A", rollNo = "3")
        )
        // 10 working days: s1 present 9/10 (90%), s2 present 6/10 (60% -> HOLD), s3 present 5/10 (50% -> ALLOWED_OVERRIDE preserved!)
        val attendanceRecords = (1..10).map { day ->
            AttendanceRecord(
                id = "att_$day",
                className = "10",
                section = "A",
                dateIso = "2026-01-${day.toString().padStart(2, '0')}",
                entries = mapOf(
                    "s1" to if (day <= 9) "PRESENT" else "ABSENT",
                    "s2" to if (day <= 6) "PRESENT" else "ABSENT",
                    "s3" to if (day <= 5) "PRESENT" else "ABSENT"
                )
            )
        }
        val existingOverride = mapOf(
            "s3" to StudentExamAdmitCardRecord(
                id = "rec_s3",
                studentId = "s3",
                termType = ExamTermType.LOCAL_ANNUAL.name,
                eligibilityStatus = AdmitCardEligibilityStatus.ALLOWED_OVERRIDE.name
            )
        )

        val allocated = ExamTimetableAndAdmitCardEngine.autoAllocateRollNumbersAndRooms(
            ownerId = "owner_svbp",
            academicSession = "2026-27",
            termType = ExamTermType.LOCAL_ANNUAL,
            students = students,
            streamByStudentId = emptyMap(),
            attendanceRecords = attendanceRecords,
            existingRecordsByStudentId = existingOverride,
            preserveExistingRollNo = false,
            rollPrefix = "SVBP26-",
            startingRollNumber = 1001,
            startingRoomNumber = 1,
            roomCapacity = 2 // 2 seats per room -> s1,s2 in Room 01; s3 in Room 02
        )

        assertEquals(3, allocated.size)
        assertEquals("SVBP26-1001", allocated[0].examRollNo)
        assertEquals("Room 01", allocated[0].roomNo)
        assertEquals(1, allocated[0].seatNo)
        assertEquals(AdmitCardEligibilityStatus.ELIGIBLE, allocated[0].eligibilityEnum)

        assertEquals("SVBP26-1002", allocated[1].examRollNo)
        assertEquals("Room 01", allocated[1].roomNo)
        assertEquals(2, allocated[1].seatNo)
        assertEquals(60.0, allocated[1].attendancePercent, 0.1)
        assertEquals(AdmitCardEligibilityStatus.ON_HOLD, allocated[1].eligibilityEnum)

        assertEquals("SVBP26-1003", allocated[2].examRollNo)
        assertEquals("Room 02", allocated[2].roomNo)
        assertEquals(1, allocated[2].seatNo)
        assertEquals(AdmitCardEligibilityStatus.ALLOWED_OVERRIDE, allocated[2].eligibilityEnum)

        // Room seating sheets & CSV
        val sheets = ExamTimetableAndAdmitCardEngine.buildRoomSeatingSheets(
            records = allocated,
            studentsById = students.associateBy { it.id },
            termType = ExamTermType.LOCAL_ANNUAL
        )
        assertEquals(2, sheets.size)
        assertEquals("Room 01", sheets[0].roomNo)
        assertEquals(2, sheets[0].rows.size)
        assertEquals("Room 02", sheets[1].roomNo)
        assertEquals(1, sheets[1].rows.size)
        val seatingCsv = ExamTimetableAndAdmitCardEngine.buildRoomSeatingCsv(sheets, "2026-27")
        assertTrue(seatingCsv.contains("SVBP26-1001"))
        assertTrue(seatingCsv.contains("Room 02"))
    }

    @Test
    fun rbacPermissions_forExamTimetableAndAdmitCardsAreEnforcedCorrectly() {
        val superAdminPerms = DynamicRbacEngine.defaultPermissionsForRole(StaffRole.SUPER_ADMIN)
        assertEquals(true, superAdminPerms[DynamicPermissionKey.EXAM_MANAGE_TIMETABLE])
        assertEquals(true, superAdminPerms[DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD])
        assertEquals(true, superAdminPerms[DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD])
        assertEquals(true, superAdminPerms[DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD])

        val principalPerms = DynamicRbacEngine.defaultPermissionsForRole(StaffRole.PRINCIPAL)
        assertEquals(true, principalPerms[DynamicPermissionKey.EXAM_MANAGE_TIMETABLE])
        assertEquals(true, principalPerms[DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD])
        // Principal print defaults false unless enabled by Super Admin (preserving existing print policy)
        assertEquals(false, principalPerms[DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD])

        val studentPerms = DynamicRbacEngine.defaultPermissionsForRole(StaffRole.STUDENT)
        assertEquals(false, studentPerms[DynamicPermissionKey.EXAM_MANAGE_TIMETABLE])
        assertEquals(false, studentPerms[DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD])
        assertEquals(false, studentPerms[DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD])
        assertEquals(true, studentPerms[DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD])

        val busPerms = DynamicRbacEngine.defaultPermissionsForRole(StaffRole.BUS_STAFF)
        assertEquals(false, busPerms[DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD])

        // EffectivePermissions check
        val effStudent = EffectivePermissions.from(SchoolSettings(), role = StaffRole.STUDENT)
        assertTrue(effStudent.canViewOwnAdmitCard)
        assertFalse(effStudent.canManageExamTimetable)
        assertFalse(effStudent.canGenerateAdmitCard)
        assertTrue(DynamicRbacEngine.authorizeAdmitCardOutput(effStudent, ReportOutputAction.PRINT).isFailure)
    }
}
