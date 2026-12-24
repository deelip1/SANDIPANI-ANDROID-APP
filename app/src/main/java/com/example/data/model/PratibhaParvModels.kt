package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import java.util.Locale

val PRATIBHA_PARV_CLASSES: List<String> = listOf("3", "4", "5", "6", "7", "8")

val PRATIBHA_PARV_DEFAULT_SUBJECTS_BY_CLASS: Map<String, List<String>> = mapOf(
    "3" to listOf("हिंदी (Hindi)", "अंग्रेज़ी (English)", "गणित (Mathematics)", "पर्यावरण अध्ययन (EVS)"),
    "4" to listOf("हिंदी (Hindi)", "अंग्रेज़ी (English)", "गणित (Mathematics)", "पर्यावरण अध्ययन (EVS)"),
    "5" to listOf("हिंदी (Hindi)", "अंग्रेज़ी (English)", "गणित (Mathematics)", "पर्यावरण अध्ययन (EVS)"),
    "6" to listOf("हिंदी (Hindi)", "अंग्रेज़ी (English)", "संस्कृत (Sanskrit)", "गणित (Mathematics)", "विज्ञान (Science)", "सामाजिक विज्ञान (Social Science)"),
    "7" to listOf("हिंदी (Hindi)", "अंग्रेज़ी (English)", "संस्कृत (Sanskrit)", "गणित (Mathematics)", "विज्ञान (Science)", "सामाजिक विज्ञान (Social Science)"),
    "8" to listOf("हिंदी (Hindi)", "अंग्रेज़ी (English)", "संस्कृत (Sanskrit)", "गणित (Mathematics)", "विज्ञान (Science)", "सामाजिक विज्ञान (Social Science)")
)

val PRATIBHA_PARV_POSSIBLE_CAUSES: List<String> = listOf(
    "अवधारणा समझने में कठिनाई",
    "गणना में कठिनाई",
    "प्रश्न समझने में कठिनाई",
    "समय प्रबंधन की समस्या",
    "विषय-वस्तु का अपर्याप्त ज्ञान",
    "अन्य"
)

const val PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN = "—"

enum class PratibhaParvExamStatus(val labelHi: String, val labelEn: String) {
    CONFIGURED("कॉन्फ़िगर", "Configured"),
    IN_PROGRESS("प्रगति पर", "In Progress"),
    FINALIZED("अंतिम रूप", "Finalized"),
    LOCKED("लॉक", "Locked");

    companion object {
        fun safeValueOf(raw: String?): PratibhaParvExamStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: CONFIGURED
    }
}

enum class PratibhaParvSheetStatus(val labelHi: String, val labelEn: String) {
    DRAFT("ड्राफ्ट (प्रविष्टि जारी)", "Draft"),
    SUBMITTED("अनुमोदन हेतु प्रस्तुत", "Submitted"),
    RETURNED("सुधार हेतु वापस", "Returned for Correction"),
    APPROVED("प्राचार्य द्वारा अनुमोदित", "Approved"),
    PUBLISHED("प्रकाशित (अंतिम)", "Published");

    companion object {
        fun safeValueOf(raw: String?): PratibhaParvSheetStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: DRAFT
    }
}

enum class PratibhaParvRemedialStatus(val labelHi: String, val labelEn: String) {
    PENDING("लंबित", "Pending"),
    IN_PROGRESS("प्रगति पर", "In Progress"),
    COMPLETED("पूर्ण", "Completed"),
    REASSESSMENT_DONE("पुनर्मूल्यांकन पूर्ण", "Reassessment Done");

