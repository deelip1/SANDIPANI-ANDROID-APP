package com.example.util

import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvQuestionItem
import org.json.JSONArray
import org.json.JSONObject

data class BlueprintValidationSummary(
    val totalQuestions: Int,
    val totalMarks: Double,
    val expectedMarks: Double,
    val missingLoCount: Int
) {
    val hasMarksMismatch: Boolean
        get() = kotlin.math.abs(totalMarks - expectedMarks) > 0.01 && expectedMarks > 0.0
}

/**
 * Pure non-AI blueprint importer for Pratibha Parv question papers & Learning Outcomes (CSV / JSON).
 * Lets teachers and admins paste Gemini Chat JSON/CSV output or upload pre-prepared files with zero AI tokens.
 */
object PratibhaParvBlueprintImporter {

    fun buildGeminiExtractionPrompt(
        className: String,
        subjectName: String,
        expectedMarks: Int = 60
    ): String {
        val cleanClass = className.trim().ifBlank { "6–8" }
        val cleanSub = subjectName.trim().ifBlank { "Subject" }
        return """
            मैंने MP Board / NCERT कक्षा $cleanClass विषय $cleanSub (पूर्णांक: $expectedMarks) के प्रश्नपत्र की फोटो संलग्न की है।
            कृपया सभी प्रश्नों को पढ़कर केवल एक साफ़ CSV या JSON तालिका में निम्न कॉलम लौटाएँ (बिना अतिरिक्त टेक्स्ट के):
            questionNo, maxMarks, questionText, questionType, chapter, loCode, loDescriptionHi, loDescriptionEn

            नियम:
            1. questionNo क्रमशः 1, 2, 3... रखें और प्रश्नपत्र पर छपे अंक (maxMarks) सही रखें।
            2. questionType इनमें से चुनें: बहुविकल्पीय (MCQ), रिक्त स्थान (Fill-in-Blank), अति लघु उत्तरीय (VSA), लघु उत्तरीय (SA), दीर्घ उत्तरीय (LA)।
            3. NCERT / RSK MP के उपयुक्त loCode और हिंदी (loDescriptionHi) + English (loDescriptionEn) विवरण लिखें। यदि कोई LO निश्चित न हो तो loCode खाली छोड़ दें।
            4. कृपया केवल छात्र-रहित प्रश्नपत्र से जानकारी निकालें और कुल पूर्णांक जांचें।
        """.trimIndent()
    }

    fun validateBlueprintSummary(
        questions: List<PratibhaParvQuestionItem>,
        expectedTotalMarks: Double = 60.0
    ): BlueprintValidationSummary {
        val total = ((questions.sumOf { it.maxMarks }) * 100.0).toInt() / 100.0
        val missingLos = questions.count { it.loCode.isBlank() }
        return BlueprintValidationSummary(
            totalQuestions = questions.size,
            totalMarks = total,
            expectedMarks = expectedTotalMarks,
            missingLoCount = missingLos
        )
    }

    fun stripCodeFences(raw: String): String {
        val trimmed = raw.trim()
        val fenceRegex = Regex("""^```(?:json|csv|txt|text)?\s*\r?\n([\s\S]*?)\r?\n?```$""", RegexOption.IGNORE_CASE)
        fenceRegex.find(trimmed)?.let { return it.groupValues[1].trim() }
        // Handle prose before/after a fenced JSON/CSV block from Gemini Chat
        val embeddedFence = Regex("""```(?:json|csv|txt|text)?\s*\r?\n([\s\S]*?)\r?\n?```""", RegexOption.IGNORE_CASE)
        embeddedFence.find(trimmed)?.let { return it.groupValues[1].trim() }
        return trimmed
    }

