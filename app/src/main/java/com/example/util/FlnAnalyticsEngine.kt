package com.example.util

import com.example.data.model.FlnAssessmentPeriod
import com.example.data.model.FlnAssessmentRecord
import com.example.data.model.FlnFormTemplate
import com.example.data.model.FlnFrameworkConfig
import com.example.data.model.FlnOriginalFormsCatalog
import com.example.data.model.FlnSubject
import com.example.data.model.FlnSupportRecord
import com.example.data.model.FlnSupportRecordType
import com.example.data.model.Student

data class FlnRegisterRow(
    val serialNo: Int,
    val student: Student,
    val assessment: FlnAssessmentRecord?,
    val assessed: Boolean,
    val highestLevel: Int // -1 = Not Assessed, 0..N = highest demonstrated competency
)

data class FlnRegisterPage(
    val pageNumber: Int,
    val totalPages: Int,
    val rows: List<FlnRegisterRow>,
    val pageColumnTotals: Map<Int, Int>,
    val grandColumnTotals: Map<Int, Int>,
    val totalEnrolledCount: Int
)

data class FlnLearningGapItem(
    val student: Student,
    val subject: FlnSubject,
    val currentLevel: Int,
    val currentLevelTitleHi: String,
    val targetLevel: Int,
    val targetLevelTitleHi: String,
    val gapSummaryHi: String,
    val recommendedActivityHi: String,
    val practiceExerciseHi: String,
    val suggestedTlmHi: String,
    val suggestedDurationHi: String,
    val reassessmentActivityHi: String,
    val priorityHigh: Boolean
)

data class FlnStudentGroupBucket(
    val groupKey: String,
    val groupNameHi: String,
    val subject: FlnSubject,
    val levelRangeLabel: String,
    val members: List<FlnGroupMemberEntry>
)

data class FlnGroupMemberEntry(
    val student: Student,
    val currentLevel: Int,
    val currentLevelLabelHi: String,
    val manuallyAdjusted: Boolean
)

data class FlnProgressComparisonRow(
    val student: Student,
    val subject: FlnSubject,
    val previousPeriodLabel: String,
    val previousLevel: Int, // -1 if none
    val previousLevelTitleHi: String,
    val currentPeriodLabel: String,
    val currentLevel: Int, // -1 if not assessed
    val currentLevelTitleHi: String,
    val levelDelta: Int?, // null if either not assessed
    val progressStatus: FlnProgressStatus,
    val historyCount: Int
)

enum class FlnProgressStatus(val labelHi: String) {
    IMPROVED("प्रगति हुई (Improved)"),
    NO_PROGRESS("प्रगति नहीं (No Progress)"),
    DECLINED("पुनः अभ्यास आवश्यक (Needs Support)"),
    FIRST_ASSESSMENT("प्रथम आकलन (Baseline Recorded)"),
    NOT_ASSESSED("आकलन लंबित (Not Assessed)")
}

data class FlnFiveQuestionsSummary(
    val student: Student,
    val subject: FlnSubject,
    val q1CurrentLevelHi: String,
    val q2AchievedCompetenciesHi: List<String>,
    val q3DifficultyAreaHi: String,
    val q4NextTeachingActivityHi: String,
    val q5ReassessmentProgressHi: String
)

data class FlnDashboardSummary(
    val totalEnrolled: Int,
    val assessedCount: Int,
    val notAssessedCount: Int,
    val level0Count: Int,
    val completionPercent: Double,
    val remedialNeededCount: Int,
    val improvedCount: Int,
    val noProgressCount: Int,
    val columnDistribution: Map<Int, Int>,
    val classWiseRows: List<FlnClassSummaryRow>
)

data class FlnClassSummaryRow(
    val className: String,
    val enrolled: Int,
    val hindiAssessed: Int,
    val mathAssessed: Int,
    val hindiRemedial: Int,
    val mathRemedial: Int,
    val completionPercent: Double
)

/**
 * Pure, deterministic FLN analytics, learning gap identification, flexible grouping,
 * reassessment progress comparison, and exact 15-row-per-page register pagination engine.
 *
 * Strictly operates ONLY on real persisted student and assessment records.
 * Never treats "Not Assessed" (`assessed = false, highestLevel = -1`) as Level 0.
 */
object FlnAnalyticsEngine {

    fun normalizeClassDigit(raw: String): String = raw.filter { it.isDigit() }

