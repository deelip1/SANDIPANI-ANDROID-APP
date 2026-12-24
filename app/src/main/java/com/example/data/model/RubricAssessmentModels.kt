package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

/**
 * MP Board / Rajya Shiksha Kendra (RSKMP) Grading Band.
 * Pre-configured with standard MP Board scale (A+ to E) and fully editable by Super Admin.
 */
@Keep
@IgnoreExtraProperties
data class MpBoardGradeBand(
    val grade: String = "A+",
    val minPercent: Double = 85.0,
    val maxPercent: Double = 100.0,
    val labelEn: String = "Outstanding",
    val labelHi: String = "अति उत्कृष्ट"
) {
    fun toMap(): Map<String, Any> = mapOf(
        "grade" to grade.trim().take(6),
        "minPercent" to minPercent,
        "maxPercent" to maxPercent,
        "labelEn" to labelEn.trim().take(48),
        "labelHi" to labelHi.trim().take(64)
    )

    companion object {
        fun fromMap(map: Map<String, Any>): MpBoardGradeBand = MpBoardGradeBand(
            grade = (map["grade"] as? String).orEmpty().ifBlank { "E" },
            minPercent = (map["minPercent"] as? Number)?.toDouble() ?: 0.0,
            maxPercent = (map["maxPercent"] as? Number)?.toDouble() ?: 100.0,
            labelEn = (map["labelEn"] as? String).orEmpty(),
            labelHi = (map["labelHi"] as? String).orEmpty()
        )
    }
}

/**
 * 4-Level Competency & Rubric Learning Level Scale (MP Board / RSKMP).
 */
enum class LearningLevel(
    val levelNumber: Int,
    val titleEn: String,
    val titleHi: String,
    val shortBadge: String,
    val colorHex: Long,
    val minPercent: Double
) {
    LEVEL_4(
        levelNumber = 4,
        titleEn = "Proficient / Exceeding Expectations",
        titleHi = "अति उत्कृष्ट / दक्ष",
        shortBadge = "L4 · दक्ष",
        colorHex = 0xFF15803D, // Green
        minPercent = 80.0
    ),
    LEVEL_3(
        levelNumber = 3,
        titleEn = "Developing / Meets Expectations",
        titleHi = "उत्कृष्ट / प्रगतिशील",
        shortBadge = "L3 · प्रगतिशील",
        colorHex = 0xFF1D4ED8, // Blue
        minPercent = 60.0
    ),
    LEVEL_2(
        levelNumber = 2,
        titleEn = "Emerging / Approaching Expectations",
        titleHi = "औसत / सहयोग आवश्यक",
        shortBadge = "L2 · औसत",
        colorHex = 0xFFD97706, // Amber
        minPercent = 40.0
    ),
    LEVEL_1(
        levelNumber = 1,
        titleEn = "Beginning / Needs Remedial Support",
        titleHi = "प्रारंभिक / उपचारात्मक शिक्षण आवश्यक",
        shortBadge = "L1 · उपचारात्मक",
        colorHex = 0xFFDC2626, // Red
        minPercent = 0.0
    );

    companion object {
        fun fromLevelNumber(level: Int): LearningLevel = when {
            level >= 4 -> LEVEL_4
            level == 3 -> LEVEL_3
            level == 2 -> LEVEL_2
            else -> LEVEL_1
        }

        fun fromPercentage(percent: Double): LearningLevel = when {
            percent >= 80.0 -> LEVEL_4
            percent >= 60.0 -> LEVEL_3
            percent >= 40.0 -> LEVEL_2
            else -> LEVEL_1
        }

        fun safeValueOf(raw: String?): LearningLevel =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LEVEL_1
    }
}

/**
 * MP Board / RSKMP Assessment Types.
 */
