package com.example.util

import com.example.data.model.PRATIBHA_PARV_DEFAULT_SUBJECTS_BY_CLASS
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSheetAnalysis
import com.example.data.model.PratibhaParvStudentAnalysis
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.formatPratibhaNumber
import java.util.Locale
import kotlin.math.roundToInt

enum class Prapatra1PaperSize(val labelHi: String, val labelEn: String) {
    A3_LANDSCAPE("A3 Landscape (अनुशंसित)", "A3 Landscape"),
    A4_LANDSCAPE_FIT("A4 Landscape Fit", "A4 Landscape Fit")
}

data class Prapatra1GradeBandSpec(
    val grade: String,
    val rangeLabelHi: String,
    val minPctInclusive: Int,
    val maxPctInclusive: Int
)

data class Prapatra1SubjectColumnSpec(
    val index: Int,
    val canonicalKey: String,
    val defaultLabelHi: String,
    val displayLabelHi: String,
    val maxMarks: Double,
    val canEditMarks: Boolean,
    val isAllocatedToViewer: Boolean,
    val isMaskedForViewer: Boolean,
    val linkedExamId: String?
)

enum class Prapatra1SubjectCellState {
    EMPTY,
    ENTERED,
    ABSENT,
    MASKED
}

data class Prapatra1SubjectCell(
    val subjectKey: String,
    val subjectLabelHi: String,
    val state: Prapatra1SubjectCellState,
    val obtainedMarks: Double?,
    val maxMarks: Double,
    val marksDisplay: String,
    val gradeDisplay: String,
    val roundedPercent: Int?,
    val canClickToEnterMarks: Boolean,
    val linkedExamId: String?
)

data class Prapatra1StudentRow(
    val serialNumber: Int,
    val isPaddingRow: Boolean,
    val studentId: String,
    val scholarNo: String,
    val rollNo: String,
    val studentName: String,
    val fatherName: String,
    val subjectCells: List<Prapatra1SubjectCell>,
    val totalObtained: Double?,
    val effectiveMaxMarks: Double,
    val totalDisplay: String,
    val overallGrade: String,
    val isOverallAbsent: Boolean,
    val isIncomplete: Boolean,
    val isProvisionalTotal: Boolean,
    val enteredPresentCount: Int,
    val absentSubjectCount: Int
)

data class Prapatra1SubjectPrapatra2Row(
    val subjectKey: String,
    val subjectLabelHi: String,
    val maxMarks: Double,
    val gradeCounts: Map<String, Int>,
    val absentCount: Int,
    val incompleteCount: Int,
    val totalCount: Int
) {
    val gradedTotal: Int get() = gradeCounts.values.sum()
}

data class Prapatra1SectionReport(
    val academicSession: String,
    val className: String,
    val sectionName: String,
    val schoolNameHi: String,
    val udiseCode: String,
    val thirdLanguageLabel: String,
    val subjects: List<Prapatra1SubjectColumnSpec>,
    val configuredGrandMaxMarks: Double,
    val rows: List<Prapatra1StudentRow>,
    val gradeCounts: Map<String, Int>,
    val gradedCount: Int,
    val absentCount: Int,
    val incompleteCount: Int,
    val actualStudentCount: Int,
    val padTo30: Boolean,
    val provisionalMode: Boolean,
    val blankRegisterFormat: Boolean,
    val showScholarNo: Boolean,
    val prapatra2SubjectCounts: List<Prapatra1SubjectPrapatra2Row>,
    val isClassTeacherForSection: Boolean,
    val hasSchoolWideAccess: Boolean
)

/**
 * Pure Kotlin Engine for the official MP Pratibha Parv "शैक्षिक मूल्यांकन प्रपत्र-1"
 * (Student-wise Consolidated Marks & Grade Report for Classes 6–8).
 *
 * Reuses live `PratibhaParvSheet`, `PratibhaParvExam`, `Student`, and RBAC `ResolvedExamAccess` data:
 * - Unentered subjects remain blank (never converted to 0).
 * - Absent students show red "Absent" and blank/"—" grade, and are strictly excluded from all A+–E grade counts.
 * - Fixed continuous rounded percentage grading scale (`85 से अधिक` -> A+, `76 - 85` -> A, ..., `<33` -> E).
 * - Supports Provisional partial-subject totals, Blank Register printing, 30-row padding, and Prapatra-2 helper counts.
 */
