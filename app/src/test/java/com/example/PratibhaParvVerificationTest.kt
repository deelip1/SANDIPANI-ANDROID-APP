package com.example

import com.example.data.model.PRATIBHA_PARV_CLASSES
import com.example.data.model.PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvGradeBand
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.PratibhaParvRemedialPlan
import com.example.data.model.PratibhaParvRemedialStatus
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSheetStatus
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.model.QuestionResponseCategory
import com.example.data.model.Student
import com.example.util.PratibhaParvAnalyticsEngine
import com.example.util.PratibhaParvPdfExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * End-to-end pure JVM verification suite for Pratibha Parv 2026 (Classes 3–8):
 * - Default 26-question 60-mark paper structure
 * - Full, partial, zero, dash (not attempted), blank (not entered), absent, and incomplete handling
 * - Grade band assignment & strict reconciliation with appeared students
 * - Question-wise full-correct %, Top 10 weak questions, and LO-wise analysis
 * - >50 students continuous numbering (55 students)
 * - Bulk Excel paste parsing & cell validation
 * - School consolidated dashboard subject separation & single-logo PDF guarantee
 */
class PratibhaParvVerificationTest {

    @Test
    fun `default 26-question paper totals exactly 60 marks and covers Classes 3 to 8`() {
        assertEquals(listOf("3", "4", "5", "6", "7", "8"), PRATIBHA_PARV_CLASSES)
        val questions = PratibhaParvQuestionItem.default26Questions()
        assertEquals(26, questions.size)
        assertEquals(10.0, questions.subList(0, 10).sumOf { it.maxMarks }, 0.001)
        assertEquals(12.0, questions.subList(10, 16).sumOf { it.maxMarks }, 0.001)
        assertEquals(18.0, questions.subList(16, 22).sumOf { it.maxMarks }, 0.001)
        assertEquals(20.0, questions.subList(22, 26).sumOf { it.maxMarks }, 0.001)
        assertEquals(60.0, questions.sumOf { it.maxMarks }, 0.001)
        assertEquals(1, PratibhaParvPdfExporter.LOGOS_DRAWN_PER_PAGE)
    }

    @Test
    fun `cell validation rejects over-max, negative, and decimals when disabled while preserving blank vs dash vs zero`() {
        assertTrue(PratibhaParvAnalyticsEngine.validateCellInput("", 3.0, false).first)
        assertTrue(PratibhaParvAnalyticsEngine.validateCellInput("—", 3.0, false).first)
        assertTrue(PratibhaParvAnalyticsEngine.validateCellInput("-", 3.0, false).first)
        assertTrue(PratibhaParvAnalyticsEngine.validateCellInput("0", 3.0, false).first)
        assertTrue(PratibhaParvAnalyticsEngine.validateCellInput("3", 3.0, false).first)
        assertFalse("Must reject marks exceeding question maxMarks", PratibhaParvAnalyticsEngine.validateCellInput("4", 3.0, false).first)
        assertFalse("Must reject negative marks", PratibhaParvAnalyticsEngine.validateCellInput("-1", 3.0, false).first)
        assertFalse("Must reject decimals when allowDecimalMarks=false", PratibhaParvAnalyticsEngine.validateCellInput("1.5", 3.0, false).first)
        assertTrue("Must allow decimals when allowDecimalMarks=true", PratibhaParvAnalyticsEngine.validateCellInput("1.5", 3.0, true).first)

        assertEquals(QuestionResponseCategory.NOT_ENTERED, PratibhaParvAnalyticsEngine.classifyCell("", 3.0))
        assertEquals(QuestionResponseCategory.NOT_ATTEMPTED, PratibhaParvAnalyticsEngine.classifyCell("—", 3.0))
        assertEquals(QuestionResponseCategory.INCORRECT, PratibhaParvAnalyticsEngine.classifyCell("0", 3.0))
        assertEquals(QuestionResponseCategory.PARTIALLY_CORRECT, PratibhaParvAnalyticsEngine.classifyCell("2", 3.0))
        assertEquals(QuestionResponseCategory.FULLY_CORRECT, PratibhaParvAnalyticsEngine.classifyCell("3", 3.0))
    }