    companion object {
        fun safeValueOf(raw: String?): PratibhaParvRemedialStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

enum class QuestionResponseCategory(val labelHi: String, val labelEn: String) {
    NOT_ENTERED("प्रविष्टि शेष", "Not Entered"),
    NOT_ATTEMPTED("प्रयास नहीं", "Not Attempted"),
    INCORRECT("गलत उत्तर", "Incorrect"),
    PARTIALLY_CORRECT("आंशिक सही", "Partially Correct"),
    FULLY_CORRECT("पूर्ण सही", "Fully Correct")
}

enum class QuestionAchievementLevel(val labelHi: String, val labelEn: String) {
    LOW("कम प्रदर्शन (सहयोग आवश्यक)", "Low Achievement"),
    MODERATE("मध्यम प्रदर्शन", "Moderate Achievement"),
    HIGH("उच्च प्रदर्शन", "High Achievement"),
    NO_DATA("डेटा उपलब्ध नहीं", "No Data")
}

@Keep
@IgnoreExtraProperties
data class PratibhaParvQuestionItem(
    val questionNumber: Int = 1,
    val maxMarks: Double = 1.0,
    val loId: String = "",
    val loCode: String = "",
    val loDescriptionHi: String = "",
    val loDescriptionEn: String = "",
    val questionText: String = "",
    val questionType: String = "",
    val chapterOrTopic: String = ""
) {
    val hasMappedLo: Boolean
        get() = loCode.isNotBlank() || loDescriptionHi.isNotBlank() || loDescriptionEn.isNotBlank()

    val displayLoLabel: String
        get() = buildString {
            if (loCode.isNotBlank()) append(loCode.trim())
            val desc = loDescriptionHi.ifBlank { loDescriptionEn }.trim()
            if (desc.isNotBlank()) {
                if (isNotEmpty()) append(" : ")
                append(desc)
            }
        }.ifBlank { "—" }

    fun toMap(): Map<String, Any> = buildMap {
        put("questionNumber", questionNumber)
        put("maxMarks", maxMarks)
        put("loId", loId)
        put("loCode", loCode)
        put("loDescriptionHi", loDescriptionHi)
        put("loDescriptionEn", loDescriptionEn)
        if (questionText.isNotBlank()) put("questionText", questionText.take(360))
        if (questionType.isNotBlank()) put("questionType", questionType.take(60))
        if (chapterOrTopic.isNotBlank()) put("chapterOrTopic", chapterOrTopic.take(160))
    }

    companion object {
        fun fromMap(map: Map<*, *>): PratibhaParvQuestionItem = PratibhaParvQuestionItem(
            questionNumber = (map["questionNumber"] as? Number)?.toInt() ?: 1,
            maxMarks = (map["maxMarks"] as? Number)?.toDouble() ?: 1.0,
            loId = map["loId"] as? String ?: "",
            loCode = map["loCode"] as? String ?: "",
            loDescriptionHi = map["loDescriptionHi"] as? String ?: "",
            loDescriptionEn = map["loDescriptionEn"] as? String ?: "",
            questionText = map["questionText"] as? String ?: "",
            questionType = map["questionType"] as? String ?: "",
            chapterOrTopic = map["chapterOrTopic"] as? String ?: ""
        )

        /**
         * Official MP Pratibha Parv 2026 default scheme:
         * Q1–10: 1 mark each (10), Q11–16: 2 marks each (12),
         * Q17–22: 3 marks each (18), Q23–26: 5 marks each (20) => Total = 60 marks.
         */
        fun default26Questions(): List<PratibhaParvQuestionItem> = (1..26).map { qNo ->
            val maxM = when (qNo) {
                in 1..10 -> 1.0
                in 11..16 -> 2.0
                in 17..22 -> 3.0
                else -> 5.0
            }
            PratibhaParvQuestionItem(questionNumber = qNo, maxMarks = maxM)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PratibhaParvGradeBand(
    val grade: String = "A+",
    val percentLabelHi: String = "85% से अधिक",
    val minMarks: Double = 52.0,
    val maxMarks: Double = 60.0
) {
    val marksRangeLabel: String
        get() = "${formatPratibhaNumber(minMarks)} – ${formatPratibhaNumber(maxMarks)}"

    fun toMap(): Map<String, Any> = mapOf(
        "grade" to grade,
        "percentLabelHi" to percentLabelHi,
        "minMarks" to minMarks,
        "maxMarks" to maxMarks
    )

    companion object {
        fun fromMap(map: Map<*, *>): PratibhaParvGradeBand = PratibhaParvGradeBand(
            grade = map["grade"] as? String ?: "E",
            percentLabelHi = map["percentLabelHi"] as? String ?: "",
            minMarks = (map["minMarks"] as? Number)?.toDouble() ?: 0.0,
            maxMarks = (map["maxMarks"] as? Number)?.toDouble() ?: 0.0
        )

        /**
         * Preserves the exact grade names, percentage labels, and marks ranges out of 60
         * from Page 3 (शीट 2 — ख. ग्रेडवार विद्यार्थी संख्या) of the official template.
         */
        fun default60MarkBands(): List<PratibhaParvGradeBand> = listOf(
            PratibhaParvGradeBand("A+", "85% से अधिक", 52.0, 60.0),
            PratibhaParvGradeBand("A", "76% – 85%", 46.0, 51.0),
            PratibhaParvGradeBand("B+", "66% – 75%", 40.0, 45.0),
            PratibhaParvGradeBand("B", "56% – 65%", 34.0, 39.0),
            PratibhaParvGradeBand("C+", "51% – 55%", 31.0, 33.0),
            PratibhaParvGradeBand("C", "46% – 50%", 28.0, 30.0),
            PratibhaParvGradeBand("D", "33% – 45%", 20.0, 27.0),
            PratibhaParvGradeBand("E", "33% से कम", 0.0, 19.0)
        )
    }
}

@Keep
@IgnoreExtraProperties
data class PratibhaParvExam(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val examYear: Int = 2026,
    val examName: String = "प्रतिभा पर्व (अर्धवार्षिक परीक्षा)",
    val className: String = "6",
    val section: String = "A",
    val subjectName: String = "गणित (Mathematics)",
    val examDateIso: String = "",
    val teacherUid: String = "",
    val teacherName: String = "",
    val allowDecimalMarks: Boolean = false,
    val totalEnrolledCount: Int = 0,
    val totalPresentCount: Int = 0,
    val totalAbsentCount: Int = 0,
    val status: String = PratibhaParvExamStatus.CONFIGURED.name,
    val totalMaxMarks: Double = 60.0,
    val questions: List<PratibhaParvQuestionItem> = PratibhaParvQuestionItem.default26Questions(),
    val gradeBands: List<PratibhaParvGradeBand> = PratibhaParvGradeBand.default60MarkBands(),
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val copiedFromSectionId: String = "",
    val copiedByUid: String = "",
    val copiedByName: String = "",
    val copiedAt: Timestamp? = null,
    @get:PropertyName("isDeleted")
    @PropertyName("isDeleted")
    val isDeleted: Boolean = false,
    val deletedAt: Long = 0L,
    val deletedByUid: String = "",
    val deletedByName: String = "",
    val deleteReason: String = "",
    val restoredAt: Long = 0L,
    val restoredByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val statusEnum: PratibhaParvExamStatus
        get() = PratibhaParvExamStatus.safeValueOf(status)

    val effectiveQuestions: List<PratibhaParvQuestionItem>
        get() = questions.ifEmpty { PratibhaParvQuestionItem.default26Questions() }
            .sortedBy { it.questionNumber }

    val effectiveGradeBands: List<PratibhaParvGradeBand>
        get() = gradeBands.ifEmpty { PratibhaParvGradeBand.default60MarkBands() }

    val computedMaxMarks: Double
        get() = effectiveQuestions.sumOf { it.maxMarks }
}

@Keep
@IgnoreExtraProperties
data class PratibhaParvLearningOutcome(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val className: String = "6",
    val subjectName: String = "",
    val loCode: String = "",
    val descriptionHi: String = "",
    val descriptionEn: String = "",
    val active: Boolean = true,
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val displayTitle: String
        get() = buildString {
            if (loCode.isNotBlank()) append(loCode.trim())
            val primary = descriptionHi.ifBlank { descriptionEn }.trim()
            if (primary.isNotBlank()) {
                if (isNotEmpty()) append(" — ")
                append(primary)
            }
        }
}

@Keep
@IgnoreExtraProperties
data class PratibhaParvStudentEntry(
    val studentId: String = "",
    val rollNo: String = "",
    val studentName: String = "",
    val absent: Boolean = false,
    val questionMarks: Map<String, String> = emptyMap()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "studentId" to studentId,
        "rollNo" to rollNo,
        "studentName" to studentName,
        "absent" to absent,
        "questionMarks" to questionMarks
    )

    companion object {
        fun fromMap(map: Map<*, *>): PratibhaParvStudentEntry {
            val rawMarks = map["questionMarks"] as? Map<*, *> ?: emptyMap<Any, Any>()
            val cleanMarks = buildMap {
                rawMarks.forEach { (k, v) ->
                    val key = k?.toString()?.trim().orEmpty()
                    val value = v?.toString()?.trim().orEmpty()
                    if (key.isNotBlank() && value.isNotBlank()) {
                        put(key, value)
                    }
                }
            }
            return PratibhaParvStudentEntry(
                studentId = map["studentId"] as? String ?: "",
                rollNo = map["rollNo"] as? String ?: "",
                studentName = map["studentName"] as? String ?: "",
                absent = map["absent"] as? Boolean ?: false,
                questionMarks = cleanMarks
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PratibhaParvQuestionSupportNote(
    val questionNumber: Int = 1,
    val possibleCauseCategory: String = "",
    val customCauseDetail: String = "",
    val improvementPlan: String = "",
    val updatedByName: String = "",
    val updatedAtMillis: Long = 0L
) {
    val combinedCauseText: String
        get() = listOf(possibleCauseCategory.trim(), customCauseDetail.trim())
            .filter { it.isNotBlank() }
            .joinToString(" — ")

    fun toMap(): Map<String, Any> = mapOf(
        "questionNumber" to questionNumber,
        "possibleCauseCategory" to possibleCauseCategory,
        "customCauseDetail" to customCauseDetail,
        "improvementPlan" to improvementPlan,
        "updatedByName" to updatedByName,
        "updatedAtMillis" to updatedAtMillis
    )

    companion object {
        fun fromMap(map: Map<*, *>): PratibhaParvQuestionSupportNote = PratibhaParvQuestionSupportNote(
            questionNumber = (map["questionNumber"] as? Number)?.toInt() ?: 1,
            possibleCauseCategory = map["possibleCauseCategory"] as? String ?: "",
            customCauseDetail = map["customCauseDetail"] as? String ?: "",
            improvementPlan = map["improvementPlan"] as? String ?: "",
            updatedByName = map["updatedByName"] as? String ?: "",
            updatedAtMillis = (map["updatedAtMillis"] as? Number)?.toLong() ?: 0L
        )
    }
}

@Keep
@IgnoreExtraProperties
data class PratibhaParvAuditEntry(
    val action: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val summary: String = "",
    val timestampMillis: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "action" to action,
        "actorUid" to actorUid,
        "actorName" to actorName,
        "actorRole" to actorRole,
        "summary" to summary,
        "timestampMillis" to timestampMillis
    )

    companion object {
        fun fromMap(map: Map<*, *>): PratibhaParvAuditEntry = PratibhaParvAuditEntry(
            action = map["action"] as? String ?: "",
            actorUid = map["actorUid"] as? String ?: "",
            actorName = map["actorName"] as? String ?: "",
            actorRole = map["actorRole"] as? String ?: "",
            summary = map["summary"] as? String ?: "",
            timestampMillis = (map["timestampMillis"] as? Number)?.toLong() ?: 0L
        )
    }
}

@Keep
@IgnoreExtraProperties
data class PratibhaParvSheet(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val examId: String = "",
    val academicSession: String = "2026-27",
    val examYear: Int = 2026,
    val examName: String = "प्रतिभा पर्व (अर्धवार्षिक परीक्षा)",
    val className: String = "6",
    val section: String = "A",
    val subjectName: String = "",
    val examDateIso: String = "",
    val teacherUid: String = "",
    val teacherName: String = "",
    val allowDecimalMarks: Boolean = false,
    val status: String = PratibhaParvSheetStatus.DRAFT.name,
    val totalMaxMarks: Double = 60.0,
    val questionsSnapshot: List<PratibhaParvQuestionItem> = PratibhaParvQuestionItem.default26Questions(),
    val gradeBandsSnapshot: List<PratibhaParvGradeBand> = PratibhaParvGradeBand.default60MarkBands(),
    val studentEntries: Map<String, PratibhaParvStudentEntry> = emptyMap(),
    val top10Notes: Map<String, PratibhaParvQuestionSupportNote> = emptyMap(),
    val submittedByUid: String = "",
    val submittedByName: String = "",
    val submittedAtMillis: Long = 0L,
    val reviewedByUid: String = "",
    val reviewedByName: String = "",
    val reviewRemarks: String = "",
    val approvedAtMillis: Long = 0L,
    val publishedAtMillis: Long = 0L,
    val auditLogs: List<PratibhaParvAuditEntry> = emptyList(),
    val updatedByUid: String = "",
    val copiedFromSectionId: String = "",
    val copiedByUid: String = "",
    val copiedByName: String = "",
    val copiedAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val statusEnum: PratibhaParvSheetStatus
        get() = PratibhaParvSheetStatus.safeValueOf(status)

    val effectiveQuestions: List<PratibhaParvQuestionItem>
        get() = questionsSnapshot.ifEmpty { PratibhaParvQuestionItem.default26Questions() }
            .sortedBy { it.questionNumber }

    val effectiveGradeBands: List<PratibhaParvGradeBand>
        get() = gradeBandsSnapshot.ifEmpty { PratibhaParvGradeBand.default60MarkBands() }

    val isEditableByTeacher: Boolean
        get() = statusEnum == PratibhaParvSheetStatus.DRAFT || statusEnum == PratibhaParvSheetStatus.RETURNED
}

@Keep
@IgnoreExtraProperties
data class PratibhaParvRemedialPlan(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val examId: String = "",
    val sheetId: String = "",
    val academicSession: String = "2026-27",
    val className: String = "6",
    val section: String = "A",
    val subjectName: String = "",
    val questionNumber: Int = 0,
    val loCode: String = "",
    val loDescription: String = "",
    val identifiedDifficulty: String = "",
    val possibleCauseCategory: String = "",
    val possibleReason: String = "",
    val remedialStrategy: String = "",
    val worksheetActivity: String = "",
    val teachingMethod: String = "",
    val responsibleTeacherUid: String = "",
    val responsibleTeacherName: String = "",
    val targetDateIso: String = "",
    val reassessmentDateIso: String = "",
    val improvementNotes: String = "",
    val baselineFullCorrectPct: Double = 0.0,
    val reassessmentPct: Double = 0.0,
    val status: String = PratibhaParvRemedialStatus.PENDING.name,
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val statusEnum: PratibhaParvRemedialStatus
        get() = PratibhaParvRemedialStatus.safeValueOf(status)
}

// --- DERIVED IN-MEMORY ANALYTICS MODELS ---

data class PratibhaParvStudentAnalysis(
    val serialNumber: Int,
    val studentId: String,
    val rollNo: String,
    val studentName: String,
    val isAbsent: Boolean,
    val isComplete: Boolean,
    val enteredQuestionsCount: Int,
    val totalQuestionsCount: Int,
    val totalObtained: Double,
    val maxMarks: Double,
    val percentage: Double,
    val grade: String, // "A+".."E", "AB", or "—" (incomplete)
    val fullyCorrectCount: Int,
    val partiallyCorrectCount: Int,
    val incorrectCount: Int,
    val notAttemptedCount: Int,
    val unenteredCount: Int,
    val questionMarks: Map<String, String>
)

data class PratibhaParvQuestionAnalysis(
    val questionNumber: Int,
    val maxMarks: Double,
    val loId: String,
    val loCode: String,
    val loDescription: String,
    val assessedCount: Int,
    val fullCorrectCount: Int,
    val partialCorrectCount: Int,
    val wrongCount: Int,
    val notAttemptedCount: Int,
    val fullCorrectPercent: Double,
    val attemptedPercent: Double,
    val achievementLevel: QuestionAchievementLevel,
    val questionText: String = "",
    val questionType: String = "",
    val chapterOrTopic: String = ""
)

data class PratibhaParvLoAnalysis(
    val loKey: String,
    val loCode: String,
    val loDescription: String,
    val mappedQuestionNumbers: List<Int>,
    val totalAssessedResponses: Int,
    val fullAchievementResponses: Int,
    val fullAchievementPercent: Double,
    val requiresSupport: Boolean
)

data class PratibhaParvGradeCountRow(
    val grade: String,
    val percentLabelHi: String,
    val marksRangeLabel: String,
    val studentCount: Int
)

data class PratibhaParvTopWeakQuestionRow(
    val rank: Int,
    val questionNumber: Int?,
    val loLabel: String,
    val fullCorrectPercent: Double?,
    val possibleCauseCategory: String,
    val customCauseDetail: String,
    val improvementPlan: String,
    val isAvailable: Boolean
)

data class PratibhaParvSheetAnalysis(
    val totalEnrolled: Int,
    val totalPresentAssessed: Int,
    val totalAbsent: Int,
    val totalIncomplete: Int,
    val entryCompletionPercent: Double,
    val averageMarks: Double,
    val averagePercentage: Double,
    val maxMarks: Double,
    val studentRows: List<PratibhaParvStudentAnalysis>,
    val questionRows: List<PratibhaParvQuestionAnalysis>,
    val loRows: List<PratibhaParvLoAnalysis>,
    val top10WeakQuestions: List<PratibhaParvTopWeakQuestionRow>,
    val gradeDistribution: List<PratibhaParvGradeCountRow>,
    val totalGradedCount: Int
)

data class PratibhaParvSubjectComparisonStat(
    val className: String,
    val section: String,
    val subjectName: String,
    val teacherName: String,
    val status: PratibhaParvSheetStatus,
    val enrolledCount: Int,
    val appearedCount: Int,
    val absentCount: Int,
    val incompleteCount: Int,
    val averageMarks: Double,
    val maxMarks: Double,
    val averagePercentage: Double,
    val aPlusAndACount: Int,
    val lowGradeDAndECount: Int
)

data class PratibhaParvConsolidatedDashboard(
    val totalSheets: Int,
    val approvedOrPublishedSheets: Int,
    val totalStudentsRegistered: Int,
    val totalAppearedComplete: Int,
    val totalAbsent: Int,
    val totalIncomplete: Int,
    val averageMarks: Double,
    val averagePercentage: Double,
    val gradeCounts: List<PratibhaParvGradeCountRow>,
    val subjectStats: List<PratibhaParvSubjectComparisonStat>,
    val topWeakQuestions: List<Pair<String, PratibhaParvQuestionAnalysis>>,
    val remedialPendingCount: Int,
    val remedialInProgressCount: Int,
    val remedialCompletedCount: Int,
    val remedialReassessedCount: Int
)

/**
 * Persisted Submission / Analysis Snapshot for Prapatra-2 and Prapatra-3 stored in
 * `/pratibha_parv_snapshots/{snapshotId}`.
 */
@Keep
@IgnoreExtraProperties
data class PratibhaParvSnapshot(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val reportType: String = "prapatra_2", // "prapatra_2" | "prapatra_3"
    val academicSession: String = "2026-27",
    val scopeLabel: String = "",
    val className: String = "",
    val sectionName: String = "",
    val subjectName: String = "",
    val examId: String = "",
    val tableA: List<Map<String, Any>> = emptyList(),
    val tableB: List<Map<String, Any>> = emptyList(),
    val reconciled: Boolean = false,
    val reconciliationSummary: String = "",
    val savedByUid: String = "",
    val savedByName: String = "",
    val note: String = "",
    val savedAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

fun formatPratibhaNumber(value: Double): String {
    val roundedInt = value.toInt().toDouble()
    return if (kotlin.math.abs(value - roundedInt) < 0.001) {
        value.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}

fun buildStablePratibhaSheetId(
    examId: String,
    className: String,
    section: String,
    subjectName: String
): String {
    val cleanExam = examId.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(36)
    val cleanCls = className.trim().uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")
    val cleanSec = section.trim().uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")
    val cleanSub = subjectName.trim().lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .ifBlank { "sub_${subjectName.hashCode().toUInt().toString(16)}" }
        .take(28)
    return "pp_${cleanExam}_${cleanCls}_${cleanSec}_${cleanSub}".take(110)
}