    fun filterFlnStudents(
        students: List<Student>,
        className: String? = null,
        section: String? = null
    ): List<Student> {
        val cleanClass = className?.filter { it.isDigit() }?.takeIf { it.isNotBlank() }
        val cleanSec = section?.trim()?.takeIf { it.isNotBlank() && !it.equals("ALL", ignoreCase = true) }
        return students
            .filter { stu ->
                val stuClass = normalizeClassDigit(stu.className)
                stuClass in listOf("1", "2", "3", "4", "5") &&
                    (cleanClass == null || stuClass == cleanClass) &&
                    (cleanSec == null || stu.section.trim().equals(cleanSec, ignoreCase = true))
            }
            .sortedWith(
                compareBy<Student> { normalizeClassDigit(it.className).toIntOrNull() ?: 99 }
                    .thenBy { it.section.trim() }
                    .thenBy { it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }
                    .thenBy { it.name.lowercase() }
            )
    }

    /**
     * Builds exact register rows for a class/section/subject/period and paginates strictly
     * into 15 student rows per printed page (continuing serial numbers 16..30, etc.).
     */
    fun buildRegisterRows(
        students: List<Student>,
        assessments: List<FlnAssessmentRecord>,
        template: FlnFormTemplate,
        assessmentPeriod: String
    ): List<FlnRegisterRow> {
        val byStudent = assessments
            .filter {
                normalizeClassDigit(it.className) == template.className &&
                    it.subjectEnum == template.subject &&
                    it.assessmentPeriod.equals(assessmentPeriod, ignoreCase = true)
            }
            .associateBy { it.studentId }

        return students.mapIndexed { idx, stu ->
            val rec = byStudent[stu.id]
            val isAssessed = rec != null && rec.assessed && rec.highestLevel >= 0
            FlnRegisterRow(
                serialNo = idx + 1,
                student = stu,
                assessment = rec,
                assessed = isAssessed,
                highestLevel = if (isAssessed) rec!!.highestLevel else -1
            )
        }
    }

    fun calculateColumnTotals(
        rows: List<FlnRegisterRow>,
        template: FlnFormTemplate
    ): Map<Int, Int> {
        val counts = LinkedHashMap<Int, Int>()
        template.columns.forEach { counts[it.level] = 0 }
        rows.forEach { row ->
            if (row.assessed && row.highestLevel >= 0 && counts.containsKey(row.highestLevel)) {
                counts[row.highestLevel] = (counts[row.highestLevel] ?: 0) + 1
            }
        }
        return counts
    }

    fun paginateRegisterForOriginalPrint(
        rows: List<FlnRegisterRow>,
        template: FlnFormTemplate,
        rowsPerPage: Int = FlnOriginalFormsCatalog.ORIGINAL_ROWS_PER_PAGE
    ): List<FlnRegisterPage> {
        val grandTotals = calculateColumnTotals(rows, template)
        val totalEnrolled = rows.size
        if (rows.isEmpty()) {
            return listOf(
                FlnRegisterPage(
                    pageNumber = 1,
                    totalPages = 1,
                    rows = emptyList(),
                    pageColumnTotals = grandTotals,
                    grandColumnTotals = grandTotals,
                    totalEnrolledCount = 0
                )
            )
        }
        val chunks = rows.chunked(rowsPerPage.coerceAtLeast(1))
        val totalPages = chunks.size
        return chunks.mapIndexed { index, pageRows ->
            FlnRegisterPage(
                pageNumber = index + 1,
                totalPages = totalPages,
                rows = pageRows,
                pageColumnTotals = calculateColumnTotals(pageRows, template),
                grandColumnTotals = grandTotals,
                totalEnrolledCount = totalEnrolled
            )
        }
    }

    /**
     * Picks the latest assessed record per student for a subject (ordered by period order & ISO date).
     */
    fun latestAssessedMap(
        assessments: List<FlnAssessmentRecord>,
        subject: FlnSubject
    ): Map<String, FlnAssessmentRecord> {
        return assessments
            .filter { it.subjectEnum == subject && it.assessed && it.highestLevel >= 0 }
            .groupBy { it.studentId }
            .mapValues { (_, list) ->
                list.maxWith(
                    compareBy<FlnAssessmentRecord> { it.assessmentDateIso }
                        .thenBy { it.periodEnum.orderIndex }
                        .thenBy { it.updatedAt?.seconds ?: 0L }
                )
            }
    }