    @Test
    fun `grade bands strictly match official 60-mark template boundaries`() {
        val bands = PratibhaParvGradeBand.default60MarkBands()
        assertEquals("A+", PratibhaParvAnalyticsEngine.assignGradeByMarks(60.0, 60.0, bands))
        assertEquals("A+", PratibhaParvAnalyticsEngine.assignGradeByMarks(52.0, 60.0, bands))
        assertEquals("A", PratibhaParvAnalyticsEngine.assignGradeByMarks(51.0, 60.0, bands))
        assertEquals("A", PratibhaParvAnalyticsEngine.assignGradeByMarks(46.0, 60.0, bands))
        assertEquals("B+", PratibhaParvAnalyticsEngine.assignGradeByMarks(45.0, 60.0, bands))
        assertEquals("B+", PratibhaParvAnalyticsEngine.assignGradeByMarks(40.0, 60.0, bands))
        assertEquals("B", PratibhaParvAnalyticsEngine.assignGradeByMarks(39.0, 60.0, bands))
        assertEquals("B", PratibhaParvAnalyticsEngine.assignGradeByMarks(34.0, 60.0, bands))
        assertEquals("C+", PratibhaParvAnalyticsEngine.assignGradeByMarks(33.0, 60.0, bands))
        assertEquals("C+", PratibhaParvAnalyticsEngine.assignGradeByMarks(31.0, 60.0, bands))
        assertEquals("C", PratibhaParvAnalyticsEngine.assignGradeByMarks(30.0, 60.0, bands))
        assertEquals("C", PratibhaParvAnalyticsEngine.assignGradeByMarks(28.0, 60.0, bands))
        assertEquals("D", PratibhaParvAnalyticsEngine.assignGradeByMarks(27.0, 60.0, bands))
        assertEquals("D", PratibhaParvAnalyticsEngine.assignGradeByMarks(20.0, 60.0, bands))
        assertEquals("E", PratibhaParvAnalyticsEngine.assignGradeByMarks(19.0, 60.0, bands))
        assertEquals("E", PratibhaParvAnalyticsEngine.assignGradeByMarks(0.0, 60.0, bands))
    }

