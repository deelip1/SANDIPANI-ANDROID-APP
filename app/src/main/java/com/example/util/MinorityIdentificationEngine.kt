package com.example.util

import com.example.data.model.MinorityCommunity
import com.example.data.model.Student
import java.util.Locale

enum class MinorityMatchConfidence(val labelHi: String, val labelEn: String) {
    HIGH("उच्च विश्वास", "High Confidence"),
    MEDIUM("समीक्षा योग्य", "Needs Review")
}

data class MinorityMatchCandidate(
    val student: Student,
    val confidence: MinorityMatchConfidence,
    val matchReasons: List<String>,
    val alreadyTaggedMuslim: Boolean,
    val recommendedCommunity: MinorityCommunity = MinorityCommunity.MUSLIM
)

data class MinorityScanSummary(
    val totalScanned: Int,
    val totalMatches: Int,
    val alreadyTaggedCount: Int,
    val pendingHighConfidenceCount: Int,
    val pendingMediumConfidenceCount: Int,
    val candidates: List<MinorityMatchCandidate>
)

/**
 * Pure Kotlin bilingual (English + Hindi Devanagari) smart matcher that scans existing
 * student records across direct minority fields and Student/Father/Mother names to surface
 * likely Muslim students for human review prior to bulk tagging.
 *
 * Strictly avoids false positives on ambiguous standalone names (e.g. "Shah", "Aman",
 * "Kiran", "Suman", "Neha", "Aryan", "Karan", "Raj") unless corroborated by clear
 * Muslim surnames, honorifics, or multiple family-name signals.
 */
object MinorityIdentificationEngine {

