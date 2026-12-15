package com.example.util

import com.example.data.model.CounselingLanguageMode
import com.example.data.model.PsychometricBatteryType
import com.example.data.model.PsychometricDomain
import com.example.data.model.PsychometricQuestion
import com.example.data.model.PsychometricQuestionType
import com.example.data.model.PsychometricTestTemplate
import com.example.data.model.PtmAttendanceType
import com.example.data.model.PtmCounselingRecord
import com.example.data.model.Student
import com.example.data.model.StudentPsychometricResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Deterministic Psychometric Assessment Bank & Scoring Engine for SVBP Sandipani HSS Shajapur.
 *
 * Implements:
 * - Pre-loaded 30-question bilingual (Hindi + English) assessment bank (Q1–Q30) with reverse scoring
 * - Battery A: Holland Code (RIASEC) -> MP Board Class 9–12 Streams & Co-Curricular mapping + Gardner 8 MI
 * - Battery B: Adolescent Big Five (OCEAN), EQ, Self-Esteem, Peer Harmony & Home/School/Emotional Adjustment
 * - Battery C: VARK Learning Styles & Academic Motivation / Learning Barriers Early-Warning Diagnostic
 * - Class & School-wide Counseling Analytics & PTM Coverage Summaries
 */
object PsychometricAssessmentEngine {

    const val OFFICIAL_DISCLAIMER_HI =
        "यह रिपोर्ट शैक्षणिक, करियर एवं व्यक्तित्व मार्गदर्शन हेतु तैयार की गई है। गंभीर मानसिक या भावनात्मक समस्या की स्थिति में प्रमाणित मनोवैज्ञानिक/जिला परामर्शदाता से संपर्क करें।"
    const val OFFICIAL_DISCLAIMER_EN =
        "This report is designed for educational, career, and personality guidance. For serious mental or emotional concerns, please consult a certified psychologist or District Counselor."

    val LIKERT_5_OPTIONS_HI = listOf(
        "1 - बिल्कुल असहमत",
        "2 - असहमत",
        "3 - तटस्थ / कभी-कभी",
        "4 - सहमत",
        "5 - पूर्णतः सहमत"
    )

    val LIKERT_5_OPTIONS_EN = listOf(
        "1 - Strongly Disagree",
        "2 - Disagree",
        "3 - Neutral / Sometimes",
        "4 - Agree",
        "5 - Strongly Agree"
    )

    val YES_NO_OPTIONS_HI = listOf("नहीं (1)", "कभी-कभी (3)", "हाँ (5)")
    val YES_NO_OPTIONS_EN = listOf("No (1)", "Sometimes (3)", "Yes (5)")

    val JOINT_PTM_ACTION_PRESETS: List<Pair<String, String>> = listOf(
        "घर पर मोबाइल/स्क्रीन समय सीमित करना (अधिकतम 30 मि./दिन)" to "Limit mobile/screen time at home (max 30 min/day)",
        "प्रतिदिन 1–2 घंटे नियमित स्वाध्याय समय-सारणी" to "Follow daily 1–2 hour home self-study routine",
        "कठिन विषयों हेतु उपचारात्मक (Remedial / Dakshata) कक्षा में सहभागिता" to "Attend Remedial / Dakshata support for difficult subjects",
        "परीक्षा पूर्व शांत अभ्यास व सकारात्मक अभिभावक संवाद" to "Practice calm pre-exam revision & positive parent encouragement",
        "सहपाठी संवाद सुधार व स्कूल परामर्शदाता फॉलो-अप" to "Peer dialogue coaching & School Counselor follow-up",
        "कक्षा 11–12 संकाय व करियर विकल्पों की संयुक्त समीक्षा" to "Joint review of Class 11–12 stream & career options"
    )

