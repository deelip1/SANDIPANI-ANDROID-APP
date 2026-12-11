package com.example.util

import com.example.data.model.AssessmentRubricDoc
import com.example.data.model.AttendanceRecord
import com.example.data.model.LearningLevel
import com.example.data.model.LearningOutcomeDoc
import com.example.data.model.MpBoardAssessmentType
import com.example.data.model.MpBoardGradeBand
import com.example.data.model.RubricCriterion
import com.example.data.model.RubricEvaluationStatus
import com.example.data.model.Student
import com.example.data.model.StudentCriterionScore
import com.example.data.model.StudentRubricEvaluationDoc
import com.example.data.model.StudentRubricRow
import kotlin.math.roundToInt

/**
 * Pure calculation, analytics, and pre-loaded RSKMP / MP Board LO + Rubric engine.
 * Zero Android framework dependencies so every calculation is directly unit-testable on JVM.
 */
data class LoPerformanceStat(
    val loCode: String,
    val className: String,
    val subject: String,
    val descriptionEn: String,
    val descriptionHi: String,
    val achievedCount: Int,
    val totalEvaluated: Int,
    val masteryPercent: Double,
    val weakStudents: List<WeakLoStudentItem>
)

data class WeakLoStudentItem(
    val studentId: String,
    val studentName: String,
    val scholarNo: String,
    val className: String,
    val section: String,
    val subject: String,
    val overallLevel: LearningLevel,
    val mpBoardGrade: String,
    val teacherRemark: String
)

data class ClassSectionMasterySummary(
    val className: String,
    val section: String,
    val classSectionLabel: String,
    val evaluatedRows: Int,
    val averagePercent: Double,
    val remedialCount: Int,
    val level4Count: Int,
    val level3Count: Int,
    val level2Count: Int,
    val level1Count: Int
)

data class SubjectPerformanceSummary(
    val subject: String,
    val evaluatedRows: Int,
    val averagePercent: Double,
    val remedialCount: Int,
    val gradeCounts: Map<String, Int>
)

data class SchoolRubricAnalyticsSnapshot(
    val totalEvaluatedStudents: Int,
    val totalSheets: Int,
    val submittedSheets: Int,
    val approvedSheets: Int,
    val returnedSheets: Int,
    val draftSheets: Int,
    val overallAveragePercent: Double,
    val levelCounts: Map<LearningLevel, Int>,
    val gradeCounts: Map<String, Int>,
    val classSectionComparison: List<ClassSectionMasterySummary>,
    val subjectPerformance: List<SubjectPerformanceSummary>,
    val topPerformingLos: List<LoPerformanceStat>,
    val bottomNonPerformingLos: List<LoPerformanceStat>,
    val allLoStats: List<LoPerformanceStat>,
    val remedialByLo: Map<String, List<WeakLoStudentItem>>
)

data class StudentHolisticSubjectEntry(
    val subject: String,
    val assessmentType: MpBoardAssessmentType,
    val rubricTitle: String,
    val totalScore: Double,
    val maxTotalScore: Double,
    val percentage: Double,
    val mpBoardGrade: String,
    val overallLevel: LearningLevel,
    val achievedLoCodes: List<String>,
    val nonAchievedLoCodes: List<String>,
    val remedialFlagged: Boolean,
    val teacherRemark: String,
    val principalRemark: String,
    val status: RubricEvaluationStatus
)

data class StudentHolisticProgressCard(
    val student: Student,
    val academicYear: String,
    val attendancePercent: Double,
    val presentDays: Int,
    val totalAttendanceDays: Int,
    val subjects: List<StudentHolisticSubjectEntry>,
    val overallAveragePercent: Double,
    val overallGrade: String,
    val overallLevel: LearningLevel,
    val totalAchievedLos: List<String>,
    val totalPendingLos: List<String>,
    val needsRemedialSupport: Boolean,
    val teacherRemarksSummary: String,
    val principalRemarksSummary: String
)

object MpBoardRubricEngine {

    val SUPPORTED_SUBJECTS: List<String> = listOf(
        "Hindi",
        "English",
        "Maths",
        "Science",
        "Social Science",
        "Sanskrit"
    )

    val SUBJECT_LABELS_HI: Map<String, String> = mapOf(
        "Hindi" to "हिन्दी (Hindi)",
        "English" to "अंग्रेज़ी (English)",
        "Maths" to "गणित (Maths)",
        "Science" to "विज्ञान (Science)",
        "Social Science" to "सामाजिक विज्ञान (Social Science)",
        "Sanskrit" to "संस्कृत (Sanskrit)"
    )

    val WINGS: List<String> = listOf(
        "All Wings",
        "Primary (1–5)",
        "Middle (6–8)",
        "High School (9–10)",
        "Higher Secondary (11–12)"
    )