    /**
     * Automatic Learning Gap Identification from REAL saved assessments only (Module 8).
     */
    fun analyzeLearningGaps(
        students: List<Student>,
        assessments: List<FlnAssessmentRecord>,
        subject: FlnSubject,
        savedFrameworks: List<FlnFrameworkConfig> = emptyList(),
        periodFilter: String? = null
    ): List<FlnLearningGapItem> {
        val filteredAssessments = if (periodFilter.isNullOrBlank()) {
            latestAssessedMap(assessments, subject)
        } else {
            assessments
                .filter {
                    it.subjectEnum == subject &&
                        it.assessmentPeriod.equals(periodFilter, ignoreCase = true) &&
                        it.assessed && it.highestLevel >= 0
                }
                .associateBy { it.studentId }
        }

        val gaps = mutableListOf<FlnLearningGapItem>()
        for (stu in students) {
            val rec = filteredAssessments[stu.id] ?: continue
            val stuClass = normalizeClassDigit(stu.className)
            val template = FlnOriginalFormsCatalog.resolveTemplate(stuClass, subject, savedFrameworks)
            val maxLvl = template.maxLevel
            if (rec.highestLevel >= maxLvl) continue // Already at highest competency for this class!

            val currentCol = template.columnForLevel(rec.highestLevel)
            val nextLevel = (rec.highestLevel + 1).coerceAtMost(maxLvl)
            val targetCol = template.columnForLevel(nextLevel)
            val prescription = buildGapPrescription(subject, stuClass, rec.highestLevel, targetCol?.titleHi.orEmpty())

            gaps.add(
                FlnLearningGapItem(
                    student = stu,
                    subject = subject,
                    currentLevel = rec.highestLevel,
                    currentLevelTitleHi = "स्तर ${rec.highestLevel}: ${currentCol?.titleHi.orEmpty()}",
                    targetLevel = nextLevel,
                    targetLevelTitleHi = "स्तर $nextLevel: ${targetCol?.titleHi.orEmpty()}",
                    gapSummaryHi = prescription.gapSummaryHi,
                    recommendedActivityHi = prescription.activityHi,
                    practiceExerciseHi = prescription.exerciseHi,
                    suggestedTlmHi = prescription.tlmHi,
                    suggestedDurationHi = prescription.durationHi,
                    reassessmentActivityHi = prescription.reassessmentHi,
                    priorityHigh = rec.highestLevel <= 1 || (maxLvl > 0 && rec.highestLevel <= maxLvl / 3)
                )
            )
        }
        return gaps.sortedWith(compareBy<FlnLearningGapItem> { it.currentLevel }.thenBy { it.student.name })
    }

    private data class GapPrescription(
        val gapSummaryHi: String,
        val activityHi: String,
        val exerciseHi: String,
        val tlmHi: String,
        val durationHi: String,
        val reassessmentHi: String
    )