    /**
     * Pre-loaded 30-Question Bilingual Assessment Bank (Seed Data) matching exact prompt Q1–Q30.
     */
    val SEED_30_QUESTIONS: List<PsychometricQuestion> = listOf(
        PsychometricQuestion(
            id = "Q1", questionNo = 1, domain = PsychometricDomain.RIASEC_R.name,
            textHi = "मुझे मशीनों, उपकरणों या हाथ से प्रैक्टिकल मॉडल बनाने में आनंद आता है।",
            textEn = "I enjoy working with tools, machines, or building practical models.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q2", questionNo = 2, domain = PsychometricDomain.RIASEC_R.name,
            textHi = "मुझे खेती, बागवानी, खेल या बाहरी मैदानी गतिविधियों में काम करना पसंद है।",
            textEn = "I prefer outdoor activities, sports, agriculture, or hands-on field work.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q3", questionNo = 3, domain = PsychometricDomain.RIASEC_I.name,
            textHi = "मुझे विज्ञान के प्रयोग करने और यह जानने की जिज्ञासा रहती है कि कोई चीज़ कैसे काम करती है।",
            textEn = "I like doing science experiments and discovering how things work.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q4", questionNo = 4, domain = PsychometricDomain.RIASEC_I.name,
            textHi = "मुझे गणित की पहेलियाँ, डेटा विश्लेषण या तार्किक समस्याएँ हल करना अच्छा लगता है।",
            textEn = "I enjoy solving math puzzles, analyzing data, or tackling logical problems.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q5", questionNo = 5, domain = PsychometricDomain.RIASEC_A.name,
            textHi = "मुझे चित्रकला, संगीत, लेखन, नाटक या कुछ नया व रचनात्मक डिजाइन करना पसंद है।",
            textEn = "I enjoy drawing, music, writing, drama, or designing creative things.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q6", questionNo = 6, domain = PsychometricDomain.RIASEC_A.name,
            textHi = "मैं किसी भी कार्य को पारंपरिक तरीके के बजाय अपने नए और अनोखे तरीके से करना पसंद करता/करती हूँ।",
            textEn = "I prefer expressing ideas in original and creative ways rather than following strict routines.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q7", questionNo = 7, domain = PsychometricDomain.RIASEC_S.name,
            textHi = "मुझे दूसरों की मदद करना, सहपाठियों को समझाना या समूह में मिलकर काम करना अच्छा लगता है।",
            textEn = "I enjoy helping others, explaining concepts to classmates, and working in teams.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q8", questionNo = 8, domain = PsychometricDomain.RIASEC_S.name,
            textHi = "मैं लोगों की भावनाओं को आसानी से समझ लेता/लेती हूँ और उन्हें सही सलाह देना पसंद करता/करती हूँ।",
            textEn = "I easily understand people's feelings and enjoy guiding or supporting them.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q9", questionNo = 9, domain = PsychometricDomain.RIASEC_E.name,
            textHi = "मुझे कक्षा या कार्यक्रमों में नेतृत्व करना, मंच पर बोलना और निर्णय लेना पसंद है।",
            textEn = "I enjoy leading class activities, public speaking, and taking initiative.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q10", questionNo = 10, domain = PsychometricDomain.RIASEC_E.name,
            textHi = "मुझे व्यवसाय, प्रबंधन या किसी प्रोजेक्ट को सफल बनाने की योजना बनाना रोचक लगता है।",
            textEn = "I find business, management, and planning projects exciting.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q11", questionNo = 11, domain = PsychometricDomain.RIASEC_C.name,
            textHi = "मुझे अपने नोट्स, रिकॉर्ड, हिसाब-किताब और समय-सारणी को व्यवस्थित रखना पसंद है।",
            textEn = "I like keeping my notes, records, accounts, and schedule neat and organized.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q12", questionNo = 12, domain = PsychometricDomain.RIASEC_C.name,
            textHi = "मुझे स्पष्ट नियमों और चरणबद्ध निर्देशों के अनुसार सटीक कार्य करना अच्छा लगता है।",
            textEn = "I prefer following clear rules and step-by-step instructions accurately.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q13", questionNo = 13, domain = PsychometricDomain.PERSONALITY_EQ.name,
            textHi = "कठिन परिस्थिति या असफलता आने पर भी मैं शांत रहकर दोबारा प्रयास करता/करती हूँ।",
            textEn = "Even during difficult situations or setbacks, I stay calm and try again.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q14", questionNo = 14, domain = PsychometricDomain.PERSONALITY_EQ.name,
            textHi = "मैं नए लोगों से बात करने और अपने विचार आत्मविश्वास से रखने में सहज महसूस करता/करती हूँ।",
            textEn = "I feel confident speaking with new people and sharing my thoughts.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q15", questionNo = 15, domain = PsychometricDomain.PERSONALITY_EQ.name,
            textHi = "जब मुझे गुस्सा या तनाव होता है, तो मैं खुद को नियंत्रित करना जानता/जानती हूँ।",
            textEn = "When I feel angry or stressed, I know how to regulate my emotions.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q16", questionNo = 16, domain = PsychometricDomain.PEER_CONFLICT.name,
            textHi = "कक्षा में सहपाठियों के साथ छोटी-छोटी बातों पर मेरी बहस या अनबन हो जाती है।",
            textEn = "I frequently get into arguments or disputes with classmates over minor matters.",
            reverseScored = true
        ),
        PsychometricQuestion(
            id = "Q17", questionNo = 17, domain = PsychometricDomain.PEER_CONFLICT.name,
            textHi = "मुझे विद्यालय के वातावरण और अपने मित्रों के समूह में सुरक्षित व सम्मानित महसूस होता है।",
            textEn = "I feel safe, respected, and accepted in my school environment and peer group.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q18", questionNo = 18, domain = PsychometricDomain.PEER_CONFLICT.name,
            textHi = "यदि किसी सहपाठी से मतभेद हो, तो मैं झगड़े के बजाय बातचीत से समाधान निकालना पसंद करता/करती हूँ।",
            textEn = "When I have a disagreement with a peer, I prefer resolving it through calm dialogue rather than conflict.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q19", questionNo = 19, domain = PsychometricDomain.PEER_CONFLICT.name,
            textHi = "कई बार मैं खुद को अकेला महसूस करता/करती हूँ और अपनी परेशानी किसी से साझा नहीं कर पाता/पाती।",
            textEn = "I often feel isolated and find it hard to share my problems with anyone.",
            reverseScored = true
        ),
        PsychometricQuestion(
            id = "Q20", questionNo = 20, domain = PsychometricDomain.PEER_CONFLICT.name,
            textHi = "घर और परिवार के वातावरण से मुझे अपनी पढ़ाई और लक्ष्यों के लिए पूरा सहयोग मिलता है।",
            textEn = "My home and family environment supports my studies and personal goals.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q21", questionNo = 21, domain = PsychometricDomain.VARK_V.name,
            textHi = "चित्र, चार्ट, मानचित्र और रंगीन डायग्राम देखने से मुझे विषय जल्दी याद हो जाता है।",
            textEn = "Seeing pictures, charts, maps, and colorful diagrams helps me remember topics quickly.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q22", questionNo = 22, domain = PsychometricDomain.VARK_A.name,
            textHi = "शिक्षक की व्याख्या ध्यान से सुनने और समूह चर्चा करने से मुझे पाठ बेहतर समझ आता है।",
            textEn = "Listening carefully to explanations and group discussions helps me understand lessons best.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q23", questionNo = 23, domain = PsychometricDomain.VARK_R.name,
            textHi = "पाठ्यपुस्तक पढ़कर अपने शब्दों में नोट्स लिखने से मेरी तैयारी सबसे अच्छी होती है।",
            textEn = "Reading textbooks and writing notes in my own words works best for my learning.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q24", questionNo = 24, domain = PsychometricDomain.VARK_K.name,
            textHi = "स्वयं प्रयोग करने, मॉडल बनाने या अभ्यास करने से मुझे विषय गहराई से समझ आता है।",
            textEn = "Doing hands-on experiments, building models, or practicing helps me understand deeply.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q25", questionNo = 25, domain = PsychometricDomain.MOTIVATION_BARRIER.name,
            textHi = "कुछ विषयों में मेरी रुचि कम है क्योंकि उनकी मूल अवधारणाएँ मुझे कठिन लगती हैं।",
            textEn = "I lack interest in certain subjects because their basic concepts feel difficult to me.",
            reverseScored = true
        ),
        PsychometricQuestion(
            id = "Q26", questionNo = 26, domain = PsychometricDomain.MOTIVATION_BARRIER.name,
            textHi = "परीक्षा नजदीक आने पर मुझे अत्यधिक घबराहट होती है जिससे पढ़ा हुआ भूलने लगता है।",
            textEn = "As exams approach, I feel heavy anxiety that makes me forget what I studied.",
            reverseScored = true
        ),
        PsychometricQuestion(
            id = "Q27", questionNo = 27, domain = PsychometricDomain.MOTIVATION_BARRIER.name,
            textHi = "घर पर पढ़ाई करते समय मोबाइल फोन या अन्य ध्यान भटकाने वाली चीज़ों से मेरा समय नष्ट होता है।",
            textEn = "While studying at home, mobile phones or distractions waste a lot of my time.",
            reverseScored = true
        ),
        PsychometricQuestion(
            id = "Q28", questionNo = 28, domain = PsychometricDomain.MOTIVATION_BARRIER.name,
            textHi = "मैंने अपने भविष्य के करियर और कक्षा 11वीं–12वीं के संकाय का स्पष्ट लक्ष्य तय कर रखा है।",
            textEn = "I have a clear goal regarding my future career and Class 11–12 stream choice.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q29", questionNo = 29, domain = PsychometricDomain.MOTIVATION_BARRIER.name,
            textHi = "कक्षा में जो समझ नहीं आता, उसे मैं बिना झिझक अपने शिक्षक से पूछ लेता/लेती हूँ।",
            textEn = "Whenever I do not understand something in class, I ask my teacher without hesitation.",
            reverseScored = false
        ),
        PsychometricQuestion(
            id = "Q30", questionNo = 30, domain = PsychometricDomain.MOTIVATION_BARRIER.name,
            textHi = "मैं प्रतिदिन घर पर नियमित समय-सारणी बनाकर स्वाध्याय (Self-Study) करता/करती हूँ।",
            textEn = "I follow a regular daily self-study timetable at home.",
            reverseScored = false
        )
    )

