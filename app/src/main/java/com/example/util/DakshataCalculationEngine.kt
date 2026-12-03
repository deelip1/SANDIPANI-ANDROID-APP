package com.example.util

import com.example.data.model.ClassAssessmentPolicy
import com.example.data.model.CompetencyLevel
import com.example.data.model.DakshataCompetency
import com.example.data.model.DakshataCompetencyRecord
import com.example.data.model.DakshataExam
import com.example.data.model.DakshataExamConfig
import com.example.data.model.DakshataExamType
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.GradeBandConfig
import com.example.data.model.MarkEntryStatus
import com.example.data.model.Student
import com.example.data.model.StudentMarkCell
import java.util.Locale
import kotlin.math.roundToInt

data class MarkValidationResult(
    val isValid: Boolean,
    val cell: StudentMarkCell = StudentMarkCell(),
    val errorMessage: String? = null
)

data class MarksSheetCompletionStats(
    val totalStudents: Int,
    val enteredCount: Int,
    val absentCount: Int,
    val exemptCount: Int,
    val pendingCount: Int,
    val averageMarks: Double,
    val averagePercent: Double,
    val highestMarks: Double?,
    val lowestMarks: Double?
)

data class SubjectExamResultRow(
    val subjectName: String,
    val maxMarks: Double,
    val obtainedMarks: Double?,
    val status: MarkEntryStatus,
    val percentage: Double?,
    val grade: String,
    val remark: String,
    val isPassing: Boolean
)

data class StudentExamResultSummary(
    val student: Student,
    val subjectRows: List<SubjectExamResultRow>,
    val totalObtained: Double,
    val totalMax: Double,
    val overallPercent: Double,
    val overallGrade: String,
    val overallRemark: String,
    val resultStatus: String,
    val classRank: Int?,
    val absentSubjectsCount: Int,
    val pendingSubjectsCount: Int,
    val exemptSubjectsCount: Int,
    val competencySummaryText: String
)

data class ClassResultCompilation(
    val className: String,
    val section: String,
    val examName: String,
    val subjects: List<String>,
    val studentResults: List<StudentExamResultSummary>,
    val totalEnrolled: Int,
    val appearedCount: Int,
    val absentCount: Int,
    val incompleteCount: Int,
    val passedCount: Int,
    val needsImprovementCount: Int,
    val classAveragePercent: Double,
    val highestPercent: Double,
    val lowestPercent: Double,
    val subjectAverages: Map<String, Double>,
    val gradeDistribution: Map<String, Int>,
    val competencyAchievementPercent: Double
)

data class CompetencyDashboardStats(
    val totalCompetenciesConfigured: Int,
    val totalAssessedRecords: Int,
    val uniqueAssessedSlots: Int,
    val level1BeginningCount: Int,
    val level2DevelopingCount: Int,
    val level3ProficientCount: Int,
    val level4AdvancedCount: Int,
    val notYetAssessedCount: Int,
    val achievedPercent: Double,
    val subjectProgressPercent: Map<String, Double>,
    val classProgressPercent: Map<String, Double>,
    val lowAchievementCompetencies: List<Pair<String, Double>>
)

data class UnitTestTrendSummary(
    val testPoints: List<Pair<String, Double>>,
    val averagePercent: Double,
    val bestTestLabel: String?,
    val bestPercent: Double,
    val lowestTestLabel: String?,
    val lowestPercent: Double,
    val improvementDeltaPercent: Double,
    val topicWeakAreas: List<Pair<String, Double>>
)

data class AutoRemedialCandidate(
    val student: Student,
    val subjectName: String,
    val triggerReason: String,
    val currentPercent: Double?,
    val lowestCompetencyLevel: Int?,
    val recommendedActivity: String
)

data class BulkPasteParseOutcome(
    val parsedCellsByStudentId: Map<String, StudentMarkCell>,
    val matchedCount: Int,
    val warnings: List<String>
)

data class SchoolConsolidatedSummary(
    val totalStudents: Int,
    val totalAppeared: Int,
    val overallSchoolAveragePercent: Double,
    val passOrAchievedPercent: Double,
    val classAverages: List<Pair<String, Double>>,
    val subjectPerformance: List<Triple<String, Double, Pair<Double, Double>>>, // subject, avg%, (min%, max%)
    val gradeDistribution: Map<String, Int>,
    val studentsNeedingSupportCount: Int,
    val highestPerformingClass: Pair<String, Double>?
)

