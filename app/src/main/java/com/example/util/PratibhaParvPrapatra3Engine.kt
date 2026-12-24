package com.example.util

import com.example.data.model.PRATIBHA_PARV_DEFAULT_SUBJECTS_BY_CLASS
import com.example.data.model.PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSnapshot
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.data.model.formatPratibhaNumber
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class Prapatra3ViewMode(val labelHi: String) {
    COMBINED_FULL("समेकित पूर्ण पैक (A+B+C)"),
    TABLE_A_QUESTIONS("तालिका (अ) प्रश्नवार"),
    TABLE_B_LOS("तालिका (ब) LO वार"),
    TABLE_C_MATRIX("तालिका (स) विद्यार्थी ग्रिड")
}

enum class Prapatra3PaperSize(val labelHi: String) {
    A4_LANDSCAPE("A4 Landscape"),
    A3_LANDSCAPE("A3 Landscape (बड़ा ग्रिड)")
}

enum class Prapatra3DifficultyLevel(val labelHi: String, val priorityHi: String) {
    HARD("कठिन क्षेत्र (Hard Spot)", "तत्काल निदानात्मक (High)"),
    MODERATE("मध्यम (Moderate)", "अभ्यास आवश्यक (Medium)"),
    EASY("दक्ष (Mastered)", "उत्कृष्ट (Low)"),
    NO_DATA("प्रविष्टि शेष", "अपूर्ण")
}

enum class Prapatra3EmptyState {
    READY,
    NO_ALLOCATIONS,
    NO_BLUEPRINT,
    NO_MARKS_ENTERED
}

enum class Prapatra3SyncTarget {
    MARKS_ENTRY,
    CONFIG_OR_LO_SETUP
}

data class Prapatra3SyncIssue(
    val messageHi: String,
    val className: String,
    val sectionName: String,
    val subjectLabelHi: String,
    val examId: String?,
    val target: Prapatra3SyncTarget
)

data class Prapatra3WeakStudentItem(
    val studentId: String,
    val scholarNo: String,
    val rollNo: String,
    val studentName: String,
    val fatherName: String,
    val className: String,
    val sectionName: String,
    val obtainedMarks: Double?,
    val maxMarks: Double,
    val isUnattempted: Boolean,
    val questionNo: Int,
    val loCode: String
)

data class Prapatra3QuestionRow(
    val questionNo: Int,
    val questionType: String,
    val questionText: String,
    val chapterOrTopic: String,
    val loCode: String,
    val loDescription: String,
    val maxMarks: Double,
    val presentWithEntryCount: Int,
    val fullCount: Int,
    val partialCount: Int,
    val zeroCount: Int,
    val unattemptedCount: Int,
    val totalMarksObtained: Double,
    val avgMarks: Double,
    val masteryPct: Int,
    val fullPct: Int,
    val partialPct: Int,
    val zeroPct: Int,
    val difficultyLevel: Prapatra3DifficultyLevel,
    val weakStudents: List<PratibhaParvWeakDummyPlaceholder> = emptyList(),
    val weakStudentsList: List<Prapatra3WeakStudentItem> = emptyList()
) {
    val isHardSpot: Boolean get() = difficultyLevel == Prapatra3DifficultyLevel.HARD
    fun toSnapshotMap(): Map<String, Any> = mapOf(
        "questionNo" to questionNo,
        "loCode" to loCode,
        "maxMarks" to maxMarks,
        "presentWithEntryCount" to presentWithEntryCount,
        "fullCount" to fullCount,
        "partialCount" to partialCount,
        "zeroCount" to zeroCount,
        "unattemptedCount" to unattemptedCount,
        "masteryPct" to masteryPct,
        "difficulty" to difficultyLevel.name
    )
}

// Placeholder intentionally empty; kept unused compatibility-free
typealias PratibhaParvWeakDummyPlaceholder = Prapatra3WeakStudentItem

data class Prapatra3LoRow(
    val loCode: String,
    val loDescription: String,
    val isUntaggedFallback: Boolean,
    val questionNumbers: List<Int>,
    val questionNumbersLabel: String,
    val totalMaxMarks: Double,
    val presentDenominatorResponses: Int,
    val totalObtainedMarks: Double,
    val totalPossibleMarks: Double,
    val loMasteryPct: Int,
    val difficultyLevel: Prapatra3DifficultyLevel,
    val weakStudents: List<Prapatra3WeakStudentItem>
) {
    val weakStudentCount: Int get() = weakStudents.map { it.studentId }.distinct().size
    fun toSnapshotMap(): Map<String, Any> = mapOf(
        "loCode" to loCode,
        "loDescription" to loDescription,
        "questionNumbers" to questionNumbersLabel,
        "totalMaxMarks" to totalMaxMarks,
        "loMasteryPct" to loMasteryPct,
        "difficulty" to difficultyLevel.name,
        "weakStudentCount" to weakStudentCount
    )
}

data class Prapatra3StudentMatrixRow(
    val serialNo: Int,
    val studentId: String,
    val scholarNo: String,
    val rollNo: String,
    val studentName: String,
    val fatherName: String,
    val className: String,
    val sectionName: String,
    val isAbsent: Boolean,
    val cellDisplays: Map<Int, String>,
    val cellLevels: Map<Int, Int>, // 2 = full, 1 = partial, 0 = zero, -1 = unattempted/absent
    val itemwiseTotal: Double?,
    val totalDisplay: String,
    val overallGrade: String,
    val prapatra1Reconciled: Boolean
)

