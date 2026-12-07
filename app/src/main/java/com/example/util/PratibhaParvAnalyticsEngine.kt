package com.example.util

import com.example.data.model.PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN
import com.example.data.model.PratibhaParvConsolidatedDashboard
import com.example.data.model.PratibhaParvGradeBand
import com.example.data.model.PratibhaParvGradeCountRow
import com.example.data.model.PratibhaParvLoAnalysis
import com.example.data.model.PratibhaParvQuestionAnalysis
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.PratibhaParvQuestionSupportNote
import com.example.data.model.PratibhaParvRemedialPlan
import com.example.data.model.PratibhaParvRemedialStatus
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSheetAnalysis
import com.example.data.model.PratibhaParvSheetStatus
import com.example.data.model.PratibhaParvStudentAnalysis
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.model.PratibhaParvSubjectComparisonStat
import com.example.data.model.PratibhaParvTopWeakQuestionRow
import com.example.data.model.QuestionAchievementLevel
import com.example.data.model.QuestionResponseCategory
import com.example.data.model.Student
import com.example.data.model.formatPratibhaNumber
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure Kotlin Calculation & Analytics Engine for Pratibha Parv 2026 (Classes 3–8).
 *
 * Strictly enforces:
 * - Blank / not-yet-entered cells NEVER convert to 0 or Incorrect.
 * - Dash ("—" / "-") = Not Attempted (0 marks toward total, counted separately in "प्रयास नहीं").
 * - "0" = Incorrect Answer (counted in "गलत उत्तर").
 * - 0 < marks < maxMarks = Partially Correct ("आंशिक सही").
 * - marks == maxMarks = Fully Correct ("पूर्ण सही").
 * - Absent (AB) students are excluded from grade distribution and question full-correct denominators.
 * - Incomplete student entries are excluded from grade distribution and displayed separately.
 * - Grade assignment uses the configured marks bands (primary rule for 60-mark scheme) while
 *   preserving the official PDF percentage labels.
 */
object PratibhaParvAnalyticsEngine {

    private const val EPS = 0.001

    fun isNotAttemptedToken(raw: String?): Boolean {
        val t = raw?.trim().orEmpty()
        return t == PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN || t == "-" || t == "--" || t.equals("NA", ignoreCase = true)
    }

    fun normalizeStoredCellToken(raw: String?): String {
        val t = raw?.trim().orEmpty()
        if (t.isBlank()) return ""
        if (isNotAttemptedToken(t)) return PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN
        val num = t.toDoubleOrNull() ?: return ""
        return formatPratibhaNumber(num)
    }

    /**
     * Validates teacher-entered mark cell input against question max marks & decimal policy.
     * Returns Pair(isValid, errorMessageOrNull).
     */
    fun validateCellInput(
        rawInput: String,
        maxMarks: Double,
        allowDecimalMarks: Boolean
    ): Pair<Boolean, String?> {
        val t = rawInput.trim()
        if (t.isBlank() || isNotAttemptedToken(t)) return true to null
        val parsed = t.toDoubleOrNull()
            ?: return false to "अमान्य प्रविष्टि: अंक (0–${formatPratibhaNumber(maxMarks)}) या — लिखें।"
        if (parsed < 0.0) {
            return false to "अंक 0 से कम नहीं हो सकते।"
        }
        if (parsed > maxMarks + EPS) {
            return false to "अधिकतम पूर्णांक ${formatPratibhaNumber(maxMarks)} से अधिक अंक नहीं दिए जा सकते।"
        }
        if (!allowDecimalMarks && abs(parsed - parsed.roundToInt().toDouble()) > EPS) {
            return false to "इस परीक्षा सेटिंग में दशमलव अंक अनुमत नहीं हैं।"
        }
        return true to null
    }