object PratibhaParvPrapatra1Engine {

    val CLASSES_6_TO_8: List<String> = listOf("6", "7", "8")

    val OFFICIAL_GRADE_BANDS: List<Prapatra1GradeBandSpec> = listOf(
        Prapatra1GradeBandSpec("A+", "85 से अधिक", 86, 100),
        Prapatra1GradeBandSpec("A", "76 - 85", 76, 85),
        Prapatra1GradeBandSpec("B+", "66 - 75", 66, 75),
        Prapatra1GradeBandSpec("B", "56 - 65", 56, 65),
        Prapatra1GradeBandSpec("C+", "51 - 55", 51, 55),
        Prapatra1GradeBandSpec("C", "46 - 50", 46, 50),
        Prapatra1GradeBandSpec("D", "33 - 45", 33, 45),
        Prapatra1GradeBandSpec("E", "33 से कम", 0, 32)
    )

    val OFFICIAL_NOTES: List<String> = listOf(
        "• अधिकतम अंक में से छात्र द्वारा प्राप्त अंकों को भरा जाए।",
        "• अनुपस्थित बच्चों के नाम के समक्ष लाल स्याही से Absent अंकित किया जाए तथा उन्हें किसी भी ग्रेड में न जोड़ा जाए।",
        "• ग्रेडवार बच्चों की संख्या भरें जिसके आधार पर शैक्षिक मूल्यांकन प्रपत्र-2 भरा जाए।"
    )

    const val OFFICIAL_FOOTNOTE_A3 =
        "*इस प्रपत्र को ए-3 साइज में प्रिंट करें। यह प्रपत्र कक्षा-6 से 8 के लिए कक्षावार पृथक-पृथक उपयोग होगा।"

    private data class CanonicalSlot(
        val key: String,
        val defaultHi: String,
        val defaultFullSubject: String,
        val tokens: List<String>
    )

    private val PRAPATRA_1_SLOTS = listOf(
        CanonicalSlot("hindi", "हिन्दी", "हिंदी (Hindi)", listOf("हिन्दी", "हिंदी", "hindi")),
        CanonicalSlot("english", "अंग्रेजी", "अंग्रेज़ी (English)", listOf("अंग्रेजी", "अंग्रेज़ी", "english")),
        CanonicalSlot("third_lang", "संस्कृत", "संस्कृत (Sanskrit)", listOf("संस्कृत", "sanskrit", "उर्दू", "urdu", "मराठी", "marathi")),
        CanonicalSlot("mathematics", "गणित", "गणित (Mathematics)", listOf("गणित", "math", "mathematics")),
        CanonicalSlot("science", "विज्ञान", "विज्ञान (Science)", listOf("विज्ञान", "science")),
        CanonicalSlot("social science", "सामाजिक विज्ञान", "सामाजिक विज्ञान (Social Science)", listOf("सामाजिक", "social"))
    )

    /**
     * Exact continuous integer-rounded percentage grading (`Math.round((obtained / maxMarks) * 100)`),
     * preventing decimal gaps and fixing the printed `76-65` typo to `76-85`.
     */
    fun computeRoundedPercent(obtained: Double, maxMarks: Double): Int {
        if (maxMarks <= 0.0) return 0
        return ((obtained / maxMarks) * 100.0).roundToInt().coerceIn(0, 100)
    }

    fun assignGradeByRoundedPercent(roundedPct: Int): String = when {
        roundedPct > 85 -> "A+"
        roundedPct >= 76 -> "A"
        roundedPct >= 66 -> "B+"
        roundedPct >= 56 -> "B"
        roundedPct >= 51 -> "C+"
        roundedPct >= 46 -> "C"
        roundedPct >= 33 -> "D"
        else -> "E"
    }

    fun assignGrade(obtained: Double, maxMarks: Double): String =
        assignGradeByRoundedPercent(computeRoundedPercent(obtained, maxMarks))

