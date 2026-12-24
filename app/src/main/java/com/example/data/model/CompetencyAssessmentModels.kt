package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import java.util.Locale

val COMPETENCY_CLASSES: List<String> = listOf("1", "2", "3", "4", "5", "6", "7", "8")

val COMPETENCY_CORE_SUBJECTS: List<String> = listOf(
    "English",
    "Hindi",
    "Mathematics",
    "EVS",
    "Science",
    "Social Science",
    "Sanskrit",
    "Computer Education",
    "General Knowledge"
)

enum class CompetencyAchievementLevel(
    val score: Int,
    val labelHi: String,
    val labelEn: String,
    val descriptionEn: String,
    val shortCode: String
) {
    LEVEL_4(
        score = 4,
        labelHi = "उत्कृष्ट",
        labelEn = "Excellent",
        descriptionEn = "Independently demonstrates the competency",
        shortCode = "L4"
    ),
    LEVEL_3(
        score = 3,
        labelHi = "दक्ष",
        labelEn = "Proficient",
        descriptionEn = "Demonstrates the competency with minor support",
        shortCode = "L3"
    ),
    LEVEL_2(
        score = 2,
        labelHi = "प्रगति पर",
        labelEn = "Developing",
        descriptionEn = "Demonstrates partially with guidance",
        shortCode = "L2"
    ),
    LEVEL_1(
        score = 1,
        labelHi = "विशेष सहयोग आवश्यक",
        labelEn = "Needs Support",
        descriptionEn = "Unable to demonstrate independently",
        shortCode = "L1"
    ),
    NOT_ASSESSED(
        score = 0,
        labelHi = "मूल्यांकन शेष",
        labelEn = "Not Yet Assessed",
        descriptionEn = "Not yet assessed (never counted as zero)",
        shortCode = "NA"
    );

    val isAssessed: Boolean get() = this != NOT_ASSESSED
    val isAchieved: Boolean get() = this == LEVEL_4 || this == LEVEL_3
    val isPartiallyAchieved: Boolean get() = this == LEVEL_2
    val needsImprovement: Boolean get() = this == LEVEL_1

    companion object {
        fun fromNameOrDefault(raw: String?): CompetencyAchievementLevel =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: NOT_ASSESSED

        fun fromPercentage(pct: Double): CompetencyAchievementLevel = when {
            pct >= 85.0 -> LEVEL_4
            pct >= 65.0 -> LEVEL_3
            pct >= 45.0 -> LEVEL_2
            else -> LEVEL_1
        }

        fun fromAverageScore(avgScore: Double): CompetencyAchievementLevel = when {
            avgScore >= 3.5 -> LEVEL_4
            avgScore >= 2.6 -> LEVEL_3
            avgScore >= 1.75 -> LEVEL_2
            avgScore > 0.0 -> LEVEL_1
            else -> NOT_ASSESSED
        }
    }
}

enum class CompetencyAssessmentMode(val labelHi: String, val labelEn: String) {
    ORAL("मौखिक परीक्षा", "Oral Test"),
    WRITTEN("लिखित परीक्षा", "Written Test"),
    READING("पठन मूल्यांकन", "Reading Assessment"),
    LISTENING("श्रवण मूल्यांकन", "Listening Assessment"),
    SPEAKING("वाचन मूल्यांकन", "Speaking Assessment"),
    COMPREHENSION("पठन बोध", "Comprehension Assessment"),
    WRITING("लेखन मूल्यांकन", "Writing Assessment"),
    ACTIVITY_PRACTICAL("गतिविधि / प्रयोगात्मक", "Activity & Practical");

    val isOralFamily: Boolean
        get() = this == ORAL || this == READING || this == LISTENING || this == SPEAKING

    companion object {
        fun fromNameOrDefault(raw: String?): CompetencyAssessmentMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ORAL
    }
}

enum class OralAssessmentType(val labelHi: String, val labelEn: String) {
    QUESTION_AND_ANSWER("प्रश्नोत्तर", "Question and Answer"),
    READING_ALOUD("सस्वर वाचन", "Reading Aloud"),
    STORYTELLING("कहानी सुनाना", "Storytelling"),
    PICTURE_DESCRIPTION("चित्र वर्णन", "Picture Description"),
    CONVERSATION("संवाद / बातचीत", "Conversation"),
    LISTENING_AND_RESPONSE("सुनना एवं प्रतिक्रिया", "Listening and Response"),
    RECITATION("कविता पाठ", "Recitation"),
    MENTAL_MATHEMATICS("मानसिक गणित", "Mental Mathematics"),
    CONCEPT_EXPLANATION("अवधारणा व्याख्या", "Concept Explanation"),
    VOCABULARY_TEST("शब्दकोश परीक्षण", "Vocabulary Test"),
    PRONUNCIATION_ASSESSMENT("उच्चारण मूल्यांकन", "Pronunciation Assessment"),
    PRACTICAL_ORAL_DEMO("प्रायोगिक मौखिक प्रदर्शन", "Practical Oral Demonstration")
}