    private fun buildGapPrescription(
        subject: FlnSubject,
        className: String,
        currentLevel: Int,
        targetTitleHi: String
    ): GapPrescription {
        if (subject == FlnSubject.HINDI) {
            return when (currentLevel) {
                0 -> GapPrescription(
                    gapSummaryHi = "प्रारंभिक स्तर — वर्ण पहचान व ध्वनि मिलान अभ्यास की आवश्यकता",
                    activityHi = "चित्र-वर्ण मिलान खेल व प्रतिदिन 5 नए वर्णों की पहचान गतिविधि",
                    exerciseHi = "बालू/स्लेट पर वर्ण ट्रेसिंग एवं बिना क्रम से 10 वर्ण पढ़ना",
                    tlmHi = "वर्ण फ्लैश कार्ड, चार्ट, चॉक, स्लेट एवं पाठ्यपुस्तक चित्र",
                    durationHi = "20 मिनट प्रतिदिन (2 सप्ताह)",
                    reassessmentHi = "बिना क्रम से 10 वर्णों का व्यक्तिगत मौखिक पठन परीक्षण"
                )
                1 -> GapPrescription(
                    gapSummaryHi = "वर्ण स्तर तक सीमित — शब्दांश/बिना मात्रा सरल शब्द निर्माण अभ्यास आवश्यक",
                    activityHi = "अक्षर जोड़कर दो व तीन अक्षर के सरल शब्द बनाओ खेल",
                    exerciseHi = "रोज़ 10 अमात्रिक शब्द (कल, नल, कमल, मटर) पढ़ना व लिखना",
                    tlmHi = "अक्षर कार्ड, शब्द पट्टियाँ, श्यामपट्ट एवं कार्यपत्रक",
                    durationHi = "20 मिनट प्रतिदिन (2 सप्ताह)",
                    reassessmentHi = "10 बिना मात्रा के शब्दों का व्यक्तिगत पठन मूल्यांकन"
                )
                2, 3 -> GapPrescription(
                    gapSummaryHi = "मात्रा ज्ञान एवं मात्रा युक्त शब्द पठन में कठिनाई",
                    activityHi = "बारहखड़ी चक्र से मात्रा जोड़कर नए शब्द बनाना व पढ़ना",
                    exerciseHi = "आ, इ, ई, उ, ऊ, ए, ऐ मात्रा के 10-10 शब्दों का जोड़ी में पठन",
                    tlmHi = "मात्रा खिड़की/चक्र, फ्लैश कार्ड, चॉक व श्यामपट्ट",
                    durationHi = "25 मिनट प्रतिदिन (2–3 सप्ताह)",
                    reassessmentHi = "10 मात्रा युक्त शब्दों एवं सरल वाक्यों का पठन परीक्षण"
                )
                4 -> GapPrescription(
                    gapSummaryHi = "वाक्य पठन से धारा प्रवाह पठन की ओर गति व लय अभ्यास आवश्यक",
                    activityHi = "शिक्षक के साथ अनुकरण पठन एवं सहपाठी (जोड़ी) पठन अभ्यास",
                    exerciseHi = "रोचक छोटी कहानी के 6–8 वाक्यों का 1 मिनट में स्पष्ट उच्चारण अभ्यास",
                    tlmHi = "कहानी कार्ड, पुस्तकालय की सरल किताबें, पाठ्यपुस्तक",
                    durationHi = "20 मिनट प्रतिदिन (2 सप्ताह)",
                    reassessmentHi = "1 मिनट का समयबद्ध धारा प्रवाह पठन परीक्षण"
                )
                else -> GapPrescription(
                    gapSummaryHi = "$targetTitleHi दक्षता प्राप्त करने हेतु अभ्यास की आवश्यकता",
                    activityHi = "पठित गद्यांश पर 'कौन, क्या, क्यों, कैसे' प्रश्नोत्तरी व अभिव्यक्ति चर्चा",
                    exerciseHi = "प्रतिदिन एक छोटा अनुच्छेद पढ़कर 2 मौखिक व 2 लिखित प्रश्नों के उत्तर देना",
                    tlmHi = "पाठ्यपुस्तक, कहानी कार्ड, अभ्यास पुस्तिका एवं श्यामपट्ट",
                    durationHi = "20 मिनट प्रतिदिन (2 सप्ताह)",
                    reassessmentHi = "अपठित अनुच्छेद पठन एवं 2 समझ आधारित सवाल पूछना"
                )
            }
        } else {
            return when (currentLevel) {
                0 -> GapPrescription(
                    gapSummaryHi = "प्रारंभिक स्तर — मूर्त वस्तु गिनती व अंक पहचान अभ्यास की आवश्यकता",
                    activityHi = "कंकड़/तीली गिनकर अंक कार्ड से मिलान करने की गतिविधि",
                    exerciseHi = "प्रतिदिन 0–20 तक अंक पहचानना, गिनना और क्रम में जमाना",
                    tlmHi = "कंकड़, माचिस की तीलियाँ, संख्या कार्ड, गिनतारा, चॉक",
                    durationHi = "20 मिनट प्रतिदिन (2 सप्ताह)",
                    reassessmentHi = "बिना क्रम से संख्या कार्ड पहचान परीक्षण"
                )
                1 -> GapPrescription(
                    gapSummaryHi = "संख्या पहचान आगे बढ़ाने एवं सरल जोड़ अवधारणा सुदृढ़ करने की आवश्यकता",
                    activityHi = "तीली-बंडल (दहाई-इकाई) से संख्या बनाना व वस्तुओं से जोड़ अभ्यास",
                    exerciseHi = "रोज़ 5 सरल जोड़ प्रश्न एवं संख्या तुलना अभ्यास",
                    tlmHi = "तीली के बंडल, संख्या रेखा, स्लेट व श्यामपट्ट",
                    durationHi = "20 मिनट प्रतिदिन (2 सप्ताह)",
                    reassessmentHi = "5 जोड़/संख्या पहचान प्रश्नों का व्यक्तिगत अभ्यास परीक्षण"
                )
                2, 3 -> GapPrescription(
                    gapSummaryHi = "जोड़ एवं घटाव (बिना हासिल / हासिल सहित) संक्रिया में अभ्यास की आवश्यकता",
                    activityHi = "स्थानीय मान चार्ट पर बंडल खोलकर घटाव व बंडल बनाकर हासिल जोड़",
                    exerciseHi = "दैनिक जीवन के 4 इबारती जोड़-घटाव प्रश्न हल करना",
                    tlmHi = "दहाई-इकाई तीली बंडल, स्थानीय मान चार्ट, नकली नोट/सिक्के",
                    durationHi = "25 मिनट प्रतिदिन (2–3 सप्ताह)",
                    reassessmentHi = "4 जोड़-घटाव सवालों का लिखित एवं मौखिक सत्यापन"
                )
                else -> GapPrescription(
                    gapSummaryHi = "कक्षा $className में '$targetTitleHi' दक्षता हेतु अतिरिक्त अभ्यास आवश्यक",
                    activityHi = "चरणबद्ध श्यामपट्ट प्रदर्शन एवं समूह में व्यावहारिक सवाल हल करना",
                    exerciseHi = "प्रतिदिन 4–5 लक्षित अभ्यास प्रश्न व दैनिक जीवन की गणितीय पहेलियाँ",
                    tlmHi = "स्थानीय मान कार्ड, ज्यामितीय कटआउट, अभ्यास पुस्तिका, श्यामपट्ट",
                    durationHi = "25 मिनट प्रतिदिन (2 सप्ताह)",
                    reassessmentHi = "$targetTitleHi पर आधारित 4 व्यावहारिक प्रश्नों का पुनर्मूल्यांकन"
                )
            }
        }
    }

