package com.example.util

import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvQuestionItem
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reusable NCERT / MP Board (RSK MP) Learning Outcome (LO) Master helper for Pratibha Parv (Classes 3–8).
 *
 * - Provides lightweight offline sample/template entries clearly tagged with `isSamplePlaceholder = true`
 *   so no placeholder is ever misrepresented as an official RSK/NCERT code until Admin imports the official CSV/JSON.
 * - Combines live Firestore `pratibha_parv_los` (priority 1) with the local template catalog (fallback)
 *   for fast keyword + class + subject auto-matching with zero AI tokens.
 * - Parses Admin-uploaded official RSK MP / NCERT LO Master CSV or JSON for one-time school-wide import
 *   into the existing `pratibha_parv_los` collection.
 */
data class LoCatalogEntry(
    val className: String,
    val subjectName: String,
    val loCode: String,
    val descriptionHi: String,
    val descriptionEn: String,
    val keywords: List<String>,
    val isSamplePlaceholder: Boolean = false
)

object PratibhaParvLoCatalog {

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "that", "this", "from", "are", "was", "were", "have", "has",
        "what", "which", "who", "how", "why", "when", "where", "find", "write", "name", "give",
        "into", "your", "can", "will", "not", "all", "one", "two", "true", "false", "mcq",
        "का", "की", "के", "को", "में", "से", "पर", "है", "हैं", "था", "थी", "थे", "और", "या",
        "एक", "दो", "निम्न", "निम्नलिखित", "लिखिए", "बताइए", "ज्ञात", "कीजिए", "करें", "सही", "उत्तर",
        "प्रश्न", "अंक", "विकल्प", "चुनकर", "रिक्त", "स्थान", "भरिए", "एवं", "तथा", "होता", "होती"
    )

    /**
     * Clearly labeled starter template entries across Classes 3–8 so offline auto-suggestion and
     * browsing work out of the box even before Admin uploads the official RSK MP / NCERT LO CSV.
     * Codes use `SAMPLE-*` prefix to avoid claiming fake official codes.
     */
    val sampleCatalogEntries: List<LoCatalogEntry> = listOf(
        // Hindi (Classes 3-8)
        LoCatalogEntry("3", "हिंदी (Hindi)", "SAMPLE-H3-COMP", "पाठ/कहानी पढ़कर मुख्य विचार व तथ्य समझते हैं (नमूना)", "Reads story/passage and identifies key facts (Sample)", listOf("कहानी", "पाठ", "पढ़कर", "मुख्य", "प्रश्न", "story", "passage"), true),
        LoCatalogEntry("3", "हिंदी (Hindi)", "SAMPLE-H3-GRAM", "सरल वाक्य, संज्ञा, विलोम व पर्यायवाची शब्द पहचानते हैं (नमूना)", "Identifies simple sentences, nouns, antonyms, synonyms (Sample)", listOf("विलोम", "पर्यायवाची", "संज्ञा", "वाक्य", "शब्द", "लिंग", "वचन"), true),
        LoCatalogEntry("4", "हिंदी (Hindi)", "SAMPLE-H4-COMP", "पठित व अपठित गद्यांश के आधार पर प्रश्नों के उत्तर देते हैं (नमूना)", "Answers questions based on passage/poem (Sample)", listOf("गद्यांश", "कविता", "सारांश", "अर्थ", "पाठ"), true),
        LoCatalogEntry("4", "हिंदी (Hindi)", "SAMPLE-H4-WRIT", "दिए गए विषय पर सरल अनुच्छेद या पत्र लिखते हैं (नमूना)", "Writes short paragraph or letter on given topic (Sample)", listOf("पत्र", "अनुच्छेद", "निबंध", "लिखिए", "वर्णन"), true),
        LoCatalogEntry("5", "हिंदी (Hindi)", "SAMPLE-H5-COMP", "गद्यांश/पद्यांश का भावार्थ एवं उद्देश्य स्पष्ट करते हैं (नमूना)", "Explains central idea and intent of prose/poetry (Sample)", listOf("भावार्थ", "गद्यांश", "पद्यांश", "कविता", "कवि", "लेखक", "उद्देश्य"), true),
        LoCatalogEntry("5", "हिंदी (Hindi)", "SAMPLE-H5-GRAM", "मुहावरे, विशेषण, क्रिया एवं विराम चिह्नों का प्रयोग करते हैं (नमूना)", "Uses idioms, adjectives, verbs and punctuation (Sample)", listOf("मुहावरा", "मुहावरे", "विशेषण", "क्रिया", "सर्वनाम", "विराम", "संधि", "समास"), true),
        LoCatalogEntry("6", "हिंदी (Hindi)", "SAMPLE-H6-COMP", "विविध साहित्यिक विधाओं के मुख्य भाव व पात्रों का विश्लेषण करते हैं (नमूना)", "Analyzes theme and characters in literary texts (Sample)", listOf("कविता", "कहानी", "पात्र", "लेखक", "कवि", "भावार्थ", "शीर्षक", "गद्यांश", "संदर्भ"), true),
        LoCatalogEntry("6", "हिंदी (Hindi)", "SAMPLE-H6-GRAM", "उपसर्ग, प्रत्यय, पर्यायवाची, विलोम एवं काल का सही प्रयोग करते हैं (नमूना)", "Uses prefixes, suffixes, synonyms, antonyms, tense (Sample)", listOf("उपसर्ग", "प्रत्यय", "विलोम", "पर्यायवाची", "तत्सम", "तद्भव", "काल", "संज्ञा", "विशेषण", "कारक"), true),
        LoCatalogEntry("6", "हिंदी (Hindi)", "SAMPLE-H6-WRIT", "औपचारिक/अनौपचारिक पत्र एवं अनुच्छेद लेखन करते हैं (नमूना)", "Writes formal/informal letters and paragraphs (Sample)", listOf("पत्र", "प्रार्थना", "अवकाश", "अनुच्छेद", "निबंध", "संवाद"), true),
        LoCatalogEntry("7", "हिंदी (Hindi)", "SAMPLE-H7-COMP", "पद्य/गद्य पढ़कर निहित अर्थ, तर्क एवं निष्कर्ष निकालते हैं (नमूना)", "Infers deeper meaning, tone and conclusions from text (Sample)", listOf("गद्यांश", "पद्यांश", "भावार्थ", "कविता", "कवि", "संदर्भ", "प्रसंग", "व्याख्या", "पात्र"), true),
        LoCatalogEntry("7", "हिंदी (Hindi)", "SAMPLE-H7-GRAM", "संधि, समास, मुहावरे, लोकोक्ति व वाक्य भेद पहचानते हैं (नमूना)", "Identifies sandhi, samas, idioms, proverbs, sentence types (Sample)", listOf("संधि", "समास", "मुहावरा", "मुहावरे", "लोकोक्ति", "विलोम", "पर्यायवाची", "उपसर्ग", "प्रत्यय", "वाक्य", "अलंकार"), true),
        LoCatalogEntry("7", "हिंदी (Hindi)", "SAMPLE-H7-WRIT", "प्रासंगिक विषयों पर आवेदन पत्र, निबंध व सारांश लिखते हैं (नमूना)", "Writes applications, essays and summaries (Sample)", listOf("आवेदन", "पत्र", "निबंध", "अनुच्छेद", "सारांश", "अवकाश"), true),
        LoCatalogEntry("8", "हिंदी (Hindi)", "SAMPLE-H8-COMP", "साहित्यिक रचनाओं की भाषा-शैली, उद्देश्य व संदेश की समीक्षा करते हैं (नमूना)", "Critiques style, purpose and message of prose/poetry (Sample)", listOf("गद्यांश", "पद्यांश", "भावार्थ", "व्याख्या", "संदर्भ", "प्रसंग", "कवि", "लेखक", "रचना"), true),
        LoCatalogEntry("8", "हिंदी (Hindi)", "SAMPLE-H8-GRAM", "अलंकार, छंद, रस, समास, संधि व शब्द शुद्धि का प्रयोग करते हैं (नमूना)", "Applies figures of speech, meter, rasa, samas, sandhi (Sample)", listOf("अलंकार", "छंद", "रस", "समास", "संधि", "उपसर्ग", "प्रत्यय", "तत्सम", "मुहावरे", "शुद्ध"), true),
        LoCatalogEntry("8", "हिंदी (Hindi)", "SAMPLE-H8-WRIT", "विचारप्रधान निबंध, औपचारिक पत्र व प्रतिवेदन लिखते हैं (नमूना)", "Writes reflective essays, formal letters and reports (Sample)", listOf("निबंध", "पत्र", "आवेदन", "प्रतिवेदन", "अनुच्छेद", "संवाद"), true),

        // English (Classes 3-8)
        LoCatalogEntry("3", "अंग्रेज़ी (English)", "SAMPLE-E3-READ", "Reads simple words/sentences with understanding (Sample)", "Reads simple words and sentences with comprehension (Sample)", listOf("read", "story", "poem", "word", "sentence", "passage", "answer"), true),
        LoCatalogEntry("4", "अंग्रेज़ी (English)", "SAMPLE-E4-GRAM", "Uses nouns, pronouns, singular/plural and opposites (Sample)", "Uses nouns, pronouns, plurals and opposites (Sample)", listOf("noun", "pronoun", "plural", "singular", "opposite", "gender", "rhyming"), true),
        LoCatalogEntry("5", "अंग्रेज़ी (English)", "SAMPLE-E5-READ", "Reads short passages and extracts key details (Sample)", "Reads short passages and answers factual questions (Sample)", listOf("passage", "unseen", "poem", "poet", "title", "read", "stanza"), true),
        LoCatalogEntry("6", "अंग्रेज़ी (English)", "SAMPLE-E6-READ", "Reads prose/poetry to infer main idea and vocabulary (Sample)", "Reads prose/poetry to infer main idea and vocabulary (Sample)", listOf("passage", "unseen", "poem", "stanza", "poet", "meaning", "summary", "lesson"), true),
        LoCatalogEntry("6", "अंग्रेज़ी (English)", "SAMPLE-E6-GRAM", "Applies articles, prepositions, tense and degrees (Sample)", "Applies articles, prepositions, tenses and degrees (Sample)", listOf("article", "preposition", "tense", "verb", "adjective", "adverb", "degree", "opposite", "synonym", "antonym", "plural"), true),
        LoCatalogEntry("6", "अंग्रेज़ी (English)", "SAMPLE-E6-WRIT", "Writes short letters, applications and paragraphs (Sample)", "Writes short letters, applications and paragraphs (Sample)", listOf("letter", "application", "paragraph", "essay", "leave", "notice", "write"), true),
        LoCatalogEntry("7", "अंग्रेज़ी (English)", "SAMPLE-E7-READ", "Interprets prose, poems and unseen passages accurately (Sample)", "Interprets prose, poems and unseen passages accurately (Sample)", listOf("passage", "unseen", "poem", "stanza", "poet", "character", "theme", "author"), true),
        LoCatalogEntry("7", "अंग्रेज़ी (English)", "SAMPLE-E7-GRAM", "Uses voice, clauses, tenses, modals and word formation (Sample)", "Uses tenses, voice, modals, prefix/suffix accurately (Sample)", listOf("tense", "passive", "active", "modal", "preposition", "conjunction", "prefix", "suffix", "opposite", "synonym", "antonym", "degree", "rearrange"), true),
        LoCatalogEntry("7", "अंग्रेज़ी (English)", "SAMPLE-E7-WRIT", "Drafts formal applications, notices and essays (Sample)", "Drafts formal applications, notices and short essays (Sample)", listOf("application", "letter", "notice", "essay", "paragraph", "story", "sick", "leave"), true),
        LoCatalogEntry("8", "अंग्रेज़ी (English)", "SAMPLE-E8-READ", "Analyzes unseen passages and poetic devices (Sample)", "Analyzes unseen passages and poetic themes (Sample)", listOf("passage", "unseen", "poem", "stanza", "poet", "central", "idea", "moral", "summary"), true),
        LoCatalogEntry("8", "अंग्रेज़ी (English)", "SAMPLE-E8-GRAM", "Applies narration, active-passive voice and syntax (Sample)", "Applies narration, voice, conditionals and grammar (Sample)", listOf("narration", "indirect", "direct", "passive", "active", "tense", "clause", "modal", "preposition", "article", "antonym", "synonym"), true),
        LoCatalogEntry("8", "अंग्रेज़ी (English)", "SAMPLE-E8-WRIT", "Composes formal letters, notices and structured essays (Sample)", "Composes formal letters, notices and structured essays (Sample)", listOf("letter", "application", "notice", "essay", "paragraph", "poster", "speech"), true),

        // Mathematics (Classes 3-8)
        LoCatalogEntry("3", "गणित (Mathematics)", "SAMPLE-M3-NUM", "तीन अंकों की संख्याओं का जोड़, घटाना व स्थानीय मान समझते हैं (नमूना)", "Adds, subtracts and understands place value up to 999 (Sample)", listOf("जोड़", "घटा", "स्थानीय मान", "संख्या", "गुणा", "भाग", "add", "subtract"), true),
        LoCatalogEntry("4", "गणित (Mathematics)", "SAMPLE-M4-OPS", "गुणा, भाग एवं दैनिक जीवन के इबारती प्रश्न हल करते हैं (नमूना)", "Solves multiplication, division and word problems (Sample)", listOf("गुणा", "भाग", "रुपये", "कीमत", "लीटर", "मीटर", "किलो", "multiply", "divide"), true),
        LoCatalogEntry("5", "गणित (Mathematics)", "SAMPLE-M5-FRAC", "भिन्न, परिमाप, क्षेत्रफल एवं समय के प्रश्न हल करते हैं (नमूना)", "Solves fractions, perimeter, area and time problems (Sample)", listOf("भिन्न", "परिमाप", "क्षेत्रफल", "समय", "कोण", "fraction", "perimeter", "area"), true),
        LoCatalogEntry("6", "गणित (Mathematics)", "SAMPLE-M6-NUM", "पूर्णांक, भिन्न, दशमलव, गुणनखंड व LCM/HCF हल करते हैं (नमूना)", "Solves integers, fractions, decimals, LCM/HCF (Sample)", listOf("पूर्णांक", "भिन्न", "दशमलव", "lcm", "hcf", "लघुत्तम", "महत्तम", "अभाज्य", "गुणनखंड", "integer", "fraction", "decimal"), true),
        LoCatalogEntry("6", "गणित (Mathematics)", "SAMPLE-M6-ALG", "बीजीय व्यंजक, समीकरण व अनुपात-समानुपात हल करते हैं (नमूना)", "Solves basic algebra, equations and ratios (Sample)", listOf("अनुपात", "समानुपात", "समीकरण", "बीजीय", "चर", "ratio", "proportion", "equation", "algebra"), true),
        LoCatalogEntry("6", "गणित (Mathematics)", "SAMPLE-M6-GEO", "कोण, त्रिभुज, चतुर्भुज, परिमाप व क्षेत्रफल ज्ञात करते हैं (नमूना)", "Calculates angles, perimeter and area of shapes (Sample)", listOf("कोण", "त्रिभुज", "आयत", "वर्ग", "परिमाप", "क्षेत्रफल", "वृत्त", "angle", "triangle", "rectangle", "square", "area", "perimeter"), true),
        LoCatalogEntry("7", "गणित (Mathematics)", "SAMPLE-M7-NUM", "परिमेय संख्या, पूर्णांक, घातांक व प्रतिशत के प्रश्न हल करते हैं (नमूना)", "Solves rational numbers, exponents, percentage, profit/loss (Sample)", listOf("परिमेय", "पूर्णांक", "घातांक", "प्रतिशत", "लाभ", "हानि", "ब्याज", "साधारण ब्याज", "rational", "exponent", "percent", "profit", "interest"), true),
        LoCatalogEntry("7", "गणित (Mathematics)", "SAMPLE-M7-ALG", "रेखीय समीकरण एवं बीजीय व्यंजकों का सरलीकरण करते हैं (नमूना)", "Simplifies algebraic expressions and linear equations (Sample)", listOf("समीकरण", "बीजीय", "व्यंजक", "सरल", "हल", "equation", "expression", "algebra", "x"), true),
        LoCatalogEntry("7", "गणित (Mathematics)", "SAMPLE-M7-GEO", "समांतर रेखाएँ, त्रिभुज गुण, सर्वांगसमता व क्षेत्रफल हल करते हैं (नमूना)", "Applies line/angle properties, congruence, area/perimeter (Sample)", listOf("कोण", "त्रिभुज", "पूरक", "संपूरक", "समांतर", "सर्वांगसम", "परिमाप", "क्षेत्रफल", "परिधि", "वृत्त", "area", "perimeter", "circle", "triangle"), true),
        LoCatalogEntry("7", "गणित (Mathematics)", "SAMPLE-M7-STAT", "माध्य, माध्यिका, बहुलक एवं दंड आलेख की गणना करते हैं (नमूना)", "Computes mean, median, mode and interprets bar graphs (Sample)", listOf("माध्य", "माध्यिका", "बहुलक", "परिसर", "आलेख", "प्रायिकता", "mean", "median", "mode", "graph", "probability"), true),
        LoCatalogEntry("8", "गणित (Mathematics)", "SAMPLE-M8-NUM", "वर्गमूल, घनमूल, घातांक, चक्रवृद्धि ब्याज व बट्टा हल करते हैं (नमूना)", "Solves square/cube roots, exponents, compound interest (Sample)", listOf("वर्ग", "वर्गमूल", "घन", "घनमूल", "घातांक", "चक्रवृद्धि", "बट्टा", "प्रतिशत", "परिमेय", "square", "cube", "compound"), true),
        LoCatalogEntry("8", "गणित (Mathematics)", "SAMPLE-M8-ALG", "सर्वसमिकाएँ, गुणनखंडन व एक चर वाले समीकरण हल करते हैं (नमूना)", "Applies identities, factorization and linear equations (Sample)", listOf("गुणनखंड", "सर्वसमिका", "समीकरण", "बीजीय", "व्यंजक", "अनुपात", "समानुपात", "factor", "identity", "equation"), true),
        LoCatalogEntry("8", "गणित (Mathematics)", "SAMPLE-M8-GEO", "चतुर्भुज गुण, क्षेत्रमिति (आयतन व पृष्ठीय क्षेत्रफल) हल करते हैं (नमूना)", "Solves quadrilaterals, volume and surface area (Sample)", listOf("चतुर्भुज", "बेलन", "घन", "घनाभ", "आयतन", "पृष्ठीय", "समलंब", "क्षेत्रफल", "volume", "cylinder", "cuboid"), true),

        // Science (Classes 6-8) & EVS (Classes 3-5)
        LoCatalogEntry("3", "पर्यावरण अध्ययन (EVS)", "SAMPLE-EVS3-ENV", "आसपास के पौधों, जंतुओं, जल व परिवार को पहचानते हैं (नमूना)", "Identifies nearby plants, animals, water and family roles (Sample)", listOf("पौध", "पेड़", "जानवर", "जल", "पानी", "भोजन", "परिवार", "घर"), true),
        LoCatalogEntry("4", "पर्यावरण अध्ययन (EVS)", "SAMPLE-EVS4-ENV", "जंतुओं के आवास, भोजन श्रृंखला व परिवहन साधनों को समझते हैं (नमूना)", "Understands habitats, food habits and transport (Sample)", listOf("आवास", "पक्षी", "भोजन", "फसल", "यातायात", "जल", "नदी", "बाजार"), true),
        LoCatalogEntry("5", "पर्यावरण अध्ययन (EVS)", "SAMPLE-EVS5-ENV", "संसाधन संरक्षण, स्वास्थ्य, स्वच्छता व प्राकृतिक आपदाओं को समझते हैं (नमूना)", "Explains resource conservation, health and disasters (Sample)", listOf("संरक्षण", "स्वच्छता", "बीमारी", "ऊर्जा", "भूकंप", "बाढ़", "जंगल", "खेती", "बीज"), true),
        LoCatalogEntry("6", "विज्ञान (Science)", "SAMPLE-SCI6-BIO", "भोजन के घटक, पौधों के भाग एवं जीवों के अनुकूलन समझते हैं (नमूना)", "Explains food components, plant parts and adaptation (Sample)", listOf("विटामिन", "प्रोटीन", "कार्बोहाइड्रेट", "पौध", "पत्ती", "जड़", "आवास", "अनुकूलन", "भोजन", "पोषण", "vitamin", "protein"), true),
        LoCatalogEntry("6", "विज्ञान (Science)", "SAMPLE-SCI6-PHY", "गति, मापन, प्रकाश-छाया, विद्युत परिपथ एवं चुंबक को समझते हैं (नमूना)", "Explains motion, light/shadow, electric circuit and magnets (Sample)", listOf("गति", "मापन", "प्रकाश", "छाया", "दर्पण", "विद्युत", "बल्ब", "परिपथ", "चुंबक", "ध्रुव", "magnet", "light", "circuit"), true),
        LoCatalogEntry("6", "विज्ञान (Science)", "SAMPLE-SCI6-CHEM", "पदार्थों के गुण, पृथक्करण एवं जल-वायु चक्र को समझते हैं (नमूना)", "Classifies materials, separation methods and air/water (Sample)", listOf("पृथक्करण", "छानना", "वाष्पन", "घुलनशील", "पारदर्शी", "वायु", "जल", "कचरा"), true),
        LoCatalogEntry("7", "विज्ञान (Science)", "SAMPLE-SCI7-BIO", "पादप/जंतु पोषण, श्वसन, परिसंचरण व जनन की प्रक्रिया समझाते हैं (नमूना)", "Explains nutrition, respiration, circulation and reproduction (Sample)", listOf("प्रकाश संश्लेषण", "पोषण", "पाचन", "श्वसन", "हृदय", "रक्त", "रंध्र", "पत्ती", "क्लोरोफिल", "पुष्प", "परागण", "पौध", "photosynthesis", "respiration", "heart"), true),
        LoCatalogEntry("7", "विज्ञान (Science)", "SAMPLE-SCI7-CHEM", "अम्ल, क्षार, लवण, ऊष्मा स्थानांतरण व भौतिक/रासायनिक परिवर्तन (नमूना)", "Distinguishes acids/bases, heat transfer and changes (Sample)", listOf("अम्ल", "क्षार", "लवण", "लिटमस", "ऊष्मा", "तापमान", "थर्मामीटर", "चालन", "संवहन", "विकिरण", "रासायनिक", "जंग", "acid", "base", "heat"), true),
        LoCatalogEntry("7", "विज्ञान (Science)", "SAMPLE-SCI7-PHY", "गति, समय, विद्युत धारा का प्रभाव, दर्पण व लेंस को समझते हैं (नमूना)", "Solves speed/time, electric effects, mirrors and lenses (Sample)", listOf("चाल", "दूरी", "समय", "दर्पण", "लेंस", "उत्तल", "अवतल", "विद्युत", "फ्यूज", "चुंबकीय", "वन", "अपशिष्ट", "speed", "mirror", "lens", "electric"), true),
        LoCatalogEntry("8", "विज्ञान (Science)", "SAMPLE-SCI8-BIO", "फसल उत्पादन, सूक्ष्मजीव, कोशिका एवं किशोरावस्था को समझते हैं (नमूना)", "Explains crop production, microbes, cell and adolescence (Sample)", listOf("फसल", "खाद", "सिंचाई", "सूक्ष्मजीव", "जीवाणु", "विषाणु", "कोशिका", "हार्मोन", "किशोरावस्था", "जनन", "वन", "microbe", "cell", "crop"), true),
        LoCatalogEntry("8", "विज्ञान (Science)", "SAMPLE-SCI8-CHEM", "दहन, ज्वाला, कोयला-पेट्रोलियम एवं रासायनिक प्रभावों का विश्लेषण (नमूना)", "Explains combustion, fossil fuels and chemical effects (Sample)", listOf("दहन", "ज्वाला", "कोयला", "पेट्रोलियम", "ईंधन", "धातु", "अधातु", "विद्युत लेपन", "प्लास्टिक", "combustion", "fuel"), true),
        LoCatalogEntry("8", "विज्ञान (Science)", "SAMPLE-SCI8-PHY", "बल, दाब, घर्षण, ध्वनि एवं प्रकाश का परावर्तन समझाते हैं (नमूना)", "Explains force, pressure, friction, sound and reflection (Sample)", listOf("बल", "दाब", "घर्षण", "ध्वनि", "आवृत्ति", "परावर्तन", "दर्पण", "तारे", "ग्रह", "आँख", "भूकंप", "force", "pressure", "friction", "sound"), true),

        // Social Science (Classes 6-8)
        LoCatalogEntry("6", "सामाजिक विज्ञान (Social Science)", "SAMPLE-SST6-HIST", "प्राचीन सभ्यताएँ, वेद, मौर्य व गुप्त काल का वर्णन करते हैं (नमूना)", "Describes early civilizations, kingdoms and heritage (Sample)", listOf("हड़प्पा", "सभ्यता", "वेद", "अशोक", "मौर्य", "इतिहास", "पांडुलिपि", "अभिलेख", "बुद्ध", "महावीर"), true),
        LoCatalogEntry("6", "सामाजिक विज्ञान (Social Science)", "SAMPLE-SST6-GEO", "सौरमंडल, ग्लोब, अक्षांश-देशांतर व भारत के भौतिक स्वरूप (नमूना)", "Identifies solar system, globe, latitudes and landforms (Sample)", listOf("सौरमंडल", "ग्रह", "ग्लोब", "अक्षांश", "देशांतर", "मानचित्र", "महाद्वीप", "पर्वत", "पठार", "नदी", "पृथ्वी"), true),
        LoCatalogEntry("6", "सामाजिक विज्ञान (Social Science)", "SAMPLE-SST6-CIV", "विविधता, पंचायती राज व स्थानीय स्वशासन के कार्य समझाते हैं (नमूना)", "Explains diversity, Panchayati Raj and local governance (Sample)", listOf("पंचायत", "सरपंच", "विविधता", "भेदभाव", "सरकार", "लोकतंत्र", "नगर पालिका", "ग्राम सभा"), true),
        LoCatalogEntry("7", "सामाजिक विज्ञान (Social Science)", "SAMPLE-SST7-HIST", "मध्यकालीन राजवंश, भक्ति-सूफी परंपरा व मुगल प्रशासन समझते हैं (नमूना)", "Explains medieval dynasties, Bhakti-Sufi and administration (Sample)", listOf("मुगल", "अकबर", "सल्तनत", "शिवाजी", "मराठा", "भक्ति", "सूफी", "मंदिर", "इतिहास", "राजा"), true),
        LoCatalogEntry("7", "सामाजिक विज्ञान (Social Science)", "SAMPLE-SST7-GEO", "पर्यावरण, पृथ्वी की परतें, वायुमंडल, जल चक्र व वन समझते हैं (नमूना)", "Describes earth interior, atmosphere, water and biomes (Sample)", listOf("वायुमंडल", "पर्यावरण", "भूकंप", "ज्वालामुखी", "चट्टान", "महासागर", "नदी", "वन", "जलवायु", "मौसम", "रेगिस्तान", "ज्वार"), true),
        LoCatalogEntry("7", "सामाजिक विज्ञान (Social Science)", "SAMPLE-SST7-CIV", "समानता, राज्य सरकार, विधानसभा, मीडिया व बाज़ार समझते हैं (नमूना)", "Explains equality, state legislature, media and markets (Sample)", listOf("समानता", "संविधान", "विधानसभा", "मुख्यमंत्री", "राज्यपाल", "लोकतंत्र", "मीडिया", "बाज़ार", "स्वास्थ्य", "अधिकार"), true),
        LoCatalogEntry("8", "सामाजिक विज्ञान (Social Science)", "SAMPLE-SST8-HIST", "1857 की क्रांति, औपनिवेशिक शासन व स्वतंत्रता संग्राम समझते हैं (नमूना)", "Explains 1857 revolt, colonial policies and freedom struggle (Sample)", listOf("1857", "क्रांति", "अंग्रेज", "कंपनी", "गांधी", "स्वतंत्रता", "आंदोलन", "असहयोग", "भारत छोड़ो", "रानी लक्ष्मीबाई"), true),
        LoCatalogEntry("8", "सामाजिक विज्ञान (Social Science)", "SAMPLE-SST8-GEO", "संसाधन, मिट्टी, कृषि, उद्योग व मानव संसाधन का विश्लेषण करते हैं (नमूना)", "Analyzes resources, agriculture, industries and population (Sample)", listOf("संसाधन", "मिट्टी", "कृषि", "फसल", "उद्योग", "खनिज", "जनसंख्या", "जल", "ऊर्जा", "नवीकरणीय"), true),
        LoCatalogEntry("8", "सामाजिक विज्ञान (Social Science)", "SAMPLE-SST8-CIV", "भारतीय संविधान, मौलिक अधिकार, संसद व न्यायपालिका समझाते हैं (नमूना)", "Explains Constitution, rights, Parliament and judiciary (Sample)", listOf("संविधान", "मौलिक अधिकार", "संसद", "लोकसभा", "राज्यसभा", "न्यायालय", "न्यायपालिका", "धर्मनिरपेक्ष", "प्रधानमंत्री", "राष्ट्रपति"), true),

        // Sanskrit (Classes 6-8)
        LoCatalogEntry("6", "संस्कृत (Sanskrit)", "SAMPLE-SKT6-TRANS", "सरल संस्कृत शब्दों, श्लोकों एवं वाक्यों का हिंदी अर्थ लिखते हैं (नमूना)", "Translates simple Sanskrit words, verses and sentences (Sample)", listOf("संस्कृत", "श्लोक", "अर्थ", "अनुवाद", "हिंदी", "पाठ", "कथा"), true),
        LoCatalogEntry("6", "संस्कृत (Sanskrit)", "SAMPLE-SKT6-GRAM", "शब्द रूप, धातु रूप, वचन एवं लिंग का प्रयोग करते हैं (नमूना)", "Uses vibhakti, dhatu forms, number and gender (Sample)", listOf("विभक्ति", "लकार", "धातु", "शब्दरूप", "वचन", "लिंग", "संधि", "उपसर्ग"), true),
        LoCatalogEntry("7", "संस्कृत (Sanskrit)", "SAMPLE-SKT7-TRANS", "सुभाषितानि व पाठों का भावार्थ एवं प्रश्नों के एकपदेन/पूर्णवाक्येन उत्तर (नमूना)", "Explains subhashitani and answers Sanskrit comprehension (Sample)", listOf("श्लोक", "सुभाषितानि", "एकपदेन", "पूर्णवाक्येन", "अनुवाद", "अर्थ", "संधि", "अव्यय"), true),
        LoCatalogEntry("7", "संस्कृत (Sanskrit)", "SAMPLE-SKT7-GRAM", "संधि, समास, अव्यय, लकार एवं प्रत्यय की पहचान करते हैं (नमूना)", "Identifies sandhi, samas, avyaya, lakara and suffixes (Sample)", listOf("संधि", "समास", "अव्यय", "लकार", "धातु", "प्रत्यय", "उपसर्ग", "विभक्ति", "विलोम"), true),
        LoCatalogEntry("8", "संस्कृत (Sanskrit)", "SAMPLE-SKT8-TRANS", "गद्यांश व श्लोकों का हिंदी अनुवाद और पात्र-भाव विश्लेषण करते हैं (नमूना)", "Translates Sanskrit prose/verses and explains core theme (Sample)", listOf("श्लोक", "गद्यांश", "अनुवाद", "भावार्थ", "एकपदेन", "पूर्णवाक्येन", "सुभाषितानि"), true),
        LoCatalogEntry("8", "संस्कृत (Sanskrit)", "SAMPLE-SKT8-GRAM", "प्रत्यय, संधि विच्छेद, समास, उपसर्ग एवं शब्द रूप हल करते हैं (नमूना)", "Solves sandhi-viccheda, samas, pratyaya and declensions (Sample)", listOf("प्रत्यय", "संधि", "समास", "उपसर्ग", "विभक्ति", "लकार", "धातु", "अव्यय", "कारक"), true)
    )

    /**
     * Merges live school Firestore `pratibha_parv_los` (priority 1) with sample seed entries (fallback)
     * for a given class and subject. Used in Mode B browsing and searchable dropdown picker.
     */
    fun getMergedCatalogForClassSubject(
        className: String,
        subjectName: String,
        schoolLos: List<PratibhaParvLearningOutcome>
    ): List<LoCatalogEntry> {
        val targetClass = PratibhaParvPaperAiAnalyzer.normalizeClassDigit(className).ifBlank { className.trim() }
        val liveEntries = schoolLos
            .filter { lo ->
                val sameClass = targetClass.isBlank() ||
                    PratibhaParvPaperAiAnalyzer.normalizeClassDigit(lo.className) == targetClass ||
                    lo.className.trim().equals(targetClass, ignoreCase = true)
                val sameSub = subjectName.isBlank() ||
                    ExamTeacherAccessResolver.subjectsMatch(lo.subjectName, subjectName)
                sameClass && sameSub && lo.active
            }
            .map { lo ->
                LoCatalogEntry(
                    className = lo.className,
                    subjectName = lo.subjectName,
                    loCode = PratibhaParvPaperAiAnalyzer.normalizeLoCode(lo.loCode),
                    descriptionHi = lo.descriptionHi,
                    descriptionEn = lo.descriptionEn,
                    keywords = tokenize("${lo.loCode} ${lo.descriptionHi} ${lo.descriptionEn}"),
                    isSamplePlaceholder = false
                )
            }
            .distinctBy { "${it.className}|${it.loCode}" }
            .sortedBy { it.loCode }

        val seedEntries = sampleCatalogEntries
            .filter { entry ->
                val sameClass = targetClass.isBlank() || entry.className == targetClass
                val sameSub = subjectName.isBlank() ||
                    ExamTeacherAccessResolver.subjectsMatch(entry.subjectName, subjectName)
                sameClass && sameSub
            }
            .filterNot { seed ->
                liveEntries.any { it.loCode.equals(seed.loCode, ignoreCase = true) }
            }

        return liveEntries + seedEntries
    }

    /**
     * Suggests the best matching LO entry for a single question text using fast local keyword overlap.
     * Live school `pratibha_parv_los` entries receive a priority boost over sample placeholder entries.
     */
    fun suggestLoForQuestion(
        questionText: String,
        className: String,
        subjectName: String,
        schoolLos: List<PratibhaParvLearningOutcome>
    ): LoCatalogEntry? {
        val candidates = getMergedCatalogForClassSubject(className, subjectName, schoolLos)
        if (candidates.isEmpty()) return null

        val lowerQ = questionText.lowercase()
        val qTokens = tokenize(questionText).toSet()

        var best: LoCatalogEntry? = null
        var bestScore = 0.0

        for (entry in candidates) {
            var score = 0.0
            for (kw in entry.keywords) {
                val cleanKw = kw.lowercase().trim()
                if (cleanKw.length < 2) continue
                if (lowerQ.contains(cleanKw)) {
                    score += if (cleanKw.contains(" ")) 3.5 else 2.2
                } else if (cleanKw in qTokens) {
                    score += 1.8
                }
            }
            val descTokens = tokenize("${entry.descriptionHi} ${entry.descriptionEn}")
            val overlap = descTokens.count { it in qTokens }
            score += overlap * 0.7

            if (score > 0.0 && !entry.isSamplePlaceholder) {
                score += 1.2 // Prefer school's official imported LOs
            }

            if (score > bestScore) {
                bestScore = score
                best = entry
            }
        }

        // Only return a confident keyword match; if nothing matched at all, return null so teacher picks explicitly.
        return if (bestScore >= 1.5) best else null
    }

    /**
     * Enriches a list of questions with offline LO auto-suggestions for questions missing `loCode`.
     * Never overwrites an already-assigned LO code unless `overwriteExisting = true`.
     */
    fun autoSuggestLosForQuestions(
        questions: List<PratibhaParvQuestionItem>,
        className: String,
        subjectName: String,
        schoolLos: List<PratibhaParvLearningOutcome>,
        overwriteExisting: Boolean = false
    ): List<PratibhaParvQuestionItem> {
        return questions.map { q ->
            if (!overwriteExisting && q.loCode.isNotBlank()) return@map q
            val match = suggestLoForQuestion(
                questionText = "${q.questionText} ${q.chapterOrTopic}",
                className = className,
                subjectName = subjectName,
                schoolLos = schoolLos
            ) ?: return@map q
            q.copy(
                loCode = match.loCode,
                loDescriptionHi = q.loDescriptionHi.ifBlank { match.descriptionHi },
                loDescriptionEn = q.loDescriptionEn.ifBlank { match.descriptionEn }
            )
        }
    }

    /**
     * Parses Admin-uploaded official RSK MP / NCERT LO Master CSV or JSON into
     * deduplicated `PratibhaParvLearningOutcome` records for batch upsert into `pratibha_parv_los`.
     */
    fun parseLoMasterCsvOrJson(
        rawContent: String,
        defaultClass: String,
        defaultSubject: String
    ): Result<List<PratibhaParvLearningOutcome>> = runCatching {
        val cleaned = PratibhaParvBlueprintImporter.stripCodeFences(
            rawContent.removePrefix("\uFEFF").trim()
        )
        require(cleaned.isNotEmpty()) { "LO Master फ़ाइल रिक्त है।" }

        val parsed = if (cleaned.startsWith("[") || cleaned.startsWith("{")) {
            parseLoMasterJson(cleaned, defaultClass, defaultSubject)
        } else {
            parseLoMasterCsv(cleaned, defaultClass, defaultSubject)
        }

        val deduped = parsed
            .filter { it.loCode.isNotBlank() || it.descriptionHi.isNotBlank() || it.descriptionEn.isNotBlank() }
            .distinctBy { "${it.className.trim()}|${PratibhaParvPaperAiAnalyzer.normalizeLoCode(it.loCode)}" }
            .sortedWith(compareBy({ it.className }, { it.subjectName }, { it.loCode }))

        require(deduped.isNotEmpty()) {
            "फ़ाइल में कोई मान्य LO पंक्ति नहीं मिली। कॉलम: className, subjectName, loCode, descriptionHi, descriptionEn"
        }
        deduped
    }

    private fun parseLoMasterJson(
        raw: String,
        defaultClass: String,
        defaultSubject: String
    ): List<PratibhaParvLearningOutcome> {
        val arr = if (raw.startsWith("[")) {
            JSONArray(raw)
        } else {
            val obj = JSONObject(raw)
            obj.optJSONArray("learningOutcomes")
                ?: obj.optJSONArray("los")
                ?: obj.optJSONArray("items")
                ?: obj.optJSONArray("data")
                ?: throw IllegalArgumentException("JSON में 'learningOutcomes' या 'los' सूची नहीं मिली।")
        }
        val list = mutableListOf<PratibhaParvLearningOutcome>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val cls = PratibhaParvPaperAiAnalyzer.normalizeClassDigit(
                o.optString("className", o.optString("class", defaultClass))
            ).ifBlank { defaultClass.trim() }
            val sub = o.optString("subjectName", o.optString("subject", defaultSubject)).trim().ifBlank { defaultSubject }
            val code = PratibhaParvPaperAiAnalyzer.normalizeLoCode(
                o.optString("loCode", o.optString("lo_code", o.optString("code", "")))
            )
            val hi = o.optString("descriptionHi", o.optString("loDescriptionHi", o.optString("loHi", ""))).trim()
            val en = o.optString("descriptionEn", o.optString("loDescriptionEn", o.optString("loEn", ""))).trim()
            if (code.isBlank() && hi.isBlank() && en.isBlank()) continue
            list += PratibhaParvLearningOutcome(
                className = cls,
                subjectName = sub,
                loCode = code.ifBlank { "LO-${cls}-${i + 1}" },
                descriptionHi = hi.take(400),
                descriptionEn = en.take(400),
                active = true
            )
        }
        return list
    }

    private fun parseLoMasterCsv(
        raw: String,
        defaultClass: String,
        defaultSubject: String
    ): List<PratibhaParvLearningOutcome> {
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        require(lines.isNotEmpty()) { "CSV फ़ाइल रिक्त है।" }
        val firstCols = PratibhaParvBlueprintImporter.splitCsvLine(lines.first()).map { it.trim().lowercase() }
        val hasHeader = firstCols.any {
            it in setOf("locode", "lo_code", "code", "classname", "class", "subjectname", "subject", "descriptionhi", "lodescriptionhi")
        }
        val headerIdx = if (hasHeader) firstCols.withIndex().associate { (i, h) -> h to i } else emptyMap()
        val dataLines = if (hasHeader) lines.drop(1) else lines

        fun col(cols: List<String>, aliases: List<String>, fallbackIdx: Int): String {
            if (hasHeader) {
                for (a in aliases) {
                    val idx = headerIdx[a]
                    if (idx != null && idx < cols.size) return cols[idx].trim()
                }
                return ""
            }
            return cols.getOrNull(fallbackIdx)?.trim().orEmpty()
        }

        return dataLines.mapIndexedNotNull { idx, line ->
            val cols = PratibhaParvBlueprintImporter.splitCsvLine(line)
            if (cols.isEmpty() || cols.all { it.isBlank() }) return@mapIndexedNotNull null
            val rawCls = col(cols, listOf("classname", "class_name", "class", "grade"), 0)
            val cls = PratibhaParvPaperAiAnalyzer.normalizeClassDigit(rawCls).ifBlank {
                PratibhaParvPaperAiAnalyzer.normalizeClassDigit(defaultClass).ifBlank { defaultClass.trim() }
            }
            val sub = col(cols, listOf("subjectname", "subject_name", "subject"), 1).ifBlank { defaultSubject }
            val code = PratibhaParvPaperAiAnalyzer.normalizeLoCode(
                col(cols, listOf("locode", "lo_code", "code", "lo"), 2)
            )
            val hi = col(cols, listOf("descriptionhi", "description_hi", "lodescriptionhi", "lo_description_hi", "lohi", "lo_hi"), 3)
            val en = col(cols, listOf("descriptionen", "description_en", "lodescriptionen", "lo_description_en", "loen", "lo_en"), 4)
            if (code.isBlank() && hi.isBlank() && en.isBlank()) return@mapIndexedNotNull null
            PratibhaParvLearningOutcome(
                className = cls,
                subjectName = sub.take(100),
                loCode = code.ifBlank { "LO-${cls}-${idx + 1}" },
                descriptionHi = hi.take(400),
                descriptionEn = en.take(400),
                active = true
            )
        }
    }

    internal fun tokenize(text: String): List<String> {
        return text.lowercase()
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.length >= 2 && it !in STOP_WORDS }
    }
}
