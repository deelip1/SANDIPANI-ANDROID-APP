package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * MPBSE & DPI MP Official Streams / Subject Groups for Classes 9–12.
 */
enum class MpbseStreamGroup(
    val code: String,
    val hindiLabel: String,
    val englishLabel: String,
    val applicableClasses: Set<String>
) {
    HIGH_SCHOOL_GENERAL(
        code = "HIGH_SCHOOL_GENERAL",
        hindiLabel = "हाई स्कूल सामान्य (6 विषय)",
        englishLabel = "High School General (6 Core)",
        applicableClasses = setOf("9", "10")
    ),
    SCIENCE_PCM(
        code = "SCIENCE_PCM",
        hindiLabel = "विज्ञान संकाय – गणित (PCM)",
        englishLabel = "Science Stream – PCM",
        applicableClasses = setOf("11", "12")
    ),
    SCIENCE_PCB(
        code = "SCIENCE_PCB",
        hindiLabel = "विज्ञान संकाय – जीव विज्ञान (PCB)",
        englishLabel = "Science Stream – PCB",
        applicableClasses = setOf("11", "12")
    ),
    SCIENCE_PCMB(
        code = "SCIENCE_PCMB",
        hindiLabel = "विज्ञान संकाय – PCMB (अतिरिक्त जीव विज्ञान)",
        englishLabel = "Science Stream – PCMB",
        applicableClasses = setOf("11", "12")
    ),
    COMMERCE(
        code = "COMMERCE",
        hindiLabel = "वाणिज्य संकाय (Commerce)",
        englishLabel = "Commerce Stream",
        applicableClasses = setOf("11", "12")
    ),
    ARTS(
        code = "ARTS",
        hindiLabel = "कला / मानविकी संकाय (Arts)",
        englishLabel = "Arts / Humanities Stream",
        applicableClasses = setOf("11", "12")
    ),
    AGRICULTURE(
        code = "AGRICULTURE",
        hindiLabel = "कृषि संकाय (Agriculture)",
        englishLabel = "Agriculture Stream",
        applicableClasses = setOf("11", "12")
    ),
    HOME_SCIENCE(
        code = "HOME_SCIENCE",
        hindiLabel = "गृह विज्ञान संकाय (Home Science)",
        englishLabel = "Home Science Stream",
        applicableClasses = setOf("11", "12")
    );

    val bilingualLabel: String get() = "$hindiLabel / $englishLabel"

    companion object {
        fun forClass(className: String): List<MpbseStreamGroup> {
            val clean = className.trim()
            return entries.filter { clean in it.applicableClasses }
        }

        fun safeValueOf(raw: String?, className: String = "11"): MpbseStreamGroup {
            val clean = raw?.trim().orEmpty()
            entries.firstOrNull {
                it.code.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            }?.let { return it }
            return if (className.trim() in setOf("9", "10")) HIGH_SCHOOL_GENERAL else SCIENCE_PCM
        }
    }
}

/**
 * Annual Result Formula Mode per DPI MP norms:
 * - DIRECT_ANNUAL: Final annual result is strictly from Annual Examination marks (100%).
 * - DPI_WEIGHTED: Weighted aggregate combining Quarterly + Half-Yearly + Annual percentages.
 */
enum class AnnualWeightageMode(
    val hindiLabel: String,
    val englishLabel: String
) {
    DIRECT_ANNUAL("प्रत्यक्ष वार्षिक परीक्षा (100% Annual)", "Direct Annual (100%)"),
    DPI_WEIGHTED("DPI भारित सूत्र (त्रैमासिक + अर्धवार्षिक + वार्षिक)", "DPI Weighted (Q + HY + Annual)");

    val bilingualLabel: String get() = "$hindiLabel / $englishLabel"

    companion object {
        fun safeValueOf(raw: String?): AnnualWeightageMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: DIRECT_ANNUAL
    }
}

/**
 * MPBSE Subject Blueprint carrying exact Theory + Practical/Project/Internal split.
 */