    /**
     * Standard MP Board / Rajya Shiksha Kendra (RSKMP) Grading Bands (A+ to E).
     */
    val DEFAULT_MP_BOARD_BANDS: List<MpBoardGradeBand> = listOf(
        MpBoardGradeBand("A+", 85.0, 100.0, "Outstanding", "अति उत्कृष्ट"),
        MpBoardGradeBand("A", 75.0, 84.99, "Excellent", "उत्कृष्ट"),
        MpBoardGradeBand("B+", 66.0, 74.99, "Very Good", "बहुत अच्छा"),
        MpBoardGradeBand("B", 56.0, 65.99, "Good", "अच्छा"),
        MpBoardGradeBand("C+", 51.0, 55.99, "Above Average", "औसत से ऊपर"),
        MpBoardGradeBand("C", 46.0, 50.99, "Average", "औसत"),
        MpBoardGradeBand("D", 33.0, 45.99, "Marginal", "सीमांत (सुधार योग्य)"),
        MpBoardGradeBand("E", 0.0, 32.99, "Needs Improvement", "उपचारात्मक शिक्षण आवश्यक")
    )

    fun wingForClass(className: String): String {
        val num = className.filter { it.isDigit() }.toIntOrNull() ?: return "Middle (6–8)"
        return when {
            num <= 5 -> "Primary (1–5)"
            num in 6..8 -> "Middle (6–8)"
            num in 9..10 -> "High School (9–10)"
            else -> "Higher Secondary (11–12)"
        }
    }

    fun resolveGradeBand(
        percentage: Double,
        customBands: List<MpBoardGradeBand> = emptyList()
    ): MpBoardGradeBand {
        val bands = (if (customBands.isNotEmpty()) customBands else DEFAULT_MP_BOARD_BANDS)
            .sortedByDescending { it.minPercent }
        val clamped = percentage.coerceIn(0.0, 100.0)
        return bands.firstOrNull { clamped >= it.minPercent } ?: bands.last()
    }

    fun computeMpBoardGrade(
        percentage: Double,
        customBands: List<MpBoardGradeBand> = emptyList()
    ): String = resolveGradeBand(percentage, customBands).grade

    fun levelToMarks(level: Int, maxMarks: Int): Double {
        val safeMax = maxMarks.coerceAtLeast(1)
        return when (level.coerceIn(0, 4)) {
            4 -> safeMax.toDouble()
            3 -> ((safeMax * 0.75) * 10.0).roundToInt() / 10.0
            2 -> ((safeMax * 0.50) * 10.0).roundToInt() / 10.0
            1 -> ((safeMax * 0.25) * 10.0).roundToInt() / 10.0
            else -> 0.0
        }
    }

    fun marksToLevel(marks: Double, maxMarks: Int): Int {
        if (maxMarks <= 0) return 1
        val pct = (marks.coerceIn(0.0, maxMarks.toDouble()) / maxMarks.toDouble()) * 100.0
        return LearningLevel.fromPercentage(pct).levelNumber
    }

    /**
     * Auto-calculates Total Score, Percentage, MP Board Grade (A+ to E), Overall Learning Level,
     * Achieved vs Non-Achieved LO Codes, and Automatic Remedial Flag for a single student row.
     */
    fun evaluateStudentRow(
        student: Student,
        criteria: List<RubricCriterion>,
        existingScoresByCriterionId: Map<String, StudentCriterionScore>,
        teacherRemark: String = "",
        principalRemark: String = "",
        gradingBands: List<MpBoardGradeBand> = DEFAULT_MP_BOARD_BANDS
    ): StudentRubricRow {
        val scores = criteria.map { c ->
            val existing = existingScoresByCriterionId[c.criterionId]
            if (existing != null && existing.level in 1..4) {
                existing.copy(
                    maxMarks = c.maxMarks,
                    mappedLoCodes = c.mappedLoCodes
                )
            } else {
                StudentCriterionScore(
                    criterionId = c.criterionId,
                    level = 0,
                    marksObtained = 0.0,
                    maxMarks = c.maxMarks,
                    mappedLoCodes = c.mappedLoCodes
                )
            }
        }

        val evaluatedScores = scores.filter { it.level in 1..4 }
        val isEvaluated = evaluatedScores.isNotEmpty()
        val maxTotal = criteria.sumOf { it.maxMarks }.coerceAtLeast(1).toDouble()
        val totalObtained = evaluatedScores.sumOf { it.marksObtained.coerceIn(0.0, it.maxMarks.toDouble()) }
        val pct = if (isEvaluated) {
            ((totalObtained / maxTotal) * 100.0 * 10.0).roundToInt() / 10.0
        } else 0.0

        val grade = if (isEvaluated) computeMpBoardGrade(pct, gradingBands) else "—"
        val level = if (isEvaluated) LearningLevel.fromPercentage(pct) else LearningLevel.LEVEL_1

        // LO Mastery: An LO is achieved if all evaluated criteria mapped to it average >= Level 3 (>= 60%)
        val loLevelBuckets = linkedMapOf<String, MutableList<Int>>()
        evaluatedScores.forEach { score ->
            score.mappedLoCodes.forEach { code ->
                val clean = code.trim().uppercase()
                if (clean.isNotBlank()) {
                    loLevelBuckets.getOrPut(clean) { mutableListOf() }.add(score.level)
                }
            }
        }
        val achieved = mutableListOf<String>()
        val nonAchieved = mutableListOf<String>()
        loLevelBuckets.forEach { (loCode, levels) ->
            val avg = levels.average()
            if (avg >= 2.75) achieved.add(loCode) else nonAchieved.add(loCode)
        }

        val needsRemedial = isEvaluated && (
            level == LearningLevel.LEVEL_1 ||
                grade.equals("D", ignoreCase = true) ||
                grade.equals("E", ignoreCase = true)
            )

        return StudentRubricRow(
            studentId = student.id,
            studentName = student.name,
            scholarNo = student.scholarNo,
            rollNo = student.rollNo,
            criterionScores = scores,
            totalScore = (totalObtained * 10.0).roundToInt() / 10.0,
            maxTotalScore = maxTotal,
            percentage = pct,
            mpBoardGrade = grade,
            overallLevel = level.name,
            achievedLoCodes = achieved.sorted(),
            nonAchievedLoCodes = nonAchieved.sorted(),
            remedialFlagged = needsRemedial,
            teacherRemark = teacherRemark,
            principalRemark = principalRemark,
            evaluated = isEvaluated
        )
    }