data class Prapatra3Report(
    val academicSession: String,
    val schoolNameHi: String,
    val udiseCode: String,
    val className: String,
    val sectionIds: List<String>,
    val sectionLabel: String,
    val subjectKey: String,
    val subjectName: String,
    val primaryExamId: String?,
    val copiedFromSourceLabel: String,
    val enrolledCount: Int,
    val presentCount: Int,
    val absentCount: Int,
    val questionCount: Int,
    val totalMaxMarks: Double,
    val overallMasteryPct: Int,
    val hardThresholdPct: Int,
    val masteredThresholdPct: Int,
    val hasAnyMultiMarkQuestions: Boolean,
    val hasBlueprintMismatch: Boolean,
    val blueprintMismatchDetails: String,
    val usingLoAggregationFallback: Boolean,
    val reconciledWithPrapatra1: Boolean,
    val syncIssues: List<Prapatra3SyncIssue>,
    val emptyState: Prapatra3EmptyState,
    val questionRows: List<Prapatra3QuestionRow>,
    val loRows: List<Prapatra3LoRow>,
    val studentMatrixRows: List<Prapatra3StudentMatrixRow>,
    val hardQuestionCount: Int,
    val moderateQuestionCount: Int,
    val easyQuestionCount: Int,
    val masteredLoCount: Int,
    val weakLoCount: Int,
    val blankRegisterMode: Boolean
) {
    val isFullySynced: Boolean
        get() = emptyState == Prapatra3EmptyState.READY && reconciledWithPrapatra1 && syncIssues.isEmpty()
}

/**
 * Pure Kotlin Engine for MP Pratibha Parv **"शैक्षिक मूल्यांकन प्रपत्र-3"**
 * (Question-wise & Learning Outcome [LO] Item Analysis).
 *
 * Strictly reuses live `pratibha_parv_exams`, `pratibha_parv_los`, `pratibha_parv_sheets`,
 * `students`, and `PratibhaParvPrapatra1Engine` for total reconciliation:
 * - Absent students are excluded from ALL item/LO denominators and rendered in red `#dc2626`.
 * - Blank responses stay unattempted (`""`/`"—"`), never coerced to `0`.
 * - Supports Multi-Section Combined View with automatic blueprint mismatch detection & LO-code fallback.
 */
object PratibhaParvPrapatra3Engine {

    private const val UNTAGGED_LO_CODE = "LO-अनिर्दिष्ट"
    private const val UNTAGGED_LO_DESC = "अधिगम प्रतिफल टैग शेष (प्रश्नपत्र से जोड़ें)"

    private fun normalizeLoCode(raw: String): String =
        raw.trim().uppercase(Locale.ROOT).replace(Regex("\\s+"), "")

    fun buildAvailableSubjectsForClass(
        className: String,
        exams: List<PratibhaParvExam>,
        sheets: List<PratibhaParvSheet>,
        resolvedAccess: ResolvedExamAccess?
    ): List<String> {
        val cleanCls = className.trim()
        val raw = buildList {
            PRATIBHA_PARV_DEFAULT_SUBJECTS_BY_CLASS[cleanCls].orEmpty().forEach { add(it) }
            exams.filter { it.className.trim().equals(cleanCls, ignoreCase = true) }.forEach { add(it.subjectName) }
            sheets.filter { it.className.trim().equals(cleanCls, ignoreCase = true) }.forEach { add(it.subjectName) }
        }.map { it.trim() }.filter { it.isNotBlank() }

        val deduped = mutableListOf<String>()
        raw.forEach { cand ->
            if (deduped.none { ExamTeacherAccessResolver.subjectsMatch(it, cand) }) {
                deduped += cand
            }
        }
        return if (resolvedAccess == null || resolvedAccess.hasSchoolWideAccess || resolvedAccess.canManage) {
            deduped
        } else {
            val allowedSecs = resolvedAccess.sectionsForClass(cleanCls)
            deduped.filter { sub ->
                allowedSecs.any { sec ->
                    resolvedAccess.isHomeroomClassTeacher(cleanCls, sec) ||
                        resolvedAccess.canViewEntry(cleanCls, sec, sub)
                }
            }
        }
    }