data class MpbseSubjectBlueprint(
    val subjectCode: String,
    val nameHi: String,
    val nameEn: String,
    val theoryMax: Double,
    val practicalMax: Double,
    val practicalLabel: String = "प्रायोगिक/प्रोजेक्ट",
    val isPracticalSubject: Boolean = practicalMax >= 30.0,
    val isNsqfVocational: Boolean = false,
    val isLanguage: Boolean = false,
    val streamCodes: Set<String> = emptySet(),
    val applicableClasses: Set<String> = setOf("9", "10", "11", "12")
) {
    val totalMax: Double get() = theoryMax + practicalMax
    val passingMarks: Double get() = kotlin.math.ceil(totalMax * 0.33)
    val bilingualName: String get() = "$nameHi ($nameEn)"
    val splitBadge: String
        get() = if (practicalMax > 0.0) "${theoryMax.toInt()}Th + ${practicalMax.toInt()}Pr = ${totalMax.toInt()}"
        else "${totalMax.toInt()}"
}

/**
 * Official MPBSE & DPI MP Subject Catalog for Classes 9–12 (editable/extensible via School Policy Config).
 */
object MpbseSubjectCatalog {

    // Class 9 & 10 Core Subjects (75 Theory + 25 Project/Internal/Practical = 100)
    val HIGH_SCHOOL_CORE: List<MpbseSubjectBlueprint> = listOf(
        MpbseSubjectBlueprint("401", "प्रथम भाषा: हिन्दी", "Hindi", 75.0, 25.0, "आंतरिक/प्रोजेक्ट", false, false, true, setOf("HIGH_SCHOOL_GENERAL"), setOf("9", "10")),
        MpbseSubjectBlueprint("411", "द्वितीय भाषा: अंग्रेजी", "English", 75.0, 25.0, "आंतरिक/प्रोजेक्ट", false, false, true, setOf("HIGH_SCHOOL_GENERAL"), setOf("9", "10")),
        MpbseSubjectBlueprint("512", "तृतीय भाषा: संस्कृत", "Sanskrit", 75.0, 25.0, "आंतरिक/प्रोजेक्ट", false, false, true, setOf("HIGH_SCHOOL_GENERAL"), setOf("9", "10")),
        MpbseSubjectBlueprint("513", "तृतीय भाषा: उर्दू", "Urdu", 75.0, 25.0, "आंतरिक/प्रोजेक्ट", false, false, true, setOf("HIGH_SCHOOL_GENERAL"), setOf("9", "10")),
        MpbseSubjectBlueprint("514", "तृतीय भाषा: मराठी", "Marathi", 75.0, 25.0, "आंतरिक/प्रोजेक्ट", false, false, true, setOf("HIGH_SCHOOL_GENERAL"), setOf("9", "10")),
        MpbseSubjectBlueprint("100", "गणित", "Mathematics", 75.0, 25.0, "आंतरिक/प्रोजेक्ट", false, false, false, setOf("HIGH_SCHOOL_GENERAL"), setOf("9", "10")),
        MpbseSubjectBlueprint("200", "विज्ञान", "Science", 75.0, 25.0, "प्रायोगिक/प्रोजेक्ट", true, false, false, setOf("HIGH_SCHOOL_GENERAL"), setOf("9", "10")),
        MpbseSubjectBlueprint("300", "सामाजिक विज्ञान", "Social Science", 75.0, 25.0, "प्रोजेक्ट/आंतरिक", false, false, false, setOf("HIGH_SCHOOL_GENERAL"), setOf("9", "10"))
    )

