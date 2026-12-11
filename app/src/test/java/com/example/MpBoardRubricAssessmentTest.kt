package com.example

import com.example.data.model.AttendanceRecord
import com.example.data.model.BOOTSTRAP_PRINCIPAL_EMAIL
import com.example.data.model.EffectivePermissions
import com.example.data.model.LearningLevel
import com.example.data.model.MpBoardAssessmentType
import com.example.data.model.MpBoardGradeBand
import com.example.data.model.RubricEvaluationStatus
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentCriterionScore
import com.example.data.model.StudentRubricEvaluationDoc
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.util.DynamicPermissionKey
import com.example.util.DynamicRbacEngine
import com.example.util.MpBoardRubricEngine
import com.example.util.TimetableAutoGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit verification suite covering:
 * 1. MP Board / RSKMP Grading Bands (A+ to E), 4-Level Learning Levels, Rubric Evaluation,
 *    LO Gap Analysis & Weak Student Drill-down, Holistic Progress Card, and Dynamic Rubric RBAC.
 * 2. 5-Wing Timetable Auto-Arrange with Global Cross-Wing 0-Clash Enforcement & Wing In-Charge
 *    dynamic timetable.edit permission.
 */
class MpBoardRubricAssessmentTest {

    @Test
    fun mpBoardGradingBands_andFourLevelLearningLevels_computeAccurately() {
        assertEquals("A+", MpBoardRubricEngine.computeMpBoardGrade(92.0))
        assertEquals("A+", MpBoardRubricEngine.computeMpBoardGrade(85.0))
        assertEquals("A", MpBoardRubricEngine.computeMpBoardGrade(78.0))
        assertEquals("B+", MpBoardRubricEngine.computeMpBoardGrade(68.0))
        assertEquals("B", MpBoardRubricEngine.computeMpBoardGrade(60.0))
        assertEquals("C+", MpBoardRubricEngine.computeMpBoardGrade(52.0))
        assertEquals("C", MpBoardRubricEngine.computeMpBoardGrade(48.0))
        assertEquals("D", MpBoardRubricEngine.computeMpBoardGrade(36.0))
        assertEquals("E", MpBoardRubricEngine.computeMpBoardGrade(24.0))

        // Super Admin custom grading band override works live
        val customBands = listOf(
            MpBoardGradeBand("A+", 90.0, 100.0, "Outstanding", "अति उत्कृष्ट"),
            MpBoardGradeBand("A", 75.0, 89.99, "Excellent", "उत्कृष्ट"),
            MpBoardGradeBand("E", 0.0, 74.99, "Needs Improvement", "सुधार आवश्यक")
        )
        assertEquals("A", MpBoardRubricEngine.computeMpBoardGrade(87.0, customBands))
        assertEquals("A+", MpBoardRubricEngine.computeMpBoardGrade(91.0, customBands))

        // 4-Level Learning Level scale
        assertEquals(LearningLevel.LEVEL_4, LearningLevel.fromPercentage(88.0))
        assertEquals(LearningLevel.LEVEL_3, LearningLevel.fromPercentage(68.0))
        assertEquals(LearningLevel.LEVEL_2, LearningLevel.fromPercentage(45.0))
        assertEquals(LearningLevel.LEVEL_1, LearningLevel.fromPercentage(25.0))
    }

