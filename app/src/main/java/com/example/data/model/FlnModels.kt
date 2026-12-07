package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

val FLN_CLASSES = listOf("1", "2", "3", "4", "5")
val FLN_ORIGINAL_PDF_CLASSES = listOf("1", "2", "3")

enum class FlnSubject(val labelHi: String, val labelEn: String, val codePrefix: String) {
    HINDI("हिंदी", "Hindi", "H"),
    MATH("गणित", "Mathematics", "M");

    companion object {
        fun safeValueOf(raw: String?): FlnSubject =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: HINDI
    }
}

enum class FlnAssessmentPeriod(val labelHi: String, val labelEn: String, val orderIndex: Int) {
    BASELINE("आधार रेखा आकलन (Baseline)", "Baseline Assessment", 0),
    MONTHLY("मासिक आकलन (Monthly)", "Monthly Assessment", 1),
    PERIODIC("आवधिक आकलन (Periodic)", "Periodic Assessment", 2),
    MID_TERM("अर्धवार्षिक आकलन (Mid-term)", "Mid-term Assessment", 3),
    END_TERM("अंतिम / वार्षिक आकलन (End-term)", "End-term Assessment", 4),
    CUSTOM("विशेष / कस्टम आकलन (Custom)", "Custom Assessment", 5);

    companion object {
        fun safeValueOf(raw: String?): FlnAssessmentPeriod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MONTHLY
    }
}

enum class FlnSupportRecordType(val labelHi: String) {
    LEARNING_GROUP("विद्यार्थी समूह"),
    REMEDIAL_PLAN("उपचारात्मक शिक्षण योजना"),
    AI_MATERIAL("AI आकलन सामग्री"),
    REMINDER("FLN रिमाइंडर");

    companion object {
        fun safeValueOf(raw: String?): FlnSupportRecordType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: REMEDIAL_PLAN
    }
}

enum class FlnSupportStatus(val labelHi: String) {
    ACTIVE("सक्रिय"),
    IN_PROGRESS("प्रगति पर"),
    COMPLETED("पूर्ण"),
    DISMISSED("समाप्त / खारिज");

    companion object {
        fun safeValueOf(raw: String?): FlnSupportStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

object FlnDateClock {
    private val istZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    fun todayDdMmYyyy(): String = SimpleDateFormat("dd-MM-yyyy", Locale.US).apply {
        timeZone = istZone
    }.format(Date())

    fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = istZone
    }.format(Date())

    fun currentHindiMonth(): String {
        val monthIdx = SimpleDateFormat("M", Locale.US).apply { timeZone = istZone }.format(Date()).toIntOrNull() ?: 1
        return listOf(
            "जनवरी", "फरवरी", "मार्च", "अप्रैल", "मई", "जून",
            "जुलाई", "अगस्त", "सितम्बर", "अक्टूबर", "नवम्बर", "दिसम्बर"
        ).getOrElse((monthIdx - 1).coerceIn(0, 11)) { "दिसम्बर" }
    }

    fun ddMmYyyyToIso(ddMmYyyy: String): String {
        val parts = ddMmYyyy.trim().split("-", "/")
        return if (parts.size == 3 && parts[2].length == 4) {
            "${parts[2]}-${parts[1].padStart(2, '0')}-${parts[0].padStart(2, '0')}"
        } else {
            todayIso()
        }
    }

    fun isoToDdMmYyyy(iso: String): String {
        val parts = iso.trim().split("-")
        return if (parts.size == 3 && parts[0].length == 4) {
            "${parts[2].padStart(2, '0')}-${parts[1].padStart(2, '0')}-${parts[0]}"
        } else {
            todayDdMmYyyy()
        }
    }
}

/**
 * Single FLN competency column definition.
 * For Classes 1-3 (H1, M1, H2, M2, H3, M3), `titleHi` and `criteriaHi` reproduce
 * the exact original Hindi wording from the uploaded six-page PDF `150 print - tracker.pdf`.
 */
@Keep
@IgnoreExtraProperties
data class FlnCompetencyColumn(
    val level: Int = 0,
    val titleHi: String = "",
    val criteriaHi: String = "",
    val expectedActivityHi: String = "",
    val columnHeaderHi: String = ""
) {
    val displayColumnHeader: String
        get() = columnHeaderHi.ifBlank {
            if (criteriaHi.isBlank()) titleHi else "$titleHi\n$criteriaHi"
        }

    fun toMap(): Map<String, Any> = mapOf(
        "level" to level,
        "titleHi" to titleHi,
        "criteriaHi" to criteriaHi,
        "expectedActivityHi" to expectedActivityHi,
        "columnHeaderHi" to columnHeaderHi
    )

    companion object {
        fun fromMap(map: Map<*, *>): FlnCompetencyColumn = FlnCompetencyColumn(
            level = (map["level"] as? Number)?.toInt() ?: 0,
            titleHi = map["titleHi"]?.toString().orEmpty(),
            criteriaHi = map["criteriaHi"]?.toString().orEmpty(),
            expectedActivityHi = map["expectedActivityHi"]?.toString().orEmpty(),
            columnHeaderHi = map["columnHeaderHi"]?.toString().orEmpty()
        )
    }
}

/**
 * Complete form template descriptor (both the 6 locked original PDF templates H1/M1/H2/M2/H3/M3
 * and the Super Admin-configurable Classes 4-5 templates).
 */
data class FlnFormTemplate(
    val formCode: String,
    val className: String,
    val subject: FlnSubject,
    val exactTopTitleHi: String,
    val exactRightHeadingHi: String,
    val exactRightInstructionHi: String,
    val exactEnrollmentRowPrefixHi: String,
    val officialOriginal: Boolean,
    val disclaimerBannerHi: String = "",
    val columns: List<FlnCompetencyColumn>
) {
    val maxLevel: Int get() = columns.maxOfOrNull { it.level } ?: 0
    fun columnForLevel(level: Int): FlnCompetencyColumn? = columns.firstOrNull { it.level == level }
}

/**
 * MASTER SOURCE-FIDELITY CATALOG FOR ALL SIX ORIGINAL PDF FORMATS (150 print - tracker.pdf)
 * PLUS APPLICATION-CONFIGURED CLASSES 4 & 5 FRAMEWORKS.
 *
 * Every heading, level number, column sequence, and Hindi description for H1, M1, H2, M2, H3, M3
 * matches Pages 1–6 of the uploaded six-page tracker PDF faithfully.
 */
object FlnOriginalFormsCatalog {

