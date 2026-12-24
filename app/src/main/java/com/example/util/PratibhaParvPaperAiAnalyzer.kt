package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.auth.AiDiagnosticCode
import com.example.auth.AppCheckTokenHelper
import com.example.data.model.PRATIBHA_PARV_CLASSES
import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvQuestionItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Structured result returned by Gemini Vision after analyzing photographed
 * Government MP Board / RSK MP / NCERT Pratibha Parv examination paper page(s).
 */
data class PratibhaAiPaperAnalysisResult(
    val detectedClass: String,
    val detectedSubject: String,
    val paperTitle: String,
    val totalMarks: Double,
    val analysisSummaryHi: String,
    val questions: List<PratibhaParvQuestionItem>,
    val distinctLearningOutcomes: List<PratibhaParvLearningOutcome>,
    val modelUsed: String
)

/**
 * UI state for the Pratibha Parv AI Exam Paper Photo Scanner & Auto-Analyzer.
 */
sealed interface PratibhaPaperAiUiState {
    data object Idle : PratibhaPaperAiUiState
    data class Analyzing(
        val pageCount: Int,
        val statusHint: String
    ) : PratibhaPaperAiUiState

    data class Success(
        val result: PratibhaAiPaperAnalysisResult
    ) : PratibhaPaperAiUiState

    data class Error(
        val message: String,
        val diagnosticCode: AiDiagnosticCode? = null,
        val autoTimeEnabled: Boolean = true
    ) : PratibhaPaperAiUiState
}