enum class WrittenAssessmentType(val labelHi: String, val labelEn: String) {
    OBJECTIVE("वस्तुनिष्ठ प्रश्न", "Objective Questions"),
    MCQ("बहुविकल्पीय प्रश्न", "Multiple Choice Questions"),
    FILL_IN_BLANKS("रिक्त स्थान पूर्ति", "Fill in the Blanks"),
    MATCH_THE_FOLLOWING("सही जोड़ी मिलान", "Match the Following"),
    SHORT_ANSWER("लघु उत्तरीय प्रश्न", "Short Answer Questions"),
    LONG_ANSWER("दीर्घ उत्तरीय प्रश्न", "Long Answer Questions"),
    DICTATION("श्रुतलेख", "Dictation"),
    GRAMMAR("व्याकरण अभ्यास", "Grammar Exercises"),
    READING_COMPREHENSION("अपठित / पठित गद्यांश", "Reading Comprehension"),
    MATH_PROBLEMS("गणितीय समस्याएँ", "Mathematical Problems"),
    DIAGRAM_LABELLING("चित्र एवं नामांकन", "Diagram Labelling"),
    WORKSHEET("कार्यपत्रक (Worksheet)", "Worksheets"),
    SUBJECT_ACTIVITY("विषयगत लिखित गतिविधि", "Subject-specific Written Activities")
}

enum class ActivityAssessmentType(val labelHi: String, val labelEn: String) {
    DEMONSTRATION("प्रदर्शन", "Demonstration"),
    GROUP_WORK("समूह कार्य", "Group Work"),
    PROJECT_WORK("परियोजना कार्य", "Project Work"),
    EXPERIMENT("प्रयोग / परीक्षण", "Experiment"),
    READING_ACTIVITY("पठन गतिविधि", "Reading Activity"),
    STORYTELLING("कहानी गतिविधि", "Storytelling"),
    ROLE_PLAY("अभिनय / रोल प्ले", "Role Play"),
    MATH_ACTIVITY("गणितीय गतिविधि", "Mathematical Activity"),
    DRAWING_LABELLING("चित्र एवं नामांकन", "Drawing and Labelling"),
    MODEL_MAKING("मॉडल निर्माण", "Model Making"),
    OBSERVATION_ACTIVITY("अवलोकन गतिविधि", "Observation Activity"),
    PRESENTATION("प्रस्तुतीकरण", "Presentation")
}

enum class CompetencyDomainColumn(val labelHi: String, val labelEn: String) {
    LISTENING("सुनना", "Listening"),
    SPEAKING("बोलना", "Speaking"),
    READING("पढ़ना", "Reading"),
    COMPREHENSION("समझ", "Comprehension"),
    WRITING("लिखना", "Writing"),
    CONCEPTUAL("अवधारणा", "Conceptual Understanding");

    companion object {
        fun fromNameOrDefault(raw: String?): CompetencyDomainColumn =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: CONCEPTUAL
    }
}

enum class CompetencyReviewStatus(val labelHi: String, val labelEn: String) {
    DRAFT("ड्राफ्ट", "Draft"),
    SUBMITTED("प्रस्तुत", "Submitted"),
    RETURNED("सुधार हेतु वापस", "Returned"),
    APPROVED("अनुमोदित", "Approved");

    companion object {
        fun fromNameOrDefault(raw: String?): CompetencyReviewStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: SUBMITTED
    }
}

enum class CompetencyRemedialStatus(val labelHi: String, val labelEn: String) {
    PENDING("लंबित", "Pending"),
    IN_PROGRESS("प्रगति पर", "In Progress"),
    COMPLETED("पूर्ण", "Completed"),
    REASSESSMENT_REQUIRED("पुनर्मूल्यांकन आवश्यक", "Reassessment Required"),
    IMPROVED("सुधार हुआ", "Improved"),
    FURTHER_SUPPORT_REQUIRED("अतिरिक्त सहयोग आवश्यक", "Further Support Required");