    /**
     * Automatically organizes students into flexible, non-stigmatizing subject-wise learning groups (Module 9),
     * while honoring any manual teacher overrides saved in `fln_support_records`.
     */
    fun buildLearningGroups(
        students: List<Student>,
        assessments: List<FlnAssessmentRecord>,
        subject: FlnSubject,
        manualOverrides: List<FlnSupportRecord> = emptyList(),
        savedFrameworks: List<FlnFrameworkConfig> = emptyList()
    ): List<FlnStudentGroupBucket> {
        val latest = latestAssessedMap(assessments, subject)
        val overrideByStudent = manualOverrides
            .filter {
                it.recordTypeEnum == FlnSupportRecordType.LEARNING_GROUP &&
                    it.subject.equals(subject.name, ignoreCase = true) &&
                    it.studentId.isNotBlank()
            }
            .associateBy { it.studentId }

        val buckets = LinkedHashMap<String, MutableList<FlnGroupMemberEntry>>()
        val bucketMeta = LinkedHashMap<String, Pair<String, String>>() // key -> (nameHi, rangeLabel)

        fun registerBucket(key: String, nameHi: String, rangeLabel: String) {
            bucketMeta.putIfAbsent(key, nameHi to rangeLabel)
            buckets.putIfAbsent(key, mutableListOf())
        }

        if (subject == FlnSubject.HINDI) {
            registerBucket("HI_PRE", "प्रारंभिक स्तर समूह", "स्तर 0")
            registerBucket("HI_LETTER", "वर्ण पहचान समूह", "स्तर 1")
            registerBucket("HI_WORD", "शब्द पठन समूह", "स्तर 2–4")
            registerBucket("HI_SENTENCE", "वाक्य पठन समूह", "स्तर 4–5")
            registerBucket("HI_FLUENCY", "धारा प्रवाह पठन एवं समझ समूह", "स्तर 5–10")
        } else {
            registerBucket("MA_NUM_ID", "संख्या पहचान समूह", "स्तर 0–1")
            registerBucket("MA_NUM_CMP", "संख्या विस्तार एवं तुलना समूह", "स्तर 2 / 4")
            registerBucket("MA_ADD", "जोड़ अभ्यास समूह", "जोड़ स्तर")
            registerBucket("MA_SUB", "घटाव अभ्यास समूह", "घटाव स्तर")
            registerBucket("MA_ADV", "उच्चतर संख्या संचालन समूह", "उच्च स्तर")
        }

        for (stu in students) {
            val rec = latest[stu.id] ?: continue // Only group assessed students based on real data!
            val stuClass = normalizeClassDigit(stu.className)
            val template = FlnOriginalFormsCatalog.resolveTemplate(stuClass, subject, savedFrameworks)
            val colTitle = template.columnForLevel(rec.highestLevel)?.titleHi ?: "स्तर ${rec.highestLevel}"

            val manualOverride = overrideByStudent[stu.id]
            val targetKey = if (manualOverride != null && manualOverride.groupOrLevelTag.isNotBlank()) {
                val customKey = manualOverride.groupOrLevelTag
                if (!bucketMeta.containsKey(customKey)) {
                    registerBucket(customKey, manualOverride.title.ifBlank { customKey }, "शिक्षक समायोजित समूह")
                }
                customKey
            } else {
                autoGroupKey(subject, stuClass, rec.highestLevel, colTitle)
            }

            buckets.getOrPut(targetKey) { mutableListOf() }.add(
                FlnGroupMemberEntry(
                    student = stu,
                    currentLevel = rec.highestLevel,
                    currentLevelLabelHi = "स्तर ${rec.highestLevel} ($colTitle)",
                    manuallyAdjusted = manualOverride != null
                )
            )
        }

        return bucketMeta.map { (key, meta) ->
            FlnStudentGroupBucket(
                groupKey = key,
                groupNameHi = meta.first,
                subject = subject,
                levelRangeLabel = meta.second,
                members = buckets[key].orEmpty().sortedBy { it.student.name }
            )
        }
    }