    /**
     * Re-computes sheet-level summary counts so Principal & Teacher charts update immediately.
     */
    fun summarizeSheet(
        base: StudentRubricEvaluationDoc,
        rows: List<StudentRubricRow>
    ): StudentRubricEvaluationDoc {
        val evaluated = rows.filter { it.evaluated }
        val avgPct = if (evaluated.isNotEmpty()) {
            (evaluated.map { it.percentage }.average() * 10.0).roundToInt() / 10.0
        } else 0.0
        return base.copy(
            evaluatedCount = evaluated.size,
            totalStudentsCount = rows.size,
            averagePercentage = avgPct,
            remedialCount = evaluated.count { it.remedialFlagged },
            level4Count = evaluated.count { it.overallLevelEnum == LearningLevel.LEVEL_4 },
            level3Count = evaluated.count { it.overallLevelEnum == LearningLevel.LEVEL_3 },
            level2Count = evaluated.count { it.overallLevelEnum == LearningLevel.LEVEL_2 },
            level1Count = evaluated.count { it.overallLevelEnum == LearningLevel.LEVEL_1 },
            studentRows = rows.map { it.toMap() }
        )
    }

    /**
     * Builds live School-Wide / Wing / Class / Subject LO & Learning Level Analytics
     * for both Teacher Class Analytics and Principal Dashboard.
     */
    fun computeSchoolAnalytics(
        sheets: List<StudentRubricEvaluationDoc>,
        allLos: List<LearningOutcomeDoc>,
        wingFilter: String = "All Wings",
        classFilter: String = "All",
        subjectFilter: String = "All",
        assessmentTypeFilter: String = "All"
    ): SchoolRubricAnalyticsSnapshot {
        val filteredSheets = sheets.filter { sheet ->
            val wingOk = wingFilter == "All Wings" || sheet.wing.equals(wingFilter, ignoreCase = true) ||
                wingForClass(sheet.className).equals(wingFilter, ignoreCase = true)
            val classOk = classFilter == "All" || sheet.className.equals(classFilter, ignoreCase = true)
            val subjOk = subjectFilter == "All" || sheet.subject.equals(subjectFilter, ignoreCase = true)
            val typeOk = assessmentTypeFilter == "All" || sheet.assessmentType.equals(assessmentTypeFilter, ignoreCase = true)
            wingOk && classOk && subjOk && typeOk
        }

        val loByCode = allLos.associateBy { it.loCode.trim().uppercase() }

        val levelCounts = LearningLevel.entries.associateWith { 0 }.toMutableMap()
        val gradeOrder = listOf("A+", "A", "B+", "B", "C+", "C", "D", "E")
        val gradeCounts = gradeOrder.associateWith { 0 }.toMutableMap()

        var totalEvalRows = 0
        var sumPct = 0.0

        data class ClassBucket(
            val className: String,
            val section: String,
            var count: Int = 0,
            var sumPct: Double = 0.0,
            var remedial: Int = 0,
            var l4: Int = 0,
            var l3: Int = 0,
            var l2: Int = 0,
            var l1: Int = 0
        )

        data class SubjBucket(
            val subject: String,
            var count: Int = 0,
            var sumPct: Double = 0.0,
            var remedial: Int = 0,
            val grades: MutableMap<String, Int> = gradeOrder.associateWith { 0 }.toMutableMap()
        )

        data class LoBucket(
            val loCode: String,
            var className: String,
            var subject: String,
            var achieved: Int = 0,
            var total: Int = 0,
            val weakStudents: MutableList<WeakLoStudentItem> = mutableListOf()
        )

        val classBuckets = linkedMapOf<String, ClassBucket>()
        val subjBuckets = linkedMapOf<String, SubjBucket>()
        val loBuckets = linkedMapOf<String, LoBucket>()

        filteredSheets.forEach { sheet ->
            val rows = sheet.parsedStudentRows.filter { it.evaluated }
            val classKey = "${sheet.className.trim()}-${sheet.section.trim().uppercase()}"
            val cBucket = classBuckets.getOrPut(classKey) {
                ClassBucket(sheet.className.trim(), sheet.section.trim().uppercase())
            }
            val sBucket = subjBuckets.getOrPut(sheet.subject.trim()) {
                SubjBucket(sheet.subject.trim())
            }

            rows.forEach { row ->
                totalEvalRows++
                sumPct += row.percentage

                val lvl = row.overallLevelEnum
                levelCounts[lvl] = (levelCounts[lvl] ?: 0) + 1

                val grade = row.mpBoardGrade.trim().uppercase()
                if (grade in gradeCounts) {
                    gradeCounts[grade] = (gradeCounts[grade] ?: 0) + 1
                    sBucket.grades[grade] = (sBucket.grades[grade] ?: 0) + 1
                }

                cBucket.count++
                cBucket.sumPct += row.percentage
                if (row.remedialFlagged) cBucket.remedial++
                when (lvl) {
                    LearningLevel.LEVEL_4 -> cBucket.l4++
                    LearningLevel.LEVEL_3 -> cBucket.l3++
                    LearningLevel.LEVEL_2 -> cBucket.l2++
                    LearningLevel.LEVEL_1 -> cBucket.l1++
                }

                sBucket.count++
                sBucket.sumPct += row.percentage
                if (row.remedialFlagged) sBucket.remedial++

                row.achievedLoCodes.forEach { code ->
                    val clean = code.trim().uppercase()
                    val lb = loBuckets.getOrPut(clean) { LoBucket(clean, sheet.className, sheet.subject) }
                    lb.achieved++
                    lb.total++
                }
                row.nonAchievedLoCodes.forEach { code ->
                    val clean = code.trim().uppercase()
                    val lb = loBuckets.getOrPut(clean) { LoBucket(clean, sheet.className, sheet.subject) }
                    lb.total++
                    lb.weakStudents.add(
                        WeakLoStudentItem(
                            studentId = row.studentId,
                            studentName = row.studentName,
                            scholarNo = row.scholarNo,
                            className = sheet.className,
                            section = sheet.section,
                            subject = sheet.subject,
                            overallLevel = lvl,
                            mpBoardGrade = row.mpBoardGrade,
                            teacherRemark = row.teacherRemark
                        )
                    )
                }
            }
        }

        val allLoStats = loBuckets.values
            .filter { it.total > 0 }
            .map { lb ->
                val meta = loByCode[lb.loCode]
                val pct = ((lb.achieved.toDouble() / lb.total.toDouble()) * 100.0 * 10.0).roundToInt() / 10.0
                LoPerformanceStat(
                    loCode = lb.loCode,
                    className = meta?.className?.ifBlank { lb.className } ?: lb.className,
                    subject = meta?.subject?.ifBlank { lb.subject } ?: lb.subject,
                    descriptionEn = meta?.descriptionEn.orEmpty().ifBlank { "Learning Outcome ${lb.loCode}" },
                    descriptionHi = meta?.descriptionHi.orEmpty().ifBlank { "लर्निंग आउटकम ${lb.loCode}" },
                    achievedCount = lb.achieved,
                    totalEvaluated = lb.total,
                    masteryPercent = pct,
                    weakStudents = lb.weakStudents.distinctBy { "${it.studentId}_${it.subject}" }
                )
            }
            .sortedByDescending { it.masteryPercent }

        val top5 = allLoStats.take(5)
        val bottom5 = allLoStats
            .sortedWith(compareBy<LoPerformanceStat> { it.masteryPercent }.thenByDescending { it.weakStudents.size })
            .take(5)

        val remedialByLo = allLoStats
            .filter { it.weakStudents.isNotEmpty() }
            .sortedBy { it.masteryPercent }
            .associate { it.loCode to it.weakStudents }

        val classComparison = classBuckets.values
            .map { b ->
                val avg = if (b.count > 0) ((b.sumPct / b.count) * 10.0).roundToInt() / 10.0 else 0.0
                ClassSectionMasterySummary(
                    className = b.className,
                    section = b.section,
                    classSectionLabel = "${b.className}${b.section}",
                    evaluatedRows = b.count,
                    averagePercent = avg,
                    remedialCount = b.remedial,
                    level4Count = b.l4,
                    level3Count = b.l3,
                    level2Count = b.l2,
                    level1Count = b.l1
                )
            }
            .sortedWith(
                compareBy<ClassSectionMasterySummary> { it.className.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 99 }
                    .thenBy { it.section }
            )

        val subjectPerf = subjBuckets.values
            .map { b ->
                val avg = if (b.count > 0) ((b.sumPct / b.count) * 10.0).roundToInt() / 10.0 else 0.0
                SubjectPerformanceSummary(
                    subject = b.subject,
                    evaluatedRows = b.count,
                    averagePercent = avg,
                    remedialCount = b.remedial,
                    gradeCounts = b.grades.toMap()
                )
            }
            .sortedByDescending { it.averagePercent }

        val overallAvg = if (totalEvalRows > 0) ((sumPct / totalEvalRows) * 10.0).roundToInt() / 10.0 else 0.0

        return SchoolRubricAnalyticsSnapshot(
            totalEvaluatedStudents = totalEvalRows,
            totalSheets = filteredSheets.size,
            submittedSheets = filteredSheets.count { it.statusEnum == RubricEvaluationStatus.SUBMITTED },
            approvedSheets = filteredSheets.count { it.statusEnum == RubricEvaluationStatus.APPROVED },
            returnedSheets = filteredSheets.count { it.statusEnum == RubricEvaluationStatus.RETURNED },
            draftSheets = filteredSheets.count { it.statusEnum == RubricEvaluationStatus.DRAFT },
            overallAveragePercent = overallAvg,
            levelCounts = levelCounts.toMap(),
            gradeCounts = gradeCounts.toMap(),
            classSectionComparison = classComparison,
            subjectPerformance = subjectPerf,
            topPerformingLos = top5,
            bottomNonPerformingLos = bottom5,
            allLoStats = allLoStats,
            remedialByLo = remedialByLo
        )
    }