    companion object {
        fun fromNameOrDefault(raw: String?): CompetencyRemedialStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

enum class AssessmentScheduleFrequency(val labelHi: String, val labelEn: String) {
    MONTHLY_COMPETENCY("मासिक दक्षता मूल्यांकन", "Monthly Competency Assessment"),
    FORTNIGHTLY_READING("पाक्षिक पठन मूल्यांकन", "Fortnightly Reading Assessment"),
    MONTHLY_ORAL("मासिक मौखिक परीक्षा", "Monthly Oral Test"),
    UNIT_WRITTEN("इकाई लिखित परीक्षा", "Unit-wise Written Test"),
    TERM_REVIEW("सत्रीय दक्षता समीक्षा", "Term-wise Competency Review"),
    SPECIAL_REMEDIAL("विशेष उपचारात्मक पुनर्मूल्यांकन", "Special Remedial Reassessment");

    companion object {
        fun fromNameOrDefault(raw: String?): AssessmentScheduleFrequency =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MONTHLY_COMPETENCY
    }
}

enum class ProgressTrend(val labelHi: String, val labelEn: String, val symbol: String) {
    IMPROVED("सुधार", "Improved", "▲"),
    NO_CHANGE("समान", "No Change", "●"),
    DECLINE("गिरावट", "Decline", "▼"),
    FIRST_RECORD("प्रथम अभिलेख", "First Record", "—")
}

val QUICK_TEACHER_OBSERVATIONS: List<String> = listOf(
    "स्वतंत्र रूप से सटीक एवं आत्मविश्वास के साथ प्रदर्शन किया।",
    "हल्के संकेत के साथ दक्षता को सफलतापूर्वक प्रदर्शित किया।",
    "मौखिक गतिविधियों में सक्रिय सहभागिता दिखाई।",
    "पठन में प्रवाह एवं उच्चारण अभ्यास की आवश्यकता है।",
    "वाक्य निर्माण एवं वर्तनी में मार्गदर्शन आवश्यक है।",
    "अवधारणा की समझ विकसित हो रही है; अतिरिक्त अभ्यास सुझाया गया।",
    "व्यक्तिगत सहयोग एवं उपचारात्मक शिक्षण की आवश्यकता है।"
)

val STANDARD_TEACHER_RECOMMENDATIONS: List<String> = listOf(
    "उपचारात्मक शिक्षण (Remedial Teaching)",
    "अतिरिक्त पठन अभ्यास (Additional Reading Practice)",
    "मौखिक संवाद गतिविधियाँ (Oral Communication Activities)",
    "गणित अभ्यास कार्यपत्रक (Mathematics Practice)",
    "व्यक्तिगत मार्गदर्शन (Individual Guidance)",
    "गृह अभ्यास एवं अभिभावक सहयोग (Home Practice)",
    "पुनर्मूल्यांकन निर्धारित (Reassessment Scheduled)"
)

@Keep
@IgnoreExtraProperties
data class CompetencyMasterItem(
    val id: String = "",
    val ownerId: String = "",
    val subjectName: String = "",
    val classRange: List<String> = COMPETENCY_CLASSES,
    val domainColumn: String = CompetencyDomainColumn.CONCEPTUAL.name,
    val subSkillGroup: String = "",
    val titleHi: String = "",
    val titleEn: String = "",
    val description: String = "",
    val schoolConfiguredTag: String = "SCHOOL_CONFIGURED",
    val active: Boolean = true,
    val sortOrder: Int = 0,
    val createdByUid: String = "",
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
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val domainEnum: CompetencyDomainColumn get() = CompetencyDomainColumn.fromNameOrDefault(domainColumn)
    val displayTitle: String
        get() = when {
            titleHi.isNotBlank() && titleEn.isNotBlank() && !titleHi.equals(titleEn, ignoreCase = true) -> "$titleHi ($titleEn)"
            titleHi.isNotBlank() -> titleHi
            else -> titleEn
        }
}

@Keep
@IgnoreExtraProperties
data class CompetencyRubricEntry(
    val competencyId: String = "",
    val competencyTitle: String = "",
    val domainColumn: String = CompetencyDomainColumn.CONCEPTUAL.name,
    val level: String = CompetencyAchievementLevel.NOT_ASSESSED.name,
    val score: Int = 0,
    val observation: String = ""
) {
    val levelEnum: CompetencyAchievementLevel get() = CompetencyAchievementLevel.fromNameOrDefault(level)
    val domainEnum: CompetencyDomainColumn get() = CompetencyDomainColumn.fromNameOrDefault(domainColumn)
}

@Keep
@IgnoreExtraProperties
data class CompetencyAuditEntry(
    val action: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val summary: String = "",
    val timestampMillis: Long = 0L
)

/**
 * Append-only historical student assessment record for Oral, Reading, Listening,
 * Speaking, Comprehension, Writing, or Activity/Practical evaluations.
 * Never overwrites earlier assessment dates for the same student.
 */
@Keep
@IgnoreExtraProperties
data class StudentCompetencyAssessment(
    val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val assessmentPeriod: String = "Monthly",
    val assessmentDateIso: String = "",
    val className: String = "",
    val section: String = "",
    val subjectName: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val rollNo: String = "",
    val scholarNo: String = "",
    val teacherUid: String = "",
    val teacherName: String = "",
    val assessmentMode: String = CompetencyAssessmentMode.ORAL.name,
    val subType: String = "",
    val activityOrPassageTitle: String = "",
    val promptQuestion: String = "",
    val isGroupActivity: Boolean = false,
    val participationNote: String = "",
    val attachmentReference: String = "",
    val competencyScores: List<CompetencyRubricEntry> = emptyList(),
    val languageMetricLevels: Map<String, String> = emptyMap(),
    val overallLevel: String = CompetencyAchievementLevel.NOT_ASSESSED.name,
    val obtainedMarks: Double = 0.0,
    val maxMarks: Double = 0.0,
    val teacherObservation: String = "",
    val recommendations: List<String> = emptyList(),
    val remarks: String = "",
    val reviewStatus: String = CompetencyReviewStatus.SUBMITTED.name,
    val reviewedByUid: String = "",
    val reviewedByName: String = "",
    val reviewRemarks: String = "",
    val auditLogs: List<CompetencyAuditEntry> = emptyList(),
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val modeEnum: CompetencyAssessmentMode get() = CompetencyAssessmentMode.fromNameOrDefault(assessmentMode)
    val overallLevelEnum: CompetencyAchievementLevel get() = CompetencyAchievementLevel.fromNameOrDefault(overallLevel)
    val reviewStatusEnum: CompetencyReviewStatus get() = CompetencyReviewStatus.fromNameOrDefault(reviewStatus)
}

@Keep
@IgnoreExtraProperties
data class WrittenTestQuestionDef(
    val questionNumber: Int = 1,
    val maxMarks: Double = 2.0,
    val competencyId: String = "",
    val competencyTitle: String = "",
    val domainColumn: String = CompetencyDomainColumn.CONCEPTUAL.name
)

@Keep
@IgnoreExtraProperties
data class WrittenTestStudentScore(
    val studentId: String = "",
    val studentName: String = "",
    val rollNo: String = "",
    val absent: Boolean = false,
    val questionMarks: Map<String, Double> = emptyMap(),
    val totalObtained: Double = 0.0,
    val percentage: Double = 0.0,
    val achievementLevel: String = CompetencyAchievementLevel.NOT_ASSESSED.name,
    val observation: String = "",
    val updatedAtMillis: Long = 0L
) {
    val levelEnum: CompetencyAchievementLevel get() = CompetencyAchievementLevel.fromNameOrDefault(achievementLevel)
}

@Keep
@IgnoreExtraProperties
data class CompetencyWrittenTest(
    val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val assessmentPeriod: String = "Unit Test",
    val testName: String = "",
    val writtenType: String = WrittenAssessmentType.SHORT_ANSWER.name,
    val className: String = "",
    val section: String = "",
    val subjectName: String = "",
    val assessmentDateIso: String = "",
    val maxMarks: Double = 20.0,
    val timeAllowedMinutes: Int = 40,
    val teacherUid: String = "",
    val teacherName: String = "",
    val questions: List<WrittenTestQuestionDef> = emptyList(),
    val studentScores: Map<String, WrittenTestStudentScore> = emptyMap(),
    val reviewStatus: String = CompetencyReviewStatus.SUBMITTED.name,
    val reviewedByUid: String = "",
    val reviewedByName: String = "",
    val reviewRemarks: String = "",
    val auditLogs: List<CompetencyAuditEntry> = emptyList(),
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
    val reviewStatusEnum: CompetencyReviewStatus get() = CompetencyReviewStatus.fromNameOrDefault(reviewStatus)
}

@Keep
@IgnoreExtraProperties
data class CompetencyRemedialPlan(
    val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val studentId: String = "",
    val studentName: String = "",
    val rollNo: String = "",
    val className: String = "",
    val section: String = "",
    val subjectName: String = "",
    val competencyId: String = "",
    val competencyTitle: String = "",
    val identifiedLearningGap: String = "",
    val proposedActivity: String = "",
    val remedialStrategy: String = "",
    val responsibleTeacherUid: String = "",
    val responsibleTeacherName: String = "",
    val startDateIso: String = "",
    val targetDateIso: String = "",
    val reassessmentDateIso: String = "",
    val baselineLevel: String = CompetencyAchievementLevel.LEVEL_1.name,
    val reassessedLevel: String = CompetencyAchievementLevel.NOT_ASSESSED.name,
    val baselineScorePct: Double = 0.0,
    val reassessedScorePct: Double = 0.0,
    val status: String = CompetencyRemedialStatus.PENDING.name,
    val finalObservation: String = "",
    val auditLogs: List<CompetencyAuditEntry> = emptyList(),
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val statusEnum: CompetencyRemedialStatus get() = CompetencyRemedialStatus.fromNameOrDefault(status)
    val baselineLevelEnum: CompetencyAchievementLevel get() = CompetencyAchievementLevel.fromNameOrDefault(baselineLevel)
    val reassessedLevelEnum: CompetencyAchievementLevel get() = CompetencyAchievementLevel.fromNameOrDefault(reassessedLevel)
}

@Keep
@IgnoreExtraProperties
data class CompetencyAssessmentSchedule(
    val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val title: String = "",
    val frequency: String = AssessmentScheduleFrequency.MONTHLY_COMPETENCY.name,
    val targetClasses: List<String> = COMPETENCY_CLASSES,
    val subjectName: String = "ALL",
    val assessmentMode: String = CompetencyAssessmentMode.ORAL.name,
    val startDateIso: String = "",
    val dueDateIso: String = "",
    val guidanceNote: String = "",
    val active: Boolean = true,
    val createdByUid: String = "",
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
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val frequencyEnum: AssessmentScheduleFrequency get() = AssessmentScheduleFrequency.fromNameOrDefault(frequency)
    val modeEnum: CompetencyAssessmentMode get() = CompetencyAssessmentMode.fromNameOrDefault(assessmentMode)
}

// =========================================================================
// SUBJECT-SPECIFIC APPLICABLE COLUMNS (N/A handling per subject!)
// =========================================================================

fun applicableDomainsForSubject(subjectName: String): Set<CompetencyDomainColumn> {
    val norm = normalizeSubjectCanonical(subjectName)
    return when (norm) {
        "English", "Hindi", "Sanskrit" -> setOf(
            CompetencyDomainColumn.LISTENING,
            CompetencyDomainColumn.SPEAKING,
            CompetencyDomainColumn.READING,
            CompetencyDomainColumn.COMPREHENSION,
            CompetencyDomainColumn.WRITING,
            CompetencyDomainColumn.CONCEPTUAL
        )
        "Mathematics" -> setOf(
            CompetencyDomainColumn.SPEAKING,
            CompetencyDomainColumn.READING,
            CompetencyDomainColumn.COMPREHENSION,
            CompetencyDomainColumn.WRITING,
            CompetencyDomainColumn.CONCEPTUAL
        )
        "EVS", "Science" -> setOf(
            CompetencyDomainColumn.LISTENING,
            CompetencyDomainColumn.SPEAKING,
            CompetencyDomainColumn.READING,
            CompetencyDomainColumn.COMPREHENSION,
            CompetencyDomainColumn.WRITING,
            CompetencyDomainColumn.CONCEPTUAL
        )
        "Social Science" -> setOf(
            CompetencyDomainColumn.SPEAKING,
            CompetencyDomainColumn.READING,
            CompetencyDomainColumn.COMPREHENSION,
            CompetencyDomainColumn.WRITING,
            CompetencyDomainColumn.CONCEPTUAL
        )
        else -> setOf(
            CompetencyDomainColumn.SPEAKING,
            CompetencyDomainColumn.READING,
            CompetencyDomainColumn.WRITING,
            CompetencyDomainColumn.CONCEPTUAL
        )
    }
}

fun normalizeSubjectCanonical(raw: String): String {
    val s = raw.trim().lowercase(Locale.ROOT)
    return when {
        s.contains("english") || s.contains("अंग्रे") -> "English"
        s.contains("hindi") || s.contains("हिंद") || s.contains("हिन्द") -> "Hindi"
        s.contains("math") || s.contains("गणित") -> "Mathematics"
        s.contains("evs") || s.contains("environ") || s.contains("पर्यावरण") -> "EVS"
        s.contains("social") || s.contains("सामाजिक") -> "Social Science"
        s.contains("science") || s.contains("विज्ञान") -> "Science"
        s.contains("sanskrit") || s.contains("संस्कृत") -> "Sanskrit"
        s.contains("computer") || s.contains("कंप्यूटर") -> "Computer Education"
        s.contains("general") || s.contains("gk") || s.contains("सामान्य") -> "General Knowledge"
        else -> raw.trim().ifBlank { "Other" }
    }
}

fun buildStableCompetencyDocId(prefix: String, ownerId: String, vararg parts: String): String {
    val cleanParts = parts.joinToString("_") { p ->
        p.trim().lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "x" }
    }
    return "${prefix}_${ownerId.take(20)}_$cleanParts".take(120)
}

/**
 * Editable, school-configured subject-specific Competency Master for Classes 1–8.
 * Never claims invented official government codes — teachers/Super Admin can add, edit, or deactivate items.
 */
object DefaultCompetencyFramework {