    // High-confidence Indian & Madhya Pradesh / Malwa Muslim surnames & honorific prefixes/suffixes (English)
    private val HIGH_CONFIDENCE_EN_TOKENS: Set<String> = setOf(
        // Honorifics / core Islamic names
        "mohammad", "mohammed", "muhammad", "muhammed", "mohd", "md", "mohmad", "mohmed",
        "shaikh", "sheikh", "shaykh", "shaik",
        "khan", "pathan", "ansari", "qureshi", "kureshi", "mansoori", "mansuri",
        "siddiqui", "siddiki", "sidiqui", "syed", "saiyed", "sayyed", "sayed",
        "mirza", "baig", "beg", "begum", "begam",
        "fatima", "fatema", "ayesha", "aisha", "aysha", "khatoon", "khatun",
        "bano", "banu", "bibi",
        "ahmed", "ahmad", "hussain", "husain", "hasan", "hassan", "hussaini",
        "uddin", "udeen", "alam", "rahman", "rehman", "rahim", "raheem", "karim", "kareem",
        "rizwan", "irfan", "imran", "salman", "farhan", "faizan", "rehan", "rehaan",
        "tabassum", "tasneem", "tasnim", "zainab", "zenab", "saniya", "sania", "zoya", "sana",
        // Common MP/Malwa Muslim surnames & family names
        "abbasi", "chishti", "chisty", "farooqui", "farooqi", "faruki", "usmani", "osmani",
        "nagori", "multani", "mev", "mewati", "chhipa", "rangrez", "pinjara", "nilgar",
        "lohar", "qazi", "kazi", "kazmi", "hashmi", "rizvi", "naqvi", "zaidi", "alvi",
        "jafri", "jaffri", "madni", "madani", "nadvi", "azmi", "nomani", "qasmi", "kasmi",
        "gouri", "ghori", "ghauri", "khilji", "mughal", "moghal", "choudhary",
        "shahbuddin", "shahabuddin", "shamsuddin", "nizamuddin", "jamaluddin", "kamaluddin",
        "salahuddin", "badruddin", "fakhruddin", "sirajuddin", "riyazuddin", "zaheeruddin",
        "azizuddin", "mohanuddin", "mohiuddin", "saifuddin", "nasiruddin", "tajuddin",
        // Distinct Muslim given names (boys)
        "abdul", "abdullah", "abdur", "ibrahim", "ismail", "yusuf", "yousuf", "mustafa",
        "murtaza", "zubair", "javed", "jawed", "junaid", "nadeem", "nadim", "waseem", "wasim",
        "firoz", "feroz", "firoj", "shakir", "shakil", "shakeel", "shoaib", "shoeb", "suhail", "sohail", "sohel",
        "arif", "asif", "aatif", "atif", "aqib", "akib", "amjad", "anwar", "ashraf", "azhar", "azim",
        "bilal", "danish", "ejaz", "faisal", "fayaz", "furqan", "ghulam", "gulab",
        "habib", "hamid", "hanif", "haroon", "harun", "iftikhar", "ikram", "ilyas", "inayat",
        "iqbal", "irshad", "israr", "izhar", "jabbar", "jafar", "jaleel", "jalil", "jamal", "jameel", "jamil",
        "kaif", "kalim", "kaleem", "kamran", "kashif", "khalid", "khalil", "khursheed", "khurshid",
        "latif", "liyaqat", "luqman", "mahboob", "mehboob", "mahmood", "mehmood", "majid", "majeed",
        "maqsud", "maqsood", "masood", "mateen", "matin", "mazhar", "mehtab", "meraj", "mubarak",
        "mudassir", "mufeed", "mujib", "mujeeb", "mukhtar", "munawwar", "muneer", "munir", "munna",
        "mushtaq", "muzaffar", "naeem", "naim", "nafees", "nafis", "nasir", "naseer", "naveed",
        "nawab", "nazar", "nazim", "nazir", "nizam", "noman", "noor", "nur", "parvez", "pervez",
        "qadir", "qamar", "qasim", "raees", "rais", "rafiq", "rafique", "rahemat", "rashid",
        "rasheed", "rauf", "riyaz", "riyasat", "ruksar", "sabir", "saddam", "sadiq", "saeed",
        "safdar", "saif", "sajid", "sajjad", "saleem", "salim", "sameer", "samir", "saqib",
        "sarfaraz", "sarfraz", "sattar", "shabbir", "shabir", "shafiq", "shafique", "shahbaz",
        "shahid", "shahnawaz", "shahrukh", "shahzad", "shamim", "shamshad", "sharif", "sharik",
        "shaukat", "shazad", "sher", "siraj", "subhan", "sufiyan", "sufyan", "suleman", "sultan",
        "tabrez", "tahir", "taj", "talib", "tanveer", "tanvir", "tariq", "tarik", "taufiq", "taufik",
        "tauseef", "tousif", "ubaid", "umar", "umer", "usman", "uzair", "vahid", "wahid", "waqar",
        "waqas", "yaqoob", "yakub", "yaseen", "yasin", "yasir", "yunus", "zafar", "zaheer", "zahir",
        "zahid", "zaid", "zaki", "zakir", "zameer", "zamir", "zeeshan", "zishan", "ziya",
        // Distinct Muslim given names (girls)
        "aaliya", "aliya", "aamina", "amina", "afreen", "afrin", "afroz", "afsana", "afsha", "afshan",
        "alisha", "aliza", "amreen", "amrin", "anam", "anjum", "aqsa", "arifa", "arju", "arzoo",
        "asfiya", "asma", "asra", "atiya", "azra", "bushra", "dilshad", "farah", "farha", "farhana",
        "farheen", "farida", "farzana", "fauzia", "firdaus", "firdos", "fiza", "gazala", "ghazala",
        "gulafsha", "gulnaz", "gulshan", "habiba", "hafsa", "hajra", "haleema", "halima", "hamida",
        "haseena", "hasina", "heena", "hina", "huma", "humaira", "humera", "ifra", "ilma", "insha",
        "iqra", "iram", "ishrat", "israt", "jabeen", "jahan", "jamila", "jannat", "jasmin", "javeria",
        "kahkasha", "kaneez", "kausar", "kauser", "khadeeja", "khadija", "khushnuma", "kulsum",
        "laiba", "lubna", "madiha", "mahak", "mahira", "mahjabeen", "mahnaz", "mahtab", "maimuna",
        "malka", "mantasha", "mariya", "mariyam", "maryam", "masooma", "mehjabeen", "mehnaz",
        "mehrun", "mehrunnisa", "mehwish", "misbah", "mubina", "mumtaz", "munni", "muskan",
        "nabeela", "nabila", "nadia", "nadiya", "nafees", "nafisa", "nagma", "naghma", "naheed",
        "nahid", "nargis", "nasim", "nasreen", "nasrin", "nazia", "naziya", "nazma", "nazneen",
        "naznin", "neelofer", "nighat", "nikhat", "nilofar", "nishat", "noorjahan", "nusrat", "nuzhat",
        "parveen", "parvin", "perveen", "qamar", "rabia", "rabiya", "rafia", "rahat", "raheema",
        "raisa", "ramsha", "rashida", "raziya", "razzaq", "rehana", "reshma", "rida", "rifat", "riffat",
        "rizwana", "roshan", "rubina", "ruhi", "rukhsana", "rukhsar", "ruksana", "ruqaiya",
        "saba", "sabahat", "sabina", "sabnam", "sadaf", "sadia", "sadiya", "saeeda", "safia", "safiya",
        "sagufta", "shagufta", "sahar", "saima", "saira", "sajida", "sakina", "salma", "sameena",
        "samina", "samreen", "samiya", "sania", "sanobar", "sarwari", "sayma", "shabana", "shabnam",
        "shafiya", "shahana", "shaheen", "shahin", "shahida", "shahista", "shahnaz", "shaista",
        "shakeela", "shakila", "shakira", "shamim", "shamima", "shamsa", "shazia", "shaziya",
        "shehnaz", "shifa", "shireen", "shirin", "sidra", "simra", "sobiya", "sofiya", "sughra",
        "suhana", "sumaiya", "sumayya", "suraiya", "tabassum", "tahira", "tahseen", "taj", "tamanna",
        "tanzeem", "tarannum", "tarannum", "tasleem", "taslim", "tayyaba", "tooba", "tuba",
        "uzma", "wahida", "yasmeen", "yasmin", "zakia", "zakiya", "zara", "zareen", "zarina",
        "zeb", "zeba", "zeenat", "zinat", "zohra", "zoya", "zubeda", "zulekha"
    ) - setOf(
        // Remove any potentially ambiguous standalone names from high-confidence set
        "choudhary", "lohar", "gulab", "munna", "munni", "muskan", "mahak", "tamanna",
        "suhana", "heena", "hina", "jasmin", "alisha", "roshan", "gulshan", "taj", "sher",
        "sameer", "samir", "noor", "nur", "zara", "fiza", "sana"
    )

