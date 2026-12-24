package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

enum class ExamTermType(
    val hindiLabel: String,
    val englishLabel: String,
    val defaultMaxMarks: Double,
    val defaultPassingMarks: Double
) {
    QUARTERLY("त्रैमासिक परीक्षा", "Quarterly Exam", 50.0, 17.0),
    HALF_YEARLY("अर्धवार्षिक परीक्षा", "Half-Yearly Exam", 80.0, 27.0),
    LOCAL_ANNUAL("स्थानीय वार्षिक परीक्षा", "Local Annual Exam (1–8, 9 & 11)", 100.0, 33.0),
    ANNUAL("वार्षिक परीक्षा", "Annual / Board-Pattern Exam", 100.0, 33.0),
    UNIT_TEST("मासिक / इकाई परीक्षा", "Monthly / Unit Test", 20.0, 7.0),
    PRE_BOARD("प्री-बोर्ड / अभ्यास परीक्षा", "Pre-Board / Practice Exam", 80.0, 27.0),
    SUPPLEMENTARY("पूरक परीक्षा", "Supplementary Exam", 100.0, 33.0);

    val bilingualLabel: String get() = "$hindiLabel ($englishLabel)"

    companion object {
        fun safeValueOf(raw: String?): ExamTermType =
            entries.firstOrNull {
                it.name.equals(raw?.trim(), ignoreCase = true) ||
                    (raw?.trim().equals("MONTHLY_UNIT", ignoreCase = true) && it == UNIT_TEST)
            } ?: QUARTERLY
    }
}

enum class ExamShift(
    val hindiLabel: String,
    val englishLabel: String,
    val defaultStart: String,
    val defaultEnd: String
) {
    MORNING("प्रातः पाली", "Morning", "09:00 AM", "12:00 PM"),
    AFTERNOON("द्वितीय पाली", "Afternoon", "01:00 PM", "04:00 PM");

    val bilingualLabel: String get() = "$hindiLabel ($englishLabel)"

    companion object {
        fun safeValueOf(raw: String?): ExamShift =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MORNING
    }
}

@Keep
@IgnoreExtraProperties
data class TermExamSchedule(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val termType: String = ExamTermType.QUARTERLY.name,
    val wing: String = SchoolWing.MIDDLE.name,
    val className: String = "",
    val section: String = "A",
    val subjectName: String = "",
    val subjectCode: String = "",
    val streamCode: String = "",
    val examDateIso: String = "",
    val shift: String = ExamShift.MORNING.name,
    val reportingTime: String = "08:30 AM",
    val startTime: String = "09:00 AM",
    val endTime: String = "12:00 PM",
    val maxMarks: Double = 50.0,
    val theoryMaxMarks: Double = 0.0,
    val practicalMaxMarks: Double = 0.0,
    val hasPractical: Boolean = false,
    val isNsqfVocational: Boolean = false,
    val isAdditionalSubject: Boolean = false,
    val passingMarks: Double = 17.0,
    val roomNo: String = "",
    val invigilatorName: String = "",
    val invigilatorUid: String = "",
    val instructions: String = "",
    val status: String = "SCHEDULED", // SCHEDULED | COMPLETED | PUBLISHED
    val createdByUid: String = "",
    val createdByName: String = "",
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val termEnum: ExamTermType get() = ExamTermType.safeValueOf(termType)
    val shiftEnum: ExamShift get() = ExamShift.safeValueOf(shift)
    val wingEnum: SchoolWing get() = SchoolWing.entries.firstOrNull { it.name == wing }
        ?: SchoolWing.wingForClass(className)
        ?: SchoolWing.MIDDLE
    val classSectionLabel: String get() = "कक्षा $className-$section"
    val isHighOrHigherSecondary: Boolean
        get() = className.trim() in setOf("9", "10", "11", "12")
    val effectiveTheoryMax: Double
        get() = if (theoryMaxMarks > 0.0) theoryMaxMarks
        else if (hasPractical && practicalMaxMarks > 0.0) (maxMarks - practicalMaxMarks).coerceAtLeast(0.0)
        else maxMarks
    val effectivePracticalMax: Double
        get() = if (practicalMaxMarks > 0.0) practicalMaxMarks else 0.0
    val usesSplitMarks: Boolean
        get() = effectivePracticalMax > 0.0 || (hasPractical && effectiveTheoryMax < maxMarks)
}

@Keep
@IgnoreExtraProperties
data class TermExamMarkRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val scheduleId: String = "",
    val academicSession: String = "2026-27",
    val termType: String = ExamTermType.QUARTERLY.name,
    val wing: String = SchoolWing.MIDDLE.name,
    val className: String = "",
    val section: String = "A",
    val subjectName: String = "",
    val subjectCode: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val rollNo: String = "",
    val theoryMarks: Double = 0.0,
    val practicalMarks: Double = 0.0,
    val theoryMaxMarks: Double = 0.0,
    val practicalMaxMarks: Double = 0.0,
    val obtainedMarks: Double = 0.0,
    val maxMarks: Double = 50.0,
    val passingMarks: Double = 17.0,
    val graceMarks: Double = 0.0,
    val absent: Boolean = false,
    val percentage: Double = 0.0,
    val grade: String = "E",
    val distinction: Boolean = false,
    val passed: Boolean = false,
    val resultStatus: String = "PENDING", // PASS | SUPP | FAIL | ABSENT | PENDING
    val approvalStatus: String = "DRAFT", // DRAFT | APPROVED | PUBLISHED
    val approvedByUid: String = "",
    val approvedByName: String = "",
    val remarks: String = "",
    val enteredByUid: String = "",
    val enteredByName: String = "",
    val createdByUid: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val termEnum: ExamTermType get() = ExamTermType.safeValueOf(termType)
    val wingEnum: SchoolWing get() = SchoolWing.entries.firstOrNull { it.name == wing }
        ?: SchoolWing.wingForClass(className)
        ?: SchoolWing.MIDDLE
}