    // Class 9-12 NSQF Vocational Subjects (Optional / Additional)
    val NSQF_VOCATIONAL: List<MpbseSubjectBlueprint> = listOf(
        MpbseSubjectBlueprint("801", "व्यावसायिक: IT/ITeS", "IT/ITeS (NSQF)", 50.0, 50.0, "प्रायोगिक/कौशल", true, true, false, emptySet(), setOf("9", "10", "11", "12")),
        MpbseSubjectBlueprint("802", "व्यावसायिक: इलेक्ट्रॉनिक्स एवं हार्डवेयर", "Electronics & Hardware", 50.0, 50.0, "प्रायोगिक/कौशल", true, true, false, emptySet(), setOf("9", "10", "11", "12")),
        MpbseSubjectBlueprint("803", "व्यावसायिक: हेल्थकेयर", "Healthcare (NSQF)", 50.0, 50.0, "प्रायोगिक/कौशल", true, true, false, emptySet(), setOf("9", "10", "11", "12")),
        MpbseSubjectBlueprint("804", "व्यावसायिक: ब्यूटी एंड वेलनेस", "Beauty & Wellness", 50.0, 50.0, "प्रायोगिक/कौशल", true, true, false, emptySet(), setOf("9", "10", "11", "12")),
        MpbseSubjectBlueprint("805", "व्यावसायिक: रिटेल", "Retail (NSQF)", 50.0, 50.0, "प्रायोगिक/कौशल", true, true, false, emptySet(), setOf("9", "10", "11", "12")),
        MpbseSubjectBlueprint("806", "व्यावसायिक: कृषि (NSQF)", "Agriculture (NSQF)", 50.0, 50.0, "प्रायोगिक/कौशल", true, true, false, emptySet(), setOf("9", "10", "11", "12")),
        MpbseSubjectBlueprint("807", "व्यावसायिक: प्लंबिंग", "Plumbing (NSQF)", 50.0, 50.0, "प्रायोगिक/कौशल", true, true, false, emptySet(), setOf("9", "10", "11", "12")),
        MpbseSubjectBlueprint("808", "व्यावसायिक: सिक्योरिटी", "Security (NSQF)", 50.0, 50.0, "प्रायोगिक/कौशल", true, true, false, emptySet(), setOf("9", "10", "11", "12")),
        MpbseSubjectBlueprint("809", "व्यावसायिक: टूरिज्म एंड हॉस्पिटैलिटी", "Tourism & Hospitality", 50.0, 50.0, "प्रायोगिक/कौशल", true, true, false, emptySet(), setOf("9", "10", "11", "12")),
        MpbseSubjectBlueprint("810", "व्यावसायिक: ए.आई. (आर्टिफिशियल इंटेलिजेंस)", "Artificial Intelligence (AI / NSQF)", 50.0, 50.0, "प्रायोगिक/कौशल", true, true, false, emptySet(), setOf("9", "10", "11", "12"))
    )

    // Class 11 & 12 Compulsory Languages (80 Theory + 20 Project = 100)
    val HIGHER_SECONDARY_LANGUAGES: List<MpbseSubjectBlueprint> = listOf(
        MpbseSubjectBlueprint("051", "हिन्दी", "Hindi", 80.0, 20.0, "प्रोजेक्ट", false, false, true, setOf("SCIENCE_PCM", "SCIENCE_PCB", "SCIENCE_PCMB", "COMMERCE", "ARTS", "AGRICULTURE", "HOME_SCIENCE"), setOf("11", "12")),
        MpbseSubjectBlueprint("052", "अंग्रेजी", "English", 80.0, 20.0, "प्रोजेक्ट", false, false, true, setOf("SCIENCE_PCM", "SCIENCE_PCB", "SCIENCE_PCMB", "COMMERCE", "ARTS", "AGRICULTURE", "HOME_SCIENCE"), setOf("11", "12")),
        MpbseSubjectBlueprint("053", "संस्कृत", "Sanskrit", 80.0, 20.0, "प्रोजेक्ट", false, false, true, setOf("ARTS", "COMMERCE", "HOME_SCIENCE"), setOf("11", "12")),
        MpbseSubjectBlueprint("054", "उर्दू", "Urdu", 80.0, 20.0, "प्रोजेक्ट", false, false, true, setOf("ARTS", "COMMERCE"), setOf("11", "12"))
    )

