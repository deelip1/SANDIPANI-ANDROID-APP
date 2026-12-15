package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CounselingLanguageMode(val labelHi: String, val labelEn: String, val chipLabel: String) {
    BILINGUAL("द्विभाषी (हिन्दी + English)", "Bilingual (Hindi + English)", "हिन्दी + EN"),
    HINDI("केवल हिन्दी", "Hindi Only", "हिन्दी"),
    ENGLISH("English Only", "English Only", "English");

    fun pick(hi: String, en: String): String = when (this) {
        HINDI -> hi.ifBlank { en }
        ENGLISH -> en.ifBlank { hi }
        BILINGUAL -> if (hi.isNotBlank() && en.isNotBlank()) "$hi\n$en" else hi.ifBlank { en }
    }

    fun pickInline(hi: String, en: String): String = when (this) {
        HINDI -> hi.ifBlank { en }
        ENGLISH -> en.ifBlank { hi }
        BILINGUAL -> if (hi.isNotBlank() && en.isNotBlank()) "$hi ($en)" else hi.ifBlank { en }
    }
}

enum class PsychometricBatteryType(
    val labelHi: String,
    val labelEn: String,
    val shortBadge: String
) {
    COMPLETE_30Q(
        "संपूर्ण 30-प्रश्न मनोवैज्ञानिक मूल्यांकन",
        "Complete 30-Question Assessment",
        "All 30Q"
    ),
    CAREER_RIASEC(
        "बैटरी A: करियर (RIASEC) एवं बहु-बुद्धिमत्ता",
        "Battery A: Career (RIASEC) & Multiple Intelligences",
        "Career / RIASEC"
    ),
    PERSONALITY_EQ_PEER(
        "बैटरी B: व्यक्तित्व (OCEAN), EQ व सहपाठी समायोजन",
        "Battery B: Personality (OCEAN), EQ & Peer Harmony",
        "EQ & Peer"
    ),
    LEARNING_VARK_MOTIVATION(
        "बैटरी C: सीखने की शैली (VARK) व अध्ययन निदान",
        "Battery C: VARK Learning Style & Study Barriers",
        "VARK & Study"
    ),
    CUSTOM(
        "कस्टम प्रश्नावली (Counselor Custom)",
        "Custom Counselor Questionnaire",
        "Custom"
    );

    companion object {
        fun safeValueOf(raw: String?): PsychometricBatteryType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: COMPLETE_30Q
    }
}

enum class PsychometricQuestionType(val labelHi: String, val labelEn: String) {
    LIKERT_5("5-बिंदु लिकर्ट पैमाना (1–5)", "5-Point Likert Scale (1–5)"),
    YES_NO_SOMETIMES("हाँ / कभी-कभी / नहीं", "Yes / Sometimes / No"),
    MCQ("बहुविकल्पीय (MCQ)", "Multiple Choice (MCQ)");

    companion object {
        fun safeValueOf(raw: String?): PsychometricQuestionType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LIKERT_5
    }
}

