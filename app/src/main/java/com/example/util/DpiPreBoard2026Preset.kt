package com.example.util

import com.example.data.model.ExamShift
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.MpbseSubjectCatalog
import com.example.data.model.SchoolWing
import com.example.data.model.TermExamSchedule

/**
 * Official DPI Madhya Pradesh Pre-Board Examination Time Table Preset 2026–27
 * (हाईस्कूल एवं हायर सेकेण्डरी प्रीबोर्ड परीक्षा समय सारणी 2026–27 — कक्षा 10वीं व कक्षा 12वीं परिशिष्ट-2)
 * Circular Ref: क्र./असे.सेल/प्रीबोर्ड/2026-27/ | I/1482463/2026
 */
object DpiPreBoard2026Preset {

    const val PRESET_NAME_HI = "प्रीबोर्ड परीक्षा 2026–27"
    const val PRESET_NAME_EN = "Pre-Board Examination 2026–27"
    const val CIRCULAR_REF_NO = "क्र./असे.सेल/प्रीबोर्ड/2026-27/"
    const val FILE_REF_NO = "I/1482463/2026"
    const val ISSUING_AUTHORITY_HI = "लोक शिक्षण संचालनालय, मध्यप्रदेश"
    const val ISSUING_ADDRESS_HI = "गौतम नगर, भोपाल–462023"
    const val ISSUING_CONTACT_HI = "दूरभाष:- 0755–2583650  ईमेल– mpsacteam@gmail.com"
    const val SIGNATORY_NAME_HI = "(रवीन्द्र कुमार सिंह)"
    const val SIGNATORY_TITLE_HI = "अपर संचालक, लोक शिक्षण म.प्र."

    const val EXAM_TIME_HI = "प्रातः 11:00 से 2:00 तक"
    const val EXAM_START_TIME = "11:00 AM"
    const val EXAM_END_TIME = "02:00 PM"
    const val REPORTING_TIME = "10:30 AM"

    const val CLASS_10_WINDOW_START_ISO = "2027-01-11"
    const val CLASS_10_WINDOW_END_ISO = "2027-01-21"
    const val CLASS_12_WINDOW_START_ISO = "2027-01-09"
    const val CLASS_12_WINDOW_END_ISO = "2027-01-23"

    data class OfficialCircularRow(
        val serialNo: Int,
        val dateIso: String,
        val dateDisplayDots: String,
        val dayHindi: String,
        val timeHindi: String,
        val subjectHindi: String,
        val subjectEnglish: String,
        val subjectCodes: List<String>
    )

    /**
     * Exact 6 Official DPI Madhya Pradesh Pre-Board Instructions in crisp Hindi Unicode
     * (auto-included on both Printable Exam Time Table and Student Admit Cards).
     */
    val OFFICIAL_DPI_INSTRUCTIONS_HI: List<String> = listOf(
        "शेष विषयों की परीक्षा निर्धारित तिथियों के मध्य प्राचार्य विषय शिक्षक से प्रश्नपत्र निर्माण कराकर एवं अपने स्तर पर समय सारणी निर्धारित कर आयोजित करें।",
        "परीक्षा कार्यक्रम के दौरान यदि किसी जिले में स्थानीय अवकाश घोषित किया जाता है तो ऐसे विषय की परीक्षा निर्देश क्र. 1 अनुसार आयोजित की जाए।",
        "विद्यालय में परीक्षार्थियों को परीक्षा कक्ष में परीक्षा प्रारंभ होने के 30 मिनिट के पूर्व (प्रातः 10:30 बजे तक) उपस्थित होना अनिवार्य होगा।",
        "परीक्षा प्रारंभ होने के 10 मिनिट के पूर्व (10:50 बजे) विद्यार्थियों को उत्तरपुस्तिका एवं 5 मिनिट पूर्व (10:55 बजे) प्रश्नपत्र वितरित किए जाएँ।",
        "परीक्षा के दौरान प्रतिदिन परीक्षा उपरांत अगले प्रश्नपत्र की तैयारी हेतु कक्षा संचालन अनिवार्य रूप से किया जाए।",
        "विषयमान अनुसार विद्यार्थियों की परीक्षाएं जैसे-जैसे समाप्त होती जाएं, विद्यार्थियों की अगले कार्य दिवस से नियमित कक्षाएं अनिवार्य रूप से प्रारंभ की जाएं।"
    )