    // Class 11 & 12 Stream Electives (MPBSE Exact Splits: 70+30 Practical / 80+20 Project)
    val HIGHER_SECONDARY_ELECTIVES: List<MpbseSubjectBlueprint> = listOf(
        // Science (PCM / PCB / PCMB)
        MpbseSubjectBlueprint("210", "भौतिक शास्त्र", "Physics", 70.0, 30.0, "प्रायोगिक", true, false, false, setOf("SCIENCE_PCM", "SCIENCE_PCB", "SCIENCE_PCMB"), setOf("11", "12")),
        MpbseSubjectBlueprint("220", "रसायन शास्त्र", "Chemistry", 70.0, 30.0, "प्रायोगिक", true, false, false, setOf("SCIENCE_PCM", "SCIENCE_PCB", "SCIENCE_PCMB"), setOf("11", "12")),
        MpbseSubjectBlueprint("150", "गणित", "Mathematics", 80.0, 20.0, "प्रोजेक्ट", false, false, false, setOf("SCIENCE_PCM", "SCIENCE_PCMB"), setOf("11", "12")),
        MpbseSubjectBlueprint("231", "जीव विज्ञान", "Biology", 70.0, 30.0, "प्रायोगिक", true, false, false, setOf("SCIENCE_PCB", "SCIENCE_PCMB"), setOf("11", "12")),
        // Commerce
        MpbseSubjectBlueprint("320", "लेखाशास्त्र", "Accountancy", 80.0, 20.0, "प्रोजेक्ट", false, false, false, setOf("COMMERCE"), setOf("11", "12")),
        MpbseSubjectBlueprint("310", "व्यवसाय अध्ययन", "Business Studies", 80.0, 20.0, "प्रोजेक्ट", false, false, false, setOf("COMMERCE"), setOf("11", "12")),
        MpbseSubjectBlueprint("140", "अर्थशास्त्र", "Economics", 80.0, 20.0, "प्रोजेक्ट", false, false, false, setOf("COMMERCE", "ARTS"), setOf("11", "12")),
        MpbseSubjectBlueprint("351", "इन्फॉर्मेटिक्स प्रैक्टिसेस (IP)", "Informatics Practices", 70.0, 30.0, "प्रायोगिक", true, false, false, setOf("COMMERCE", "SCIENCE_PCM", "ARTS"), setOf("11", "12")),
        MpbseSubjectBlueprint("352", "एप्लाइड मैथ्स", "Applied Mathematics", 80.0, 20.0, "प्रोजेक्ट", false, false, false, setOf("COMMERCE"), setOf("11", "12")),
        // Arts / Humanities
        MpbseSubjectBlueprint("110", "इतिहास", "History", 80.0, 20.0, "प्रोजेक्ट", false, false, false, setOf("ARTS"), setOf("11", "12")),
        MpbseSubjectBlueprint("130", "राजनीति विज्ञान", "Political Science", 80.0, 20.0, "प्रोजेक्ट", false, false, false, setOf("ARTS"), setOf("11", "12")),
        MpbseSubjectBlueprint("120", "भूगोल", "Geography", 70.0, 30.0, "प्रायोगिक", true, false, false, setOf("ARTS"), setOf("11", "12")),
        MpbseSubjectBlueprint("166", "समाजशास्त्र", "Sociology", 80.0, 20.0, "प्रोजेक्ट", false, false, false, setOf("ARTS"), setOf("11", "12")),
        MpbseSubjectBlueprint("161", "मनोविज्ञान", "Psychology", 70.0, 30.0, "प्रायोगिक", true, false, false, setOf("ARTS"), setOf("11", "12")),
        MpbseSubjectBlueprint("167", "गृह विज्ञान", "Home Science", 70.0, 30.0, "प्रायोगिक", true, false, false, setOf("ARTS", "HOME_SCIENCE"), setOf("11", "12")),
        MpbseSubjectBlueprint("168", "ललित कला", "Fine Arts", 70.0, 30.0, "प्रायोगिक", true, false, false, setOf("ARTS"), setOf("11", "12")),
        MpbseSubjectBlueprint("169", "संस्कृत साहित्य", "Sanskrit Literature", 80.0, 20.0, "प्रोजेक्ट", false, false, false, setOf("ARTS"), setOf("11", "12")),
        // Agriculture Stream
        MpbseSubjectBlueprint("410", "फसल उत्पादन एवं उद्यानशास्त्र", "Crop Production & Horticulture", 70.0, 30.0, "प्रायोगिक", true, false, false, setOf("AGRICULTURE"), setOf("11", "12")),
        MpbseSubjectBlueprint("420", "पशुपालन, दुग्ध व्यवसाय व मत्स्यपालन", "Animal Husbandry & Dairy", 70.0, 30.0, "प्रायोगिक", true, false, false, setOf("AGRICULTURE"), setOf("11", "12")),
        MpbseSubjectBlueprint("430", "कृषि उपयोगी विज्ञान एवं गणित के तत्व", "Elements of Science & Maths (Agri)", 70.0, 30.0, "प्रायोगिक", true, false, false, setOf("AGRICULTURE"), setOf("11", "12")),
        // Home Science Stream
        MpbseSubjectBlueprint("510", "गृह प्रबंध, पोषण एवं वस्त्र विज्ञान", "Home Management, Nutrition & Textiles", 70.0, 30.0, "प्रायोगिक", true, false, false, setOf("HOME_SCIENCE"), setOf("11", "12")),
        MpbseSubjectBlueprint("520", "शरीर रचना, क्रिया विज्ञान एवं स्वास्थ्य", "Anatomy, Physiology & Hygiene", 70.0, 30.0, "प्रायोगिक", true, false, false, setOf("HOME_SCIENCE"), setOf("11", "12")),
        MpbseSubjectBlueprint("530", "विज्ञान के तत्व", "Elements of Science", 70.0, 30.0, "प्रायोगिक", true, false, false, setOf("HOME_SCIENCE"), setOf("11", "12"))
    )