    fun classifyCell(rawValue: String?, maxMarks: Double): QuestionResponseCategory {
        val t = rawValue?.trim().orEmpty()
        if (t.isBlank()) return QuestionResponseCategory.NOT_ENTERED
        if (isNotAttemptedToken(t)) return QuestionResponseCategory.NOT_ATTEMPTED
        val score = t.toDoubleOrNull() ?: return QuestionResponseCategory.NOT_ENTERED
        return when {
            score <= EPS -> QuestionResponseCategory.INCORRECT
            score + EPS >= maxMarks -> QuestionResponseCategory.FULLY_CORRECT
            else -> QuestionResponseCategory.PARTIALLY_CORRECT
        }
    }

    fun numericScoreOrZero(rawValue: String?, maxMarks: Double): Double {
        val t = rawValue?.trim().orEmpty()
        if (t.isBlank() || isNotAttemptedToken(t)) return 0.0
        val parsed = t.toDoubleOrNull() ?: return 0.0
        return parsed.coerceIn(0.0, maxMarks)
    }

    /**
     * Assigns grade strictly using the configured marks ranges (default 60-mark MP template:
     * A+ 52-60, A 46-51, B+ 40-45, B 34-39, C+ 31-33, C 28-30, D 20-27, E 0-19).
     * When decimal marks fall between integer band boundaries (e.g. 51.5), uses nearest/ceiling-safe
     * boundary matching the upper threshold of the lower band.
     */
    fun assignGradeByMarks(
        totalObtained: Double,
        totalMaxMarks: Double,
        gradeBands: List<PratibhaParvGradeBand>
    ): String {
        val bands = gradeBands.ifEmpty { PratibhaParvGradeBand.default60MarkBands() }
            .sortedByDescending { it.minMarks }
        // Exact inclusive match first (handles all integer scores cleanly per official template)
        val exact = bands.firstOrNull { totalObtained + EPS >= it.minMarks && totalObtained - EPS <= it.maxMarks }
        if (exact != null) return exact.grade
        // If decimal score lands in a gap like 51.5 (between 51 and 52), match by >= minMarks descending
        val byMin = bands.firstOrNull { totalObtained + EPS >= it.minMarks }
        if (byMin != null) return byMin.grade
        // Fallback for non-60 custom schemes where bands weren't rescaled yet: match by percentage
        val pct = if (totalMaxMarks > EPS) (totalObtained / totalMaxMarks) * 100.0 else 0.0
        return when {
            pct > 85.0 -> "A+"
            pct >= 76.0 -> "A"
            pct >= 66.0 -> "B+"
            pct >= 56.0 -> "B"
            pct >= 51.0 -> "C+"
            pct >= 46.0 -> "C"
            pct >= 33.0 -> "D"
            else -> "E"
        }
    }