    fun parseCsvOrJson(
        rawContent: String,
        fallbackClass: String,
        fallbackSubject: String,
        sourceLabel: String = "CSV/JSON Import"
    ): Result<PratibhaAiPaperAnalysisResult> = runCatching {
        val cleaned = stripCodeFences(rawContent.removePrefix("\uFEFF").trim())
        require(cleaned.isNotEmpty()) { "फ़ाइल या पेस्ट किया गया टेक्स्ट रिक्त है।" }

        val result = if (cleaned.startsWith("{") || cleaned.startsWith("[")) {
            parseJson(cleaned, fallbackClass, fallbackSubject, sourceLabel)
        } else {
            parseCsv(cleaned, fallbackClass, fallbackSubject, sourceLabel)
        }
        require(result.questions.isNotEmpty()) {
            "कोई मान्य प्रश्न/LO पंक्ति नहीं मिली। कृपया सही CSV या JSON प्रारूप उपयोग करें।"
        }
        result
    }

    private fun parseJson(
        raw: String,
        fallbackClass: String,
        fallbackSubject: String,
        sourceLabel: String
    ): PratibhaAiPaperAnalysisResult {
        val questionsArray: JSONArray
        var detectedClass = fallbackClass.trim().ifBlank { "6" }
        var detectedSubject = fallbackSubject.trim().ifBlank { "गणित (Mathematics)" }
        var paperTitle = "प्रतिभा पर्व ($sourceLabel)"

        if (raw.startsWith("[")) {
            questionsArray = JSONArray(raw)
        } else {
            val root = JSONObject(raw)
            detectedClass = root.optString("detectedClass", "").ifBlank {
                root.optString("className", "").ifBlank { detectedClass }
            }
            detectedSubject = root.optString("detectedSubject", "").ifBlank {
                root.optString("subjectName", "").ifBlank { detectedSubject }
            }
            paperTitle = root.optString("paperTitle", paperTitle).ifBlank { paperTitle }
            questionsArray = root.optJSONArray("questions")
                ?: throw IllegalArgumentException("JSON में 'questions' सूची उपलब्ध नहीं है।")
        }

        val items = mutableListOf<PratibhaParvQuestionItem>()
        for (i in 0 until questionsArray.length()) {
            val obj = questionsArray.optJSONObject(i) ?: continue
            val qNumRaw = obj.optInt("questionNumber", -1).takeIf { it > 0 }
                ?: obj.optInt("questionNo", -1).takeIf { it > 0 }
                ?: obj.optInt("qNo", -1).takeIf { it > 0 }
                ?: (i + 1)
            val qNum = qNumRaw.coerceIn(1, 60)
            val maxMarks = obj.optDouble("maxMarks", 1.0).let { if (it.isNaN() || it <= 0.0) 1.0 else it.coerceAtMost(50.0) }
            val loCode = PratibhaParvPaperAiAnalyzer.normalizeLoCode(
                obj.optString("loCode", obj.optString("lo_code", ""))
            )
            items += PratibhaParvQuestionItem(
                questionNumber = qNum,
                maxMarks = maxMarks,
                questionText = obj.optString("questionText", obj.optString("question", "")).trim().take(240),
                questionType = obj.optString("questionType", obj.optString("type", "")).trim().take(80),
                chapterOrTopic = obj.optString("chapterOrTopic", obj.optString("chapter", obj.optString("topic", ""))).trim().take(120),
                loCode = loCode,
                loDescriptionHi = obj.optString("loDescriptionHi", obj.optString("loHi", "")).trim().take(400),
                loDescriptionEn = obj.optString("loDescriptionEn", obj.optString("loEn", "")).trim().take(400)
            )
        }

        val deduped = items.distinctBy { it.questionNumber }.sortedBy { it.questionNumber }
        val distinctLos = PratibhaParvPaperAiAnalyzer.extractDistinctLearningOutcomes(
            questions = deduped,
            className = detectedClass,
            subjectName = detectedSubject
        )
        return PratibhaAiPaperAnalysisResult(
            detectedClass = detectedClass,
            detectedSubject = detectedSubject,
            paperTitle = paperTitle,
            totalMarks = deduped.sumOf { it.maxMarks },
            analysisSummaryHi = "गैर-AI $sourceLabel से ${deduped.size} प्रश्न व ${distinctLos.size} अद्वितीय LO लोड किए गए।",
            questions = deduped,
            distinctLearningOutcomes = distinctLos,
            modelUsed = "JSON Import (0 AI Credits)"
        )
    }