    /**
     * Compiles an Individual Student Holistic Progress & Rubric Report Card across all subjects + attendance %.
     */
    fun buildStudentHolisticCard(
        student: Student,
        academicYear: String,
        sheets: List<StudentRubricEvaluationDoc>,
        attendanceRecords: List<AttendanceRecord>,
        gradingBands: List<MpBoardGradeBand> = DEFAULT_MP_BOARD_BANDS
    ): StudentHolisticProgressCard {
        val entries = mutableListOf<StudentHolisticSubjectEntry>()
        val teacherNotes = mutableListOf<String>()
        val principalNotes = mutableListOf<String>()

        sheets.filter { sheet ->
            sheet.className.equals(student.className, ignoreCase = true) &&
                sheet.section.equals(student.section, ignoreCase = true)
        }.forEach { sheet ->
            val row = sheet.parsedStudentRows.firstOrNull { it.studentId == student.id && it.evaluated }
                ?: return@forEach
            entries.add(
                StudentHolisticSubjectEntry(
                    subject = sheet.subject,
                    assessmentType = sheet.assessmentTypeEnum,
                    rubricTitle = sheet.rubricTitle.ifBlank { "${sheet.subject} Rubric" },
                    totalScore = row.totalScore,
                    maxTotalScore = row.maxTotalScore,
                    percentage = row.percentage,
                    mpBoardGrade = row.mpBoardGrade,
                    overallLevel = row.overallLevelEnum,
                    achievedLoCodes = row.achievedLoCodes,
                    nonAchievedLoCodes = row.nonAchievedLoCodes,
                    remedialFlagged = row.remedialFlagged,
                    teacherRemark = row.teacherRemark,
                    principalRemark = row.principalRemark.ifBlank { sheet.reviewRemark },
                    status = sheet.statusEnum
                )
            )
            if (row.teacherRemark.isNotBlank()) {
                teacherNotes.add("${sheet.subject}: ${row.teacherRemark}")
            }
            val pNote = row.principalRemark.ifBlank { sheet.reviewRemark }
            if (pNote.isNotBlank()) {
                principalNotes.add("${sheet.subject}: $pNote")
            }
        }

        // Compute attendance % from existing attendance_records
        var presentDays = 0
        var totalDays = 0
        attendanceRecords.forEach { rec ->
            val st = rec.entries[student.id]?.trim()?.uppercase() ?: return@forEach
            totalDays++
            if (st == "PRESENT") presentDays++
        }
        val attPct = if (totalDays > 0) ((presentDays * 100.0 / totalDays) * 10.0).roundToInt() / 10.0 else 0.0

        val avgPct = if (entries.isNotEmpty()) {
            (entries.map { it.percentage }.average() * 10.0).roundToInt() / 10.0
        } else 0.0
        val overallGrade = if (entries.isNotEmpty()) computeMpBoardGrade(avgPct, gradingBands) else "—"
        val overallLevel = if (entries.isNotEmpty()) LearningLevel.fromPercentage(avgPct) else LearningLevel.LEVEL_1

        val achievedAll = entries.flatMap { it.achievedLoCodes }.distinct().sorted()
        val pendingAll = entries.flatMap { it.nonAchievedLoCodes }.distinct().filterNot { it in achievedAll }.sorted()
        val needsRemedial = entries.any { it.remedialFlagged } || overallLevel == LearningLevel.LEVEL_1

        return StudentHolisticProgressCard(
            student = student,
            academicYear = academicYear,
            attendancePercent = attPct,
            presentDays = presentDays,
            totalAttendanceDays = totalDays,
            subjects = entries.sortedBy { it.subject },
            overallAveragePercent = avgPct,
            overallGrade = overallGrade,
            overallLevel = overallLevel,
            totalAchievedLos = achievedAll,
            totalPendingLos = pendingAll,
            needsRemedialSupport = needsRemedial,
            teacherRemarksSummary = teacherNotes.distinct().joinToString(" | ")
                .ifBlank { "नियमित अध्ययन व अभ्यास संतोषजनक है (Consistent effort observed)." },
            principalRemarksSummary = principalNotes.distinct().joinToString(" | ")
                .ifBlank {
                    if (needsRemedial) "दक्षता/उपचारात्मक शिक्षण सत्र में सहभागिता सुनिश्चित करें।"
                    else "उत्कृष्ट प्रगति — आगामी मूल्यांकन हेतु शुभकामनाएँ।"
                }
        )
    }