    @Test
    fun `student, question-wise, LO-wise, Top-10, absent, and incomplete analytics reconcile accurately`() {
        val questions = PratibhaParvQuestionItem.default26Questions().map { q ->
            when (q.questionNumber) {
                in 1..5 -> q.copy(loCode = "M601", loDescriptionHi = "संख्या पद्धति समझ")
                in 6..10 -> q.copy(loCode = "M602", loDescriptionHi = "भिन्न एवं दशमलव")
                else -> q.copy(loCode = "M603", loDescriptionHi = "ज्यामिति व मापन")
            }
        }
        val students = listOf(
            Student(id = "s1", rollNo = "1", name = "Aarav Full", className = "6", section = "A"),
            Student(id = "s2", rollNo = "2", name = "Diya Partial", className = "6", section = "A"),
            Student(id = "s3", rollNo = "3", name = "Kabir Zero", className = "6", section = "A"),
            Student(id = "s4", rollNo = "4", name = "Meera Absent", className = "6", section = "A"),
            Student(id = "s5", rollNo = "5", name = "Rohan Incomplete", className = "6", section = "A")
        )

        // s1: Full marks in all 26 questions -> 60/60 (100%, A+)
        val s1Marks = questions.associate { it.questionNumber.toString() to it.maxMarks.toInt().toString() }
        // s2: Q1=1 (full), Q2=— (not attempted), Q11=1 (partial of 2), Q23=3 (partial of 5), rest 0 -> total = 5/60 (E)
        val s2Marks = questions.associate { q ->
            val v = when (q.questionNumber) {
                1 -> "1"
                2 -> PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN
                11 -> "1"
                23 -> "3"
                else -> "0"
            }
            q.questionNumber.toString() to v
        }
        // s3: 0 in all 26 questions -> 0/60 (E)
        val s3Marks = questions.associate { it.questionNumber.toString() to "0" }
        // s5: Only Q1 entered -> incomplete (must NOT get a grade, must NOT enter question denominator!)
        val s5Marks = mapOf("1" to "1")

        val sheet = PratibhaParvSheet(
            id = "sheet_6A_math",
            examId = "exam_6A_math",
            className = "6",
            section = "A",
            subjectName = "गणित (Mathematics)",
            status = PratibhaParvSheetStatus.APPROVED.name,
            questionsSnapshot = questions,
            gradeBandsSnapshot = PratibhaParvGradeBand.default60MarkBands(),
            studentEntries = mapOf(
                "s1" to PratibhaParvStudentEntry("s1", "1", "Aarav Full", absent = false, questionMarks = s1Marks),
                "s2" to PratibhaParvStudentEntry("s2", "2", "Diya Partial", absent = false, questionMarks = s2Marks),
                "s3" to PratibhaParvStudentEntry("s3", "3", "Kabir Zero", absent = false, questionMarks = s3Marks),
                "s4" to PratibhaParvStudentEntry("s4", "4", "Meera Absent", absent = true),
                "s5" to PratibhaParvStudentEntry("s5", "5", "Rohan Incomplete", absent = false, questionMarks = s5Marks)
            )
        )

        val analysis = PratibhaParvAnalyticsEngine.analyzeSheet(sheet, students)

        assertEquals(5, analysis.totalEnrolled)
        assertEquals(3, analysis.totalPresentAssessed)
        assertEquals(1, analysis.totalAbsent)
        assertEquals(1, analysis.totalIncomplete)
        assertEquals("Grade distribution sum MUST equal appeared complete students", 3, analysis.totalGradedCount)
        assertEquals(
            "Graded + Absent + Incomplete MUST equal total enrolled",
            analysis.totalEnrolled,
            analysis.totalGradedCount + analysis.totalAbsent + analysis.totalIncomplete
        )

        // Check individual students
        val s1Row = analysis.studentRows.first { it.studentId == "s1" }
        assertEquals(60.0, s1Row.totalObtained, 0.01)
        assertEquals("A+", s1Row.grade)
        assertEquals(26, s1Row.fullyCorrectCount)

        val s2Row = analysis.studentRows.first { it.studentId == "s2" }
        assertEquals(5.0, s2Row.totalObtained, 0.01)
        assertEquals("E", s2Row.grade)
        assertEquals(1, s2Row.fullyCorrectCount)
        assertEquals(2, s2Row.partiallyCorrectCount)
        assertEquals(1, s2Row.notAttemptedCount)
        assertEquals(22, s2Row.incorrectCount)

        val s4Row = analysis.studentRows.first { it.studentId == "s4" }
        assertTrue(s4Row.isAbsent)
        assertEquals("AB", s4Row.grade)

        val s5Row = analysis.studentRows.first { it.studentId == "s5" }
        assertFalse(s5Row.isComplete)
        assertEquals("—", s5Row.grade)
        assertEquals(25, s5Row.unenteredCount)

        // Question 1: s1=1 (full), s2=1 (full), s3=0 (wrong) -> 2/3 = 66.67% (s4 absent & s5 incomplete excluded!)
        val q1 = analysis.questionRows.first { it.questionNumber == 1 }
        assertEquals(3, q1.assessedCount)
        assertEquals(2, q1.fullCorrectCount)
        assertEquals(1, q1.wrongCount)
        assertEquals(66.67, q1.fullCorrectPercent, 0.05)

        // Question 2: s1=1 (full), s2=— (not attempted), s3=0 (wrong) -> 1/3 = 33.33%
        val q2 = analysis.questionRows.first { it.questionNumber == 2 }
        assertEquals(3, q2.assessedCount)
        assertEquals(1, q2.fullCorrectCount)
        assertEquals(1, q2.notAttemptedCount)
        assertEquals(1, q2.wrongCount)
        assertEquals(33.33, q2.fullCorrectPercent, 0.05)

        // Top 10 weak questions should have 10 available slots, all with 33.33% (Q2..Q11 before Q1's 66.67%)
        assertEquals(10, analysis.top10WeakQuestions.count { it.isAvailable })
        assertEquals(2, analysis.top10WeakQuestions.first().questionNumber)
        assertTrue("Q1 (66.67%) must NOT be in Top 10 when 25 other questions are at 33.33%", analysis.top10WeakQuestions.none { it.questionNumber == 1 })

        // LO analysis has 3 mapped LOs (M601, M602, M603)
        assertEquals(3, analysis.loRows.size)
        val loM601 = analysis.loRows.first { it.loCode == "M601" }
        assertEquals(5, loM601.mappedQuestionNumbers.size)
    }