    fun buildSeedCatalog(ownerId: String, actorUid: String): List<CompetencyMasterItem> {
        val out = mutableListOf<CompetencyMasterItem>()
        var seq = 1

        fun add(
            subject: String,
            classes: List<String>,
            domain: CompetencyDomainColumn,
            subGroup: String,
            titleHi: String,
            titleEn: String
        ) {
            val id = buildStableCompetencyDocId("cm", ownerId, subject, seq.toString())
            out += CompetencyMasterItem(
                id = id,
                ownerId = ownerId,
                subjectName = subject,
                classRange = classes,
                domainColumn = domain.name,
                subSkillGroup = subGroup,
                titleHi = titleHi,
                titleEn = titleEn,
                description = "$subGroup — $titleEn",
                schoolConfiguredTag = "SCHOOL_CONFIGURED",
                active = true,
                sortOrder = seq++,
                createdByUid = actorUid,
                updatedByUid = actorUid
            )
        }

        val allClasses = COMPETENCY_CLASSES
        val primary = listOf("1", "2", "3", "4", "5")
        val upperPrimary = listOf("6", "7", "8")

        // A. ENGLISH
        add("English", allClasses, CompetencyDomainColumn.LISTENING, "Listening Skills", "बोली गई अंग्रेज़ी समझना", "Understands spoken English")
        add("English", allClasses, CompetencyDomainColumn.LISTENING, "Listening Skills", "सरल मौखिक निर्देशों का पालन", "Follows simple oral instructions")
        add("English", allClasses, CompetencyDomainColumn.LISTENING, "Listening Skills", "कक्षा संवाद समझना", "Understands classroom conversations")
        add("English", allClasses, CompetencyDomainColumn.LISTENING, "Listening Skills", "श्रवण गद्यांश से मुख्य जानकारी पहचानना", "Identifies important information from listening passages")
        add("English", allClasses, CompetencyDomainColumn.LISTENING, "Listening Skills", "कहानियाँ और मौखिक विवरण समझना", "Understands stories and spoken descriptions")

        add("English", allClasses, CompetencyDomainColumn.SPEAKING, "Speaking Skills", "स्वयं का परिचय देना", "Introduces himself/herself")
        add("English", allClasses, CompetencyDomainColumn.SPEAKING, "Speaking Skills", "सरल वाक्य बोलना", "Speaks simple sentences")
        add("English", allClasses, CompetencyDomainColumn.SPEAKING, "Speaking Skills", "प्रश्नों का मौखिक उत्तर देना", "Answers questions orally")
        add("English", allClasses, CompetencyDomainColumn.SPEAKING, "Speaking Skills", "संवाद में भाग लेना", "Participates in conversations")
        add("English", allClasses, CompetencyDomainColumn.SPEAKING, "Speaking Skills", "चित्र और अनुभव का वर्णन करना", "Describes pictures and experiences")
        add("English", allClasses, CompetencyDomainColumn.SPEAKING, "Speaking Skills", "परिचित शब्दों का स्पष्ट उच्चारण", "Pronounces familiar words clearly")
        add("English", allClasses, CompetencyDomainColumn.SPEAKING, "Speaking Skills", "अंग्रेज़ी में विचार व्यक्त करना", "Expresses thoughts in English")

        add("English", primary, CompetencyDomainColumn.READING, "Reading Skills", "अक्षर एवं शब्द पहचानना", "Recognizes letters and words")
        add("English", allClasses, CompetencyDomainColumn.READING, "Reading Skills", "परिचित शब्दावली पढ़ना", "Reads familiar vocabulary")
        add("English", allClasses, CompetencyDomainColumn.READING, "Reading Skills", "धाराप्रवाह वाक्य पढ़ना", "Reads sentences fluently")
        add("English", allClasses, CompetencyDomainColumn.READING, "Reading Skills", "उचित उच्चारण के साथ गद्यांश पढ़ना", "Reads passages with appropriate pronunciation")
        add("English", allClasses, CompetencyDomainColumn.READING, "Reading Skills", "उचित विराम और हावभाव के साथ पढ़ना", "Reads with appropriate pauses and expression")

        add("English", allClasses, CompetencyDomainColumn.COMPREHENSION, "Reading Comprehension", "गद्यांश का अर्थ समझना", "Understands the meaning of a passage")
        add("English", allClasses, CompetencyDomainColumn.COMPREHENSION, "Reading Comprehension", "पाठ आधारित प्रश्नों के उत्तर देना", "Answers questions based on the text")
        add("English", allClasses, CompetencyDomainColumn.COMPREHENSION, "Reading Comprehension", "मुख्य विचार पहचानना", "Identifies the main idea")
        add("English", allClasses, CompetencyDomainColumn.COMPREHENSION, "Reading Comprehension", "पात्र, घटनाएँ और विवरण पहचानना", "Identifies characters, events and important details")
        add("English", listOf("4", "5", "6", "7", "8"), CompetencyDomainColumn.COMPREHENSION, "Reading Comprehension", "सरल निष्कर्ष निकालना", "Makes simple inferences")
        add("English", allClasses, CompetencyDomainColumn.COMPREHENSION, "Reading Comprehension", "संदर्भ में शब्दावली समझना", "Understands vocabulary in context")

        add("English", primary, CompetencyDomainColumn.WRITING, "Writing Skills", "अक्षर और शब्द सही लिखना", "Writes letters and words correctly")
        add("English", allClasses, CompetencyDomainColumn.WRITING, "Writing Skills", "सार्थक वाक्य लिखना", "Writes meaningful sentences")
        add("English", allClasses, CompetencyDomainColumn.WRITING, "Writing Skills", "सही वर्तनी का प्रयोग", "Uses correct spelling")
        add("English", allClasses, CompetencyDomainColumn.WRITING, "Writing Skills", "शब्दों को व्यवस्थित कर वाक्य बनाना", "Arranges words into sentences")
        add("English", listOf("3", "4", "5", "6", "7", "8"), CompetencyDomainColumn.WRITING, "Writing Skills", "लघु अनुच्छेद लिखना", "Writes short paragraphs")
        add("English", allClasses, CompetencyDomainColumn.WRITING, "Writing Skills", "विराम चिह्न एवं आधारभूत व्याकरण", "Uses punctuation and basic grammar")
        add("English", allClasses, CompetencyDomainColumn.WRITING, "Writing Skills", "लिखकर विचार व्यक्त करना", "Expresses ideas in writing")

        // B. HINDI
        add("Hindi", allClasses, CompetencyDomainColumn.LISTENING, "सुनना", "मौखिक निर्देशों को समझना", "Understands oral instructions")
        add("Hindi", allClasses, CompetencyDomainColumn.LISTENING, "सुनना", "कहानी या कविता सुनकर समझना", "Listens and understands stories or poems")
        add("Hindi", allClasses, CompetencyDomainColumn.LISTENING, "सुनना", "सुनी गई बातों के मुख्य भाव को पहचानना", "Identifies key theme from spoken content")

        add("Hindi", allClasses, CompetencyDomainColumn.SPEAKING, "बोलना", "स्पष्ट रूप से बोलना", "Speaks clearly")
        add("Hindi", allClasses, CompetencyDomainColumn.SPEAKING, "बोलना", "अपने विचार व्यक्त करना", "Expresses own thoughts")
        add("Hindi", allClasses, CompetencyDomainColumn.SPEAKING, "बोलना", "प्रश्नों का मौखिक उत्तर देना", "Answers questions orally")
        add("Hindi", allClasses, CompetencyDomainColumn.SPEAKING, "बोलना", "कहानी सुनाना", "Narrates stories")
        add("Hindi", allClasses, CompetencyDomainColumn.SPEAKING, "बोलना", "कविता पाठ करना", "Recites poems")
        add("Hindi", allClasses, CompetencyDomainColumn.SPEAKING, "बोलना", "संवाद में भाग लेना", "Participates in dialogue")

        add("Hindi", primary, CompetencyDomainColumn.READING, "पढ़ना", "वर्ण एवं शब्द पहचानना", "Recognizes Hindi letters and words")
        add("Hindi", allClasses, CompetencyDomainColumn.READING, "पढ़ना", "शुद्ध उच्चारण के साथ पढ़ना", "Reads with accurate pronunciation")
        add("Hindi", allClasses, CompetencyDomainColumn.READING, "पढ़ना", "उचित गति और विराम के साथ पढ़ना", "Reads with proper pace and pauses")
        add("Hindi", allClasses, CompetencyDomainColumn.READING, "पढ़ना", "गद्य एवं पद्य पाठ करना", "Reads prose and poetry")

        add("Hindi", allClasses, CompetencyDomainColumn.COMPREHENSION, "पढ़कर समझना", "पाठ का भाव समझना", "Understands meaning of text")
        add("Hindi", allClasses, CompetencyDomainColumn.COMPREHENSION, "पढ़कर समझना", "प्रश्नों के उत्तर देना", "Answers text-based questions")
        add("Hindi", allClasses, CompetencyDomainColumn.COMPREHENSION, "पढ़कर समझना", "मुख्य विचार पहचानना", "Identifies central idea")
        add("Hindi", allClasses, CompetencyDomainColumn.COMPREHENSION, "पढ़कर समझना", "शब्दार्थ एवं संदर्भ समझना", "Understands vocabulary and context")
        add("Hindi", allClasses, CompetencyDomainColumn.COMPREHENSION, "पढ़कर समझना", "घटनाओं का क्रम बताना", "Sequences events logically")

        add("Hindi", allClasses, CompetencyDomainColumn.WRITING, "लिखना", "शुद्ध शब्द लेखन", "Accurate word spelling")
        add("Hindi", allClasses, CompetencyDomainColumn.WRITING, "लिखना", "वाक्य निर्माण", "Sentence construction")
        add("Hindi", listOf("3", "4", "5", "6", "7", "8"), CompetencyDomainColumn.WRITING, "लिखना", "अनुच्छेद लेखन", "Paragraph writing")
        add("Hindi", allClasses, CompetencyDomainColumn.WRITING, "लिखना", "श्रुतलेख", "Dictation")
        add("Hindi", allClasses, CompetencyDomainColumn.WRITING, "लिखना", "व्याकरण का प्रयोग", "Grammar usage")
        add("Hindi", allClasses, CompetencyDomainColumn.WRITING, "लिखना", "अपने विचार लिखकर व्यक्त करना", "Expresses ideas in writing")

        // C. MATHEMATICS (17 competencies)
        add("Mathematics", primary, CompetencyDomainColumn.READING, "Number Sense", "संख्या पहचान", "Number recognition")
        add("Mathematics", allClasses, CompetencyDomainColumn.WRITING, "Number Sense", "संख्या पढ़ना एवं लिखना", "Number reading and writing")
        add("Mathematics", allClasses, CompetencyDomainColumn.CONCEPTUAL, "Number Sense", "स्थानीय मान की समझ", "Place value understanding")
        add("Mathematics", allClasses, CompetencyDomainColumn.CONCEPTUAL, "Operations", "जोड़ (योग)", "Addition")
        add("Mathematics", allClasses, CompetencyDomainColumn.CONCEPTUAL, "Operations", "घटाव (व्यवकलन)", "Subtraction")
        add("Mathematics", allClasses, CompetencyDomainColumn.CONCEPTUAL, "Operations", "गुणा", "Multiplication")
        add("Mathematics", listOf("3", "4", "5", "6", "7", "8"), CompetencyDomainColumn.CONCEPTUAL, "Operations", "भाग", "Division")
        add("Mathematics", allClasses, CompetencyDomainColumn.SPEAKING, "Mental Math", "मानसिक गणित", "Mental mathematics")
        add("Mathematics", allClasses, CompetencyDomainColumn.CONCEPTUAL, "Reasoning", "गणितीय तर्क", "Mathematical reasoning")
        add("Mathematics", allClasses, CompetencyDomainColumn.CONCEPTUAL, "Patterns", "पैटर्न पहचानना", "Pattern recognition")
        add("Mathematics", allClasses, CompetencyDomainColumn.CONCEPTUAL, "Measurement", "मापन की समझ", "Measurement")
        add("Mathematics", allClasses, CompetencyDomainColumn.CONCEPTUAL, "Geometry", "ज्यामिति", "Geometry")
        add("Mathematics", listOf("4", "5", "6", "7", "8"), CompetencyDomainColumn.CONCEPTUAL, "Fractions", "भिन्न की समझ", "Fractions")
        add("Mathematics", allClasses, CompetencyDomainColumn.COMPREHENSION, "Problem Solving", "समस्या समाधान", "Problem solving")
        add("Mathematics", allClasses, CompetencyDomainColumn.CONCEPTUAL, "Conceptual", "गणितीय अवधारणाओं की समझ", "Understanding mathematical concepts")
        add("Mathematics", allClasses, CompetencyDomainColumn.SPEAKING, "Oral Procedure", "गणितीय प्रक्रिया मौखिक समझाना", "Explaining mathematical procedures orally")
        add("Mathematics", allClasses, CompetencyDomainColumn.CONCEPTUAL, "Application", "दैनिक जीवन में गणित का अनुप्रयोग", "Applying mathematical concepts in daily life")

        // D. EVS (Classes 1-5)
        add("EVS", primary, CompetencyDomainColumn.CONCEPTUAL, "Observation", "अवलोकन कौशल", "Observation skills")
        add("EVS", primary, CompetencyDomainColumn.CONCEPTUAL, "Surroundings", "परिवेश की पहचान", "Identification of surroundings")
        add("EVS", primary, CompetencyDomainColumn.CONCEPTUAL, "Nature", "पौधों एवं जंतुओं की समझ", "Understanding plants and animals")
        add("EVS", primary, CompetencyDomainColumn.CONCEPTUAL, "Community", "परिवार एवं समुदाय जागरूकता", "Family and community awareness")
        add("EVS", primary, CompetencyDomainColumn.CONCEPTUAL, "Health", "स्वास्थ्य एवं स्वच्छता", "Health and hygiene")
        add("EVS", primary, CompetencyDomainColumn.CONCEPTUAL, "Environment", "पर्यावरण जागरूकता", "Environmental awareness")
        add("EVS", primary, CompetencyDomainColumn.SPEAKING, "Inquiry", "प्रश्न पूछना", "Asking questions")
        add("EVS", primary, CompetencyDomainColumn.SPEAKING, "Oral Expression", "अवलोकनों को मौखिक समझाना", "Explaining observations orally")
        add("EVS", primary, CompetencyDomainColumn.READING, "Visuals", "चित्र एवं आरेख समझना", "Understanding pictures and diagrams")
        add("EVS", primary, CompetencyDomainColumn.CONCEPTUAL, "Activity", "गतिविधि आधारित अधिगम", "Activity-based learning")
        add("EVS", primary, CompetencyDomainColumn.CONCEPTUAL, "Application", "अवधारणाओं का व्यावहारिक अनुप्रयोग", "Practical application of concepts")

        // E. SCIENCE (Classes 6-8)
        add("Science", upperPrimary, CompetencyDomainColumn.CONCEPTUAL, "Observation", "वैज्ञानिक अवलोकन", "Scientific observation")
        add("Science", upperPrimary, CompetencyDomainColumn.CONCEPTUAL, "Concepts", "अवधारणात्मक समझ", "Conceptual understanding")
        add("Science", upperPrimary, CompetencyDomainColumn.CONCEPTUAL, "Classification", "वर्गीकरण कौशल", "Classification")
        add("Science", upperPrimary, CompetencyDomainColumn.CONCEPTUAL, "Processes", "वस्तुओं एवं प्रक्रियाओं की पहचान", "Identifying objects and processes")
        add("Science", upperPrimary, CompetencyDomainColumn.READING, "Diagrams", "आरेख समझना", "Understanding diagrams")
        add("Science", upperPrimary, CompetencyDomainColumn.READING, "Vocabulary", "वैज्ञानिक शब्दावली", "Scientific vocabulary")
        add("Science", upperPrimary, CompetencyDomainColumn.SPEAKING, "Inquiry", "प्रश्न पूछना", "Asking questions")
        add("Science", upperPrimary, CompetencyDomainColumn.CONCEPTUAL, "Hypothesis", "सरल परिकल्पना बनाना", "Forming simple hypotheses")
        add("Science", upperPrimary, CompetencyDomainColumn.SPEAKING, "Oral Explanation", "वैज्ञानिक अवधारणाएँ मौखिक समझाना", "Explaining scientific concepts orally")
        add("Science", upperPrimary, CompetencyDomainColumn.CONCEPTUAL, "Experiments", "प्रायोगिक एवं प्रयोगात्मक कौशल", "Practical and experimental skills")
        add("Science", upperPrimary, CompetencyDomainColumn.WRITING, "Diagram Labelling", "चित्र बनाना एवं नामांकन", "Drawing and labelling diagrams")
        add("Science", upperPrimary, CompetencyDomainColumn.CONCEPTUAL, "Application", "दैनिक जीवन में विज्ञान का उपयोग", "Applying scientific knowledge to daily life")

        // F. SOCIAL SCIENCE (Classes 6-8)
        add("Social Science", upperPrimary, CompetencyDomainColumn.CONCEPTUAL, "History", "ऐतिहासिक घटनाओं की समझ", "Understanding historical events")
        add("Social Science", upperPrimary, CompetencyDomainColumn.CONCEPTUAL, "Geography", "भौगोलिक अवधारणाओं की समझ", "Understanding geographical concepts")
        add("Social Science", upperPrimary, CompetencyDomainColumn.READING, "Maps", "मानचित्र पठन", "Map reading")
        add("Social Science", upperPrimary, CompetencyDomainColumn.CONCEPTUAL, "Society", "समाज एवं संस्थाओं की समझ", "Understanding society and institutions")
        add("Social Science", upperPrimary, CompetencyDomainColumn.CONCEPTUAL, "Civics", "नागरिक जागरूकता", "Civic awareness")
        add("Social Science", upperPrimary, CompetencyDomainColumn.CONCEPTUAL, "Awareness", "पर्यावरणीय एवं सामाजिक जागरूकता", "Environmental and social awareness")
        add("Social Science", upperPrimary, CompetencyDomainColumn.COMPREHENSION, "Chronology", "कालक्रम की समझ", "Chronological understanding")
        add("Social Science", upperPrimary, CompetencyDomainColumn.READING, "Visual Interpretation", "मानचित्र, चित्र एवं चार्ट विश्लेषण", "Interpreting maps, pictures and charts")
        add("Social Science", upperPrimary, CompetencyDomainColumn.SPEAKING, "Explanation", "अवधारणाओं की व्याख्या", "Explaining concepts")
        add("Social Science", upperPrimary, CompetencyDomainColumn.COMPREHENSION, "Critical Thinking", "विश्लेषणात्मक एवं आलोचनात्मक चिंतन", "Analytical and critical thinking")
        add("Social Science", upperPrimary, CompetencyDomainColumn.CONCEPTUAL, "Application", "कक्षा अधिगम को दैनिक जीवन से जोड़ना", "Connecting classroom learning with daily life")

        return out
    }
}