    // Contextual / medium-confidence English tokens (checked when combined or surfaced as Needs Review)
    private val CONTEXTUAL_EN_TOKENS: Set<String> = setOf(
        "ali", "bi", "bee", "raza", "raja", "noor", "nur", "sameer", "samir", "sana",
        "arbaaz", "arbaz", "armaan", "arman", "ayaan", "ayan", "ayaz", "azaan", "azan",
        "saad", "sahil", "shaan", "shan", "sohan", "zara", "fiza", "muskan", "heena", "hina",
        "gulshan", "roshan", "shah", "mev", "gouri", "qazi", "kazi"
    )

    // Explicitly ambiguous standalone Hindu/common names — NEVER match on these alone!
    private val AMBIGUOUS_STANDALONE_EN: Set<String> = setOf(
        "shah", "aman", "kiran", "suman", "neha", "aryan", "karan", "raj", "raja",
        "rohan", "sahil", "sameer", "samir", "gulab", "gulshan", "roshan", "muskan",
        "mahak", "tamanna", "suhana", "munna", "munni", "choudhary", "lohar", "sohan"
    )

    // High-confidence Hindi Devanagari Muslim names, surnames & honorifics
    private val HIGH_CONFIDENCE_HI_TOKENS: Set<String> = setOf(
        "मोहम्मद", "मुहम्मद", "मो.", "मो", "शेख", "खान", "खाँ", "खां", "पठान",
        "अंसारी", "कुरैशी", "मंसूरी", "सिद्दीकी", "सैयद", "सैय्यद", "मिर्जा", "मिर्ज़ा",
        "बेग", "बेगम", "फातिमा", "फ़ातिमा", "आएशा", "आयशा", "खातून", "बानो",
        "अहमद", "हुसैन", "हसन", "उद्दीन", "आलम", "रहमान", "रहीम", "करीम",
        "रिजवान", "रिज़वान", "इरफान", "इरफ़ान", "इमरान", "सलमान", "फरहान", "फ़रहान",
        "फैजान", "फ़ैज़ान", "रेहान", "तबस्सुम", "तस्नीम", "जैनब", "ज़ैनब", "सानिया", "जोया", "ज़ोया",
        "अब्बासी", "चिश्ती", "फारूकी", "फ़ारूकी", "उस्मानी", "नागौरी", "मुल्तानी", "छीपा",
        "काजी", "काज़ी", "हाशमी", "रिजवी", "रिज़वी", "अब्दुल", "अब्दुल्ला", "इब्राहिम",
        "इस्माइल", "यूसुफ", "मुस्तफा", "जुबैर", "जावेद", "जुनैद", "नदीम", "वसीम",
        "फिरोज", "फ़िरोज़", "शाकिर", "शकील", "शोएब", "सोहेल", "आरिफ", "आसिफ", "अमजद",
        "अनवर", "अशरफ", "अजहर", "बिलाल", "दानिश", "फैसल", "गुलाम", "हबीब", "हामिद",
        "हनीफ", "हारून", "इकरार", "इकबाल", "इरशाद", "जमाल", "जमील", "कैफ", "कलीम",
        "कामरान", "काशिफ", "खालिद", "खलील", "लतीफ", "महबूब", "महमूद", "माजिद", "मसूद",
        "मेहताब", "मुबारक", "मुख्तार", "मुनीर", "मुश्ताक", "नईम", "नफीस", "नासिर", "नवाब",
        "नाजिम", "नजीर", "निजाम", "परवेज", "कादिर", "कमर", "कासिम", "रईस", "रफीक",
        "राशिद", "रियाज", "रियाज़", "साबिर", "सादिक", "सईद", "सैफ", "साजिद", "सलीम",
        "सरफराज", "शब्बीर", "शफीक", "शहबाज", "शाहिद", "शाहरुख", "शहजाद", "शमीम", "शरीफ",
        "शौकत", "सिराज", "सुभान", "सुफियान", "सुलेमान", "सुल्तान", "ताहिर", "तालिब",
        "तनवीर", "तारिक", "तौफीक", "उमर", "उस्मान", "वाहिद", "याकूब", "यासीन", "यूनुस",
        "जफर", "ज़फर", "जाहिद", "जहीर", "जाकिर", "जीशान", "ज़ीशान",
        "आलिया", "अमीना", "आफरीन", "अफसाना", "अंजुम", "अक्सा", "असमा", "बुशरा",
        "फरहा", "फरहाना", "फरीदा", "फरजाना", "फिरदौस", "गज़ाला", "गुलनाज", "हलीमा",
        "हसीना", "हुमा", "इकरा", "इशरत", "जमीला", "जन्नत", "कौसर", "खदीजा", "कुलसुम",
        "लाइबा", "लुबना", "मदीहा", "माहिरा", "मरियम", "मेहनाज", "मुमताज", "नबीला",
        "नादिया", "नफीसा", "नगमा", "नर्गिस", "नसरीन", "नाजिया", "नाजमा", "नाजनीन",
        "निखत", "नुसरत", "परवीन", "राबिया", "राशिदा", "रजिया", "रेहाना", "रेशमा",
        "रिजवाना", "रुबीना", "रुखसाना", "रुखसार", "सबा", "सबीना", "सदफ", "सादिया",
        "शगुफ्ता", "सायमा", "सायरा", "साजिदा", "सकीना", "सलमा", "समीना", "समरीन",
        "शबाना", "शबनम", "शाहीन", "शाहिदा", "शहनाज", "शाइस्ता", "शकीला", "शाजिया",
        "शिफा", "सिदरा", "सुमैया", "तहसीन", "तरन्नुम", "तस्लीम", "उजमा", "यास्मीन",
        "ज़कीया", "जरीना", "जेबा", "जीनत", "ज़ोहरा", "जुबैदा"
    )

