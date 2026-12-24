package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Log
import com.example.auth.AiDiagnosticCode
import com.example.auth.AppCheckTokenHelper
import com.example.data.model.InstructionMedium
import com.example.data.model.LessonPlanFormatMode
import com.example.data.model.LessonPlanRecord
import com.example.data.model.LessonSourceMode
import com.example.data.model.LessonType
import com.example.data.model.MpBoardNcertSyllabusDefaults
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SyllabusChapterEntry
import com.example.data.model.SyllabusVerificationStatus
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Input request capturing manual inputs, syllabus selection, and optional uploaded textbook photos / PDFs.
 */
data class LessonPlanGenerationRequest(
    val schoolName: String = SCHOOL_FULL_NAME_HI,
    val academicSession: String = "2026-27",
    val teachingDateIso: String,
    val className: String,
    val section: String,
    val subjectName: String,
    val chapterName: String,
    val topicName: String,
    val periodNumber: String = "",
    val durationMinutes: Int = 40,
    val medium: InstructionMedium = InstructionMedium.HINDI,
    val lessonType: LessonType = LessonType.NEW_TOPIC,
    val preferredFormat: LessonPlanFormatMode = LessonPlanFormatMode.BRIEF_DIARY,
    val sourceMode: LessonSourceMode = LessonSourceMode.MANUAL,
    val sourceSummary: String = "",
    val matchedSyllabusEntry: SyllabusChapterEntry? = null,
    val teacherUid: String = "",
    val teacherName: String = "",
    val teacherUniqueId: String = ""
)

data class LessonPlanAiOutcome(
    val plan: LessonPlanRecord,
    val sourceImageReadable: Boolean,
    val imageClarityFeedbackHi: String,
    val modelUsed: String
)

sealed interface LessonPlanAiUiState {
    data object Idle : LessonPlanAiUiState
    data class Generating(val statusMessage: String) : LessonPlanAiUiState
    data class Ready(val plan: LessonPlanRecord, val clarityHint: String = "") : LessonPlanAiUiState
    data class UnclearSource(val feedbackHi: String, val partialPlan: LessonPlanRecord? = null) : LessonPlanAiUiState
    data class Error(val message: String) : LessonPlanAiUiState
}

/**
 * Multimodal Gemini AI Daily Lesson Plan Generator powered by Firebase AI Logic (`Firebase.ai`) and App Check.
 *
 * - Primary model: `gemini-4-hydrogen` (`ThinkingLevel.LOW`, 25s timeout)
 * - Automatic failover: `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, 35s timeout)
 *   only on transient timeout / quota / 429 / 503 / 504 errors.
 * - Produces BOTH Format 1 (compact 1-page Brief Teacher Diary in simple handwritten-ready Hindi)
 *   AND Format 2 (comprehensive 19-point Detailed Lesson Plan + Differentiated/Remedial Support)
 *   in a single structured JSON response.
 */
object LessonPlanAiGenerator {

    private const val TAG = "LessonPlanAi"
    const val PRIMARY_MODEL = "gemini-4-hydrogen"
    const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L
    const val MAX_UPLOAD_PAGES = 6

