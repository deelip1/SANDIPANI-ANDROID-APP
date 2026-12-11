package com.example.util

import com.example.data.model.ExamTermType
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.TermExamMarkRecord
import com.example.data.model.TermExamSchedule
import java.util.Locale
import kotlin.math.roundToInt

data class TermGradeOutcome(
    val percentage: Double,
    val grade: String,
    val gradeLabelHi: String,
    val gradeLabelEn: String,
    val passed: Boolean
)

data class TermScheduleSummary(
    val totalStudents: Int,
    val enteredCount: Int,
    val presentCount: Int,
    val absentCount: Int,
    val passedCount: Int,
    val failedCount: Int,
    val passPercent: Double,
    val averagePercent: Double,
    val highestMarks: Double,
    val lowestMarks: Double,
    val gradeDistribution: Map<String, Int>
)

data class StudentTermReportRow(
    val studentId: String,
    val studentName: String,
    val rollNo: String,
    val className: String,
    val section: String,
    val subjectsAppeared: Int,
    val subjectsAbsent: Int,
    val totalObtained: Double,
    val totalMax: Double,
    val overallPercent: Double,
    val overallGrade: String,
    val overallPassed: Boolean,
    val rank: Int,
    val subjectMarks: Map<String, TermExamMarkRecord>
)

/**
 * Pure Kotlin calculation engine for 5-Wing Term-Wise Examinations:
 * - Official MP Board / RSKMP Grade Band computation (A+ to E + AB)
 * - Cross-wing schedule & invigilator clash validation
 * - Per-schedule summary analytics and multi-subject student term report cards
 * - UTF-8 CSV export
 */
object TermExaminationEngine {

    val GRADE_ORDER = listOf("A+", "A", "B+", "B", "C+", "C", "D", "E", "AB")

    fun calculateGradeAndStatus(
        obtainedMarks: Double,
        maxMarks: Double,
        passingMarks: Double,
        absent: Boolean
    ): TermGradeOutcome {
        if (absent) {
            return TermGradeOutcome(
                percentage = 0.0,
                grade = "AB",
                gradeLabelHi = "अनुपस्थित",
                gradeLabelEn = "Absent",
                passed = false
            )
        }
        val safeMax = maxMarks.coerceAtLeast(1.0)
        val safeObtained = obtainedMarks.coerceIn(0.0, safeMax)
        val rawPct = (safeObtained / safeMax) * 100.0
        val roundedPct = (rawPct * 10.0).roundToInt() / 10.0
        val passed = safeObtained + 1e-6 >= passingMarks.coerceIn(0.0, safeMax)

        val (grade, hi, en) = when {
            roundedPct >= 85.0 -> Triple("A+", "अति उत्कृष्ट", "Outstanding")
            roundedPct >= 75.0 -> Triple("A", "उत्कृष्ट", "Excellent")
            roundedPct >= 66.0 -> Triple("B+", "अति उत्तम", "Very Good")
            roundedPct >= 56.0 -> Triple("B", "उत्तम", "Good")
            roundedPct >= 51.0 -> Triple("C+", "औसत से ऊपर", "Above Average")
            roundedPct >= 46.0 -> Triple("C", "औसत", "Average")
            roundedPct >= 33.0 -> Triple("D", "सामान्य / उत्तीर्ण", "Marginal / Pass")
            else -> Triple("E", "सुधार आवश्यक", "Needs Improvement")
        }

        return TermGradeOutcome(
            percentage = roundedPct,
            grade = grade,
            gradeLabelHi = hi,
            gradeLabelEn = en,
            passed = passed
        )
    }

