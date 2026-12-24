package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.util.Log
import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvQuestionItem
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 100% Free, Zero-Credit, On-Device OCR Engine powered by Google ML Kit Text Recognition
 * (Devanagari for Hindi/Sanskrit/bilingual + Latin for English/Mathematics).
 *
 * - Runs completely locally on the teacher's Android device: NO API key, NO Firebase AI credits,
 *   NO images leave the device.
 * - Includes lightweight client-side preprocessing (downscale, grayscale, contrast boost)
 *   for cleaner recognition on printed MP Board / NCERT question papers.
 * - Parses Hindi/English question numbering (`1.`, `प्र.1`, `प्रश्न 1`, `Q1`, `Q.1`) and probable
 *   marks (`(2)`, `[3 अंक]`, `(5 marks)`, `= 2`) directly into the editable preview table, then
 *   auto-suggests Learning Outcomes offline using `PratibhaParvLoCatalog`.
 */
object OnDeviceOcrScanner {

    private const val TAG = "OnDeviceOcrScanner"
    private const val OCR_MAX_DIMENSION_PX = 1800

    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val devanagariRecognizer by lazy {
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }

    private fun isPrimarilyLatinSubject(subjectName: String): Boolean {
        val s = subjectName.lowercase()
        return s.contains("english") || s.contains("अंग्रे") || s.contains("अंग्रेज")
    }

