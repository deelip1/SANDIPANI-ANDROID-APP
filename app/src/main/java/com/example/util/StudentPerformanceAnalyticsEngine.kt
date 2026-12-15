package com.example.util

import com.example.data.model.DakshataExam
import com.example.data.model.DakshataExamType
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.ExamTermType
import com.example.data.model.MarkEntryStatus
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.Student
import com.example.data.model.StudentMarkCell
import com.example.data.model.TermExamMarkRecord
import com.example.data.model.TermExamSchedule
import java.util.Locale
import kotlin.math.roundToInt

enum class PerformanceSourceFilter(
    val hindiLabel: String,
    val englishLabel: String
) {
    ALL("सभी परीक्षाएँ", "All Exams"),
    TERM_EXAMS("टर्म परीक्षा", "Term Exams"),
    DAKSHATA("दक्षता", "Dakshata"),
    PRATIBHA_PARV("प्रतिभा पर्व", "Pratibha Parv")
}

data class UnifiedStudentAssessmentPoint(
    val source: PerformanceSourceFilter,
    val studentId: String,
    val studentName: String,
    val rollNo: String,
    val className: String,
    val section: String,
    val subjectName: String,
    val assessmentKey: String,
    val assessmentLabel: String,
    val shortAxisLabel: String,
    val chronologyWeight: Long,
    val obtainedMarks: Double,
    val maxMarks: Double,
    val percentage: Double,
    val grade: String,
    val passed: Boolean,
    val absent: Boolean
)

data class PerformanceTrendPoint(
    val index: Int,
    val assessmentKey: String,
    val shortLabel: String,
    val fullLabel: String,
    val classAveragePercent: Double,
    val passRatePercent: Double,
    val highestPercent: Double,
    val selectedStudentPercent: Double?,
    val appearedCount: Int,
    val absentCount: Int
)

data class GradeDistributionBucket(
    val grade: String,
    val labelHi: String,
    val labelEn: String,
    val count: Int,
    val sharePercent: Double
)

data class SubjectPerformanceBar(
    val subjectName: String,
    val shortLabel: String,
    val averagePercent: Double,
    val passRatePercent: Double,
    val entryCount: Int
)

data class StudentPerformanceSummaryRow(
    val studentId: String,
    val studentName: String,
    val rollNo: String,
    val className: String,
    val section: String,
    val assessmentsCount: Int,
    val averagePercent: Double,
    val latestPercent: Double,
    val trendDeltaPercent: Double,
    val overallGrade: String,
    val passedAll: Boolean
)

data class StudentPerformanceAnalyticsReport(
    val totalEvaluatedEntries: Int,
    val totalAbsentEntries: Int,
    val uniqueStudentsAssessed: Int,
    val overallAveragePercent: Double,
    val overallPassRatePercent: Double,
    val topGradeSharePercent: Double,
    val trendDeltaPercent: Double,
    val trendPoints: List<PerformanceTrendPoint>,
    val gradeBuckets: List<GradeDistributionBucket>,
    val subjectBars: List<SubjectPerformanceBar>,
    val topPerformers: List<StudentPerformanceSummaryRow>,
    val mostImproved: List<StudentPerformanceSummaryRow>,
    val needsSupport: List<StudentPerformanceSummaryRow>,
    val allStudentSummaries: List<StudentPerformanceSummaryRow>,
    val availableClasses: List<String>,
    val availableSections: List<String>,
    val availableSubjects: List<String>
) {
    val hasChartData: Boolean get() = totalEvaluatedEntries > 0
}

/**
 * Pure Kotlin analytics engine that unifies real assessment records from:
 * 1) Term-wise Examinations (all 5 wings),
 * 2) Dakshata Examination Marks Sheets (Classes 1–8), and
 * 3) Pratibha Parv Assessment Sheets (Classes 3–8)
 * to power Vico performance trend line charts and grade distribution bar charts.
 */
object StudentPerformanceAnalyticsEngine {

    val CHART_GRADE_BANDS: List<Triple<String, String, String>> = listOf(
        Triple("A+", "अति उत्कृष्ट (85%+)", "Outstanding"),
        Triple("A", "उत्कृष्ट (75–84%)", "Excellent"),
        Triple("B+", "अति उत्तम (66–74%)", "Very Good"),
        Triple("B", "उत्तम (56–65%)", "Good"),
        Triple("C+", "औसत से ऊपर (51–55%)", "Above Avg"),
        Triple("C", "औसत (46–50%)", "Average"),
        Triple("D", "उत्तीर्ण (33–45%)", "Pass"),
        Triple("E", "सुधार आवश्यक (<33%)", "Needs Help")
    )

