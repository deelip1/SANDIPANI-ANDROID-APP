package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

val LESSON_PLAN_CLASSES: List<String> = SCHOOL_CLASSES

fun normalizeLessonPlanClassName(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return "6"
    val strippedPrefix = trimmed
        .removePrefix("Class ")
        .removePrefix("class ")
        .removePrefix("कक्षा ")
        .trim()
    val matchedCanonical = SCHOOL_CLASSES.firstOrNull { it.equals(strippedPrefix, ignoreCase = true) }
    if (matchedCanonical != null) return matchedCanonical
    return strippedPrefix.take(24).ifBlank { "6" }
}

fun lessonPlanClassSortOrder(className: String): Int {
    val norm = normalizeLessonPlanClassName(className)
    val idx = SCHOOL_CLASSES.indexOfFirst { it.equals(norm, ignoreCase = true) }
    if (idx >= 0) return idx
    return 100 + (norm.filter { it.isDigit() }.toIntOrNull() ?: 99)
}

val LESSON_PLAN_SUBJECTS_PRE_PRIMARY: List<String> = listOf(
    "बालवाटिका गतिविधि (Pre-Primary Activities)",
    "हिंदी प्रारंभिक (Early Hindi)",
    "अंग्रेजी प्रारंभिक (Early English)",
    "संख्या ज्ञान एवं खेल (Early Numeracy)",
    "कला, गीत एवं कहानी (Art, Rhymes & Stories)"
)

val LESSON_PLAN_SUBJECTS_PRIMARY: List<String> = listOf(
    "हिंदी (Hindi)",
    "अंग्रेजी (English)",
    "गणित (Mathematics)",
    "पर्यावरण अध्ययन (EVS)"
)

val LESSON_PLAN_SUBJECTS_MIDDLE: List<String> = listOf(
    "हिंदी (Hindi)",
    "अंग्रेजी (English)",
    "गणित (Mathematics)",
    "विज्ञान (Science)",
    "सामाजिक विज्ञान (Social Science)",
    "संस्कृत (Sanskrit)"
)

val LESSON_PLAN_SUBJECTS_HIGH_SCHOOL: List<String> = listOf(
    "हिंदी (Hindi)",
    "अंग्रेजी (English)",
    "गणित (Mathematics)",
    "विज्ञान (Science)",
    "सामाजिक विज्ञान (Social Science)",
    "संस्कृत (Sanskrit)",
    "कंप्यूटर / IT (Information Technology)"
)

val LESSON_PLAN_SUBJECTS_HIGHER_SECONDARY: List<String> = listOf(
    "हिंदी (Hindi)",
    "अंग्रेजी (English)",
    "भौतिक विज्ञान (Physics)",
    "रसायन विज्ञान (Chemistry)",
    "जीव विज्ञान (Biology)",
    "गणित (Mathematics)",
    "लेखाशास्त्र (Accountancy)",
    "व्यवसाय अध्ययन (Business Studies)",
    "अर्थशास्त्र (Economics)",
    "इतिहास (History)",
    "भूगोल (Geography)",
    "राजनीति विज्ञान (Political Science)",
    "कंप्यूटर विज्ञान (Computer Science)",
    "संस्कृत (Sanskrit)"
)

val LESSON_PLAN_ALL_SUBJECTS: List<String> = (
    LESSON_PLAN_SUBJECTS_PRE_PRIMARY +
        LESSON_PLAN_SUBJECTS_PRIMARY +
        LESSON_PLAN_SUBJECTS_MIDDLE +
        LESSON_PLAN_SUBJECTS_HIGH_SCHOOL +
        LESSON_PLAN_SUBJECTS_HIGHER_SECONDARY +
        listOf("अन्य विषय (Other)")
    ).distinct()

fun defaultLessonPlanSubjectsForClass(className: String): List<String> {
    val norm = normalizeLessonPlanClassName(className)
    if (norm.equals("Nursery", ignoreCase = true) ||
        norm.equals("LKG", ignoreCase = true) ||
        norm.equals("UKG", ignoreCase = true) ||
        norm.equals("KG-1", ignoreCase = true) ||
        norm.equals("KG-2", ignoreCase = true)
    ) {
        return LESSON_PLAN_SUBJECTS_PRE_PRIMARY
    }
    val digit = norm.toIntOrNull() ?: return LESSON_PLAN_SUBJECTS_MIDDLE
    return when (digit) {
        in 1..5 -> LESSON_PLAN_SUBJECTS_PRIMARY
        in 6..8 -> LESSON_PLAN_SUBJECTS_MIDDLE
        in 9..10 -> LESSON_PLAN_SUBJECTS_HIGH_SCHOOL
        in 11..12 -> LESSON_PLAN_SUBJECTS_HIGHER_SECONDARY
        else -> LESSON_PLAN_SUBJECTS_MIDDLE
    }
}

enum class InstructionMedium(val labelHi: String, val labelEn: String) {
    HINDI("हिंदी माध्यम", "Hindi Medium"),
    ENGLISH("अंग्रेजी माध्यम", "English Medium"),
    BILINGUAL("द्विभाषी (हिंदी + English)", "Bilingual");

    companion object {
        fun fromString(raw: String?): InstructionMedium =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: HINDI
    }
}

enum class LessonType(val labelHi: String, val labelEn: String) {
    NEW_TOPIC("नया विषय", "New Topic"),
    REVISION("पुनरावृत्ति", "Revision"),
    PRACTICE("अभ्यास", "Practice"),
    ASSESSMENT("मूल्यांकन", "Assessment"),
    ACTIVITY_BASED("गतिविधि आधारित", "Activity-based Learning");

    companion object {
        fun fromString(raw: String?): LessonType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: NEW_TOPIC
    }
}

