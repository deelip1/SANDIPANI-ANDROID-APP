package com.example.util

import com.example.data.model.PratibhaParvGradeBand
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.Student
import java.util.Locale

val PRATIBHA_SCHOOL_SUMMARY_CLASSES: List<String> = listOf("4", "5", "6", "7", "8")

val PRATIBHA_GRADE_ORDER: List<String> = listOf("A+", "A", "B+", "B", "C+", "C", "D", "E")

data class PratibhaOfficialSubjectSpec(
    val canonicalHi: String,
    val matchTokens: List<String>
)

val PRATIBHA_CLASS_4_5_SUBJECTS: List<PratibhaOfficialSubjectSpec> = listOf(
    PratibhaOfficialSubjectSpec("हिंदी", listOf("हिंदी", "हिन्दी", "hindi")),
    PratibhaOfficialSubjectSpec("अंग्रेज़ी", listOf("अंग्रेज़ी", "अंग्रेजी", "english")),
    PratibhaOfficialSubjectSpec("गणित", listOf("गणित", "math", "mathematics")),
    PratibhaOfficialSubjectSpec("पर्यावरण अध्ययन", listOf("पर्यावरण", "evs", "environmental"))
)

val PRATIBHA_CLASS_6_8_SUBJECTS: List<PratibhaOfficialSubjectSpec> = listOf(
    PratibhaOfficialSubjectSpec("हिंदी", listOf("हिंदी", "हिन्दी", "hindi")),
    PratibhaOfficialSubjectSpec("अंग्रेज़ी", listOf("अंग्रेज़ी", "अंग्रेजी", "english")),
    PratibhaOfficialSubjectSpec("गणित", listOf("गणित", "math", "mathematics")),
    PratibhaOfficialSubjectSpec("विज्ञान", listOf("विज्ञान", "science")),
    PratibhaOfficialSubjectSpec("सामाजिक विज्ञान", listOf("सामाजिक", "social")),
    PratibhaOfficialSubjectSpec("संस्कृत", listOf("संस्कृत", "sanskrit"))
)

data class PratibhaGradeCountsRow(
    val gradeCounts: Map<String, Int> = PRATIBHA_GRADE_ORDER.associateWith { 0 },
    val absentCount: Int = 0
) {
    fun countFor(grade: String): Int = gradeCounts[grade] ?: 0
    val gradedTotal: Int get() = PRATIBHA_GRADE_ORDER.sumOf { gradeCounts[it] ?: 0 }
    val totalPresentAndAbsent: Int get() = gradedTotal + absentCount
}

data class ClassSubjectGradeSummaryRow(
    val className: String,
    val subjectHi: String,
    val enrolledCount: Int,
    val counts: PratibhaGradeCountsRow,
    val hasSheetData: Boolean
) {
    val rowTotalSum: Int get() = counts.totalPresentAndAbsent
}

data class CumulativeClassGradeSummaryRow(
    val className: String,
    val enrolledCount: Int,
    val counts: PratibhaGradeCountsRow,
    val hasData: Boolean
)

data class CumulativeGradingBandSpec(
    val grade: String,
    val percentLabelHi: String,
    val class45RangeLabel: String,
    val class45Min: Double,
    val class45Max: Double,
    val class68RangeLabel: String,
    val class68Min: Double,
    val class68Max: Double
)

data class PratibhaSchoolGradeSummaryReport(
    val classSubjectRows: List<ClassSubjectGradeSummaryRow>,
    val cumulativeRows: List<CumulativeClassGradeSummaryRow>,
    val cumulativeTotalRow: CumulativeClassGradeSummaryRow,
    val gradingStructure: List<CumulativeGradingBandSpec>
)

/**
 * Pure Kotlin Engine producing both official MP Sandipani Vidyalaya Pratibha Parv 2026
 * Principal Grade Summary formats for Classes 4–8:
 *  1. "प्रतिभा पर्व 2026 : विद्यालय का कक्षावार–विषयवार ग्रेड सारांश"
 *  2. "प्रतिभा पर्व 2026 : विद्यालय का संचयी ग्रेड सारांश" (with exact 240-mark & 360-mark scales)
 */
object PratibhaParvSchoolGradeSummaryEngine {

    private const val EPS = 0.001