    /**
     * Pre-loaded editable MP Board / RSKMP Learning Outcomes for Classes 6–8
     * covering Hindi, English, Maths, Science, Social Science, and Sanskrit.
     */
    fun builtInSampleLearningOutcomes(ownerId: String): List<LearningOutcomeDoc> {
        fun lo(code: String, cls: String, subj: String, domain: String, en: String, hi: String) =
            LearningOutcomeDoc(
                id = "sample_lo_${code.lowercase().replace('-', '_')}",
                ownerId = ownerId,
                loCode = code,
                className = cls,
                subject = subj,
                domain = domain,
                descriptionEn = en,
                descriptionHi = hi,
                active = true,
                isBuiltInSample = true
            )

        return listOf(
            // CLASS 6
            lo("HIN-601", "6", "Hindi", "Reading & Comprehension", "Reads prose/poetry with proper intonation and summarizes key ideas", "गद्य एवं पद्य को उचित लय-भाव से पढ़कर मुख्य भाव स्पष्ट करता है"),
            lo("HIN-602", "6", "Hindi", "Grammar & Writing", "Writes structured paragraphs and letters using correct Hindi grammar", "शुद्ध वर्तनी व व्याकरण का प्रयोग करते हुए अनुच्छेद व पत्र लिखता है"),
            lo("ENG-601", "6", "English", "Reading Fluency", "Reads short English stories aloud and answers comprehension questions", "अंग्रेज़ी पाठ का शुद्ध उच्चारण कर बोध प्रश्नों के उत्तर देता है"),
            lo("ENG-602", "6", "English", "Grammar & Composition", "Constructs simple sentences using tenses, nouns, and punctuation", "काल व विराम चिह्नों के सही प्रयोग से सरल अंग्रेज़ी वाक्य बनाता है"),
            lo("MAT-601", "6", "Maths", "Number System & Fractions", "Solves multi-step problems on whole numbers, fractions, and decimals", "पूर्ण संख्याओं, भिन्न एवं दशमलव पर आधारित दैनिक प्रश्न हल करता है"),
            lo("MAT-602", "6", "Maths", "Geometry & Mensuration", "Calculates perimeter and area of basic 2D geometric shapes", "आयत, वर्ग आदि आकृतियों का परिमाप एवं क्षेत्रफल ज्ञात करता है"),
            lo("SCI-605", "6", "Science", "Observation & Inquiry", "Classifies materials, plants, and nutrients based on observable properties", "अवलोकन के आधार पर पदार्थों, पौधों व पोषक तत्वों का वर्गीकरण करता है"),
            lo("SCI-606", "6", "Science", "Practical Activity", "Demonstrates simple electric circuits and separation of mixtures", "सरल विद्युत परिपथ व मिश्रण पृथक्करण प्रयोग का प्रदर्शन करता है"),
            lo("SST-601", "6", "Social Science", "History & Map Skills", "Locates early Indian civilizations and physical features on maps", "मानचित्र पर प्राचीन भारतीय सभ्यताओं व भौगोलिक स्थलों को दर्शाता है"),
            lo("SAN-601", "6", "Sanskrit", "Vocabulary & Shloka", "Recites simple Sanskrit shlokas and uses basic Shabda-Roop correctly", "सरल संस्कृत श्लोकों का शुद्ध वाचन व शब्द-रूप का प्रयोग करता है"),

            // CLASS 7
            lo("HIN-701", "7", "Hindi", "Critical Comprehension", "Identifies idioms, proverbs, and literary themes in Hindi texts", "पाठ में प्रयुक्त मुहावरों, लोकोक्तियों व मुख्य संदेश की पहचान करता है"),
            lo("HIN-702", "7", "Hindi", "Creative Writing", "Composes coherent essays and dialogues in Devanagari script", "देवनागरी लिपि में सुसंगत निबंध व संवाद रचना करता है"),
            lo("ENG-701", "7", "English", "Comprehension & Vocabulary", "Infers word meanings from context and summarizes unseen passages", "अपठित गद्यांश का सार लिखता है व संदर्भ से शब्दार्थ समझता है"),
            lo("ENG-702", "7", "English", "Functional Writing", "Writes formal applications, notices, and descriptive paragraphs", "औपचारिक प्रार्थना-पत्र, सूचना व वर्णनात्मक अनुच्छेद लिखता है"),
            lo("MAT-704", "7", "Maths", "Algebra & Equations", "Formulates and solves simple linear equations in one variable", "एक चर वाले रैखिक समीकरण बनाकर दैनिक जीवन की समस्याएँ हल करता है"),
            lo("MAT-705", "7", "Maths", "Ratio & Percentage", "Applies ratio, proportion, and percentage to profit-loss calculations", "अनुपात, समानुपात व प्रतिशत का लाभ-हानि के प्रश्नों में अनुप्रयोग करता है"),
            lo("SCI-703", "7", "Science", "Life Processes & Heat", "Explains nutrition in plants/animals and modes of heat transfer", "पौधों/जन्तुओं में पोषण एवं ऊष्मा संचरण की विधियों की व्याख्या करता है"),
            lo("SST-701", "7", "Social Science", "Civics & Democracy", "Explains role of state government, equality, and local governance", "राज्य शासन, लोकतंत्र में समानता व स्थानीय स्वशासन की भूमिका बताता है"),
            lo("SAN-701", "7", "Sanskrit", "Translation & Grammar", "Translates simple Hindi sentences into Sanskrit using Lakar forms", "लकार रूपों के प्रयोग से सरल हिन्दी वाक्यों का संस्कृत अनुवाद करता है"),

            // CLASS 8
            lo("HIN-801", "8", "Hindi", "Analytical Reading", "Analyzes character traits, social themes, and poetic devices in Hindi", "पाठ के पात्रों, सामाजिक संदेश एवं अलंकारों का विश्लेषण करता है"),
            lo("ENG-802", "8", "English", "Grammar & Expression", "Uses active/passive voice and reported speech accurately in writing", "एक्टिव-पैसिव वॉइस व डायरेक्ट-इनडायरेक्ट स्पीच का शुद्ध प्रयोग करता है"),
            lo("ENG-803", "8", "English", "Oral & Reading Fluency", "Presents views clearly in English discussions with correct pronunciation", "शुद्ध उच्चारण के साथ अंग्रेज़ी संवाद व मौखिक प्रस्तुति देता है"),
            lo("MAT-801", "8", "Maths", "Algebraic Identities & Mensuration", "Applies algebraic identities and calculates volume/surface area of solids", "बीजीय सर्वसमिकाओं व ठोस आकृतियों के आयतन/पृष्ठीय क्षेत्रफल हल करता है"),
            lo("MAT-802", "8", "Maths", "Data Handling & Graphs", "Interprets pie charts, histograms, and linear graphs accurately", "पाई चार्ट, आयत चित्र एवं रेखीय ग्राफ की सटीक व्याख्या करता है"),
            lo("SCI-804", "8", "Science", "Scientific Application", "Explains force, pressure, light reflection, and crop management practices", "बल, दाब, प्रकाश परावर्तन व आधुनिक फसल प्रबंधन की व्याख्या करता है"),
            lo("SST-802", "8", "Social Science", "Constitution & Modern History", "Explains Indian Constitution fundamental rights and freedom struggle", "भारतीय संविधान के मौलिक अधिकारों व स्वतंत्रता संग्राम को समझाता है"),
            lo("SAN-801", "8", "Sanskrit", "Sandhi & Comprehension", "Identifies basic Sandhi/Samas and comprehends Sanskrit prose passages", "सरल संधि-समास की पहचान कर संस्कृत गद्यांश का अर्थ स्पष्ट करता है")
        )
    }