    private fun parseCsv(
        raw: String,
        fallbackClass: String,
        fallbackSubject: String,
        sourceLabel: String
    ): PratibhaAiPaperAnalysisResult {
        val lines = raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        require(lines.isNotEmpty()) { "CSV फ़ाइल रिक्त है।" }

        val firstCols = splitCsvLine(lines.first()).map { it.trim().lowercase() }
        val hasHeader = firstCols.any {
            it in setOf(
                "questionnumber", "question_number", "questionno", "question_no",
                "qno", "q_no", "maxmarks", "max_marks", "marks", "locode", "lo_code", "lo"
            )
        }

        val headerIndex = if (hasHeader) {
            firstCols.withIndex().associate { (idx, name) -> name to idx }
        } else {
            emptyMap()
        }
        val dataLines = if (hasHeader) lines.drop(1) else lines

        fun col(cols: List<String>, aliases: List<String>, fallbackIdx: Int): String {
            if (hasHeader) {
                for (alias in aliases) {
                    val idx = headerIndex[alias]
                    if (idx != null && idx < cols.size) return cols[idx].trim()
                }
                return ""
            }
            return cols.getOrNull(fallbackIdx)?.trim().orEmpty()
        }

        val items = mutableListOf<PratibhaParvQuestionItem>()
        dataLines.forEachIndexed { rowIdx, line ->
            val cols = splitCsvLine(line)
            if (cols.isEmpty() || cols.all { it.isBlank() }) return@forEachIndexed
            val qNumRaw = col(cols, listOf("questionnumber", "question_number", "questionno", "question_no", "qno", "q_no", "q"), 0)
            val qNum = qNumRaw.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 60) ?: (rowIdx + 1)
            val maxRaw = col(cols, listOf("maxmarks", "max_marks", "marks"), 1)
            val maxMarks = maxRaw.toDoubleOrNull()?.let { if (it <= 0.0) 1.0 else it.coerceAtMost(50.0) } ?: 1.0
            val qText = col(cols, listOf("questiontext", "question_text", "question"), 2)
            val qType = col(cols, listOf("questiontype", "question_type", "type"), 3)
            val topic = col(cols, listOf("chapterortopic", "chapter_or_topic", "chapter", "topic"), 4)
            val loCodeRaw = col(cols, listOf("locode", "lo_code", "lo"), 5)
            val loHi = col(cols, listOf("lodescriptionhi", "lo_description_hi", "lohi", "lo_hi", "description_hi"), 6)
            val loEn = col(cols, listOf("lodescriptionen", "lo_description_en", "loen", "lo_en", "description_en"), 7)

            items += PratibhaParvQuestionItem(
                questionNumber = qNum,
                maxMarks = maxMarks,
                questionText = qText.take(240),
                questionType = qType.take(80),
                chapterOrTopic = topic.take(120),
                loCode = PratibhaParvPaperAiAnalyzer.normalizeLoCode(loCodeRaw),
                loDescriptionHi = loHi.take(400),
                loDescriptionEn = loEn.take(400)
            )
        }

        val deduped = items.distinctBy { it.questionNumber }.sortedBy { it.questionNumber }
        val cleanClass = fallbackClass.trim().ifBlank { "6" }
        val cleanSubject = fallbackSubject.trim().ifBlank { "गणित (Mathematics)" }
        val distinctLos: List<PratibhaParvLearningOutcome> =
            PratibhaParvPaperAiAnalyzer.extractDistinctLearningOutcomes(deduped, cleanClass, cleanSubject)

        return PratibhaAiPaperAnalysisResult(
            detectedClass = cleanClass,
            detectedSubject = cleanSubject,
            paperTitle = "प्रतिभा पर्व ($sourceLabel)",
            totalMarks = deduped.sumOf { it.maxMarks },
            analysisSummaryHi = "गैर-AI CSV इम्पोर्ट से ${deduped.size} प्रश्न व ${distinctLos.size} अद्वितीय LO लोड किए गए।",
            questions = deduped,
            distinctLearningOutcomes = distinctLos,
            modelUsed = "CSV Import (0 AI Credits)"
        )
    }

    internal fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    result += cur.toString()
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        result += cur.toString()
        return result
    }
}