    fun builtInTestTemplates(ownerId: String): List<PsychometricTestTemplate> = listOf(
        PsychometricTestTemplate(
            id = "builtin_sandipani_30q",
            ownerId = ownerId,
            titleHi = "संपूर्ण 30-प्रश्न मनोवैज्ञानिक, करियर एवं अध्ययन मूल्यांकन",
            titleEn = "Complete 30-Question Psychometric, Career & Learning Assessment",
            batteryType = PsychometricBatteryType.COMPLETE_30Q.name,
            wingTarget = "ALL",
            descriptionHi = "RIASEC करियर रुचि, बहु-बुद्धिमत्ता, व्यक्तित्व (OCEAN/EQ), सहपाठी समायोजन, VARK शैली एवं अध्ययन बाधा निदान (कक्षा 6–12)।",
            descriptionEn = "Full RIASEC career interest, Multiple Intelligences, Big Five/EQ, Peer Harmony, VARK style & Academic Barrier diagnostic (Class 6–12).",
            builtIn = true,
            active = true,
            questions = SEED_30_QUESTIONS.map { it.toMap() }
        ),
        PsychometricTestTemplate(
            id = "builtin_battery_a_career",
            ownerId = ownerId,
            titleHi = "बैटरी A: करियर काउंसलिंग (Holland RIASEC) व संकाय चयन",
            titleEn = "Battery A: Career Counseling (Holland RIASEC) & Stream Selector",
            batteryType = PsychometricBatteryType.CAREER_RIASEC.name,
            wingTarget = "SECONDARY_9_12",
            descriptionHi = "कक्षा 9–12 के लिए MP बोर्ड संकाय (Science/Commerce/Arts/Agriculture/Home Science/NSQF) एवं सह-शैक्षणिक रुचि मूल्यांकन।",
            descriptionEn = "Maps Top 3 Holland codes to MP Board Class 9–12 Streams and school co-curricular clubs.",
            builtIn = true,
            active = true,
            questions = SEED_30_QUESTIONS.filter { it.questionNo in 1..12 }.map { it.toMap() }
        ),
        PsychometricTestTemplate(
            id = "builtin_battery_b_personality_peer",
            ownerId = ownerId,
            titleHi = "बैटरी B: व्यक्तित्व विकास (OCEAN), EQ व सहपाठी समायोजन",
            titleEn = "Battery B: Personality (OCEAN), EQ & Peer Conflict Adjustment",
            batteryType = PsychometricBatteryType.PERSONALITY_EQ_PEER.name,
            wingTarget = "ALL",
            descriptionHi = "आत्मविश्वास, भावनात्मक नियंत्रण, सहपाठी विवाद ट्रिगर, अकेलापन व गृह/विद्यालय समायोजन मूल्यांकन।",
            descriptionEn = "Identifies emotional regulation, self-esteem, peer conflict triggers, isolation, and home/school adjustment.",
            builtIn = true,
            active = true,
            questions = SEED_30_QUESTIONS.filter { it.questionNo in 13..20 }.map { it.toMap() }
        ),
        PsychometricTestTemplate(
            id = "builtin_battery_c_vark_barriers",
            ownerId = ownerId,
            titleHi = "बैटरी C: VARK सीखने की शैली एवं अध्ययन अरुचि निदान",
            titleEn = "Battery C: VARK Learning Style & Academic Disinterest Diagnostic",
            batteryType = PsychometricBatteryType.LEARNING_VARK_MOTIVATION.name,
            wingTarget = "MIDDLE_6_8",
            descriptionHi = "Visual/Auditory/Reading/Kinesthetic शैली, परीक्षा चिंता, मोबाइल ध्यान भटकाव एवं उपचारात्मक (Remedial) आवश्यकता की पहचान।",
            descriptionEn = "Detects dominant VARK study style, exam anxiety, digital distractions, and subject disinterest.",
            builtIn = true,
            active = true,
            questions = SEED_30_QUESTIONS.filter { it.questionNo in 21..30 }.map { it.toMap() }
        )
    )

    fun wingForClass(className: String): String {
        val num = className.filter { it.isDigit() }.toIntOrNull() ?: return "MIDDLE"
        return when {
            num <= 5 -> "PRIMARY"
            num in 6..8 -> "MIDDLE"
            num in 9..10 -> "HIGH_SCHOOL"
            else -> "HIGHER_SECONDARY"
        }
    }

    private fun scoreRaw(raw: Int, reverseScored: Boolean): Int {
        val clamped = raw.coerceIn(1, 5)
        return if (reverseScored) 6 - clamped else clamped
    }

    private fun toPercent(scores: List<Int>): Int {
        if (scores.isEmpty()) return 60
        return ((scores.average() / 5.0) * 100.0).roundToInt().coerceIn(0, 100)
    }