    /**
     * Exact official grading structure from Section ख ("ग्रेडिंग संरचना — कक्षा 4–8"):
     * - Class 4–5: 4 subjects × 60 = 240 marks
     * - Class 6–8: 6 subjects × 60 = 360 marks
     */
    val OFFICIAL_CUMULATIVE_BANDS: List<CumulativeGradingBandSpec> = listOf(
        CumulativeGradingBandSpec("A+", "85% से अधिक", "205 – 240", 205.0, 240.0, "307 – 360", 307.0, 360.0),
        CumulativeGradingBandSpec("A", "76% – 85%", "183 – 204", 183.0, 204.0, "274 – 306", 274.0, 306.0),
        CumulativeGradingBandSpec("B+", "66% – 75%", "159 – 182", 159.0, 182.0, "238 – 273", 238.0, 273.0),
        CumulativeGradingBandSpec("B", "56% – 65%", "135 – 158", 135.0, 158.0, "202 – 237", 202.0, 237.0),
        CumulativeGradingBandSpec("C+", "51% – 55%", "123 – 134", 123.0, 134.0, "184 – 201", 184.0, 201.0),
        CumulativeGradingBandSpec("C", "46% – 50%", "111 – 122", 111.0, 122.0, "166 – 183", 166.0, 183.0),
        CumulativeGradingBandSpec("D", "33% – 45%", "80 – 110", 80.0, 110.0, "119 – 165", 119.0, 165.0),
        CumulativeGradingBandSpec("E", "33% से कम", "0 – 79", 0.0, 79.0, "0 – 118", 0.0, 118.0)
    )

    fun subjectsForClass(className: String): List<PratibhaOfficialSubjectSpec> =
        if (className.trim() in setOf("4", "5")) PRATIBHA_CLASS_4_5_SUBJECTS else PRATIBHA_CLASS_6_8_SUBJECTS

    fun matchesOfficialSubject(rawSubjectName: String, spec: PratibhaOfficialSubjectSpec): Boolean {
        val norm = rawSubjectName.trim().lowercase(Locale.ROOT)
        if (norm.isBlank()) return false
        // Guard against "सामाजिक विज्ञान" matching "विज्ञान"
        if (spec.canonicalHi == "विज्ञान" && (norm.contains("सामाजिक") || norm.contains("social"))) {
            return false
        }
        return spec.matchTokens.any { token -> norm.contains(token.lowercase(Locale.ROOT)) }
    }

