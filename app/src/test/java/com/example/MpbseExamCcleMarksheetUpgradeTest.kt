package com.example

import com.example.data.model.AnnualWeightageMode
import com.example.data.model.AttendanceRecord
import com.example.data.model.BOOTSTRAP_PRINCIPAL_EMAIL
import com.example.data.model.CcleActivityCategory
import com.example.data.model.EffectivePermissions
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseExamPolicyConfig
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.MpbseSubjectCatalog
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentCoScholasticRecord
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TermExamMarkRecord
import com.example.data.model.UmangModuleTopic
import com.example.util.DynamicPermissionKey
import com.example.util.DynamicRbacEngine
import com.example.util.MpbseResultCalculationEngine
import com.example.util.ReportOutputAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MpbseExamCcleMarksheetUpgradeTest {

    @Test
    fun class10_sixSubjects_and_nsqf_withBestOfFive_computesCorrectTotalAndDivision() {
        val student = Student(
            id = "stu_10_1",
            name = "Aarav Verma",
            fatherName = "Rajesh Verma",
            motherName = "Sunita Verma",
            dateOfBirth = "15/08/2010",
            className = "10",
            section = "A",
            rollNo = "101",
            samagraId = "123456789"
        )
        val core = MpbseSubjectCatalog.defaultSubjectsForStream("10", MpbseStreamGroup.HIGH_SCHOOL_GENERAL)
        assertEquals(6, core.size)
        assertTrue(core.all { it.theoryMax == 75.0 && it.practicalMax == 25.0 && it.totalMax == 100.0 })
        assertEquals(9, MpbseSubjectCatalog.NSQF_VOCATIONAL.size)

        // 6 subjects: 5 high scores (85, 80, 78, 76, 81 = 400/500 = 80%) and 1 low score (42 in Sanskrit)
        val rawMarks = listOf(
            mark(student, "401", "Hindi", 62.0, 23.0, 75.0, 25.0),        // 85 DIST
            mark(student, "411", "English", 58.0, 22.0, 75.0, 25.0),      // 80 DIST
            mark(student, "512", "Sanskrit", 24.0, 18.0, 75.0, 25.0),     // 42 -> dropped by Best of 5
            mark(student, "100", "Mathematics", 56.0, 22.0, 75.0, 25.0),  // 78 DIST
            mark(student, "200", "Science", 54.0, 22.0, 75.0, 25.0),      // 76 DIST
            mark(student, "300", "Social Science", 59.0, 22.0, 75.0, 25.0) // 81 DIST
        )

        val policy = MpbseExamPolicyConfig(bestOfFiveEnabled = true, graceMarksEnabled = true, maxGraceMarks = 5)
        val card = MpbseResultCalculationEngine.buildStudentReportCard(
            student = student,
            allMarks = rawMarks,
            examTerm = ExamTermType.ANNUAL,
            policy = policy,
            streamAssignment = StudentStreamAssignment(
                studentId = student.id,
                className = "10",
                section = "A",
                streamCode = MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code
            ),
            coScholastic = StudentCoScholasticRecord(studentId = student.id, ccleGrade = "A", umangGrade = "A"),
            attendanceRecords = emptyList()
        )

        assertTrue(card.bestOfFiveApplied)
        assertEquals(5, card.countedSubjectsCount)
        assertEquals(400.0, card.grandObtained, 0.01)
        assertEquals(500.0, card.grandMax, 0.01)
        assertEquals(80.0, card.percentage, 0.01)
        assertEquals("PASS", card.resultStatus)
        assertEquals("First Division", card.divisionEn)
        assertEquals(1, card.subjects.count { it.excludedByBestOfFive && it.remarkBadge == "BEST-5 EX" })
        assertEquals(5, card.subjects.count { it.distinction && it.remarkBadge == "DIST" })
    }

    @Test
    fun class12_allFiveStreams_splitMarksValidation_graceMarks_and_suppFailLogic() {
        // Verify all Class 11-12 streams have official MPBSE split blueprints
        val pcm = MpbseSubjectCatalog.defaultSubjectsForStream("12", MpbseStreamGroup.SCIENCE_PCM)
        val pcb = MpbseSubjectCatalog.defaultSubjectsForStream("12", MpbseStreamGroup.SCIENCE_PCB)
        val comm = MpbseSubjectCatalog.defaultSubjectsForStream("12", MpbseStreamGroup.COMMERCE)
        val arts = MpbseSubjectCatalog.defaultSubjectsForStream("12", MpbseStreamGroup.ARTS)
        val agri = MpbseSubjectCatalog.defaultSubjectsForStream("12", MpbseStreamGroup.AGRICULTURE)
        val homeSci = MpbseSubjectCatalog.defaultSubjectsForStream("12", MpbseStreamGroup.HOME_SCIENCE)

        assertEquals(5, pcm.size)
        assertEquals(70.0, pcm.first { it.nameEn == "Physics" }.theoryMax, 0.01)
        assertEquals(30.0, pcm.first { it.nameEn == "Physics" }.practicalMax, 0.01)
        assertEquals(80.0, pcm.first { it.nameEn == "Mathematics" }.theoryMax, 0.01)
        assertEquals(20.0, pcm.first { it.nameEn == "Mathematics" }.practicalMax, 0.01)
        assertEquals(5, pcb.size)
        assertEquals(5, comm.size)
        assertEquals(5, arts.size)
        assertEquals(5, agri.size)
        assertEquals(5, homeSci.size)

        // Split marks validation
        assertNull(MpbseResultCalculationEngine.validateSplitMarks(68.0, 29.0, 70.0, 30.0))
        assertNotNull(MpbseResultCalculationEngine.validateSplitMarks(72.0, 28.0, 70.0, 30.0))
        assertNotNull(MpbseResultCalculationEngine.validateSplitMarks(60.0, 31.0, 70.0, 30.0))

        // Grace Marks test: student gets 30/100 in Physics (needs 3 grace marks to reach 33 pass) -> PASS with '*'
        val stu12 = Student(id = "stu_12_1", name = "Priya Sharma", className = "12", section = "A", rollNo = "1201")
        val marksWithGrace = listOf(
            mark(stu12, "051", "Hindi", 55.0, 18.0, 80.0, 20.0),       // 73
            mark(stu12, "052", "English", 52.0, 18.0, 80.0, 20.0),     // 70
            mark(stu12, "210", "Physics", 15.0, 15.0, 70.0, 30.0),     // 30 -> +3 grace = 33*
            mark(stu12, "220", "Chemistry", 42.0, 25.0, 70.0, 30.0),   // 67
            mark(stu12, "150", "Mathematics", 50.0, 18.0, 80.0, 20.0)  // 68
        )
        val policy = MpbseExamPolicyConfig(graceMarksEnabled = true, maxGraceMarks = 5)
        val graceCard = MpbseResultCalculationEngine.buildStudentReportCard(
            student = stu12,
            allMarks = marksWithGrace,
            examTerm = ExamTermType.ANNUAL,
            policy = policy,
            streamAssignment = StudentStreamAssignment(studentId = stu12.id, className = "12", streamCode = MpbseStreamGroup.SCIENCE_PCM.code),
            coScholastic = null,
            attendanceRecords = emptyList()
        )
        assertEquals("PASS", graceCard.resultStatus)
        assertEquals(3.0, graceCard.totalGraceUsed, 0.01)
        val phySub = graceCard.subjects.first { it.subjectName == "Physics" }
        assertEquals("*", phySub.remarkBadge)
        assertEquals(33.0, phySub.finalTotalObtained, 0.01)

        // Supplementary test: 1 subject fails beyond max grace (20/100) -> SUPPLEMENTARY
        val suppMarks = marksWithGrace.map {
            if (it.subjectName == "Physics") it.copy(theoryMarks = 10.0, practicalMarks = 10.0, obtainedMarks = 20.0) else it
        }
        val suppCard = MpbseResultCalculationEngine.buildStudentReportCard(
            student = stu12,
            allMarks = suppMarks,
            examTerm = ExamTermType.ANNUAL,
            policy = policy,
            streamAssignment = null,
            coScholastic = null,
            attendanceRecords = emptyList()
        )
        assertEquals("SUPPLEMENTARY", suppCard.resultStatus)
        assertEquals(listOf("Physics"), suppCard.failedSubjectNames)
    }

    @Test
    fun dpiWeightedAnnualFormula_attendanceAutoFetch_and_numberWordsWorkAccurately() {
        val stu = Student(id = "stu_11_1", name = "Rohit Patel", className = "11", section = "B", dateOfBirth = "05/03/2009")
        val marks = listOf(
            mark(stu, "320", "Accountancy", 40.0, 10.0, 80.0, 20.0, ExamTermType.QUARTERLY),   // 50%
            mark(stu, "320", "Accountancy", 56.0, 14.0, 80.0, 20.0, ExamTermType.HALF_YEARLY), // 70%
            mark(stu, "320", "Accountancy", 72.0, 18.0, 80.0, 20.0, ExamTermType.ANNUAL)       // 90%
        )
        // 10%*50 + 20%*70 + 70%*90 = 5 + 14 + 63 = 82.0%
        val weightedPolicy = MpbseExamPolicyConfig(
            annualWeightageMode = AnnualWeightageMode.DPI_WEIGHTED.name,
            quarterlyWeightPct = 10,
            halfYearlyWeightPct = 20,
            annualWeightPct = 70
        )
        val attendance = listOf(
            AttendanceRecord(id = "a1", className = "11", section = "B", entries = mapOf("stu_11_1" to "PRESENT")),
            AttendanceRecord(id = "a2", className = "11", section = "B", entries = mapOf("stu_11_1" to "PRESENT")),
            AttendanceRecord(id = "a3", className = "11", section = "B", entries = mapOf("stu_11_1" to "ABSENT")),
            AttendanceRecord(id = "a4", className = "11", section = "B", entries = mapOf("stu_11_1" to "PRESENT"))
        )
        val card = MpbseResultCalculationEngine.buildStudentReportCard(
            student = stu,
            allMarks = marks,
            examTerm = ExamTermType.ANNUAL,
            policy = weightedPolicy,
            streamAssignment = null,
            coScholastic = null,
            attendanceRecords = attendance
        )
        assertEquals(82.0, card.grandObtained, 0.01)
        assertEquals(3, card.attendance.presentDays)
        assertEquals(4, card.attendance.totalWorkingDays)
        assertEquals(75.0, card.attendance.percentage, 0.01)
        assertEquals("Eighty Two", MpbseResultCalculationEngine.numberToEnglishWords(82))
        assertEquals("Five March Two Thousand Nine", MpbseResultCalculationEngine.dateOfBirthToWords("05/03/2009"))
        assertEquals(5, CcleActivityCategory.entries.size)
        assertEquals(8, UmangModuleTopic.entries.size)
    }

    @Test
    fun fiveNewMpbseRbacPermissions_enforceRoleDefaults_userOverrides_and_superAdminAccess() {
        val settings = SchoolSettings()

        // Super Admin Owner always has all 5 permissions
        val ownerPerms = EffectivePermissions.from(
            settings = settings,
            role = StaffRole.SUPER_ADMIN,
            userUid = "owner_uid",
            userEmail = BOOTSTRAP_PRINCIPAL_EMAIL
        )
        assertTrue(ownerPerms.canManageStreamsSubjects)
        assertTrue(ownerPerms.canEnterMarks9To12)
        assertTrue(ownerPerms.canManageCcleUmang)
        assertTrue(ownerPerms.canApproveExamResults)
        assertTrue(ownerPerms.canPrintMarksheet9To12)
        assertTrue(DynamicRbacEngine.authorizeMpbseMarksheetOutput(ownerPerms, ReportOutputAction.EXPORT_PDF).isSuccess)

        // Teacher defaults: can enter 9-12 marks & CCLE/UMANG, CANNOT manage streams, approve results, or print marksheets
        val teacherPerms = EffectivePermissions.from(settings = settings, role = StaffRole.TEACHER, userUid = "t1")
        assertFalse(teacherPerms.canManageStreamsSubjects)
        assertTrue(teacherPerms.canEnterMarks9To12)
        assertTrue(teacherPerms.canManageCcleUmang)
        assertFalse(teacherPerms.canApproveExamResults)
        assertFalse(teacherPerms.canPrintMarksheet9To12)
        assertTrue(DynamicRbacEngine.authorizeMpbseMarksheetOutput(teacherPerms, ReportOutputAction.EXPORT_PDF).isFailure)

        // Individual User Override grants Exam In-charge teacher stream management & marksheet PDF printing dynamically
        val overriddenSettings = settings.copy(
            userPermissionOverrides = mapOf(
                "t1" to mapOf(
                    DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS.key to true,
                    DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12.key to true,
                    DynamicPermissionKey.REPORTS_EXPORT_PDF.key to true
                )
            )
        )
        val examInchargeTeacher = EffectivePermissions.from(settings = overriddenSettings, role = StaffRole.TEACHER, userUid = "t1")
        assertTrue(examInchargeTeacher.canManageStreamsSubjects)
        assertTrue(examInchargeTeacher.canPrintMarksheet9To12)
        assertTrue(DynamicRbacEngine.authorizeMpbseMarksheetOutput(examInchargeTeacher, ReportOutputAction.EXPORT_PDF).isSuccess)
    }

    private fun mark(
        student: Student,
        code: String,
        subject: String,
        theory: Double,
        practical: Double,
        theoryMax: Double,
        practicalMax: Double,
        term: ExamTermType = ExamTermType.ANNUAL
    ) = TermExamMarkRecord(
        id = "${student.id}_${term.name}_$code",
        studentId = student.id,
        studentName = student.name,
        rollNo = student.rollNo,
        className = student.className,
        section = student.section,
        termType = term.name,
        subjectCode = code,
        subjectName = subject,
        theoryMarks = theory,
        practicalMarks = practical,
        theoryMaxMarks = theoryMax,
        practicalMaxMarks = practicalMax,
        obtainedMarks = theory + practical,
        maxMarks = theoryMax + practicalMax,
        passingMarks = 33.0,
        absent = false
    )
}