enum class PsychometricDomain(
    val code: String,
    val labelHi: String,
    val labelEn: String,
    val battery: PsychometricBatteryType
) {
    RIASEC_R("R", "व्यावहारिक / यथार्थवादी (Realistic)", "Realistic (Hands-on)", PsychometricBatteryType.CAREER_RIASEC),
    RIASEC_I("I", "अन्वेषी / वैज्ञानिक (Investigative)", "Investigative (Analytical)", PsychometricBatteryType.CAREER_RIASEC),
    RIASEC_A("A", "कलात्मक / रचनात्मक (Artistic)", "Artistic (Creative)", PsychometricBatteryType.CAREER_RIASEC),
    RIASEC_S("S", "सामाजिक / सहयोगी (Social)", "Social (Helping)", PsychometricBatteryType.CAREER_RIASEC),
    RIASEC_E("E", "उद्यमी / नेतृत्वकारी (Enterprising)", "Enterprising (Leadership)", PsychometricBatteryType.CAREER_RIASEC),
    RIASEC_C("C", "व्यवस्थित / पारंपरिक (Conventional)", "Conventional (Organized)", PsychometricBatteryType.CAREER_RIASEC),
    PERSONALITY_EQ("EQ", "व्यक्तित्व एवं भावनात्मक बुद्धिमत्ता", "Personality & Emotional Intelligence", PsychometricBatteryType.PERSONALITY_EQ_PEER),
    PEER_CONFLICT("PEER", "सहपाठी संबंध एवं समायोजन", "Peer Harmony & School Adjustment", PsychometricBatteryType.PERSONALITY_EQ_PEER),
    VARK_V("V", "दृश्य शिक्षार्थी (Visual)", "Visual Learner", PsychometricBatteryType.LEARNING_VARK_MOTIVATION),
    VARK_A("A_L", "श्रव्य शिक्षार्थी (Auditory)", "Auditory Learner", PsychometricBatteryType.LEARNING_VARK_MOTIVATION),
    VARK_R("R_L", "पठन/लेखन शिक्षार्थी (Reading/Writing)", "Reading/Writing Learner", PsychometricBatteryType.LEARNING_VARK_MOTIVATION),
    VARK_K("K", "प्रयोगात्मक शिक्षार्थी (Kinesthetic)", "Kinesthetic Learner", PsychometricBatteryType.LEARNING_VARK_MOTIVATION),
    MOTIVATION_BARRIER("MOT", "अध्ययन प्रेरणा व सीखने की बाधाएँ", "Academic Motivation & Learning Barriers", PsychometricBatteryType.LEARNING_VARK_MOTIVATION);

    companion object {
        fun safeValueOf(raw: String?): PsychometricDomain =
            entries.firstOrNull {
                it.name.equals(raw?.trim(), ignoreCase = true) ||
                    it.code.equals(raw?.trim(), ignoreCase = true)
            } ?: PERSONALITY_EQ
    }
}

enum class CounselingCaseCategory(val labelHi: String, val labelEn: String) {
    INDIVIDUAL_COUNSELING("व्यक्तिगत परामर्श (Individual Counseling)", "Individual Counseling"),
    PEER_CONFLICT_MEDIATION("सहपाठी विवाद मध्यस्थता (Peer-Conflict Mediation)", "Peer-Conflict Mediation"),
    SUBJECT_DISINTEREST_INTERVENTION("विषय अरुचि एवं उपचारात्मक योजना", "Subject Disinterest Intervention"),
    EXAM_ANXIETY("परीक्षा तनाव एवं चिंता प्रबंधन", "Exam Anxiety Support"),
    CAREER_GUIDANCE("करियर व संकाय मार्गदर्शन", "Career & Stream Guidance"),
    FAMILY_SUPPORT("पारिवारिक व भावनात्मक सहयोग", "Family & Emotional Support");

    companion object {
        fun safeValueOf(raw: String?): CounselingCaseCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: INDIVIDUAL_COUNSELING
    }
}

enum class CounselingFollowUpStatus(val labelHi: String, val labelEn: String) {
    OPEN("खुला / सक्रिय (Open)", "Open"),
    IN_PROGRESS("प्रगति पर (In Progress)", "In Progress"),
    RESOLVED("समाधान पूर्ण (Resolved)", "Resolved");

    companion object {
        fun safeValueOf(raw: String?): CounselingFollowUpStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: OPEN
    }
}

enum class PtmAttendanceType(val labelHi: String, val labelEn: String) {
    FATHER("पिता (Father)", "Father"),
    MOTHER("माता (Mother)", "Mother"),
    GUARDIAN("अभिभावक (Guardian)", "Guardian"),
    ABSENT("अनुपस्थित (Absent)", "Absent");

    companion object {
        fun safeValueOf(raw: String?): PtmAttendanceType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ABSENT
    }
}

enum class PtmStreamConsentStatus(val labelHi: String, val labelEn: String) {
    AGREED("सहमति प्राप्त (Agreed)", "Agreed"),
    NEEDS_DISCUSSION("पुनः चर्चा आवश्यक (Needs Discussion)", "Needs Discussion"),
    PENDING("लंबित (Pending)", "Pending"),
    NOT_APPLICABLE("लागू नहीं (कक्षा 1–8)", "Not Applicable (Class 1–8)");