    /**
     * Resolves the 3rd-language label dynamically (defaults to "संस्कृत", switches to Urdu/Marathi
     * if configured in exams/sheets/mappings for this class-section or explicitly passed via [customThirdLanguage]).
     */
    fun resolveThirdLanguageLabel(
        className: String,
        sectionName: String,
        exams: List<PratibhaParvExam>,
        sheets: List<PratibhaParvSheet>,
        teacherMappings: List<TeacherSubjectMapping> = emptyList(),
        customThirdLanguage: String = ""
    ): String {
        val overrideTrimmed = customThirdLanguage.trim()
        if (overrideTrimmed.isNotBlank()) return overrideTrimmed

        val cleanCls = className.trim()
        val cleanSec = sectionName.trim().ifBlank { "A" }
        val candidates = buildList {
            exams.filter {
                it.className.trim().equals(cleanCls, ignoreCase = true) &&
                    it.section.trim().ifBlank { "A" }.equals(cleanSec, ignoreCase = true)
            }.forEach { add(it.subjectName) }
            sheets.filter {
                it.className.trim().equals(cleanCls, ignoreCase = true) &&
                    it.section.trim().ifBlank { "A" }.equals(cleanSec, ignoreCase = true)
            }.forEach { add(it.subjectName) }
            teacherMappings.filter {
                it.active && it.className.trim().equals(cleanCls, ignoreCase = true) &&
                    it.section.trim().ifBlank { "A" }.equals(cleanSec, ignoreCase = true)
            }.forEach { add(it.subjectName) }
        }
        for (raw in candidates) {
            val lower = raw.lowercase(Locale.ROOT)
            when {
                lower.contains("उर्दू") || lower.contains("urdu") -> return "उर्दू"
                lower.contains("मराठी") || lower.contains("marathi") -> return "मराठी"
                lower.contains("संस्कृत") || lower.contains("sanskrit") -> return "संस्कृत"
            }
        }
        return "संस्कृत"
    }

    private fun subjectMatchesSlot(rawSubjectName: String, slot: CanonicalSlot): Boolean {
        val lower = rawSubjectName.trim().lowercase(Locale.ROOT)
        if (lower.isBlank()) return false
        if (slot.key == "science" && (lower.contains("सामाजिक") || lower.contains("social"))) {
            return false
        }
        return slot.tokens.any { tok -> lower.contains(tok.lowercase(Locale.ROOT)) }
    }

    private fun matchesSession(candidateSession: String, targetSession: String): Boolean {
        val cand = candidateSession.trim()
        val target = targetSession.trim()
        if (target.isBlank() || cand.isBlank()) return true
        return cand.equals(target, ignoreCase = true)
    }