    val OFFICIAL_DPI_INSTRUCTIONS_EN: List<String> = listOf(
        "For remaining subjects, the Principal shall arrange question papers through subject teachers and conduct exams within the official schedule window.",
        "If a District Local Holiday is declared during the exam schedule, that paper shall be rescheduled per Instruction #1.",
        "Candidates must report to the examination hall 30 minutes before start time (by 10:30 AM).",
        "Answer sheets will be distributed 10 minutes prior (10:50 AM) and question papers 5 minutes prior (10:55 AM).",
        "Preparation classes for the next paper must be conducted daily after each exam.",
        "As each student's subject exams finish, regular classes shall mandatorily resume from the next working day."
    )

    /**
     * Class 10th Official DPI MP Pre-Board Schedule — Exact 7 Rows (11.01.2027 – 21.01.2027)
     */
    val CLASS_10_OFFICIAL_ROWS: List<OfficialCircularRow> = listOf(
        OfficialCircularRow(
            serialNo = 1,
            dateIso = "2027-01-11",
            dateDisplayDots = "11.01.2027",
            dayHindi = "सोमवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "अंग्रेजी",
            subjectEnglish = "English",
            subjectCodes = listOf("411")
        ),
        OfficialCircularRow(
            serialNo = 2,
            dateIso = "2027-01-13",
            dateDisplayDots = "13.01.2027",
            dayHindi = "बुधवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "सामाजिक विज्ञान",
            subjectEnglish = "Social Science",
            subjectCodes = listOf("300")
        ),
        OfficialCircularRow(
            serialNo = 3,
            dateIso = "2027-01-16",
            dateDisplayDots = "16.01.2027",
            dayHindi = "शनिवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "गणित (Basic / Standard)",
            subjectEnglish = "Mathematics (Basic / Standard)",
            subjectCodes = listOf("100")
        ),
        OfficialCircularRow(
            serialNo = 4,
            dateIso = "2027-01-18",
            dateDisplayDots = "18.01.2027",
            dayHindi = "सोमवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "विज्ञान",
            subjectEnglish = "Science",
            subjectCodes = listOf("200")
        ),
        OfficialCircularRow(
            serialNo = 5,
            dateIso = "2027-01-19",
            dateDisplayDots = "19.01.2027",
            dayHindi = "मंगलवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "संस्कृत / उर्दू",
            subjectEnglish = "Sanskrit / Urdu",
            subjectCodes = listOf("512", "513")
        ),
        OfficialCircularRow(
            serialNo = 6,
            dateIso = "2027-01-20",
            dateDisplayDots = "20.01.2027",
            dayHindi = "बुधवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "एन.एस.क्यू.एफ. के समस्त विषय / ए.आई.",
            subjectEnglish = "All NSQF Subjects / AI",
            subjectCodes = listOf("801", "802", "803", "804", "805", "806", "807", "808", "809", "810")
        ),
        OfficialCircularRow(
            serialNo = 7,
            dateIso = "2027-01-21",
            dateDisplayDots = "21.01.2027",
            dayHindi = "गुरुवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "हिन्दी",
            subjectEnglish = "Hindi",
            subjectCodes = listOf("401")
        )
    )