    @Test
    fun rubricEvaluation_loGapDrillDown_andHolisticCard_workEndToEnd() {
        val ownerId = "owner_deelip"
        val sampleLos = MpBoardRubricEngine.builtInSampleLearningOutcomes(ownerId)
        val sampleRubrics = MpBoardRubricEngine.builtInSampleRubrics(ownerId, "2026-27")

        assertTrue("Built-in sample LOs must cover classes 6-8", sampleLos.size >= 18)
        assertTrue("Built-in sample Rubrics must cover classes 6-8", sampleRubrics.size >= 12)

        val hindiClass6Rubric = sampleRubrics.first { it.className == "6" && it.subject == "Hindi" }
        val criteria = hindiClass6Rubric.parsedCriteria
        assertEquals(4, criteria.size)

        val strongStudent = Student(id = "stu_ananya", name = "Ananya Verma", scholarNo = "SC-601", rollNo = "1", className = "6", section = "A")
        val weakStudent = Student(id = "stu_rohit", name = "Rohit Patel", scholarNo = "SC-602", rollNo = "2", className = "6", section = "A")

        val strongScores = criteria.associate { c ->
            c.criterionId to StudentCriterionScore(
                criterionId = c.criterionId,
                level = 4,
                marksObtained = MpBoardRubricEngine.levelToMarks(4, c.maxMarks),
                maxMarks = c.maxMarks,
                mappedLoCodes = c.mappedLoCodes
            )
        }
        // Rohit passes HIN-601 (level 3 on concept/oral/activity -> avg 3.0 >= 2.75)
        // but struggles on c_application (level 1 -> HIN-602 avg = (1 + 3) / 2 = 2.0 < 2.75)
        val weakScores = criteria.associate { c ->
            val lvl = if (c.criterionId == "c_application") 1 else 3
            c.criterionId to StudentCriterionScore(
                criterionId = c.criterionId,
                level = lvl,
                marksObtained = MpBoardRubricEngine.levelToMarks(lvl, c.maxMarks),
                maxMarks = c.maxMarks,
                mappedLoCodes = c.mappedLoCodes
            )
        }

        val rowStrong = MpBoardRubricEngine.evaluateStudentRow(
            student = strongStudent,
            criteria = criteria,
            existingScoresByCriterionId = strongScores,
            teacherRemark = "उत्कृष्ट पठन एवं समझ"
        )
        val rowWeak = MpBoardRubricEngine.evaluateStudentRow(
            student = weakStudent,
            criteria = criteria,
            existingScoresByCriterionId = weakScores,
            teacherRemark = "अनुप्रयोग अभ्यास आवश्यक"
        )

        assertEquals("A+", rowStrong.mpBoardGrade)
        assertEquals(LearningLevel.LEVEL_4, rowStrong.overallLevelEnum)
        assertFalse(rowStrong.remedialFlagged)
        assertTrue(rowStrong.nonAchievedLoCodes.isEmpty())

        assertTrue("Rohit should achieve HIN-601", "HIN-601" in rowWeak.achievedLoCodes)
        assertTrue("Rohit should have HIN-602 as non-achieved LO gap", "HIN-602" in rowWeak.nonAchievedLoCodes)

        val baseSheet = StudentRubricEvaluationDoc(
            id = "sheet_6_a_hindi",
            ownerId = ownerId,
            academicYear = "2026-27",
            wing = "Middle (6–8)",
            className = "6",
            section = "A",
            subject = "Hindi",
            assessmentType = MpBoardAssessmentType.PRATIBHA_PARV.name,
            rubricId = hindiClass6Rubric.id,
            rubricTitle = hindiClass6Rubric.titleEn,
            maxTotalMarks = hindiClass6Rubric.maxTotalMarks,
            status = RubricEvaluationStatus.APPROVED.name,
            teacherUid = "teacher_1",
            teacherName = "Sunita Sharma"
        )
        val summarizedSheet = MpBoardRubricEngine.summarizeSheet(baseSheet, listOf(rowStrong, rowWeak))
        assertEquals(2, summarizedSheet.evaluatedCount)
        assertEquals(1, summarizedSheet.level4Count)

        val analytics = MpBoardRubricEngine.computeSchoolAnalytics(
            sheets = listOf(summarizedSheet),
            allLos = sampleLos
        )
        assertEquals(2, analytics.totalEvaluatedStudents)
        assertEquals(1, analytics.approvedSheets)
        val hin601Stat = analytics.allLoStats.first { it.loCode == "HIN-601" }
        val hin602Stat = analytics.allLoStats.first { it.loCode == "HIN-602" }
        assertEquals(100.0, hin601Stat.masteryPercent, 0.1)
        assertEquals(50.0, hin602Stat.masteryPercent, 0.1)
        assertEquals(1, hin602Stat.weakStudents.size)
        assertEquals("Rohit Patel", hin602Stat.weakStudents.first().studentName)

        // Holistic Progress Card combines rubric + existing attendance records
        val attendanceRecords = listOf(
            AttendanceRecord(id = "a1", dateIso = "2026-10-01", className = "6", section = "A", entries = mapOf("stu_ananya" to "PRESENT")),
            AttendanceRecord(id = "a2", dateIso = "2026-10-02", className = "6", section = "A", entries = mapOf("stu_ananya" to "PRESENT")),
            AttendanceRecord(id = "a3", dateIso = "2026-10-03", className = "6", section = "A", entries = mapOf("stu_ananya" to "ABSENT"))
        )
        val card = MpBoardRubricEngine.buildStudentHolisticCard(
            student = strongStudent,
            academicYear = "2026-27",
            sheets = listOf(summarizedSheet),
            attendanceRecords = attendanceRecords
        )
        assertEquals(1, card.subjects.size)
        assertEquals("A+", card.overallGrade)
        assertEquals(2, card.presentDays)
        assertEquals(3, card.totalAttendanceDays)
        assertEquals(66.7, card.attendancePercent, 0.1)
    }