    fun resolveSectionsForClassSubject(
        className: String,
        subjectName: String,
        students: List<Student>,
        settings: SchoolSettings,
        exams: List<PratibhaParvExam>,
        sheets: List<PratibhaParvSheet>,
        resolvedAccess: ResolvedExamAccess?
    ): List<String> {
        val cleanCls = className.trim()
        val base = (
            settings.effectiveSections +
                students.filter { it.className.trim().equals(cleanCls, ignoreCase = true) }.map { it.section.ifBlank { "A" } } +
                exams.filter { it.className.trim().equals(cleanCls, ignoreCase = true) && ExamTeacherAccessResolver.subjectsMatch(it.subjectName, subjectName) }.map { it.section } +
                sheets.filter { it.className.trim().equals(cleanCls, ignoreCase = true) && ExamTeacherAccessResolver.subjectsMatch(it.subjectName, subjectName) }.map { it.section }
            )
            .map { it.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
            .distinct()
            .sorted()

        if (resolvedAccess == null || resolvedAccess.hasSchoolWideAccess || resolvedAccess.canManage) {
            return base
        }
        return base.filter { sec ->
            resolvedAccess.isHomeroomClassTeacher(cleanCls, sec) ||
                resolvedAccess.canViewEntry(cleanCls, sec, subjectName)
        }
    }

    fun calculatePrapatra3Dataset(
        academicSession: String,
        schoolNameHi: String,
        udiseCode: String,
        className: String,
        sectionIds: List<String>,
        subjectName: String,
        allStudents: List<Student>,
        exams: List<PratibhaParvExam>,
        sheets: List<PratibhaParvSheet>,
        learningOutcomes: List<PratibhaParvLearningOutcome> = emptyList(),
        settings: SchoolSettings = SchoolSettings(),
        resolvedAccess: ResolvedExamAccess? = null,
        hardThresholdPct: Int = 50,
        masteredThresholdPct: Int = 75,
        sortByLowestMastery: Boolean = false,
        blankRegisterMode: Boolean = false
    ): Prapatra3Report {
        val cleanSession = academicSession.trim().ifBlank { settings.academicSession.ifBlank { "2026-27" } }
        val cleanSchool = schoolNameHi.trim().ifBlank { settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI } }
        val cleanUdise = udiseCode.trim().ifBlank { "23220413604" }
        val cleanClass = className.trim()
        val cleanSections = sectionIds.map { it.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }.distinct().ifEmpty { listOf("A") }
        val sectionLabel = if (cleanSections.size > 1) cleanSections.joinToString(", ") else cleanSections.first()
        val cleanHard = hardThresholdPct.coerceIn(10, 90)
        val cleanMastered = masteredThresholdPct.coerceIn(cleanHard + 1, 100)

        if (resolvedAccess?.hasZeroAllocationsForRestrictedTeacher == true || (resolvedAccess != null && !resolvedAccess.canView)) {
            return emptyReport(
                cleanSession, cleanSchool, cleanUdise, cleanClass, cleanSections, sectionLabel,
                subjectName, cleanHard, cleanMastered, blankRegisterMode, Prapatra3EmptyState.NO_ALLOCATIONS
            )
        }

        // LO master dictionary for enriching question descriptions when questionItem description is blank
        val loMasterByCode = learningOutcomes
            .filter {
                it.loCode.isNotBlank() &&
                    (it.className.isBlank() || it.className.trim().equals(cleanClass, ignoreCase = true)) &&
                    (it.subjectName.isBlank() || ExamTeacherAccessResolver.subjectsMatch(it.subjectName, subjectName))
            }
            .associateBy { normalizeLoCode(it.loCode) }

        fun findMatchingExam(sec: String): PratibhaParvExam? = exams.firstOrNull { ex ->
            (cleanSession.isBlank() || ex.academicSession.isBlank() || ex.academicSession.trim().equals(cleanSession, true)) &&
                ex.className.trim().equals(cleanClass, ignoreCase = true) &&
                ex.section.trim().ifBlank { "A" }.equals(sec, ignoreCase = true) &&
                ExamTeacherAccessResolver.subjectsMatch(ex.subjectName, subjectName)
        }

        fun findMatchingSheet(sec: String, ex: PratibhaParvExam?): PratibhaParvSheet? = sheets.firstOrNull { sh ->
            (ex != null && sh.examId == ex.id) || (
                (cleanSession.isBlank() || sh.academicSession.isBlank() || sh.academicSession.trim().equals(cleanSession, true)) &&
                    sh.className.trim().equals(cleanClass, ignoreCase = true) &&
                    sh.section.trim().ifBlank { "A" }.equals(sec, ignoreCase = true) &&
                    ExamTeacherAccessResolver.subjectsMatch(sh.subjectName, subjectName)
                )
        }

        data class SectionBundle(
            val section: String,
            val exam: PratibhaParvExam?,
            val sheet: PratibhaParvSheet?,
            val questions: List<PratibhaParvQuestionItem>,
            val roster: List<Student>
        )

        val bundles = cleanSections.map { sec ->
            val ex = findMatchingExam(sec)
            val sh = findMatchingSheet(sec, ex)
            val qs = when {
                ex != null && ex.questions.isNotEmpty() -> ex.questions.sortedBy { it.questionNumber }
                sh != null && sh.questionsSnapshot.isNotEmpty() -> sh.questionsSnapshot.sortedBy { it.questionNumber }
                ex != null -> ex.effectiveQuestions
                sh != null -> sh.effectiveQuestions
                else -> emptyList()
            }
            val roster = allStudents
                .filter {
                    it.className.trim().equals(cleanClass, ignoreCase = true) &&
                        it.section.trim().ifBlank { "A" }.equals(sec, ignoreCase = true)
                }
                .sortedWith(
                    compareBy<Student> { it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE }
                        .thenBy { it.rollNo.trim() }
                        .thenBy { it.name.trim().lowercase(Locale.ROOT) }
                )
            SectionBundle(sec, ex, sh, qs, roster)
        }

        val allMissingBlueprints = bundles.all { it.questions.isEmpty() }
        if (allMissingBlueprints) {
            return emptyReport(
                cleanSession, cleanSchool, cleanUdise, cleanClass, cleanSections, sectionLabel,
                subjectName, cleanHard, cleanMastered, blankRegisterMode, Prapatra3EmptyState.NO_BLUEPRINT
            )
        }

        // Check multi-section blueprint compatibility
        val refBundle = bundles.firstOrNull { it.questions.isNotEmpty() } ?: bundles.first()
        val refSignature = refBundle.questions.map { Triple(it.questionNumber, it.maxMarks, normalizeLoCode(it.loCode)) }
        var hasBlueprintMismatch = false
        val mismatchSecs = mutableListOf<String>()
        if (bundles.size > 1) {
            bundles.forEach { b ->
                if (b.questions.isNotEmpty()) {
                    val sig = b.questions.map { Triple(it.questionNumber, it.maxMarks, normalizeLoCode(it.loCode)) }
                    if (sig != refSignature) {
                        hasBlueprintMismatch = true
                        mismatchSecs += b.section
                    }
                } else {
                    hasBlueprintMismatch = true
                    mismatchSecs += "${b.section} (ब्लूप्रिंट शेष)"
                }
            }
        }
        val mismatchDetails = if (hasBlueprintMismatch) {
            "सेक्शन ${mismatchSecs.joinToString(", ")} का प्रश्नपत्र ब्लूप्रिंट सेक्शन ${refBundle.section} से भिन्न है — LO कोड के आधार पर समेकन सक्रिय।"
        } else ""

        val baseQuestions = refBundle.questions.ifEmpty { PratibhaParvQuestionItem.default26Questions() }
        val totalMaxMarks = baseQuestions.sumOf { it.maxMarks }.coerceAtLeast(1.0)
        val primaryExam = bundles.firstNotNullOfOrNull { it.exam }
        val copiedSource = bundles.firstNotNullOfOrNull {
            val raw = it.exam?.copiedFromSectionId?.ifBlank { it.sheet?.copiedFromSectionId.orEmpty() }.orEmpty()
            raw.ifBlank { null }
        }.orEmpty()

        // Check if any item-wise responses exist at all across selected sections
        val totalRosterCount = bundles.sumOf { it.roster.size }
        val hasAnyItemwiseEntry = bundles.any { b ->
            b.sheet?.studentEntries?.values?.any { entry ->
                entry.absent || entry.questionMarks.values.any { v -> v.isNotBlank() }
            } == true
        }
        if (!blankRegisterMode && !hasAnyItemwiseEntry && totalRosterCount > 0) {
            return emptyReport(
                cleanSession, cleanSchool, cleanUdise, cleanClass, cleanSections, sectionLabel,
                subjectName, cleanHard, cleanMastered, blankRegisterMode, Prapatra3EmptyState.NO_MARKS_ENTERED,
                primaryExamId = primaryExam?.id,
                copiedFromSourceLabel = copiedSource,
                questionCount = baseQuestions.size,
                totalMaxMarks = totalMaxMarks,
                enrolledCount = totalRosterCount
            )
        }

        // Cross-check Prapatra-1 subject marks per section for exact reconciliation
        val p1StudentMarksBySecAndId = HashMap<Pair<String, String>, Double?>()
        if (cleanClass in PratibhaParvPrapatra1Engine.CLASSES_6_TO_8) {
            bundles.forEach { b ->
                val p1 = PratibhaParvPrapatra1Engine.calculatePrapatra1Dataset(
                    academicSession = cleanSession,
                    className = cleanClass,
                    sectionName = b.section,
                    schoolNameHi = cleanSchool,
                    udiseCode = cleanUdise,
                    allStudents = allStudents,
                    exams = exams,
                    sheets = sheets,
                    settings = settings,
                    resolvedAccess = resolvedAccess,
                    padTo30 = false
                )
                val targetKey = ExamTeacherAccessResolver.canonicalSubjectKey(subjectName)
                p1.rows.filter { !it.isPaddingRow }.forEach { r ->
                    val cell = r.subjectCells.firstOrNull {
                        ExamTeacherAccessResolver.canonicalSubjectKey(it.subjectLabelHi) == targetKey ||
                            ExamTeacherAccessResolver.subjectsMatch(it.subjectLabelHi, subjectName)
                    }
                    p1StudentMarksBySecAndId[b.section to r.studentId] = cell?.obtainedMarks
                }
            }
        }

        // Helper for finding a student's sheet entry reliably
        fun resolveEntry(sheet: PratibhaParvSheet?, student: Student): PratibhaParvStudentEntry? {
            if (sheet == null) return null
            return sheet.studentEntries[student.id]
                ?: sheet.studentEntries.values.firstOrNull { e ->
                    (student.id.isNotBlank() && e.studentId == student.id) ||
                        (student.rollNo.isNotBlank() && e.rollNo.trim().equals(student.rollNo.trim(), true)) ||
                        e.studentName.trim().equals(student.name.trim(), true)
                }
        }

        fun isAbsentToken(raw: String): Boolean {
            val clean = raw.trim().uppercase(Locale.ROOT)
            return clean == "AB" || clean == "ABSENT" || clean == "अनु" || clean == "अनुपस्थित"
        }

        fun isStudentAbsent(entry: PratibhaParvStudentEntry?, qs: List<PratibhaParvQuestionItem>): Boolean {
            if (entry == null) return false
            if (entry.absent) return true
            val nonBlank = qs.mapNotNull { q -> entry.questionMarks[q.questionNumber.toString()]?.trim()?.takeIf { it.isNotBlank() } }
            return nonBlank.isNotEmpty() && nonBlank.all { isAbsentToken(it) }
        }

        // Accumulators
        data class QAccumulator(
            val q: PratibhaParvQuestionItem,
            var presentWithEntry: Int = 0,
            var full: Int = 0,
            var partial: Int = 0,
            var zero: Int = 0,
            var unattempted: Int = 0,
            var obtainedSum: Double = 0.0,
            val weakStudents: MutableList<Prapatra3WeakStudentItem> = mutableListOf()
        )
        val qAccumulators = LinkedHashMap<Int, QAccumulator>()
        baseQuestions.forEach { qAccumulators[it.questionNumber] = QAccumulator(it) }

        data class LoAccumulator(
            val loCode: String,
            var loDescription: String,
            val isUntagged: Boolean,
            val qNos: LinkedHashSet<Int> = linkedSetOf(),
            var totalMaxMarksSum: Double = 0.0, // summed across unique blueprint questions if single, or weighted
            var denominatorResponses: Int = 0,
            var obtainedMarks: Double = 0.0,
            var possibleMarks: Double = 0.0,
            val weakStudents: MutableList<Prapatra3WeakStudentItem> = mutableListOf()
        )
        val loAccumulators = LinkedHashMap<String, LoAccumulator>()

        fun getOrCreateLoAcc(q: PratibhaParvQuestionItem): LoAccumulator {
            val normCode = normalizeLoCode(q.loCode).ifBlank { UNTAGGED_LO_CODE }
            val isUntagged = normCode == UNTAGGED_LO_CODE
            val master = if (!isUntagged) loMasterByCode[normCode] else null
            val desc = q.loDescriptionHi.ifBlank { q.loDescriptionEn }
                .ifBlank { master?.descriptionHi.orEmpty() }
                .ifBlank { master?.descriptionEn.orEmpty() }
                .ifBlank { if (isUntagged) UNTAGGED_LO_DESC else normCode }
            return loAccumulators.getOrPut(normCode) {
                LoAccumulator(loCode = normCode, loDescription = desc, isUntagged = isUntagged)
            }
        }
        baseQuestions.forEach { q ->
            val acc = getOrCreateLoAcc(q)
            if (acc.qNos.add(q.questionNumber)) {
                acc.totalMaxMarksSum += q.maxMarks
            }
        }

        val studentRows = mutableListOf<Prapatra3StudentMatrixRow>()
        val syncIssues = mutableListOf<Prapatra3SyncIssue>()
        var presentStudentCount = 0
        var absentStudentCount = 0
        var allReconciledWithP1 = true
        var serialCounter = 1

        bundles.forEach { bundle ->
            val secQuestions = bundle.questions.ifEmpty { baseQuestions }
            val secQMap = secQuestions.associateBy { it.questionNumber }
            var secUnenteredCount = 0

            bundle.roster.forEach { stu ->
                val entry = resolveEntry(bundle.sheet, stu)
                val absent = !blankRegisterMode && isStudentAbsent(entry, secQuestions)
                if (absent) {
                    absentStudentCount++
                    studentRows += Prapatra3StudentMatrixRow(
                        serialNo = serialCounter++,
                        studentId = stu.id,
                        scholarNo = stu.scholarNo.trim(),
                        rollNo = stu.rollNo.trim(),
                        studentName = stu.name.trim(),
                        fatherName = stu.fatherName.trim(),
                        className = cleanClass,
                        sectionName = bundle.section,
                        isAbsent = true,
                        cellDisplays = emptyMap(),
                        cellLevels = emptyMap(),
                        itemwiseTotal = null,
                        totalDisplay = "Absent",
                        overallGrade = "—",
                        prapatra1Reconciled = true
                    )
                    return@forEach
                }

                presentStudentCount++
                val cellDisplays = LinkedHashMap<Int, String>()
                val cellLevels = LinkedHashMap<Int, Int>()
                var stuTotal = 0.0
                var hasAnyNumericForStudent = false

                secQuestions.forEach { q ->
                    val raw = if (blankRegisterMode) "" else entry?.questionMarks?.get(q.questionNumber.toString())?.trim().orEmpty()
                    val qAcc = qAccumulators[q.questionNumber]
                    val loAcc = getOrCreateLoAcc(q)
                    if (loAcc.qNos.add(q.questionNumber)) {
                        loAcc.totalMaxMarksSum += q.maxMarks
                    }

                    val parsedNum = if (raw.isBlank() || raw == PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN) null else raw.toDoubleOrNull()
                    if (parsedNum != null && !blankRegisterMode) {
                        val clamped = parsedNum.coerceIn(0.0, q.maxMarks)
                        stuTotal += clamped
                        hasAnyNumericForStudent = true
                        cellDisplays[q.questionNumber] = formatPratibhaNumber(clamped)

                        val isFull = clamped >= q.maxMarks - 0.001
                        val isZero = clamped <= 0.001
                        val isPartial = !isFull && !isZero
                        cellLevels[q.questionNumber] = when {
                            isFull -> 2
                            isPartial -> 1
                            else -> 0
                        }

                        if (!hasBlueprintMismatch || bundle.section == refBundle.section) {
                            qAcc?.let { qa ->
                                qa.presentWithEntry++
                                qa.obtainedSum += clamped
                                when {
                                    isFull -> qa.full++
                                    isPartial -> qa.partial++
                                    else -> qa.zero++
                                }
                            }
                        }
                        loAcc.denominatorResponses++
                        loAcc.obtainedMarks += clamped
                        loAcc.possibleMarks += q.maxMarks

                        val pctOfQ = if (q.maxMarks > 0.0) ((clamped * 100.0) / q.maxMarks).roundToInt() else 0
                        if (pctOfQ < cleanHard) {
                            val weakItem = Prapatra3WeakStudentItem(
                                studentId = stu.id,
                                scholarNo = stu.scholarNo.trim(),
                                rollNo = stu.rollNo.trim(),
                                studentName = stu.name.trim(),
                                fatherName = stu.fatherName.trim(),
                                className = cleanClass,
                                sectionName = bundle.section,
                                obtainedMarks = clamped,
                                maxMarks = q.maxMarks,
                                isUnattempted = false,
                                questionNo = q.questionNumber,
                                loCode = loAcc.loCode
                            )
                            if (!hasBlueprintMismatch || bundle.section == refBundle.section) {
                                qAcc?.weakStudents?.add(weakItem)
                            }
                            loAcc.weakStudents.add(weakItem)
                        }
                    } else if (!blankRegisterMode) {
                        cellDisplays[q.questionNumber] = if (raw == PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN) PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN else ""
                        cellLevels[q.questionNumber] = -1
                        if (!hasBlueprintMismatch || bundle.section == refBundle.section) {
                            qAcc?.unattempted = (qAcc?.unattempted ?: 0) + 1
                        }
                    } else {
                        cellDisplays[q.questionNumber] = ""
                        cellLevels[q.questionNumber] = -1
                    }
                }

                // When blueprint mismatch occurs across sections, also gather section-specific Q stats if single section matches or keep LO aggregation accurate
                if (!hasAnyNumericForStudent && !blankRegisterMode) {
                    secUnenteredCount++
                }

                val secMax = secQuestions.sumOf { it.maxMarks }.coerceAtLeast(1.0)
                val roundedSum = (stuTotal * 100.0).roundToInt() / 100.0
                val p1Val = p1StudentMarksBySecAndId[bundle.section to stu.id]
                val p1Matches = if (blankRegisterMode || !hasAnyNumericForStudent || p1Val == null) {
                    true
                } else {
                    abs(roundedSum - p1Val) <= 0.01
                }
                if (!p1Matches) {
                    allReconciledWithP1 = false
                }

                studentRows += Prapatra3StudentMatrixRow(
                    serialNo = serialCounter++,
                    studentId = stu.id,
                    scholarNo = stu.scholarNo.trim(),
                    rollNo = stu.rollNo.trim(),
                    studentName = stu.name.trim(),
                    fatherName = stu.fatherName.trim(),
                    className = cleanClass,
                    sectionName = bundle.section,
                    isAbsent = false,
                    cellDisplays = cellDisplays,
                    cellLevels = cellLevels,
                    itemwiseTotal = if (hasAnyNumericForStudent) roundedSum else null,
                    totalDisplay = if (blankRegisterMode) "" else if (hasAnyNumericForStudent) formatPratibhaNumber(roundedSum) else "—",
                    overallGrade = if (blankRegisterMode || !hasAnyNumericForStudent) "" else PratibhaParvPrapatra1Engine.assignGrade(roundedSum, secMax),
                    prapatra1Reconciled = p1Matches
                )
            }

            if (secUnenteredCount > 0 && !blankRegisterMode) {
                syncIssues += Prapatra3SyncIssue(
                    messageHi = "कक्षा $cleanClass-${bundle.section} ($subjectName): $secUnenteredCount विद्यार्थियों के प्रश्नवार अंक शेष हैं",
                    className = cleanClass,
                    sectionName = bundle.section,
                    subjectLabelHi = subjectName,
                    examId = bundle.exam?.id,
                    target = Prapatra3SyncTarget.MARKS_ENTRY
                )
            }
        }

        val untaggedCount = baseQuestions.count { normalizeLoCode(it.loCode).isBlank() }
        if (untaggedCount > 0) {
            syncIssues += Prapatra3SyncIssue(
                messageHi = "$untaggedCount प्रश्नों में LO कोड अनिर्दिष्ट है ('LO-अनिर्दिष्ट' में समूहबद्ध)",
                className = cleanClass,
                sectionName = cleanSections.first(),
                subjectLabelHi = subjectName,
                examId = primaryExam?.id,
                target = Prapatra3SyncTarget.CONFIG_OR_LO_SETUP
            )
        }
        if (!allReconciledWithP1) {
            syncIssues += Prapatra3SyncIssue(
                messageHi = "प्रपत्र-1 विषय योग और प्रश्नवार योग (Q1..Qn) में कुछ विद्यार्थियों पर अंतर मिला — अंक पत्रक पुनः सेव करें",
                className = cleanClass,
                sectionName = cleanSections.first(),
                subjectLabelHi = subjectName,
                examId = primaryExam?.id,
                target = Prapatra3SyncTarget.MARKS_ENTRY
            )
        }

        fun classifyDifficulty(pct: Int, hasData: Boolean): Prapatra3DifficultyLevel = when {
            !hasData -> Prapatra3DifficultyLevel.NO_DATA
            pct < cleanHard -> Prapatra3DifficultyLevel.HARD
            pct > cleanMastered -> Prapatra3DifficultyLevel.EASY
            else -> Prapatra3DifficultyLevel.MODERATE
        }

        val rawQuestionRows = qAccumulators.values.map { qa ->
            val q = qa.q
            val normLo = normalizeLoCode(q.loCode).ifBlank { UNTAGGED_LO_CODE }
            val master = if (normLo != UNTAGGED_LO_CODE) loMasterByCode[normLo] else null
            val loDesc = q.loDescriptionHi.ifBlank { q.loDescriptionEn }
                .ifBlank { master?.descriptionHi.orEmpty() }
                .ifBlank { if (normLo == UNTAGGED_LO_CODE) UNTAGGED_LO_DESC else normLo }

            val denom = qa.presentWithEntry
            val avg = if (denom > 0) qa.obtainedSum / denom else 0.0
            val masteryPct = if (denom > 0 && q.maxMarks > 0.0) {
                ((qa.obtainedSum * 100.0) / (denom * q.maxMarks)).roundToInt().coerceIn(0, 100)
            } else 0
            val fullPct = if (denom > 0) ((qa.full * 100.0) / denom).roundToInt() else 0
            val partialPct = if (denom > 0) ((qa.partial * 100.0) / denom).roundToInt() else 0
            val zeroPct = if (denom > 0) ((qa.zero * 100.0) / denom).roundToInt() else 0

            Prapatra3QuestionRow(
                questionNo = q.questionNumber,
                questionType = q.questionType.ifBlank { if (q.maxMarks <= 1.0) "वस्तुनिष्ठ (1अं)" else "${formatPratibhaNumber(q.maxMarks)} अंक" },
                questionText = q.questionText.trim(),
                chapterOrTopic = q.chapterOrTopic.trim(),
                loCode = normLo,
                loDescription = loDesc,
                maxMarks = q.maxMarks,
                presentWithEntryCount = denom,
                fullCount = qa.full,
                partialCount = qa.partial,
                zeroCount = qa.zero,
                unattemptedCount = qa.unattempted,
                totalMarksObtained = qa.obtainedSum,
                avgMarks = avg,
                masteryPct = masteryPct,
                fullPct = fullPct,
                partialPct = partialPct,
                zeroPct = zeroPct,
                difficultyLevel = classifyDifficulty(masteryPct, denom > 0),
                weakStudentsList = qa.weakStudents.sortedBy { it.obtainedMarks ?: 0.0 }
            )
        }

        val sortedQuestionRows = if (sortByLowestMastery) {
            rawQuestionRows.sortedWith(compareBy<Prapatra3QuestionRow> { it.masteryPct }.thenBy { it.questionNo })
        } else {
            rawQuestionRows.sortedBy { it.questionNo }
        }

        val rawLoRows = loAccumulators.values.map { la ->
            val mastery = if (la.possibleMarks > 0.0) {
                ((la.obtainedMarks * 100.0) / la.possibleMarks).roundToInt().coerceIn(0, 100)
            } else 0
            val sortedQs = la.qNos.sorted()
            Prapatra3LoRow(
                loCode = la.loCode,
                loDescription = la.loDescription,
                isUntaggedFallback = la.isUntagged,
                questionNumbers = sortedQs,
                questionNumbersLabel = sortedQs.joinToString(", ") { "Q$it" },
                totalMaxMarks = la.totalMaxMarksSum,
                presentDenominatorResponses = la.denominatorResponses,
                totalObtainedMarks = la.obtainedMarks,
                totalPossibleMarks = la.possibleMarks,
                loMasteryPct = mastery,
                difficultyLevel = classifyDifficulty(mastery, la.possibleMarks > 0.0),
                weakStudents = la.weakStudents.distinctBy { "${it.studentId}_${it.questionNo}" }
                    .sortedWith(compareBy<Prapatra3WeakStudentItem> { it.className }.thenBy { it.sectionName }.thenBy { it.studentName })
            )
        }

        val sortedLoRows = if (sortByLowestMastery) {
            rawLoRows.sortedWith(compareBy<Prapatra3LoRow> { it.loMasteryPct }.thenBy { it.loCode })
        } else {
            rawLoRows.sortedWith(compareBy<Prapatra3LoRow> { it.isUntaggedFallback }.thenBy { it.loCode })
        }

        val sumObtainedAllQ = rawQuestionRows.sumOf { it.totalMarksObtained }
        val sumPossibleAllQ = rawQuestionRows.sumOf { it.presentWithEntryCount * it.maxMarks }
        val overallMastery = if (sumPossibleAllQ > 0.0) {
            ((sumObtainedAllQ * 100.0) / sumPossibleAllQ).roundToInt().coerceIn(0, 100)
        } else 0

        return Prapatra3Report(
            academicSession = cleanSession,
            schoolNameHi = cleanSchool,
            udiseCode = cleanUdise,
            className = cleanClass,
            sectionIds = cleanSections,
            sectionLabel = sectionLabel,
            subjectKey = ExamTeacherAccessResolver.canonicalSubjectKey(subjectName),
            subjectName = subjectName,
            primaryExamId = primaryExam?.id,
            copiedFromSourceLabel = copiedSource,
            enrolledCount = presentStudentCount + absentStudentCount,
            presentCount = presentStudentCount,
            absentCount = absentStudentCount,
            questionCount = baseQuestions.size,
            totalMaxMarks = totalMaxMarks,
            overallMasteryPct = overallMastery,
            hardThresholdPct = cleanHard,
            masteredThresholdPct = cleanMastered,
            hasAnyMultiMarkQuestions = rawQuestionRows.any { it.maxMarks > 1.0 },
            hasBlueprintMismatch = hasBlueprintMismatch,
            blueprintMismatchDetails = mismatchDetails,
            usingLoAggregationFallback = hasBlueprintMismatch,
            reconciledWithPrapatra1 = allReconciledWithP1,
            syncIssues = syncIssues,
            emptyState = Prapatra3EmptyState.READY,
            questionRows = sortedQuestionRows,
            loRows = sortedLoRows,
            studentMatrixRows = studentRows,
            hardQuestionCount = rawQuestionRows.count { it.difficultyLevel == Prapatra3DifficultyLevel.HARD },
            moderateQuestionCount = rawQuestionRows.count { it.difficultyLevel == Prapatra3DifficultyLevel.MODERATE },
            easyQuestionCount = rawQuestionRows.count { it.difficultyLevel == Prapatra3DifficultyLevel.EASY },
            masteredLoCount = rawLoRows.count { it.difficultyLevel == Prapatra3DifficultyLevel.EASY },
            weakLoCount = rawLoRows.count { it.difficultyLevel == Prapatra3DifficultyLevel.HARD },
            blankRegisterMode = blankRegisterMode
        )
    }

