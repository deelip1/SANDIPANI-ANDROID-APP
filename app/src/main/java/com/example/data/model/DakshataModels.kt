package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

val DAKSHATA_CLASSES: List<String> = listOf("1", "2", "3", "4", "5", "6", "7", "8")
val DAKSHATA_DEFAULT_SECTIONS: List<String> = listOf("A", "B", "C", "D", "E")

fun todayDdMmYyyyIst(): String {
    val fmt = SimpleDateFormat("dd-MM-yyyy", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Kolkata")
    }
    return fmt.format(Date())
}

enum class DakshataExamType(
    val hindiLabel: String,
    val englishLabel: String,
    val defaultMaxMarks: Double,
    val defaultPassingMarks: Double
) {
    UNIT_TEST("इकाई परीक्षण (Unit Test)", "Unit Test", 20.0, 7.0),
    QUARTERLY("त्रैमासिक परीक्षा (Quarterly)", "Quarterly Examination", 50.0, 17.0),
    HALF_YEARLY("अर्धवार्षिक परीक्षा (Half-Yearly)", "Half-Yearly Examination", 100.0, 33.0),
    ANNUAL("वार्षिक परीक्षा (Annual)", "Annual Examination", 100.0, 33.0),
    CUSTOM("विशेष / अन्य परीक्षा (Custom)", "Custom Examination", 50.0, 17.0);

    companion object {
        fun safeValueOf(raw: String?): DakshataExamType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNIT_TEST
    }
}

enum class DakshataExamStatus(val hindiLabel: String, val englishLabel: String) {
    DRAFT("ड्राफ्ट", "Draft"),
    ACTIVE("सक्रिय", "Active"),
    MARKS_ENTRY("अंक प्रविष्टि", "Marks Entry"),
    SUBMITTED("सबमिट", "Submitted"),
    UNDER_REVIEW("समीक्षाधीन", "Under Review"),
    APPROVED("स्वीकृत", "Approved"),
    PUBLISHED("प्रकाशित", "Published"),
    LOCKED("लॉक", "Locked");