    /**
     * Evaluates raw answers (questionId -> 1..5) and produces a comprehensive [StudentPsychometricResult]
     * with RIASEC, MP Board stream/subject recommendations, Gardner 8 Intelligences, Big Five OCEAN,
     * EQ, Peer Harmony, Home/School/Emotional Adjustment, VARK learning plan, and Early-Warning flags.
     */
    fun evaluateAssessment(
        ownerId: String,
        student: Student,
        template: PsychometricTestTemplate,
        rawAnswers: Map<String, Int>,
        attemptMode: String,
        languageUsed: CounselingLanguageMode,
        conductedByUid: String,
        conductedByName: String,
        attemptStatus: String = "COMPLETED",
        existingResultId: String = "",
        dateIso: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    ): StudentPsychometricResult {
        val questions = template.parsedQuestions.ifEmpty { SEED_30_QUESTIONS }
        val qById = questions.associateBy { it.id }

        fun rawOf(qId: String, fallback: Int = 3): Int = (rawAnswers[qId] ?: fallback).coerceIn(1, 5)
        fun scoredOf(qId: String, fallback: Int = 3): Int {
            val q = qById[qId]
            return scoreRaw(rawOf(qId, fallback), q?.reverseScored == true)
        }

        // 1. RIASEC Scores (0-100)
        val rScore = toPercent(questions.filter { it.domainEnum == PsychometricDomain.RIASEC_R }.map { scoredOf(it.id) }.ifEmpty { listOf(rawOf("Q1"), rawOf("Q2")) })
        val iScore = toPercent(questions.filter { it.domainEnum == PsychometricDomain.RIASEC_I }.map { scoredOf(it.id) }.ifEmpty { listOf(rawOf("Q3"), rawOf("Q4")) })
        val aScore = toPercent(questions.filter { it.domainEnum == PsychometricDomain.RIASEC_A }.map { scoredOf(it.id) }.ifEmpty { listOf(rawOf("Q5"), rawOf("Q6")) })
        val sScore = toPercent(questions.filter { it.domainEnum == PsychometricDomain.RIASEC_S }.map { scoredOf(it.id) }.ifEmpty { listOf(rawOf("Q7"), rawOf("Q8")) })
        val eScore = toPercent(questions.filter { it.domainEnum == PsychometricDomain.RIASEC_E }.map { scoredOf(it.id) }.ifEmpty { listOf(rawOf("Q9"), rawOf("Q10")) })
        val cScore = toPercent(questions.filter { it.domainEnum == PsychometricDomain.RIASEC_C }.map { scoredOf(it.id) }.ifEmpty { listOf(rawOf("Q11"), rawOf("Q12")) })

        val riasecMap = linkedMapOf(
            "R" to rScore,
            "I" to iScore,
            "A" to aScore,
            "S" to sScore,
            "E" to eScore,
            "C" to cScore
        )
        val rankedRiasec = riasecMap.entries.sortedByDescending { it.value }
        val top3Code = rankedRiasec.take(3).joinToString("") { it.key }
        val primaryCode = rankedRiasec.first().key
        val secondaryCode = rankedRiasec.getOrNull(1)?.key ?: "I"

        // 2. Map RIASEC to MP Board Class 9-12 Streams, Subjects & School Co-Curriculars
        val (recommendedStreams, recommendedSubjects) = mapRiasecToMpBoardStreams(riasecMap, primaryCode, secondaryCode)
        val recommendedActivities = mapRiasecToCoCurriculars(riasecMap)

        // 3. Howard Gardner's 8 Multiple Intelligences (derived from RIASEC + VARK + EQ + Peer)
        val visualV = toPercent(listOf(rawOf("Q21")))
        val auditoryA = toPercent(listOf(rawOf("Q22")))
        val readWriteR = toPercent(listOf(rawOf("Q23")))
        val kinestheticK = toPercent(listOf(rawOf("Q24")))

        val miScores = linkedMapOf(
            "Logical-Mathematical" to ((iScore * 0.65 + cScore * 0.35).roundToInt()),
            "Linguistic" to ((readWriteR * 0.50 + aScore * 0.25 + eScore * 0.25).roundToInt()),
            "Spatial-Visual" to ((visualV * 0.55 + aScore * 0.45).roundToInt()),
            "Bodily-Kinesthetic" to ((kinestheticK * 0.55 + rScore * 0.45).roundToInt()),
            "Musical-Rhythmic" to ((aScore * 0.60 + auditoryA * 0.40).roundToInt()),
            "Interpersonal" to ((sScore * 0.65 + eScore * 0.35).roundToInt()),
            "Intrapersonal" to ((toPercent(listOf(scoredOf("Q13"), scoredOf("Q15"), rawOf("Q28")))).coerceIn(20, 100)),
            "Naturalistic" to ((toPercent(listOf(rawOf("Q2"), rawOf("Q3")))).coerceIn(20, 100))
        )
        val topMi = miScores.entries.sortedByDescending { it.value }.take(3).map { "${it.key} (${it.value}%)" }

        // 4. Adolescent Big Five (OCEAN), EQ, Self-Esteem, Peer Harmony & Adjustments
        val eqScore = toPercent(listOf(scoredOf("Q13"), scoredOf("Q14"), scoredOf("Q15"), scoredOf("Q8")))
        val selfEsteemScore = toPercent(listOf(scoredOf("Q13"), scoredOf("Q14"), scoredOf("Q17"), scoredOf("Q29")))
        val peerHarmonyScore = toPercent(listOf(scoredOf("Q16"), scoredOf("Q17"), scoredOf("Q18"), scoredOf("Q19")))
        val homeAdjScore = toPercent(listOf(scoredOf("Q20"), scoredOf("Q30")))
        val schoolAdjScore = toPercent(listOf(scoredOf("Q17"), scoredOf("Q18"), scoredOf("Q29")))
        val emotionalAdjScore = toPercent(listOf(scoredOf("Q13"), scoredOf("Q15"), scoredOf("Q19"), scoredOf("Q26")))

        val oceanScores = linkedMapOf(
            "Openness" to ((aScore * 0.55 + iScore * 0.45).roundToInt()),
            "Conscientiousness" to ((cScore * 0.50 + toPercent(listOf(scoredOf("Q30"), scoredOf("Q28"))) * 0.50).roundToInt()),
            "Extraversion" to ((eScore * 0.50 + toPercent(listOf(scoredOf("Q14"), scoredOf("Q7"))) * 0.50).roundToInt()),
            "Agreeableness" to ((sScore * 0.45 + peerHarmonyScore * 0.55).roundToInt()),
            "Emotional Stability" to emotionalAdjScore
        )

        // 5. VARK Learning Style
        val varkMap = linkedMapOf(
            "Visual" to visualV,
            "Auditory" to auditoryA,
            "Reading/Writing" to readWriteR,
            "Kinesthetic" to kinestheticK
        )
        val dominantVark = varkMap.entries.maxByOrNull { it.value }?.key ?: "Visual"

        // 6. Academic Motivation & Automated Early-Warning Risks (0-100 where >= 70 is High Risk)
        val peerConflictRisk = ((rawOf("Q16", 2) * 0.65 + (6 - rawOf("Q18", 4)) * 0.35) / 5.0 * 100.0).roundToInt().coerceIn(0, 100)
        val isolationRisk = ((rawOf("Q19", 2) * 0.70 + (6 - rawOf("Q17", 4)) * 0.30) / 5.0 * 100.0).roundToInt().coerceIn(0, 100)
        val subjectDisinterestRisk = ((rawOf("Q25", 2) * 0.75 + (6 - rawOf("Q29", 4)) * 0.25) / 5.0 * 100.0).roundToInt().coerceIn(0, 100)
        val examAnxietyRisk = ((rawOf("Q26", 2) * 0.80 + (6 - rawOf("Q15", 4)) * 0.20) / 5.0 * 100.0).roundToInt().coerceIn(0, 100)
        val digitalDistractionRisk = ((rawOf("Q27", 2) * 0.75 + (6 - rawOf("Q30", 3)) * 0.25) / 5.0 * 100.0).roundToInt().coerceIn(0, 100)
        val motivationScore = toPercent(listOf(scoredOf("Q25"), scoredOf("Q26"), scoredOf("Q27"), scoredOf("Q28"), scoredOf("Q29"), scoredOf("Q30")))

        val flags = mutableListOf<String>()
        if (peerConflictRisk >= 68) flags += "PEER_CONFLICT_RISK"
        if (examAnxietyRisk >= 68) flags += "HIGH_EXAM_ANXIETY"
        if (isolationRisk >= 68) flags += "EMOTIONAL_ISOLATION"
        if (subjectDisinterestRisk >= 68) flags += "SUBJECT_DISINTEREST"
        if (digitalDistractionRisk >= 68) flags += "DIGITAL_DISTRACTION"
        if (rawOf("Q30", 3) <= 2) flags += "LOW_STUDY_ROUTINE"

        val remedialNeeded = subjectDisinterestRisk >= 68 || motivationScore < 50

        val primaryStream = recommendedStreams.firstOrNull() ?: "Science (PCM)"
        val (studyHi, studyEn) = buildVarkStudyPlan(dominantVark, flags)
        val (roadmapHi, roadmapEn) = buildCareerRoadmap(top3Code, primaryStream, recommendedActivities, student.className)

        val execHi = "${student.name} (कक्षा ${student.className}-${student.section}) का प्रमुख हॉलैंड करियर कोड $top3Code है। " +
            "प्रमुख अनुशंसित MP बोर्ड संकाय: $primaryStream | सीखने की मुख्य शैली: ${varkLabelHi(dominantVark)} | " +
            "EQ स्कोर: $eqScore% | सहपाठी समायोजन: $peerHarmonyScore%।" +
            if (flags.isNotEmpty()) " ध्यान देने योग्य संकेत: ${flags.joinToString(", ") { flagLabelHi(it) }}।" else " समग्र मानसिक एवं शैक्षणिक समायोजन संतुलित है।"

        val execEn = "${student.name} (Class ${student.className}-${student.section}) shows a primary Holland Career Code of $top3Code. " +
            "Top recommended MP Board Stream: $primaryStream | Dominant Learning Style: $dominantVark | " +
            "EQ Score: $eqScore% | Peer Harmony: $peerHarmonyScore%." +
            if (flags.isNotEmpty()) " Early-warning indicators: ${flags.joinToString(", ") { flagLabelEn(it) }}." else " Overall emotional, social, and study adjustment is healthy."

        val docId = existingResultId.ifBlank {
            "${ownerId}_${student.id}_${template.id.take(24)}_${dateIso.replace("-", "")}"
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .take(120)
        }

        return StudentPsychometricResult(
            id = docId,
            ownerId = ownerId,
            studentId = student.id,
            studentName = student.name,
            scholarNo = student.scholarNo.ifBlank { student.rollNo },
            className = student.className,
            section = student.section,
            wing = wingForClass(student.className),
            testId = template.id,
            testTitleHi = template.titleHi,
            testTitleEn = template.titleEn,
            batteryType = template.batteryType,
            attemptMode = attemptMode,
            languageUsed = languageUsed.name,
            attemptStatus = attemptStatus,
            attemptDateIso = dateIso,
            answeredCount = rawAnswers.size,
            totalQuestions = questions.size,
            answersMap = rawAnswers,
            riasecScores = riasecMap,
            top3RiasecCode = top3Code,
            recommendedStreams = recommendedStreams,
            recommendedSubjects = recommendedSubjects,
            recommendedActivities = recommendedActivities,
            multipleIntelligences = miScores,
            topIntelligences = topMi,
            oceanScores = oceanScores,
            eqScore = eqScore,
            selfEsteemScore = selfEsteemScore,
            peerHarmonyScore = peerHarmonyScore,
            homeAdjustmentScore = homeAdjScore,
            schoolAdjustmentScore = schoolAdjScore,
            emotionalAdjustmentScore = emotionalAdjScore,
            varkScores = varkMap,
            dominantVark = dominantVark,
            academicMotivationScore = motivationScore,
            examAnxietyRisk = examAnxietyRisk,
            peerConflictRisk = peerConflictRisk,
            isolationRisk = isolationRisk,
            subjectDisinterestRisk = subjectDisinterestRisk,
            digitalDistractionRisk = digitalDistractionRisk,
            earlyWarningFlags = flags,
            remedialRecommended = remedialNeeded,
            executiveSummaryHi = execHi,
            executiveSummaryEn = execEn,
            studyActionPlanHi = studyHi,
            studyActionPlanEn = studyEn,
            careerRoadmapHi = roadmapHi,
            careerRoadmapEn = roadmapEn,
            conductedByUid = conductedByUid,
            conductedByName = conductedByName,
            createdByUid = conductedByUid,
            updatedByUid = conductedByUid
        )
    }