    fun assignCumulativeGrade(
        className: String,
        totalObtained: Double,
        totalMaxMarks: Double
    ): String {
        val isPrimary45 = className.trim() in setOf("4", "5")
        val officialMax = if (isPrimary45) 240.0 else 360.0
        // If totalMaxMarks matches official 240/360 scheme, apply exact official mark bands directly
        if (kotlin.math.abs(totalMaxMarks - officialMax) < 1.0) {
            val match = OFFICIAL_CUMULATIVE_BANDS.firstOrNull { band ->
                val minM = if (isPrimary45) band.class45Min else band.class68Min
                totalObtained + EPS >= minM
            }
            if (match != null) return match.grade
        }
        // Fallback for partial/custom max marks: scale proportionally to official percentage cutoffs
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

    fun buildReport(
        allStudents: List<Student>,
        sheets: List<PratibhaParvSheet>
    ): PratibhaSchoolGradeSummaryReport {
        val studentsByClass = allStudents
            .filter { it.className.trim() in PRATIBHA_SCHOOL_SUMMARY_CLASSES }
            .groupBy { it.className.trim() }

        val classSubjectRows = mutableListOf<ClassSubjectGradeSummaryRow>()
        val cumulativeRows = mutableListOf<CumulativeClassGradeSummaryRow>()

        for (cls in PRATIBHA_SCHOOL_SUMMARY_CLASSES) {
            val classStudents = studentsByClass[cls].orEmpty()
            val classSheets = sheets.filter { it.className.trim() == cls }
            val specs = subjectsForClass(cls)

            // 1. Format 1: Class-Subject Grade Summary
            for (spec in specs) {
                val matchingSheets = classSheets.filter { matchesOfficialSubject(it.subjectName, spec) }
                val gradeMap = PRATIBHA_GRADE_ORDER.associateWith { 0 }.toMutableMap()
                var absentCount = 0
                var hasData = false
                val processedStudentIds = mutableSetOf<String>()

                for (sheet in matchingSheets) {
                    val secRoster = classStudents.filter {
                        it.section.trim().equals(sheet.section.trim(), ignoreCase = true)
                    }
                    val analysis = PratibhaParvAnalyticsEngine.analyzeSheet(sheet, secRoster)
                    for (row in analysis.studentRows) {
                        if (!processedStudentIds.add(row.studentId)) continue
                        if (row.isAbsent) {
                            absentCount++
                            hasData = true
                        } else if (row.enteredQuestionsCount > 0) {
                            val resolvedGrade = if (row.grade in gradeMap) {
                                row.grade
                            } else {
                                assignCumulativeGrade(cls, row.totalObtained, row.maxMarks)
                            }
                            if (resolvedGrade in gradeMap) {
                                gradeMap[resolvedGrade] = (gradeMap[resolvedGrade] ?: 0) + 1
                                hasData = true
                            }
                        }
                    }
                }

                val enrolledForRow = maxOf(classStudents.size, processedStudentIds.size)
                classSubjectRows += ClassSubjectGradeSummaryRow(
                    className = cls,
                    subjectHi = spec.canonicalHi,
                    enrolledCount = enrolledForRow,
                    counts = PratibhaGradeCountsRow(gradeCounts = gradeMap, absentCount = absentCount),
                    hasSheetData = hasData
                )
            }

            // 2. Format 2: Cumulative Class Grade Summary (sum across subjects per student)
            val cumulativeGradeMap = PRATIBHA_GRADE_ORDER.associateWith { 0 }.toMutableMap()
            var cumulativeAbsent = 0
            var cumulativeHasData = false

            // Gather per-student totals across all canonical subjects for this class
            val studentObtainedSum = mutableMapOf<String, Double>()
            val studentMaxSum = mutableMapOf<String, Double>()
            val studentPresentSubjects = mutableMapOf<String, Int>()
            val studentAbsentSubjects = mutableMapOf<String, Int>()
            val allKnownStudentIds = classStudents.map { it.id }.toMutableSet()

            for (spec in specs) {
                val matchingSheets = classSheets.filter { matchesOfficialSubject(it.subjectName, spec) }
                val seenInSubject = mutableSetOf<String>()
                for (sheet in matchingSheets) {
                    val secRoster = classStudents.filter {
                        it.section.trim().equals(sheet.section.trim(), ignoreCase = true)
                    }
                    val analysis = PratibhaParvAnalyticsEngine.analyzeSheet(sheet, secRoster)
                    for (row in analysis.studentRows) {
                        if (!seenInSubject.add(row.studentId)) continue
                        allKnownStudentIds.add(row.studentId)
                        if (row.isAbsent) {
                            studentAbsentSubjects[row.studentId] = (studentAbsentSubjects[row.studentId] ?: 0) + 1
                        } else if (row.enteredQuestionsCount > 0) {
                            studentObtainedSum[row.studentId] = (studentObtainedSum[row.studentId] ?: 0.0) + row.totalObtained
                            studentMaxSum[row.studentId] = (studentMaxSum[row.studentId] ?: 0.0) + row.maxMarks
                            studentPresentSubjects[row.studentId] = (studentPresentSubjects[row.studentId] ?: 0) + 1
                        }
                    }
                }
            }

            for (sid in allKnownStudentIds) {
                val presentCnt = studentPresentSubjects[sid] ?: 0
                val absentCnt = studentAbsentSubjects[sid] ?: 0
                if (presentCnt == 0 && absentCnt > 0) {
                    cumulativeAbsent++
                    cumulativeHasData = true
                } else if (presentCnt > 0) {
                    val obtained = studentObtainedSum[sid] ?: 0.0
                    val maxTotal = studentMaxSum[sid] ?: (if (cls in setOf("4", "5")) 240.0 else 360.0)
                    val grade = assignCumulativeGrade(cls, obtained, maxTotal)
                    if (grade in cumulativeGradeMap) {
                        cumulativeGradeMap[grade] = (cumulativeGradeMap[grade] ?: 0) + 1
                    }
                    cumulativeHasData = true
                }
            }

            cumulativeRows += CumulativeClassGradeSummaryRow(
                className = cls,
                enrolledCount = allKnownStudentIds.size,
                counts = PratibhaGradeCountsRow(gradeCounts = cumulativeGradeMap, absentCount = cumulativeAbsent),
                hasData = cumulativeHasData
            )
        }

        val grandGrades = PRATIBHA_GRADE_ORDER.associateWith { g ->
            cumulativeRows.sumOf { it.counts.countFor(g) }
        }
        val grandTotalRow = CumulativeClassGradeSummaryRow(
            className = "कुल",
            enrolledCount = cumulativeRows.sumOf { it.enrolledCount },
            counts = PratibhaGradeCountsRow(
                gradeCounts = grandGrades,
                absentCount = cumulativeRows.sumOf { it.counts.absentCount }
            ),
            hasData = cumulativeRows.any { it.hasData }
        )

        return PratibhaSchoolGradeSummaryReport(
            classSubjectRows = classSubjectRows,
            cumulativeRows = cumulativeRows,
            cumulativeTotalRow = grandTotalRow,
            gradingStructure = OFFICIAL_CUMULATIVE_BANDS
        )
    }
}