    const val EXACT_TICK_INSTRUCTION_HI = "विद्यार्थी की केवल उच्चतम दक्षता पर ही टिक (√) करें"
    const val EXACT_COLUMN_TOTAL_LABEL_HI = "कॉलम वार कुल संख्या ->"
    const val EXACT_FOOTER_TEACHER_SIGN_HI = "एफ.एल.एन शिक्षक हस्ताक्षर"
    const val EXACT_FOOTER_HEAD_NOTE_HI = "संस्था प्रधान टीप :"
    const val EXACT_FOOTER_JANSHIKSHAK_NOTE_HI = "जनशिक्षक टीप :"
    const val EXACT_FOOTER_HEAD_SIGN_HI = "संस्था प्रधान हस्ताक्षर"
    const val EXACT_FOOTER_JANSHIKSHAK_SIGN_HI = "जनशिक्षक हस्ताक्षर"
    const val EXACT_DATE_PROMPT_HI = "दिनांक: 25 या 26 /"
    const val ORIGINAL_ROWS_PER_PAGE = 15

    const val CLASS_4_5_DISCLAIMER_HI =
        "एप्लिकेशन-कॉन्फ़िगर FLN प्रपत्र (कक्षा 4–5 हेतु MP बोर्ड/NCERT अनुरूप सुझाया गया प्रारूप — शासकीय मूल H1–M3 प्रपत्र नहीं)"

    val formH1 = FlnFormTemplate(
        formCode = "H1",
        className = "1",
        subject = FlnSubject.HINDI,
        exactTopTitleHi = "प्रपत्र H1 - कक्षा 1 हिंदी (शिक्षक द्वारा भरने हेतु)",
        exactRightHeadingHi = "सीखने का स्तर – कक्षा 1",
        exactRightInstructionHi = EXACT_TICK_INSTRUCTION_HI,
        exactEnrollmentRowPrefixHi = "कक्षा 1 नामांकन",
        officialOriginal = true,
        columns = listOf(
            FlnCompetencyColumn(0, "प्रारंभिक स्तर", "", "चित्र पहचान व मौखिक बातचीत", "प्रारंभिक\nस्तर"),
            FlnCompetencyColumn(1, "वर्ण स्तर", "(कोई 10 वर्ण बिना कर्म से)", "10 वर्ण बिना क्रम से पढ़वाना", "वर्ण स्तर\n(कोई 10\nवर्ण बिना\nकर्म से)"),
            FlnCompetencyColumn(2, "शब्दांश स्तर", "(कोई 10 शब्दांश)", "10 शब्दांश कार्ड पढ़वाना", "शब्दांश\nस्तर\n(कोई 10\nशब्दांश)"),
            FlnCompetencyColumn(3, "सरल शब्द स्तर", "(कोई 10 बिना मात्रा के शब्द)", "10 बिना मात्रा के सरल शब्द पढ़वाना", "सरल शब्द\nस्तर\n(कोई 10 बिना\nमात्रा के शब्द)"),
            FlnCompetencyColumn(4, "मात्रा शब्द स्तर", "(कोई 10 मात्रा के शब्द)", "10 मात्रा युक्त शब्द पढ़वाना", "मात्रा शब्द\nस्तर\n(कोई 10 मात्रा\nके शब्द)"),
            FlnCompetencyColumn(5, "सरल शब्द वाक्य स्तर", "(कोई 3 वाक्य)", "3 सरल वाक्य पढ़वाना", "सरल शब्द\nवाक्य स्तर\n(कोई 3 वाक्य)"),
            FlnCompetencyColumn(6, "धारा प्रवाह पठन", "(4 से 6 वाक्य एक मिनट में)", "1 मिनट में 4 से 6 वाक्य धारा प्रवाह पठन", "धारा प्रवाह\nपठन\n(4 से 6 वाक्य\nएक मिनट में)"),
            FlnCompetencyColumn(7, "समझ स्तर", "(2 सवाल)", "पढ़े गए पाठ पर आधारित 2 मौखिक सवाल", "समझ\nस्तर\n(2 सवाल)")
        )
    )