    @Test
    fun `more than 50 students maintain continuous serial numbering and Excel bulk paste imports cleanly`() {
        val roster55 = (1..55).map { idx ->
            Student(id = "stu_$idx", rollNo = "$idx", name = "Student $idx", className = "8", section = "B")
        }
        val questions = PratibhaParvQuestionItem.default26Questions()
        val sheet = PratibhaParvSheet(
            id = "sheet_8B_hindi",
            examId = "exam_8B_hindi",
            className = "8",
            section = "B",
            subjectName = "हिंदी (Hindi)",
            questionsSnapshot = questions
        )
        val analysis = PratibhaParvAnalyticsEngine.analyzeSheet(sheet, roster55)
        assertEquals(55, analysis.studentRows.size)
        assertEquals(1, analysis.studentRows.first().serialNumber)
        assertEquals(55, analysis.studentRows.last().serialNumber)

        // Bulk paste 2 rows from Excel: Roll 1 with all full marks, Roll 2 AB
        val fullMarksLine = "1\tStudent 1\t" + questions.joinToString("\t") { it.maxMarks.toInt().toString() }
        val absentLine = "2\tStudent 2\tAB"
        val (merged, applied, warnings) = PratibhaParvAnalyticsEngine.parseExcelBulkPaste(
            pastedText = "$fullMarksLine\n$absentLine",
            roster = roster55,
            questions = questions,
            existingEntries = emptyMap(),
            allowDecimalMarks = false
        )
        assertEquals(2, applied)
        assertTrue(warnings.isEmpty())
        assertFalse(merged["stu_1"]!!.absent)
        assertEquals("5", merged["stu_1"]!!.questionMarks["26"])
        assertTrue(merged["stu_2"]!!.absent)
    }

    @Test
    fun `school consolidated dashboard keeps subjects strictly separate`() {
        val students = listOf(
            Student(id = "c3s1", rollNo = "1", name = "Ananya", className = "3", section = "A"),
            Student(id = "c8s1", rollNo = "1", name = "Vikram", className = "8", section = "A")
        )
        val qs = PratibhaParvQuestionItem.default26Questions()
        val fullMarks = qs.associate { it.questionNumber.toString() to it.maxMarks.toInt().toString() }
        val sheetHindi = PratibhaParvSheet(
            id = "s_c3_hi",
            examId = "e_c3_hi",
            className = "3",
            section = "A",
            subjectName = "हिंदी (Hindi)",
            status = PratibhaParvSheetStatus.PUBLISHED.name,
            questionsSnapshot = qs,
            studentEntries = mapOf("c3s1" to PratibhaParvStudentEntry("c3s1", "1", "Ananya", false, fullMarks))
        )
        val sheetMath = PratibhaParvSheet(
            id = "s_c8_ma",
            examId = "e_c8_ma",
            className = "8",
            section = "A",
            subjectName = "गणित (Mathematics)",
            status = PratibhaParvSheetStatus.APPROVED.name,
            questionsSnapshot = qs,
            studentEntries = mapOf("c8s1" to PratibhaParvStudentEntry("c8s1", "1", "Vikram", false, fullMarks))
        )
        val remedial = listOf(
            PratibhaParvRemedialPlan(id = "r1", status = PratibhaParvRemedialStatus.REASSESSMENT_DONE.name)
        )
        val dash = PratibhaParvAnalyticsEngine.buildConsolidatedDashboard(
            sheets = listOf(sheetHindi, sheetMath),
            allStudents = students,
            remedialPlans = remedial
        )
        assertEquals(2, dash.totalSheets)
        assertEquals(2, dash.approvedOrPublishedSheets)
        assertEquals("Subjects must remain strictly separate rows", 2, dash.subjectStats.size)
        assertEquals(1, dash.remedialReassessedCount)
    }
}