enum class LessonPlanFormatMode(val labelHi: String, val subtitleHi: String) {
    BRIEF_DIARY(
        labelHi = "संक्षिप्त शिक्षक डायरी",
        subtitleHi = "1 पृष्ठ डायरी एंट्री हेतु छोटे व व्यावहारिक हिंदी वाक्य"
    ),
    DETAILED(
        labelHi = "विस्तृत पाठ योजना",
        subtitleHi = "सभी 19 बिंदु, शिक्षण प्रक्रिया, मूल्यांकन व उपचारात्मक सहयोग"
    );

    companion object {
        fun fromString(raw: String?): LessonPlanFormatMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: BRIEF_DIARY
    }
}

enum class LessonSourceMode(val labelHi: String) {
    MANUAL("मैनुअल विषय"),
    SYLLABUS_PICK("MP बोर्ड / NCERT पाठ्यक्रम"),
    UPLOADED_PDF("अपलोड अध्याय PDF"),
    UPLOADED_IMAGES("अपलोड पाठ्यपुस्तक फोटो"),
    CAMERA_CAPTURE("कैमरा पाठ्यपुस्तक फोटो");

    companion object {
        fun fromString(raw: String?): LessonSourceMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MANUAL
    }
}

enum class SyllabusVerificationStatus(val badgeHi: String) {
    VERIFIED_SYLLABUS("MP बोर्ड / NCERT पाठ्यक्रम सूची से मेल"),
    SOURCE_UPLOADED("अपलोड पाठ्यपुस्तक सामग्री पर आधारित"),
    TEACHER_VERIFY_REQUIRED("कृपया पाठ्यक्रम व अध्याय का मिलान सत्यापित करें");

    companion object {
        fun fromString(raw: String?): SyllabusVerificationStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: TEACHER_VERIFY_REQUIRED
    }
}

/**
 * Editable MP Board / NCERT Syllabus chapter record stored in Firestore `lesson_syllabus_chapters`
 * (merged with curated built-in defaults for Classes 1–8).
 */