    val formM1 = FlnFormTemplate(
        formCode = "M1",
        className = "1",
        subject = FlnSubject.MATH,
        exactTopTitleHi = "प्रपत्र M1 - कक्षा 1 गणित (शिक्षक द्वारा भरने हेतु)",
        exactRightHeadingHi = "सीखने का स्तर – कक्षा 1",
        exactRightInstructionHi = EXACT_TICK_INSTRUCTION_HI,
        exactEnrollmentRowPrefixHi = "कक्षा 1 नामांकन",
        officialOriginal = true,
        columns = listOf(
            FlnCompetencyColumn(0, "प्रारंभिक स्तर", "", "वस्तु गिनती व पूर्व-संख्या अवधारणा", "प्रारंभिक\nस्तर"),
            FlnCompetencyColumn(1, "संख्या पहचान", "(0–9)", "0 से 9 तक अंक कार्ड पहचान", "संख्या पहचान\n(0–9)"),
            FlnCompetencyColumn(2, "संख्या पहचान", "(10–20)", "10 से 20 तक संख्या पहचान", "संख्या पहचान\n(10–20)"),
            FlnCompetencyColumn(3, "एक अंकीय संख्या का जोड़", "", "एक अंकीय जोड़ के सरल सवाल", "एक अंकीय\nसंख्या का जोड़"),
            FlnCompetencyColumn(4, "एक अंकीय संख्या का घटाव", "", "एक अंकीय घटाव के सरल सवाल", "एक अंकीय\nसंख्या का घटाव")
        )
    )

    val formH2 = FlnFormTemplate(
        formCode = "H2",
        className = "2",
        subject = FlnSubject.HINDI,
        exactTopTitleHi = "प्रपत्र H2 - कक्षा 2 हिंदी (शिक्षक द्वारा भरने हेतु)",
        exactRightHeadingHi = "सीखने का स्तर – कक्षा 2",
        exactRightInstructionHi = EXACT_TICK_INSTRUCTION_HI,
        exactEnrollmentRowPrefixHi = "कक्षा 2 नामांकन",
        officialOriginal = true,
        columns = listOf(
            FlnCompetencyColumn(0, "प्रारंभिक स्तर", "", "ध्वनि एवं चित्र पहचान अभ्यास", "प्रारंभिक\nस्तर"),
            FlnCompetencyColumn(1, "वर्ण स्तर", "(कोई 10 वर्ण बिना कर्म से)", "10 वर्ण बिना क्रम से पहचान", "वर्ण स्तर\n(कोई 10 वर्ण\nबिना कर्म से)"),
            FlnCompetencyColumn(2, "सरल शब्द स्तर", "(कोई 10 बिना मात्रा के शब्द)", "10 बिना मात्रा के शब्द पठन", "सरल शब्द स्तर\n(कोई 10 बिना\nमात्रा के शब्द)"),
            FlnCompetencyColumn(3, "मात्रा शब्द स्तर", "(कोई 10 मात्रा के शब्द)", "10 मात्रा वाले शब्द पठन", "मात्रा शब्द स्तर\n(कोई 10 मात्रा के\nशब्द)"),
            FlnCompetencyColumn(4, "वाक्य स्तर", "(कोई 5 वाक्य)", "5 सरल वाक्य पठन", "वाक्य स्तर\n(कोई 5\nवाक्य)"),
            FlnCompetencyColumn(5, "धारा प्रवाह पठन", "(35 शब्द या 6 से 8 वाक्य एक मिनट में)", "1 मिनट में 35 शब्द या 6–8 वाक्य पठन", "धारा प्रवाह पठन\n(35 शब्द या 6 से 8\nवाक्य एक मिनट में)"),
            FlnCompetencyColumn(6, "समझ स्तर", "(2 सवाल)", "पठित अनुच्छेद से 2 समझ आधारित सवाल", "समझ\nस्तर\n(2 सवाल)")
        )
    )