/**
 * Pure Kotlin deterministic calculation, validation, analytics, compilation, and bulk-paste engine
 * for the Dakshata Tracker & Examination Management System (Classes 1–8).
 */
object DakshataCalculationEngine {

    fun buildDeterministicSheetId(
        ownerId: String,
        academicSession: String,
        examId: String,
        className: String,
        section: String,
        subjectName: String
    ): String {
        fun slug(raw: String, maxLen: Int): String =
            raw.trim().lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(maxLen)
                .ifBlank { "x" }

        return "ms_${slug(ownerId, 16)}_${slug(academicSession, 10)}_${slug(examId, 24)}_${slug(className, 6)}_${slug(section, 6)}_${slug(subjectName, 20)}"
    }

    /**
     * Validates raw teacher input (number, "AB", "EX", or blank -> PENDING) against maxMarks & config.
     */
    fun parseAndValidateMarkInput(
        rawInput: String,
        maxMarks: Double,
        allowNegativeMarks: Boolean = false,
        remark: String = ""
    ): MarkValidationResult {
        val cleaned = rawInput.trim()
        if (cleaned.isEmpty() || cleaned == "--" || cleaned == "-") {
            return MarkValidationResult(
                isValid = true,
                cell = StudentMarkCell(status = MarkEntryStatus.PENDING, marks = null, remark = remark)
            )
        }
        val upper = cleaned.uppercase(Locale.ROOT)
        if (upper == "AB" || upper == "ABSENT" || upper == "A") {
            return MarkValidationResult(
                isValid = true,
                cell = StudentMarkCell(status = MarkEntryStatus.AB, marks = null, remark = remark)
            )
        }
        if (upper == "EX" || upper == "EXEMPT" || upper == "E") {
            return MarkValidationResult(
                isValid = true,
                cell = StudentMarkCell(status = MarkEntryStatus.EX, marks = null, remark = remark)
            )
        }
        val numeric = cleaned.toDoubleOrNull()
            ?: return MarkValidationResult(
                isValid = false,
                errorMessage = "मान्य अंक, 'AB' या 'EX' दर्ज करें। (Enter numeric marks, AB, or EX.)"
            )
        if (!allowNegativeMarks && numeric < 0.0) {
            return MarkValidationResult(
                isValid = false,
                errorMessage = "ऋणात्मक अंक मान्य नहीं हैं। (Negative marks not allowed.)"
            )
        }
        if (numeric > maxMarks) {
            return MarkValidationResult(
                isValid = false,
                errorMessage = "अंक अधिकतम अंक (${formatNumber(maxMarks)}) से अधिक नहीं हो सकते।"
            )
        }
        return MarkValidationResult(
            isValid = true,
            cell = StudentMarkCell(status = MarkEntryStatus.PRESENT, marks = numeric, remark = remark)
        )
    }

    fun calculatePercentage(obtained: Double, maxMarks: Double): Double {
        if (maxMarks <= 0.0) return 0.0
        val pct = (obtained / maxMarks) * 100.0
        return ((pct * 100.0).roundToInt() / 100.0).coerceIn(0.0, 100.0)
    }

    fun resolveGradeBand(percent: Double, gradeBands: List<GradeBandConfig>): GradeBandConfig {
        val sorted = gradeBands.sortedByDescending { it.minPercent }
        return sorted.firstOrNull { percent >= it.minPercent }
            ?: sorted.lastOrNull()
            ?: GradeBandConfig(0.0, 39.99, "E", "Remedial Support", false)
    }

    fun computeSheetCompletionStats(
        students: List<Student>,
        entries: Map<String, StudentMarkCell>,
        maxMarks: Double
    ): MarksSheetCompletionStats {
        var entered = 0
        var absent = 0
        var exempt = 0
        var pending = 0
        val numericScores = mutableListOf<Double>()

        for (stu in students) {
            val cell = entries[stu.id] ?: StudentMarkCell()
            when (cell.status) {
                MarkEntryStatus.PRESENT -> {
                    val m = cell.marks
                    if (m != null) {
                        entered++
                        numericScores.add(m)
                    } else {
                        pending++
                    }
                }
                MarkEntryStatus.AB -> absent++
                MarkEntryStatus.EX -> exempt++
                MarkEntryStatus.PENDING -> pending++
            }
        }
        val avgMarks = if (numericScores.isEmpty()) 0.0 else numericScores.average()
        val avgPct = if (maxMarks > 0.0 && numericScores.isNotEmpty()) calculatePercentage(avgMarks, maxMarks) else 0.0
        return MarksSheetCompletionStats(
            totalStudents = students.size,
            enteredCount = entered,
            absentCount = absent,
            exemptCount = exempt,
            pendingCount = pending,
            averageMarks = ((avgMarks * 100.0).roundToInt() / 100.0),
            averagePercent = avgPct,
            highestMarks = numericScores.maxOrNull(),
            lowestMarks = numericScores.minOrNull()
        )
    }