    fun analyzeSheet(
        sheet: PratibhaParvSheet,
        rosterStudents: List<Student>
    ): PratibhaParvSheetAnalysis {
        val questions = sheet.effectiveQuestions
        val gradeBands = sheet.effectiveGradeBands
        val maxMarks = questions.sumOf { it.maxMarks }.coerceAtLeast(1.0)
        val totalQ = questions.size

        // Combine live roster with any historically entered student IDs not in current roster
        val sortedRoster = rosterStudents.sortedWith(
            compareBy<Student> { it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.rollNo.trim() }
                .thenBy { it.name.trim().lowercase() }
        )
        val orderedStudentList = mutableListOf<Triple<String, String, String>>()
        val seenIds = mutableSetOf<String>()
        sortedRoster.forEach { stu ->
            if (seenIds.add(stu.id)) {
                orderedStudentList += Triple(stu.id, stu.rollNo.ifBlank { stu.scholarNo }, stu.name)
            }
        }
        sheet.studentEntries.values
            .sortedWith(compareBy({ it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }, { it.studentName.lowercase() }))
            .forEach { entry ->
                if (entry.studentId.isNotBlank() && seenIds.add(entry.studentId)) {
                    orderedStudentList += Triple(entry.studentId, entry.rollNo, entry.studentName)
                }
            }

        var totalAbsent = 0
        var totalPresentAssessed = 0
        var totalIncomplete = 0
        var enteredCellTotal = 0
        val expectedCellTotal = orderedStudentList.size * totalQ

        val studentRows = orderedStudentList.mapIndexed { idx, (stuId, rollNo, stuName) ->
            val saved = sheet.studentEntries[stuId]
            val isAbsent = saved?.absent == true
            val marksMap = saved?.questionMarks.orEmpty()

            if (isAbsent) {
                totalAbsent++
                enteredCellTotal += totalQ // Absent counts as resolved for completion progress
                PratibhaParvStudentAnalysis(
                    serialNumber = idx + 1,
                    studentId = stuId,
                    rollNo = rollNo,
                    studentName = stuName,
                    isAbsent = true,
                    isComplete = true,
                    enteredQuestionsCount = 0,
                    totalQuestionsCount = totalQ,
                    totalObtained = 0.0,
                    maxMarks = maxMarks,
                    percentage = 0.0,
                    grade = "AB",
                    fullyCorrectCount = 0,
                    partiallyCorrectCount = 0,
                    incorrectCount = 0,
                    notAttemptedCount = 0,
                    unenteredCount = 0,
                    questionMarks = emptyMap()
                )
            } else {
                var full = 0
                var partial = 0
                var wrong = 0
                var notAttempted = 0
                var unentered = 0
                var obtained = 0.0

                for (q in questions) {
                    val raw = marksMap[q.questionNumber.toString()]
                    when (classifyCell(raw, q.maxMarks)) {
                        QuestionResponseCategory.NOT_ENTERED -> unentered++
                        QuestionResponseCategory.NOT_ATTEMPTED -> notAttempted++
                        QuestionResponseCategory.INCORRECT -> wrong++
                        QuestionResponseCategory.PARTIALLY_CORRECT -> {
                            partial++
                            obtained += numericScoreOrZero(raw, q.maxMarks)
                        }
                        QuestionResponseCategory.FULLY_CORRECT -> {
                            full++
                            obtained += numericScoreOrZero(raw, q.maxMarks)
                        }
                    }
                }
                val entered = totalQ - unentered
                enteredCellTotal += entered
                val isComplete = unentered == 0 && totalQ > 0
                val roundedObtained = (obtained * 100.0).roundToInt() / 100.0
                val pct = ((roundedObtained / maxMarks) * 10000.0).roundToInt() / 100.0
                val grade = if (isComplete) {
                    totalPresentAssessed++
                    assignGradeByMarks(roundedObtained, maxMarks, gradeBands)
                } else {
                    totalIncomplete++
                    "—"
                }

                PratibhaParvStudentAnalysis(
                    serialNumber = idx + 1,
                    studentId = stuId,
                    rollNo = rollNo,
                    studentName = stuName,
                    isAbsent = false,
                    isComplete = isComplete,
                    enteredQuestionsCount = entered,
                    totalQuestionsCount = totalQ,
                    totalObtained = roundedObtained,
                    maxMarks = maxMarks,
                    percentage = pct,
                    grade = grade,
                    fullyCorrectCount = full,
                    partiallyCorrectCount = partial,
                    incorrectCount = wrong,
                    notAttemptedCount = notAttempted,
                    unenteredCount = unentered,
                    questionMarks = marksMap
                )
            }
        }

        // Question-wise performance analysis across present & assessed (complete) students only!
        val assessedStudents = studentRows.filter { !it.isAbsent && it.isComplete }
        val questionRows = questions.map { q ->
            val qKey = q.questionNumber.toString()
            var full = 0
            var partial = 0
            var wrong = 0
            var notAttempted = 0
            var assessed = 0

            for (stu in assessedStudents) {
                val raw = stu.questionMarks[qKey]
                when (classifyCell(raw, q.maxMarks)) {
                    QuestionResponseCategory.NOT_ENTERED -> Unit
                    QuestionResponseCategory.NOT_ATTEMPTED -> {
                        assessed++
                        notAttempted++
                    }
                    QuestionResponseCategory.INCORRECT -> {
                        assessed++
                        wrong++
                    }
                    QuestionResponseCategory.PARTIALLY_CORRECT -> {
                        assessed++
                        partial++
                    }
                    QuestionResponseCategory.FULLY_CORRECT -> {
                        assessed++
                        full++
                    }
                }
            }
            val fullPct = if (assessed > 0) ((full.toDouble() / assessed.toDouble()) * 10000.0).roundToInt() / 100.0 else 0.0
            val attemptedPct = if (assessed > 0) (((assessed - notAttempted).toDouble() / assessed.toDouble()) * 10000.0).roundToInt() / 100.0 else 0.0
            val level = when {
                assessed == 0 -> QuestionAchievementLevel.NO_DATA
                fullPct < 50.0 -> QuestionAchievementLevel.LOW
                fullPct < 75.0 -> QuestionAchievementLevel.MODERATE
                else -> QuestionAchievementLevel.HIGH
            }
            PratibhaParvQuestionAnalysis(
                questionNumber = q.questionNumber,
                maxMarks = q.maxMarks,
                loId = q.loId,
                loCode = q.loCode,
                loDescription = q.displayLoLabel,
                assessedCount = assessed,
                fullCorrectCount = full,
                partialCorrectCount = partial,
                wrongCount = wrong,
                notAttemptedCount = notAttempted,
                fullCorrectPercent = fullPct,
                attemptedPercent = attemptedPct,
                achievementLevel = level,
                questionText = q.questionText,
                questionType = q.questionType,
                chapterOrTopic = q.chapterOrTopic
            )
        }

        // LO-wise analysis (uses configured/mapped LOs only — never invents LO codes)
        val loGroups = questionRows
            .filter { it.loCode.isNotBlank() || (it.loDescription.isNotBlank() && it.loDescription != "—") }
            .groupBy { q -> q.loCode.ifBlank { q.loDescription } }

        val loRows = loGroups.entries.map { (key, qList) ->
            val totalResp = qList.sumOf { it.assessedCount }
            val fullResp = qList.sumOf { it.fullCorrectCount }
            val pct = if (totalResp > 0) ((fullResp.toDouble() / totalResp.toDouble()) * 10000.0).roundToInt() / 100.0 else 0.0
            val sample = qList.first()
            PratibhaParvLoAnalysis(
                loKey = key,
                loCode = sample.loCode,
                loDescription = sample.loDescription,
                mappedQuestionNumbers = qList.map { it.questionNumber }.sorted(),
                totalAssessedResponses = totalResp,
                fullAchievementResponses = fullResp,
                fullAchievementPercent = pct,
                requiresSupport = totalResp > 0 && pct < 60.0
            )
        }.sortedWith(compareBy<PratibhaParvLoAnalysis> { it.totalAssessedResponses == 0 }
            .thenBy { it.fullAchievementPercent }
            .thenBy { it.loKey })

        // Section A of Sheet 2: Top 10 lowest-performing questions (deterministic tie-breaker by questionNumber)
        val validQuestionsSorted = questionRows
            .filter { it.assessedCount > 0 }
            .sortedWith(compareBy<PratibhaParvQuestionAnalysis> { it.fullCorrectPercent }.thenBy { it.questionNumber })
            .take(10)

        val top10Rows = (1..10).map { rank ->
            val q = validQuestionsSorted.getOrNull(rank - 1)
            if (q != null) {
                val note: PratibhaParvQuestionSupportNote? = sheet.top10Notes[q.questionNumber.toString()]
                PratibhaParvTopWeakQuestionRow(
                    rank = rank,
                    questionNumber = q.questionNumber,
                    loLabel = q.loDescription,
                    fullCorrectPercent = q.fullCorrectPercent,
                    possibleCauseCategory = note?.possibleCauseCategory.orEmpty(),
                    customCauseDetail = note?.customCauseDetail.orEmpty(),
                    improvementPlan = note?.improvementPlan.orEmpty(),
                    isAvailable = true
                )
            } else {
                PratibhaParvTopWeakQuestionRow(
                    rank = rank,
                    questionNumber = null,
                    loLabel = "डेटा उपलब्ध नहीं",
                    fullCorrectPercent = null,
                    possibleCauseCategory = "",
                    customCauseDetail = "",
                    improvementPlan = "",
                    isAvailable = false
                )
            }
        }

        // Section B of Sheet 2: Grade-wise distribution (only complete appeared students)
        val gradeDistribution = gradeBands.map { band ->
            val count = assessedStudents.count { it.grade.equals(band.grade, ignoreCase = true) }
            PratibhaParvGradeCountRow(
                grade = band.grade,
                percentLabelHi = band.percentLabelHi,
                marksRangeLabel = band.marksRangeLabel,
                studentCount = count
            )
        }

        val avgMarks = if (assessedStudents.isNotEmpty()) {
            (assessedStudents.map { it.totalObtained }.average() * 100.0).roundToInt() / 100.0
        } else 0.0
        val avgPct = if (assessedStudents.isNotEmpty()) {
            (assessedStudents.map { it.percentage }.average() * 100.0).roundToInt() / 100.0
        } else 0.0
        val completionPct = if (expectedCellTotal > 0) {
            ((enteredCellTotal.toDouble() / expectedCellTotal.toDouble()) * 10000.0).roundToInt() / 100.0
        } else 0.0

        return PratibhaParvSheetAnalysis(
            totalEnrolled = orderedStudentList.size,
            totalPresentAssessed = totalPresentAssessed,
            totalAbsent = totalAbsent,
            totalIncomplete = totalIncomplete,
            entryCompletionPercent = completionPct,
            averageMarks = avgMarks,
            averagePercentage = avgPct,
            maxMarks = maxMarks,
            studentRows = studentRows,
            questionRows = questionRows,
            loRows = loRows,
            top10WeakQuestions = top10Rows,
            gradeDistribution = gradeDistribution,
            totalGradedCount = gradeDistribution.sumOf { it.studentCount }
        )
    }