    /**
     * Pre-loaded editable Analytic Rubrics for Classes 6–8 across all 6 subjects
     * so Teachers and Principals can immediately start evaluating and testing analytics.
     */
    fun builtInSampleRubrics(ownerId: String, academicYear: String = "2026-27"): List<AssessmentRubricDoc> {
        val sampleLos = builtInSampleLearningOutcomes(ownerId)
        val classes = listOf("6", "7", "8")
        val list = mutableListOf<AssessmentRubricDoc>()

        classes.forEach { cls ->
            SUPPORTED_SUBJECTS.forEach { subj ->
                val matchingLos = sampleLos.filter { it.className == cls && it.subject == subj }
                val primaryCode = matchingLos.getOrNull(0)?.loCode ?: "${subj.take(3).uppercase()}-${cls}01"
                val secondaryCode = matchingLos.getOrNull(1)?.loCode ?: primaryCode
                val allCodes = matchingLos.map { it.loCode }.ifEmpty { listOf(primaryCode) }

                val criteria = listOf(
                    RubricCriterion(
                        criterionId = "c_concept",
                        titleEn = "Conceptual Understanding",
                        titleHi = "अवधारणात्मक समझ",
                        maxMarks = 4,
                        weightagePercent = 30,
                        mappedLoCodes = listOf(primaryCode),
                        level4Descriptor = "अवधारणा की गहन एवं सटीक समझ; उदाहरण सहित व्याख्या",
                        level3Descriptor = "मुख्य अवधारणा की स्पष्ट समझ व सही उत्तर",
                        level2Descriptor = "आंशिक समझ; संकेत मिलने पर उत्तर दे पाता है",
                        level1Descriptor = "बुनियादी समझ का अभाव; उपचारात्मक शिक्षण आवश्यक"
                    ),
                    RubricCriterion(
                        criterionId = "c_application",
                        titleEn = "Application & Problem Solving",
                        titleHi = "अनुप्रयोग एवं समस्या समाधान",
                        maxMarks = 4,
                        weightagePercent = 30,
                        mappedLoCodes = listOf(secondaryCode),
                        level4Descriptor = "नई परिस्थितियों में स्वतंत्र व सटीक अनुप्रयोग",
                        level3Descriptor = "मानक प्रश्नों का सही चरणबद्ध समाधान",
                        level2Descriptor = "सरल प्रश्नों में आंशिक सफलता; त्रुटियाँ शेष",
                        level1Descriptor = "बिना सहायता प्रश्न हल करने में कठिनाई"
                    ),
                    RubricCriterion(
                        criterionId = "c_oral_reading",
                        titleEn = "Oral / Reading Fluency & Presentation",
                        titleHi = "मौखिक / पठन प्रवाह एवं प्रस्तुति",
                        maxMarks = 4,
                        weightagePercent = 20,
                        mappedLoCodes = listOf(primaryCode),
                        level4Descriptor = "धाराप्रवाह, आत्मविश्वासपूर्ण एवं शुद्ध प्रस्तुति",
                        level3Descriptor = "स्पष्ट उच्चारण व सुव्यवस्थित लेखन/प्रस्तुति",
                        level2Descriptor = "धीमी गति या मामूली उच्चारण/वर्तनी त्रुटि",
                        level1Descriptor = "पठन/लेखन में झिझक; नियमित अभ्यास आवश्यक"
                    ),
                    RubricCriterion(
                        criterionId = "c_activity",
                        titleEn = "Practical / Activity & Participation",
                        titleHi = "प्रायोगिक / गतिविधि एवं सहभागिता",
                        maxMarks = 4,
                        weightagePercent = 20,
                        mappedLoCodes = allCodes.take(2),
                        level4Descriptor = "सक्रिय नेतृत्व व रचनात्मक गतिविधि पूर्णता",
                        level3Descriptor = "नियमित सहभागिता व निर्धारित कार्य पूर्ण",
                        level2Descriptor = "सीमित सहभागिता; प्रेरणा की आवश्यकता",
                        level1Descriptor = "गतिविधि में निष्क्रिय; व्यक्तिगत ध्यान आवश्यक"
                    )
                )

                val subjHi = SUBJECT_LABELS_HI[subj] ?: subj
                list.add(
                    AssessmentRubricDoc(
                        id = "sample_rubric_${cls}_${subj.lowercase().replace(" ", "_")}",
                        ownerId = ownerId,
                        titleEn = "Class $cls $subj – RSKMP Analytic Rubric",
                        titleHi = "कक्षा $cls $subjHi – MP Board / RSKMP रुब्रिक",
                        academicYear = academicYear,
                        wing = wingForClass(cls),
                        className = cls,
                        subject = subj,
                        assessmentType = MpBoardAssessmentType.PRATIBHA_PARV.name,
                        maxTotalMarks = criteria.sumOf { it.maxMarks },
                        criteria = criteria.map { it.toMap() },
                        mappedLoCodes = allCodes,
                        active = true,
                        isBuiltInSample = true,
                        createdByName = "MP Board / RSKMP Default"
                    )
                )
            }
        }
        return list
    }
}