    /**
     * Resolves which Classes (among 6, 7, 8) and Sections a user may view/print for Prapatra-1
     * based on live RBAC + Teacher Allocations + User Permissions Overrides.
     */
    fun resolveAccessibleSectionsByClass(
        students: List<Student>,
        settings: SchoolSettings,
        exams: List<PratibhaParvExam>,
        sheets: List<PratibhaParvSheet>,
        resolvedAccess: ResolvedExamAccess?
    ): Map<String, List<String>> {
        val result = LinkedHashMap<String, List<String>>()
        for (cls in CLASSES_6_TO_8) {
            val baseSecs = (
                settings.effectiveSectionsForClass(cls, students) +
                    exams.filter { it.className.trim() == cls }.map { it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT) } +
                    sheets.filter { it.className.trim() == cls }.map { it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
                )
                .map { it.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
                .distinct()
                .sorted()

            val allowedSecs = if (resolvedAccess == null || resolvedAccess.hasSchoolWideAccess) {
                baseSecs.ifEmpty { listOf("A") }
            } else {
                val teacherSecs = resolvedAccess.sectionsForClass(cls)
                if (teacherSecs.isEmpty()) emptyList()
                else (baseSecs.filter { it in teacherSecs } + teacherSecs).distinct().sorted()
            }
            if (allowedSecs.isNotEmpty()) {
                result[cls] = allowedSecs
            }
        }
        return result
    }

    /**
     * Single-source-of-truth dataset calculation helper shared between Prapatra-1 and Prapatra-2
     * so totals, continuous rounded-% grades, Absent exclusion, and RBAC rules never drift.
     */
    fun calculatePrapatra1Dataset(
        academicSession: String,
        className: String,
        sectionName: String,
        schoolNameHi: String,
        udiseCode: String,
        allStudents: List<Student>,
        exams: List<PratibhaParvExam>,
        sheets: List<PratibhaParvSheet>,
        settings: SchoolSettings = SchoolSettings(),
        teacherMappings: List<TeacherSubjectMapping> = emptyList(),
        resolvedAccess: ResolvedExamAccess? = null,
        showScholarNo: Boolean = true,
        padTo30: Boolean = false,
        provisionalMode: Boolean = false,
        blankRegisterFormat: Boolean = false,
        customThirdLanguage: String = "",
        hideUnallocatedSubjectColumnsForSubjectTeacher: Boolean? = null
    ): Prapatra1SectionReport = buildSectionReport(
        academicSession = academicSession,
        className = className,
        sectionName = sectionName,
        schoolNameHi = schoolNameHi,
        udiseCode = udiseCode,
        allStudents = allStudents,
        exams = exams,
        sheets = sheets,
        settings = settings,
        teacherMappings = teacherMappings,
        resolvedAccess = resolvedAccess,
        showScholarNo = showScholarNo,
        padTo30 = padTo30,
        provisionalMode = provisionalMode,
        blankRegisterFormat = blankRegisterFormat,
        customThirdLanguage = customThirdLanguage,
        hideUnallocatedSubjectColumnsForSubjectTeacher = hideUnallocatedSubjectColumnsForSubjectTeacher
    )

    fun buildSectionReport(
        academicSession: String,
        className: String,
        sectionName: String,
        schoolNameHi: String,
        udiseCode: String,
        allStudents: List<Student>,
        exams: List<PratibhaParvExam>,
        sheets: List<PratibhaParvSheet>,
        settings: SchoolSettings = SchoolSettings(),
        teacherMappings: List<TeacherSubjectMapping> = emptyList(),
        resolvedAccess: ResolvedExamAccess? = null,
        showScholarNo: Boolean = true,
        padTo30: Boolean = false,
        provisionalMode: Boolean = false,
        blankRegisterFormat: Boolean = false,
        customThirdLanguage: String = "",
        hideUnallocatedSubjectColumnsForSubjectTeacher: Boolean? = null
    ): Prapatra1SectionReport {
        val cleanClass = className.trim()
        val cleanSection = sectionName.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
        val cleanSession = academicSession.trim().ifBlank { settings.academicSession.ifBlank { "2026-27" } }
        val cleanSchool = schoolNameHi.trim().ifBlank { settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI } }
        val cleanUdise = udiseCode.trim().ifBlank { "23220413604" }

        val hasSchoolWide = resolvedAccess?.hasSchoolWideAccess ?: true
        val isHomeroom = resolvedAccess?.isHomeroomClassTeacher(cleanClass, cleanSection) ?: true
        val hasFullSectionRead = hasSchoolWide || isHomeroom || (resolvedAccess?.canManage == true)

        // If school restricts teachers from viewing other teachers' docs (`!settings.teacherCanViewDocuments`),
        // unallocated columns are masked unless explicitly requested otherwise.
        val maskUnallocated = !hasFullSectionRead && (
            hideUnallocatedSubjectColumnsForSubjectTeacher ?: !settings.teacherCanViewDocuments
            )

        val thirdLangLabel = resolveThirdLanguageLabel(
            className = cleanClass,
            sectionName = cleanSection,
            exams = exams.filter { matchesSession(it.academicSession, cleanSession) },
            sheets = sheets.filter { matchesSession(it.academicSession, cleanSession) },
            teacherMappings = teacherMappings,
            customThirdLanguage = customThirdLanguage
        )

        val sectionExams = exams.filter {
            it.className.trim().equals(cleanClass, ignoreCase = true) &&
                it.section.trim().ifBlank { "A" }.equals(cleanSection, ignoreCase = true) &&
                matchesSession(it.academicSession, cleanSession)
        }
        val sectionSheets = sheets.filter {
            it.className.trim().equals(cleanClass, ignoreCase = true) &&
                it.section.trim().ifBlank { "A" }.equals(cleanSection, ignoreCase = true) &&
                matchesSession(it.academicSession, cleanSession)
        }

        val sectionRoster = allStudents
            .filter {
                it.className.trim().equals(cleanClass, ignoreCase = true) &&
                    it.section.trim().ifBlank { "A" }.equals(cleanSection, ignoreCase = true)
            }
            .sortedWith(
                compareBy<Student> { it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE }
                    .thenBy { it.scholarNo.trim().toIntOrNull() ?: Int.MAX_VALUE }
                    .thenBy { it.name.trim().lowercase(Locale.ROOT) }
            )

        // Analyze each of the 6 official subjects once for the section roster
        val subjectSpecs = mutableListOf<Prapatra1SubjectColumnSpec>()
        val analysisBySlotKey = LinkedHashMap<String, PratibhaParvSheetAnalysis?>()

        PRAPATRA_1_SLOTS.forEachIndexed { idx, slot ->
            val displayLabel = if (slot.key == "third_lang") thirdLangLabel else slot.defaultHi
            val slotTokens = if (slot.key == "third_lang") {
                (slot.tokens + displayLabel.lowercase(Locale.ROOT)).distinct()
            } else {
                slot.tokens
            }
            val effectiveSlot = slot.copy(tokens = slotTokens)

            val matchingExam = sectionExams.firstOrNull { subjectMatchesSlot(it.subjectName, effectiveSlot) }
            val matchingSheet = sectionSheets.firstOrNull {
                (matchingExam != null && it.examId == matchingExam.id) ||
                    subjectMatchesSlot(it.subjectName, effectiveSlot)
            }

            val defaultSubjectNames = PRATIBHA_PARV_DEFAULT_SUBJECTS_BY_CLASS[cleanClass].orEmpty()
            val candidateSubjectName = matchingExam?.subjectName
                ?: matchingSheet?.subjectName
                ?: defaultSubjectNames.firstOrNull { subjectMatchesSlot(it, effectiveSlot) }
                ?: if (slot.key == "third_lang") displayLabel else slot.defaultFullSubject

            val canEditSubject = hasSchoolWide || (
                resolvedAccess?.canEditMarksOrSetup(
                    className = cleanClass,
                    section = cleanSection,
                    subjectName = candidateSubjectName
                ) == true &&
                    (matchingSheet == null || matchingSheet.isEditableByTeacher)
                )

            val isAllocatedToViewer = hasFullSectionRead ||
                (resolvedAccess?.canEditMarksOrSetup(cleanClass, cleanSection, candidateSubjectName) == true)

            val isMasked = maskUnallocated && !isAllocatedToViewer

            val maxMarks = (
                matchingSheet?.effectiveQuestions?.sumOf { it.maxMarks }?.takeIf { it > 0.0 }
                    ?: matchingSheet?.totalMaxMarks?.takeIf { it > 0.0 }
                    ?: matchingExam?.computedMaxMarks?.takeIf { it > 0.0 }
                    ?: matchingExam?.totalMaxMarks?.takeIf { it > 0.0 }
                    ?: 60.0
                )

            val analysis = if (matchingSheet != null && !isMasked && !blankRegisterFormat) {
                PratibhaParvAnalyticsEngine.analyzeSheet(matchingSheet, sectionRoster)
            } else {
                null
            }

            analysisBySlotKey[slot.key] = analysis
            subjectSpecs += Prapatra1SubjectColumnSpec(
                index = idx,
                canonicalKey = slot.key,
                defaultLabelHi = slot.defaultHi,
                displayLabelHi = displayLabel,
                maxMarks = maxMarks,
                canEditMarks = canEditSubject,
                isAllocatedToViewer = isAllocatedToViewer,
                isMaskedForViewer = isMasked,
                linkedExamId = matchingExam?.id ?: matchingSheet?.examId
            )
        }

        // Preserve any historically evaluated student IDs from sheets if missing from master list
        val orderedStudents = sectionRoster.toMutableList()
        val seenIds = sectionRoster.map { it.id }.toMutableSet()
        analysisBySlotKey.values.filterNotNull().forEach { sheetAna ->
            sheetAna.studentRows.forEach { r ->
                if (r.studentId.isNotBlank() && seenIds.add(r.studentId)) {
                    orderedStudents += Student(
                        id = r.studentId,
                        scholarNo = r.rollNo,
                        rollNo = r.rollNo,
                        name = r.studentName,
                        className = cleanClass,
                        section = cleanSection
                    )
                }
            }
        }

        val analysisLookupBySubject: Map<String, Map<String, PratibhaParvStudentAnalysis>> =
            analysisBySlotKey.mapValues { (_, ana) ->
                ana?.studentRows?.associateBy { it.studentId }.orEmpty()
            }

        val gradeCounts = LinkedHashMap<String, Int>().apply {
            OFFICIAL_GRADE_BANDS.forEach { put(it.grade, 0) }
        }
        var gradedCount = 0
        var absentCount = 0
        var incompleteCount = 0

        // Prapatra-2 Subject-wise grade counters
        val prapatra2GradeMaps = subjectSpecs.associate { spec ->
            spec.canonicalKey to LinkedHashMap<String, Int>().apply {
                OFFICIAL_GRADE_BANDS.forEach { put(it.grade, 0) }
            }
        }
        val prapatra2AbsentCounts = subjectSpecs.associate { it.canonicalKey to 0 }.toMutableMap()
        val prapatra2IncompleteCounts = subjectSpecs.associate { it.canonicalKey to 0 }.toMutableMap()

        val studentRows = orderedStudents.mapIndexed { idx, stu ->
            var presentEnteredCount = 0
            var absentSubjectCount = 0
            var presentMarksSum = 0.0
            var presentMaxSum = 0.0

            val cells = subjectSpecs.map { spec ->
                if (blankRegisterFormat) {
                    Prapatra1SubjectCell(
                        subjectKey = spec.canonicalKey,
                        subjectLabelHi = spec.displayLabelHi,
                        state = Prapatra1SubjectCellState.EMPTY,
                        obtainedMarks = null,
                        maxMarks = spec.maxMarks,
                        marksDisplay = "",
                        gradeDisplay = "",
                        roundedPercent = null,
                        canClickToEnterMarks = spec.canEditMarks,
                        linkedExamId = spec.linkedExamId
                    )
                } else if (spec.isMaskedForViewer) {
                    Prapatra1SubjectCell(
                        subjectKey = spec.canonicalKey,
                        subjectLabelHi = spec.displayLabelHi,
                        state = Prapatra1SubjectCellState.MASKED,
                        obtainedMarks = null,
                        maxMarks = spec.maxMarks,
                        marksDisplay = "—",
                        gradeDisplay = "—",
                        roundedPercent = null,
                        canClickToEnterMarks = false,
                        linkedExamId = null
                    )
                } else {
                    val stuAnalysis = analysisLookupBySubject[spec.canonicalKey]?.get(stu.id)
                    when {
                        stuAnalysis == null -> {
                            prapatra2IncompleteCounts[spec.canonicalKey] =
                                (prapatra2IncompleteCounts[spec.canonicalKey] ?: 0) + 1
                            Prapatra1SubjectCell(
                                subjectKey = spec.canonicalKey,
                                subjectLabelHi = spec.displayLabelHi,
                                state = Prapatra1SubjectCellState.EMPTY,
                                obtainedMarks = null,
                                maxMarks = spec.maxMarks,
                                marksDisplay = "",
                                gradeDisplay = "",
                                roundedPercent = null,
                                canClickToEnterMarks = spec.canEditMarks,
                                linkedExamId = spec.linkedExamId
                            )
                        }
                        stuAnalysis.isAbsent -> {
                            absentSubjectCount++
                            prapatra2AbsentCounts[spec.canonicalKey] =
                                (prapatra2AbsentCounts[spec.canonicalKey] ?: 0) + 1
                            Prapatra1SubjectCell(
                                subjectKey = spec.canonicalKey,
                                subjectLabelHi = spec.displayLabelHi,
                                state = Prapatra1SubjectCellState.ABSENT,
                                obtainedMarks = null,
                                maxMarks = spec.maxMarks,
                                marksDisplay = "Absent",
                                gradeDisplay = "—",
                                roundedPercent = null,
                                canClickToEnterMarks = false,
                                linkedExamId = spec.linkedExamId
                            )
                        }
                        stuAnalysis.enteredQuestionsCount > 0 -> {
                            val subMax = stuAnalysis.maxMarks.takeIf { it > 0.0 } ?: spec.maxMarks
                            val obtained = stuAnalysis.totalObtained.coerceIn(0.0, subMax)
                            val pct = computeRoundedPercent(obtained, subMax)
                            val grade = assignGradeByRoundedPercent(pct)
                            presentEnteredCount++
                            presentMarksSum += obtained
                            presentMaxSum += subMax
                            val p2Map = prapatra2GradeMaps[spec.canonicalKey]
                            if (p2Map != null && grade in p2Map) {
                                p2Map[grade] = (p2Map[grade] ?: 0) + 1
                            }
                            Prapatra1SubjectCell(
                                subjectKey = spec.canonicalKey,
                                subjectLabelHi = spec.displayLabelHi,
                                state = Prapatra1SubjectCellState.ENTERED,
                                obtainedMarks = obtained,
                                maxMarks = subMax,
                                marksDisplay = formatPratibhaNumber(obtained),
                                gradeDisplay = grade,
                                roundedPercent = pct,
                                canClickToEnterMarks = false,
                                linkedExamId = spec.linkedExamId
                            )
                        }
                        else -> {
                            prapatra2IncompleteCounts[spec.canonicalKey] =
                                (prapatra2IncompleteCounts[spec.canonicalKey] ?: 0) + 1
                            Prapatra1SubjectCell(
                                subjectKey = spec.canonicalKey,
                                subjectLabelHi = spec.displayLabelHi,
                                state = Prapatra1SubjectCellState.EMPTY,
                                obtainedMarks = null,
                                maxMarks = spec.maxMarks,
                                marksDisplay = "",
                                gradeDisplay = "",
                                roundedPercent = null,
                                canClickToEnterMarks = spec.canEditMarks,
                                linkedExamId = spec.linkedExamId
                            )
                        }
                    }
                }
            }

            val totalConfiguredMax = subjectSpecs.sumOf { it.maxMarks }.coerceAtLeast(1.0)
            val allSixPresent = presentEnteredCount == 6 && absentSubjectCount == 0
            val treatAsOverallAbsent = !blankRegisterFormat && absentSubjectCount > 0 && (
                presentEnteredCount == 0 ||
                    (!provisionalMode && (presentEnteredCount + absentSubjectCount == 6))
                )
            val canComputeProvisional = !blankRegisterFormat && !treatAsOverallAbsent &&
                provisionalMode && presentEnteredCount > 0 && presentMaxSum > 0.0

            val totalObtained: Double?
            val effectiveMax: Double
            val totalDisplay: String
            val overallGrade: String
            val isProvisional: Boolean
            val isIncompleteRow: Boolean

            when {
                blankRegisterFormat -> {
                    totalObtained = null
                    effectiveMax = totalConfiguredMax
                    totalDisplay = ""
                    overallGrade = ""
                    isProvisional = false
                    isIncompleteRow = false
                }
                allSixPresent -> {
                    val roundedTotal = (presentMarksSum * 100.0).roundToInt() / 100.0
                    totalObtained = roundedTotal
                    effectiveMax = presentMaxSum.coerceAtLeast(1.0)
                    totalDisplay = formatPratibhaNumber(roundedTotal)
                    overallGrade = assignGrade(roundedTotal, effectiveMax)
                    isProvisional = false
                    isIncompleteRow = false
                    gradedCount++
                    if (overallGrade in gradeCounts) {
                        gradeCounts[overallGrade] = (gradeCounts[overallGrade] ?: 0) + 1
                    }
                }
                treatAsOverallAbsent -> {
                    totalObtained = null
                    effectiveMax = totalConfiguredMax
                    totalDisplay = "Absent"
                    overallGrade = "—"
                    isProvisional = false
                    isIncompleteRow = false
                    absentCount++
                }
                canComputeProvisional -> {
                    val roundedTotal = (presentMarksSum * 100.0).roundToInt() / 100.0
                    totalObtained = roundedTotal
                    effectiveMax = presentMaxSum.coerceAtLeast(1.0)
                    totalDisplay = formatPratibhaNumber(roundedTotal)
                    overallGrade = assignGrade(roundedTotal, effectiveMax)
                    isProvisional = true
                    isIncompleteRow = false
                    gradedCount++
                    if (overallGrade in gradeCounts) {
                        gradeCounts[overallGrade] = (gradeCounts[overallGrade] ?: 0) + 1
                    }
                }
                else -> {
                    totalObtained = null
                    effectiveMax = totalConfiguredMax
                    totalDisplay = "—"
                    overallGrade = "—"
                    isProvisional = false
                    isIncompleteRow = true
                    incompleteCount++
                }
            }

            Prapatra1StudentRow(
                serialNumber = idx + 1,
                isPaddingRow = false,
                studentId = stu.id,
                scholarNo = stu.scholarNo.trim(),
                rollNo = stu.rollNo.trim(),
                studentName = stu.name.trim(),
                fatherName = stu.fatherName.trim(),
                subjectCells = cells,
                totalObtained = totalObtained,
                effectiveMaxMarks = effectiveMax,
                totalDisplay = totalDisplay,
                overallGrade = overallGrade,
                isOverallAbsent = treatAsOverallAbsent,
                isIncomplete = isIncompleteRow,
                isProvisionalTotal = isProvisional,
                enteredPresentCount = presentEnteredCount,
                absentSubjectCount = absentSubjectCount
            )
        }.toMutableList()

        // Optional pad to minimum 30 rows for manual/blank register printing
        if (padTo30 && studentRows.size < 30) {
            val startIdx = studentRows.size + 1
            for (serial in startIdx..30) {
                studentRows += Prapatra1StudentRow(
                    serialNumber = serial,
                    isPaddingRow = true,
                    studentId = "",
                    scholarNo = "",
                    rollNo = "",
                    studentName = "",
                    fatherName = "",
                    subjectCells = subjectSpecs.map { spec ->
                        Prapatra1SubjectCell(
                            subjectKey = spec.canonicalKey,
                            subjectLabelHi = spec.displayLabelHi,
                            state = Prapatra1SubjectCellState.EMPTY,
                            obtainedMarks = null,
                            maxMarks = spec.maxMarks,
                            marksDisplay = "",
                            gradeDisplay = "",
                            roundedPercent = null,
                            canClickToEnterMarks = false,
                            linkedExamId = null
                        )
                    },
                    totalObtained = null,
                    effectiveMaxMarks = subjectSpecs.sumOf { it.maxMarks },
                    totalDisplay = "",
                    overallGrade = "",
                    isOverallAbsent = false,
                    isIncomplete = false,
                    isProvisionalTotal = false,
                    enteredPresentCount = 0,
                    absentSubjectCount = 0
                )
            }
        }

        val prapatra2Rows = subjectSpecs.map { spec ->
            Prapatra1SubjectPrapatra2Row(
                subjectKey = spec.canonicalKey,
                subjectLabelHi = spec.displayLabelHi,
                maxMarks = spec.maxMarks,
                gradeCounts = prapatra2GradeMaps[spec.canonicalKey].orEmpty(),
                absentCount = prapatra2AbsentCounts[spec.canonicalKey] ?: 0,
                incompleteCount = prapatra2IncompleteCounts[spec.canonicalKey] ?: 0,
                totalCount = orderedStudents.size
            )
        }

        return Prapatra1SectionReport(
            academicSession = cleanSession,
            className = cleanClass,
            sectionName = cleanSection,
            schoolNameHi = cleanSchool,
            udiseCode = cleanUdise,
            thirdLanguageLabel = thirdLangLabel,
            subjects = subjectSpecs,
            configuredGrandMaxMarks = subjectSpecs.sumOf { it.maxMarks },
            rows = studentRows,
            gradeCounts = gradeCounts,
            gradedCount = gradedCount,
            absentCount = absentCount,
            incompleteCount = incompleteCount,
            actualStudentCount = orderedStudents.size,
            padTo30 = padTo30,
            provisionalMode = provisionalMode,
            blankRegisterFormat = blankRegisterFormat,
            showScholarNo = showScholarNo,
            prapatra2SubjectCounts = prapatra2Rows,
            isClassTeacherForSection = isHomeroom,
            hasSchoolWideAccess = hasSchoolWide
        )
    }
}