    /**
     * Parses tab-separated or comma-separated Excel clipboard rows into validated student entries.
     * Supports rows formatted either as:
     *   RollNo \t StudentName \t Q1 \t Q2 ... Q26
     * or:
     *   Q1 \t Q2 ... Q26 (matched sequentially to the ordered roster starting at row 0).
     */
    fun parseExcelBulkPaste(
        pastedText: String,
        roster: List<Student>,
        questions: List<PratibhaParvQuestionItem>,
        existingEntries: Map<String, PratibhaParvStudentEntry>,
        allowDecimalMarks: Boolean
    ): Triple<Map<String, PratibhaParvStudentEntry>, Int, List<String>> {
        val sortedRoster = roster.sortedWith(
            compareBy<Student> { it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.name.trim().lowercase() }
        )
        val byRoll = sortedRoster.associateBy { it.rollNo.trim().lowercase() }
        val byName = sortedRoster.associateBy { it.name.trim().lowercase() }

        val updated = existingEntries.toMutableMap()
        val warnings = mutableListOf<String>()
        var appliedRows = 0

        val rawLines = pastedText.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
        var sequentialIdx = 0

        for ((lineIndex, rawLine) in rawLines.withIndex()) {
            val delimiter = if (rawLine.contains('\t')) '\t' else ','
            val cols = rawLine.split(delimiter).map { it.trim() }
            if (cols.isEmpty()) continue
            // Skip header row if detected
            val firstLower = cols.first().lowercase()
            if (firstLower.contains("roll") || firstLower.contains("क्र") || firstLower.contains("विद्यार्थी") || firstLower == "q1") {
                continue
            }

            // Detect whether first 1 or 2 columns are Roll / Student Name
            val matchedByRoll = byRoll[cols.getOrNull(0)?.lowercase().orEmpty()]
            val matchedByNameCol0 = byName[cols.getOrNull(0)?.lowercase().orEmpty()]
            val matchedByNameCol1 = byName[cols.getOrNull(1)?.lowercase().orEmpty()]

            val (student, markStartCol) = when {
                matchedByRoll != null && cols.size >= questions.size + 2 -> matchedByRoll to 2
                matchedByRoll != null && cols.size >= questions.size + 1 -> matchedByRoll to 1
                matchedByNameCol1 != null -> matchedByNameCol1 to 2
                matchedByNameCol0 != null -> matchedByNameCol0 to 1
                else -> {
                    val seqStu = sortedRoster.getOrNull(sequentialIdx++)
                    if (seqStu == null) {
                        warnings += "पंक्ति ${lineIndex + 1}: मिलान करने योग्य विद्यार्थी नहीं मिला।"
                        continue
                    }
                    seqStu to 0
                }
            }

            val firstMarkToken = cols.getOrNull(markStartCol).orEmpty()
            if (firstMarkToken.equals("AB", ignoreCase = true) || firstMarkToken.equals("ABSENT", ignoreCase = true)) {
                updated[student.id] = PratibhaParvStudentEntry(
                    studentId = student.id,
                    rollNo = student.rollNo.ifBlank { student.scholarNo },
                    studentName = student.name,
                    absent = true,
                    questionMarks = emptyMap()
                )
                appliedRows++
                continue
            }

            val marksMap = (updated[student.id]?.questionMarks ?: emptyMap()).toMutableMap()
            for ((qIdx, q) in questions.withIndex()) {
                val cellToken = cols.getOrNull(markStartCol + qIdx)?.trim().orEmpty()
                if (cellToken.isBlank()) continue
                val (valid, err) = validateCellInput(cellToken, q.maxMarks, allowDecimalMarks)
                if (!valid) {
                    warnings += "${student.name} Q${q.questionNumber}: $err"
                } else {
                    val normalized = normalizeStoredCellToken(cellToken)
                    if (normalized.isNotBlank()) {
                        marksMap[q.questionNumber.toString()] = normalized
                    }
                }
            }

            updated[student.id] = PratibhaParvStudentEntry(
                studentId = student.id,
                rollNo = student.rollNo.ifBlank { student.scholarNo },
                studentName = student.name,
                absent = false,
                questionMarks = marksMap
            )
            appliedRows++
        }

        return Triple(updated, appliedRows, warnings)
    }

