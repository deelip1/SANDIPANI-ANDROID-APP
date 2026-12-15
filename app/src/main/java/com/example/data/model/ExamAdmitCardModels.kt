package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AdmitCardPrintLayout(
    val hindiLabel: String,
    val englishLabel: String
) {
    TWO_PER_A4("2 प्रवेश पत्र / A4 पृष्ठ (कंपैक्ट)", "2 Admit Cards / A4 Page (Compact)"),
    ONE_PER_A4("1 पूर्ण A4 पृष्ठ / प्रवेश पत्र", "1 Full A4 Page / Admit Card");

    val bilingualLabel: String get() = "$hindiLabel • $englishLabel"

    companion object {
        fun safeValueOf(raw: String?): AdmitCardPrintLayout =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: TWO_PER_A4
    }
}

enum class TimetablePageOrientation(
    val hindiLabel: String,
    val englishLabel: String
) {
    PORTRAIT("A4 पोर्ट्रेट (खड़ा पृष्ठ)", "A4 Portrait"),
    LANDSCAPE("A4 लैंडस्केप (आड़ा पृष्ठ)", "A4 Landscape");

    companion object {
        fun safeValueOf(raw: String?): TimetablePageOrientation =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LANDSCAPE
    }
}

enum class AdmitCardEligibilityStatus(
    val hindiLabel: String,
    val englishLabel: String
) {
    ELIGIBLE("पात्र (Eligible)", "Eligible"),
    ALLOWED_OVERRIDE("प्राचार्य अनुमति (Allowed)", "Principal Allowed"),
    ON_HOLD("रोका गया (On Hold <75%)", "On Hold (<75%)");

    val isIssuable: Boolean get() = this != ON_HOLD

    companion object {
        fun safeValueOf(raw: String?): AdmitCardEligibilityStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ELIGIBLE
    }
}

/**
 * Editable school-wide Admit Card instructions, Roll No. & Room Allotment defaults,
 * and 75% Attendance Eligibility threshold.
 * Stored in `/exam_admit_card_configs/{ownerId}`.
 */
@Keep
@IgnoreExtraProperties
data class ExamAdmitCardPolicy(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val instructionsHi: List<String> = DEFAULT_INSTRUCTIONS_HI,
    val instructionsEn: List<String> = DEFAULT_INSTRUCTIONS_EN,
    val defaultRollPrefix: String = "SVBP26-",
    val defaultRollStart: Int = 1001,
    val defaultRoomStart: Int = 1,
    val defaultRoomCapacity: Int = 24,
    val enforceAttendance75Flag: Boolean = true,
    val minAttendancePercent: Double = 75.0,
    val defaultLayoutMode: String = AdmitCardPrintLayout.TWO_PER_A4.name,
    val updatedByUid: String = "",
    val updatedByName: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveInstructionsHi: List<String>
        get() = instructionsHi.filter { it.isNotBlank() }.ifEmpty { DEFAULT_INSTRUCTIONS_HI }

    val effectiveInstructionsEn: List<String>
        get() = instructionsEn.filter { it.isNotBlank() }.ifEmpty { DEFAULT_INSTRUCTIONS_EN }

    val layoutEnum: AdmitCardPrintLayout
        get() = AdmitCardPrintLayout.safeValueOf(defaultLayoutMode)

    companion object {
        val DEFAULT_INSTRUCTIONS_HI = listOf(
            "परीक्षा प्रारंभ होने से कम से कम 30 मिनट पूर्व परीक्षा कक्ष में उपस्थित होना अनिवार्य है।",
            "प्रत्येक परीक्षा दिवस पर यह प्रवेश पत्र एवं विद्यालय का परिचय पत्र (ID Card) साथ लाना अनिवार्य है।",
            "परीक्षा कक्ष में मोबाइल फोन, स्मार्टवॉच, कैलकुलेटर या कोई भी इलेक्ट्रॉनिक उपकरण पूर्णतः वर्जित है।",
            "उत्तर-पुस्तिका पर निर्धारित स्थान पर अपना रोल नंबर स्पष्ट लिखें एवं अनुशासन बनाए रखें।"
        )

        val DEFAULT_INSTRUCTIONS_EN = listOf(
            "Report to the Examination Hall at least 30 minutes before the scheduled start time.",
            "Carrying this Admit Card and School Identity Card on every examination day is mandatory.",
            "Mobile phones, smartwatches, calculators, or any electronic gadgets are strictly prohibited.",
            "Write your Exam Roll Number legibly on the answer sheet and maintain strict exam discipline."
        )
    }
}

/**
 * Per-student, per-exam-term Admit Card allocation record (Exam Roll No., Room, Seat/Bench,
 * Attendance Eligibility % and Principal Allow / Hold decision).
 * Stored in `/exam_admit_cards/{docId}`.
 */
@Keep
@IgnoreExtraProperties
data class StudentExamAdmitCardRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val termType: String = ExamTermType.LOCAL_ANNUAL.name,
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "",
    val section: String = "A",
    val streamCode: String = "",
    val examRollNo: String = "",
    val roomNo: String = "",
    val seatNo: Int = 0,
    val attendancePercent: Double = 0.0,
    val attendancePresentDays: Int = 0,
    val attendanceTotalDays: Int = 0,
    val eligibilityStatus: String = AdmitCardEligibilityStatus.ELIGIBLE.name,
    val holdReason: String = "",
    val issuedAtIso: String = "",
    val updatedByUid: String = "",
    val updatedByName: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val termEnum: ExamTermType get() = ExamTermType.safeValueOf(termType)
    val eligibilityEnum: AdmitCardEligibilityStatus get() = AdmitCardEligibilityStatus.safeValueOf(eligibilityStatus)
}