    val formM2 = FlnFormTemplate(
        formCode = "M2",
        className = "2",
        subject = FlnSubject.MATH,
        exactTopTitleHi = "प्रपत्र M2 - कक्षा 2 गणित (शिक्षक द्वारा भरने हेतु)",
        exactRightHeadingHi = "सीखने का स्तर – कक्षा 2",
        exactRightInstructionHi = EXACT_TICK_INSTRUCTION_HI,
        exactEnrollmentRowPrefixHi = "कक्षा 2 नामांकन",
        officialOriginal = true,
        columns = listOf(
            FlnCompetencyColumn(0, "प्रारंभिक स्तर", "", "मूर्त वस्तुओं से गिनती अभ्यास", "प्रारंभिक\nस्तर"),
            FlnCompetencyColumn(1, "संख्या पहचान", "(0–20)", "0 से 20 संख्या पहचान", "संख्या\nपहचान\n(0–20)"),
            FlnCompetencyColumn(2, "एक अंकीय संख्या का जोड़", "", "एक अंकीय जोड़ सवाल", "एक अंकीय\nसंख्या का जोड़"),
            FlnCompetencyColumn(3, "एक अंकीय संख्या का घटाव", "", "एक अंकीय घटाव सवाल", "एक अंकीय\nसंख्या का घटाव"),
            FlnCompetencyColumn(4, "संख्या पहचान", "(21-99)", "21 से 99 संख्या पहचान", "संख्या पहचान\n(21-99)"),
            FlnCompetencyColumn(5, "दो अंकीय संख्या का हासिल सहित जोड़", "", "दो अंकीय हासिल सहित जोड़", "दो अंकीय संख्या\nका हासिल\nसहित जोड़"),
            FlnCompetencyColumn(6, "दो अंकीय संख्या का हासिल सहित घटाव", "", "दो अंकीय हासिल सहित घटाव", "दो अंकीय संख्या\nका हासिल सहित\nघटाव")
        )
    )

    val formH3 = FlnFormTemplate(
        formCode = "H3",
        className = "3",
        subject = FlnSubject.HINDI,
        exactTopTitleHi = "प्रपत्र H3 - कक्षा 3 हिंदी (शिक्षक द्वारा भरने हेतु)",
        exactRightHeadingHi = "सीखने का स्तर – कक्षा 3",
        exactRightInstructionHi = EXACT_TICK_INSTRUCTION_HI,
        exactEnrollmentRowPrefixHi = "कक्षा 3 नामांकन",
        officialOriginal = true,
        columns = listOf(
            FlnCompetencyColumn(0, "प्रारंभिक स्तर", "", "मूल ध्वनि व अक्षर परिचय", "प्रारंभिक\nस्तर"),
            FlnCompetencyColumn(1, "वर्ण स्तर", "(कोई 10 वर्ण बिना कर्म से)", "10 वर्ण बिना क्रम से पहचान", "वर्ण स्तर\n(कोई 10 वर्ण\nबिना कर्म से)"),
            FlnCompetencyColumn(2, "सरल शब्द स्तर", "(कोई 10 बिना मात्रा के शब्द)", "10 बिना मात्रा के शब्द पठन", "सरल शब्द स्तर\n(कोई 10 बिना\nमात्रा के शब्द)"),
            FlnCompetencyColumn(3, "मात्रा शब्द स्तर", "(कोई 10 मात्रा के शब्द)", "10 मात्रा के शब्द पठन", "मात्रा शब्द स्तर\n(कोई 10 मात्रा के\nशब्द)"),
            FlnCompetencyColumn(4, "वाक्य स्तर", "(कोई 5 वाक्य)", "5 वाक्य स्पष्ट पठन", "वाक्य स्तर\n(कोई 5\nवाक्य)"),
            FlnCompetencyColumn(5, "धारा प्रवाह पठन", "(45 शब्द या 8 से 10 वाक्य एक मिनट में)", "1 मिनट में 45 शब्द या 8–10 वाक्य पठन", "धारा प्रवाह पठन\n(45 शब्द या 8 से 10\nवाक्य एक मिनट में)"),
            FlnCompetencyColumn(6, "समझ स्तर", "(2 सवाल)", "पठित गद्यांश से 2 समझ आधारित सवाल", "समझ\nस्तर\n(2 सवाल)")
        )
    )