class PratibhaPaperAiAnalysisException(
    message: String,
    val diagnosticCode: AiDiagnosticCode,
    val autoTimeEnabled: Boolean,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

/**
 * Multimodal Gemini AI Exam Paper Analyzer powered by Firebase AI Logic (`Firebase.ai`) and App Check.
 *
 * Designed specifically for Madhya Pradesh Government Schools & Sandipani Vidyalayas
 * (MP Board / Rajya Shiksha Kendra RSK MP / NCERT Class 6–8 and Class 3–8 Pratibha Parv papers).
 *
 * - Primary model: `gemini-4-hydrogen` with `ThinkingLevel.LOW` (25s timeout)
 * - Automatic failover: `gemini-3.5-flash-lite` with `ThinkingLevel.MINIMAL` (35s timeout)
 *   only on transient timeout / quota / 429 / 503 / 504 failures.
 * - Uses strict structured JSON output (`responseSchema` + `responseMimeType = "application/json"`).
 * - Never fabricates mock questions or LOs when the image is unreadable or a network error occurs.
 */
object PratibhaParvPaperAiAnalyzer {

    private const val TAG = "PratibhaPaperAi"
    const val PRIMARY_MODEL = "gemini-4-hydrogen"
    const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L
    const val MAX_SCAN_PAGES = 8

    private val examPaperSystemInstruction = content {
        text(
            """
            You are an expert Madhya Pradesh Government School (MP Board / Rajya Shiksha Kendra RSK MP) and NCERT elementary curriculum analyst specializing in Pratibha Parv (प्रतिभा पर्व – अर्धवार्षिक मूल्यांकन) for Classes 6 to 8 (and Classes 3 to 8).

            Your task is to carefully read the photographed examination paper page(s) and extract EVERY visible question along with its official NCERT / MP Board Learning Outcome (LO) code and bilingual descriptions (Hindi + English).

            Strict rules:
            1. Read the actual printed/written text in the image(s) accurately (supports Hindi Devanagari, English, Sanskrit, Mathematics formulas, and bilingual papers).
            2. Extract questions in ascending numerical order (Q1, Q2, Q3, ...). Preserve the exact printed question number and marks shown on the paper or in its section header (for MP Pratibha Parv 60-mark papers, typical pattern is Q1-Q10 = 1 mark MCQ/fill-in-blank, Q11-Q16 = 2 marks very short answer, Q17-Q22 = 3 marks short answer, Q23-Q26 = 5 marks long answer — use the paper's actual printed marks whenever visible).
            3. Map every question to the most accurate official NCERT Elementary Stage Learning Outcome code for that class and subject:
               - Mathematics: M601..M621 (Class 6), M701..M721 (Class 7), M801..M820 (Class 8), M301..M516 (Classes 3–5)
               - Science: SCI601..SCI614 (Class 6), SCI701..SCI715 (Class 7), SCI801..SCI815 (Class 8)
               - Hindi: H601..H614 (Class 6), H701..H714 (Class 7), H801..H814 (Class 8), H301..H512 (Classes 3–5)
               - English: E601..E616 (Class 6), E701..E716 (Class 7), E801..E816 (Class 8), E301..E514 (Classes 3–5)
               - Social Science: SST601..SST614 (Class 6), SST701..SST714 (Class 7), SST801..SST814 (Class 8)
               - Sanskrit: SKT601..SKT610 (Class 6), SKT701..SKT710 (Class 7), SKT801..SKT810 (Class 8)
               - EVS (Classes 3–5): EVS301..EVS515
            4. For each question provide:
               - questionNumber (integer)
               - maxMarks (number)
               - questionText (concise, faithful question text/summary in the paper's language, up to 240 characters)
               - questionType (one of: "बहुविकल्पीय (MCQ)", "रिक्त स्थान (Fill-in-Blank)", "अति लघु उत्तरीय (VSA)", "लघु उत्तरीय (SA)", "दीर्घ उत्तरीय (LA)", "सही मिलान (Matching)", "सत्य/असत्य (True/False)")
               - chapterOrTopic (NCERT chapter / concept name in Hindi or bilingual)
               - loCode (official NCERT/MP Board code, e.g. M704, SCI806, H602)
               - loDescriptionHi (clear, authentic Hindi Devanagari description of the learning outcome)
               - loDescriptionEn (clear English NCERT learning outcome description)
            5. If multiple questions assess the exact same competency/LO, reuse the exact same loCode and descriptions so LO analytics group cleanly.
            6. NEVER invent or hallucinate questions if the photo is blurry, blank, or not an exam paper. In that case return an empty questions array and explain clearly in analysisSummaryHi what went wrong so the teacher can retake a clearer photo.
            """.trimIndent()
        )
    }

    private val examPaperResponseSchema = Schema.obj(
        mapOf(
            "detectedClass" to Schema.string(description = "Detected class digit from 3 to 8, e.g. '6', '7', or '8'"),
            "detectedSubject" to Schema.string(description = "Detected subject name in Hindi/English, e.g. 'गणित (Mathematics)' or 'विज्ञान (Science)'"),
            "paperTitle" to Schema.string(description = "Title printed on the exam paper, e.g. 'प्रतिभा पर्व मूल्यांकन (अर्धवार्षिक परीक्षा) 2026'"),
            "analysisSummaryHi" to Schema.string(description = "Short 1-2 sentence Hindi summary of the paper analysis, detected chapters, or photo readability issues"),
            "questions" to Schema.array(
                items = Schema.obj(
                    mapOf(
                        "questionNumber" to Schema.integer(description = "Printed question number starting from 1"),
                        "maxMarks" to Schema.double(description = "Maximum marks allocated to this question"),
                        "questionText" to Schema.string(description = "Concise faithful question text extracted from the paper"),
                        "questionType" to Schema.string(description = "Question format such as बहुविकल्पीय (MCQ), अति लघु उत्तरीय (VSA), लघु उत्तरीय (SA), दीर्घ उत्तरीय (LA)"),
                        "chapterOrTopic" to Schema.string(description = "NCERT MP Board chapter or core topic tested by this question"),
                        "loCode" to Schema.string(description = "Official NCERT / RSK MP Learning Outcome code such as M601, SCI705, H803, SST608"),
                        "loDescriptionHi" to Schema.string(description = "Learning outcome description in clear Devanagari Hindi"),
                        "loDescriptionEn" to Schema.string(description = "Learning outcome description in clear English")
                    )
                ),
                description = "All extracted questions from the exam paper pages in numerical order"
            )
        )
    )

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            systemInstruction = examPaperSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = examPaperResponseSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            systemInstruction = examPaperSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = examPaperResponseSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    /**
     * Decodes and downscales a camera/gallery URI into an upright RGB Bitmap suitable for Gemini Vision
     * while staying well below the 20 MB inline payload limit even across 8 pages.
     */
    suspend fun decodeScaledBitmapForAi(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 1400
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width.coerceAtLeast(1)
                    val h = info.size.height.coerceAtLeast(1)
                    val longest = max(w, h)
                    if (longest > maxDimensionPx) {
                        val scale = maxDimensionPx.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val longest = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sample = 1
                while (longest / sample > maxDimensionPx) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
            }
        }.onFailure { err ->
            Log.e(TAG, "Failed to decode exam paper photo URI: $uri", err)
        }.getOrNull()
    }

    /**
     * Re-encodes a bitmap via JPEG within a per-page byte budget (~1.1 MB max) so up to 8 exam pages
     * stay well inside Firebase AI Logic payload limits while keeping Devanagari text crisp.
     */
    suspend fun compressBitmapForPayloadBudget(
        bitmap: Bitmap,
        maxBytes: Int = 1_100_000
    ): Bitmap = withContext(Dispatchers.IO) {
        runCatching {
            val out = ByteArrayOutputStream()
            var quality = 84
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            while (out.size() > maxBytes && quality > 52) {
                out.reset()
                quality -= 10
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
            val bytes = out.toByteArray()
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: bitmap
        }.getOrDefault(bitmap)
    }

    /**
     * Analyzes 1..8 photographed exam paper pages using Firebase AI Logic (`Firebase.ai`)
     * with App Check token pre-fetch + single refresh retry and streaming failover.
     */
    suspend fun analyzeExamPaperBitmaps(
        bitmaps: List<Bitmap>,
        expectedClass: String,
        expectedSubject: String,
        context: Context? = null,
        onStatusUpdate: (String) -> Unit = {}
    ): Result<PratibhaAiPaperAnalysisResult> {
        if (bitmaps.isEmpty()) {
            return Result.failure(IllegalArgumentException("कृपया प्रश्नपत्र की कम से कम एक स्पष्ट फोटो चुनें या खींचें।"))
        }

        val boundedBitmaps = bitmaps.take(MAX_SCAN_PAGES)
        val perPageBudget = if (boundedBitmaps.size >= 5) 650_000 else 900_000
        val preparedBitmaps = boundedBitmaps.map { bmp ->
            compressBitmapForPayloadBudget(bmp, perPageBudget)
        }
        val rawPromptText = buildString {
            append("Analyze these ${preparedBitmaps.size} page(s) of a Madhya Pradesh Government School (MP Board / RSK MP / NCERT) Pratibha Parv examination paper.\n")
            if (expectedClass.isNotBlank()) {
                append("Selected Exam Context — Class: Class $expectedClass")
                if (expectedSubject.isNotBlank()) append(", Subject: $expectedSubject")
                append(". (Verify from the printed paper header; if the paper clearly belongs to another class/subject, report what is printed on the paper.)\n")
            }
            append("Extract every visible question in order, its maximum marks, concise question text, question type, NCERT chapter/topic, official NCERT/MP Board Learning Outcome code (loCode), and both Hindi (loDescriptionHi) and English (loDescriptionEn) descriptions.")
        }
        val safePromptText = AiPrivacyGuard.sanitizePrompt(rawPromptText).sanitizedText

        val prompt = content {
            preparedBitmaps.forEach { bmp ->
                image(bmp)
            }
            text(safePromptText)
        }

        return try {
            onStatusUpdate("App Check सुरक्षा सत्यापन एवं AI विश्लेषण जारी है (${preparedBitmaps.size} पृष्ठ)...")
            val (rawJson, modelUsed) = AppCheckTokenHelper.runWithAppCheckRefreshRetry(
                context = context,
                onRetryRefreshNotice = {
                    onStatusUpdate("App Check टोकन रीफ़्रेश कर पुनः प्रयास किया जा रहा है...")
                }
            ) {
                generateWithFailover(prompt, onStatusUpdate)
            }
            val parsed = parseAnalysisJson(
                rawJson = rawJson,
                fallbackClass = expectedClass,
                fallbackSubject = expectedSubject,
                modelUsed = modelUsed
            )
            if (parsed.questions.isEmpty()) {
                val hint = parsed.analysisSummaryHi.ifBlank {
                    "फोटो से कोई स्पष्ट प्रश्न नहीं पढ़ा जा सका। कृपया अच्छी रोशनी में प्रश्नपत्र की सीधी व स्पष्ट फोटो खींचें।"
                }
                Result.failure(IllegalStateException(hint))
            } else {
                Result.success(parsed)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "AI exam paper analysis failed", e)
            val code = AppCheckTokenHelper.classifyDiagnosticCode(e, context)
            val autoTime = AppCheckTokenHelper.isAutoTimeEnabled(context)
            Result.failure(
                PratibhaPaperAiAnalysisException(
                    message = friendlyErrorMessage(e, code, autoTime),
                    diagnosticCode = code,
                    autoTimeEnabled = autoTime,
                    cause = e
                )
            )
        }
    }

    private suspend fun generateWithFailover(
        prompt: com.google.firebase.ai.type.Content,
        onStatusUpdate: (String) -> Unit
    ): Pair<String, String> {
        suspend fun streamFrom(model: GenerativeModel, timeoutMs: Long): String {
            return withTimeout(timeoutMs) {
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString()
            }
        }

        return try {
            val text = streamFrom(primaryModel, PRIMARY_TIMEOUT_MS)
            if (text.isBlank()) throw IllegalStateException("AI से रिक्त उत्तर प्राप्त हुआ।")
            text to PRIMARY_MODEL
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model $PRIMARY_MODEL timed out; failing over to $FALLBACK_MODEL")
                onStatusUpdate("प्राथमिक मॉडल व्यस्त है — त्वरित बैकअप AI से विश्लेषण जारी है...")
                val fallbackText = streamFrom(fallbackModel, FALLBACK_TIMEOUT_MS)
                if (fallbackText.isBlank()) throw IllegalStateException("AI से रिक्त उत्तर प्राप्त हुआ।")
                fallbackText to FALLBACK_MODEL
            } else {
                throw ce
            }
        } catch (e: Exception) {
            if (isTransientFailoverEligible(e)) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model $PRIMARY_MODEL hit transient error (${e.javaClass.simpleName}); failing over to $FALLBACK_MODEL")
                onStatusUpdate("क्लाउड AI पर लोड अधिक है — वैकल्पिक मॉडल से विश्लेषण हो रहा है...")
                val fallbackText = streamFrom(fallbackModel, FALLBACK_TIMEOUT_MS)
                if (fallbackText.isBlank()) throw IllegalStateException("AI से रिक्त उत्तर प्राप्त हुआ।")
                fallbackText to FALLBACK_MODEL
            } else {
                throw e
            }
        }
    }

    private fun isTransientFailoverEligible(error: Throwable): Boolean {
        if (AppCheckTokenHelper.isBillingCreditsDepleted(error)) return false
        if (error is QuotaExceededException) return false
        val rawMsg = error.message.orEmpty().lowercase()
        if ("app check" in rawMsg || "appcheck" in rawMsg || "429" in rawMsg ||
            "resource_exhausted" in rawMsg || "quota" in rawMsg || "rate limit" in rawMsg ||
            Regex("\\b(?:400|401|402|403)\\b").containsMatchIn(rawMsg)
        ) {
            return false
        }
        if (error is RequestTimeoutException) return true
        if (error is ServerException) {
            return rawMsg.contains("503") || rawMsg.contains("504") ||
                rawMsg.contains("unavailable") || rawMsg.contains("overloaded") || rawMsg.contains("high demand")
        }
        return false
    }

    private fun friendlyErrorMessage(
        e: Throwable,
        code: AiDiagnosticCode = AiDiagnosticCode.ERR_UNKNOWN,
        autoTimeEnabled: Boolean = true
    ): String {
        val raw = e.message.orEmpty()
        return when {
            code == AiDiagnosticCode.ERR_AI_CREDITS_DEPLETED || AppCheckTokenHelper.isBillingCreditsDepleted(e) ->
                AiDiagnosticCode.ERR_AI_CREDITS_DEPLETED.userGuidanceHi
            e is TimeoutCancellationException || e is RequestTimeoutException ->
                AiDiagnosticCode.ERR_NETWORK_TIMEOUT.userGuidanceHi
            e is QuotaExceededException || code == AiDiagnosticCode.ERR_AI_RATE_LIMIT ->
                AiDiagnosticCode.ERR_AI_RATE_LIMIT.userGuidanceHi
            code == AiDiagnosticCode.ERR_OFFLINE ->
                AiDiagnosticCode.ERR_OFFLINE.userGuidanceHi
            code == AiDiagnosticCode.ERR_APPCHECK_CLOCK_SKEW ||
                code == AiDiagnosticCode.ERR_APPCHECK_TOKEN_EXPIRED ||
                code == AiDiagnosticCode.ERR_APPCHECK_UNREGISTERED_APK ->
                buildString {
                    append(code.userGuidanceHi)
                    if (!autoTimeEnabled) {
                        append(" (Device Auto-Time: OFF)")
                    }
                }
            code == AiDiagnosticCode.ERR_API_KEY_BLOCKED ->
                AiDiagnosticCode.ERR_API_KEY_BLOCKED.userGuidanceHi
            raw.isNotBlank() -> raw
            else -> AiDiagnosticCode.ERR_UNKNOWN.userGuidanceHi
        }
    }

    /**
     * Pure deterministic JSON parser & sanitizer for Gemini structured output.
     * Directly parses clean JSON via `org.json.JSONObject` (zero regex fence-stripping),
     * normalizes MP Board / NCERT LO codes, deduplicates questions and Learning Outcomes,
     * and preserves all fields for 1-tap auto-fill into Pratibha Parv exams & LO master.
     */
    fun parseAnalysisJson(
        rawJson: String,
        fallbackClass: String,
        fallbackSubject: String,
        modelUsed: String
    ): PratibhaAiPaperAnalysisResult {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "AI से कोई JSON उत्तर प्राप्त नहीं हुआ।" }

        val root = JSONObject(trimmed)
        val rawClass = root.optString("detectedClass", "").trim()
        val cleanClass = normalizeClassDigit(rawClass).ifBlank { normalizeClassDigit(fallbackClass).ifBlank { "6" } }
        val cleanSubject = root.optString("detectedSubject", "").trim().ifBlank { fallbackSubject.trim().ifBlank { "गणित (Mathematics)" } }
        val paperTitle = root.optString("paperTitle", "").trim().ifBlank { "प्रतिभा पर्व (अर्धवार्षिक परीक्षा)" }
        val summaryHi = root.optString("analysisSummaryHi", "").trim()

        val questionsJson = root.optJSONArray("questions")
        val rawQuestions = mutableListOf<PratibhaParvQuestionItem>()
        if (questionsJson != null) {
            for (i in 0 until questionsJson.length()) {
                val obj = questionsJson.optJSONObject(i) ?: continue
                val qNum = obj.optInt("questionNumber", i + 1).coerceIn(1, 60)
                val marksRaw = obj.optDouble("maxMarks", Double.NaN)
                val cleanMarks = if (marksRaw.isNaN() || marksRaw <= 0.0) {
                    defaultMpBoardMarksForQuestion(qNum)
                } else {
                    ((marksRaw.coerceIn(0.5, 50.0)) * 100.0).roundToInt() / 100.0
                }
                val qText = obj.optString("questionText", "").trim().take(400)
                val qType = obj.optString("questionType", "").trim().take(60)
                val chapter = obj.optString("chapterOrTopic", "").trim().take(160)
                val loCode = normalizeLoCode(obj.optString("loCode", ""))
                val loDescHi = obj.optString("loDescriptionHi", "").trim().take(400)
                val loDescEn = obj.optString("loDescriptionEn", "").trim().take(400)

                // Skip totally empty hallucinated entries
                if (qText.isBlank() && loCode.isBlank() && loDescHi.isBlank() && loDescEn.isBlank()) {
                    continue
                }
                rawQuestions += PratibhaParvQuestionItem(
                    questionNumber = qNum,
                    maxMarks = cleanMarks,
                    loId = "",
                    loCode = loCode,
                    loDescriptionHi = loDescHi,
                    loDescriptionEn = loDescEn,
                    questionText = qText,
                    questionType = qType,
                    chapterOrTopic = chapter
                )
            }
        }

        // Deduplicate by questionNumber (keeping richer entry if repeated across overlapping photos) and sort ascending
        val dedupedQuestions = rawQuestions
            .groupBy { it.questionNumber }
            .values
            .map { group ->
                group.maxBy { it.questionText.length + it.loDescriptionHi.length + it.loCode.length }
            }
            .sortedBy { it.questionNumber }

        val distinctLos = extractDistinctLearningOutcomes(
            questions = dedupedQuestions,
            className = cleanClass,
            subjectName = cleanSubject
        )

        val totalMarks = ((dedupedQuestions.sumOf { it.maxMarks }) * 100.0).roundToInt() / 100.0

        return PratibhaAiPaperAnalysisResult(
            detectedClass = cleanClass,
            detectedSubject = cleanSubject,
            paperTitle = paperTitle,
            totalMarks = totalMarks,
            analysisSummaryHi = summaryHi,
            questions = dedupedQuestions,
            distinctLearningOutcomes = distinctLos,
            modelUsed = modelUsed
        )
    }

    /**
     * Builds deduplicated LO Master records from extracted questions so saving to `pratibha_parv_los`
     * never creates duplicate entries for the same `(className, loCode)`.
     */
    fun extractDistinctLearningOutcomes(
        questions: List<PratibhaParvQuestionItem>,
        className: String,
        subjectName: String
    ): List<PratibhaParvLearningOutcome> {
        val seen = linkedMapOf<String, PratibhaParvLearningOutcome>()
        for (q in questions) {
            val code = normalizeLoCode(q.loCode)
            val descHi = q.loDescriptionHi.trim()
            val descEn = q.loDescriptionEn.trim()
            if (code.isBlank() && descHi.isBlank() && descEn.isBlank()) continue
            val key = if (code.isNotBlank()) {
                "${className.trim()}|${code.uppercase()}"
            } else {
                "${className.trim()}|${descHi.lowercase()}|${descEn.lowercase()}"
            }
            val existing = seen[key]
            if (existing == null) {
                seen[key] = PratibhaParvLearningOutcome(
                    className = className.trim(),
                    subjectName = subjectName.trim(),
                    loCode = code.ifBlank { "LO-Q${q.questionNumber}" },
                    descriptionHi = descHi,
                    descriptionEn = descEn,
                    active = true
                )
            } else {
                // Keep richer bilingual description if another question had more complete text
                seen[key] = existing.copy(
                    descriptionHi = if (descHi.length > existing.descriptionHi.length) descHi else existing.descriptionHi,
                    descriptionEn = if (descEn.length > existing.descriptionEn.length) descEn else existing.descriptionEn
                )
            }
        }
        return seen.values.sortedBy { it.loCode }
    }

    /**
     * Matches newly extracted LOs against existing Firestore LO Master records by `(className, loCode)`
     * so repository batch upsert updates existing doc IDs cleanly instead of creating duplicate docs.
     */
    fun resolveLosForUpsert(
        extractedLos: List<PratibhaParvLearningOutcome>,
        existingLos: List<PratibhaParvLearningOutcome>
    ): List<PratibhaParvLearningOutcome> {
        val existingByKey = existingLos.associateBy {
            "${it.className.trim()}|${normalizeLoCode(it.loCode)}"
        }
        return extractedLos.map { lo ->
            val key = "${lo.className.trim()}|${normalizeLoCode(lo.loCode)}"
            val match = existingByKey[key]
            if (match != null) {
                lo.copy(
                    id = match.id,
                    descriptionHi = lo.descriptionHi.ifBlank { match.descriptionHi },
                    descriptionEn = lo.descriptionEn.ifBlank { match.descriptionEn },
                    active = true
                )
            } else {
                lo
            }
        }
    }

    fun normalizeClassDigit(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return digits.takeIf { it in PRATIBHA_PARV_CLASSES } ?: ""
    }

    fun normalizeLoCode(raw: String): String {
        return raw.trim().uppercase().replace(Regex("\\s+"), "").take(40)
    }

    private fun defaultMpBoardMarksForQuestion(qNum: Int): Double = when (qNum) {
        in 1..10 -> 1.0
        in 11..16 -> 2.0
        in 17..22 -> 3.0
        else -> 5.0
    }
}