    fun extractAllAssessmentPoints(
        students: List<Student>,
        termExamSchedules: List<TermExamSchedule>,
        termExamMarks: List<TermExamMarkRecord>,
        dakshataExams: List<DakshataExam>,
        dakshataMarksSheets: List<DakshataMarksSheet>,
        pratibhaParvExams: List<PratibhaParvExam>,
        pratibhaParvSheets: List<PratibhaParvSheet>
    ): List<UnifiedStudentAssessmentPoint> {
        val studentById = students.associateBy { it.id }
        val scheduleById = termExamSchedules.associateBy { it.id }
        val dakshataExamById = dakshataExams.associateBy { it.id }
        val pratibhaExamById = pratibhaParvExams.associateBy { it.id }

        val points = ArrayList<UnifiedStudentAssessmentPoint>(
            termExamMarks.size + dakshataMarksSheets.size * 20 + pratibhaParvSheets.size * 20
        )

        // 1. Term Examination Marks (All 5 Wings)
        for (mark in termExamMarks) {
            val student = studentById[mark.studentId]
            val schedule = scheduleById[mark.scheduleId]
            val term = mark.termEnum
            val dateWeight = parseIsoDateToOrder(schedule?.examDateIso)
            val termRank = termOrderRank(term)
            val className = mark.className.ifBlank { student?.className.orEmpty() }.trim()
            val section = mark.section.ifBlank { student?.section.orEmpty() }.trim().uppercase(Locale.ROOT)
            val subjectName = normalizeSubjectLabel(mark.subjectName.ifBlank { schedule?.subjectName.orEmpty() })
            val maxM = mark.maxMarks.takeIf { it > 0.0 } ?: schedule?.maxMarks ?: term.defaultMaxMarks
            val passM = mark.passingMarks.takeIf { it > 0.0 } ?: schedule?.passingMarks ?: (maxM * 0.33)
            val outcome = TermExaminationEngine.calculateGradeAndStatus(
                obtainedMarks = mark.obtainedMarks,
                maxMarks = maxM,
                passingMarks = passM,
                absent = mark.absent
            )
            val resolvedGrade = normalizeGradeToken(mark.grade.ifBlank { outcome.grade }, mark.absent)
            val resolvedPct = if (mark.absent) 0.0 else if (mark.percentage > 0.0) round1(mark.percentage) else outcome.percentage
            val resolvedPassed = if (mark.absent) false else (mark.passed || outcome.passed)

            points.add(
                UnifiedStudentAssessmentPoint(
                    source = PerformanceSourceFilter.TERM_EXAMS,
                    studentId = mark.studentId.ifBlank { "${className}_${section}_${mark.studentName}" },
                    studentName = mark.studentName.ifBlank { student?.name ?: "विद्यार्थी" },
                    rollNo = mark.rollNo.ifBlank { student?.rollNo.orEmpty() },
                    className = className,
                    section = section,
                    subjectName = subjectName,
                    assessmentKey = "TERM_${term.name}_${mark.academicSession}",
                    assessmentLabel = "${term.hindiLabel} (${term.englishLabel})",
                    shortAxisLabel = shortTermAxisLabel(term),
                    chronologyWeight = termRank * 100_000_000L + dateWeight,
                    obtainedMarks = if (mark.absent) 0.0 else mark.obtainedMarks,
                    maxMarks = maxM,
                    percentage = resolvedPct,
                    grade = resolvedGrade,
                    passed = resolvedPassed,
                    absent = mark.absent
                )
            )
        }

        // 2. Dakshata Marks Sheets (Classes 1–8)
        for (sheet in dakshataMarksSheets) {
            if (sheet.entries.isEmpty()) continue
            val exam = dakshataExamById[sheet.examId]
            val maxM = sheet.maxMarks.takeIf { it > 0.0 } ?: exam?.maxMarks ?: 20.0
            val passM = sheet.passingMarks.takeIf { it > 0.0 } ?: exam?.passingMarks ?: (maxM * 0.33)
            val dateWeight = parseDdMmYyyyToOrder(exam?.examDateDdMmYyyy)
            val examRank = dakshataExamRank(sheet.examTypeEnum, exam?.unitTestNumber ?: 0)
            val assessmentName = sheet.examName.ifBlank { exam?.examName.orEmpty() }
                .ifBlank { sheet.examTypeEnum.englishLabel }
            val shortLabel = shortDakshataLabel(sheet.examTypeEnum, exam?.unitTestNumber ?: 0, assessmentName)
            val assessmentKey = "DAKSHATA_${sheet.examTypeEnum.name}_${exam?.unitTestNumber ?: 0}_${assessmentName.lowercase(Locale.ROOT)}"
            val subjectName = normalizeSubjectLabel(sheet.subjectName)

            for ((stuId, rawMap) in sheet.entries) {
                val cell = StudentMarkCell.fromMap(rawMap)
                if (cell.status == MarkEntryStatus.PENDING || cell.status == MarkEntryStatus.EX) continue
                val isAbsent = cell.status == MarkEntryStatus.AB
                val marksVal = if (isAbsent) 0.0 else (cell.marks ?: continue)
                val student = studentById[stuId]
                val outcome = TermExaminationEngine.calculateGradeAndStatus(
                    obtainedMarks = marksVal,
                    maxMarks = maxM,
                    passingMarks = passM,
                    absent = isAbsent
                )
                points.add(
                    UnifiedStudentAssessmentPoint(
                        source = PerformanceSourceFilter.DAKSHATA,
                        studentId = stuId,
                        studentName = student?.name ?: "विद्यार्थी",
                        rollNo = student?.rollNo.orEmpty(),
                        className = sheet.className.ifBlank { student?.className.orEmpty() }.trim(),
                        section = sheet.section.ifBlank { student?.section.orEmpty() }.trim().uppercase(Locale.ROOT),
                        subjectName = subjectName,
                        assessmentKey = assessmentKey,
                        assessmentLabel = "दक्षता: $assessmentName",
                        shortAxisLabel = shortLabel,
                        chronologyWeight = examRank * 100_000_000L + dateWeight,
                        obtainedMarks = marksVal,
                        maxMarks = maxM,
                        percentage = outcome.percentage,
                        grade = outcome.grade,
                        passed = outcome.passed,
                        absent = isAbsent
                    )
                )
            }
        }

        // 3. Pratibha Parv Sheets (Classes 3–8)
        for (sheet in pratibhaParvSheets) {
            if (sheet.studentEntries.isEmpty()) continue
            val exam = pratibhaExamById[sheet.examId]
            val maxM = sheet.totalMaxMarks.takeIf { it > 0.0 }
                ?: exam?.computedMaxMarks?.takeIf { it > 0.0 }
                ?: 60.0
            val passM = maxM * 0.33
            val dateWeight = parseIsoDateToOrder(sheet.examDateIso.ifBlank { exam?.examDateIso })
            val subjectName = normalizeSubjectLabel(sheet.subjectName.ifBlank { exam?.subjectName.orEmpty() })
            val labelName = sheet.examName.ifBlank { "प्रतिभा पर्व (${sheet.examYear})" }

            for ((stuIdKey, entry) in sheet.studentEntries) {
                val resolvedStuId = entry.studentId.ifBlank { stuIdKey }
                val student = studentById[resolvedStuId]
                val numericMarks = entry.questionMarks.values.mapNotNull { token ->
                    val cleaned = token.trim()
                    if (cleaned.isBlank() || cleaned == "—" || cleaned == "-") null
                    else cleaned.toDoubleOrNull()
                }
                if (!entry.absent && numericMarks.isEmpty()) continue

                val totalObt = if (entry.absent) 0.0 else numericMarks.sum().coerceIn(0.0, maxM)
                val outcome = TermExaminationEngine.calculateGradeAndStatus(
                    obtainedMarks = totalObt,
                    maxMarks = maxM,
                    passingMarks = passM,
                    absent = entry.absent
                )
                points.add(
                    UnifiedStudentAssessmentPoint(
                        source = PerformanceSourceFilter.PRATIBHA_PARV,
                        studentId = resolvedStuId,
                        studentName = entry.studentName.ifBlank { student?.name ?: "विद्यार्थी" },
                        rollNo = entry.rollNo.ifBlank { student?.rollNo.orEmpty() },
                        className = sheet.className.ifBlank { student?.className.orEmpty() }.trim(),
                        section = sheet.section.ifBlank { student?.section.orEmpty() }.trim().uppercase(Locale.ROOT),
                        subjectName = subjectName,
                        assessmentKey = "PRATIBHA_${sheet.examYear}_${sheet.academicSession}",
                        assessmentLabel = labelName,
                        shortAxisLabel = "प्रतिभा ${sheet.examYear % 100}",
                        chronologyWeight = 35L * 100_000_000L + dateWeight,
                        obtainedMarks = totalObt,
                        maxMarks = maxM,
                        percentage = outcome.percentage,
                        grade = outcome.grade,
                        passed = outcome.passed,
                        absent = entry.absent
                    )
                )
            }
        }

        return points
    }