    private fun mapRiasecToMpBoardStreams(
        scores: Map<String, Int>,
        primary: String,
        secondary: String
    ): Pair<List<String>, List<String>> {
        val streams = linkedSetOf<String>()
        val subjects = linkedSetOf<String>()

        val r = scores["R"] ?: 50
        val i = scores["I"] ?: 50
        val a = scores["A"] ?: 50
        val s = scores["S"] ?: 50
        val e = scores["E"] ?: 50
        val c = scores["C"] ?: 50

        if (i >= 65 && (r >= 60 || c >= 60)) {
            streams += "Science (PCM - गणित संकाय)"
            subjects += listOf("Physics (भौतिक शास्त्र)", "Chemistry (रसायन शास्त्र)", "Mathematics (गणित)", "IT / AI (NSQF)")
        }
        if (i >= 65 && s >= 60) {
            streams += "Science (PCB - जीव विज्ञान संकाय)"
            subjects += listOf("Physics (भौतिक शास्त्र)", "Chemistry (रसायन शास्त्र)", "Biology (जीव विज्ञान)", "Healthcare (NSQF)")
        }
        if (e >= 65 || c >= 65) {
            streams += "Commerce (वाणिज्य संकाय)"
            subjects += listOf("Accountancy (लेखाशास्त्र)", "Business Studies (व्यवसाय अध्ययन)", "Economics (अर्थशास्त्र)", "Informatics Practices")
        }
        if (a >= 65 || s >= 65) {
            streams += "Arts / Humanities (कला एवं मानविकी)"
            subjects += listOf("History (इतिहास)", "Political Science (राजनीति शास्त्र)", "Geography (भूगोल)", "Sociology (समाजशास्त्र)")
        }
        if (r >= 70 && primary == "R") {
            streams += "Agriculture (कृषि संकाय) / NSQF Vocational"
            subjects += listOf("Crop Production & Horticulture", "Animal Husbandry", "Elements of Science & Math for Agriculture", "Electronics / IT-ITeS (NSQF)")
        }
        if ((a >= 60 && s >= 60) || (r >= 60 && a >= 60)) {
            streams += "Home Science (गृह विज्ञान) & Creative NSQF"
            subjects += listOf("Home Management & Nutrition", "Anatomy & Health", "Beauty & Wellness / Tourism (NSQF)")
        }

        if (streams.isEmpty()) {
            when (primary) {
                "I" -> streams += "Science (PCM / PCB)"
                "E", "C" -> streams += "Commerce (वाणिज्य संकाय)"
                "A", "S" -> streams += "Arts / Humanities (कला संकाय)"
                else -> streams += "Agriculture / NSQF Vocational (IT & AI)"
            }
        }
        if (subjects.isEmpty()) {
            subjects += listOf("Hindi (हिन्दी)", "English (अंग्रेजी)", "Mathematics / Applied Studies", "IT / AI (NSQF)")
        }
        // Always include compulsory MP Board languages
        val finalSubjects = (listOf("Hindi (प्रथम भाषा)", "English (द्वितीय भाषा)") + subjects.toList()).distinct().take(6)
        return streams.toList().take(3) to finalSubjects
    }