    /**
     * Checks for date+shift clashes:
     * 1) Same Class-Section already has an exam in the same Date & Shift.
     * 2) Same Invigilator is assigned to another room/class in the same Date & Shift across ANY of the 5 wings.
     */
    fun detectScheduleClash(
        candidate: TermExamSchedule,
        existingSchedules: List<TermExamSchedule>
    ): String? {
        val date = candidate.examDateIso.trim()
        if (date.isBlank()) return null

        val others = existingSchedules.filter {
            it.id != candidate.id &&
                it.examDateIso.trim().equals(date, ignoreCase = true) &&
                it.shift.equals(candidate.shift, ignoreCase = true)
        }

        val classClash = others.firstOrNull {
            it.className.trim().equals(candidate.className.trim(), ignoreCase = true) &&
                it.section.trim().equals(candidate.section.trim(), ignoreCase = true)
        }
        if (classClash != null) {
            return "टकराव: कक्षा ${candidate.className}-${candidate.section} की '${classClash.subjectName}' परीक्षा पहले से $date (${classClash.shiftEnum.hindiLabel}) को निर्धारित है।"
        }

        val invUid = candidate.invigilatorUid.trim()
        if (invUid.isNotBlank()) {
            val invClash = others.firstOrNull {
                it.invigilatorUid.trim().equals(invUid, ignoreCase = true)
            }
            if (invClash != null) {
                return "पर्यवेक्षक टकराव (Cross-Wing): ${candidate.invigilatorName} पहले से $date (${invClash.shiftEnum.hindiLabel}) को कक्षा ${invClash.className}-${invClash.section} (${invClash.wingEnum.hindiLabel}) में ड्यूटी पर हैं।"
            }
        }
        return null
    }

    fun computeScheduleSummary(
        schedule: TermExamSchedule,
        marksForSchedule: List<TermExamMarkRecord>,
        classStudents: List<Student>
    ): TermScheduleSummary {
        val totalStudents = maxOf(classStudents.size, marksForSchedule.size)
        val enteredCount = marksForSchedule.size
        val absentCount = marksForSchedule.count { it.absent }
        val presentMarks = marksForSchedule.filter { !it.absent }
        val presentCount = presentMarks.size
        val passedCount = presentMarks.count { it.passed }
        val failedCount = presentCount - passedCount

        val passPercent = if (presentCount > 0) ((passedCount * 1000.0) / presentCount).roundToInt() / 10.0 else 0.0
        val avgPercent = if (presentCount > 0) {
            ((presentMarks.sumOf { it.percentage } * 10.0) / presentCount).roundToInt() / 10.0
        } else 0.0
        val highest = presentMarks.maxOfOrNull { it.obtainedMarks } ?: 0.0
        val lowest = presentMarks.minOfOrNull { it.obtainedMarks } ?: 0.0

        val dist = linkedMapOf<String, Int>()
        GRADE_ORDER.forEach { dist[it] = 0 }
        marksForSchedule.forEach { m ->
            val g = if (m.absent) "AB" else m.grade.ifBlank { "E" }
            dist[g] = (dist[g] ?: 0) + 1
        }

        return TermScheduleSummary(
            totalStudents = totalStudents,
            enteredCount = enteredCount,
            presentCount = presentCount,
            absentCount = absentCount,
            passedCount = passedCount,
            failedCount = failedCount,
            passPercent = passPercent,
            averagePercent = avgPercent,
            highestMarks = highest,
            lowestMarks = lowest,
            gradeDistribution = dist
        )
    }