    /**
     * Parses Mobile Quick Entry ("Student 1 – 18", "12 - AB") or Excel Bulk Paste ("Roll\tMarks\tRemark")
     * against an ordered list of existing class students WITHOUT creating duplicate student records.
     */
    fun parseBulkOrQuickMarksText(
        rawText: String,
        orderedStudents: List<Student>,
        maxMarks: Double,
        allowNegativeMarks: Boolean = false
    ): BulkPasteParseOutcome {
        val byRoll = orderedStudents
            .filter { it.rollNo.isNotBlank() }
            .associateBy { it.rollNo.trim().lowercase(Locale.ROOT) }
        val byScholar = orderedStudents
            .filter { it.scholarNo.isNotBlank() }
            .associateBy { it.scholarNo.trim().lowercase(Locale.ROOT) }
        val byName = orderedStudents.associateBy { it.name.trim().lowercase(Locale.ROOT) }

        val parsed = linkedMapOf<String, StudentMarkCell>()
        val warnings = mutableListOf<String>()
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }

        lines.forEachIndexed { lineIdx, line ->
            // Skip header rows from Excel paste
            val lower = line.lowercase(Locale.ROOT)
            if (lineIdx == 0 && (lower.contains("roll") && lower.contains("mark"))) {
                return@forEachIndexed
            }

            // Split by tab, comma, pipe, or dash separators ("Student 1 – 18" / "101, 42, Good")
            val tabOrComma = when {
                line.contains('\t') -> line.split('\t').map { it.trim() }
                line.contains(',') -> line.split(',').map { it.trim() }
                line.contains('–') -> line.split('–').map { it.trim() }
                line.contains('—') -> line.split('—').map { it.trim() }
                line.contains(" - ") -> line.split(" - ").map { it.trim() }
                line.contains(':') -> line.split(':').map { it.trim() }
                else -> listOf(line)
            }

            var targetStudent: Student? = null
            var markToken = ""
            var remarkToken = ""

            if (tabOrComma.size == 1) {
                // Single-column paste mapped sequentially to orderedStudents
                targetStudent = orderedStudents.getOrNull(lineIdx)
                markToken = tabOrComma[0]
            } else {
                val idPart = tabOrComma[0]
                markToken = if (tabOrComma.size >= 3 && tabOrComma[1].toDoubleOrNull() == null &&
                    !tabOrComma[1].equals("AB", true) && !tabOrComma[1].equals("EX", true)
                ) {
                    // Format: Roll \t Name \t Marks [\t Remark]
                    remarkToken = tabOrComma.getOrNull(3).orEmpty()
                    tabOrComma[2]
                } else {
                    remarkToken = tabOrComma.getOrNull(2).orEmpty()
                    tabOrComma[1]
                }

                val cleanKey = idPart.lowercase(Locale.ROOT)
                targetStudent = byRoll[cleanKey]
                    ?: byScholar[cleanKey]
                    ?: byName[cleanKey]
                    ?: Regex("student\\s*(\\d+)", RegexOption.IGNORE_CASE).find(idPart)?.groupValues?.getOrNull(1)
                        ?.toIntOrNull()?.let { idx -> orderedStudents.getOrNull(idx - 1) }
                    ?: idPart.toIntOrNull()?.let { num ->
                        byRoll[num.toString()] ?: orderedStudents.getOrNull(num - 1)
                    }
            }

            if (targetStudent == null) {
                warnings.add("Line ${lineIdx + 1}: विद्यार्थी नहीं मिला ('$line')")
                return@forEachIndexed
            }

            val validation = parseAndValidateMarkInput(
                rawInput = markToken,
                maxMarks = maxMarks,
                allowNegativeMarks = allowNegativeMarks,
                remark = remarkToken
            )
            if (!validation.isValid) {
                warnings.add("Line ${lineIdx + 1} (${targetStudent.name}): ${validation.errorMessage}")
            } else {
                parsed[targetStudent.id] = validation.cell
            }
        }