    /**
     * Class 12th Official DPI MP Pre-Board Schedule (परिशिष्ट-2) — Exact 10 Rows (09.01.2027 – 23.01.2027)
     */
    val CLASS_12_OFFICIAL_ROWS: List<OfficialCircularRow> = listOf(
        OfficialCircularRow(
            serialNo = 1,
            dateIso = "2027-01-09",
            dateDisplayDots = "09.01.2027",
            dayHindi = "शनिवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "अंग्रेजी",
            subjectEnglish = "English",
            subjectCodes = listOf("052")
        ),
        OfficialCircularRow(
            serialNo = 2,
            dateIso = "2027-01-11",
            dateDisplayDots = "11.01.2027",
            dayHindi = "सोमवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "भौतिक शास्त्र / अर्थशास्त्र / एनीमल हसबैण्डरी, मिल्क ट्रेड पॉल्ट्री फार्मिंग एण्ड फिशरीज / विज्ञान के तत्व",
            subjectEnglish = "Physics / Economics / Animal Husbandry, Milk Trade, Poultry Farming & Fisheries / Elements of Science",
            subjectCodes = listOf("210", "140", "420", "530")
        ),
        OfficialCircularRow(
            serialNo = 3,
            dateIso = "2027-01-13",
            dateDisplayDots = "13.01.2027",
            dayHindi = "बुधवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "व्यवसाय अध्ययन / राजनीति शास्त्र / जीव विज्ञान / शरीर रचना क्रिया विज्ञान एवं स्वास्थ्य",
            subjectEnglish = "Business Studies / Political Science / Biology / Anatomy, Physiology & Health",
            subjectCodes = listOf("310", "130", "231", "520")
        ),
        OfficialCircularRow(
            serialNo = 4,
            dateIso = "2027-01-16",
            dateDisplayDots = "16.01.2027",
            dayHindi = "शनिवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "रसायन शास्त्र / इतिहास / लेखाशास्त्र / एलीमेन्ट ऑफ साइन्स एण्ड मैथेमेटिक्स यूजफुल फॉर एग्रीकल्चर / गृह प्रबन्ध पोषण एवं वस्त्र विज्ञान",
            subjectEnglish = "Chemistry / History / Accountancy / Elements of Science & Maths Useful for Agriculture / Home Management, Nutrition & Textiles",
            subjectCodes = listOf("220", "110", "320", "430", "510")
        ),
        OfficialCircularRow(
            serialNo = 5,
            dateIso = "2027-01-18",
            dateDisplayDots = "18.01.2027",
            dayHindi = "सोमवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "भूगोल / इन्फॉरमेटिक प्रेक्टिसेस / क्रॉप प्रोडक्शन एण्ड हर्टिकल्चर",
            subjectEnglish = "Geography / Informatics Practices / Crop Production & Horticulture",
            subjectCodes = listOf("120", "351", "410")
        ),
        OfficialCircularRow(
            serialNo = 6,
            dateIso = "2027-01-19",
            dateDisplayDots = "19.01.2027",
            dayHindi = "मंगलवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "गणित",
            subjectEnglish = "Mathematics",
            subjectCodes = listOf("150")
        ),
        OfficialCircularRow(
            serialNo = 7,
            dateIso = "2027-01-20",
            dateDisplayDots = "20.01.2027",
            dayHindi = "बुधवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "हिन्दी",
            subjectEnglish = "Hindi",
            subjectCodes = listOf("051")
        ),
        OfficialCircularRow(
            serialNo = 8,
            dateIso = "2027-01-21",
            dateDisplayDots = "21.01.2027",
            dayHindi = "गुरुवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "संस्कृत / उर्दू",
            subjectEnglish = "Sanskrit / Urdu",
            subjectCodes = listOf("053", "054")
        ),
        OfficialCircularRow(
            serialNo = 9,
            dateIso = "2027-01-22",
            dateDisplayDots = "22.01.2027",
            dayHindi = "शुक्रवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "एन.एस.क्यू.एफ. के समस्त विषय / ए.आई.",
            subjectEnglish = "All NSQF Subjects / AI",
            subjectCodes = listOf("801", "802", "803", "804", "805", "806", "807", "808", "809", "810")
        ),
        OfficialCircularRow(
            serialNo = 10,
            dateIso = "2027-01-23",
            dateDisplayDots = "23.01.2027",
            dayHindi = "शनिवार",
            timeHindi = EXAM_TIME_HI,
            subjectHindi = "समाजशास्त्र",
            subjectEnglish = "Sociology",
            subjectCodes = listOf("166")
        )
    )