    fun buildStudentTermReportCards(
        termType: ExamTermType,
        wing: SchoolWing,
        className: String,
        section: String,
        schedules: List<TermExamSchedule>,
        marks: List<TermExamMarkRecord>,
        students: List<Student>
    ): List<StudentTermReportRow> {
        val matchingSchedules = schedules.filter {
            it.termEnum == termType &&
                it.className.trim().equals(className.trim(), ignoreCase = true) &&
                it.section.trim().equals(section.trim(), ignoreCase = true)
        }
        val scheduleIds = matchingSchedules.map { it.id }.toSet()
        val relevantMarks = marks.filter {
            it.scheduleId in scheduleIds || (
                it.termEnum == termType &&
                    it.className.trim().equals(className.trim(), ignoreCase = true) &&
                    it.section.trim().equals(section.trim(), ignoreCase = true)
                )
        }
        val marksByStudent = relevantMarks.groupBy { it.studentId }
        val classStudents = students.filter {
            it.className.trim().equals(className.trim(), ignoreCase = true) &&
                it.section.trim().equals(section.trim(), ignoreCase = true)
        }.sortedWith(compareBy({ it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }, { it.name.lowercase(Locale.ROOT) }))

        val baseRows = classStudents.map { st ->
            val stMarks = marksByStudent[st.id].orEmpty()
            val bySubject = stMarks.associateBy { it.subjectName }
            val present = stMarks.filter { !it.absent }
            val absentCnt = stMarks.count { it.absent }
            val totalObt = present.sumOf { it.obtainedMarks }
            val totalMax = stMarks.sumOf { it.maxMarks }.coerceAtLeast(if (stMarks.isEmpty()) 0.0 else 1.0)
            val outcome = if (stMarks.isEmpty()) {
                TermGradeOutcome(0.0, "-", "", "", false)
            } else if (present.isEmpty()) {
                calculateGradeAndStatus(0.0, totalMax, totalMax * 0.33, absent = true)
            } else {
                val allSubjectsPassed = stMarks.all { !it.absent && it.passed }
                val rawOutcome = calculateGradeAndStatus(totalObt, totalMax, totalMax * 0.33, absent = false)
                rawOutcome.copy(passed = allSubjectsPassed && rawOutcome.passed)
            }
            StudentTermReportRow(
                studentId = st.id,
                studentName = st.name,
                rollNo = st.rollNo,
                className = st.className,
                section = st.section,
                subjectsAppeared = present.size,
                subjectsAbsent = absentCnt,
                totalObtained = totalObt,
                totalMax = totalMax,
                overallPercent = outcome.percentage,
                overallGrade = outcome.grade,
                overallPassed = outcome.passed,
                rank = 0,
                subjectMarks = bySubject
            )
        }

        // Assign dense ranks based on overallPercent among students with marks
        val rankedPercents = baseRows
            .filter { it.subjectsAppeared > 0 }
            .map { it.overallPercent }
            .distinct()
            .sortedDescending()
        val rankByPct = rankedPercents.withIndex().associate { (idx, pct) -> pct to (idx + 1) }

        return baseRows.map { row ->
            row.copy(rank = if (row.subjectsAppeared > 0) rankByPct[row.overallPercent] ?: 0 else 0)
        }
    }

    fun formatMarkNumber(v: Double): String {
        val rounded = (v * 100.0).roundToInt() / 100.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    }

    fun buildScheduleMarksCsv(
        schedule: TermExamSchedule,
        marks: List<TermExamMarkRecord>,
        students: List<Student>
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("Term,Wing,Class,Section,Subject,ExamDate,RollNo,StudentName,Status,ObtainedMarks,MaxMarks,Percentage,Grade,Result,Remarks")
        val markByStudent = marks.associateBy { it.studentId }
        val sortedStudents = students.sortedWith(compareBy({ it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }, { it.name }))
        sortedStudents.forEach { st ->
            val m = markByStudent[st.id]
            val status = when {
                m == null -> "PENDING"
                m.absent -> "ABSENT"
                else -> "PRESENT"
            }
            val obt = if (m == null || m.absent) "" else formatMarkNumber(m.obtainedMarks)
            val pct = if (m == null || m.absent) "" else "${m.percentage}%"
            val grade = m?.grade ?: ""
            val res = when {
                m == null -> ""
                m.absent -> "AB"
                m.passed -> "PASS"
                else -> "NEEDS IMPROVEMENT"
            }
            val safeName = st.name.replace("\"", "\"\"")
            val safeRem = (m?.remarks.orEmpty()).replace("\"", "\"\"")
            sb.appendLine(
                "\"${schedule.termEnum.englishLabel}\",\"${schedule.wingEnum.englishLabel}\",\"${schedule.className}\",\"${schedule.section}\",\"${schedule.subjectName}\",\"${schedule.examDateIso}\",\"${st.rollNo}\",\"$safeName\",\"$status\",\"$obt\",\"${formatMarkNumber(schedule.maxMarks)}\",\"$pct\",\"$grade\",\"$res\",\"$safeRem\""
            )
        }
        return sb.toString()
    }
}