    private fun mapRiasecToCoCurriculars(scores: Map<String, Int>): List<String> {
        val list = mutableListOf<String>()
        if ((scores["R"] ?: 0) >= 60) list += "Sports & Athletics / NCC-Scout (खेलकूद एवं एनसीसी)"
        if ((scores["I"] ?: 0) >= 60) list += "Science, Robotics & Eco Club (विज्ञान एवं इको क्लब)"
        if ((scores["A"] ?: 0) >= 60) list += "Fine Arts, Music & Drama (चित्रकला, संगीत व नाटक)"
        if ((scores["S"] ?: 0) >= 60) list += "NSS, Peer Mentoring & Community Club (एनएसएस व सहयोग क्लब)"
        if ((scores["E"] ?: 0) >= 60) list += "Literary, Debate & Student Parliament (वाद-विवाद व बाल संसद)"
        if ((scores["C"] ?: 0) >= 60) list += "Quiz, Library & Event Coordination (क्विज़ व पुस्तकालय प्रबंधन)"
        if (list.isEmpty()) list += listOf("Science / Eco Club", "Literary & Debate Club", "Sports & Yoga")
        return list.take(3)
    }

    private fun buildVarkStudyPlan(dominantVark: String, flags: List<String>): Pair<String, String> {
        val baseHi = when (dominantVark) {
            "Visual" -> "दृश्य शैली (Visual): रंगीन माइंड-मैप, फ्लोचार्ट, मानचित्र और आरेख बनाकर पाठ याद करें।"
            "Auditory" -> "श्रव्य शैली (Auditory): पाठ को बोलकर दोहराएँ, समूह चर्चा करें और ऑडियो/व्याख्या सुनकर पुनरावृत्ति करें।"
            "Reading/Writing" -> "पठन-लेखन शैली (Reading/Writing): पाठ्यपुस्तक से स्वयं के संक्षिप्त नोट्स, बुलेट पॉइंट व उत्तर-लेखन अभ्यास करें।"
            else -> "प्रयोगात्मक शैली (Kinesthetic): प्रयोग, मॉडल निर्माण, कार्यपत्रक (Worksheets) और उदाहरण हल करके सीखें।"
        }
        val baseEn = when (dominantVark) {
            "Visual" -> "Visual Style: Use color-coded mind maps, flowcharts, labeled diagrams, and chapter summary charts."
            "Auditory" -> "Auditory Style: Read concepts aloud, participate in peer discussions, and explain topics verbally."
            "Reading/Writing" -> "Reading/Writing Style: Create concise self-written notes, flashcards, and structured written practice tests."
            else -> "Kinesthetic Style: Learn through hands-on lab experiments, real-life models, and timed problem-solving drills."
        }
        val extraHi = buildString {
            if ("SUBJECT_DISINTEREST" in flags) append(" कठिन विषयों की बुनियादी अवधारणाओं हेतु दक्षता/उपचारात्मक (Remedial) सपोर्ट लें।")
            if ("HIGH_EXAM_ANXIETY" in flags) append(" परीक्षा चिंता कम करने हेतु 25-5 पोमोडोरो अभ्यास, गहरी श्वास व मॉक टेस्ट करें।")
            if ("DIGITAL_DISTRACTION" in flags) append(" पढ़ाई के समय मोबाइल फोन दूसरे कमरे में रखें और प्रतिदिन 90 मिनट फोकस स्वाध्याय करें।")
        }
        val extraEn = buildString {
            if ("SUBJECT_DISINTEREST" in flags) append(" Enroll in Remedial / Dakshata bridge sessions to strengthen foundational concepts.")
            if ("HIGH_EXAM_ANXIETY" in flags) append(" Reduce exam stress with 25-5 Pomodoro blocks, deep breathing, and weekly low-stakes practice quizzes.")
            if ("DIGITAL_DISTRACTION" in flags) append(" Keep mobile phones away during study hours and maintain a distraction-free 90-minute daily desk routine.")
        }
        return (baseHi + extraHi) to (baseEn + extraEn)
    }