@Keep
@IgnoreExtraProperties
data class SyllabusChapterEntry(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val className: String = "6",
    val subjectName: String = "गणित (Mathematics)",
    val textbookName: String = "",
    val chapterNumber: Int = 1,
    val chapterName: String = "",
    val topics: List<String> = emptyList(),
    val boardTag: String = "MP_BOARD_NCERT",
    val verified: Boolean = true,
    val active: Boolean = true,
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val displayTitle: String
        get() = if (chapterNumber > 0) "अध्याय $chapterNumber: $chapterName" else chapterName

    fun toFirestoreMap(
        ownerId: String,
        actorUid: String,
        existingCreatedAt: Timestamp? = null,
        existingCreatedByUid: String? = null
    ): Map<String, Any> = mapOf(
        "ownerId" to ownerId,
        "className" to normalizeLessonPlanClassName(className),
        "subjectName" to subjectName.trim().take(80),
        "textbookName" to textbookName.trim().take(140),
        "chapterNumber" to chapterNumber.coerceIn(0, 100),
        "chapterName" to chapterName.trim().take(220),
        "topics" to topics.map { it.trim().take(160) }.filter { it.isNotBlank() }.take(40),
        "boardTag" to boardTag.trim().ifBlank { "MP_BOARD_NCERT" }.take(60),
        "verified" to verified,
        "active" to active,
        "createdByUid" to (existingCreatedByUid?.takeIf { it.isNotBlank() } ?: actorUid),
        "updatedByUid" to actorUid,
        "createdAt" to (existingCreatedAt ?: FieldValue.serverTimestamp()),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

/**
 * Full AI-generated & teacher-editable Daily Lesson Plan record persisted in Firestore `lesson_plans`.
 * Contains both Format 1 (Compact 8-point Teacher Diary) and Format 2 (Full 19-point Detailed Plan
 * + Differentiated/Remedial Support + Oral/Written/Application Assessment).
 */
@Keep
@IgnoreExtraProperties
data class LessonPlanRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val schoolName: String = SCHOOL_FULL_NAME_HI,
    val teachingDateIso: String = "",
    val className: String = "6",
    val section: String = "A",
    val subjectName: String = "गणित (Mathematics)",
    val chapterName: String = "",
    val topicName: String = "",
    val periodNumber: String = "",
    val durationMinutes: Int = 40,
    val medium: String = InstructionMedium.HINDI.name,
    val lessonType: String = LessonType.NEW_TOPIC.name,
    val preferredFormat: String = LessonPlanFormatMode.BRIEF_DIARY.name,
    val sourceMode: String = LessonSourceMode.MANUAL.name,
    val sourceSummary: String = "",
    val syllabusVerificationStatus: String = SyllabusVerificationStatus.TEACHER_VERIFY_REQUIRED.name,
    val syllabusVerificationNote: String = "",

    // 19-point Detailed Lesson Plan Fields (items 8..19)
    val generalObjectives: String = "",
    val specificLearningOutcomes: String = "",
    val previousKnowledge: String = "",
    val tlmMaterials: String = "",
    val teachingMethodAndActivities: String = "",
    val teacherRole: String = "",
    val studentParticipation: String = "",
    val teachingProcessIntro: String = "",
    val teachingProcessPresentation: String = "",
    val teachingProcessExplanation: String = "",
    val teachingProcessPractice: String = "",
    val blackboardWork: String = "",
    val oralQuestions: List<String> = emptyList(),
    val writtenQuestions: List<String> = emptyList(),
    val applicationActivityQuestion: String = "",
    val homework: String = "",
    val expectedLearningOutcome: String = "",

    // Format 1: Compact 1-page Brief Teacher Diary Fields
    val diarySubjectAndLesson: String = "",
    val diaryLearningObjective: String = "",
    val diaryPreviousKnowledge: String = "",
    val diaryTlm: String = "",
    val diaryTeachingProcess: String = "",
    val diaryActivity: String = "",
    val diaryEvaluation: String = "",
    val diaryHomework: String = "",

    // Section 9: Differentiated Learning & Remedial Support
    val fastLearnersTask: String = "",
    val remedialSupportTask: String = "",
    val multiLevelSupportNote: String = "",

    // Ownership, provenance & audit
    val teacherUid: String = "",
    val teacherName: String = "",
    val teacherUniqueId: String = "",
    val aiModelUsed: String = "",
    val editedByTeacher: Boolean = false,
    val duplicatedFromPlanId: String = "",
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val mediumEnum: InstructionMedium get() = InstructionMedium.fromString(medium)
    val lessonTypeEnum: LessonType get() = LessonType.fromString(lessonType)
    val preferredFormatEnum: LessonPlanFormatMode get() = LessonPlanFormatMode.fromString(preferredFormat)
    val sourceModeEnum: LessonSourceMode get() = LessonSourceMode.fromString(sourceMode)
    val verificationEnum: SyllabusVerificationStatus get() = SyllabusVerificationStatus.fromString(syllabusVerificationStatus)

    fun toFirestoreMap(
        ownerId: String,
        actorUid: String,
        existingCreatedAt: Timestamp? = null,
        existingCreatedByUid: String? = null
    ): Map<String, Any> = mapOf(
        "ownerId" to ownerId,
        "academicSession" to academicSession.trim().ifBlank { "2026-27" }.take(30),
        "schoolName" to schoolName.trim().ifBlank { SCHOOL_FULL_NAME_HI }.take(180),
        "teachingDateIso" to teachingDateIso.trim().take(20),
        "className" to normalizeLessonPlanClassName(className),
        "section" to section.trim().ifBlank { "ALL" }.take(12),
        "subjectName" to subjectName.trim().take(80),
        "chapterName" to chapterName.trim().take(220),
        "topicName" to topicName.trim().ifBlank { chapterName.trim() }.take(260),
        "periodNumber" to periodNumber.trim().take(20),
        "durationMinutes" to durationMinutes.coerceIn(10, 180),
        "medium" to mediumEnum.name,
        "lessonType" to lessonTypeEnum.name,
        "preferredFormat" to preferredFormatEnum.name,
        "sourceMode" to sourceModeEnum.name,
        "sourceSummary" to sourceSummary.trim().take(400),
        "syllabusVerificationStatus" to verificationEnum.name,
        "syllabusVerificationNote" to syllabusVerificationNote.trim().take(500),
        "generalObjectives" to generalObjectives.trim().take(1400),
        "specificLearningOutcomes" to specificLearningOutcomes.trim().take(1600),
        "previousKnowledge" to previousKnowledge.trim().take(1200),
        "tlmMaterials" to tlmMaterials.trim().take(1200),
        "teachingMethodAndActivities" to teachingMethodAndActivities.trim().take(1600),
        "teacherRole" to teacherRole.trim().take(1200),
        "studentParticipation" to studentParticipation.trim().take(1200),
        "teachingProcessIntro" to teachingProcessIntro.trim().take(1200),
        "teachingProcessPresentation" to teachingProcessPresentation.trim().take(1800),
        "teachingProcessExplanation" to teachingProcessExplanation.trim().take(1800),
        "teachingProcessPractice" to teachingProcessPractice.trim().take(1400),
        "blackboardWork" to blackboardWork.trim().take(1400),
        "oralQuestions" to oralQuestions.map { it.trim().take(300) }.filter { it.isNotBlank() }.take(10),
        "writtenQuestions" to writtenQuestions.map { it.trim().take(300) }.filter { it.isNotBlank() }.take(10),
        "applicationActivityQuestion" to applicationActivityQuestion.trim().take(800),
        "homework" to homework.trim().take(1000),
        "expectedLearningOutcome" to expectedLearningOutcome.trim().take(1200),
        "diarySubjectAndLesson" to diarySubjectAndLesson.trim().take(400),
        "diaryLearningObjective" to diaryLearningObjective.trim().take(600),
        "diaryPreviousKnowledge" to diaryPreviousKnowledge.trim().take(500),
        "diaryTlm" to diaryTlm.trim().take(500),
        "diaryTeachingProcess" to diaryTeachingProcess.trim().take(900),
        "diaryActivity" to diaryActivity.trim().take(700),
        "diaryEvaluation" to diaryEvaluation.trim().take(700),
        "diaryHomework" to diaryHomework.trim().take(600),
        "fastLearnersTask" to fastLearnersTask.trim().take(800),
        "remedialSupportTask" to remedialSupportTask.trim().take(800),
        "multiLevelSupportNote" to multiLevelSupportNote.trim().take(800),
        "teacherUid" to teacherUid.ifBlank { actorUid },
        "teacherName" to teacherName.trim().ifBlank { "शिक्षक" }.take(140),
        "teacherUniqueId" to teacherUniqueId.trim().take(60),
        "aiModelUsed" to aiModelUsed.trim().take(80),
        "editedByTeacher" to editedByTeacher,
        "duplicatedFromPlanId" to duplicatedFromPlanId.trim().take(128),
        "createdByUid" to (existingCreatedByUid?.takeIf { it.isNotBlank() } ?: actorUid),
        "updatedByUid" to actorUid,
        "createdAt" to (existingCreatedAt ?: FieldValue.serverTimestamp()),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun formatForClipboard(formatMode: LessonPlanFormatMode): String = buildString {
        appendLine("📘 दैनिक पाठ योजना (Daily Lesson Plan)")
        appendLine("विद्यालय: $schoolName")
        appendLine("दिनांक: $teachingDateIso | कक्षा: $className-$section | विषय: $subjectName")
        appendLine("पाठ/अध्याय: $chapterName | शिक्षण विषय: $topicName")
        if (periodNumber.isNotBlank()) append("कालखंड: $periodNumber | ")
        appendLine("अवधि: $durationMinutes मिनट | शिक्षक: $teacherName")
        appendLine("──────────────────────────────")
        if (formatMode == LessonPlanFormatMode.BRIEF_DIARY) {
            appendLine("【संक्षिप्त शिक्षक डायरी प्रारूप】")
            appendLine("• विषय एवं पाठ: ${diarySubjectAndLesson.ifBlank { "$subjectName — $chapterName ($topicName)" }}")
            appendLine("• अधिगम उद्देश्य: ${diaryLearningObjective.ifBlank { specificLearningOutcomes }}")
            appendLine("• पूर्व ज्ञान: ${diaryPreviousKnowledge.ifBlank { previousKnowledge }}")
            appendLine("• शिक्षण सामग्री (TLM): ${diaryTlm.ifBlank { tlmMaterials }}")
            appendLine("• शिक्षण प्रक्रिया: ${diaryTeachingProcess.ifBlank { teachingProcessPresentation }}")
            appendLine("• गतिविधि: ${diaryActivity.ifBlank { teachingMethodAndActivities }}")
            appendLine("• मूल्यांकन: ${diaryEvaluation.ifBlank { oralQuestions.joinToString("; ") }}")
            appendLine("• गृहकार्य: ${diaryHomework.ifBlank { homework }}")
        } else {
            appendLine("【विस्तृत पाठ योजना (19 बिंदु)】")
            appendLine("8. सामान्य उद्देश्य: $generalObjectives")
            appendLine("9. विशिष्ट अधिगम उद्देश्य: $specificLearningOutcomes")
            appendLine("10. पूर्व ज्ञान की जाँच: $previousKnowledge")
            appendLine("11. शिक्षण-अधिगम सामग्री (TLM): $tlmMaterials")
            appendLine("12. शिक्षण विधि एवं गतिविधियाँ: $teachingMethodAndActivities")
            appendLine("13. शिक्षक की भूमिका: $teacherRole")
            appendLine("14. विद्यार्थियों की सहभागिता: $studentParticipation")
            appendLine("15. शिक्षण प्रक्रिया:")
            appendLine("   (क) प्रस्तावना: $teachingProcessIntro")
            appendLine("   (ख) प्रस्तुतीकरण: $teachingProcessPresentation")
            appendLine("   (ग) व्याख्या: $teachingProcessExplanation")
            appendLine("   (घ) अभ्यास: $teachingProcessPractice")
            appendLine("16. श्यामपट्ट कार्य: $blackboardWork")
            appendLine("17. मूल्यांकन प्रश्न:")
            if (oralQuestions.isNotEmpty()) {
                appendLine("   • मौखिक प्रश्न:")
                oralQuestions.forEachIndexed { idx, q -> appendLine("     ${idx + 1}. $q") }
            }
            if (writtenQuestions.isNotEmpty()) {
                appendLine("   • लिखित प्रश्न:")
                writtenQuestions.forEachIndexed { idx, q -> appendLine("     ${idx + 1}. $q") }
            }
            if (applicationActivityQuestion.isNotBlank()) {
                appendLine("   • अनुप्रयोग/गतिविधि प्रश्न: $applicationActivityQuestion")
            }
            appendLine("18. गृहकार्य: $homework")
            appendLine("19. अपेक्षित अधिगम निष्पत्ति: $expectedLearningOutcome")
            appendLine("──────────────────────────────")
            appendLine("【विभेदित शिक्षण एवं उपचारात्मक सहयोग】")
            appendLine("• शीघ्र सीखने वाले विद्यार्थी: $fastLearnersTask")
            appendLine("• अतिरिक्त सहयोग / उपचारात्मक कार्य: $remedialSupportTask")
            appendLine("• बहु-स्तरीय कक्षा सुझाव: $multiLevelSupportNote")
        }
        if (syllabusVerificationNote.isNotBlank()) {
            appendLine("──────────────────────────────")
            appendLine("नोट: $syllabusVerificationNote")
        }
    }
}

/**
 * Curated MP Board / NCERT Classes 1–8 syllabus suggestions (merged with Principal's
 * editable Firestore `lesson_syllabus_chapters` database so future syllabus updates
 * work without app code changes).
 */
object MpBoardNcertSyllabusDefaults {

    private fun entry(
        id: String,
        cls: String,
        subject: String,
        book: String,
        no: Int,
        chapter: String,
        topics: List<String>
    ) = SyllabusChapterEntry(
        id = "default_$id",
        className = cls,
        subjectName = subject,
        textbookName = book,
        chapterNumber = no,
        chapterName = chapter,
        topics = topics,
        boardTag = "MP_BOARD_NCERT",
        verified = true,
        active = true
    )

    val curatedChapters: List<SyllabusChapterEntry> = listOf(
        // Pre-Primary (Nursery / LKG / UKG / KG-1 / KG-2)
        entry("c_nur_1", "Nursery", "बालवाटिका गतिविधि (Pre-Primary Activities)", "बालवाटिका गतिविधि पुस्तिका", 1, "रंग, आकार एवं खेल गतिविधि", listOf("प्राथमिक रंगों की पहचान", "बड़ा-छोटा और गोल-चौकोर आकृतियाँ", "कविता और हाव-भाव गीत")),
        entry("c_nur_hi_1", "Nursery", "हिंदी प्रारंभिक (Early Hindi)", "बालवाटिका हिंदी (Nursery)", 1, "बालगीत एवं चित्र पहचान", listOf("आसपास की वस्तुओं के नाम", "लयबद्ध बालगीत एवं मौखिक अभिव्यक्ति")),
        entry("c_kg1_1", "KG-1", "हिंदी प्रारंभिक (Early Hindi)", "बालवाटिका हिंदी (KG-1)", 1, "स्वर ध्वनि एवं चित्र पहचान", listOf("अ से अः तक चित्र पठन", "सरल बालगीत एवं मौखिक संवाद")),
        entry("c_kg2_1", "KG-2", "संख्या ज्ञान एवं खेल (Early Numeracy)", "बालवाटिका गणित (KG-2)", 1, "1 से 20 तक गिनती एवं वस्तु मिलान", listOf("वस्तुओं को गिनकर अंक बताना", "छोटे-बड़े समूह की पहचान")),
        entry("c_lkg_1", "LKG", "बालवाटिका गतिविधि (Pre-Primary Activities)", "बालवाटिका मार्गदर्शिका (LKG)", 1, "अक्षर एवं ध्वनि खेल", listOf("चित्र कहानी वाचन", "सरल रेखाएँ एवं पैटर्न अभ्यास")),
        entry("c_ukg_1", "UKG", "संख्या ज्ञान एवं खेल (Early Numeracy)", "बालवाटिका गणित (UKG)", 1, "अंक लेखन एवं सरल जोड़", listOf("1 से 50 तक गिनती", "चित्रों द्वारा सरल जोड़")),

        // Class 1
        entry("c1_hi_1", "1", "हिंदी (Hindi)", "भाषा भारती / रिमझिम (कक्षा 1)", 1, "वर्णमाला", listOf("स्वर पहचान व उच्चारण", "व्यंजन पहचान व लेखन", "चित्र देखकर अक्षर मिलान", "दो अक्षर वाले सरल शब्द")),
        entry("c1_hi_2", "1", "हिंदी (Hindi)", "भाषा भारती / रिमझिम (कक्षा 1)", 2, "मात्राओं का ज्ञान", listOf("आ की मात्रा", "इ और ई की मात्रा", "सरल शब्द पढ़ना")),
        entry("c1_ma_1", "1", "गणित (Mathematics)", "गणित का जादू (कक्षा 1)", 1, "आकृतियाँ और स्थान", listOf("अंदर-बाहर और बड़ा-छोटा", "आसपास की आकृतियाँ")),
        entry("c1_ma_2", "1", "गणित (Mathematics)", "गणित का जादू (कक्षा 1)", 2, "1 से 9 तक की संख्याएँ", listOf("वस्तुओं की गिनती", "अंक पहचान व लेखन", "क्रम से गिनना")),
        entry("c1_en_1", "1", "अंग्रेजी (English)", "English Reader / Marigold (Class 1)", 1, "Alphabet & Phonics", listOf("Capital and Small Letters A-Z", "Letter Sounds with Pictures", "Simple Rhymes")),

        // Class 2
        entry("c2_ma_1", "2", "गणित (Mathematics)", "गणित का जादू (कक्षा 2)", 1, "जोड़", listOf("बिना हासिल का जोड़", "हासिल वाला जोड़", "दैनिक जीवन के जोड़ के सवाल", "स्थानीय मान के साथ जोड़")),
        entry("c2_ma_2", "2", "गणित (Mathematics)", "गणित का जादू (कक्षा 2)", 2, "घटाव", listOf("दो अंकों का घटाव", "उधार लेकर घटाना")),
        entry("c2_hi_1", "2", "हिंदी (Hindi)", "भाषा भारती / रिमझिम (कक्षा 2)", 1, "ऊँट चला / कविता पठन", listOf("लयबद्ध कविता वाचन", "नए शब्द व वाक्य बनाना")),
        entry("c2_en_1", "2", "अंग्रेजी (English)", "English Reader (Class 2)", 1, "Simple Words & Sentences", listOf("Sight Words", "Picture Naming", "Short Oral Sentences")),

        // Class 3
        entry("c3_evs_1", "3", "पर्यावरण अध्ययन (EVS)", "आस-पास / पर्यावरण अध्ययन (कक्षा 3)", 1, "हमारा परिवेश", listOf("परिवार और पड़ोस", "आसपास के पेड़-पौधे और जीव-जंतु", "स्वच्छता व पर्यावरण संरक्षण", "हमारे सहायक")),
        entry("c3_evs_2", "3", "पर्यावरण अध्ययन (EVS)", "आस-पास / पर्यावरण अध्ययन (कक्षा 3)", 2, "पानी रे पानी", listOf("जल के स्रोत", "जल का सदुपयोग व बचत")),
        entry("c3_ma_1", "3", "गणित (Mathematics)", "गणित का जादू (कक्षा 3)", 1, "संख्याओं की उछल-कूद", listOf("तीन अंकों की संख्याएँ", "स्थानीय मान और विस्तारित रूप")),
        entry("c3_hi_1", "3", "हिंदी (Hindi)", "भाषा भारती (कक्षा 3)", 1, "प्रार्थना एवं पठन बोध", listOf("सस्वर वाचन", "शब्दार्थ व प्रश्नोत्तर")),

        // Class 4
        entry("c4_evs_1", "4", "पर्यावरण अध्ययन (EVS)", "आस-पास (कक्षा 4)", 1, "चलो चलें स्कूल / यातायात के साधन", listOf("विभिन्न क्षेत्रों के रास्ते", "पुल व यातायात साधन")),
        entry("c4_ma_1", "4", "गणित (Mathematics)", "गणित का जादू (कक्षा 4)", 1, "गुणा और भाग", listOf("पहाड़े व गुणा के नियम", "बराबर बाँटना (भाग)")),
        entry("c4_hi_1", "4", "हिंदी (Hindi)", "भाषा भारती (कक्षा 4)", 1, "कहानी वाचन एवं व्याकरण", listOf("संज्ञा की पहचान", "अनुच्छेद लेखन")),

        // Class 5
        entry("c5_en_1", "5", "अंग्रेजी (English)", "English Reader / Marigold (Class 5)", 1, "Reading Comprehension", listOf("Reading a Short Passage Aloud", "Finding Main Idea & Key Details", "Vocabulary in Context", "Answering Wh-Questions")),
        entry("c5_en_2", "5", "अंग्रेजी (English)", "English Reader / Marigold (Class 5)", 2, "Parts of Speech Basics", listOf("Nouns and Pronouns", "Action Verbs", "Simple Present Sentences")),
        entry("c5_ma_1", "5", "गणित (Mathematics)", "गणित का जादू (कक्षा 5)", 1, "आकृतियाँ और कोण", listOf("समकोण, न्यूनकोण व अधिककोण", "चाँदा द्वारा कोण मापना")),
        entry("c5_evs_1", "5", "पर्यावरण अध्ययन (EVS)", "आस-पास (कक्षा 5)", 1, "बीज, बीज, बीज", listOf("अंकुरण की प्रक्रिया", "बीजों का प्रकीर्णन")),

        // Class 6
        entry("c6_ma_1", "6", "गणित (Mathematics)", "NCERT / MP बोर्ड गणित (कक्षा 6)", 7, "भिन्न (Fractions)", listOf("भिन्न की अवधारणा व संख्या रेखा पर निरूपण", "उचित, विषम और मिश्रित भिन्न", "तुल्य भिन्न और सरलतम रूप", "समान व असमान भिन्नों का जोड़ और घटाव")),
        entry("c6_ma_2", "6", "गणित (Mathematics)", "NCERT / MP बोर्ड गणित (कक्षा 6)", 1, "अपनी संख्याओं की जानकारी", listOf("संख्याओं की तुलना", "भारतीय व अंतर्राष्ट्रीय संख्यांकन पद्धति")),
        entry("c6_sci_1", "6", "विज्ञान (Science)", "NCERT / MP बोर्ड विज्ञान (कक्षा 6)", 2, "भोजन के घटक", listOf("कार्बोहाइड्रेट, प्रोटीन, वसा व विटामिन", "संतुलित आहार एवं अभावजन्य रोग")),
        entry("c6_hi_1", "6", "हिंदी (Hindi)", "भाषा भारती / वसंत (कक्षा 6)", 1, "विजयी विश्व तिरंगा प्यारा / वह चिड़िया जो", listOf("काव्य भावार्थ", "विलोम व पर्यायवाची शब्द")),
        entry("c6_sst_1", "6", "सामाजिक विज्ञान (Social Science)", "हमारा अतीत / पृथ्वी हमारा आवास (कक्षा 6)", 1, "सौरमंडल में पृथ्वी", listOf("ग्रह, तारे और उपग्रह", "पृथ्वी पर जीवन के अनुकूल परिस्थितियाँ")),
        entry("c6_skt_1", "6", "संस्कृत (Sanskrit)", "सुरभि / रुचिरा (कक्षा 6)", 1, "शब्दपरिचयः", listOf("पुल्लिंग, स्त्रीलिंग व नपुंसकलिंग शब्द", "सरल संस्कृत वाक्य प्रयोग")),

        // Class 7
        entry("c7_sci_1", "7", "विज्ञान (Science)", "NCERT / MP बोर्ड विज्ञान (कक्षा 7)", 1, "पादपों में पोषण (Nutrition in Plants)", listOf("स्वपोषी और विषमपोषी पोषण", "प्रकाश संश्लेषण की प्रक्रिया", "परजीवी, कीटभक्षी एवं मृतजीवी पादप", "मृदा में पोषकों की पुनः पूर्ति")),
        entry("c7_sci_2", "7", "विज्ञान (Science)", "NCERT / MP बोर्ड विज्ञान (कक्षा 7)", 4, "ऊष्मा (Heat)", listOf("तापमापी का उपयोग", "चालन, संवहन एवं विकिरण")),
        entry("c7_ma_1", "7", "गणित (Mathematics)", "NCERT / MP बोर्ड गणित (कक्षा 7)", 1, "पूर्णांक (Integers)", listOf("पूर्णांकों का योग व व्यवकलन", "पूर्णांकों का गुणन और विभाजन")),
        entry("c7_en_1", "7", "अंग्रेजी (English)", "English Reader / Honeycomb (Class 7)", 1, "The Rainbow / Three Questions", listOf("Poem Recitation & Comprehension", "Direct & Indirect Details", "Grammar Practice")),
        entry("c7_sst_1", "7", "सामाजिक विज्ञान (Social Science)", "हमारा पर्यावरण (कक्षा 7)", 1, "पर्यावरण", listOf("प्राकृतिक व मानव निर्मित पर्यावरण", "पारितंत्र की अवधारणा")),

        // Class 8
        entry("c8_sst_1", "8", "सामाजिक विज्ञान (Social Science)", "सामाजिक एवं राजनीतिक जीवन (कक्षा 8)", 1, "भारतीय संविधान (Constitution)", listOf("किसी देश को संविधान की आवश्यकता क्यों", "भारतीय संविधान के मुख्य लक्षण", "मौलिक अधिकार एवं मौलिक कर्तव्य", "धर्मनिरपेक्षता और संसदीय शासन प्रणाली")),
        entry("c8_sci_1", "8", "विज्ञान (Science)", "NCERT / MP बोर्ड विज्ञान (कक्षा 8)", 1, "फसल उत्पादन एवं प्रबंध", listOf("खरीफ और रबी फसलें", "कृषि पद्धतियाँ — बुआई, सिंचाई व कटाई")),
        entry("c8_ma_1", "8", "गणित (Mathematics)", "NCERT / MP बोर्ड गणित (कक्षा 8)", 1, "परिमेय संख्याएँ (Rational Numbers)", listOf("परिमेय संख्याओं के गुणधर्म", "संख्या रेखा पर निरूपण")),
        entry("c8_hi_1", "8", "हिंदी (Hindi)", "भाषा भारती / वसंत (कक्षा 8)", 1, "वर दे / ध्वनि", listOf("कविता का भावार्थ एवं सौंदर्यबोध", "उपसर्ग, प्रत्यय एवं अलंकार परिचय")),
        entry("c8_en_1", "8", "अंग्रेजी (English)", "English Reader / Honeydew (Class 8)", 1, "Another Chance / Prose Comprehension", listOf("Reading & Theme Analysis", "Active-Passive Voice & Vocabulary")),
        entry("c8_skt_1", "8", "संस्कृत (Sanskrit)", "सुरभि / रुचिरा (कक्षा 8)", 1, "लोकहितं मम करणीयम् / सुभाषितानि", listOf("श्लोक सस्वर वाचन व अन्वय", "संधि व शब्दरूप अभ्यास")),

        // Class 9
        entry("c9_ma_1", "9", "गणित (Mathematics)", "NCERT / MP बोर्ड गणित (कक्षा 9)", 1, "संख्या पद्धति (Number Systems)", listOf("परिमेय एवं अपरिमेय संख्याएँ", "वास्तविक संख्याएँ और दशमलव प्रसार", "घातांक के नियम")),
        entry("c9_sci_1", "9", "विज्ञान (Science)", "NCERT / MP बोर्ड विज्ञान (कक्षा 9)", 1, "हमारे आस-पास के पदार्थ", listOf("पदार्थ की अवस्थाएँ — ठोस, द्रव, गैस", "वाष्पीकरण एवं अवस्था परिवर्तन")),
        entry("c9_hi_1", "9", "हिंदी (Hindi)", "क्षितिज / कृतिका (कक्षा 9)", 1, "दो बैलों की कथा", listOf("कहानी का सार एवं चरित्र-चित्रण", "मुहावरे एवं वाक्य प्रयोग")),
        entry("c9_en_1", "9", "अंग्रेजी (English)", "Beehive (Class 9)", 1, "The Fun They Had", listOf("Reading & Comprehension", "Future Schools Discussion & Grammar")),
        entry("c9_sst_1", "9", "सामाजिक विज्ञान (Social Science)", "भारत और समकालीन विश्व / लोकतांत्रिक राजनीति (कक्षा 9)", 1, "लोकतंत्र क्या? लोकतंत्र क्यों?", listOf("लोकतंत्र की विशेषताएँ", "लोकतांत्रिक शासन के लाभ")),

        // Class 10
        entry("c10_ma_1", "10", "गणित (Mathematics)", "NCERT / MP बोर्ड गणित (कक्षा 10)", 1, "वास्तविक संख्याएँ (Real Numbers)", listOf("अंकगणित की आधारभूत प्रमेय", "HCF एवं LCM द्वारा समस्या समाधान", "अपरिमेय संख्याओं का पुनर्भ्रमण")),
        entry("c10_sci_1", "10", "विज्ञान (Science)", "NCERT / MP बोर्ड विज्ञान (कक्षा 10)", 1, "रासायनिक अभिक्रियाएँ एवं समीकरण", listOf("रासायनिक समीकरण संतुलित करना", "संयोजन, वियोजन, विस्थापन एवं द्विविस्थापन अभिक्रियाएँ")),
        entry("c10_hi_1", "10", "हिंदी (Hindi)", "क्षितिज भाग-2 (कक्षा 10)", 1, "सूरदास के पद", listOf("पदों का भावार्थ व काव्य सौंदर्य", "अलंकार व शब्द-शक्ति परिचय")),
        entry("c10_en_1", "10", "अंग्रेजी (English)", "First Flight (Class 10)", 1, "A Letter to God", listOf("Prose Comprehension & Theme", "Metaphors & Relative Clauses")),
        entry("c10_sst_1", "10", "सामाजिक विज्ञान (Social Science)", "समकालीन भारत / आर्थिक विकास की समझ (कक्षा 10)", 1, "संसाधन एवं विकास", listOf("संसाधनों का वर्गीकरण", "मृदा के प्रकार एवं संरक्षण")),

        // Class 11
        entry("c11_phy_1", "11", "भौतिक विज्ञान (Physics)", "NCERT भौतिक विज्ञान (कक्षा 11)", 2, "मात्रक एवं मापन (Units and Measurements)", listOf("SI मात्रक पद्धति", "सार्थक अंक एवं विमीय विश्लेषण")),
        entry("c11_chem_1", "11", "रसायन विज्ञान (Chemistry)", "NCERT रसायन विज्ञान (कक्षा 11)", 1, "रसायन विज्ञान की कुछ मूल अवधारणाएँ", listOf("मोल संकल्पना एवं मोलर द्रव्यमान", "स्टॉइकियोमेट्री और सीमांत अभिकर्मक")),
        entry("c11_bio_1", "11", "जीव विज्ञान (Biology)", "NCERT जीव विज्ञान (कक्षा 11)", 1, "जीव जगत (The Living World)", listOf("जीवों की विविधता एवं द्विनाम पद्धति", "वर्गिकी संवर्ग")),
        entry("c11_ma_1", "11", "गणित (Mathematics)", "NCERT गणित (कक्षा 11)", 1, "समुच्चय (Sets)", listOf("समुच्चय का निरूपण व प्रकार", "वेन आरेख एवं समुच्चयों पर संक्रियाएँ")),
        entry("c11_acc_1", "11", "लेखाशास्त्र (Accountancy)", "NCERT लेखाशास्त्र (कक्षा 11)", 1, "लेखांकन — एक परिचय", listOf("लेखांकन का अर्थ, उद्देश्य एवं पारिभाषिक शब्द", "लेखांकन सूचनाओं के उपयोगकर्ता")),

        // Class 12
        entry("c12_phy_1", "12", "भौतिक विज्ञान (Physics)", "NCERT भौतिक विज्ञान (कक्षा 12)", 1, "वैद्युत आवेश तथा क्षेत्र", listOf("कूलाम का नियम एवं वैद्युत क्षेत्र", "गाउस का नियम तथा इसके अनुप्रयोग")),
        entry("c12_chem_1", "12", "रसायन विज्ञान (Chemistry)", "NCERT रसायन विज्ञान (कक्षा 12)", 1, "विलयन (Solutions)", listOf("सांद्रता की इकाइयाँ — मोलरता व मोललता", "राउल्ट का नियम एवं अणुसंख्य गुणधर्म")),
        entry("c12_bio_1", "12", "जीव विज्ञान (Biology)", "NCERT जीव विज्ञान (कक्षा 12)", 1, "पुष्पी पादपों में लैंगिक प्रजनन", listOf("पुष्प की संरचना एवं परागण", "द्विनिषेचन तथा भ्रूणपोष का विकास")),
        entry("c12_ma_1", "12", "गणित (Mathematics)", "NCERT गणित (कक्षा 12)", 1, "संबंध एवं फलन (Relations and Functions)", listOf("स्वतुल्य, सममित एवं संक्रामक संबंध", "एकैकी तथा आच्छादक फलन")),
        entry("c12_hi_1", "12", "हिंदी (Hindi)", "आरोह भाग-2 (कक्षा 12)", 1, "आत्मपरिचय / दिन जल्दी-जल्दी ढलता है", listOf("काव्य भावार्थ एवं शिल्प सौंदर्य", "प्रतीक एवं बिंब विधान")),
        entry("c12_en_1", "12", "अंग्रेजी (English)", "Flamingo (Class 12)", 1, "The Last Lesson", listOf("Theme of Linguistic Identity", "Comprehension & Writing Practice"))
    )

    fun subjectsMatching(subjectA: String, subjectB: String): Boolean {
        val a = canonicalSubjectKey(subjectA)
        val b = canonicalSubjectKey(subjectB)
        return a.isNotBlank() && a == b
    }

    fun canonicalSubjectKey(raw: String): String {
        val lower = raw.trim().lowercase()
        return when {
            lower.contains("बालवाटिका") || lower.contains("pre-primary") -> "PRE_PRIMARY"
            lower.contains("हिंदी") || lower.contains("हिन्दी") || lower.contains("hindi") -> "HINDI"
            lower.contains("अंग्रेजी") || lower.contains("अंग्रेज़ी") || lower.contains("english") -> "ENGLISH"
            lower.contains("गणित") || lower.contains("math") || lower.contains("numeracy") -> "MATHEMATICS"
            lower.contains("पर्यावरण") || lower.contains("evs") || lower.contains("environment") -> "EVS"
            lower.contains("भौतिक") || lower.contains("physics") -> "PHYSICS"
            lower.contains("रसायन") || lower.contains("chemistry") -> "CHEMISTRY"
            lower.contains("जीव") || lower.contains("biology") -> "BIOLOGY"
            lower.contains("सामाजिक") || lower.contains("social") || lower.contains("sst") -> "SOCIAL_SCIENCE"
            lower.contains("विज्ञान") || lower.contains("science") -> "SCIENCE"
            lower.contains("संस्कृत") || lower.contains("sanskrit") -> "SANSKRIT"
            lower.contains("लेखा") || lower.contains("account") -> "ACCOUNTANCY"
            lower.contains("व्यवसाय") || lower.contains("business") -> "BUSINESS_STUDIES"
            lower.contains("अर्थशास्त्र") || lower.contains("economics") -> "ECONOMICS"
            lower.contains("इतिहास") || lower.contains("history") -> "HISTORY"
            lower.contains("भूगोल") || lower.contains("geography") -> "GEOGRAPHY"
            lower.contains("राजनीति") || lower.contains("political") -> "POLITICAL_SCIENCE"
            lower.contains("कंप्यूटर") || lower.contains("computer") || lower.contains("information technology") -> "COMPUTER_SCIENCE"
            else -> lower
        }
    }

    fun mergeChapters(
        customChapters: List<SyllabusChapterEntry>,
        className: String,
        subjectName: String
    ): List<SyllabusChapterEntry> {
        val cleanClass = normalizeLessonPlanClassName(className)
        val activeCustom = customChapters.filter {
            it.active &&
                normalizeLessonPlanClassName(it.className).equals(cleanClass, ignoreCase = true) &&
                subjectsMatching(it.subjectName, subjectName)
        }
        val defaults = curatedChapters.filter {
            normalizeLessonPlanClassName(it.className).equals(cleanClass, ignoreCase = true) &&
                subjectsMatching(it.subjectName, subjectName)
        }
        val merged = linkedMapOf<String, SyllabusChapterEntry>()
        defaults.forEach { ch ->
            merged[ch.chapterName.trim().lowercase()] = ch
        }
        // Admin-configured syllabus overrides built-in default for matching chapter name
        activeCustom.forEach { ch ->
            merged[ch.chapterName.trim().lowercase()] = ch
        }
        return merged.values.sortedWith(compareBy<SyllabusChapterEntry> { it.chapterNumber }.thenBy { it.chapterName })
    }
}