    private fun autoGroupKey(subject: FlnSubject, className: String, level: Int, colTitle: String): String {
        return if (subject == FlnSubject.HINDI) {
            when {
                level <= 0 -> "HI_PRE"
                level == 1 -> "HI_LETTER"
                colTitle.contains("धारा प्रवाह") || colTitle.contains("समझ") || level >= 6 -> "HI_FLUENCY"
                colTitle.contains("वाक्य") -> "HI_SENTENCE"
                else -> "HI_WORD"
            }
        } else {
            when {
                level <= 1 -> "MA_NUM_ID"
                colTitle.contains("संख्या पहचान") || colTitle.contains("स्थानीय मान") -> "MA_NUM_CMP"
                colTitle.contains("जोड़") -> "MA_ADD"
                colTitle.contains("घटाव") -> "MA_SUB"
                className in listOf("4", "5") && level >= 5 -> "MA_ADV"
                level >= 5 -> "MA_ADV"
                else -> "MA_NUM_CMP"
            }
        }
    }

    /**
     * Compares previous vs current assessment records per student (Module 11).
     */
    fun compareProgress(
        students: List<Student>,
        assessments: List<FlnAssessmentRecord>,
        subject: FlnSubject,
        savedFrameworks: List<FlnFrameworkConfig> = emptyList()
    ): List<FlnProgressComparisonRow> {
        val byStudent = assessments
            .filter { it.subjectEnum == subject && it.assessed && it.highestLevel >= 0 }
            .groupBy { it.studentId }

        return students.map { stu ->
            val stuClass = normalizeClassDigit(stu.className)
            val template = FlnOriginalFormsCatalog.resolveTemplate(stuClass, subject, savedFrameworks)
            val history = byStudent[stu.id].orEmpty().sortedWith(
                compareBy<FlnAssessmentRecord> { it.periodEnum.orderIndex }
                    .thenBy { it.assessmentDateIso }
            )
            when {
                history.isEmpty() -> FlnProgressComparisonRow(
                    student = stu,
                    subject = subject,
                    previousPeriodLabel = "—",
                    previousLevel = -1,
                    previousLevelTitleHi = "आकलन नहीं हुआ",
                    currentPeriodLabel = "—",
                    currentLevel = -1,
                    currentLevelTitleHi = "आकलन लंबित",
                    levelDelta = null,
                    progressStatus = FlnProgressStatus.NOT_ASSESSED,
                    historyCount = 0
                )
                history.size == 1 -> {
                    val cur = history.last()
                    val title = template.columnForLevel(cur.highestLevel)?.titleHi.orEmpty()
                    FlnProgressComparisonRow(
                        student = stu,
                        subject = subject,
                        previousPeriodLabel = "—",
                        previousLevel = -1,
                        previousLevelTitleHi = "पूर्व रिकॉर्ड नहीं",
                        currentPeriodLabel = cur.periodEnum.labelHi,
                        currentLevel = cur.highestLevel,
                        currentLevelTitleHi = "स्तर ${cur.highestLevel}: $title",
                        levelDelta = null,
                        progressStatus = FlnProgressStatus.FIRST_ASSESSMENT,
                        historyCount = 1
                    )
                }
                else -> {
                    val prev = history[history.size - 2]
                    val cur = history.last()
                    val prevTitle = template.columnForLevel(prev.highestLevel)?.titleHi.orEmpty()
                    val curTitle = template.columnForLevel(cur.highestLevel)?.titleHi.orEmpty()
                    val delta = cur.highestLevel - prev.highestLevel
                    val status = when {
                        delta > 0 -> FlnProgressStatus.IMPROVED
                        delta == 0 -> FlnProgressStatus.NO_PROGRESS
                        else -> FlnProgressStatus.DECLINED
                    }
                    FlnProgressComparisonRow(
                        student = stu,
                        subject = subject,
                        previousPeriodLabel = prev.periodEnum.labelHi,
                        previousLevel = prev.highestLevel,
                        previousLevelTitleHi = "स्तर ${prev.highestLevel}: $prevTitle",
                        currentPeriodLabel = cur.periodEnum.labelHi,
                        currentLevel = cur.highestLevel,
                        currentLevelTitleHi = "स्तर ${cur.highestLevel}: $curTitle",
                        levelDelta = delta,
                        progressStatus = status,
                        historyCount = history.size
                    )
                }
            }
        }
    }