    private fun buildCareerRoadmap(
        top3Code: String,
        primaryStream: String,
        activities: List<String>,
        className: String
    ): Pair<String, String> {
        val gradeNum = className.filter { it.isDigit() }.toIntOrNull() ?: 10
        val stageHi = if (gradeNum <= 8) {
            "मध्यमिक स्तर (कक्षा 6–8): विभिन्न क्लब गतिविधियों व प्रयोगात्मक प्रोजेक्ट से अपनी रुचि का विस्तार करें।"
        } else {
            "हाई/हायर सेकेंडरी स्तर (कक्षा 9–12): MP बोर्ड $primaryStream के साथ NCERT/बोर्ड प्रश्न-पत्र अभ्यास व प्रवेश परीक्षा (JEE/NEET/CUET/CA/CLAT/MPPSC) की प्रारंभिक तैयारी करें।"
        }
        val stageEn = if (gradeNum <= 8) {
            "Middle Wing (Class 6–8): Explore hobbies, school clubs, and foundation math/science/language labs."
        } else {
            "High/Higher Secondary (Class 9–12): Align with MP Board $primaryStream, NCERT mastery, and early awareness of JEE/NEET/CUET/CA/CLAT/MPPSC pathways."
        }
        val hi = "हॉलैंड कोड ($top3Code) के अनुसार अनुशंसित संकाय: $primaryStream। $stageHi प्रमुख सह-शैक्षणिक क्लब: ${activities.firstOrNull().orEmpty()}।"
        val en = "Based on Holland Code ($top3Code), primary stream fit: $primaryStream. $stageEn Recommended clubs: ${activities.firstOrNull().orEmpty()}."
        return hi to en
    }

    fun varkLabelHi(vark: String): String = when (vark) {
        "Visual" -> "दृश्य (Visual)"
        "Auditory" -> "श्रव्य (Auditory)"
        "Reading/Writing" -> "पठन/लेखन (Reading/Writing)"
        "Kinesthetic" -> "प्रयोगात्मक (Kinesthetic)"
        else -> vark
    }

    fun riasecCodeLabelHi(code: String): String = when (code.uppercase(Locale.ROOT)) {
        "R" -> "व्यावहारिक (Realistic)"
        "I" -> "वैज्ञानिक/अन्वेषी (Investigative)"
        "A" -> "कलात्मक (Artistic)"
        "S" -> "सामाजिक (Social)"
        "E" -> "नेतृत्व/उद्यमी (Enterprising)"
        "C" -> "व्यवस्थित (Conventional)"
        else -> code
    }

    fun flagLabelHi(flag: String): String = when (flag) {
        "PEER_CONFLICT_RISK" -> "सहपाठी विवाद जोखिम"
        "HIGH_EXAM_ANXIETY" -> "उच्च परीक्षा तनाव"
        "EMOTIONAL_ISOLATION" -> "भावनात्मक अकेलापन"
        "SUBJECT_DISINTEREST" -> "विषय में अरुचि / उपचारात्मक सहायता"
        "DIGITAL_DISTRACTION" -> "मोबाइल / डिजिटल ध्यान भटकाव"
        "LOW_STUDY_ROUTINE" -> "अनियमित स्वाध्याय समय-सारणी"
        else -> flag
    }

    fun flagLabelEn(flag: String): String = when (flag) {
        "PEER_CONFLICT_RISK" -> "Peer Conflict Risk"
        "HIGH_EXAM_ANXIETY" -> "High Exam Anxiety"
        "EMOTIONAL_ISOLATION" -> "Emotional Isolation"
        "SUBJECT_DISINTEREST" -> "Subject Disinterest (Remedial)"
        "DIGITAL_DISTRACTION" -> "Digital Distraction"
        "LOW_STUDY_ROUTINE" -> "Irregular Self-Study Routine"
        else -> flag
    }