    fun buildReport(
        allPoints: List<UnifiedStudentAssessmentPoint>,
        sourceFilter: PerformanceSourceFilter = PerformanceSourceFilter.ALL,
        classFilter: String = "ALL",
        sectionFilter: String = "ALL",
        subjectFilter: String = "ALL",
        selectedStudentId: String? = null
    ): StudentPerformanceAnalyticsReport {
        val sourceFiltered = if (sourceFilter == PerformanceSourceFilter.ALL) {
            allPoints
        } else {
            allPoints.filter { it.source == sourceFilter }
        }

        val availableClasses = sourceFiltered
            .map { it.className.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedWith(compareBy({ classSortKey(it) }, { it }))

        val classFiltered = if (classFilter == "ALL") {
            sourceFiltered
        } else {
            sourceFiltered.filter { it.className.equals(classFilter, ignoreCase = true) }
        }

        val availableSections = classFiltered
            .map { it.section.trim().uppercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

        val sectionFiltered = if (sectionFilter == "ALL") {
            classFiltered
        } else {
            classFiltered.filter { it.section.equals(sectionFilter, ignoreCase = true) }
        }

        val availableSubjects = sectionFiltered
            .map { it.subjectName.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

        val filtered = if (subjectFilter == "ALL") {
            sectionFiltered
        } else {
            sectionFiltered.filter { it.subjectName.equals(subjectFilter, ignoreCase = true) }
        }

        val presentPoints = filtered.filter { !it.absent }
        val absentPoints = filtered.filter { it.absent }
        val uniqueStudentsCount = filtered.map { it.studentId }.distinct().size

        val overallAverage = if (presentPoints.isNotEmpty()) {
            round1(presentPoints.sumOf { it.percentage } / presentPoints.size)
        } else 0.0

        val overallPassRate = if (presentPoints.isNotEmpty()) {
            round1((presentPoints.count { it.passed } * 100.0) / presentPoints.size)
        } else 0.0

        val topGradeCount = presentPoints.count { it.grade == "A+" || it.grade == "A" }
        val topGradeShare = if (presentPoints.isNotEmpty()) {
            round1((topGradeCount * 100.0) / presentPoints.size)
        } else 0.0

        // Build chronological Performance Trend series
        val groupedByAssessment = filtered.groupBy { it.assessmentKey }
        val orderedAssessments = groupedByAssessment.entries.sortedWith(
            compareBy(
                { entry -> entry.value.minOfOrNull { it.chronologyWeight } ?: 0L },
                { entry -> entry.value.firstOrNull()?.assessmentLabel.orEmpty() }
            )
        )

        val trendPoints = orderedAssessments.mapIndexed { idx, (key, entries) ->
            val present = entries.filter { !it.absent }
            val avgPct = if (present.isNotEmpty()) {
                round1(present.sumOf { it.percentage } / present.size)
            } else 0.0
            val passPct = if (present.isNotEmpty()) {
                round1((present.count { it.passed } * 100.0) / present.size)
            } else 0.0
            val highPct = present.maxOfOrNull { it.percentage }?.let { round1(it) } ?: 0.0
            val selectedStudentEntries = if (!selectedStudentId.isNullOrBlank()) {
                present.filter { it.studentId == selectedStudentId }
            } else emptyList()
            val selectedStudentPct = if (selectedStudentEntries.isNotEmpty()) {
                round1(selectedStudentEntries.sumOf { it.percentage } / selectedStudentEntries.size)
            } else null

            val sample = entries.first()
            PerformanceTrendPoint(
                index = idx,
                assessmentKey = key,
                shortLabel = sample.shortAxisLabel,
                fullLabel = sample.assessmentLabel,
                classAveragePercent = avgPct,
                passRatePercent = passPct,
                highestPercent = highPct,
                selectedStudentPercent = selectedStudentPct,
                appearedCount = present.size,
                absentCount = entries.size - present.size
            )
        }

        // Compute Trend Delta (selected student if active & has >=2 points, else class average)
        val trendDelta = run {
            val studentValues = trendPoints.mapNotNull { it.selectedStudentPercent }
            if (!selectedStudentId.isNullOrBlank() && studentValues.size >= 2) {
                round1(studentValues.last() - studentValues.first())
            } else if (trendPoints.size >= 2) {
                round1(trendPoints.last().classAveragePercent - trendPoints.first().classAveragePercent)
            } else {
                0.0
            }
        }

        // Build Grade Distribution across A+ .. E (using present entries; when a student is selected,
        // reflect that student's distribution if they have data, otherwise class/filtered distribution)
        val distributionScope = if (!selectedStudentId.isNullOrBlank()) {
            presentPoints.filter { it.studentId == selectedStudentId }.ifEmpty { presentPoints }
        } else {
            presentPoints
        }
        val distTotal = distributionScope.size.coerceAtLeast(1)
        val gradeCounts = distributionScope.groupingBy { normalizeGradeToken(it.grade, false) }.eachCount()
        val gradeBuckets = CHART_GRADE_BANDS.map { (grade, hi, en) ->
            val cnt = gradeCounts[grade] ?: 0
            GradeDistributionBucket(
                grade = grade,
                labelHi = hi,
                labelEn = en,
                count = cnt,
                sharePercent = if (distributionScope.isEmpty()) 0.0 else round1((cnt * 100.0) / distTotal)
            )
        }

        // Subject-Wise Average Bars
        val subjectScope = if (!selectedStudentId.isNullOrBlank()) {
            presentPoints.filter { it.studentId == selectedStudentId }.ifEmpty { presentPoints }
        } else {
            presentPoints
        }
        val subjectBars = subjectScope
            .filter { it.subjectName.isNotBlank() }
            .groupBy { it.subjectName }
            .map { (sub, list) ->
                val avg = round1(list.sumOf { it.percentage } / list.size)
                val pass = round1((list.count { it.passed } * 100.0) / list.size)
                SubjectPerformanceBar(
                    subjectName = sub,
                    shortLabel = abbreviateSubject(sub),
                    averagePercent = avg,
                    passRatePercent = pass,
                    entryCount = list.size
                )
            }
            .sortedByDescending { it.averagePercent }

        // Per-Student Summaries for Top Performers, Most Improved & Needs Support
        val studentSummaries = presentPoints
            .groupBy { it.studentId }
            .map { (stuId, list) ->
                val sample = list.first()
                val avgPct = round1(list.sumOf { it.percentage } / list.size)
                val byAssessment = list.groupBy { it.assessmentKey }
                    .entries
                    .sortedBy { it.value.minOfOrNull { p -> p.chronologyWeight } ?: 0L }
                    .map { (_, pts) -> round1(pts.sumOf { it.percentage } / pts.size) }
                val latestPct = byAssessment.lastOrNull() ?: avgPct
                val delta = if (byAssessment.size >= 2) round1(byAssessment.last() - byAssessment.first()) else 0.0
                val overallOutcome = TermExaminationEngine.calculateGradeAndStatus(
                    obtainedMarks = avgPct,
                    maxMarks = 100.0,
                    passingMarks = 33.0,
                    absent = false
                )
                StudentPerformanceSummaryRow(
                    studentId = stuId,
                    studentName = sample.studentName,
                    rollNo = sample.rollNo,
                    className = sample.className,
                    section = sample.section,
                    assessmentsCount = byAssessment.size,
                    averagePercent = avgPct,
                    latestPercent = latestPct,
                    trendDeltaPercent = delta,
                    overallGrade = overallOutcome.grade,
                    passedAll = list.all { it.passed }
                )
            }
            .sortedWith(compareByDescending<StudentPerformanceSummaryRow> { it.averagePercent }.thenBy { it.studentName })

        val topPerformers = studentSummaries.take(5)
        val mostImproved = studentSummaries
            .filter { it.assessmentsCount >= 2 && it.trendDeltaPercent > 0.0 }
            .sortedByDescending { it.trendDeltaPercent }
            .take(5)
        val needsSupport = studentSummaries
            .filter { it.averagePercent < 50.0 || !it.passedAll || it.trendDeltaPercent <= -8.0 }
            .sortedBy { it.averagePercent }
            .take(6)

        return StudentPerformanceAnalyticsReport(
            totalEvaluatedEntries = presentPoints.size,
            totalAbsentEntries = absentPoints.size,
            uniqueStudentsAssessed = uniqueStudentsCount,
            overallAveragePercent = overallAverage,
            overallPassRatePercent = overallPassRate,
            topGradeSharePercent = topGradeShare,
            trendDeltaPercent = trendDelta,
            trendPoints = trendPoints,
            gradeBuckets = gradeBuckets,
            subjectBars = subjectBars,
            topPerformers = topPerformers,
            mostImproved = mostImproved,
            needsSupport = needsSupport,
            allStudentSummaries = studentSummaries,
            availableClasses = availableClasses,
            availableSections = availableSections,
            availableSubjects = availableSubjects
        )
    }

    private fun termOrderRank(term: ExamTermType): Long = when (term) {
        ExamTermType.UNIT_TEST -> 10L
        ExamTermType.QUARTERLY -> 20L
        ExamTermType.HALF_YEARLY -> 30L
        ExamTermType.PRE_BOARD -> 40L
        ExamTermType.LOCAL_ANNUAL -> 48L
        ExamTermType.ANNUAL -> 50L
        ExamTermType.SUPPLEMENTARY -> 60L
    }

    private fun shortTermAxisLabel(term: ExamTermType): String = when (term) {
        ExamTermType.UNIT_TEST -> "UT"
        ExamTermType.QUARTERLY -> "त्रैमा."
        ExamTermType.HALF_YEARLY -> "अर्ध."
        ExamTermType.PRE_BOARD -> "प्री-बोर्ड"
        ExamTermType.LOCAL_ANNUAL -> "स्था.वार्षि."
        ExamTermType.ANNUAL -> "वार्षिक"
        ExamTermType.SUPPLEMENTARY -> "पूरक"
    }

    private fun dakshataExamRank(type: DakshataExamType, unitTestNo: Int): Long = when (type) {
        DakshataExamType.UNIT_TEST -> 10L + unitTestNo.coerceIn(0, 9)
        DakshataExamType.QUARTERLY -> 22L
        DakshataExamType.HALF_YEARLY -> 32L
        DakshataExamType.ANNUAL -> 52L
        DakshataExamType.CUSTOM -> 45L
    }

    private fun shortDakshataLabel(type: DakshataExamType, unitTestNo: Int, fallback: String): String = when (type) {
        DakshataExamType.UNIT_TEST -> if (unitTestNo > 0) "UT-$unitTestNo" else "UT"
        DakshataExamType.QUARTERLY -> "दक्ष-त्रै"
        DakshataExamType.HALF_YEARLY -> "दक्ष-अर्ध"
        DakshataExamType.ANNUAL -> "दक्ष-वार"
        DakshataExamType.CUSTOM -> fallback.trim().take(7).ifBlank { "परीक्षा" }
    }

    private fun normalizeGradeToken(raw: String, absent: Boolean): String {
        if (absent) return "AB"
        return when (raw.trim().uppercase(Locale.ROOT)) {
            "A+", "A1" -> "A+"
            "A", "A2" -> "A"
            "B+", "B1" -> "B+"
            "B", "B2" -> "B"
            "C+", "C1" -> "C+"
            "C", "C2" -> "C"
            "D" -> "D"
            "AB", "ABSENT" -> "AB"
            else -> "E"
        }
    }

    private fun normalizeSubjectLabel(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return "सामान्य"
        return trimmed
    }

    private fun abbreviateSubject(subject: String): String {
        val clean = subject.substringBefore("(").trim().ifBlank { subject.trim() }
        return if (clean.length <= 7) clean else clean.take(6) + "…"
    }

    private fun classSortKey(className: String): Int {
        val clean = className.trim().uppercase(Locale.ROOT)
        return when {
            clean == "NURSERY" || clean == "NUR" -> -3
            clean == "LKG" || clean == "KG1" || clean == "KG-1" -> -2
            clean == "UKG" || clean == "KG2" || clean == "KG-2" -> -1
            else -> clean.filter { it.isDigit() }.toIntOrNull() ?: 99
        }
    }

    private fun parseIsoDateToOrder(iso: String?): Long {
        if (iso.isNullOrBlank()) return 0L
        val digits = iso.trim().replace("-", "")
        return digits.take(8).toLongOrNull() ?: 0L
    }

    private fun parseDdMmYyyyToOrder(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val parts = raw.trim().split("-", "/")
        if (parts.size != 3) return 0L
        val dd = parts[0].toIntOrNull() ?: return 0L
        val mm = parts[1].toIntOrNull() ?: return 0L
        val yyyy = parts[2].toIntOrNull() ?: return 0L
        return yyyy * 10000L + mm * 100L + dd
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
}