    /**
     * Answers the 5 Key FLN Questions for any individual student using real persisted data.
     */
    fun buildFiveQuestionsForStudent(
        student: Student,
        assessments: List<FlnAssessmentRecord>,
        subject: FlnSubject,
        savedFrameworks: List<FlnFrameworkConfig> = emptyList()
    ): FlnFiveQuestionsSummary {
        val stuClass = normalizeClassDigit(student.className)
        val template = FlnOriginalFormsCatalog.resolveTemplate(stuClass, subject, savedFrameworks)
        val progress = compareProgress(listOf(student), assessments, subject, savedFrameworks).first()
        val gaps = analyzeLearningGaps(listOf(student), assessments, subject, savedFrameworks)
        val gap = gaps.firstOrNull()

        if (progress.currentLevel < 0) {
            return FlnFiveQuestionsSummary(
                student = student,
                subject = subject,
                q1CurrentLevelHi = "अभी आकलन नहीं हुआ (Not Assessed — इसे स्तर 0 नहीं माना जाता)",
                q2AchievedCompetenciesHi = emptyList(),
                q3DifficultyAreaHi = "आकलन पूर्ण होने के बाद सीखने की कठिनाई स्वतः दिखेगी।",
                q4NextTeachingActivityHi = "पहले शिक्षक द्वारा व्यक्तिगत FLN आकलन करें।",
                q5ReassessmentProgressHi = "पुनर्मूल्यांकन रिकॉर्ड अभी उपलब्ध नहीं है।"
            )
        }

        val achieved = template.columns
            .filter { it.level in 0..progress.currentLevel }
            .map { "स्तर ${it.level}: ${it.titleHi}" }

        val progressText = when (progress.progressStatus) {
            FlnProgressStatus.IMPROVED ->
                "पुनर्मूल्यांकन में +${progress.levelDelta} स्तर की प्रगति (${progress.previousLevelTitleHi} → ${progress.currentLevelTitleHi})"
            FlnProgressStatus.NO_PROGRESS ->
                "स्तर स्थिर रहा (${progress.currentLevelTitleHi}) — निरंतर उपचारात्मक अभ्यास जारी रखें।"
            FlnProgressStatus.DECLINED ->
                "स्तर में गिरावट (${progress.previousLevelTitleHi} → ${progress.currentLevelTitleHi}) — तत्काल पुनरावृत्ति आवश्यक।"
            FlnProgressStatus.FIRST_ASSESSMENT ->
                "प्रथम आकलन (${progress.currentPeriodLabel}) दर्ज हो चुका है; अगला पुनर्मूल्यांकन प्रगति दर्शाएगा।"
            FlnProgressStatus.NOT_ASSESSED -> "आकलन लंबित"
        }

        return FlnFiveQuestionsSummary(
            student = student,
            subject = subject,
            q1CurrentLevelHi = progress.currentLevelTitleHi,
            q2AchievedCompetenciesHi = achieved,
            q3DifficultyAreaHi = gap?.gapSummaryHi ?: "कक्षा $stuClass की समस्त लक्षित दक्षताएँ प्राप्त कर ली गई हैं।",
            q4NextTeachingActivityHi = gap?.recommendedActivityHi ?: "अगली कक्षा की समृद्धि एवं स्वतंत्र अभ्यास गतिविधियाँ कराएँ।",
            q5ReassessmentProgressHi = progressText
        )
    }