    /**
     * Builds the School-Level Consolidated Pratibha Parv Dashboard while keeping every subject
     * strictly separate (never merges two subjects into a combined student mark).
     */
    fun buildConsolidatedDashboard(
        sheets: List<PratibhaParvSheet>,
        allStudents: List<Student>,
        remedialPlans: List<PratibhaParvRemedialPlan>
    ): PratibhaParvConsolidatedDashboard {
        val defaultBands = PratibhaParvGradeBand.default60MarkBands()
        val gradeCounter = linkedMapOf<String, Int>().apply {
            defaultBands.forEach { put(it.grade, 0) }
        }
        val subjectStats = mutableListOf<PratibhaParvSubjectComparisonStat>()
        val weakQuestionsAll = mutableListOf<Pair<String, PratibhaParvQuestionAnalysis>>()

        var totalRegistered = 0
        var totalAppeared = 0
        var totalAbsent = 0
        var totalIncomplete = 0
        var weightedMarksSum = 0.0
        var weightedPctSum = 0.0

        for (sheet in sheets) {
            val roster = allStudents.filter {
                it.className.trim().equals(sheet.className.trim(), ignoreCase = true) &&
                    it.section.trim().equals(sheet.section.trim(), ignoreCase = true)
            }
            val analysis = analyzeSheet(sheet, roster)
            totalRegistered += analysis.totalEnrolled
            totalAppeared += analysis.totalPresentAssessed
            totalAbsent += analysis.totalAbsent
            totalIncomplete += analysis.totalIncomplete
            weightedMarksSum += analysis.averageMarks * analysis.totalPresentAssessed
            weightedPctSum += analysis.averagePercentage * analysis.totalPresentAssessed

            analysis.gradeDistribution.forEach { row ->
                gradeCounter[row.grade] = (gradeCounter[row.grade] ?: 0) + row.studentCount
            }

            val aPlusA = analysis.gradeDistribution
                .filter { it.grade == "A+" || it.grade == "A" }
                .sumOf { it.studentCount }
            val dAndE = analysis.gradeDistribution
                .filter { it.grade == "D" || it.grade == "E" }
                .sumOf { it.studentCount }

            subjectStats += PratibhaParvSubjectComparisonStat(
                className = sheet.className,
                section = sheet.section,
                subjectName = sheet.subjectName,
                teacherName = sheet.teacherName,
                status = sheet.statusEnum,
                enrolledCount = analysis.totalEnrolled,
                appearedCount = analysis.totalPresentAssessed,
                absentCount = analysis.totalAbsent,
                incompleteCount = analysis.totalIncomplete,
                averageMarks = analysis.averageMarks,
                maxMarks = analysis.maxMarks,
                averagePercentage = analysis.averagePercentage,
                aPlusAndACount = aPlusA,
                lowGradeDAndECount = dAndE
            )

            analysis.questionRows
                .filter { it.assessedCount > 0 }
                .forEach { qRow ->
                    weakQuestionsAll += ("कक्षा ${sheet.className}-${sheet.section} • ${sheet.subjectName}" to qRow)
                }
        }

        val topWeak = weakQuestionsAll
            .sortedWith(compareBy<Pair<String, PratibhaParvQuestionAnalysis>> { it.second.fullCorrectPercent }
                .thenBy { it.second.questionNumber })
            .take(10)

        val avgMarks = if (totalAppeared > 0) ((weightedMarksSum / totalAppeared) * 100.0).roundToInt() / 100.0 else 0.0
        val avgPct = if (totalAppeared > 0) ((weightedPctSum / totalAppeared) * 100.0).roundToInt() / 100.0 else 0.0

        val gradeRows = defaultBands.map { band ->
            PratibhaParvGradeCountRow(
                grade = band.grade,
                percentLabelHi = band.percentLabelHi,
                marksRangeLabel = band.marksRangeLabel,
                studentCount = gradeCounter[band.grade] ?: 0
            )
        }

        return PratibhaParvConsolidatedDashboard(
            totalSheets = sheets.size,
            approvedOrPublishedSheets = sheets.count {
                it.statusEnum == PratibhaParvSheetStatus.APPROVED || it.statusEnum == PratibhaParvSheetStatus.PUBLISHED
            },
            totalStudentsRegistered = totalRegistered,
            totalAppearedComplete = totalAppeared,
            totalAbsent = totalAbsent,
            totalIncomplete = totalIncomplete,
            averageMarks = avgMarks,
            averagePercentage = avgPct,
            gradeCounts = gradeRows,
            subjectStats = subjectStats.sortedWith(
                compareBy<PratibhaParvSubjectComparisonStat> { it.className.toIntOrNull() ?: 99 }
                    .thenBy { it.section }
                    .thenBy { it.subjectName }
            ),
            topWeakQuestions = topWeak,
            remedialPendingCount = remedialPlans.count { it.statusEnum == PratibhaParvRemedialStatus.PENDING },
            remedialInProgressCount = remedialPlans.count { it.statusEnum == PratibhaParvRemedialStatus.IN_PROGRESS },
            remedialCompletedCount = remedialPlans.count { it.statusEnum == PratibhaParvRemedialStatus.COMPLETED },
            remedialReassessedCount = remedialPlans.count { it.statusEnum == PratibhaParvRemedialStatus.REASSESSMENT_DONE }
        )
    }
}