    val formM3 = FlnFormTemplate(
        formCode = "M3",
        className = "3",
        subject = FlnSubject.MATH,
        exactTopTitleHi = "प्रपत्र M3 - कक्षा 3 गणित (शिक्षक द्वारा भरने हेतु)",
        exactRightHeadingHi = "सीखने का स्तर – कक्षा 3",
        exactRightInstructionHi = EXACT_TICK_INSTRUCTION_HI,
        exactEnrollmentRowPrefixHi = "कक्षा 3 नामांकन",
        officialOriginal = true,
        columns = listOf(
            FlnCompetencyColumn(0, "प्रारंभिक स्तर", "", "संख्या पूर्व व 1-अंकीय अभ्यास", "प्रारंभिक\nस्तर"),
            FlnCompetencyColumn(1, "संख्या पहचान", "(10-99)", "10 से 99 संख्या पहचान", "संख्या\nपहचान\n(10-99)"),
            FlnCompetencyColumn(2, "दो अंकीय संख्या का हासिल सहित जोड़", "", "दो अंकीय हासिल जोड़", "दो अंकीय संख्या\nका हासिल\nसहित जोड़"),
            FlnCompetencyColumn(3, "दो अंकीय संख्या का हासिल सहित घटाव", "", "दो अंकीय हासिल घटाव", "दो अंकीय संख्या\nका हासिल\nसहित घटाव"),
            FlnCompetencyColumn(4, "संख्या पहचान", "(100-999)", "100 से 999 संख्या पहचान", "संख्या\nपहचान\n(100-999)"),
            FlnCompetencyColumn(5, "तीन अंकीय संख्या का हासिल सहित जोड़", "", "तीन अंकीय हासिल जोड़", "तीन अंकीय\nसंख्या का हासिल\nसहित जोड़"),
            FlnCompetencyColumn(6, "तीन अंकीय संख्या का हासिल सहित घटाव", "", "तीन अंकीय हासिल घटाव", "तीन अंकीय\nसंख्या का हासिल\nसहित घटाव")
        )
    )

    val allSixOriginalTemplates: List<FlnFormTemplate> = listOf(formH1, formM1, formH2, formM2, formH3, formM3)

    private fun defaultClass45HindiColumns(): List<FlnCompetencyColumn> = listOf(
        FlnCompetencyColumn(0, "प्रारंभिक स्तर", "(पठन प्रारंभ सहायता)", "बुनियादी ध्वनि व अक्षर सहायता"),
        FlnCompetencyColumn(1, "वर्ण एवं शब्द शुद्धता", "(अक्षर व वर्तनी शुद्धता)", "शुद्ध उच्चारण एवं वर्तनी पहचान"),
        FlnCompetencyColumn(2, "सरल एवं संयुक्त शब्द पठन", "(संयुक्त व्यंजन शब्द)", "संयुक्त व मात्रा शब्द पठन"),
        FlnCompetencyColumn(3, "धारा प्रवाह पठन", "(उचित विराम व गति)", "1 मिनट में स्पष्ट अनुच्छेद पठन"),
        FlnCompetencyColumn(4, "अपठित गद्यांश की समझ", "(2–3 बोध प्रश्न)", "अपठित अनुच्छेद से उत्तर खोज"),
        FlnCompetencyColumn(5, "शब्द भंडार", "(पर्यायवाची/विलोम/अर्थ)", "नए शब्दों का अर्थ व प्रयोग"),
        FlnCompetencyColumn(6, "वाक्य निर्माण", "(सार्थक वाक्य लेखन)", "दिए गए शब्दों से वाक्य निर्माण"),
        FlnCompetencyColumn(7, "अनुच्छेद लेखन", "(5–6 वाक्य स्वतंत्र लेखन)", "परिचित विषय पर अनुच्छेद लेखन"),
        FlnCompetencyColumn(8, "श्रुतलेख", "(शुद्ध श्रुतलेखन)", "शिक्षक द्वारा बोले गए वाक्यों का लेखन"),
        FlnCompetencyColumn(9, "व्याकरण का व्यावहारिक प्रयोग", "(संज्ञा, क्रिया, वचन, लिंग)", "दैनिक भाषा में व्याकरण प्रयोग"),
        FlnCompetencyColumn(10, "मौखिक अभिव्यक्ति", "(स्पष्ट संवाद एवं कहानी)", "चित्र या घटना पर आत्मविश्वास से बोलना")
    )

