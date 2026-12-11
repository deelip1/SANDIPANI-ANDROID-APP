package com.example

import com.example.data.model.DakshataExam
import com.example.data.model.DakshataExamType
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.ExamTermType
import com.example.data.model.MarkEntryStatus
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.model.Student
import com.example.data.model.TermExamMarkRecord
import com.example.data.model.TermExamSchedule
import com.example.util.PerformanceSourceFilter
import com.example.util.StudentPerformanceAnalyticsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentPerformanceAnalyticsEngineTest {

    private val sampleStudents = listOf(
        Student(id = "s1", name = "Aarav Sharma", rollNo = "1", className = "8", section = "A"),
        Student(id = "s2", name = "Meera Verma", rollNo = "2", className = "8", section = "A"),
        Student(id = "s3", name = "Rohan Patidar", rollNo = "3", className = "8", section = "A")
    )

    @Test
    fun computesMultiTermTrendAndIndividualStudentDeltaAccurately() {
        val schedules = listOf(
            TermExamSchedule(
                id = "sch_q",
                termType = ExamTermType.QUARTERLY.name,
                className = "8",
                section = "A",
                subjectName = "गणित",
                examDateIso = "2026-09-15",
                maxMarks = 100.0,
                passingMarks = 33.0
            ),
            TermExamSchedule(
                id = "sch_h",
                termType = ExamTermType.HALF_YEARLY.name,
                className = "8",
                section = "A",
                subjectName = "गणित",
                examDateIso = "2026-12-10",
                maxMarks = 100.0,
                passingMarks = 33.0
            )
        )
        val marks = listOf(
            // Quarterly: s1 = 70% (B+), s2 = 90% (A+), s3 = 30% (E, fail) -> avg = 63.3%
            TermExamMarkRecord(
                id = "m1", scheduleId = "sch_q", termType = ExamTermType.QUARTERLY.name,
                className = "8", section = "A", subjectName = "गणित",
                studentId = "s1", studentName = "Aarav Sharma", rollNo = "1",
                obtainedMarks = 70.0, maxMarks = 100.0, passingMarks = 33.0,
                percentage = 70.0, grade = "B+", passed = true
            ),
            TermExamMarkRecord(
                id = "m2", scheduleId = "sch_q", termType = ExamTermType.QUARTERLY.name,
                className = "8", section = "A", subjectName = "गणित",
                studentId = "s2", studentName = "Meera Verma", rollNo = "2",
                obtainedMarks = 90.0, maxMarks = 100.0, passingMarks = 33.0,
                percentage = 90.0, grade = "A+", passed = true
            ),
            TermExamMarkRecord(
                id = "m3", scheduleId = "sch_q", termType = ExamTermType.QUARTERLY.name,
                className = "8", section = "A", subjectName = "गणित",
                studentId = "s3", studentName = "Rohan Patidar", rollNo = "3",
                obtainedMarks = 30.0, maxMarks = 100.0, passingMarks = 33.0,
                percentage = 30.0, grade = "E", passed = false
            ),
            // Half-Yearly: s1 = 88% (A+, +18% gain!), s2 = 92% (A+), s3 = absent
            TermExamMarkRecord(
                id = "m4", scheduleId = "sch_h", termType = ExamTermType.HALF_YEARLY.name,
                className = "8", section = "A", subjectName = "गणित",
                studentId = "s1", studentName = "Aarav Sharma", rollNo = "1",
                obtainedMarks = 88.0, maxMarks = 100.0, passingMarks = 33.0,
                percentage = 88.0, grade = "A+", passed = true
            ),
            TermExamMarkRecord(
                id = "m5", scheduleId = "sch_h", termType = ExamTermType.HALF_YEARLY.name,
                className = "8", section = "A", subjectName = "गणित",
                studentId = "s2", studentName = "Meera Verma", rollNo = "2",
                obtainedMarks = 92.0, maxMarks = 100.0, passingMarks = 33.0,
                percentage = 92.0, grade = "A+", passed = true
            ),
            TermExamMarkRecord(
                id = "m6", scheduleId = "sch_h", termType = ExamTermType.HALF_YEARLY.name,
                className = "8", section = "A", subjectName = "गणित",
                studentId = "s3", studentName = "Rohan Patidar", rollNo = "3",
                obtainedMarks = 0.0, maxMarks = 100.0, passingMarks = 33.0,
                absent = true, percentage = 0.0, grade = "AB", passed = false
            )
        )

        val allPoints = StudentPerformanceAnalyticsEngine.extractAllAssessmentPoints(
            students = sampleStudents,
            termExamSchedules = schedules,
            termExamMarks = marks,
            dakshataExams = emptyList(),
            dakshataMarksSheets = emptyList(),
            pratibhaParvExams = emptyList(),
            pratibhaParvSheets = emptyList()
        )

        val classReport = StudentPerformanceAnalyticsEngine.buildReport(allPoints)
        assertTrue(classReport.hasChartData)
        assertEquals(5, classReport.totalEvaluatedEntries)
        assertEquals(1, classReport.totalAbsentEntries)
        assertEquals(2, classReport.trendPoints.size)
        // Chronological order: Quarterly before Half-Yearly
        assertEquals("त्रैमा.", classReport.trendPoints[0].shortLabel)
        assertEquals("अर्ध.", classReport.trendPoints[1].shortLabel)
        assertEquals(63.3, classReport.trendPoints[0].classAveragePercent, 0.1)
        assertEquals(90.0, classReport.trendPoints[1].classAveragePercent, 0.1)
        assertEquals(26.7, classReport.trendDeltaPercent, 0.1)

        // Grade Distribution: 3 x A+, 1 x B+, 1 x E
        val byGrade = classReport.gradeBuckets.associateBy { it.grade }
        assertEquals(3, byGrade["A+"]?.count)
        assertEquals(1, byGrade["B+"]?.count)
        assertEquals(1, byGrade["E"]?.count)
        assertEquals(0, byGrade["D"]?.count)

        // Most improved should rank Aarav (+18.0%) first; Needs support should contain Rohan
        assertEquals("s1", classReport.mostImproved.first().studentId)
        assertEquals(18.0, classReport.mostImproved.first().trendDeltaPercent, 0.1)
        assertTrue(classReport.needsSupport.any { it.studentId == "s3" })

        // Individual student comparison overlay for s1
        val studentOverlayReport = StudentPerformanceAnalyticsEngine.buildReport(
            allPoints = allPoints,
            selectedStudentId = "s1"
        )
        assertEquals(70.0, studentOverlayReport.trendPoints[0].selectedStudentPercent ?: 0.0, 0.1)
        assertEquals(88.0, studentOverlayReport.trendPoints[1].selectedStudentPercent ?: 0.0, 0.1)
        assertEquals(18.0, studentOverlayReport.trendDeltaPercent, 0.1)
    }

    @Test
    fun unifiesDakshataAndPratibhaParvSheetsWithSourceFiltering() {
        val dakshataExam = DakshataExam(
            id = "dx1",
            examName = "Unit Test 1",
            examType = DakshataExamType.UNIT_TEST.name,
            unitTestNumber = 1,
            className = "8",
            section = "A",
            subjectName = "विज्ञान",
            examDateDdMmYyyy = "15-08-2026",
            maxMarks = 20.0,
            passingMarks = 7.0
        )
        val dakshataSheet = DakshataMarksSheet(
            id = "dxs1",
            examId = "dx1",
            examName = "Unit Test 1",
            examType = DakshataExamType.UNIT_TEST.name,
            className = "8",
            section = "A",
            subjectName = "विज्ञान",
            maxMarks = 20.0,
            passingMarks = 7.0,
            entries = mapOf(
                "s1" to mapOf("status" to MarkEntryStatus.PRESENT.name, "marks" to 16.0),
                "s2" to mapOf("status" to MarkEntryStatus.PRESENT.name, "marks" to 18.0)
            )
        )

        val ppExam = PratibhaParvExam(
            id = "pp1",
            examYear = 2026,
            className = "8",
            section = "A",
            subjectName = "हिंदी",
            examDateIso = "2026-12-01",
            totalMaxMarks = 60.0
        )
        val ppSheet = PratibhaParvSheet(
            id = "pps1",
            examId = "pp1",
            examYear = 2026,
            className = "8",
            section = "A",
            subjectName = "हिंदी",
            examDateIso = "2026-12-01",
            totalMaxMarks = 60.0,
            studentEntries = mapOf(
                "s1" to PratibhaParvStudentEntry(
                    studentId = "s1",
                    studentName = "Aarav Sharma",
                    rollNo = "1",
                    questionMarks = mapOf("1" to "30", "2" to "24") // 54/60 = 90% -> A+
                )
            )
        )

        val allPoints = StudentPerformanceAnalyticsEngine.extractAllAssessmentPoints(
            students = sampleStudents,
            termExamSchedules = emptyList(),
            termExamMarks = emptyList(),
            dakshataExams = listOf(dakshataExam),
            dakshataMarksSheets = listOf(dakshataSheet),
            pratibhaParvExams = listOf(ppExam),
            pratibhaParvSheets = listOf(ppSheet)
        )

        val combined = StudentPerformanceAnalyticsEngine.buildReport(allPoints)
        assertEquals(3, combined.totalEvaluatedEntries)
        assertEquals(2, combined.subjectBars.size)
        assertEquals("हिंदी", combined.subjectBars.first().subjectName) // 90% vs 85%
        assertEquals(90.0, combined.subjectBars.first().averagePercent, 0.1)

        val onlyPratibha = StudentPerformanceAnalyticsEngine.buildReport(
            allPoints = allPoints,
            sourceFilter = PerformanceSourceFilter.PRATIBHA_PARV
        )
        assertEquals(1, onlyPratibha.totalEvaluatedEntries)
        assertEquals(90.0, onlyPratibha.overallAveragePercent, 0.1)
    }

    @Test
    fun handlesEmptyDatasetSafelyWithoutNaN() {
        val report = StudentPerformanceAnalyticsEngine.buildReport(emptyList())
        assertFalse(report.hasChartData)
        assertEquals(0, report.totalEvaluatedEntries)
        assertEquals(0.0, report.overallAveragePercent, 0.001)
        assertEquals(0.0, report.trendDeltaPercent, 0.001)
        assertEquals(8, report.gradeBuckets.size)
        assertTrue(report.gradeBuckets.all { it.count == 0 && it.sharePercent == 0.0 })
    }
}