    @Test
    fun dynamicPermissions_rubricPrintExport_andWingInchargeTimetableEdit_obeySuperAdminMatrix() {
        val ownerUid = "owner_uid"
        val principalUid = "principal_uid"
        val wingInchargeUid = "wing_incharge_uid"
        val teacherUid = "teacher_uid"

        val defaultSettings = SchoolSettings(ownerId = ownerUid)

        // Principal cannot print/export rubric reports by default until Super Admin enables rubric.print_export
        val principalDefault = EffectivePermissions.from(defaultSettings, StaffRole.PRINCIPAL, userUid = principalUid, userEmail = "principal@school.edu")
        assertTrue(principalDefault.canApproveRubrics)
        assertFalse(principalDefault.canPrintExportRubricReports)

        // Wing In-Charge has timetable.edit = true by default
        val wingDefault = EffectivePermissions.from(defaultSettings, StaffRole.WING_INCHARGE, userUid = wingInchargeUid, userEmail = "wing@school.edu")
        assertTrue(wingDefault.canEditTimetable)
        assertTrue(wingDefault.canCreateEditRubrics)

        // Teacher cannot edit timetable by default
        val teacherDefault = EffectivePermissions.from(defaultSettings, StaffRole.TEACHER, userUid = teacherUid, userEmail = "teacher@school.edu")
        assertFalse(teacherDefault.canEditTimetable)
        assertTrue(teacherDefault.canEvaluateRubrics)

        // Super Admin toggles rubric.print_export ON for Principal and timetable.edit OFF for Wing In-Charge
        val updatedSettings = defaultSettings.copy(
            rolePermissionsMatrix = mapOf(
                StaffRole.PRINCIPAL.name to mapOf(DynamicPermissionKey.RUBRIC_PRINT_EXPORT.key to true),
                StaffRole.WING_INCHARGE.name to mapOf(DynamicPermissionKey.TIMETABLE_EDIT.key to false)
            )
        )
        val principalUpdated = EffectivePermissions.from(updatedSettings, StaffRole.PRINCIPAL, userUid = principalUid, userEmail = "principal@school.edu")
        val wingUpdated = EffectivePermissions.from(updatedSettings, StaffRole.WING_INCHARGE, userUid = wingInchargeUid, userEmail = "wing@school.edu")
        assertTrue(principalUpdated.canPrintExportRubricReports)
        assertFalse(wingUpdated.canEditTimetable)

        // Super Admin Owner always retains full rubric & timetable control
        val ownerPerms = EffectivePermissions.from(updatedSettings, StaffRole.SUPER_ADMIN, userUid = ownerUid, userEmail = BOOTSTRAP_PRINCIPAL_EMAIL)
        assertTrue(ownerPerms.canPrintExportRubricReports)
        assertTrue(ownerPerms.canEditTimetable)
        assertTrue(ownerPerms.canApproveRubrics)
    }