    companion object {
        fun safeValueOf(raw: String?): DakshataExamStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

enum class MarksSheetStatus(val hindiLabel: String, val englishLabel: String) {
    DRAFT("ड्राफ्ट (Draft)", "Draft"),
    SUBMITTED("अनुमोदन हेतु सबमिट", "Submitted"),
    RETURNED("सुधार हेतु वापस", "Returned for Correction"),
    REJECTED("अस्वीकृत (Rejected)", "Rejected"),
    APPROVED("प्राचार्य स्वीकृत", "Approved"),
    PUBLISHED("परिणाम प्रकाशित", "Published"),
    LOCKED("लॉक (Locked)", "Locked");

    val isTeacherEditable: Boolean
        get() = this == DRAFT || this == RETURNED || this == REJECTED

    val isFinalized: Boolean
        get() = this == APPROVED || this == PUBLISHED || this == LOCKED

    val isVisibleToStudentsAndParents: Boolean
        get() = this == PUBLISHED

    companion object {
        fun safeValueOf(raw: String?): MarksSheetStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: DRAFT
    }
}

enum class MarkEntryStatus(val shortCode: String, val label: String) {
    PRESENT("P", "Present / अंक दर्ज"),
    AB("AB", "Absent / अनुपस्थित"),
    EX("EX", "Exempt / छूट प्राप्त"),
    PENDING("--", "Pending / अपूर्ण");

    companion object {
        fun safeValueOf(raw: String?): MarkEntryStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

enum class CompetencyScaleMode(val hindiLabel: String, val englishLabel: String) {
    LEVEL_1_4("स्तर 1–4 (प्रारंभिक–उत्कृष्ट)", "Level 1–4 (Beginning–Advanced)"),
    ACHIEVEMENT_SCALE("प्राप्ति पैमाना (Not Achieved–Exceeds)", "Achievement Scale");

    companion object {
        fun safeValueOf(raw: String?): CompetencyScaleMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LEVEL_1_4
    }
}

enum class CompetencyLevel(
    val levelNumber: Int,
    val levelLabelHi: String,
    val levelLabelEn: String,
    val achievementLabel: String
) {
    BEGINNING(1, "स्तर 1 – प्रारंभिक स्तर", "Level 1 – Beginning", "Not Achieved"),
    DEVELOPING(2, "स्तर 2 – विकासशील", "Level 2 – Developing", "Partially Achieved"),
    PROFICIENT(3, "स्तर 3 – दक्ष", "Level 3 – Proficient", "Achieved"),
    ADVANCED(4, "स्तर 4 – उत्कृष्ट", "Level 4 – Advanced", "Exceeds Expectations");

    fun labelFor(mode: CompetencyScaleMode): String = when (mode) {
        CompetencyScaleMode.LEVEL_1_4 -> "$levelLabelHi / $levelLabelEn"
        CompetencyScaleMode.ACHIEVEMENT_SCALE -> "L$levelNumber – $achievementLabel"
    }

    fun shortLabelFor(mode: CompetencyScaleMode): String = when (mode) {
        CompetencyScaleMode.LEVEL_1_4 -> "L$levelNumber ${levelLabelEn.substringAfter("– ").trim()}"
        CompetencyScaleMode.ACHIEVEMENT_SCALE -> achievementLabel
    }

    companion object {
        fun fromLevel(level: Int): CompetencyLevel =
            entries.firstOrNull { it.levelNumber == level } ?: BEGINNING
    }
}

enum class ClassAssessmentPolicy(val hindiLabel: String, val englishLabel: String) {
    COMPETENCY_FIRST("दक्षता-प्रमुख मूल्यांकन (Classes 1–2)", "Competency-First"),
    HYBRID("दक्षता + अंक संयुक्त (Classes 3–5)", "Combined Competency & Marks"),
    MARKS_AND_COMPETENCY("अंक, प्रतिशत, ग्रेड + दक्षता (Classes 6–8)", "Marks, Grades & Competency");

    companion object {
        fun safeValueOf(raw: String?): ClassAssessmentPolicy =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MARKS_AND_COMPETENCY

        fun defaultForClass(className: String): ClassAssessmentPolicy = when (className.trim()) {
            "1", "2" -> COMPETENCY_FIRST
            "3", "4", "5" -> HYBRID
            else -> MARKS_AND_COMPETENCY
        }
    }
}

enum class RemedialActivityType(val hindiLabel: String, val englishLabel: String) {
    WORKSHEET("कार्यपत्रक (Worksheet)", "Worksheet"),
    PRACTICE_TASK("अभ्यास कार्य (Practice Task)", "Practice Task"),
    INDIVIDUAL_SUPPORT("व्यक्तिगत सहायता (Individual Support)", "Individual Support"),
    GROUP_LEARNING("समूह शिक्षण (Group Learning)", "Group Learning"),
    REVISION_SESSION("पुनरावृत्ति सत्र (Revision Session)", "Revision Session"),
    READING_SUPPORT("पठन सहायता (Reading Support)", "Reading Support"),
    MATH_SUPPORT("गणित सहायता (Mathematics Support)", "Mathematics Support");

    companion object {
        fun safeValueOf(raw: String?): RemedialActivityType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: WORKSHEET
    }
}

enum class RemedialCompletionStatus(val hindiLabel: String, val englishLabel: String) {
    ASSIGNED("सौंपा गया", "Assigned"),
    IN_PROGRESS("प्रगति पर", "In Progress"),
    COMPLETED("पूर्ण", "Completed");

    companion object {
        fun safeValueOf(raw: String?): RemedialCompletionStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ASSIGNED
    }
}

enum class MarksheetLanguage(val label: String) {
    BILINGUAL("द्विभाषी (Hindi + English)"),
    HINDI("हिन्दी (Hindi Only)"),
    ENGLISH("English Only")
}

val DAKSHATA_ASSESSMENT_METHODS: List<String> = listOf(
    "Oral assessment",
    "Written test",
    "Classroom activity",
    "Worksheet",
    "Practical work",
    "Project",
    "Observation",
    "Reading assessment",
    "Homework",
    "Quiz"
)

@Keep
@IgnoreExtraProperties
data class DakshataSubjectConfig(
    val name: String = "",
    val hindiName: String = "",
    val active: Boolean = true,
    val applicableClasses: List<String> = DAKSHATA_CLASSES,
    val defaultMaxMarks: Double = 100.0,
    val defaultPassingMarks: Double = 33.0,
    val competencyEnabled: Boolean = true
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "name" to name.trim(),
        "hindiName" to hindiName.trim(),
        "active" to active,
        "applicableClasses" to applicableClasses,
        "defaultMaxMarks" to defaultMaxMarks,
        "defaultPassingMarks" to defaultPassingMarks,
        "competencyEnabled" to competencyEnabled
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>): DakshataSubjectConfig = DakshataSubjectConfig(
            name = (map["name"] as? String).orEmpty(),
            hindiName = (map["hindiName"] as? String).orEmpty(),
            active = (map["active"] as? Boolean) ?: true,
            applicableClasses = (map["applicableClasses"] as? List<*>)?.mapNotNull { it?.toString() } ?: DAKSHATA_CLASSES,
            defaultMaxMarks = (map["defaultMaxMarks"] as? Number)?.toDouble() ?: 100.0,
            defaultPassingMarks = (map["defaultPassingMarks"] as? Number)?.toDouble() ?: 33.0,
            competencyEnabled = (map["competencyEnabled"] as? Boolean) ?: true
        )
    }
}

@Keep
@IgnoreExtraProperties
data class GradeBandConfig(
    val minPercent: Double = 0.0,
    val maxPercent: Double = 100.0,
    val grade: String = "C",
    val remark: String = "Satisfactory",
    val isPassing: Boolean = true
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "minPercent" to minPercent,
        "maxPercent" to maxPercent,
        "grade" to grade.trim(),
        "remark" to remark.trim(),
        "isPassing" to isPassing
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): GradeBandConfig = GradeBandConfig(
            minPercent = (map["minPercent"] as? Number)?.toDouble() ?: 0.0,
            maxPercent = (map["maxPercent"] as? Number)?.toDouble() ?: 100.0,
            grade = (map["grade"] as? String).orEmpty().ifBlank { "C" },
            remark = (map["remark"] as? String).orEmpty(),
            isPassing = (map["isPassing"] as? Boolean) ?: true
        )
    }
}