    private fun defaultClass45MathColumns(): List<FlnCompetencyColumn> = listOf(
        FlnCompetencyColumn(0, "प्रारंभिक स्तर", "(आधारभूत संख्या अभ्यास)", "बुनियादी गिनती व अंक अभ्यास"),
        FlnCompetencyColumn(1, "बड़ी संख्याओं की पहचान", "(4–5 अंकीय संख्याएँ)", "1,000 से 99,999 तक संख्या पढ़ना-लिखना"),
        FlnCompetencyColumn(2, "स्थानीय मान", "(इकाई से दस हजार तक)", "विस्तारित रूप व स्थानीय मान"),
        FlnCompetencyColumn(3, "जोड़", "(बहु-अंकीय हासिल जोड़)", "4–5 अंकीय संख्याओं का जोड़"),
        FlnCompetencyColumn(4, "घटाव", "(बहु-अंकीय हासिल घटाव)", "4–5 अंकीय संख्याओं का घटाव"),
        FlnCompetencyColumn(5, "गुणा", "(2–3 अंकीय गुणा)", "पहाड़े एवं गुणा संक्रिया"),
        FlnCompetencyColumn(6, "भाग", "(भाजक-भागफल-शेषफल)", "समान वितरण व भाग के सवाल"),
        FlnCompetencyColumn(7, "भिन्न", "(आधा, चौथाई, समतुल्य)", "चित्र एवं संख्या रूप में भिन्न समझ"),
        FlnCompetencyColumn(8, "मापन", "(लंबाई, भार, धारिता)", "मीटर-सेमी, किग्रा-ग्राम, लीटर-मिली"),
        FlnCompetencyColumn(9, "समय एवं धन", "(घड़ी, कैलेंडर, रुपये-पैसे)", "दैनिक लेन-देन व समय गणना"),
        FlnCompetencyColumn(10, "ज्यामितीय आकृतियाँ", "(कोण, परिमाप, 2D/3D)", "आकृतियों के गुण एवं परिमाप"),
        FlnCompetencyColumn(11, "संख्या पैटर्न", "(क्रम व नियम पहचान)", "संख्या और आकृति पैटर्न पूरा करना"),
        FlnCompetencyColumn(12, "गणितीय तर्कशक्ति", "(अनुमान व तर्क)", "बहु-चरणीय पहेली व तुलनात्मक तर्क"),
        FlnCompetencyColumn(13, "दैनिक जीवन की गणितीय समस्याएँ", "(इबारती प्रश्न)", "बाज़ार, दूरी व समय के व्यावहारिक प्रश्न")
    )

    fun defaultConfigurableTemplate(className: String, subject: FlnSubject): FlnFormTemplate {
        val cleanClass = className.filter { it.isDigit() }.ifBlank { "4" }
        val code = "${subject.codePrefix}${cleanClass}_CONFIG"
        val cols = if (subject == FlnSubject.HINDI) defaultClass45HindiColumns() else defaultClass45MathColumns()
        return FlnFormTemplate(
            formCode = code,
            className = cleanClass,
            subject = subject,
            exactTopTitleHi = "प्रपत्र ${subject.codePrefix}$cleanClass (कॉन्फ़िगर) - कक्षा $cleanClass ${subject.labelHi} (एप्लिकेशन-कॉन्फ़िगर प्रपत्र)",
            exactRightHeadingHi = "सीखने का स्तर – कक्षा $cleanClass",
            exactRightInstructionHi = EXACT_TICK_INSTRUCTION_HI,
            exactEnrollmentRowPrefixHi = "कक्षा $cleanClass नामांकन",
            officialOriginal = false,
            disclaimerBannerHi = CLASS_4_5_DISCLAIMER_HI,
            columns = cols
        )
    }