    companion object {
        fun safeValueOf(raw: String?): PtmStreamConsentStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

data class PsychometricQuestion(
    val id: String = "",
    val questionNo: Int = 1,
    val domain: String = PsychometricDomain.RIASEC_R.name,
    val textHi: String = "",
    val textEn: String = "",
    val reverseScored: Boolean = false,
    val questionType: String = PsychometricQuestionType.LIKERT_5.name,
    val optionsHi: List<String> = emptyList(),
    val optionsEn: List<String> = emptyList(),
    val wingTarget: String = "ALL" // ALL, MIDDLE_6_8, SECONDARY_9_12
) {
    val domainEnum: PsychometricDomain
        get() = PsychometricDomain.safeValueOf(domain)

    val questionTypeEnum: PsychometricQuestionType
        get() = PsychometricQuestionType.safeValueOf(questionType)

    fun toMap(): Map<String, Any> = mapOf(
        "id" to id.take(40),
        "questionNo" to questionNo,
        "domain" to domainEnum.name,
        "textHi" to textHi.take(400),
        "textEn" to textEn.take(400),
        "reverseScored" to reverseScored,
        "questionType" to questionTypeEnum.name,
        "optionsHi" to optionsHi.take(6).map { it.take(120) },
        "optionsEn" to optionsEn.take(6).map { it.take(120) },
        "wingTarget" to wingTarget.take(30)
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any>): PsychometricQuestion = PsychometricQuestion(
            id = (map["id"] as? String).orEmpty(),
            questionNo = (map["questionNo"] as? Number)?.toInt() ?: 1,
            domain = (map["domain"] as? String) ?: PsychometricDomain.PERSONALITY_EQ.name,
            textHi = (map["textHi"] as? String).orEmpty(),
            textEn = (map["textEn"] as? String).orEmpty(),
            reverseScored = (map["reverseScored"] as? Boolean) ?: false,
            questionType = (map["questionType"] as? String) ?: PsychometricQuestionType.LIKERT_5.name,
            optionsHi = (map["optionsHi"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
            optionsEn = (map["optionsEn"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
            wingTarget = (map["wingTarget"] as? String) ?: "ALL"
        )
    }
}

/**
 * Firestore document in `/psychometric_tests/{testId}` for built-in & counselor-authored custom tests.
 */
@Keep
@IgnoreExtraProperties
data class PsychometricTestTemplate(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val titleHi: String = "",
    val titleEn: String = "",
    val batteryType: String = PsychometricBatteryType.CUSTOM.name,
    val wingTarget: String = "ALL",
    val descriptionHi: String = "",
    val descriptionEn: String = "",
    val builtIn: Boolean = false,
    val active: Boolean = true,
    val questions: List<Map<String, Any>> = emptyList(),
    val createdByUid: String = "",
    val createdByName: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val batteryTypeEnum: PsychometricBatteryType
        get() = PsychometricBatteryType.safeValueOf(batteryType)

    val parsedQuestions: List<PsychometricQuestion>
        get() = questions.mapIndexed { idx, raw ->
            PsychometricQuestion.fromMap(raw).let { q ->
                if (q.id.isBlank()) q.copy(id = "CQ${idx + 1}", questionNo = idx + 1) else q
            }
        }.sortedBy { it.questionNo }
}

/**
 * Firestore document in `/student_psychometric_results/{resultId}` storing scored responses,
 * RIASEC/MI/OCEAN/EQ/Peer/VARK/Motivation analytics, early-warning flags, and bilingual roadmaps.
 */
@Keep
@IgnoreExtraProperties
data class StudentPsychometricResult(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val scholarNo: String = "",
    val className: String = "",
    val section: String = "",
    val wing: String = "",
    val testId: String = "builtin_sandipani_30q",
    val testTitleHi: String = "संपूर्ण 30-प्रश्न मनोवैज्ञानिक एवं करियर मूल्यांकन",
    val testTitleEn: String = "Complete 30-Question Psychometric & Career Assessment",
    val batteryType: String = PsychometricBatteryType.COMPLETE_30Q.name,
    val attemptMode: String = "COUNSELOR_ASSISTED", // STUDENT_SELF or COUNSELOR_ASSISTED
    val languageUsed: String = CounselingLanguageMode.BILINGUAL.name,
    val attemptStatus: String = "COMPLETED", // IN_PROGRESS or COMPLETED
    val attemptDateIso: String = "",
    val answeredCount: Int = 0,
    val totalQuestions: Int = 30,
    val answersMap: Map<String, Int> = emptyMap(),
    // Battery A: Career RIASEC + Multiple Intelligences
    val riasecScores: Map<String, Int> = emptyMap(),
    val top3RiasecCode: String = "",
    val recommendedStreams: List<String> = emptyList(),
    val recommendedSubjects: List<String> = emptyList(),
    val recommendedActivities: List<String> = emptyList(),
    val multipleIntelligences: Map<String, Int> = emptyMap(),
    val topIntelligences: List<String> = emptyList(),
    // Battery B: Personality OCEAN + EQ + Peer Harmony + Adjustment
    val oceanScores: Map<String, Int> = emptyMap(),
    val eqScore: Int = 0,
    val selfEsteemScore: Int = 0,
    val peerHarmonyScore: Int = 0,
    val homeAdjustmentScore: Int = 0,
    val schoolAdjustmentScore: Int = 0,
    val emotionalAdjustmentScore: Int = 0,
    // Battery C: VARK + Motivation & Learning Barriers
    val varkScores: Map<String, Int> = emptyMap(),
    val dominantVark: String = "Visual",
    val academicMotivationScore: Int = 0,
    val examAnxietyRisk: Int = 0,
    val peerConflictRisk: Int = 0,
    val isolationRisk: Int = 0,
    val subjectDisinterestRisk: Int = 0,
    val digitalDistractionRisk: Int = 0,
    val earlyWarningFlags: List<String> = emptyList(),
    val remedialRecommended: Boolean = false,
    // Bilingual Narrative Summaries
    val executiveSummaryHi: String = "",
    val executiveSummaryEn: String = "",
    val studyActionPlanHi: String = "",
    val studyActionPlanEn: String = "",
    val careerRoadmapHi: String = "",
    val careerRoadmapEn: String = "",
    val conductedByUid: String = "",
    val conductedByName: String = "",
    val createdByUid: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Firestore document in `/counseling_case_notes/{noteId}` — STRICTLY CONFIDENTIAL.
 * Readable & writable ONLY by authorized School Counselor/Mentor, Principal, Admin, and Super Admin.
 */
@Keep
@IgnoreExtraProperties
data class CounselingCaseNote(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val scholarNo: String = "",
    val className: String = "",
    val section: String = "",
    val sessionDateIso: String = "",
    val category: String = CounselingCaseCategory.INDIVIDUAL_COUNSELING.name,
    val confidentialityLevel: String = "CONFIDENTIAL_COUNSELOR_PRINCIPAL",
    val summaryNotes: String = "",
    val peerInvolvedNames: String = "",
    val triggerIdentified: String = "",
    val interventionPlan: String = "",
    val remedialLinked: Boolean = false,
    val followUpDateIso: String = "",
    val followUpStatus: String = CounselingFollowUpStatus.OPEN.name,
    val counselorUid: String = "",
    val counselorName: String = "",
    val createdByUid: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: CounselingCaseCategory
        get() = CounselingCaseCategory.safeValueOf(category)

    val followUpStatusEnum: CounselingFollowUpStatus
        get() = CounselingFollowUpStatus.safeValueOf(followUpStatus)
}

/**
 * Firestore document in `/ptm_counseling_records/{recordId}` integrating PTM attendance,
 * side-by-side psychometric + academic summary, parent feedback, stream consent, and follow-up plan.
 */
@Keep
@IgnoreExtraProperties
data class PtmCounselingRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ptmDateIso: String = "",
    val academicSession: String = "2026-27",
    val wing: String = "",
    val className: String = "",
    val section: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val scholarNo: String = "",
    val parentMobile: String = "",
    val attendedBy: String = PtmAttendanceType.FATHER.name,
    val guardianName: String = "",
    val academicPercentSnapshot: Double = 0.0,
    val attendancePercentSnapshot: Double = 0.0,
    val linkedPsychometricResultId: String = "",
    val recommendedStreamSnapshot: String = "",
    val dominantVarkSnapshot: String = "",
    val peerAdjustmentSummary: String = "",
    val parentFeedback: String = "",
    val streamConsentStatus: String = PtmStreamConsentStatus.PENDING.name,
    val preferredStreamByParent: String = "",
    val jointActionPlanItems: List<String> = emptyList(),
    val customActionPlan: String = "",
    val parentAcknowledged: Boolean = false,
    val followUpDateIso: String = "",
    val followUpCompleted: Boolean = false,
    val conductedByUid: String = "",
    val conductedByName: String = "",
    val createdByUid: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val attendedByEnum: PtmAttendanceType
        get() = PtmAttendanceType.safeValueOf(attendedBy)

    val streamConsentEnum: PtmStreamConsentStatus
        get() = PtmStreamConsentStatus.safeValueOf(streamConsentStatus)
}