    private fun emptyReport(
        session: String,
        school: String,
        udise: String,
        cls: String,
        sections: List<String>,
        sectionLabel: String,
        subject: String,
        hard: Int,
        mastered: Int,
        blankMode: Boolean,
        state: Prapatra3EmptyState,
        primaryExamId: String? = null,
        copiedFromSourceLabel: String = "",
        questionCount: Int = 0,
        totalMaxMarks: Double = 60.0,
        enrolledCount: Int = 0
    ): Prapatra3Report = Prapatra3Report(
        academicSession = session,
        schoolNameHi = school,
        udiseCode = udise,
        className = cls,
        sectionIds = sections,
        sectionLabel = sectionLabel,
        subjectKey = ExamTeacherAccessResolver.canonicalSubjectKey(subject),
        subjectName = subject,
        primaryExamId = primaryExamId,
        copiedFromSourceLabel = copiedFromSourceLabel,
        enrolledCount = enrolledCount,
        presentCount = enrolledCount,
        absentCount = 0,
        questionCount = questionCount,
        totalMaxMarks = totalMaxMarks,
        overallMasteryPct = 0,
        hardThresholdPct = hard,
        masteredThresholdPct = mastered,
        hasAnyMultiMarkQuestions = false,
        hasBlueprintMismatch = false,
        blueprintMismatchDetails = "",
        usingLoAggregationFallback = false,
        reconciledWithPrapatra1 = true,
        syncIssues = emptyList(),
        emptyState = state,
        questionRows = emptyList(),
        loRows = emptyList(),
        studentMatrixRows = emptyList(),
        hardQuestionCount = 0,
        moderateQuestionCount = 0,
        easyQuestionCount = 0,
        masteredLoCount = 0,
        weakLoCount = 0,
        blankRegisterMode = blankMode
    )

    fun buildSnapshotRecord(
        report: Prapatra3Report,
        savedByUid: String,
        savedByName: String,
        note: String = ""
    ): PratibhaParvSnapshot {
        val summary = "कक्षा ${report.className}-${report.sectionLabel} • ${report.subjectName} • समग्र दक्षता ${report.overallMasteryPct}% • कठिन प्रश्न: ${report.hardQuestionCount}/${report.questionCount} • कमजोर LO: ${report.weakLoCount}"
        return PratibhaParvSnapshot(
            reportType = "prapatra_3",
            academicSession = report.academicSession,
            scopeLabel = "कक्षा ${report.className} (${report.sectionLabel}) — ${report.subjectName}",
            className = report.className,
            sectionName = report.sectionLabel,
            subjectName = report.subjectName,
            examId = report.primaryExamId.orEmpty(),
            tableA = report.questionRows.map { it.toSnapshotMap() },
            tableB = report.loRows.map { it.toSnapshotMap() },
            reconciled = report.reconciledWithPrapatra1,
            reconciliationSummary = summary,
            savedByUid = savedByUid,
            savedByName = savedByName,
            note = note
        )
    }
}