    val ALL_SUBJECTS: List<MpbseSubjectBlueprint> =
        HIGH_SCHOOL_CORE + HIGHER_SECONDARY_LANGUAGES + HIGHER_SECONDARY_ELECTIVES + NSQF_VOCATIONAL

    fun defaultSubjectsForStream(className: String, stream: MpbseStreamGroup): List<MpbseSubjectBlueprint> {
        val cleanClass = className.trim()
        if (cleanClass in setOf("9", "10") || stream == MpbseStreamGroup.HIGH_SCHOOL_GENERAL) {
            return listOf("401", "411", "512", "100", "200", "300").mapNotNull { code ->
                HIGH_SCHOOL_CORE.firstOrNull { it.subjectCode == code }
            }
        }
        val langCodes = listOf("051", "052")
        val electiveCodes = when (stream) {
            MpbseStreamGroup.SCIENCE_PCM -> listOf("210", "220", "150")
            MpbseStreamGroup.SCIENCE_PCB -> listOf("210", "220", "231")
            MpbseStreamGroup.SCIENCE_PCMB -> listOf("210", "220", "150", "231")
            MpbseStreamGroup.COMMERCE -> listOf("320", "310", "140")
            MpbseStreamGroup.ARTS -> listOf("110", "130", "120")
            MpbseStreamGroup.AGRICULTURE -> listOf("410", "420", "430")
            MpbseStreamGroup.HOME_SCIENCE -> listOf("510", "520", "530")
            MpbseStreamGroup.HIGH_SCHOOL_GENERAL -> listOf("100", "200", "300")
        }
        return (langCodes + electiveCodes).mapNotNull { code ->
            ALL_SUBJECTS.firstOrNull { it.subjectCode == code }
        }
    }

    fun availableSubjectsForClassAndStream(className: String, stream: MpbseStreamGroup): List<MpbseSubjectBlueprint> {
        val cleanClass = className.trim()
        return if (cleanClass in setOf("9", "10")) {
            HIGH_SCHOOL_CORE + NSQF_VOCATIONAL
        } else {
            HIGHER_SECONDARY_LANGUAGES +
                HIGHER_SECONDARY_ELECTIVES.filter { stream.code in it.streamCodes || it.streamCodes.isEmpty() } +
                NSQF_VOCATIONAL
        }
    }

    fun findBlueprint(subjectNameOrCode: String, className: String = ""): MpbseSubjectBlueprint? {
        val q = subjectNameOrCode.trim()
        if (q.isBlank()) return null
        val classFiltered = if (className.trim() in setOf("9", "10")) {
            HIGH_SCHOOL_CORE + NSQF_VOCATIONAL
        } else if (className.trim() in setOf("11", "12")) {
            HIGHER_SECONDARY_LANGUAGES + HIGHER_SECONDARY_ELECTIVES + NSQF_VOCATIONAL
        } else {
            ALL_SUBJECTS
        }
        return classFiltered.firstOrNull { bp ->
            bp.subjectCode.equals(q, ignoreCase = true) ||
                bp.nameEn.equals(q, ignoreCase = true) ||
                bp.nameHi.equals(q, ignoreCase = true) ||
                bp.bilingualName.equals(q, ignoreCase = true) ||
                q.contains(bp.nameEn, ignoreCase = true) ||
                q.contains(bp.nameHi, ignoreCase = true)
        } ?: ALL_SUBJECTS.firstOrNull { bp ->
            bp.subjectCode.equals(q, ignoreCase = true) ||
                bp.nameEn.equals(q, ignoreCase = true) ||
                bp.nameHi.equals(q, ignoreCase = true) ||
                q.contains(bp.nameEn, ignoreCase = true)
        }
    }
}