    private val systemInstruction = content {
        text(
            """
            You are an expert Madhya Pradesh Government School (MP Board / Rajya Shiksha Kendra RSK MP) and NCERT teacher-trainer covering ALL school classes (Pre-Primary / Nursery / LKG / UKG / KG-1 / KG-2 through Classes 1 to 12).
            Your job is to prepare practical, brief, realistic, child-centred, activity-based Daily Lesson Plans in simple, natural, grammatically correct Devanagari Hindi that a government school teacher can directly write by hand in their Teacher Diary.

            Strict Quality & Integrity Rules:
            1. Write in clear, natural, everyday classroom Hindi (avoid heavy academic jargon or long essays). When English subject or English/Bilingual medium is selected, keep diary headings and teacher explanations in simple Hindi while keeping English examples, passages, vocabulary, and pupil questions accurate in English with Hindi support.
            2. Keep ALL 8 Brief Teacher Diary fields (`diary*`) genuinely short (1–2 crisp sentences each) so the whole entry fits neatly on one Teacher Diary page.
            3. Keep Detailed Plan fields practical, non-repetitive, and tightly focused on the exact topic.
            4. Suggest ONLY realistic, easily available government-school TLM (ब्लैकबोर्ड, चॉक, पाठ्यपुस्तक, फ्लैशकार्ड, चार्ट, कंकड़, तीलियाँ, पत्तियाँ, स्थानीय परिवेश की वस्तुएँ, विद्यालय प्रयोगशाला सामग्री). Never require expensive digital projectors or unrealistic equipment.
            5. Follow exact age-appropriate pedagogy:
               - Pre-Primary (Nursery, LKG, UKG, KG-1, KG-2): Balvatika joyful play-based learning, rhymes, picture talk, motor-skill games, storytelling, zero rote writing pressure.
               - Classes 1–2: Play-based, picture-based, storytelling, rhymes/songs, oral interaction, learning games, FLN; prefer simple oral, picture-based, and activity-based assessment questions.
               - Classes 3–5: Activity-based, demonstration, group discussion, reading & comprehension, experiential learning, worksheets and practical exercises.
               - Classes 6–8: Concept-based, problem-solving, critical thinking, discussion & debate, simple experiments/demonstrations, project-based learning, real-life applications.
               - Classes 9–10 (High School): Analytical reasoning, derivations/proofs, board-aligned problem solving, scientific demonstrations, map/source interpretation, structured writing and application questions.
               - Classes 11–12 (Higher Secondary): Deep conceptual mastery, subject-specific methodology (Physics/Chemistry/Biology numericals & lab principles, Commerce accounting/case analysis, Humanities critical inquiry), board & competitive thinking skills.
            6. Assessment MUST include exactly 2 short oral questions, 2 written questions, and 1 application/activity-based question strictly based on the taught topic.
            7. Differentiated & Remedial Support MUST include practical suggestions for fast learners, students needing additional support, and multi-level classrooms.
            8. SYLLABUS INTEGRITY:
               - Never invent fake official MP Board/NCERT chapter numbers, fake textbook paragraphs, or fabricated official LO codes.
               - When textbook images or PDF pages are attached, read ALL attached pages thoroughly (OCR + diagrams + exercises) and base the lesson plan strictly on the uploaded material.
               - If attached photos/scans are blurry, dark, unreadable, or unrelated to a textbook/worksheet, set `sourceImageReadable = false`, write a helpful Hindi guidance message in `imageClarityFeedbackHi` asking the teacher to click a clearer photo or confirm the chapter/topic, and do NOT fabricate fake textbook content.
            """.trimIndent()
        )
    }