    private data class GranularSubjectSlot(
        val dateIso: String,
        val subjectCode: String,
        val subjectName: String,
        val streamCode: String,
        val isNsqfOrAi: Boolean = false,
        val isAdditional: Boolean = false
    )

    private val CLASS_10_GRANULAR_SLOTS: List<GranularSubjectSlot> = listOf(
        GranularSubjectSlot("2027-01-11", "411", "अंग्रेजी (English)", MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code),
        GranularSubjectSlot("2027-01-13", "300", "सामाजिक विज्ञान (Social Science)", MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code),
        GranularSubjectSlot("2027-01-16", "100", "गणित (Basic / Standard) (Mathematics)", MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code),
        GranularSubjectSlot("2027-01-18", "200", "विज्ञान (Science)", MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code),
        GranularSubjectSlot("2027-01-19", "512", "संस्कृत (Sanskrit)", MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code),
        GranularSubjectSlot("2027-01-19", "513", "उर्दू (Urdu)", MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code, isAdditional = true),
        GranularSubjectSlot("2027-01-20", "801", "एन.एस.क्यू.एफ. के समस्त विषय / ए.आई. (All NSQF / AI)", MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code, isNsqfOrAi = true, isAdditional = true),
        GranularSubjectSlot("2027-01-21", "401", "हिन्दी (Hindi)", MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code)
    )

    private val CLASS_12_GRANULAR_SLOTS: List<GranularSubjectSlot> = listOf(
        // 09.01.2027
        GranularSubjectSlot("2027-01-09", "052", "अंग्रेजी (English)", ""),
        // 11.01.2027
        GranularSubjectSlot("2027-01-11", "210", "भौतिक शास्त्र (Physics)", MpbseStreamGroup.SCIENCE_PCM.code),
        GranularSubjectSlot("2027-01-11", "140", "अर्थशास्त्र (Economics)", MpbseStreamGroup.COMMERCE.code),
        GranularSubjectSlot("2027-01-11", "420", "एनीमल हसबैण्डरी, मिल्क ट्रेड पॉल्ट्री फार्मिंग एण्ड फिशरीज (Animal Husbandry)", MpbseStreamGroup.AGRICULTURE.code),
        GranularSubjectSlot("2027-01-11", "530", "विज्ञान के तत्व (Elements of Science)", MpbseStreamGroup.HOME_SCIENCE.code),
        // 13.01.2027
        GranularSubjectSlot("2027-01-13", "310", "व्यवसाय अध्ययन (Business Studies)", MpbseStreamGroup.COMMERCE.code),
        GranularSubjectSlot("2027-01-13", "130", "राजनीति शास्त्र (Political Science)", MpbseStreamGroup.ARTS.code),
        GranularSubjectSlot("2027-01-13", "231", "जीव विज्ञान (Biology)", MpbseStreamGroup.SCIENCE_PCB.code),
        GranularSubjectSlot("2027-01-13", "520", "शरीर रचना क्रिया विज्ञान एवं स्वास्थ्य (Anatomy, Physiology & Health)", MpbseStreamGroup.HOME_SCIENCE.code),
        // 16.01.2027
        GranularSubjectSlot("2027-01-16", "220", "रसायन शास्त्र (Chemistry)", MpbseStreamGroup.SCIENCE_PCM.code),
        GranularSubjectSlot("2027-01-16", "110", "इतिहास (History)", MpbseStreamGroup.ARTS.code),
        GranularSubjectSlot("2027-01-16", "320", "लेखाशास्त्र (Accountancy)", MpbseStreamGroup.COMMERCE.code),
        GranularSubjectSlot("2027-01-16", "430", "एलीमेन्ट ऑफ साइन्स एण्ड मैथेमेटिक्स यूजफुल फॉर एग्रीकल्चर", MpbseStreamGroup.AGRICULTURE.code),
        GranularSubjectSlot("2027-01-16", "510", "गृह प्रबन्ध पोषण एवं वस्त्र विज्ञान (Home Management, Nutrition & Textiles)", MpbseStreamGroup.HOME_SCIENCE.code),
        // 18.01.2027
        GranularSubjectSlot("2027-01-18", "120", "भूगोल (Geography)", MpbseStreamGroup.ARTS.code),
        GranularSubjectSlot("2027-01-18", "351", "इन्फॉरमेटिक प्रेक्टिसेस (Informatics Practices)", MpbseStreamGroup.COMMERCE.code),
        GranularSubjectSlot("2027-01-18", "410", "क्रॉप प्रोडक्शन एण्ड हर्टिकल्चर (Crop Production & Horticulture)", MpbseStreamGroup.AGRICULTURE.code),
        // 19.01.2027
        GranularSubjectSlot("2027-01-19", "150", "गणित (Mathematics)", MpbseStreamGroup.SCIENCE_PCM.code),
        // 20.01.2027
        GranularSubjectSlot("2027-01-20", "051", "हिन्दी (Hindi)", ""),
        // 21.01.2027
        GranularSubjectSlot("2027-01-21", "053", "संस्कृत (Sanskrit)", MpbseStreamGroup.ARTS.code),
        GranularSubjectSlot("2027-01-21", "054", "उर्दू (Urdu)", MpbseStreamGroup.ARTS.code, isAdditional = true),
        // 22.01.2027
        GranularSubjectSlot("2027-01-22", "801", "एन.एस.क्यू.एफ. के समस्त विषय / ए.आई. (All NSQF / AI)", "", isNsqfOrAi = true, isAdditional = true),
        // 23.01.2027
        GranularSubjectSlot("2027-01-23", "166", "समाजशास्त्र (Sociology)", MpbseStreamGroup.ARTS.code)
    )