    private val CONTEXTUAL_HI_TOKENS: Set<String> = setOf(
        "अली", "बी", "बीबी", "रजा", "रज़ा", "नूर", "सना", "अयान", "अरमान", "अरबाज", "मेवाती"
    )

    // Suffix patterns strongly indicative of Muslim names (e.g., Shahabuddin, Nizamuddin, Fakhruddin)
    private val STRONG_EN_SUFFIXES = listOf("uddin", "udeen", "ullah", "ollah", "unissa", "unnisa", "nisa")
    private val STRONG_HI_SUFFIXES = listOf("उद्दीन", "उल्लाह", "निसा", "न्निसा")

    fun scanStudents(students: List<Student>): MinorityScanSummary {
        val candidates = mutableListOf<MinorityMatchCandidate>()
        var alreadyTagged = 0
        var pendingHigh = 0
        var pendingMedium = 0

        students.forEach { student ->
            val match = evaluateStudent(student)
            if (match != null) {
                candidates.add(match)
                if (match.alreadyTaggedMuslim) {
                    alreadyTagged++
                } else if (match.confidence == MinorityMatchConfidence.HIGH) {
                    pendingHigh++
                } else {
                    pendingMedium++
                }
            }
        }

        // Sort: pending HIGH first, then pending MEDIUM, then already tagged; within each, by class/section/roll/name
        val sorted = candidates.sortedWith(
            compareBy<MinorityMatchCandidate>(
                { if (it.alreadyTaggedMuslim) 2 else if (it.confidence == MinorityMatchConfidence.HIGH) 0 else 1 },
                { StudentDirectoryFilterHelper.gradeRank(it.student.className) },
                { it.student.section.uppercase(Locale.ROOT) },
                { it.student.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE },
                { it.student.name.lowercase(Locale.ROOT) }
            )
        )

        return MinorityScanSummary(
            totalScanned = students.size,
            totalMatches = sorted.size,
            alreadyTaggedCount = alreadyTagged,
            pendingHighConfidenceCount = pendingHigh,
            pendingMediumConfidenceCount = pendingMedium,
            candidates = sorted
        )
    }