/**
 * School-wide MPBSE Examination Policy, Board Codes, Weightage & House Configuration.
 * Stored in `/mpbse_exam_configs/{ownerId}`.
 */
@Keep
@IgnoreExtraProperties
data class MpbseExamPolicyConfig(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val udiseCode: String = "23220413604",
    val schoolCode: String = "461001",
    val boardCode: String = "MPBSE-461001",
    val sankulName: String = "संकुल केन्द्र: सरदार वल्लभभाई पटेल सांदीपनि शा.उ.मा.वि., शाजापुर",
    val defaultMedium: String = "हिन्दी माध्यम (Hindi Medium)",
    val bestOfFiveEnabled: Boolean = true,
    val graceMarksEnabled: Boolean = true,
    val maxGraceMarks: Int = 5,
    val annualWeightageMode: String = AnnualWeightageMode.DIRECT_ANNUAL.name,
    val quarterlyWeightPct: Int = 10,
    val halfYearlyWeightPct: Int = 20,
    val annualWeightPct: Int = 70,
    val houses: List<String> = DEFAULT_HOUSES,
    val enabledNsqfSubjects: List<String> = listOf("IT/ITeS (NSQF)", "Electronics & Hardware", "Healthcare (NSQF)", "Agriculture (NSQF)"),
    val customSubjects: List<String> = emptyList(), // Format: "CODE|NameHi|NameEn|TheoryMax|PracticalMax|ClassRange"
    val updatedByUid: String = "",
    val updatedByName: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val weightageModeEnum: AnnualWeightageMode
        get() = AnnualWeightageMode.safeValueOf(annualWeightageMode)

    val effectiveHouses: List<String>
        get() = houses.filter { it.isNotBlank() }.ifEmpty { DEFAULT_HOUSES }

    companion object {
        val DEFAULT_HOUSES = listOf(
            "शिवाजी सदन (Shivaji House)",
            "टैगोर सदन (Tagore House)",
            "रमन सदन (Raman House)",
            "अशोक सदन (Ashoka House)"
        )
    }
}

/**
 * Class 10th MPBSE Mathematics paper tier selection: Basic vs Standard.
 */