    /**
     * Preprocesses a bitmap locally for sharper printed-text OCR (resize <= 1800px,
     * grayscale conversion, and mild contrast boost). Always returns a fresh mutable ARGB_8888 bitmap
     * or the original bitmap if preprocessing fails.
     */
    fun preprocessBitmapForOcr(source: Bitmap, maxDimPx: Int = OCR_MAX_DIMENSION_PX): Bitmap {
        return runCatching {
            val w = source.width.coerceAtLeast(1)
            val h = source.height.coerceAtLeast(1)
            val longest = max(w, h)
            val targetW: Int
            val targetH: Int
            if (longest > maxDimPx) {
                val scale = maxDimPx.toFloat() / longest.toFloat()
                targetW = (w * scale).roundToInt().coerceAtLeast(1)
                targetH = (h * scale).roundToInt().coerceAtLeast(1)
            } else {
                targetW = w
                targetH = h
            }
            val scaled = if (targetW != w || targetH != h) {
                Bitmap.createScaledBitmap(source, targetW, targetH, true)
            } else {
                source
            }
            val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)

            // Grayscale + gentle contrast boost (1.28f) + slight brightness shift (-18f)
            val contrast = 1.28f
            val brightness = -18f
            val gray = ColorMatrix().apply { setSaturation(0f) }
            val contrastMatrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, brightness,
                    0f, contrast, 0f, 0f, brightness,
                    0f, 0f, contrast, 0f, brightness,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            gray.postConcat(contrastMatrix)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(gray)
            }
            canvas.drawBitmap(scaled, 0f, 0f, paint)
            if (scaled !== source && !scaled.isRecycled) {
                scaled.recycle()
            }
            output
        }.getOrElse { source }
    }

    /**
     * Scans 1..8 question paper images completely on-device and produces a structured
     * `PratibhaAiPaperAnalysisResult` compatible with the exact same editable review dialog.
     */
    suspend fun scanPaperUris(
        context: Context,
        imageUris: List<Uri>,
        expectedClass: String,
        expectedSubject: String,
        schoolLos: List<PratibhaParvLearningOutcome>,
        onProgress: (String) -> Unit = {}
    ): Result<PratibhaAiPaperAnalysisResult> = withContext(Dispatchers.Default) {
        if (imageUris.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("कृपया प्रश्नपत्र की कम से कम एक स्पष्ट फोटो चुनें या खींचें।")
            )
        }

        val bounded = imageUris.take(PratibhaParvPaperAiAnalyzer.MAX_SCAN_PAGES)
        val preferLatinOnly = isPrimarilyLatinSubject(expectedSubject)
        val combinedPages = mutableListOf<String>()

        try {
            bounded.forEachIndexed { index, uri ->
                onProgress("पृष्ठ ${index + 1}/${bounded.size} पढ़ा जा रहा है (ऑन-डिवाइस OCR)...")
                val decoded = PratibhaParvPaperAiAnalyzer.decodeScaledBitmapForAi(
                    context = context,
                    uri = uri,
                    maxDimensionPx = OCR_MAX_DIMENSION_PX
                ) ?: return@forEachIndexed

                val processed = preprocessBitmapForOcr(decoded)
                try {
                    val inputImage = InputImage.fromBitmap(processed, 0)
                    val recognizedText = if (preferLatinOnly) {
                        recognizeWith(latinRecognizer, inputImage)
                    } else {
                        recognizeWith(devanagariRecognizer, inputImage)
                    }
                    if (recognizedText.isNotBlank()) {
                        combinedPages += recognizedText
                    }
                } finally {
                    if (processed !== decoded && !processed.isRecycled) {
                        processed.recycle()
                    }
                    if (!decoded.isRecycled) {
                        decoded.recycle()
                    }
                }
            }

            val fullText = combinedPages.joinToString("\n\n")
            if (fullText.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "फोटो से कोई स्पष्ट टेक्स्ट नहीं पढ़ा जा सका। कृपया मुद्रित (printed) प्रश्नपत्र की सीधी व अच्छी रोशनी वाली फोटो लें या 'JSON/CSV पेस्ट' टैब उपयोग करें।"
                    )
                )
            }

            onProgress("प्रश्न, अंक एवं ऑफ़लाइन LO सुझाव तैयार किए जा रहे हैं...")
            val parsedQuestions = parseOcrTextToQuestions(
                rawText = fullText,
                className = expectedClass,
                subjectName = expectedSubject,
                schoolLos = schoolLos
            )
            if (parsedQuestions.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "OCR से टेक्स्ट मिला पर प्रश्न क्रमांक पहचाने नहीं जा सके। कृपया स्पष्ट फोटो लें या Gemini चैट JSON/CSV पेस्ट मोड उपयोग करें।"
                    )
                )
            }

            val distinctLos = PratibhaParvPaperAiAnalyzer.extractDistinctLearningOutcomes(
                questions = parsedQuestions,
                className = expectedClass.trim().ifBlank { "6" },
                subjectName = expectedSubject.trim().ifBlank { "विषय" }
            )
            val totalMarks = ((parsedQuestions.sumOf { it.maxMarks }) * 100.0).roundToInt() / 100.0
            val mappedCount = parsedQuestions.count { it.loCode.isNotBlank() }

            Result.success(
                PratibhaAiPaperAnalysisResult(
                    detectedClass = PratibhaParvPaperAiAnalyzer.normalizeClassDigit(expectedClass).ifBlank { expectedClass },
                    detectedSubject = expectedSubject.trim().ifBlank { "विषय" },
                    paperTitle = "ऑन-डिवाइस OCR स्कैन (${bounded.size} पृष्ठ)",
                    totalMarks = totalMarks,
                    analysisSummaryHi = "निःशुल्क ऑन-डिवाइस OCR से ${parsedQuestions.size} प्रश्न निकाले गए • $mappedCount प्रश्न में ऑफ़लाइन LO सुझाया गया। कृपया सहेजने से पहले प्रश्न व अंक जाँच लें।",
                    questions = parsedQuestions,
                    distinctLearningOutcomes = distinctLos,
                    modelUsed = "On-Device ML Kit OCR (0 Credits • Local)"
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "On-device OCR failed", e)
            Result.failure(
                IllegalStateException(
                    "ऑन-डिवाइस OCR असफल रहा: ${e.localizedMessage ?: "अज्ञात त्रुटि"}। कृपया पुनः प्रयास करें या JSON/CSV पेस्ट टैब उपयोग करें।",
                    e
                )
            )
        }
    }

    private suspend fun recognizeWith(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        image: InputImage
    ): String = suspendCancellableCoroutine { cont ->
        recognizer.process(image)
            .addOnSuccessListener { result: Text ->
                if (cont.isActive) {
                    val orderedLines = result.textBlocks
                        .sortedWith(compareBy({ it.boundingBox?.top ?: 0 }, { it.boundingBox?.left ?: 0 }))
                        .flatMap { block ->
                            block.lines
                                .sortedBy { it.boundingBox?.top ?: 0 }
                                .map { it.text }
                        }
                    val joined = if (orderedLines.isNotEmpty()) orderedLines.joinToString("\n") else result.text
                    cont.resume(joined)
                }
            }
            .addOnFailureListener { err ->
                if (cont.isActive) {
                    cont.resumeWithException(err)
                }
            }
    }

    /**
     * Pure deterministic question & marks parser for printed Hindi/English MP Board & NCERT papers.
     * Supports Devanagari digits (`०-९`), prefixes (`प्र.1`, `प्रश्न 1`, `Q1`, `Q. 1`, `1.`),
     * and marks annotations (`(2)`, `[3 अंक]`, `(5 marks)`, `= 2`).
     */
    fun parseOcrTextToQuestions(
        rawText: String,
        className: String,
        subjectName: String,
        schoolLos: List<PratibhaParvLearningOutcome> = emptyList()
    ): List<PratibhaParvQuestionItem> {
        val normalized = normalizeDevanagariDigits(rawText)
        val lines = normalized
            .lineSequence()
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.length >= 2 }
            .toList()

        // Match question starts: "प्र.1", "प्र 1", "प्रश्न 1", "प्रश्न-1", "Q1.", "Q.1", "Que 1", "1.", "1)"
        val questionStartRegex = Regex(
            """^(?:(?:प्र\.?|प्रश्न|q\.?|que\.?|ques\.?)\s*[-:]?\s*(\d{1,2})\s*[.):\-–]?|(\d{1,2})\s*[.)])\s*(.*)$""",
            RegexOption.IGNORE_CASE
        )

        val buckets = mutableListOf<Pair<Int, StringBuilder>>()
        for (line in lines) {
            if (isBoilerplateHeaderLine(line)) continue
            val m = questionStartRegex.find(line)
            if (m != null) {
                val qNumStr = m.groupValues[1].ifBlank { m.groupValues[2] }
                val qNum = qNumStr.toIntOrNull()
                val rest = m.groupValues[3].trim()
                if (qNum != null && qNum in 1..60) {
                    val lastNum = buckets.lastOrNull()?.first ?: 0
                    // Avoid mistaking option labels like "1)" inside a question if qNum jumps wildly backward
                    val looksLikeSequentialStart = buckets.isEmpty() ||
                        qNum == lastNum + 1 ||
                        (qNum > lastNum && qNum <= lastNum + 5) ||
                        line.startsWith("प्र") ||
                        line.startsWith("Q", ignoreCase = true)
                    if (looksLikeSequentialStart) {
                        buckets += qNum to StringBuilder(rest)
                        continue
                    }
                }
            }
            if (buckets.isNotEmpty()) {
                val cur = buckets.last().second
                if (cur.length < 360) {
                    if (cur.isNotEmpty()) cur.append(' ')
                    cur.append(line)
                }
            }
        }

        // Fallback if no question prefixes matched: split meaningful lines as Q1, Q2...
        if (buckets.isEmpty()) {
            val fallbackLines = lines.filter { !isBoilerplateHeaderLine(it) && it.length >= 6 }.take(30)
            fallbackLines.forEachIndexed { idx, line ->
                buckets += (idx + 1) to StringBuilder(line)
            }
        }

        val items = buckets.mapNotNull { (qNum, sb) ->
            val rawQuestion = sb.toString().trim()
            if (rawQuestion.isBlank()) return@mapNotNull null
            val detectedMarks = extractMarksFromQuestionText(rawQuestion)
            val cleanedText = stripTrailingMarksTag(rawQuestion).take(240)
            val marks = detectedMarks ?: defaultMarksForQuestion(qNum)
            val qType = inferQuestionType(cleanedText, marks)
            PratibhaParvQuestionItem(
                questionNumber = qNum,
                maxMarks = marks,
                questionText = cleanedText,
                questionType = qType,
                chapterOrTopic = ""
            )
        }

        val deduped = items
            .groupBy { it.questionNumber }
            .values
            .map { group -> group.maxBy { it.questionText.length } }
            .sortedBy { it.questionNumber }

        return PratibhaParvLoCatalog.autoSuggestLosForQuestions(
            questions = deduped,
            className = className,
            subjectName = subjectName,
            schoolLos = schoolLos
        )
    }

    internal fun normalizeDevanagariDigits(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            sb.append(
                when (ch) {
                    '०' -> '0'
                    '१' -> '1'
                    '२' -> '2'
                    '३' -> '3'
                    '४' -> '4'
                    '५' -> '5'
                    '६' -> '6'
                    '७' -> '7'
                    '८' -> '8'
                    '९' -> '9'
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    internal fun extractMarksFromQuestionText(text: String): Double? {
        val patterns = listOf(
            Regex("""[\[(]\s*(\d{1,2}(?:\.\d)?)\s*(?:अंक|marks?|mark|m)\s*[\])]""", RegexOption.IGNORE_CASE),
            Regex("""(\d{1,2}(?:\.\d)?)\s*(?:अंक|marks?|mark)\s*$""", RegexOption.IGNORE_CASE),
            Regex("""=\s*(\d{1,2}(?:\.\d)?)\s*(?:अंक|marks?|m)?\s*$""", RegexOption.IGNORE_CASE),
            Regex("""[\[(]\s*(\d{1,2}(?:\.\d)?)\s*[\])]\s*$""")
        )
        for (rx in patterns) {
            val match = rx.find(text)
            if (match != null) {
                val value = match.groupValues[1].toDoubleOrNull()
                if (value != null && value in 0.5..20.0) return value
            }
        }
        return null
    }

    private fun stripTrailingMarksTag(text: String): String {
        return text
            .replace(Regex("""\s*[\[(]\s*\d{1,2}(?:\.\d)?\s*(?:अंक|marks?|mark|m)?\s*[\])]\s*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*=\s*\d{1,2}(?:\.\d)?\s*(?:अंक|marks?|m)?\s*$""", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    private fun inferQuestionType(text: String, marks: Double): String {
        val lower = text.lowercase()
        return when {
            lower.contains("सही विकल्प") || lower.contains("(a)") || lower.contains("(क)") || lower.contains("choose the correct") ->
                "बहुविकल्पीय (MCQ)"
            lower.contains("रिक्त स्थान") || lower.contains("fill in the blank") || lower.contains("____") ->
                "रिक्त स्थान (Fill-in-Blank)"
            lower.contains("सही जोड़ी") || lower.contains("match the") || lower.contains("मिलान") ->
                "सही मिलान (Matching)"
            lower.contains("सत्य") || lower.contains("असत्य") || lower.contains("true") || lower.contains("false") ->
                "सत्य/असत्य (True/False)"
            marks <= 1.0 -> "बहुविकल्पीय (MCQ)"
            marks <= 2.0 -> "अति लघु उत्तरीय (VSA)"
            marks <= 3.5 -> "लघु उत्तरीय (SA)"
            else -> "दीर्घ उत्तरीय (LA)"
        }
    }

    private fun isBoilerplateHeaderLine(line: String): Boolean {
        val lower = line.lowercase()
        if (line.length > 90) return false
        val headerHits = listOf(
            "राज्य शिक्षा केंद्र", "प्रतिभा पर्व", "अर्धवार्षिक", "पूर्णांक", "समय :", "समय:",
            "time :", "roll no", "अनुक्रमांक", "विद्यार्थी का नाम", "शाला का नाम", "udise",
            "निर्देश:", "instructions:", "max marks", "सभी प्रश्न अनिवार्य", "page "
        )
        return headerHits.any { lower.contains(it) }
    }

    private fun defaultMarksForQuestion(qNum: Int): Double = when (qNum) {
        in 1..10 -> 1.0
        in 11..16 -> 2.0
        in 17..22 -> 3.0
        else -> 5.0
    }
}