@Keep
@IgnoreExtraProperties
data class DakshataExamConfig(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val competencyScaleMode: String = CompetencyScaleMode.LEVEL_1_4.name,
    val enforcePassFail: Boolean = false,
    val enableClassRank: Boolean = true,
    val remedialThresholdPercent: Double = 40.0,
    val allowNegativeMarks: Boolean = false,
    val subjects: List<Map<String, Any>> = emptyList(),
    val gradeBands: List<Map<String, Any>> = emptyList(),
    val classPolicies: Map<String, String> = mapOf(
        "1-2" to ClassAssessmentPolicy.COMPETENCY_FIRST.name,
        "3-5" to ClassAssessmentPolicy.HYBRID.name,
        "6-8" to ClassAssessmentPolicy.MARKS_AND_COMPETENCY.name
    ),
    val customUnitTestNames: List<String> = listOf("Unit Test 1", "Unit Test 2", "Unit Test 3", "Unit Test 4"),
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val scaleModeEnum: CompetencyScaleMode
        get() = CompetencyScaleMode.safeValueOf(competencyScaleMode)

    val resolvedSubjects: List<DakshataSubjectConfig>
        get() = if (subjects.isEmpty()) DakshataDefaults.defaultSubjects()
        else subjects.map { DakshataSubjectConfig.fromMap(it) }.filter { it.name.isNotBlank() }

    val resolvedGradeBands: List<GradeBandConfig>
        get() = if (gradeBands.isEmpty()) DakshataDefaults.defaultGradeBands()
        else gradeBands.map { GradeBandConfig.fromMap(it) }.sortedByDescending { it.minPercent }

    fun subjectsForClass(className: String, activeOnly: Boolean = true): List<DakshataSubjectConfig> {
        val cleanClass = className.trim()
        return resolvedSubjects.filter { sub ->
            (!activeOnly || sub.active) &&
                (sub.applicableClasses.isEmpty() || cleanClass in sub.applicableClasses)
        }
    }

    fun policyForClass(className: String): ClassAssessmentPolicy {
        val groupKey = when (className.trim()) {
            "1", "2" -> "1-2"
            "3", "4", "5" -> "3-5"
            else -> "6-8"
        }
        return classPolicies[groupKey]?.let { ClassAssessmentPolicy.safeValueOf(it) }
            ?: ClassAssessmentPolicy.defaultForClass(className)
    }
}