enum class Class10MathLevel(
    val code: String,
    val hindiLabel: String,
    val englishLabel: String
) {
    STANDARD("STANDARD", "गणित (Standard)", "Mathematics (Standard)"),
    BASIC("BASIC", "गणित (Basic)", "Mathematics (Basic)");

    val bilingualLabel: String get() = "$hindiLabel / $englishLabel"

    companion object {
        fun safeValueOf(raw: String?): Class10MathLevel =
            entries.firstOrNull {
                it.code.equals(raw?.trim(), ignoreCase = true) || it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: STANDARD
    }
}

/**
 * Per-student Class 9–12 Stream & Subject Group Assignment.
 * Stored in `/mpbse_student_streams/{docId}`.
 */
@Keep
@IgnoreExtraProperties
data class StudentStreamAssignment(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "",
    val section: String = "A",
    val streamCode: String = MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code,
    val mainSubjects: List<String> = emptyList(), // Subject codes or bilingual names (5 or 6 core)
    val additionalSubject: String = "", // Optional 6th / NSQF Vocational / AI / Additional Biology
    val mathLevel: String = Class10MathLevel.STANDARD.code, // STANDARD | BASIC (for Class 10th)
    val medium: String = "हिन्दी माध्यम",
    val houseName: String = "",
    val updatedByUid: String = "",
    val updatedByName: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val streamEnum: MpbseStreamGroup
        get() = MpbseStreamGroup.safeValueOf(streamCode, className)

    val mathLevelEnum: Class10MathLevel
        get() = Class10MathLevel.safeValueOf(mathLevel)
}

/**
 * CCLE (Continuous & Comprehensive Learning & Evaluation – बालसभा एवं शनिवार गतिविधियाँ) Categories.
 */
enum class CcleActivityCategory(
    val hindiLabel: String,
    val englishLabel: String
) {
    LITERARY_CULTURAL("साहित्यिक एवं सांस्कृतिक", "Literary & Cultural (Debate, Essay, Poetry, Folk Dance)"),
    SCIENCE_MATH_INNOVATION("विज्ञान, गणित एवं नवाचार", "Science, Maths & Innovation (Quiz, Model, Olympiad)"),
    ART_CRAFT("कला एवं क्राफ्ट", "Art & Craft (Drawing, Painting, Rangoli, Clay)"),
    SPORTS_YOGA("खेलकूद एवं योग", "Sports, Yoga & Surya Namaskar"),
    ECO_CLEANLINESS("पर्यावरण, स्वच्छता व जागरूकता", "Eco Club, Swachhta & Awareness Rally");

    val bilingualLabel: String get() = "$hindiLabel / $englishLabel"

    companion object {
        fun safeValueOf(raw: String?): CcleActivityCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LITERARY_CULTURAL
    }
}

/**
 * UMANG (उमंग किशोर स्वास्थ्य एवं जीवन कौशल कार्यक्रम) Official MP Govt School Topics (Classes 9–12).
 */
enum class UmangModuleTopic(
    val hindiLabel: String,
    val englishLabel: String
) {
    GROWING_UP_HEALTH("किशोरावस्था एवं स्वस्थ विकास", "Growing Up Healthy & Adolescence"),
    EMOTIONAL_WELLBEING("भावनात्मक स्वास्थ्य एवं तनाव प्रबंधन", "Emotional Well-being & Stress Management"),
    INTERPERSONAL_SKILLS("अंतरवैयक्तिक संबंध एवं संवाद कौशल", "Interpersonal Relationships & Communication"),
    VALUES_CITIZENSHIP("जीवन मूल्य एवं जिम्मेदार नागरिकता", "Values & Responsible Citizenship"),
    GENDER_EQUALITY("लैंगिक समानता एवं सम्मान", "Gender Equality & Mutual Respect"),
    NUTRITION_HYGIENE("पोषण, स्वास्थ्य एवं स्वच्छता", "Nutrition, Health & Sanitation"),
    SUBSTANCE_PREVENTION("नशा मुक्ति एवं व्यसन रोकथाम", "Prevention of Substance Abuse"),
    DIGITAL_SAFETY("सुरक्षित इंटरनेट एवं साइबर जागरूकता", "Safe Internet & Digital Safety");

    val bilingualLabel: String get() = "$hindiLabel ($englishLabel)"

    companion object {
        fun safeValueOf(raw: String?): UmangModuleTopic =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: GROWING_UP_HEALTH
    }
}

/**
 * Session Register Entry for both CCLE (Saturday/Monthly Balsabha) and UMANG (Weekly/Monthly Adolescent Health).
 * Stored in `/ccle_umang_sessions/{docId}`.
 */
@Keep
@IgnoreExtraProperties
data class CcleUmangSessionRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val programType: String = "CCLE", // CCLE | UMANG | OTHER_ACTIVITY
    val sessionDateIso: String = "",
    val className: String = "",
    val section: String = "ALL",
    val categoryOrTopic: String = "",
    val activityTitle: String = "",
    val houseName: String = "",
    val housePointsAwarded: Int = 0,
    val nodalTeacherName: String = "",
    val nodalTeacherUid: String = "",
    val participatingStudentIds: List<String> = emptyList(),
    val participantCount: Int = 0,
    val remarks: String = "",
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Student-level Co-Scholastic, CCLE, UMANG & MP Govt School Activities Profile.
 * Stored in `/ccle_umang_student_records/{docId}`.
 */
@Keep
@IgnoreExtraProperties
data class StudentCoScholasticRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "",
    val section: String = "A",
    val houseName: String = "",
    val housePoints: Int = 0,
    val ccleGrade: String = "A", // A, B, C, D
    val umangGrade: String = "A", // A, B, C
    val sportsYogaGrade: String = "A", // A, B, C, D
    val disciplineCleanlinessGrade: String = "A", // A, B, C, D
    val careerGuidanceStatus: String = "Participated (पंख पोर्टल)",
    val selfDefenceGirlsStatus: String = "N/A",
    val nccNssScoutClub: String = "None", // NCC | NSS | Scout & Guide | Junior Red Cross | None
    val ecoYouthClubStatus: String = "Active Member",
    val ptmAttendanceCount: Int = 0,
    val ptmRemarks: String = "",
    val activityBadges: List<String> = emptyList(),
    val updatedByUid: String = "",
    val updatedByName: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)