enum class MpBoardAssessmentType(
    val labelEn: String,
    val labelHi: String
) {
    BASELINE_DAKSHATA_FLN("Baseline / Dakshata / FLN", "बेसलाइन / दक्षता / FLN"),
    MONTHLY_TEST("Monthly Test", "मासिक मूल्यांकन"),
    PRATIBHA_PARV("Pratibha Parv", "प्रतिभा पर्व"),
    QUARTERLY("Quarterly Exam", "त्रैमासिक परीक्षा"),
    HALF_YEARLY("Half-Yearly Exam", "अर्धवार्षिक परीक्षा"),
    PRE_BOARD("Pre-Board Exam", "प्री-बोर्ड परीक्षा"),
    ANNUAL("Annual Exam", "वार्षिक परीक्षा");

    val bilingualLabel: String
        get() = "$labelHi ($labelEn)"

    companion object {
        fun safeValueOf(raw: String?): MpBoardAssessmentType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PRATIBHA_PARV
    }
}

/**
 * Workflow status for class rubric evaluation sheets.
 */
enum class RubricEvaluationStatus(
    val labelEn: String,
    val labelHi: String
) {
    DRAFT("Draft", "ड्राफ्ट (प्रारूप)"),
    SUBMITTED("Submitted for Review", "समीक्षा हेतु प्रस्तुत"),
    APPROVED("Approved & Locked", "अनुमोदित एवं लॉक"),
    RETURNED("Returned for Correction", "सुधार हेतु वापस");

    val isEditableByTeacher: Boolean
        get() = this == DRAFT || this == RETURNED

    companion object {
        fun safeValueOf(raw: String?): RubricEvaluationStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: DRAFT
    }
}

/**
 * Firestore Collection: `learning_outcomes/{docId}`
 * Structured bilingual Class-wise & Subject-wise MP Board / RSKMP Learning Outcomes.
 */
@Keep
@IgnoreExtraProperties
data class LearningOutcomeDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val loCode: String = "",
    val className: String = "6",
    val subject: String = "Hindi",
    val domain: String = "Conceptual Understanding",
    val descriptionEn: String = "",
    val descriptionHi: String = "",
    val active: Boolean = true,
    val isBuiltInSample: Boolean = false,
    val createdByUid: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Criterion inside an Analytic Rubric (linked to specific LO Codes and 4-level descriptors).
 */
@Keep
@IgnoreExtraProperties
data class RubricCriterion(
    val criterionId: String = "",
    val titleEn: String = "",
    val titleHi: String = "",
    val maxMarks: Int = 4,
    val weightagePercent: Int = 25,
    val mappedLoCodes: List<String> = emptyList(),
    val level4Descriptor: String = "सटीक समझ, स्वतंत्र अनुप्रयोग व उत्कृष्ट प्रस्तुति (Proficient)",
    val level3Descriptor: String = "स्पष्ट समझ व नियमित अभ्यास के साथ लक्ष्य प्राप्ति (Developing)",
    val level2Descriptor: String = "आंशिक समझ; शिक्षक मार्गदर्शन में सुधार संभव (Emerging)",
    val level1Descriptor: String = "प्रारंभिक स्तर; उपचारात्मक/दक्षता शिक्षण आवश्यक (Beginning)"
) {
    fun toMap(): Map<String, Any> = mapOf(
        "criterionId" to criterionId.take(40),
        "titleEn" to titleEn.take(120),
        "titleHi" to titleHi.take(160),
        "maxMarks" to maxMarks.coerceIn(1, 100),
        "weightagePercent" to weightagePercent.coerceIn(1, 100),
        "mappedLoCodes" to mappedLoCodes.map { it.trim().uppercase().take(24) }.filter { it.isNotBlank() }.distinct().take(12),
        "level4Descriptor" to level4Descriptor.take(220),
        "level3Descriptor" to level3Descriptor.take(220),
        "level2Descriptor" to level2Descriptor.take(220),
        "level1Descriptor" to level1Descriptor.take(220)
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any>): RubricCriterion = RubricCriterion(
            criterionId = (map["criterionId"] as? String).orEmpty(),
            titleEn = (map["titleEn"] as? String).orEmpty(),
            titleHi = (map["titleHi"] as? String).orEmpty(),
            maxMarks = (map["maxMarks"] as? Number)?.toInt() ?: 4,
            weightagePercent = (map["weightagePercent"] as? Number)?.toInt() ?: 25,
            mappedLoCodes = (map["mappedLoCodes"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            level4Descriptor = (map["level4Descriptor"] as? String).orEmpty(),
            level3Descriptor = (map["level3Descriptor"] as? String).orEmpty(),
            level2Descriptor = (map["level2Descriptor"] as? String).orEmpty(),
            level1Descriptor = (map["level1Descriptor"] as? String).orEmpty()
        )
    }
}

/**
 * Firestore Collection: `assessment_rubrics/{rubricId}`
 * Analytic Rubric linked to specific Class, Subject, Assessment Type, and LO Codes.
 */
@Keep
@IgnoreExtraProperties
data class AssessmentRubricDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val titleEn: String = "",
    val titleHi: String = "",
    val academicYear: String = "2026-27",
    val wing: String = "Middle (6–8)",
    val className: String = "6",
    val subject: String = "Hindi",
    val assessmentType: String = MpBoardAssessmentType.PRATIBHA_PARV.name,
    val maxTotalMarks: Int = 16,
    val criteria: List<Map<String, Any>> = emptyList(),
    val mappedLoCodes: List<String> = emptyList(),
    val active: Boolean = true,
    val isBuiltInSample: Boolean = false,
    val createdByUid: String = "",
    val createdByName: String = "",
    val updatedByUid: String = "",
    @get:PropertyName("isDeleted")
    @PropertyName("isDeleted")
    val isDeleted: Boolean = false,
    val deletedAt: Long = 0L,
    val deletedByUid: String = "",
    val deletedByName: String = "",
    val deleteReason: String = "",
    val restoredAt: Long = 0L,
    val restoredByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCriteria: List<RubricCriterion>
        get() = criteria.map { RubricCriterion.fromMap(it) }

    val assessmentTypeEnum: MpBoardAssessmentType
        get() = MpBoardAssessmentType.safeValueOf(assessmentType)
}