    /**
     * Computes Class-wise & School-wise Dashboard metrics (Module 14).
     */
    fun computeDashboardSummary(
        students: List<Student>,
        assessments: List<FlnAssessmentRecord>,
        selectedClass: String?,
        selectedSubject: FlnSubject,
        selectedPeriod: String,
        savedFrameworks: List<FlnFrameworkConfig> = emptyList()
    ): FlnDashboardSummary {
        val scopedStudents = filterFlnStudents(students, selectedClass)
        val periodMap = assessments
            .filter {
                it.subjectEnum == selectedSubject &&
                    it.assessmentPeriod.equals(selectedPeriod, ignoreCase = true)
            }
            .associateBy { it.studentId }

        var assessed = 0
        var level0 = 0
        var remedialNeeded = 0
        val dist = LinkedHashMap<Int, Int>()

        for (stu in scopedStudents) {
            val rec = periodMap[stu.id]
            if (rec != null && rec.assessed && rec.highestLevel >= 0) {
                assessed++
                if (rec.highestLevel == 0) level0++
                dist[rec.highestLevel] = (dist[rec.highestLevel] ?: 0) + 1
                val tpl = FlnOriginalFormsCatalog.resolveTemplate(normalizeClassDigit(stu.className), selectedSubject, savedFrameworks)
                if (rec.highestLevel < tpl.maxLevel) remedialNeeded++
            }
        }
        val notAssessed = (scopedStudents.size - assessed).coerceAtLeast(0)
        val completion = if (scopedStudents.isEmpty()) 0.0 else (assessed * 100.0) / scopedStudents.size

        val comparison = compareProgress(scopedStudents, assessments, selectedSubject, savedFrameworks)
        val improved = comparison.count { it.progressStatus == FlnProgressStatus.IMPROVED }
        val noProgress = comparison.count { it.progressStatus == FlnProgressStatus.NO_PROGRESS }

        val classRows = listOf("1", "2", "3", "4", "5").map { cls ->
            val clsStudents = filterFlnStudents(students, cls)
            val hiMap = assessments.filter {
                normalizeClassDigit(it.className) == cls &&
                    it.subjectEnum == FlnSubject.HINDI &&
                    it.assessmentPeriod.equals(selectedPeriod, ignoreCase = true) &&
                    it.assessed && it.highestLevel >= 0
            }.associateBy { it.studentId }
            val maMap = assessments.filter {
                normalizeClassDigit(it.className) == cls &&
                    it.subjectEnum == FlnSubject.MATH &&
                    it.assessmentPeriod.equals(selectedPeriod, ignoreCase = true) &&
                    it.assessed && it.highestLevel >= 0
            }.associateBy { it.studentId }
            val hiTpl = FlnOriginalFormsCatalog.resolveTemplate(cls, FlnSubject.HINDI, savedFrameworks)
            val maTpl = FlnOriginalFormsCatalog.resolveTemplate(cls, FlnSubject.MATH, savedFrameworks)
            val hiAssessed = clsStudents.count { hiMap.containsKey(it.id) }
            val maAssessed = clsStudents.count { maMap.containsKey(it.id) }
            val hiRem = clsStudents.count { stu -> (hiMap[stu.id]?.highestLevel ?: Int.MAX_VALUE) < hiTpl.maxLevel }
            val maRem = clsStudents.count { stu -> (maMap[stu.id]?.highestLevel ?: Int.MAX_VALUE) < maTpl.maxLevel }
            val denom = (clsStudents.size * 2).coerceAtLeast(1)
            val compPct = if (clsStudents.isEmpty()) 0.0 else ((hiAssessed + maAssessed) * 100.0) / denom
            FlnClassSummaryRow(
                className = cls,
                enrolled = clsStudents.size,
                hindiAssessed = hiAssessed,
                mathAssessed = maAssessed,
                hindiRemedial = hiRem,
                mathRemedial = maRem,
                completionPercent = compPct
            )
        }

        return FlnDashboardSummary(
            totalEnrolled = scopedStudents.size,
            assessedCount = assessed,
            notAssessedCount = notAssessed,
            level0Count = level0,
            completionPercent = completion,
            remedialNeededCount = remedialNeeded,
            improvedCount = improved,
            noProgressCount = noProgress,
            columnDistribution = dist,
            classWiseRows = classRows
        )
    }
}