    /**
     * Generates the official, marks-entry-ready & admit-card-ready DPI MP Pre-Board 2026–27
     * [TermExamSchedule] list for Class 10th and Class 12th using deterministic IDs so re-loading
     * safely updates in-place without duplicating any existing records.
     */
    fun buildOfficialPreBoardSchedules(
        ownerId: String,
        academicSession: String = "2026-27",
        sectionsFor10: List<String> = listOf("A"),
        sectionsFor12: List<String> = listOf("A"),
        actorName: String = ""
    ): List<TermExamSchedule> {
        val cleanOwner = ownerId.trim().ifBlank { "svbp" }
        val result = mutableListOf<TermExamSchedule>()
        val instructionTag = "$CIRCULAR_REF_NO | $ISSUING_AUTHORITY_HI | $EXAM_TIME_HI"

        val sec10List = sectionsFor10.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct().ifEmpty { listOf("A") }
        sec10List.forEach { sec ->
            CLASS_10_GRANULAR_SLOTS.forEach { slot ->
                val bp = MpbseSubjectCatalog.findBlueprint(slot.subjectCode, "10")
                val totalMax = bp?.totalMax ?: 100.0
                val theoryMax = bp?.theoryMax ?: 75.0
                val pracMax = bp?.practicalMax ?: 25.0
                val docId = "${cleanOwner}_DPI_PB26_10_${sec}_${slot.subjectCode}".take(118)
                result += TermExamSchedule(
                    id = docId,
                    ownerId = ownerId,
                    academicSession = academicSession,
                    termType = ExamTermType.PRE_BOARD.name,
                    wing = SchoolWing.HIGH_SCHOOL.name,
                    className = "10",
                    section = sec,
                    subjectName = slot.subjectName,
                    subjectCode = slot.subjectCode,
                    streamCode = slot.streamCode,
                    examDateIso = slot.dateIso,
                    shift = ExamShift.MORNING.name,
                    reportingTime = REPORTING_TIME,
                    startTime = EXAM_START_TIME,
                    endTime = EXAM_END_TIME,
                    maxMarks = totalMax,
                    theoryMaxMarks = theoryMax,
                    practicalMaxMarks = pracMax,
                    hasPractical = pracMax > 0.0,
                    isNsqfVocational = slot.isNsqfOrAi,
                    isAdditionalSubject = slot.isAdditional,
                    passingMarks = kotlin.math.ceil(totalMax * 0.33),
                    instructions = instructionTag,
                    status = "SCHEDULED",
                    createdByName = actorName
                )
            }
        }

        val sec12List = sectionsFor12.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct().ifEmpty { listOf("A") }
        sec12List.forEach { sec ->
            CLASS_12_GRANULAR_SLOTS.forEach { slot ->
                val bp = MpbseSubjectCatalog.findBlueprint(slot.subjectCode, "12")
                val totalMax = bp?.totalMax ?: 100.0
                val theoryMax = bp?.theoryMax ?: 80.0
                val pracMax = bp?.practicalMax ?: 20.0
                val docId = "${cleanOwner}_DPI_PB26_12_${sec}_${slot.subjectCode}".take(118)
                result += TermExamSchedule(
                    id = docId,
                    ownerId = ownerId,
                    academicSession = academicSession,
                    termType = ExamTermType.PRE_BOARD.name,
                    wing = SchoolWing.HIGHER_SECONDARY.name,
                    className = "12",
                    section = sec,
                    subjectName = slot.subjectName,
                    subjectCode = slot.subjectCode,
                    streamCode = slot.streamCode,
                    examDateIso = slot.dateIso,
                    shift = ExamShift.MORNING.name,
                    reportingTime = REPORTING_TIME,
                    startTime = EXAM_START_TIME,
                    endTime = EXAM_END_TIME,
                    maxMarks = totalMax,
                    theoryMaxMarks = theoryMax,
                    practicalMaxMarks = pracMax,
                    hasPractical = pracMax > 0.0,
                    isNsqfVocational = slot.isNsqfOrAi,
                    isAdditionalSubject = slot.isAdditional,
                    passingMarks = kotlin.math.ceil(totalMax * 0.33),
                    instructions = instructionTag,
                    status = "SCHEDULED",
                    createdByName = actorName
                )
            }
        }
        return result
    }