    /**
     * Generates a clean bilingual WhatsApp summary message ready for `https://wa.me/<number>?text=...`.
     */
    fun buildWhatsAppSummaryMessage(
        result: StudentPsychometricResult,
        languageMode: CounselingLanguageMode = CounselingLanguageMode.BILINGUAL,
        schoolNameHi: String = "SVBP SANDIPANI HSS SHAJAPUR"
    ): String {
        val topStream = result.recommendedStreams.firstOrNull() ?: "Science / Commerce / Arts"
        val topActivity = result.recommendedActivities.firstOrNull() ?: "Science & Literary Club"
        return when (languageMode) {
            CounselingLanguageMode.HINDI -> buildString {
                appendLine("🏫 *स्कूल शिक्षा विभाग, म.प्र. शासन | $schoolNameHi*")
                appendLine("🧠 *विद्यार्थी मनोवैज्ञानिक एवं करियर परामर्श रिपोर्ट*")
                appendLine("━━━━━━━━━━━━━━━━━━")
                appendLine("👤 विद्यार्थी: *${result.studentName}* (कक्षा ${result.className}-${result.section})")
                if (result.scholarNo.isNotBlank()) appendLine("🆔 स्कॉलर नं.: ${result.scholarNo}")
                appendLine("📅 परीक्षण दिनांक: ${result.attemptDateIso}")
                appendLine()
                appendLine("🎯 *हॉलैंड करियर कोड (RIASEC):* ${result.top3RiasecCode}")
                appendLine("📚 *अनुशंसित MP बोर्ड संकाय:* $topStream")
                appendLine("💡 *सीखने की प्रमुख शैली (VARK):* ${varkLabelHi(result.dominantVark)}")
                appendLine("🤝 *EQ स्कोर:* ${result.eqScore}% | *सहपाठी समायोजन:* ${result.peerHarmonyScore}%")
                appendLine("🏅 *सुझाई गई गतिविधि:* $topActivity")
                appendLine()
                appendLine("📝 *अध्ययन मार्गदर्शन:* ${result.studyActionPlanHi}")
                appendLine()
                appendLine("ℹ️ _${OFFICIAL_DISCLAIMER_HI}_")
            }.trim()

            CounselingLanguageMode.ENGLISH -> buildString {
                appendLine("🏫 *School Education Dept, Govt. of MP | $schoolNameHi*")
                appendLine("🧠 *Student Psychometric & Career Counseling Report*")
                appendLine("━━━━━━━━━━━━━━━━━━")
                appendLine("👤 Student: *${result.studentName}* (Class ${result.className}-${result.section})")
                if (result.scholarNo.isNotBlank()) appendLine("🆔 Scholar No.: ${result.scholarNo}")
                appendLine("📅 Assessment Date: ${result.attemptDateIso}")
                appendLine()
                appendLine("🎯 *Holland Career Code (RIASEC):* ${result.top3RiasecCode}")
                appendLine("📚 *Recommended MP Board Stream:* $topStream")
                appendLine("💡 *Dominant Learning Style (VARK):* ${result.dominantVark}")
                appendLine("🤝 *EQ Score:* ${result.eqScore}% | *Peer Harmony:* ${result.peerHarmonyScore}%")
                appendLine("🏅 *Co-Curricular Fit:* $topActivity")
                appendLine()
                appendLine("📝 *Study Action Plan:* ${result.studyActionPlanEn}")
                appendLine()
                appendLine("ℹ️ _${OFFICIAL_DISCLAIMER_EN}_")
            }.trim()

            CounselingLanguageMode.BILINGUAL -> buildString {
                appendLine("🏫 *स्कूल शिक्षा विभाग, म.प्र. शासन | $schoolNameHi*")
                appendLine("🧠 *मनोवैज्ञानिक एवं करियर रिपोर्ट / Psychometric & Career Report*")
                appendLine("━━━━━━━━━━━━━━━━━━")
                appendLine("👤 विद्यार्थी / Student: *${result.studentName}* (कक्षा ${result.className}-${result.section})")
                if (result.scholarNo.isNotBlank()) appendLine("🆔 Scholar No.: ${result.scholarNo}")
                appendLine("📅 Date: ${result.attemptDateIso}")
                appendLine()
                appendLine("🎯 *Holland Career Code:* ${result.top3RiasecCode}")
                appendLine("📚 *अनुशंसित संकाय / Recommended Stream:* $topStream")
                appendLine("💡 *VARK शैली / Learning Style:* ${varkLabelHi(result.dominantVark)}")
                appendLine("🤝 *EQ:* ${result.eqScore}% | *Peer Harmony:* ${result.peerHarmonyScore}% | *Motivation:* ${result.academicMotivationScore}%")
                appendLine("🏅 *Co-Curricular:* $topActivity")
                appendLine()
                appendLine("📝 *अध्ययन योजना:* ${result.studyActionPlanHi}")
                appendLine("📝 *Study Plan:* ${result.studyActionPlanEn}")
                appendLine()
                appendLine("ℹ️ _${OFFICIAL_DISCLAIMER_HI}_")
            }.trim()
        }
    }

    data class ClassCounselingAnalyticsSummary(
        val totalAssessed: Int,
        val earlyWarningCount: Int,
        val remedialFlaggedCount: Int,
        val streamDistribution: Map<String, Int>,
        val varkDistribution: Map<String, Int>,
        val earlyWarningResults: List<StudentPsychometricResult>,
        val ptmTotalLogged: Int,
        val ptmParentsAttendedCount: Int,
        val ptmPendingFollowUps: Int
    )

    fun computeAnalyticsSummary(
        results: List<StudentPsychometricResult>,
        ptmRecords: List<PtmCounselingRecord>,
        classFilter: String = "ALL",
        sectionFilter: String = "ALL"
    ): ClassCounselingAnalyticsSummary {
        val filteredResults = results.filter { r ->
            r.attemptStatus == "COMPLETED" &&
                (classFilter == "ALL" || r.className.equals(classFilter, ignoreCase = true)) &&
                (sectionFilter == "ALL" || r.section.equals(sectionFilter, ignoreCase = true))
        }
        val filteredPtm = ptmRecords.filter { p ->
            (classFilter == "ALL" || p.className.equals(classFilter, ignoreCase = true)) &&
                (sectionFilter == "ALL" || p.section.equals(sectionFilter, ignoreCase = true))
        }

        val streamCounts = linkedMapOf<String, Int>()
        val varkCounts = linkedMapOf(
            "Visual" to 0,
            "Auditory" to 0,
            "Reading/Writing" to 0,
            "Kinesthetic" to 0
        )
        filteredResults.forEach { res ->
            val stream = res.recommendedStreams.firstOrNull()?.substringBefore(" (")?.ifBlank { "General" } ?: "General"
            streamCounts[stream] = (streamCounts[stream] ?: 0) + 1
            val vark = res.dominantVark.ifBlank { "Visual" }
            varkCounts[vark] = (varkCounts[vark] ?: 0) + 1
        }
        val flagged = filteredResults.filter { it.earlyWarningFlags.isNotEmpty() }
            .sortedByDescending { it.earlyWarningFlags.size }

        return ClassCounselingAnalyticsSummary(
            totalAssessed = filteredResults.size,
            earlyWarningCount = flagged.size,
            remedialFlaggedCount = filteredResults.count { it.remedialRecommended },
            streamDistribution = streamCounts,
            varkDistribution = varkCounts,
            earlyWarningResults = flagged,
            ptmTotalLogged = filteredPtm.size,
            ptmParentsAttendedCount = filteredPtm.count { it.attendedByEnum != PtmAttendanceType.ABSENT },
            ptmPendingFollowUps = filteredPtm.count { it.followUpDateIso.isNotBlank() && !it.followUpCompleted }
        )
    }
}
