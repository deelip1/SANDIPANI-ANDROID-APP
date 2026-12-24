package com.example

import com.example.data.model.AppModuleKey
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.EffectivePermissions
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.TeacherSubjectMapping
import com.example.util.ClassSectionKey
import com.example.util.ExamTeacherAccessResolver
import com.example.util.Prapatra2PaperSize
import com.example.util.Prapatra2ScopeMode
import com.example.util.Prapatra3DifficultyLevel
import com.example.util.Prapatra3EmptyState
import com.example.util.Prapatra3PaperSize
import com.example.util.Prapatra3ViewMode
import com.example.util.PratibhaParvPrapatra1Engine
import com.example.util.PratibhaParvPrapatra2Engine
import com.example.util.PratibhaParvPrapatra2Exporter
import com.example.util.PratibhaParvPrapatra3Engine
import com.example.util.PratibhaParvPrapatra3Exporter
import com.example.util.TeacherClassAccessScope
import com.example.util.TeacherIdentitySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PratibhaParvPrapatra2And3EngineTest {

    private val sixSubjects = listOf(
        "हिंदी (Hindi)",
        "अंग्रेज़ी (English)",
        "संस्कृत (Sanskrit)",
        "गणित (Mathematics)",
        "विज्ञान (Science)",
        "सामाजिक विज्ञान (Social Science)"
    )

    private fun stu(
        id: String,
        cls: String,
        sec: String,
        name: String,
        roll: String,
        gender: String = StudentGender.MALE.name,
        category: String = StudentCategory.GEN.name
    ) = Student(
        id = id,
        name = name,
        fatherName = "FATHER $name",
        scholarNo = "SC-$id",
        rollNo = roll,
        className = cls,
        section = sec,
        gender = gender,
        category = category
    )

    private fun sheet60(
        cls: String,
        sec: String,
        subject: String,
        entries: Map<String, PratibhaParvStudentEntry>,
        questions: List<PratibhaParvQuestionItem> = listOf(PratibhaParvQuestionItem(questionNumber = 1, maxMarks = 60.0))
    ) = PratibhaParvSheet(
        id = "sh_${cls}_${sec}_$subject",
        examId = "ex_${cls}_${sec}_$subject",
        academicSession = "2026-27",
        examYear = 2026,
        className = cls,
        section = sec,
        subjectName = subject,
        totalMaxMarks = questions.sumOf { it.maxMarks },
        questionsSnapshot = questions,
        studentEntries = entries
    )

    @Test
    fun prapatra2_syncsExactCountsFromPrapatra1_reconcilesRows_andBuildsDemographics() {
        val students = listOf(
            stu("6a1", "6", "A", "AMAN", "1", StudentGender.MALE.name, StudentCategory.OBC.name),
            stu("6a2", "6", "A", "PRIYA", "2", StudentGender.FEMALE.name, StudentCategory.SC.name),
            stu("7b1", "7", "B", "ROHIT", "1", StudentGender.MALE.name, StudentCategory.ST.name),
            stu("7b2", "7", "B", "NEHA", "2", StudentGender.FEMALE.name, StudentCategory.GEN.name)
        )

        // 6-A: 6a1 = 54 in all 6 (90% -> A+), 6a2 = Absent in all 6
        // 7-B: 7b1 = 22 in all 6 (37% -> D, remedial), 7b2 = only Hindi entered (incomplete unless provisional)
        val sheets = buildList {
            sixSubjects.forEachIndexed { idx, sub ->
                add(
                    sheet60(
                        cls = "6",
                        sec = "A",
                        subject = sub,
                        entries = mapOf(
                            "6a1" to PratibhaParvStudentEntry("6a1", "1", "AMAN", absent = false, questionMarks = mapOf("1" to "54")),
                            "6a2" to PratibhaParvStudentEntry("6a2", "2", "PRIYA", absent = true)
                        )
                    )
                )
                val entries7b = linkedMapOf(
                    "7b1" to PratibhaParvStudentEntry("7b1", "1", "ROHIT", absent = false, questionMarks = mapOf("1" to "22"))
                )
                if (idx == 0) {
                    entries7b["7b2"] = PratibhaParvStudentEntry("7b2", "2", "NEHA", absent = false, questionMarks = mapOf("1" to "48"))
                }
                add(sheet60(cls = "7", sec = "B", subject = sub, entries = entries7b))
            }
        }

        val p2 = PratibhaParvPrapatra2Engine.buildReport(
            academicSession = "2026-27",
            schoolNameHi = "सीएम राइज सांदीपनि विद्यालय शाजापुर",
            udiseCode = "23220413604",
            allStudents = students,
            exams = emptyList(),
            sheets = sheets,
            scopeMode = Prapatra2ScopeMode.ALL_6_TO_8
        )

        // Verify Table A reconciliation & sync with Prapatra-1
        assertTrue(p2.isFullyReconciled)
        assertFalse(p2.isFullySyncedWithPrapatra1) // 7-B has 5 subjects pending for 7b2!
        assertEquals(5, p2.pendingItems.size)

        val row6 = p2.tableAClassRows.first { it.className == "6" }
        assertEquals(2, row6.enrolledCount)
        assertEquals(1, row6.appearedCount)
        assertEquals(1, row6.absentCount)
        assertEquals(0, row6.incompleteCount)
        assertEquals(1, row6.gradeCounts["A+"])
        assertTrue(row6.isRowReconciled)

        val row7 = p2.tableAClassRows.first { it.className == "7" }
        assertEquals(2, row7.enrolledCount)
        assertEquals(1, row7.appearedCount)
        assertEquals(0, row7.absentCount)
        assertEquals(1, row7.incompleteCount)
        assertEquals(1, row7.gradeCounts["D"])
        assertTrue(row7.isRowReconciled)

        // Grand Total
        assertEquals(4, p2.totalEnrolled)
        assertEquals(2, p2.totalAppeared)
        assertEquals(1, p2.totalAbsent)
        assertEquals(1, p2.totalIncomplete)

        // Remedial drawer captures ROHIT (D overall + D in subjects)
        assertTrue(p2.dAndERemedialStudents.any { it.studentId == "7b1" && it.isOverallSummary && it.grade == "D" })

        // Demographics include Boys, Girls, OBC, SC, ST, General
        assertTrue(p2.tableCDemographicRows.any { it.labelHi.contains("Boys") && it.enrolledCount == 2 })
        assertTrue(p2.tableCDemographicRows.any { it.labelHi.contains("Girls") && it.enrolledCount == 2 })
        assertTrue(p2.tableCDemographicRows.any { it.labelHi.contains("SC") && it.absentCount == 1 })

        // Printable HTML checks
        val html = PratibhaParvPrapatra2Exporter.buildPrintableHtml(
            report = p2,
            paperSize = Prapatra2PaperSize.A4_LANDSCAPE,
            expandSections = true,
            includeTableB = true,
            includeTableC = true
        )
        assertTrue(html.contains("@page { size: A4 landscape; margin: 8mm; }"))
        assertTrue(html.contains("शैक्षिक मूल्यांकन प्रपत्र-2"))
        assertTrue(html.contains("तालिका (अ)"))
        assertTrue(html.contains("तालिका (ब)"))
        assertTrue(html.contains("तालिका (स)"))
        assertTrue(html.contains("#dc2626"))
    }

    @Test
    fun prapatra2_rbac_hidesTableAForPureSubjectTeacher_andScopesTableBToAllocations() {
        val settings = SchoolSettings(ownerId = "o1")
        val students = listOf(
            stu("7a1", "7", "A", "AMAN", "1"),
            stu("7b1", "7", "B", "ROHIT", "1")
        )
        val subjectTeacher = ExamTeacherAccessResolver.resolve(
            module = AppModuleKey.PRATIBHA_PARV,
            effectiveRole = StaffRole.TEACHER,
            permissions = EffectivePermissions.from(settings, StaffRole.TEACHER, null, "uid_m", "m@s.in"),
            settings = settings,
            identity = TeacherIdentitySnapshot(authUid = "uid_m", email = "m@s.in"),
            teacherSubjectMappings = listOf(
                TeacherSubjectMapping(id = "map1", teacherAuthUid = "uid_m", className = "7", section = "B", subjectName = "Mathematics")
            ),
            classTeacherAssignments = emptyList(),
            teacherClassAccessScope = TeacherClassAccessScope(
                isRestrictedToAssignedClasses = true,
                primaryAssignedClasses = emptyList(),
                delegatedClasses = emptyList(),
                activeDelegationsForTeacher = emptyList()
            )
        )

        val p2 = PratibhaParvPrapatra2Engine.buildReport(
            academicSession = "2026-27",
            schoolNameHi = "सांदीपनि विद्यालय",
            udiseCode = "23220413604",
            allStudents = students,
            exams = emptyList(),
            sheets = emptyList(),
            settings = settings,
            resolvedAccess = subjectTeacher
        )

        assertFalse(p2.hasTableAAccess)
        assertTrue(p2.tableAClassRows.isEmpty())
        assertEquals(1, p2.tableBSubjectRows.size)
        assertEquals("mathematics", p2.tableBSubjectRows.first().subjectKey)
        assertEquals("B", p2.tableBSubjectRows.first().sectionName)
    }

    @Test
    fun prapatra3_analyzesQuestionsAndLos_excludesAbsent_detectsMismatchAndReconcilesWithPrapatra1() {
        val qsSecA = listOf(
            PratibhaParvQuestionItem(questionNumber = 1, maxMarks = 1.0, loCode = "M701", loDescriptionHi = "पूर्णांक संख्या संक्रिया", questionText = "(-5) + 8 = ?"),
            PratibhaParvQuestionItem(questionNumber = 2, maxMarks = 3.0, loCode = "M701", loDescriptionHi = "पूर्णांक संख्या संक्रिया", questionText = "सरल कीजिए"),
            PratibhaParvQuestionItem(questionNumber = 3, maxMarks = 2.0, loCode = "", questionText = "बिना टैग प्रश्न")
        )
        // Sec B has a mismatched maxMarks on Q2 -> tests blueprint mismatch fallback!
        val qsSecB = listOf(
            PratibhaParvQuestionItem(questionNumber = 1, maxMarks = 1.0, loCode = "M701", loDescriptionHi = "पूर्णांक संख्या संक्रिया"),
            PratibhaParvQuestionItem(questionNumber = 2, maxMarks = 5.0, loCode = "M701", loDescriptionHi = "पूर्णांक संख्या संक्रिया"),
            PratibhaParvQuestionItem(questionNumber = 3, maxMarks = 2.0, loCode = "")
        )

        val students = listOf(
            stu("a1", "7", "A", "AARAV", "1"),
            stu("a2", "7", "A", "NEHA", "2"),
            stu("a3", "7", "A", "VIKAS", "3"), // Absent!
            stu("b1", "7", "B", "KABIR", "1")
        )

        val examA = PratibhaParvExam(
            id = "ex_7a_math",
            academicSession = "2026-27",
            className = "7",
            section = "A",
            subjectName = "गणित (Mathematics)",
            copiedFromSectionId = "",
            questions = qsSecA,
            totalMaxMarks = 6.0
        )
        val examB = PratibhaParvExam(
            id = "ex_7b_math",
            academicSession = "2026-27",
            className = "7",
            section = "B",
            subjectName = "गणित (Mathematics)",
            copiedFromSectionId = "7-A",
            questions = qsSecB,
            totalMaxMarks = 8.0
        )

        // Sec A entries:
        // a1: Q1=1 (full), Q2=3 (full), Q3=0 (zero) -> sum = 4
        // a2: Q1=0 (zero), Q2=1 (partial), Q3="" (unattempted blank, NOT zero) -> sum = 1
        // a3: Absent (excluded from denominators!)
        val sheetA = PratibhaParvSheet(
            id = "sh_7a_math",
            examId = "ex_7a_math",
            academicSession = "2026-27",
            className = "7",
            section = "A",
            subjectName = "गणित (Mathematics)",
            totalMaxMarks = 6.0,
            questionsSnapshot = qsSecA,
            studentEntries = mapOf(
                "a1" to PratibhaParvStudentEntry("a1", "1", "AARAV", absent = false, questionMarks = mapOf("1" to "1", "2" to "3", "3" to "0")),
                "a2" to PratibhaParvStudentEntry("a2", "2", "NEHA", absent = false, questionMarks = mapOf("1" to "0", "2" to "1")),
                "a3" to PratibhaParvStudentEntry("a3", "3", "VIKAS", absent = true)
            )
        )
        val sheetB = PratibhaParvSheet(
            id = "sh_7b_math",
            examId = "ex_7b_math",
            academicSession = "2026-27",
            className = "7",
            section = "B",
            subjectName = "गणित (Mathematics)",
            totalMaxMarks = 8.0,
            questionsSnapshot = qsSecB,
            studentEntries = mapOf(
                "b1" to PratibhaParvStudentEntry("b1", "1", "KABIR", absent = false, questionMarks = mapOf("1" to "1", "2" to "5", "3" to "2"))
            )
        )

        val singleSecReport = PratibhaParvPrapatra3Engine.calculatePrapatra3Dataset(
            academicSession = "2026-27",
            schoolNameHi = "सांदीपनि विद्यालय शाजापुर",
            udiseCode = "23220413604",
            className = "7",
            sectionIds = listOf("A"),
            subjectName = "गणित (Mathematics)",
            allStudents = students,
            exams = listOf(examA, examB),
            sheets = listOf(sheetA, sheetB)
        )

        assertEquals(Prapatra3EmptyState.READY, singleSecReport.emptyState)
        assertEquals(3, singleSecReport.enrolledCount)
        assertEquals(2, singleSecReport.presentCount)
        assertEquals(1, singleSecReport.absentCount)
        assertTrue(singleSecReport.reconciledWithPrapatra1)
        assertFalse(singleSecReport.hasBlueprintMismatch)

        val q2 = singleSecReport.questionRows.first { it.questionNo == 2 }
        assertEquals(2, q2.presentWithEntryCount) // Absent student a3 strictly excluded!
        assertEquals(1, q2.fullCount)
        assertEquals(1, q2.partialCount)
        assertEquals(0, q2.zeroCount)
        assertEquals(67, q2.masteryPct) // (3 + 1) / (2 * 3) = 4/6 = 66.66 -> 67%
        assertEquals(Prapatra3DifficultyLevel.MODERATE, q2.difficultyLevel)

        val q3 = singleSecReport.questionRows.first { it.questionNo == 3 }
        assertEquals(1, q3.presentWithEntryCount) // a2 left blank, not counted as 0!
        assertEquals(1, q3.unattemptedCount)
        assertEquals(1, q3.zeroCount)
        assertEquals("LO-अनिर्दिष्ट", q3.loCode)
        assertEquals(0, q3.masteryPct)
        assertEquals(Prapatra3DifficultyLevel.HARD, q3.difficultyLevel)
        assertEquals(1, q3.weakStudentsList.size)

        // LO M701 combines Q1 (1+0=1 out of 2) + Q2 (3+1=4 out of 6) => 5/8 = 63%
        val loM701 = singleSecReport.loRows.first { it.loCode == "M701" }
        assertEquals("Q1, Q2", loM701.questionNumbersLabel)
        assertEquals(63, loM701.loMasteryPct)

        // Verify Multi-section Combined detects blueprint mismatch & aggregates LOs safely
        val combinedReport = PratibhaParvPrapatra3Engine.calculatePrapatra3Dataset(
            academicSession = "2026-27",
            schoolNameHi = "सांदीपनि विद्यालय शाजापुर",
            udiseCode = "23220413604",
            className = "7",
            sectionIds = listOf("A", "B"),
            subjectName = "गणित (Mathematics)",
            allStudents = students,
            exams = listOf(examA, examB),
            sheets = listOf(sheetA, sheetB)
        )
        assertTrue(combinedReport.hasBlueprintMismatch)
        assertTrue(combinedReport.usingLoAggregationFallback)
        // Combined M701 adds Sec B's b1 (1+5=6 out of 6) => 11/14 = 79% -> Mastered (>75%)
        val combinedLo = combinedReport.loRows.first { it.loCode == "M701" }
        assertEquals(79, combinedLo.loMasteryPct)
        assertEquals(Prapatra3DifficultyLevel.EASY, combinedLo.difficultyLevel)

        val html3 = PratibhaParvPrapatra3Exporter.buildPrintableHtml(
            report = singleSecReport,
            viewMode = Prapatra3ViewMode.COMBINED_FULL,
            paperSize = Prapatra3PaperSize.A4_LANDSCAPE,
            showQuestionText = true,
            showChartsOnPrint = true
        )
        assertTrue(html3.contains("शैक्षिक मूल्यांकन प्रपत्र-3"))
        assertTrue(html3.contains("M701"))
        assertTrue(html3.contains("LO-अनिर्दिष्ट"))
        assertTrue(html3.contains("#dc2626"))
    }
}