@Keep
@IgnoreExtraProperties
data class DakshataExam(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val examName: String = "",
    val examType: String = DakshataExamType.UNIT_TEST.name,
    val unitTestNumber: Int = 0,
    val className: String = "1",
    val section: String = "ALL",
    val subjectName: String = "Hindi",
    val topicOrChapter: String = "",
    val examDateDdMmYyyy: String = todayDdMmYyyyIst(),
    val maxMarks: Double = 20.0,
    val passingMarks: Double = 7.0,
    val assessmentCategory: String = "Formative",
    val durationMinutes: Int = 45,
    val marksDeadlineDdMmYyyy: String = "",
    val resultPublishDateDdMmYyyy: String = "",
    val competenciesTested: List<String> = emptyList(),
    val status: String = DakshataExamStatus.MARKS_ENTRY.name,
    val createdByUid: String = "",
    val createdByName: String = "",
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val examTypeEnum: DakshataExamType
        get() = DakshataExamType.safeValueOf(examType)

    val statusEnum: DakshataExamStatus
        get() = DakshataExamStatus.safeValueOf(status)
}

@Keep
@IgnoreExtraProperties
data class StudentMarkCell(
    val status: MarkEntryStatus = MarkEntryStatus.PENDING,
    val marks: Double? = null,
    val remark: String = ""
) {
    fun toFirestoreMap(): Map<String, Any> {
        val map = hashMapOf<String, Any>(
            "status" to status.name,
            "remark" to remark.trim().take(160)
        )
        if (status == MarkEntryStatus.PRESENT && marks != null) {
            map["marks"] = marks
        }
        return map
    }

    companion object {
        fun fromMap(map: Map<String, Any?>?): StudentMarkCell {
            if (map == null) return StudentMarkCell()
            val status = MarkEntryStatus.safeValueOf(map["status"] as? String)
            val marks = (map["marks"] as? Number)?.toDouble()
            val remark = (map["remark"] as? String).orEmpty()
            return StudentMarkCell(
                status = if (status == MarkEntryStatus.PRESENT && marks == null) MarkEntryStatus.PENDING else status,
                marks = if (status == MarkEntryStatus.PRESENT) marks else null,
                remark = remark
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class MarksAuditEntry(
    val studentId: String = "",
    val studentName: String = "",
    val previousMarks: String = "",
    val newMarks: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val reason: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "studentId" to studentId,
        "studentName" to studentName.take(120),
        "previousMarks" to previousMarks.take(40),
        "newMarks" to newMarks.take(40),
        "actorUid" to actorUid,
        "actorName" to actorName.take(120),
        "reason" to reason.take(300),
        "timestampMillis" to timestampMillis
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): MarksAuditEntry = MarksAuditEntry(
            studentId = (map["studentId"] as? String).orEmpty(),
            studentName = (map["studentName"] as? String).orEmpty(),
            previousMarks = (map["previousMarks"] as? String).orEmpty(),
            newMarks = (map["newMarks"] as? String).orEmpty(),
            actorUid = (map["actorUid"] as? String).orEmpty(),
            actorName = (map["actorName"] as? String).orEmpty(),
            reason = (map["reason"] as? String).orEmpty(),
            timestampMillis = (map["timestampMillis"] as? Number)?.toLong() ?: 0L
        )
    }
}

@Keep
@IgnoreExtraProperties
data class DakshataMarksSheet(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val examId: String = "",
    val examName: String = "",
    val examType: String = DakshataExamType.UNIT_TEST.name,
    val className: String = "1",
    val section: String = "A",
    val subjectName: String = "Hindi",
    val maxMarks: Double = 20.0,
    val passingMarks: Double = 7.0,
    val status: String = MarksSheetStatus.DRAFT.name,
    val submittedByUid: String = "",
    val submittedByName: String = "",
    val submittedAtMillis: Long = 0L,
    val reviewedByUid: String = "",
    val reviewedByName: String = "",
    val reviewRemarks: String = "",
    val lockedByUid: String = "",
    val lockedAtMillis: Long = 0L,
    val publishedByUid: String = "",
    val publishedByName: String = "",
    val publishedAtMillis: Long = 0L,
    val versionNumber: Int = 1,
    val entries: Map<String, Map<String, Any>> = emptyMap(),
    val auditHistory: List<Map<String, Any>> = emptyList(),
    val updatedByUid: String = "",
    val copiedFromSectionId: String = "",
    val copiedByUid: String = "",
    val copiedByName: String = "",
    val copiedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: MarksSheetStatus
        get() = MarksSheetStatus.safeValueOf(status)

    val examTypeEnum: DakshataExamType
        get() = DakshataExamType.safeValueOf(examType)

    val parsedEntries: Map<String, StudentMarkCell>
        get() = entries.mapValues { (_, raw) -> StudentMarkCell.fromMap(raw) }

    val parsedAuditHistory: List<MarksAuditEntry>
        get() = auditHistory.map { MarksAuditEntry.fromMap(it) }.sortedByDescending { it.timestampMillis }
}

@Keep
@IgnoreExtraProperties
data class DakshataCompetency(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val className: String = "ALL",
    val subjectName: String = "Hindi",
    val category: String = "Core Competency",
    val titleEn: String = "",
    val titleHi: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val displayTitle: String
        get() = if (titleHi.isNotBlank() && titleEn.isNotBlank()) "$titleHi ($titleEn)"
        else titleEn.ifBlank { titleHi }
}

@Keep
@IgnoreExtraProperties
data class DakshataCompetencyRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "1",
    val section: String = "A",
    val subjectName: String = "Hindi",
    val competencyId: String = "",
    val competencyTitle: String = "",
    val assessmentDateDdMmYyyy: String = todayDdMmYyyyIst(),
    val assessmentMethod: String = "Classroom activity",
    val level: Int = 1,
    val remarks: String = "",
    val evidenceNote: String = "",
    val assessedByUid: String = "",
    val assessedByName: String = "",
    val assessedAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val levelEnum: CompetencyLevel
        get() = CompetencyLevel.fromLevel(level)
}

@Keep
@IgnoreExtraProperties
data class DakshataRemedialPlan(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "1",
    val section: String = "A",
    val subjectName: String = "Hindi",
    val triggerReason: String = "",
    val activityType: String = RemedialActivityType.WORKSHEET.name,
    val activityDescription: String = "",
    val assignedDateDdMmYyyy: String = todayDdMmYyyyIst(),
    val teacherUid: String = "",
    val teacherName: String = "",
    val completionStatus: String = RemedialCompletionStatus.ASSIGNED.name,
    val initialCompetencyLevel: Int = 1,
    val reassessmentCompetencyLevel: Int = 0,
    val reassessmentMarksPercent: Double = 0.0,
    val improvementNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val activityTypeEnum: RemedialActivityType
        get() = RemedialActivityType.safeValueOf(activityType)

    val statusEnum: RemedialCompletionStatus
        get() = RemedialCompletionStatus.safeValueOf(completionStatus)

    val hasImproved: Boolean
        get() = reassessmentCompetencyLevel > initialCompetencyLevel && initialCompetencyLevel > 0
}

/**
 * Default configurable Class 1–8 Subjects, Grade Bands, and Dakshata Competency Bank
 * (strictly configurable in Firestore `dakshata_exam_configs` & `dakshata_competencies`).
 */
object DakshataDefaults {

    fun defaultSubjects(): List<DakshataSubjectConfig> = listOf(
        DakshataSubjectConfig("Hindi", "हिन्दी", true, listOf("1", "2", "3", "4", "5", "6", "7", "8"), 100.0, 33.0, true),
        DakshataSubjectConfig("English", "अंग्रेज़ी", true, listOf("1", "2", "3", "4", "5", "6", "7", "8"), 100.0, 33.0, true),
        DakshataSubjectConfig("Mathematics", "गणित", true, listOf("1", "2", "3", "4", "5", "6", "7", "8"), 100.0, 33.0, true),
        DakshataSubjectConfig("Environmental Studies (EVS)", "पर्यावरण अध्ययन", true, listOf("1", "2", "3", "4", "5"), 100.0, 33.0, true),
        DakshataSubjectConfig("Science", "विज्ञान", true, listOf("6", "7", "8"), 100.0, 33.0, true),
        DakshataSubjectConfig("Social Science", "सामाजिक विज्ञान", true, listOf("6", "7", "8"), 100.0, 33.0, true),
        DakshataSubjectConfig("Sanskrit", "संस्कृत", true, listOf("6", "7", "8"), 100.0, 33.0, true),
        DakshataSubjectConfig("General Knowledge", "सामान्य ज्ञान", true, listOf("1", "2", "3", "4", "5", "6", "7", "8"), 50.0, 17.0, true),
        DakshataSubjectConfig("Computer", "कंप्यूटर", true, listOf("3", "4", "5", "6", "7", "8"), 50.0, 17.0, true),
        DakshataSubjectConfig("Art & Craft", "कला एवं शिल्प", true, listOf("1", "2", "3", "4", "5", "6", "7", "8"), 50.0, 17.0, true),
        DakshataSubjectConfig("Physical Education", "शारीरिक शिक्षा", true, listOf("1", "2", "3", "4", "5", "6", "7", "8"), 50.0, 17.0, true)
    )

    fun defaultGradeBands(): List<GradeBandConfig> = listOf(
        GradeBandConfig(90.0, 100.0, "A+", "Outstanding / उत्कृष्ट", true),
        GradeBandConfig(80.0, 89.99, "A", "Excellent / अति उत्तम", true),
        GradeBandConfig(70.0, 79.99, "B+", "Very Good / बहुत अच्छा", true),
        GradeBandConfig(60.0, 69.99, "B", "Good / अच्छा", true),
        GradeBandConfig(50.0, 59.99, "C", "Satisfactory / संतोषजनक", true),
        GradeBandConfig(40.0, 49.99, "D", "Needs Improvement / सुधार आवश्यक", true),
        GradeBandConfig(0.0, 39.99, "E", "Remedial Support / उपचारात्मक सहायता", false)
    )

    fun defaultCompetencyBank(): List<DakshataCompetency> = listOf(
        // Hindi
        DakshataCompetency("def_hi_1", "", "ALL", "Hindi", "Reading", "Reading fluency", "पठन प्रवाह", true),
        DakshataCompetency("def_hi_2", "", "ALL", "Hindi", "Reading", "Reading comprehension", "पठन बोध", true),
        DakshataCompetency("def_hi_3", "", "ALL", "Hindi", "Writing", "Writing skills", "लेखन कौशल", true),
        DakshataCompetency("def_hi_4", "", "ALL", "Hindi", "Language", "Vocabulary", "शब्द भंडार", true),
        DakshataCompetency("def_hi_5", "", "ALL", "Hindi", "Speaking", "Oral expression", "मौखिक अभिव्यक्ति", true),
        DakshataCompetency("def_hi_6", "", "ALL", "Hindi", "Language", "Grammar", "व्याकरण", true),
        DakshataCompetency("def_hi_7", "", "ALL", "Hindi", "Writing", "Creative writing", "रचनात्मक लेखन", true),
        // English
        DakshataCompetency("def_en_1", "", "ALL", "English", "Listening", "Listening", "श्रवण कौशल", true),
        DakshataCompetency("def_en_2", "", "ALL", "English", "Speaking", "Speaking", "वाचन कौशल", true),
        DakshataCompetency("def_en_3", "", "ALL", "English", "Reading", "Reading", "पठन कौशल", true),
        DakshataCompetency("def_en_4", "", "ALL", "English", "Writing", "Writing", "लेखन कौशल", true),
        DakshataCompetency("def_en_5", "", "ALL", "English", "Language", "Vocabulary", "शब्दावली", true),
        DakshataCompetency("def_en_6", "", "ALL", "English", "Language", "Grammar", "व्याकरण", true),
        DakshataCompetency("def_en_7", "", "ALL", "English", "Reading", "Comprehension", "अर्थ ग्रहण", true),
        // Mathematics
        DakshataCompetency("def_ma_1", "", "ALL", "Mathematics", "Numbers", "Number recognition", "संख्या पहचान", true),
        DakshataCompetency("def_ma_2", "", "ALL", "Mathematics", "Operations", "Number operations", "संख्या संक्रियाएँ", true),
        DakshataCompetency("def_ma_3", "", "ALL", "Mathematics", "Reasoning", "Mathematical reasoning", "गणितीय तर्क", true),
        DakshataCompetency("def_ma_4", "", "ALL", "Mathematics", "Application", "Problem solving", "समस्या समाधान", true),
        DakshataCompetency("def_ma_5", "", "ALL", "Mathematics", "Measurement", "Measurement", "मापन", true),
        DakshataCompetency("def_ma_6", "", "ALL", "Mathematics", "Geometry", "Geometry", "ज्यामिति", true),
        DakshataCompetency("def_ma_7", "", "ALL", "Mathematics", "Numbers", "Fractions", "भिन्न", true),
        DakshataCompetency("def_ma_8", "", "ALL", "Mathematics", "Operations", "Multiplication and division", "गुणा एवं भाग", true),
        DakshataCompetency("def_ma_9", "", "ALL", "Mathematics", "Application", "Application of mathematics", "दैनिक जीवन में गणित", true),
        // EVS / Science
        DakshataCompetency("def_ev_1", "", "ALL", "Environmental Studies (EVS)", "Inquiry", "Observation", "अवलोकन", true),
        DakshataCompetency("def_ev_2", "", "ALL", "Environmental Studies (EVS)", "Concepts", "Understanding concepts", "अवधारणा समझ", true),
        DakshataCompetency("def_ev_3", "", "ALL", "Environmental Studies (EVS)", "Analysis", "Classification", "वर्गीकरण", true),
        DakshataCompetency("def_ev_4", "", "ALL", "Environmental Studies (EVS)", "Application", "Environmental awareness", "पर्यावरण जागरूकता", true),
        DakshataCompetency("def_sc_1", "", "ALL", "Science", "Inquiry", "Observation", "अवलोकन", true),
        DakshataCompetency("def_sc_2", "", "ALL", "Science", "Concepts", "Understanding concepts", "वैज्ञानिक अवधारणा", true),
        DakshataCompetency("def_sc_3", "", "ALL", "Science", "Analysis", "Classification", "वर्गीकरण", true),
        DakshataCompetency("def_sc_4", "", "ALL", "Science", "Practical", "Practical application", "व्यावहारिक प्रयोग", true),
        DakshataCompetency("def_sc_5", "", "ALL", "Science", "Reasoning", "Scientific reasoning", "वैज्ञानिक तर्कशक्ति", true),
        DakshataCompetency("def_sc_6", "", "ALL", "Science", "Environment", "Environmental awareness", "पर्यावरण चेतना", true),
        // Social Science
        DakshataCompetency("def_ss_1", "", "ALL", "Social Science", "Society", "Understanding society", "समाज की समझ", true),
        DakshataCompetency("def_ss_2", "", "ALL", "Social Science", "Geography", "Geography concepts", "भौगोलिक अवधारणाएँ", true),
        DakshataCompetency("def_ss_3", "", "ALL", "Social Science", "History", "Historical understanding", "ऐतिहासिक समझ", true),
        DakshataCompetency("def_ss_4", "", "ALL", "Social Science", "Civics", "Civic awareness", "नागरिक जागरूकता", true),
        DakshataCompetency("def_ss_5", "", "ALL", "Social Science", "Skills", "Map reading", "मानचित्र पठन", true),
        DakshataCompetency("def_ss_6", "", "ALL", "Social Science", "Analysis", "Critical thinking", "आलोचनात्मक चिंतन", true)
    )
}