    private val lessonPlanSchema = Schema.obj(
        mapOf(
            "sourceImageReadable" to Schema.boolean(description = "True if no image was uploaded OR uploaded textbook pages/PDF were clearly readable; false if uploaded image is too blurry/unreadable"),
            "imageClarityFeedbackHi" to Schema.string(description = "If sourceImageReadable is false, polite Hindi instruction asking teacher to upload a clearer photo or confirm chapter/topic; empty string otherwise"),
            "extractedChapterName" to Schema.string(description = "Chapter name extracted from uploaded material or normalized from input"),
            "extractedTopicName" to Schema.string(description = "Specific teaching topic extracted from uploaded material or normalized from input"),
            "syllabusVerificationNoteHi" to Schema.string(description = "Short honest Hindi note on syllabus alignment without falsely claiming official MP Board/NCERT approval if unverified"),

            // 19-point Detailed Plan Fields (items 8..19)
            "generalObjectives" to Schema.string(description = "8. सामान्य उद्देश्य (2-3 crisp bullet lines in Hindi)"),
            "specificLearningOutcomes" to Schema.string(description = "9. विशिष्ट अधिगम उद्देश्य / Learning Outcomes (topic-specific, no invented LO codes)"),
            "previousKnowledge" to Schema.string(description = "10. पूर्व ज्ञान की जाँच (2-3 realistic starter questions/checks)"),
            "tlmMaterials" to Schema.string(description = "11. शिक्षण-अधिगम सामग्री (TLM easily available in govt school)"),
            "teachingMethodAndActivities" to Schema.string(description = "12. शिक्षण विधि एवं गतिविधियाँ (age- and subject-appropriate)"),
            "teacherRole" to Schema.string(description = "13. शिक्षक की भूमिका"),
            "studentParticipation" to Schema.string(description = "14. विद्यार्थियों की सहभागिता"),
            "teachingProcessIntro" to Schema.string(description = "15a. प्रस्तावना (Introduction - 5 min)"),
            "teachingProcessPresentation" to Schema.string(description = "15b. प्रस्तुतीकरण (Presentation - 12 min)"),
            "teachingProcessExplanation" to Schema.string(description = "15c. व्याख्या एवं उदाहरण (Explanation - 13 min)"),
            "teachingProcessPractice" to Schema.string(description = "15d. कक्षा अभ्यास (Classroom Practice - 10 min)"),
            "blackboardWork" to Schema.string(description = "16. श्यामपट्ट कार्य (concise board summary / key points / example)"),
            "oralQuestions" to Schema.array(
                items = Schema.string(),
                description = "17a. Exactly 2 short oral questions based on the lesson topic"
            ),
            "writtenQuestions" to Schema.array(
                items = Schema.string(),
                description = "17b. Exactly 2 short written questions suitable for the class"
            ),
            "applicationActivityQuestion" to Schema.string(description = "17c. 1 practical application-based or activity-based question"),
            "homework" to Schema.string(description = "18. गृहकार्य (realistic, brief daily homework)"),
            "expectedLearningOutcome" to Schema.string(description = "19. अपेक्षित अधिगम निष्पत्ति"),

            // Format 1: Compact 1-page Brief Teacher Diary Fields
            "diarySubjectAndLesson" to Schema.string(description = "Compact 1-line: विषय एवं पाठ"),
            "diaryLearningObjective" to Schema.string(description = "Compact 1-2 short Hindi sentences: अधिगम उद्देश्य"),
            "diaryPreviousKnowledge" to Schema.string(description = "Compact 1-2 short Hindi sentences: पूर्व ज्ञान"),
            "diaryTlm" to Schema.string(description = "Compact 1 line: शिक्षण सामग्री"),
            "diaryTeachingProcess" to Schema.string(description = "Compact 2-3 short Hindi sentences: शिक्षण प्रक्रिया"),
            "diaryActivity" to Schema.string(description = "Compact 1-2 short Hindi sentences: गतिविधि"),
            "diaryEvaluation" to Schema.string(description = "Compact 1-2 short Hindi sentences: मूल्यांकन"),
            "diaryHomework" to Schema.string(description = "Compact 1 short Hindi sentence: गृहकार्य"),

            // Section 9: Differentiated Learning & Remedial Support
            "fastLearnersTask" to Schema.string(description = "शीघ्र समझने वाले विद्यार्थियों हेतु संवर्धन कार्य (enrichment task)"),
            "remedialSupportTask" to Schema.string(description = "अतिरिक्त सहयोग वाले विद्यार्थियों हेतु सरल उपचारात्मक गतिविधि"),
            "multiLevelSupportNote" to Schema.string(description = "विभिन्न अधिगम स्तर वाले विद्यार्थियों हेतु कक्षा प्रबंधन सुझाव")
        )
    )

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            systemInstruction = systemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = lessonPlanSchema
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
            systemInstruction = systemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = lessonPlanSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    /**
     * Renders up to [maxPages] pages of a user-selected textbook/worksheet PDF into scaled RGB Bitmaps
     * on Dispatchers.IO so Gemini multimodal vision reads both digital Hindi text and scanned pages/diagrams.
     */
    suspend fun renderPdfPagesToBitmaps(
        context: Context,
        pdfUri: Uri,
        maxPages: Int = MAX_UPLOAD_PAGES,
        maxDimensionPx: Int = 1400
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val bitmaps = mutableListOf<Bitmap>()
        runCatching {
            context.contentResolver.openFileDescriptor(pdfUri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = minOf(renderer.pageCount, maxPages)
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val longest = max(page.width, page.height).coerceAtLeast(1)
                            val scale = if (longest > maxDimensionPx) {
                                maxDimensionPx.toFloat() / longest.toFloat()
                            } else {
                                2.0f.coerceAtMost(maxDimensionPx.toFloat() / longest.toFloat())
                            }
                            val w = (page.width * scale).roundToInt().coerceAtLeast(1)
                            val h = (page.height * scale).roundToInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bmp)
                            canvas.drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps += bmp
                        }
                    }
                }
            }
        }.onFailure { err ->
            Log.e(TAG, "Failed to render PDF pages from $pdfUri", err)
        }
        bitmaps
    }

    /**
     * Pure deterministic helper returning class-level pedagogy guidance (Section 5).
     */
    fun buildPedagogyGuidance(className: String): String {
        val norm = com.example.data.model.normalizeLessonPlanClassName(className)
        if (norm.equals("Nursery", ignoreCase = true) ||
            norm.equals("LKG", ignoreCase = true) ||
            norm.equals("UKG", ignoreCase = true) ||
            norm.equals("KG-1", ignoreCase = true) ||
            norm.equals("KG-2", ignoreCase = true)
        ) {
            return "Pre-Primary / Balvatika ($norm): Use joyful play-based activities, rhymes/songs, picture storytelling, clay/blocks/local objects, and oral participation without heavy writing load."
        }
        val level = norm.toIntOrNull() ?: 6
        return when (level) {
            in 1..2 ->
                "Classes 1–2 (Foundational Stage / FLN): Use play-based learning, picture-based learning, storytelling, rhymes/songs, oral interaction, and learning games. Prefer simple oral, picture-based, and activity-based assessment questions."
            in 3..5 ->
                "Classes 3–5 (Preparatory Stage): Use activity-based learning, demonstration, group discussion, reading & comprehension, experiential learning, worksheets, and practical exercises."
            in 6..8 ->
                "Classes 6–8 (Middle Stage): Use concept-based learning, problem-solving, critical thinking, discussion & debate, simple classroom experiments/demonstrations, project-based learning, and real-life applications."
            in 9..10 ->
                "Classes 9–10 (High School / Secondary): Use analytical concept building, step-by-step proofs/derivations, classroom demonstrations, board-oriented problem solving, map/diagram work, and application questions."
            else ->
                "Classes 11–12 (Higher Secondary): Use deep conceptual inquiry, mathematical/scientific derivations, case-study & numerical practice, critical reasoning, and MP Board / NCERT exam-ready applications."
        }
    }

    /**
     * Pure deterministic helper returning subject-specific teaching strategies (Section 6).
     */
    fun buildSubjectStrategyGuidance(subjectName: String): String =
        when (MpBoardNcertSyllabusDefaults.canonicalSubjectKey(subjectName)) {
            "PRE_PRIMARY" -> "Balvatika Strategy: Action songs, picture cards, sand/clay play, storytelling, movement games, and gentle oral conversation."
            "HINDI" -> "Hindi Strategy: Loud & guided reading (सस्वर वाचन), vocabulary building, storytelling, grammar in context, comprehension, creative writing, and oral expression."
            "ENGLISH" -> "English Strategy: Listening, speaking, reading, writing (LSRW), clear pronunciation practice, vocabulary with Hindi meaning, contextual grammar, comprehension, and simple classroom communication activities."
            "MATHEMATICS" -> "Mathematics Strategy: Concrete objects & local teaching aids (कंकड़, तीलियाँ, संख्या कार्ड), mathematical games, mental calculations, step-by-step problem-solving, and daily-life applications."
            "EVS" -> "EVS Strategy: Close observation, local surroundings, school-campus nature walk, peer discussion, simple hands-on experiments, and experiential learning."
            "SCIENCE", "PHYSICS", "CHEMISTRY", "BIOLOGY" -> "Science Strategy: Low-cost demonstrations & lab/classroom experiments, guided observation, equations/diagrams, scientific reasoning, numerical practice, and everyday-life applications."
            "SOCIAL_SCIENCE", "HISTORY", "GEOGRAPHY", "POLITICAL_SCIENCE", "ECONOMICS" -> "Social Science Strategy: Maps, timelines, data tables, historical/civic sources, classroom discussions, role play, and local community/real-life examples."
            "ACCOUNTANCY", "BUSINESS_STUDIES" -> "Commerce Strategy: Real-life shop/ledger entries, step-by-step journal/balance formats, practical business case studies, and guided numerical practice."
            "COMPUTER_SCIENCE" -> "Computer / IT Strategy: Flowcharting, step-by-step dry runs on blackboard, real-world digital safety examples, and structured hands-on problem solving."
            "SANSKRIT" -> "Sanskrit Strategy: Correct pronunciation & shloka recitation (सस्वर वाचन), word-meaning matching, simple conversational Sanskrit sentences, grammar patterns, and comprehension."
            else -> "General Subject Strategy: Interactive demonstration, local-context examples, group activity, and guided practice according to the prescribed syllabus."
        }

    /**
     * Pure deterministic helper determining syllabus verification status & honest disclaimer (Section 7).
     */
    fun determineSyllabusVerification(
        request: LessonPlanGenerationRequest,
        hasUploadedMedia: Boolean
    ): Pair<SyllabusVerificationStatus, String> {
        if (hasUploadedMedia) {
            return SyllabusVerificationStatus.SOURCE_UPLOADED to
                "यह पाठ योजना आपके द्वारा अपलोड की गई पाठ्यपुस्तक/वर्कशीट सामग्री पर आधारित है। शिक्षण से पूर्व पाठ का एक बार मिलान अवश्य कर लें।"
        }
        val matched = request.matchedSyllabusEntry
        if (matched != null && matched.verified) {
            val bookLabel = matched.textbookName.ifBlank { "MP बोर्ड / NCERT निर्धारित पाठ्यक्रम" }
            return SyllabusVerificationStatus.VERIFIED_SYLLABUS to
                "निर्धारित पाठ्यक्रम सूची ($bookLabel) के अध्याय '${matched.chapterName}' से मिलान किया गया। स्थानीय समय-सारिणी के अनुसार समायोजन संभव है।"
        }
        return SyllabusVerificationStatus.TEACHER_VERIFY_REQUIRED to
            "यह पाठ योजना शिक्षक द्वारा दर्ज विषय के आधार पर तैयार की गई है (आधिकारिक MP बोर्ड/NCERT अनुमोदन का दावा नहीं)। कृपया अपनी पाठ्यपुस्तक व पाठ्यक्रम से मिलान सत्यापित करें।"
    }

    /**
     * Generates a structured Hindi Daily Lesson Plan using Firebase AI Logic (`Firebase.ai`)
     * with streaming + split-timeout automatic failover.
     */
    suspend fun generateLessonPlan(
        request: LessonPlanGenerationRequest,
        attachedBitmaps: List<Bitmap> = emptyList(),
        onStatusUpdate: (String) -> Unit = {}
    ): Result<LessonPlanAiOutcome> {
        val boundedBitmaps = attachedBitmaps.take(MAX_UPLOAD_PAGES)
        val hasMedia = boundedBitmaps.isNotEmpty()
        if (!hasMedia && request.chapterName.isBlank() && request.topicName.isBlank()) {
            return Result.failure(
                IllegalArgumentException("कृपया अध्याय या शिक्षण विषय दर्ज करें, या पाठ्यपुस्तक की फोटो / PDF अपलोड करें।")
            )
        }

        val pedagogyRule = buildPedagogyGuidance(request.className)
        val subjectRule = buildSubjectStrategyGuidance(request.subjectName)
        val (verificationStatus, defaultVerificationNote) = determineSyllabusVerification(request, hasMedia)

        val rawPromptText = buildString {
            appendLine("Prepare a practical Daily Lesson Plan for a Madhya Pradesh Government School (Sandipani Vidyalaya) teacher.")
            appendLine("School Name: ${request.schoolName.ifBlank { SCHOOL_FULL_NAME_HI }}")
            appendLine("Academic Session: ${request.academicSession}")
            appendLine("Teaching Date: ${request.teachingDateIso}")
            appendLine("Class & Section: Class ${request.className} - Section ${request.section}")
            appendLine("Subject: ${request.subjectName}")
            if (request.chapterName.isNotBlank()) appendLine("Chapter Name: ${request.chapterName}")
            if (request.topicName.isNotBlank()) appendLine("Topic / Subtopic: ${request.topicName}")
            request.matchedSyllabusEntry?.let { entry ->
                if (entry.textbookName.isNotBlank()) appendLine("Configured Textbook Reference: ${entry.textbookName}")
                if (entry.topics.isNotEmpty()) appendLine("Configured Syllabus Subtopics: ${entry.topics.joinToString(", ")}")
            }
            if (request.periodNumber.isNotBlank()) appendLine("Period Number: ${request.periodNumber}")
            appendLine("Duration: ${request.durationMinutes} minutes")
            appendLine("Medium of Instruction: ${request.medium.labelHi} (${request.medium.labelEn})")
            appendLine("Lesson Type: ${request.lessonType.labelHi} (${request.lessonType.labelEn})")
            appendLine("Preferred Primary View: ${request.preferredFormat.labelHi}")
            appendLine()
            appendLine("Pedagogy Requirement: $pedagogyRule")
            appendLine("Subject Strategy Requirement: $subjectRule")
            appendLine()
            if (hasMedia) {
                appendLine("UPLOADED SOURCE MATERIAL: ${boundedBitmaps.size} page(s) of textbook/worksheet/diagram are attached above.")
                appendLine("PRIORITIZE the attached page(s): combine content from ALL ${boundedBitmaps.size} page(s), extract the exact chapter/topic, exercises, diagrams, and examples visible in the pages, and base every section of the lesson plan directly on that material. Never invent textbook facts not shown. If the photo is blurry or unreadable, set sourceImageReadable=false and explain in imageClarityFeedbackHi.")
            } else {
                appendLine("No image/PDF attached; set sourceImageReadable=true and imageClarityFeedbackHi=\"\".")
                if (verificationStatus == SyllabusVerificationStatus.TEACHER_VERIFY_REQUIRED) {
                    appendLine("Note: Chapter/topic was manually entered and not matched to a verified catalog entry. Do NOT claim official MP Board/NCERT approval; advise teacher to verify textbook alignment in syllabusVerificationNoteHi.")
                }
            }
            appendLine()
            appendLine("Generate BOTH:")
            appendLine("1) Compact 1-page Brief Teacher Diary fields (diarySubjectAndLesson..diaryHomework) in very concise, practical Hindi sentences ready to copy by hand into a Teacher Diary.")
            appendLine("2) Full 19-point Detailed Lesson Plan fields, exactly 2 oral questions, 2 written questions, 1 application/activity question, and 3 differentiated/remedial support fields.")
        }
        val safePromptText = AiPrivacyGuard.sanitizePrompt(rawPromptText).sanitizedText

        val prompt = content {
            boundedBitmaps.forEach { bmp -> image(bmp) }
            text(safePromptText)
        }

        return try {
            onStatusUpdate(
                if (hasMedia) {
                    "पाठ्यपुस्तक सामग्री (${boundedBitmaps.size} पृष्ठ) पढ़कर AI पाठ योजना तैयार कर रहा है..."
                } else {
                    "कक्षा ${request.className} • ${request.subjectName} के लिए AI दैनिक पाठ योजना तैयार हो रही है..."
                }
            )
            val (rawJson, modelUsed) = AppCheckTokenHelper.runWithAppCheckRefreshRetry(
                onRetryRefreshNotice = {
                    onStatusUpdate("App Check टोकन रीफ़्रेश कर पुनः प्रयास किया जा रहा है...")
                }
            ) {
                generateWithFailover(prompt, onStatusUpdate)
            }
            val outcome = parseLessonPlanJson(
                rawJson = rawJson,
                request = request,
                verificationStatus = verificationStatus,
                defaultVerificationNote = defaultVerificationNote,
                modelUsed = modelUsed
            )
            Result.success(outcome)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "AI lesson plan generation failed", e)
            Result.failure(IllegalStateException(friendlyErrorMessage(e), e))
        }
    }

    private suspend fun generateWithFailover(
        prompt: Content,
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
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $PRIMARY_MODEL timed out; failing over to $FALLBACK_MODEL")
            onStatusUpdate("प्राथमिक AI मॉडल व्यस्त है — त्वरित बैकअप मॉडल से पाठ योजना बन रही है...")
            val fallbackText = streamFrom(fallbackModel, FALLBACK_TIMEOUT_MS)
            if (fallbackText.isBlank()) throw IllegalStateException("AI से रिक्त उत्तर प्राप्त हुआ।")
            fallbackText to FALLBACK_MODEL
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            if (isTransientFailoverEligible(e)) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model hit transient failure (${e.javaClass.simpleName}); failing over to $FALLBACK_MODEL")
                onStatusUpdate("क्लाउड AI पर लोड अधिक है — बैकअप मॉडल से पाठ योजना तैयार हो रही है...")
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
        if (error is RequestTimeoutException || error is QuotaExceededException) return true
        if (error is ServerException) {
            val msg = error.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                listOf("unavailable", "overloaded", "high demand", "resource_exhausted", "quota", "rate limit", "deadline exceeded")
                    .any { it in msg }
        }
        return false
    }

    private fun friendlyErrorMessage(e: Throwable): String {
        val raw = e.message.orEmpty()
        return when {
            AppCheckTokenHelper.isBillingCreditsDepleted(e) ->
                AiDiagnosticCode.ERR_AI_CREDITS_DEPLETED.userGuidanceHi
            e is TimeoutCancellationException || e is RequestTimeoutException ->
                "पाठ योजना तैयार करने में अधिक समय लगा (Timeout)। कृपया नेटवर्क जांचें और पुनः प्रयास करें।"
            e is QuotaExceededException || raw.contains("429") || raw.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ->
                "AI सेवा अभी व्यस्त है (Rate Limit)। कृपया कुछ सेकंड बाद पुनः प्रयास करें।"
            raw.contains("403") ||
                raw.contains("App Check", ignoreCase = true) ||
                raw.contains("AppCheck", ignoreCase = true) ||
                raw.contains("APP_CHECK", ignoreCase = true) ->
                "ऐप सत्यापन (App Check) त्रुटि: कृपया सुनिश्चित करें कि डिवाइस में इंटरनेट व Google Play Services सक्रिय हैं और ऐप का नवीनतम संस्करण इंस्टॉल है। ($raw)"
            raw.contains("UnknownHostException", ignoreCase = true) || raw.contains("Unable to resolve host", ignoreCase = true) ->
                "इंटरनेट कनेक्शन उपलब्ध नहीं है। AI पाठ योजना निर्माण के लिए नेटवर्क आवश्यक है।"
            raw.isNotBlank() -> raw
            else -> "AI पाठ योजना तैयार नहीं हो सकी। कृपया पुनः प्रयास करें।"
        }
    }

    /**
     * Pure deterministic JSON parser for Gemini structured output (no regex code-fence stripping).
     */
    fun parseLessonPlanJson(
        rawJson: String,
        request: LessonPlanGenerationRequest,
        verificationStatus: SyllabusVerificationStatus,
        defaultVerificationNote: String,
        modelUsed: String
    ): LessonPlanAiOutcome {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "AI से कोई JSON उत्तर प्राप्त नहीं हुआ।" }

        val obj = JSONObject(trimmed)
        val readable = obj.optBoolean("sourceImageReadable", true)
        val clarityFeedback = obj.optString("imageClarityFeedbackHi", "").trim()

        val extractedChapter = obj.optString("extractedChapterName", "").trim()
        val extractedTopic = obj.optString("extractedTopicName", "").trim()
        val finalChapter = request.chapterName.trim().ifBlank { extractedChapter.ifBlank { "अध्याय" } }.take(220)
        val finalTopic = request.topicName.trim().ifBlank { extractedTopic.ifBlank { finalChapter } }.take(260)

        fun readStringList(key: String): List<String> {
            val arr = obj.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length())
                .mapNotNull { arr.optString(it, "").trim().takeIf { s -> s.isNotBlank() }?.take(300) }
                .take(10)
        }

        val oralQs = readStringList("oralQuestions")
        val writtenQs = readStringList("writtenQuestions")
        val aiNote = obj.optString("syllabusVerificationNoteHi", "").trim()
        val finalNote = if (verificationStatus == SyllabusVerificationStatus.TEACHER_VERIFY_REQUIRED) {
            defaultVerificationNote
        } else {
            aiNote.ifBlank { defaultVerificationNote }
        }.take(500)

        val generalObj = obj.optString("generalObjectives", "").trim().take(1400)
        val specificLos = obj.optString("specificLearningOutcomes", "").trim().take(1600)
        val prevKnow = obj.optString("previousKnowledge", "").trim().take(1200)
        val tlm = obj.optString("tlmMaterials", "").trim().take(1200)
        val methodAct = obj.optString("teachingMethodAndActivities", "").trim().take(1600)
        val teacherRole = obj.optString("teacherRole", "").trim().take(1200)
        val studentPart = obj.optString("studentParticipation", "").trim().take(1200)
        val intro = obj.optString("teachingProcessIntro", "").trim().take(1200)
        val pres = obj.optString("teachingProcessPresentation", "").trim().take(1800)
        val expl = obj.optString("teachingProcessExplanation", "").trim().take(1800)
        val prac = obj.optString("teachingProcessPractice", "").trim().take(1400)
        val boardWork = obj.optString("blackboardWork", "").trim().take(1400)
        val appQuestion = obj.optString("applicationActivityQuestion", "").trim().take(800)
        val hw = obj.optString("homework", "").trim().take(1000)
        val expectedLo = obj.optString("expectedLearningOutcome", "").trim().take(1200)

        val plan = LessonPlanRecord(
            academicSession = request.academicSession.ifBlank { "2026-27" },
            schoolName = request.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
            teachingDateIso = request.teachingDateIso,
            className = com.example.data.model.normalizeLessonPlanClassName(request.className),
            section = request.section.trim().ifBlank { "ALL" },
            subjectName = request.subjectName.trim(),
            chapterName = finalChapter,
            topicName = finalTopic,
            periodNumber = request.periodNumber.trim(),
            durationMinutes = request.durationMinutes.coerceIn(10, 180),
            medium = request.medium.name,
            lessonType = request.lessonType.name,
            preferredFormat = request.preferredFormat.name,
            sourceMode = request.sourceMode.name,
            sourceSummary = request.sourceSummary.trim().take(400),
            syllabusVerificationStatus = verificationStatus.name,
            syllabusVerificationNote = finalNote,
            generalObjectives = generalObj,
            specificLearningOutcomes = specificLos,
            previousKnowledge = prevKnow,
            tlmMaterials = tlm,
            teachingMethodAndActivities = methodAct,
            teacherRole = teacherRole,
            studentParticipation = studentPart,
            teachingProcessIntro = intro,
            teachingProcessPresentation = pres,
            teachingProcessExplanation = expl,
            teachingProcessPractice = prac,
            blackboardWork = boardWork,
            oralQuestions = oralQs,
            writtenQuestions = writtenQs,
            applicationActivityQuestion = appQuestion,
            homework = hw,
            expectedLearningOutcome = expectedLo,
            diarySubjectAndLesson = obj.optString("diarySubjectAndLesson", "").trim()
                .ifBlank { "${request.subjectName} — $finalChapter ($finalTopic)" }.take(400),
            diaryLearningObjective = obj.optString("diaryLearningObjective", "").trim()
                .ifBlank { specificLos.take(260) }.take(600),
            diaryPreviousKnowledge = obj.optString("diaryPreviousKnowledge", "").trim()
                .ifBlank { prevKnow.take(240) }.take(500),
            diaryTlm = obj.optString("diaryTlm", "").trim()
                .ifBlank { tlm.take(240) }.take(500),
            diaryTeachingProcess = obj.optString("diaryTeachingProcess", "").trim()
                .ifBlank { pres.take(360) }.take(900),
            diaryActivity = obj.optString("diaryActivity", "").trim()
                .ifBlank { methodAct.take(280) }.take(700),
            diaryEvaluation = obj.optString("diaryEvaluation", "").trim()
                .ifBlank { oralQs.joinToString(" / ").take(280) }.take(700),
            diaryHomework = obj.optString("diaryHomework", "").trim()
                .ifBlank { hw.take(240) }.take(600),
            fastLearnersTask = obj.optString("fastLearnersTask", "").trim().take(800),
            remedialSupportTask = obj.optString("remedialSupportTask", "").trim().take(800),
            multiLevelSupportNote = obj.optString("multiLevelSupportNote", "").trim().take(800),
            teacherUid = request.teacherUid,
            teacherName = request.teacherName.ifBlank { "शिक्षक" },
            teacherUniqueId = request.teacherUniqueId,
            aiModelUsed = modelUsed,
            editedByTeacher = false
        )

        return LessonPlanAiOutcome(
            plan = plan,
            sourceImageReadable = readable,
            imageClarityFeedbackHi = clarityFeedback,
            modelUsed = modelUsed
        )
    }
}