        return BulkPasteParseOutcome(
            parsedCellsByStudentId = parsed,
            matchedCount = parsed.size,
            warnings = warnings.take(15)
        )
    }

    /**
     * Compiles complete class-section results for a selected examination (or all matching sheets)
     * with dynamic class subjects, automatic totals, percentages, configurable grades,
     * optional pass/fail, optional class rank, and competency summaries.
     */
    fun compileClassResults(
        className: String,
        section: String,
        examName: String,
        students: List<Student>,
        sheets: List<DakshataMarksSheet>,
        competencyRecords: List<DakshataCompetencyRecord>,
        config: DakshataExamConfig
    ): ClassResultCompilation {
        val scopedStudents = students
            .filter {
                it.className.equals(className, ignoreCase = true) &&
                    (section.equals("ALL", ignoreCase = true) || it.section.equals(section, ignoreCase = true))
            }
            .sortedWith(compareBy({ it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE }, { it.name.lowercase(Locale.ROOT) }))

        val configuredSubjects = config.subjectsForClass(className, activeOnly = true).map { it.name }
        val sheetSubjects = sheets.map { it.subjectName }.distinct()
        val dynamicSubjects = if (sheetSubjects.isNotEmpty()) {
            val orderedConfigured = configuredSubjects.filter { cfg ->
                sheetSubjects.any { it.equals(cfg, ignoreCase = true) }
            }
            val extraSheetSubjects = sheetSubjects.filter { sh ->
                orderedConfigured.none { it.equals(sh, ignoreCase = true) }
            }
            (orderedConfigured + extraSheetSubjects).distinct()
        } else {
            configuredSubjects
        }

        val sheetBySubject = sheets.associateBy { it.subjectName.trim().lowercase(Locale.ROOT) }
        val compByStudent = competencyRecords.groupBy { it.studentId }
        val policy = config.policyForClass(className)
        val gradeBands = config.resolvedGradeBands

        val rawSummaries = scopedStudents.map { student ->
            var totalObt = 0.0
            var totalMax = 0.0
            var absentCount = 0
            var pendingCount = 0
            var exemptCount = 0
            var allSubjectsPassed = true

            val rows = dynamicSubjects.map { subName ->
                val sheet = sheetBySubject[subName.trim().lowercase(Locale.ROOT)]
                val maxM = sheet?.maxMarks ?: config.resolvedSubjects
                    .firstOrNull { it.name.equals(subName, ignoreCase = true) }?.defaultMaxMarks ?: 100.0
                val passM = sheet?.passingMarks ?: config.resolvedSubjects
                    .firstOrNull { it.name.equals(subName, ignoreCase = true) }?.defaultPassingMarks ?: 33.0
                val cell = sheet?.parsedEntries?.get(student.id) ?: StudentMarkCell()

                when (cell.status) {
                    MarkEntryStatus.PRESENT -> {
                        val m = cell.marks ?: 0.0
                        totalObt += m
                        totalMax += maxM
                        val pct = calculatePercentage(m, maxM)
                        val band = resolveGradeBand(pct, gradeBands)
                        val passed = if (config.enforcePassFail) m >= passM && band.isPassing else band.isPassing
                        if (!passed) allSubjectsPassed = false
                        SubjectExamResultRow(
                            subjectName = subName,
                            maxMarks = maxM,
                            obtainedMarks = m,
                            status = MarkEntryStatus.PRESENT,
                            percentage = pct,
                            grade = band.grade,
                            remark = cell.remark.ifBlank { band.remark },
                            isPassing = passed
                        )
                    }
                    MarkEntryStatus.AB -> {
                        absentCount++
                        totalMax += maxM
                        if (config.enforcePassFail) allSubjectsPassed = false
                        SubjectExamResultRow(
                            subjectName = subName,
                            maxMarks = maxM,
                            obtainedMarks = null,
                            status = MarkEntryStatus.AB,
                            percentage = null,
                            grade = "AB",
                            remark = cell.remark.ifBlank { "Absent / अनुपस्थित" },
                            isPassing = !config.enforcePassFail
                        )
                    }
                    MarkEntryStatus.EX -> {
                        exemptCount++
                        // Exempt subjects are NEVER included in denominator totalMax
                        SubjectExamResultRow(
                            subjectName = subName,
                            maxMarks = maxM,
                            obtainedMarks = null,
                            status = MarkEntryStatus.EX,
                            percentage = null,
                            grade = "EX",
                            remark = cell.remark.ifBlank { "Exempt / छूट" },
                            isPassing = true
                        )
                    }
                    MarkEntryStatus.PENDING -> {
                        pendingCount++
                        SubjectExamResultRow(
                            subjectName = subName,
                            maxMarks = maxM,
                            obtainedMarks = null,
                            status = MarkEntryStatus.PENDING,
                            percentage = null,
                            grade = "--",
                            remark = "Pending / अपूर्ण",
                            isPassing = true
                        )
                    }
                }
            }

            val overallPct = if (totalMax > 0.0) calculatePercentage(totalObt, totalMax) else 0.0
            val overallBand = resolveGradeBand(overallPct, gradeBands)

            val stuComp = compByStudent[student.id].orEmpty()
            val compAchieved = stuComp.count { it.level >= 3 }
            val compSummary = if (stuComp.isEmpty()) {
                "Not yet assessed"
            } else {
                val pct = calculatePercentage(compAchieved.toDouble(), stuComp.size.toDouble())
                "$compAchieved/${stuComp.size} Proficient+ (${formatNumber(pct)}%)"
            }

            val resultStatus = when {
                rows.all { it.status == MarkEntryStatus.PENDING } -> "Incomplete"
                rows.all { it.status == MarkEntryStatus.AB } -> "Absent"
                policy == ClassAssessmentPolicy.COMPETENCY_FIRST && !config.enforcePassFail -> {
                    if (overallPct >= config.remedialThresholdPercent || compAchieved > 0) "Progressing / प्रगतिशील"
                    else "Needs Support"
                }
                config.enforcePassFail -> {
                    if (allSubjectsPassed && overallBand.isPassing && pendingCount == 0) "PASS / उत्तीर्ण"
                    else if (pendingCount > 0) "Incomplete"
                    else "Needs Improvement / सुधार आवश्यक"
                }
                else -> {
                    if (overallPct >= config.remedialThresholdPercent) "Achieved / संतोषजनक"
                    else "Needs Support / उपचारात्मक सहायता"
                }
            }

            StudentExamResultSummary(
                student = student,
                subjectRows = rows,
                totalObtained = ((totalObt * 100.0).roundToInt() / 100.0),
                totalMax = ((totalMax * 100.0).roundToInt() / 100.0),
                overallPercent = overallPct,
                overallGrade = if (totalMax > 0.0) overallBand.grade else "--",
                overallRemark = if (totalMax > 0.0) overallBand.remark else "Pending",
                resultStatus = resultStatus,
                classRank = null,
                absentSubjectsCount = absentCount,
                pendingSubjectsCount = pendingCount,
                exemptSubjectsCount = exemptCount,
                competencySummaryText = compSummary
            )
        }

        // Assign standard competition class rank when enabled
        val rankedSummaries = if (config.enableClassRank) {
            val rankedOrder = rawSummaries
                .filter { it.totalMax > 0.0 && it.resultStatus != "Absent" && it.resultStatus != "Incomplete" }
                .sortedByDescending { it.overallPercent }
            val rankByStudentId = mutableMapOf<String, Int>()
            var lastPct = -1.0
            var currentRank = 0
            rankedOrder.forEachIndexed { idx, summary ->
                if (summary.overallPercent != lastPct) {
                    currentRank = idx + 1
                    lastPct = summary.overallPercent
                }
                rankByStudentId[summary.student.id] = currentRank
            }
            rawSummaries.map { it.copy(classRank = rankByStudentId[it.student.id]) }
        } else {
            rawSummaries
        }

        val appeared = rankedSummaries.filter { it.totalMax > 0.0 && it.resultStatus != "Absent" && it.resultStatus != "Incomplete" }
        val absentAll = rankedSummaries.count { it.resultStatus == "Absent" }
        val incomplete = rankedSummaries.count { it.resultStatus == "Incomplete" || it.pendingSubjectsCount > 0 }
        val passed = appeared.count {
            it.resultStatus.startsWith("PASS") || it.resultStatus.startsWith("Achieved") || it.resultStatus.startsWith("Progressing")
        }
        val needsImp = (appeared.size - passed).coerceAtLeast(0)
        val classAvg = if (appeared.isEmpty()) 0.0 else ((appeared.map { it.overallPercent }.average() * 100.0).roundToInt() / 100.0)
        val highest = appeared.maxOfOrNull { it.overallPercent } ?: 0.0
        val lowest = appeared.minOfOrNull { it.overallPercent } ?: 0.0

        val subjectAverages = linkedMapOf<String, Double>()
        for (sub in dynamicSubjects) {
            val scores = rankedSummaries.mapNotNull { s ->
                s.subjectRows.firstOrNull { it.subjectName == sub }?.percentage
            }
            subjectAverages[sub] = if (scores.isEmpty()) 0.0 else ((scores.average() * 100.0).roundToInt() / 100.0)
        }

        val gradeDist = linkedMapOf<String, Int>()
        gradeBands.forEach { gradeDist[it.grade] = 0 }
        appeared.forEach { s ->
            gradeDist[s.overallGrade] = (gradeDist[s.overallGrade] ?: 0) + 1
        }

        val scopedStudentIds = scopedStudents.map { it.id }.toSet()
        val classCompRecords = competencyRecords.filter { it.studentId in scopedStudentIds }
        val compAchPct = if (classCompRecords.isEmpty()) 0.0
        else calculatePercentage(classCompRecords.count { it.level >= 3 }.toDouble(), classCompRecords.size.toDouble())

        return ClassResultCompilation(
            className = className,
            section = section,
            examName = examName,
            subjects = dynamicSubjects,
            studentResults = rankedSummaries,
            totalEnrolled = scopedStudents.size,
            appearedCount = appeared.size,
            absentCount = absentAll,
            incompleteCount = incomplete,
            passedCount = passed,
            needsImprovementCount = needsImp,
            classAveragePercent = classAvg,
            highestPercent = highest,
            lowestPercent = lowest,
            subjectAverages = subjectAverages,
            gradeDistribution = gradeDist,
            competencyAchievementPercent = compAchPct
        )
    }

    /**
     * Computes Dakshata Competency Achievement Dashboard metrics across latest assessments per
     * (studentId, competencyId) so re-assessments reflect improvement without double-counting.
     */
    fun computeCompetencyDashboard(
        records: List<DakshataCompetencyRecord>,
        competencies: List<DakshataCompetency>,
        students: List<Student>
    ): CompetencyDashboardStats {
        // Use latest record per (studentId, competencyId) to prevent double-counting
        val latestBySlot = records
            .sortedByDescending { it.assessedAtMillis }
            .distinctBy { "${it.studentId}|${it.competencyId}" }

        val l1 = latestBySlot.count { it.level == 1 }
        val l2 = latestBySlot.count { it.level == 2 }
        val l3 = latestBySlot.count { it.level == 3 }
        val l4 = latestBySlot.count { it.level == 4 }
        val achieved = l3 + l4
        val achievedPct = if (latestBySlot.isEmpty()) 0.0
        else calculatePercentage(achieved.toDouble(), latestBySlot.size.toDouble())

        val totalExpectedSlots = (students.size * competencies.count { it.active }.coerceAtLeast(1))
        val notAssessed = (totalExpectedSlots - latestBySlot.size).coerceAtLeast(0)

        val subjectProgress = latestBySlot
            .groupBy { it.subjectName }
            .mapValues { (_, list) ->
                calculatePercentage(list.count { it.level >= 3 }.toDouble(), list.size.toDouble())
            }

        val classProgress = latestBySlot
            .groupBy { it.className }
            .mapValues { (_, list) ->
                calculatePercentage(list.count { it.level >= 3 }.toDouble(), list.size.toDouble())
            }

        val lowCompetencies = latestBySlot
            .groupBy { it.competencyTitle.ifBlank { it.competencyId } }
            .map { (title, list) ->
                title to calculatePercentage(list.count { it.level >= 3 }.toDouble(), list.size.toDouble())
            }
            .sortedBy { it.second }
            .take(6)

        return CompetencyDashboardStats(
            totalCompetenciesConfigured = competencies.count { it.active },
            totalAssessedRecords = records.size,
            uniqueAssessedSlots = latestBySlot.size,
            level1BeginningCount = l1,
            level2DevelopingCount = l2,
            level3ProficientCount = l3,
            level4AdvancedCount = l4,
            notYetAssessedCount = notAssessed,
            achievedPercent = achievedPct,
            subjectProgressPercent = subjectProgress,
            classProgressPercent = classProgress,
            lowAchievementCompetencies = lowCompetencies
        )
    }

    /**
     * Generates Unit Test & Periodic Assessment trend analytics and topic-wise weak areas.
     */
    fun computeUnitTestTrends(
        unitTestExams: List<DakshataExam>,
        marksSheets: List<DakshataMarksSheet>,
        studentIdFilter: String? = null
    ): UnitTestTrendSummary {
        val utExams = unitTestExams
            .filter { it.examTypeEnum == DakshataExamType.UNIT_TEST }
            .sortedWith(compareBy({ it.unitTestNumber }, { it.examName }))
        val sheetsByExamId = marksSheets.groupBy { it.examId }

        val points = mutableListOf<Pair<String, Double>>()
        val topicScores = mutableMapOf<String, MutableList<Double>>()

        for (exam in utExams) {
            val sheets = sheetsByExamId[exam.id].orEmpty()
            val percentages = sheets.flatMap { sheet ->
                sheet.parsedEntries.entries.mapNotNull { (stuId, cell) ->
                    if (studentIdFilter != null && stuId != studentIdFilter) return@mapNotNull null
                    if (cell.status == MarkEntryStatus.PRESENT && cell.marks != null && sheet.maxMarks > 0.0) {
                        calculatePercentage(cell.marks, sheet.maxMarks)
                    } else null
                }
            }
            if (percentages.isNotEmpty()) {
                val avg = ((percentages.average() * 100.0).roundToInt() / 100.0)
                points.add(exam.examName to avg)
                val topic = exam.topicOrChapter.trim().ifBlank { "${exam.subjectName} (${exam.examName})" }
                topicScores.getOrPut(topic) { mutableListOf() }.add(avg)
            }
        }

        val overallAvg = if (points.isEmpty()) 0.0 else ((points.map { it.second }.average() * 100.0).roundToInt() / 100.0)
        val best = points.maxByOrNull { it.second }
        val lowest = points.minByOrNull { it.second }
        val delta = if (points.size >= 2) ((points.last().second - points.first().second) * 100.0).roundToInt() / 100.0 else 0.0
        val weakTopics = topicScores
            .map { (topic, list) -> topic to ((list.average() * 100.0).roundToInt() / 100.0) }
            .sortedBy { it.second }
            .take(5)

        return UnitTestTrendSummary(
            testPoints = points,
            averagePercent = overallAvg,
            bestTestLabel = best?.first,
            bestPercent = best?.second ?: 0.0,
            lowestTestLabel = lowest?.first,
            lowestPercent = lowest?.second ?: 0.0,
            improvementDeltaPercent = delta,
            topicWeakAreas = weakTopics
        )
    }

    /**
     * Automatically identifies students requiring Remedial Teaching based on:
     * 1) Exam score below configured threshold (`config.remedialThresholdPercent`)
     * 2) Competencies at Level 1 (Beginning) or Level 2 (Developing)
     * Recommends subject-specific Reading Support (Hindi/English) or Math Support (Mathematics).
     */
    fun detectRemedialCandidates(
        students: List<Student>,
        marksSheets: List<DakshataMarksSheet>,
        competencyRecords: List<DakshataCompetencyRecord>,
        config: DakshataExamConfig
    ): List<AutoRemedialCandidate> {
        val studentById = students.associateBy { it.id }
        val candidates = linkedMapOf<String, AutoRemedialCandidate>()

        // 1. Score-based triggers
        for (sheet in marksSheets) {
            if (sheet.maxMarks <= 0.0) continue
            for ((stuId, cell) in sheet.parsedEntries) {
                if (cell.status != MarkEntryStatus.PRESENT || cell.marks == null) continue
                val pct = calculatePercentage(cell.marks, sheet.maxMarks)
                if (pct < config.remedialThresholdPercent) {
                    val stu = studentById[stuId] ?: continue
                    val key = "$stuId|${sheet.subjectName}"
                    val recActivity = recommendedRemedialActivityFor(sheet.subjectName)
                    val existing = candidates[key]
                    if (existing == null || (existing.currentPercent ?: 100.0) > pct) {
                        candidates[key] = AutoRemedialCandidate(
                            student = stu,
                            subjectName = sheet.subjectName,
                            triggerReason = "${sheet.examName}: ${formatNumber(pct)}% (< ${formatNumber(config.remedialThresholdPercent)}%)",
                            currentPercent = pct,
                            lowestCompetencyLevel = existing?.lowestCompetencyLevel,
                            recommendedActivity = recActivity
                        )
                    }
                }
            }
        }

        // 2. Competency-based triggers (latest Level 1 / Beginning or Level 2 / Developing)
        val latestComp = competencyRecords
            .sortedByDescending { it.assessedAtMillis }
            .distinctBy { "${it.studentId}|${it.competencyId}" }
        for (rec in latestComp) {
            if (rec.level <= 2) {
                val stu = studentById[rec.studentId] ?: continue
                val key = "${rec.studentId}|${rec.subjectName}"
                val existing = candidates[key]
                val levelDesc = CompetencyLevel.fromLevel(rec.level).shortLabelFor(config.scaleModeEnum)
                val reason = if (existing != null) {
                    "${existing.triggerReason} • Competency: ${rec.competencyTitle} ($levelDesc)"
                } else {
                    "Competency ${rec.competencyTitle}: $levelDesc"
                }
                candidates[key] = AutoRemedialCandidate(
                    student = stu,
                    subjectName = rec.subjectName,
                    triggerReason = reason,
                    currentPercent = existing?.currentPercent,
                    lowestCompetencyLevel = minOf(existing?.lowestCompetencyLevel ?: 4, rec.level),
                    recommendedActivity = recommendedRemedialActivityFor(rec.subjectName)
                )
            }
        }

        return candidates.values.sortedWith(
            compareBy({ it.lowestCompetencyLevel ?: 9 }, { it.currentPercent ?: 999.0 }, { it.student.className })
        )
    }

    /**
     * Aggregates school-wide consolidated examination results across Classes 1–8.
     */
    fun computeSchoolConsolidatedReport(
        students: List<Student>,
        sheets: List<DakshataMarksSheet>,
        config: DakshataExamConfig
    ): SchoolConsolidatedSummary {
        val studentById = students.associateBy { it.id }
        val classScores = linkedMapOf<String, MutableList<Double>>()
        val subjectScores = linkedMapOf<String, MutableList<Double>>()
        val studentTotals = linkedMapOf<String, Pair<Double, Double>>() // obtained, max

        for (sheet in sheets) {
            if (sheet.maxMarks <= 0.0) continue
            for ((stuId, cell) in sheet.parsedEntries) {
                if (stuId !in studentById) continue
                if (cell.status == MarkEntryStatus.PRESENT && cell.marks != null) {
                    val pct = calculatePercentage(cell.marks, sheet.maxMarks)
                    classScores.getOrPut(sheet.className) { mutableListOf() }.add(pct)
                    subjectScores.getOrPut(sheet.subjectName) { mutableListOf() }.add(pct)
                    val prev = studentTotals[stuId] ?: (0.0 to 0.0)
                    studentTotals[stuId] = (prev.first + cell.marks) to (prev.second + sheet.maxMarks)
                }
            }
        }

        val studentPcts = studentTotals.mapValues { (_, pair) -> calculatePercentage(pair.first, pair.second) }
        val overallAvg = if (studentPcts.isEmpty()) 0.0
        else ((studentPcts.values.average() * 100.0).roundToInt() / 100.0)

        val gradeBands = config.resolvedGradeBands
        val gradeDist = linkedMapOf<String, Int>()
        gradeBands.forEach { gradeDist[it.grade] = 0 }
        var achievedCount = 0
        var supportCount = 0
        studentPcts.values.forEach { pct ->
            val band = resolveGradeBand(pct, gradeBands)
            gradeDist[band.grade] = (gradeDist[band.grade] ?: 0) + 1
            if (pct >= config.remedialThresholdPercent) achievedCount++ else supportCount++
        }

        val passPct = if (studentPcts.isEmpty()) 0.0
        else calculatePercentage(achievedCount.toDouble(), studentPcts.size.toDouble())

        val classAvgs = classScores.entries
            .sortedBy { it.key.toIntOrNull() ?: 99 }
            .map { (cls, list) -> cls to ((list.average() * 100.0).roundToInt() / 100.0) }

        val subjectPerf = subjectScores.entries.map { (sub, list) ->
            val avg = ((list.average() * 100.0).roundToInt() / 100.0)
            Triple(sub, avg, (list.minOrNull() ?: 0.0) to (list.maxOrNull() ?: 0.0))
        }.sortedByDescending { it.second }

        return SchoolConsolidatedSummary(
            totalStudents = students.size,
            totalAppeared = studentPcts.size,
            overallSchoolAveragePercent = overallAvg,
            passOrAchievedPercent = passPct,
            classAverages = classAvgs,
            subjectPerformance = subjectPerf,
            gradeDistribution = gradeDist,
            studentsNeedingSupportCount = supportCount,
            highestPerformingClass = classAvgs.maxByOrNull { it.second }
        )
    }

    private fun recommendedRemedialActivityFor(subjectName: String): String {
        val lower = subjectName.lowercase(Locale.ROOT)
        return when {
            lower.contains("hindi") || lower.contains("english") -> "Reading Support & Daily Guided Fluency"
            lower.contains("math") -> "Mathematics Support & Step-by-Step Practice Worksheet"
            else -> "Targeted Concept Revision & Small-Group Practice"
        }
    }

    fun formatNumber(value: Double): String {
        return if (value == value.toLong().toDouble()) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
    }
}