    fun evaluateStudent(student: Student): MinorityMatchCandidate? {
        val reasons = mutableListOf<String>()
        var highSignals = 0
        var mediumSignals = 0

        // 1. Direct field check (existing minority fields)
        val alreadyTaggedMuslim = student.isMinorityEffective &&
            student.effectiveMinorityCommunity == MinorityCommunity.MUSLIM
        if (alreadyTaggedMuslim) {
            reasons.add("पहले से मुस्लिम अल्पसंख्यक टैग (Already Tagged)")
            highSignals += 2
        } else if (student.minorityCommunity.lowercase(Locale.ROOT).let {
                it.contains("muslim") || it.contains("islam") || it.contains("मुस्लिम")
            }
        ) {
            reasons.add("समुदाय फ़ील्ड में मुस्लिम दर्ज (Community Field)")
            highSignals += 2
        }

        // 2. Scan Student Name, Father's Name, Mother's Name
        val fieldChecks = listOf(
            "छात्र नाम" to student.name,
            "पिता का नाम" to student.fatherName,
            "माता का नाम" to student.motherName
        )

        val matchedHighTokens = mutableSetOf<String>()
        val matchedContextualTokens = mutableSetOf<String>()
        val fieldsWithSignal = mutableSetOf<String>()

        fieldChecks.forEach { (fieldLabel, rawValue) ->
            if (rawValue.isBlank()) return@forEach
            val tokens = tokenizeBilingual(rawValue)
            tokens.forEach { token ->
                val lower = token.lowercase(Locale.ROOT)
                val cleanDot = lower.trimEnd('.')
                when {
                    // Explicit English high-confidence match
                    cleanDot in HIGH_CONFIDENCE_EN_TOKENS -> {
                        if (matchedHighTokens.add(token)) {
                            reasons.add("$fieldLabel: \"$token\"")
                        }
                        highSignals++
                        fieldsWithSignal.add(fieldLabel)
                    }
                    // Explicit Hindi high-confidence match (handle "मो." prefix specifically)
                    token in HIGH_CONFIDENCE_HI_TOKENS || cleanDot in HIGH_CONFIDENCE_HI_TOKENS -> {
                        if (matchedHighTokens.add(token)) {
                            reasons.add("$fieldLabel: \"$token\"")
                        }
                        highSignals++
                        fieldsWithSignal.add(fieldLabel)
                    }
                    // Compound suffixes like "Shahabuddin", "Abdullah", "Mehrunnisa"
                    cleanDot.length >= 6 && STRONG_EN_SUFFIXES.any { cleanDot.endsWith(it) } -> {
                        if (matchedHighTokens.add(token)) {
                            reasons.add("$fieldLabel: \"$token\"")
                        }
                        highSignals++
                        fieldsWithSignal.add(fieldLabel)
                    }
                    token.length >= 4 && STRONG_HI_SUFFIXES.any { token.endsWith(it) } -> {
                        if (matchedHighTokens.add(token)) {
                            reasons.add("$fieldLabel: \"$token\"")
                        }
                        highSignals++
                        fieldsWithSignal.add(fieldLabel)
                    }
                    // Contextual tokens (like "Ali", "Bi", "Raza", "Ayaan", "Noor")
                    cleanDot in CONTEXTUAL_EN_TOKENS && cleanDot !in AMBIGUOUS_STANDALONE_EN -> {
                        if (matchedContextualTokens.add(token)) {
                            reasons.add("$fieldLabel: \"$token\"")
                        }
                        mediumSignals++
                        fieldsWithSignal.add(fieldLabel)
                    }
                    token in CONTEXTUAL_HI_TOKENS -> {
                        if (matchedContextualTokens.add(token)) {
                            reasons.add("$fieldLabel: \"$token\"")
                        }
                        mediumSignals++
                        fieldsWithSignal.add(fieldLabel)
                    }
                }
            }
        }

        // Strict precision filter: avoid false positives
        if (highSignals == 0 && mediumSignals == 0) return null

        // If only a single contextual token matched across the entire record (e.g., "Ali" alone with no other signal),
        // keep as MEDIUM only if it's a strong contextual name like "Ali"/"Bi"/"Ayaan"/"Arbaaz" or appears in 2+ family fields
        val confidence = when {
            alreadyTaggedMuslim -> MinorityMatchConfidence.HIGH
            highSignals >= 2 || (highSignals >= 1 && (fieldsWithSignal.size >= 2 || mediumSignals >= 1)) ->
                MinorityMatchConfidence.HIGH
            highSignals == 1 -> MinorityMatchConfidence.HIGH
            mediumSignals >= 2 && fieldsWithSignal.size >= 2 -> MinorityMatchConfidence.HIGH
            mediumSignals >= 1 -> MinorityMatchConfidence.MEDIUM
            else -> return null
        }

        return MinorityMatchCandidate(
            student = student,
            confidence = confidence,
            matchReasons = reasons.take(4),
            alreadyTaggedMuslim = alreadyTaggedMuslim,
            recommendedCommunity = MinorityCommunity.MUSLIM
        )
    }

    private fun tokenizeBilingual(raw: String): List<String> {
        val normalized = raw
            .replace("(", " ")
            .replace(")", " ")
            .replace(",", " ")
            .replace("-", " ")
            .replace("/", " ")
            .replace("_", " ")
        return normalized
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .flatMap { part ->
                // Preserve "मो." as token, also split "Md.Irfan" -> ["Md", "Irfan"]
                if (part.contains('.') && part.length > 3 && !part.endsWith('.')) {
                    part.split('.').filter { it.isNotBlank() }
                } else {
                    listOf(part)
                }
            }
    }
}