    /**
     * Resolves the authoritative template for any Class 1..5 and Hindi/Math.
     * Classes 1–3 ALWAYS return the exact original PDF templates (H1..M3) faithfully.
     * Classes 4–5 overlay any Super Admin-saved `FlnFrameworkConfig` competencies cleanly.
     */
    fun resolveTemplate(
        className: String,
        subject: FlnSubject,
        savedFrameworks: List<FlnFrameworkConfig> = emptyList()
    ): FlnFormTemplate {
        val cleanClass = className.filter { it.isDigit() }
        return when (cleanClass to subject) {
            "1" to FlnSubject.HINDI -> formH1
            "1" to FlnSubject.MATH -> formM1
            "2" to FlnSubject.HINDI -> formH2
            "2" to FlnSubject.MATH -> formM2
            "3" to FlnSubject.HINDI -> formH3
            "3" to FlnSubject.MATH -> formM3
            else -> {
                val base = defaultConfigurableTemplate(cleanClass.ifBlank { "4" }, subject)
                val custom = savedFrameworks.firstOrNull {
                    it.className == cleanClass && it.subject.equals(subject.name, ignoreCase = true)
                }
                if (custom != null && custom.competencies.isNotEmpty()) {
                    val parsed = custom.competencies.map { FlnCompetencyColumn.fromMap(it) }
                        .sortedBy { it.level }
                    base.copy(
                        exactTopTitleHi = custom.titleHi.ifBlank { base.exactTopTitleHi },
                        columns = parsed
                    )
                } else {
                    base
                }
            }
        }
    }
}

/**
 * Firestore document: `fln_frameworks/{frameworkId}`
 * Stores both School FLN administrative metadata (className = "SCHOOL_META")
 * and Super Admin-configured Class 4 / Class 5 competency frameworks.
 */
@Keep
@IgnoreExtraProperties
data class FlnFrameworkConfig(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val className: String = "SCHOOL_META",
    val subject: String = "ALL",
    val formCode: String = "SCHOOL_META",
    val titleHi: String = "",
    val officialOriginal: Boolean = false,
    val janShikshaKendra: String = "",
    val janShikshakName: String = "",
    val defaultWeek: String = "",
    val defaultDay: String = "",
    val competencies: List<Map<String, Any>> = emptyList(),
    val assessmentPeriods: List<String> = FlnAssessmentPeriod.entries.map { it.name },
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(
        ownerId: String,
        actorUid: String,
        existingCreatedAt: Timestamp? = null,
        existingCreatedByUid: String? = null
    ): Map<String, Any> = mapOf(
        "ownerId" to ownerId,
        "academicSession" to academicSession.ifBlank { "2026-27" },
        "className" to className,
        "subject" to subject,
        "formCode" to formCode,
        "titleHi" to titleHi,
        "officialOriginal" to officialOriginal,
        "janShikshaKendra" to janShikshaKendra,
        "janShikshakName" to janShikshakName,
        "defaultWeek" to defaultWeek,
        "defaultDay" to defaultDay,
        "competencies" to competencies,
        "assessmentPeriods" to assessmentPeriods.ifEmpty { FlnAssessmentPeriod.entries.map { it.name } },
        "createdByUid" to (existingCreatedByUid?.takeIf { it.isNotBlank() } ?: actorUid),
        "updatedByUid" to actorUid,
        "createdAt" to (existingCreatedAt ?: FieldValue.serverTimestamp()),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

/**
 * Firestore document: `fln_assessments/{assessmentId}`
 * Strictly separates Not Assessed (`assessed = false, highestLevel = -1`) from
 * Assessed at Level 0 (`assessed = true, highestLevel = 0`).
 * One deterministic document per `(ownerId, session, period, class, section, subject, studentId)`
 * preserves historical periods forever while appending audit history on any edit.
 */
@Keep
@IgnoreExtraProperties
data class FlnAssessmentRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val assessmentPeriod: String = FlnAssessmentPeriod.BASELINE.name,
    val assessmentDateDdMmYyyy: String = FlnDateClock.todayDdMmYyyy(),
    val assessmentDateIso: String = FlnDateClock.todayIso(),
    val weekLabel: String = "",
    val dayLabel: String = "",
    val monthLabel: String = FlnDateClock.currentHindiMonth(),
    val className: String = "1",
    val section: String = "A",
    val subject: String = FlnSubject.HINDI.name,
    val formCode: String = "H1",
    val studentId: String = "",
    val studentName: String = "",
    val scholarNo: String = "",
    val rollNo: String = "",
    val assessed: Boolean = false,
    val highestLevel: Int = -1,
    val evidenceNote: String = "",
    val teacherRemarks: String = "",
    val parentGuidance: String = "",
    val nextAssessmentDate: String = "",
    val teacherUid: String = "",
    val teacherName: String = "",
    val auditLogs: List<Map<String, Any>> = emptyList(),
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val subjectEnum: FlnSubject get() = FlnSubject.safeValueOf(subject)
    val periodEnum: FlnAssessmentPeriod get() = FlnAssessmentPeriod.safeValueOf(assessmentPeriod)
    val isNotAssessed: Boolean get() = !assessed || highestLevel < 0

    fun toFirestoreMap(
        ownerId: String,
        actorUid: String,
        existingCreatedAt: Timestamp? = null,
        existingCreatedByUid: String? = null
    ): Map<String, Any> {
        val cleanAssessed = assessed && highestLevel >= 0
        val cleanLevel = if (cleanAssessed) highestLevel.coerceIn(0, 20) else -1
        return mapOf(
            "ownerId" to ownerId,
            "academicSession" to academicSession.ifBlank { "2026-27" },
            "assessmentPeriod" to assessmentPeriod.ifBlank { FlnAssessmentPeriod.BASELINE.name },
            "assessmentDateDdMmYyyy" to assessmentDateDdMmYyyy.ifBlank { FlnDateClock.todayDdMmYyyy() },
            "assessmentDateIso" to assessmentDateIso.ifBlank { FlnDateClock.ddMmYyyyToIso(assessmentDateDdMmYyyy) },
            "weekLabel" to weekLabel,
            "dayLabel" to dayLabel,
            "monthLabel" to monthLabel.ifBlank { FlnDateClock.currentHindiMonth() },
            "className" to className.filter { it.isDigit() }.ifBlank { "1" },
            "section" to section.ifBlank { "A" },
            "subject" to subjectEnum.name,
            "formCode" to formCode.ifBlank { "${subjectEnum.codePrefix}${className.filter { it.isDigit() }}" },
            "studentId" to studentId,
            "studentName" to studentName,
            "scholarNo" to scholarNo,
            "rollNo" to rollNo,
            "assessed" to cleanAssessed,
            "highestLevel" to cleanLevel,
            "evidenceNote" to evidenceNote,
            "teacherRemarks" to teacherRemarks,
            "parentGuidance" to parentGuidance,
            "nextAssessmentDate" to nextAssessmentDate,
            "teacherUid" to teacherUid.ifBlank { actorUid },
            "teacherName" to teacherName,
            "auditLogs" to auditLogs.takeLast(100),
            "createdByUid" to (existingCreatedByUid?.takeIf { it.isNotBlank() } ?: actorUid),
            "updatedByUid" to actorUid,
            "createdAt" to (existingCreatedAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    companion object {
        fun deterministicDocId(
            ownerId: String,
            session: String,
            period: String,
            className: String,
            section: String,
            subject: FlnSubject,
            studentId: String
        ): String {
            val cleanSess = session.replace(Regex("[^a-zA-Z0-9]"), "")
            val cleanStu = studentId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(40)
            return "fln_${ownerId.take(12)}_${cleanSess}_${period}_c${className}_${section}_${subject.name}_$cleanStu"
        }
    }
}

/**
 * Firestore document: `fln_support_records/{recordId}`
 * Stores FLN Learning Group manual overrides, AI Remedial Teaching Plans,
 * Reusable AI Assessment Materials, and FLN Reminders.
 */
@Keep
@IgnoreExtraProperties
data class FlnSupportRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val academicSession: String = "2026-27",
    val recordType: String = FlnSupportRecordType.REMEDIAL_PLAN.name,
    val className: String = "1",
    val section: String = "A",
    val subject: String = FlnSubject.HINDI.name,
    val studentId: String = "",
    val studentName: String = "",
    val title: String = "",
    val groupOrLevelTag: String = "",
    val status: String = FlnSupportStatus.ACTIVE.name,
    val dueDateDdMmYyyy: String = "",
    val targetLevel: Int = 0,
    val payloadJson: String = "{}",
    val teacherUid: String = "",
    val teacherName: String = "",
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val recordTypeEnum: FlnSupportRecordType get() = FlnSupportRecordType.safeValueOf(recordType)
    val statusEnum: FlnSupportStatus get() = FlnSupportStatus.safeValueOf(status)

    fun toFirestoreMap(
        ownerId: String,
        actorUid: String,
        existingCreatedAt: Timestamp? = null,
        existingCreatedByUid: String? = null
    ): Map<String, Any> = mapOf(
        "ownerId" to ownerId,
        "academicSession" to academicSession.ifBlank { "2026-27" },
        "recordType" to recordTypeEnum.name,
        "className" to if (className == "ALL") "ALL" else className.filter { it.isDigit() }.ifBlank { "1" },
        "section" to section.ifBlank { "A" },
        "subject" to if (subject == "ALL") "ALL" else FlnSubject.safeValueOf(subject).name,
        "studentId" to studentId,
        "studentName" to studentName,
        "title" to title,
        "groupOrLevelTag" to groupOrLevelTag,
        "status" to statusEnum.name,
        "dueDateDdMmYyyy" to dueDateDdMmYyyy,
        "targetLevel" to targetLevel.coerceIn(-1, 20),
        "payloadJson" to payloadJson,
        "teacherUid" to teacherUid.ifBlank { actorUid },
        "teacherName" to teacherName,
        "createdByUid" to (existingCreatedByUid?.takeIf { it.isNotBlank() } ?: actorUid),
        "updatedByUid" to actorUid,
        "createdAt" to (existingCreatedAt ?: FieldValue.serverTimestamp()),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

/**
 * Structured Hindi AI Remedial Teaching Plan (Module 10 — all 12 mandatory fields).
 */
data class FlnRemedialPlanDetail(
    val planScope: String = "INDIVIDUAL", // INDIVIDUAL, GROUP, WEEKLY, MONTHLY
    val studentName: String = "",
    val classAndSection: String = "",
    val subjectLabelHi: String = "",
    val currentLevelLabel: String = "",
    val targetLevelLabel: String = "",
    val learningDifficultyHi: String = "",
    val dailyTeachingActivityHi: String = "",
    val tlmMaterialsHi: String = "",
    val practiceQuestionsHi: List<String> = emptyList(),
    val suggestedDurationHi: String = "",
    val reassessmentDateDdMmYyyy: String = "",
    val teacherRemarkHi: String = "",
    val weeklyScheduleHi: List<String> = emptyList(),
    val aiModelUsed: String = ""
)

/**
 * Structured AI FLN Assessment Material / Worksheet (Module 7).
 */
data class FlnAiAssessmentMaterial(
    val titleHi: String = "",
    val className: String = "1",
    val subject: FlnSubject = FlnSubject.HINDI,
    val level: Int = 1,
    val competencyTitleHi: String = "",
    val materialCategoryHi: String = "",
    val teacherInstructionsHi: String = "",
    val scoringCriteriaHi: String = "",
    val items: List<String> = emptyList(),
    val readingPassageHi: String = "",
    val comprehensionQuestionsHi: List<String> = emptyList(),
    val aiModelUsed: String = ""
)