    /**
     * Validates Principal-level rescheduling / remaining-subject addition per DPI Instruction #1 & #2
     * within the official Class 10 (`11.01.2027 – 21.01.2027`) or Class 12 (`09.01.2027 – 23.01.2027`) window.
     */
    fun validateWithinDpiWindow(className: String, dateIso: String): String? {
        val clean = dateIso.trim()
        if (!IstDateTimeHelper.isValidIsoDate(clean)) {
            return "अमान्य दिनांक प्रारूप (YYYY-MM-DD आवश्यक)।"
        }
        if (IstDateTimeHelper.isSundayIst(clean)) {
            return "रविवार ($clean) को परीक्षा निर्धारित नहीं की जा सकती।"
        }
        val (start, end, label) = when (className.trim()) {
            "10" -> Triple(CLASS_10_WINDOW_START_ISO, CLASS_10_WINDOW_END_ISO, "11.01.2027 से 21.01.2027")
            "12" -> Triple(CLASS_12_WINDOW_START_ISO, CLASS_12_WINDOW_END_ISO, "09.01.2027 से 23.01.2027")
            else -> return null
        }
        if (clean < start || clean > end) {
            return "DPI निर्देश क्र. 1/2 के अनुसार कक्षा $className की प्रीबोर्ड परीक्षा केवल $label के मध्य ही निर्धारित/पुनर्निर्धारित की जा सकती है।"
        }
        return null
    }

    /**
     * Reschedules an existing Pre-Board paper due to a District Local Holiday (स्थानीय अवकाश)
     * or remaining subject adjustment, returning Result<TermExamSchedule>.
     */
    fun rescheduleForLocalHoliday(
        schedule: TermExamSchedule,
        newDateIso: String,
        reason: String
    ): Result<TermExamSchedule> {
        validateWithinDpiWindow(schedule.className, newDateIso)?.let { err ->
            return Result.failure(IllegalArgumentException(err))
        }
        val note = "पुनर्निर्धारित (DPI निर्देश #1/#2): ${reason.trim().ifBlank { "स्थानीय अवकाश" }} • पूर्व तिथि: ${schedule.examDateIso}"
        return Result.success(
            schedule.copy(
                examDateIso = newDateIso.trim(),
                instructions = note.take(480)
            )
        )
    }
}