    @Test
    fun fiveWingTimetableAutoGenerator_enforcesGlobalCrossWingZeroClashAcrossAllWings() {
        val config = TimetableConfig(
            ownerId = "owner_1",
            periodsPerDay = 7,
            fixedSixDayMode = true,
            fixedSchoolWidePeriod = 7,
            fixedSchoolWideLabel = "दक्षता",
            maxTeacherPeriodsPerDay = 6
        )

        // Existing locked High School Wing timetable: Teacher TR-101 (Dr. Sharma) teaches Class 9A Physics in P1 across Mon-Sat
        val lockedHighSchoolEntries = listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY").map { day ->
            TimetableEntry(
                id = "hs_9a_${day}_p1",
                className = "9",
                section = "A",
                dayOfWeek = day,
                periodNumber = 1,
                subjectName = "Physics",
                teacherUserId = "TR-101",
                teacherAuthUid = "uid_sharma",
                teacherName = "Dr. Sharma"
            )
        }

        // Cross-Wing manual assignment check: assigning Dr. Sharma to Middle Wing Class 6A in P1 MUST be blocked!
        val crossWingClash = TimetableAutoGenerator.validateGlobalCrossWingCellAssignment(
            allEntries = lockedHighSchoolEntries,
            config = config,
            targetClassName = "6",
            targetSection = "A",
            periodNumber = 1,
            teacherAuthUid = "uid_sharma",
            teacherUserId = "TR-101",
            teacherName = "Dr. Sharma"
        )
        assertNotNull("Cross-wing teacher clash in P1 must be blocked", crossWingClash)
        assertTrue(crossWingClash!!.contains("Cross-Wing"))

        // Assigning Dr. Sharma to Middle Wing Class 6A in P2 (free across all wings) MUST be allowed!
        val crossWingFree = TimetableAutoGenerator.validateGlobalCrossWingCellAssignment(
            allEntries = lockedHighSchoolEntries,
            config = config,
            targetClassName = "6",
            targetSection = "A",
            periodNumber = 2,
            teacherAuthUid = "uid_sharma",
            teacherUserId = "TR-101",
            teacherName = "Dr. Sharma"
        )
        assertNull("Free cross-wing period P2 must be allowed", crossWingFree)

        // Wing-scoped Auto-Arrange for MIDDLE wing where Dr. Sharma also teaches 6A Science & 7A Science:
        // Engine MUST schedule Dr. Sharma in Middle Wing WITHOUT using P1 (locked in High School Wing)!
        val middleWingMappings = listOf(
            TeacherSubjectMapping(
                id = "m1",
                teacherUserId = "TR-101",
                teacherAuthUid = "uid_sharma",
                teacherName = "Dr. Sharma",
                subjectName = "Science",
                className = "6",
                section = "A",
                periodsPerWeek = 6,
                active = true
            ),
            TeacherSubjectMapping(
                id = "m2",
                teacherUserId = "TR-101",
                teacherAuthUid = "uid_sharma",
                teacherName = "Dr. Sharma",
                subjectName = "Science",
                className = "7",
                section = "A",
                periodsPerWeek = 6,
                active = true
            ),
            TeacherSubjectMapping(
                id = "m3",
                teacherUserId = "TR-102",
                teacherAuthUid = "uid_verma",
                teacherName = "Sunita Verma",
                subjectName = "Hindi",
                className = "6",
                section = "A",
                periodsPerWeek = 6,
                active = true
            )
        )

        val genResult = TimetableAutoGenerator.generateFixedSixDayMasterTimetable(
            mappings = middleWingMappings,
            config = config,
            existingEntries = lockedHighSchoolEntries,
            targetWing = SchoolWing.MIDDLE
        )

        assertTrue("Wing-scoped auto-arrange must produce zero conflicts", genResult.conflicts.isEmpty())
        assertTrue("All Middle Wing mappings must be placed", genResult.unplacedRequests.isEmpty())
        val sharmaMiddlePeriods = genResult.generatedSlots
            .filter { it.teacherUserId == "TR-101" }
            .map { it.periodNumber }
            .distinct()
        assertEquals(2, sharmaMiddlePeriods.size)
        assertFalse("Dr. Sharma must NOT be placed in P1 because he is locked in High School 9A P1", 1 in sharmaMiddlePeriods)
        assertFalse("Dr. Sharma must NOT be placed in locked P7 दक्षता", 7 in sharmaMiddlePeriods)
    }
}