/**
 * Per-criterion score recorded for a student (supports both 1–4 level chip and numeric marks).
 */
@Keep
@IgnoreExtraProperties
data class StudentCriterionScore(
    val criterionId: String = "",
    val level: Int = 0, // 0 = not evaluated yet, 1..4 = Learning Level
    val marksObtained: Double = 0.0,
    val maxMarks: Int = 4,
    val mappedLoCodes: List<String> = emptyList()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "criterionId" to criterionId.take(40),
        "level" to level.coerceIn(0, 4),
        "marksObtained" to marksObtained,
        "maxMarks" to maxMarks.coerceIn(1, 100),
        "mappedLoCodes" to mappedLoCodes.take(12)
    )

    companion object {
        fun fromMap(map: Map<String, Any>): StudentCriterionScore = StudentCriterionScore(
            criterionId = (map["criterionId"] as? String).orEmpty(),
            level = (map["level"] as? Number)?.toInt() ?: 0,
            marksObtained = (map["marksObtained"] as? Number)?.toDouble() ?: 0.0,
            maxMarks = (map["maxMarks"] as? Number)?.toInt() ?: 4,
            mappedLoCodes = (map["mappedLoCodes"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        )
    }
}

/**
 * Computed & stored rubric evaluation row for a single student inside an assessment sheet.
 */
@Keep
@IgnoreExtraProperties
data class StudentRubricRow(
    val studentId: String = "",
    val studentName: String = "",
    val scholarNo: String = "",
    val rollNo: String = "",
    val criterionScores: List<StudentCriterionScore> = emptyList(),
    val totalScore: Double = 0.0,
    val maxTotalScore: Double = 0.0,
    val percentage: Double = 0.0,
    val mpBoardGrade: String = "E",
    val overallLevel: String = LearningLevel.LEVEL_1.name,
    val achievedLoCodes: List<String> = emptyList(),
    val nonAchievedLoCodes: List<String> = emptyList(),
    val remedialFlagged: Boolean = false,
    val teacherRemark: String = "",
    val principalRemark: String = "",
    val evaluated: Boolean = false
) {
    val overallLevelEnum: LearningLevel
        get() = LearningLevel.safeValueOf(overallLevel)

    fun toMap(): Map<String, Any> = mapOf(
        "studentId" to studentId.take(128),
        "studentName" to studentName.take(120),
        "scholarNo" to scholarNo.take(40),
        "rollNo" to rollNo.take(24),
        "criterionScores" to criterionScores.map { it.toMap() },
        "totalScore" to totalScore,
        "maxTotalScore" to maxTotalScore,
        "percentage" to percentage,
        "mpBoardGrade" to mpBoardGrade.take(6),
        "overallLevel" to overallLevelEnum.name,
        "achievedLoCodes" to achievedLoCodes.take(30),
        "nonAchievedLoCodes" to nonAchievedLoCodes.take(30),
        "remedialFlagged" to remedialFlagged,
        "teacherRemark" to teacherRemark.take(300),
        "principalRemark" to principalRemark.take(300),
        "evaluated" to evaluated
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any>): StudentRubricRow = StudentRubricRow(
            studentId = (map["studentId"] as? String).orEmpty(),
            studentName = (map["studentName"] as? String).orEmpty(),
            scholarNo = (map["scholarNo"] as? String).orEmpty(),
            rollNo = (map["rollNo"] as? String).orEmpty(),
            criterionScores = (map["criterionScores"] as? List<*>)
                ?.mapNotNull { it as? Map<String, Any> }
                ?.map { StudentCriterionScore.fromMap(it) }
                ?: emptyList(),
            totalScore = (map["totalScore"] as? Number)?.toDouble() ?: 0.0,
            maxTotalScore = (map["maxTotalScore"] as? Number)?.toDouble() ?: 0.0,
            percentage = (map["percentage"] as? Number)?.toDouble() ?: 0.0,
            mpBoardGrade = (map["mpBoardGrade"] as? String).orEmpty().ifBlank { "E" },
            overallLevel = (map["overallLevel"] as? String) ?: LearningLevel.LEVEL_1.name,
            achievedLoCodes = (map["achievedLoCodes"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            nonAchievedLoCodes = (map["nonAchievedLoCodes"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            remedialFlagged = (map["remedialFlagged"] as? Boolean) ?: false,
            teacherRemark = (map["teacherRemark"] as? String).orEmpty(),
            principalRemark = (map["principalRemark"] as? String).orEmpty(),
            evaluated = (map["evaluated"] as? Boolean) ?: false
        )
    }
}

/**
 * Firestore Collection: `student_rubric_evaluations/{sheetId}`
 * Stores a Class + Section + Subject + AssessmentType rubric evaluation sheet with full
 * per-student scores, computed MP Board Grades, Learning Levels, Achieved/Non-Achieved LOs,
 * Remedial flags, and Principal/Super Admin Review workflow state.
 */
@Keep
@IgnoreExtraProperties
data class StudentRubricEvaluationDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val authorizedUids: List<String> = emptyList(),
    val academicYear: String = "2026-27",
    val wing: String = "Middle (6–8)",
    val className: String = "6",
    val section: String = "A",
    val subject: String = "Hindi",
    val assessmentType: String = MpBoardAssessmentType.PRATIBHA_PARV.name,
    val rubricId: String = "",
    val rubricTitle: String = "",
    val maxTotalMarks: Int = 16,
    val status: String = RubricEvaluationStatus.DRAFT.name,
    val teacherUid: String = "",
    val teacherName: String = "",
    val submittedAtMillis: Long = 0L,
    val reviewedByUid: String = "",
    val reviewedByName: String = "",
    val reviewedAtMillis: Long = 0L,
    val reviewRemark: String = "",
    val evaluatedCount: Int = 0,
    val totalStudentsCount: Int = 0,
    val averagePercentage: Double = 0.0,
    val remedialCount: Int = 0,
    val level4Count: Int = 0,
    val level3Count: Int = 0,
    val level2Count: Int = 0,
    val level1Count: Int = 0,
    val studentRows: List<Map<String, Any>> = emptyList(),
    val updatedByUid: String = "",
    val copiedFromSectionId: String = "",
    val copiedByUid: String = "",
    val copiedByName: String = "",
    val copiedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: RubricEvaluationStatus
        get() = RubricEvaluationStatus.safeValueOf(status)

    val assessmentTypeEnum: MpBoardAssessmentType
        get() = MpBoardAssessmentType.safeValueOf(assessmentType)

    val parsedStudentRows: List<StudentRubricRow>
        get() = studentRows.map { StudentRubricRow.fromMap(it) }
}
