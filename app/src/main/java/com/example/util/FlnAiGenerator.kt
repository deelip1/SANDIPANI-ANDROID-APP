package com.example.util

import android.util.Log
import com.example.auth.AiDiagnosticCode
import com.example.auth.AppCheckTokenHelper
import com.example.data.model.FlnAiAssessmentMaterial
import com.example.data.model.FlnCompetencyColumn
import com.example.data.model.FlnRemedialPlanDetail
import com.example.data.model.FlnSubject
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

sealed interface FlnAiUiState<out T> {
    data object Idle : FlnAiUiState<Nothing>
    data class Loading(val statusHi: String) : FlnAiUiState<Nothing>
    data class Success<T>(val data: T) : FlnAiUiState<T>
    data class Error(val messageHi: String) : FlnAiUiState<Nothing>
}

data class FlnMaterialRequest(
    val className: String,
    val subject: FlnSubject,
    val competency: FlnCompetencyColumn,
    val materialCategoryHi: String,
    val questionCount: Int = 10
)

data class FlnRemedialPlanRequest(
    val planScope: String = "INDIVIDUAL", // INDIVIDUAL, GROUP, WEEKLY, MONTHLY
    val studentOrGroupName: String,
    val className: String,
    val section: String,
    val subject: FlnSubject,
    val currentLevel: Int,
    val currentLevelTitleHi: String,
    val targetLevel: Int,
    val targetLevelTitleHi: String,
    val identifiedGapHi: String,
    val reassessmentDateDdMmYyyy: String
)

/**
 * Firebase AI Logic (`Firebase.ai`) powered FLN engine for:
 * 1. Module 7: Age-appropriate Hindi & Mathematics FLN Assessment Material Generation
 *    (strictly assists teachers — NEVER automatically awards competency levels).
 * 2. Module 10: Personalized Individual, Group, Weekly & Monthly Hindi Remedial Teaching Plans
 *    practical for Madhya Pradesh Government Schools / Sandipani Vidyalayas.
 */
object FlnAiGenerator {
    private const val TAG = "FlnAiGenerator"
    const val PRIMARY_MODEL = "gemini-4-hydrogen"
    const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_PHRASES = listOf(
        "unavailable", "overloaded", "high demand", "resource exhausted",
        "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
    )

    val hindiMaterialCategories = listOf(
        "वर्ण पहचान अभ्यास",
        "शब्दांश कार्ड",
        "सरल शब्द पठन",
        "मात्रा शब्द पठन",
        "वाक्य पठन",
        "धारा प्रवाह पठन सामग्री",
        "पठन बोध प्रश्न",
        "मौखिक भाषा गतिविधियाँ",
        "श्रुतलेख सामग्री"
    )

    val mathMaterialCategories = listOf(
        "संख्या पहचान कार्ड",
        "संख्या क्रम",
        "संख्या तुलना",
        "जोड़ अभ्यास",
        "घटाव अभ्यास",
        "स्थानीय मान गतिविधियाँ",
        "गणितीय पहेलियाँ",
        "मौखिक गणना",
        "दैनिक जीवन पर आधारित गणितीय प्रश्न"
    )

    private val materialSchema = Schema.obj(
        properties = mapOf(
            "titleHi" to Schema.string("Short Hindi title for the FLN assessment worksheet"),
            "teacherInstructionsHi" to Schema.string("Clear 2-3 sentence Hindi instructions for the teacher on how to conduct and observe this assessment fairly"),
            "scoringCriteriaHi" to Schema.string("Exact pass/demonstration criteria in Hindi matching MP FLN rules (teacher decides final tick, AI never auto-grades)"),
            "items" to Schema.array(Schema.string(), "List of requested letters, syllables, words, sentences, numbers, or math questions in Hindi"),
            "readingPassageHi" to Schema.string("Short age-appropriate Hindi reading passage if relevant for fluency/comprehension, else empty string"),
            "comprehensionQuestionsHi" to Schema.array(Schema.string(), "2-3 comprehension or oral verification questions in Hindi")
        )
    )

    private val remedialSchema = Schema.obj(
        properties = mapOf(
            "learningDifficultyHi" to Schema.string("Clear Hindi summary of the specific learning difficulty"),
            "dailyTeachingActivityHi" to Schema.string("Practical child-centred daily classroom remedial activity in simple Hindi for MP government school"),
            "tlmMaterialsHi" to Schema.string("Low-cost easily available government school TLM (chalk, slate, flashcards, pebbles, sticks, textbook)"),
            "practiceQuestionsHi" to Schema.array(Schema.string(), "5 age-appropriate Hindi practice questions or tasks"),
            "suggestedDurationHi" to Schema.string("Suggested daily duration and weeks e.g. 20 मिनट प्रतिदिन (2 सप्ताह)"),
            "teacherRemarkHi" to Schema.string("Encouraging non-stigmatizing Hindi observation and guidance for the teacher"),
            "weeklyScheduleHi" to Schema.array(Schema.string(), "Day 1 to Day 6 short practical Hindi remedial steps")
        )
    )

    private fun buildModel(modelName: String, level: ThinkingLevel, schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryMaterialModel by lazy { buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, materialSchema) }
    private val fallbackMaterialModel by lazy { buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, materialSchema) }

    private val primaryRemedialModel by lazy { buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, remedialSchema) }
    private val fallbackRemedialModel by lazy { buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, remedialSchema) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (AppCheckTokenHelper.isBillingCreditsDepleted(e)) return false
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun streamWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): Pair<String, String> {
        val safePrompt = AiPrivacyGuard.sanitizePrompt(prompt).sanitizedText
        return AppCheckTokenHelper.runWithAppCheckRefreshRetry {
            try {
                val text = withTimeout(PRIMARY_TIMEOUT_MS) {
                    val sb = StringBuilder()
                    primary.generateContentStream(safePrompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
                    sb.toString()
                }
                if (text.isNotBlank()) return@runWithAppCheckRefreshRetry text to PRIMARY_MODEL
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary FLN model timed out; falling back", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (AppCheckTokenHelper.isBillingCreditsDepleted(e)) {
                    throw IllegalStateException(AiDiagnosticCode.ERR_AI_CREDITS_DEPLETED.userGuidanceHi, e)
                }
                if (!isTransientAiFailure(e)) throw e
                Log.w(TAG, "Primary FLN model hit transient failure; falling back", e)
            }

            val fallbackText = withTimeout(FALLBACK_TIMEOUT_MS) {
                val sb = StringBuilder()
                fallback.generateContentStream(safePrompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
                sb.toString()
            }
            fallbackText to FALLBACK_MODEL
        }
    }

    suspend fun generateAssessmentMaterial(request: FlnMaterialRequest): FlnAiAssessmentMaterial {
        val count = request.questionCount.coerceIn(4, 25)
        val prompt = buildString {
            appendLine("आप मध्य प्रदेश शासकीय विद्यालय एवं सांदीपनि विद्यालय (MP बोर्ड / NCERT FLN मिशन अंकुर) के विशेषज्ञ प्राथमिक शिक्षक प्रशिक्षक हैं।")
            appendLine("नीचे दिए गए विवरण के अनुसार सरल, स्पष्ट, बाल-केन्द्रित और आयु-उपयुक्त हिंदी भाषा में FLN आकलन सामग्री (Worksheet / Assessment Cards) तैयार करें:")
            appendLine("- कक्षा: कक्षा ${request.className}")
            appendLine("- विषय: ${request.subject.labelHi} (${request.subject.labelEn})")
            appendLine("- दक्षता स्तर: स्तर ${request.competency.level} — ${request.competency.titleHi} ${request.competency.criteriaHi}")
            appendLine("- सामग्री का प्रकार: ${request.materialCategoryHi}")
            appendLine("- प्रश्नों / मदों की संख्या: ठीक $count मदें")
            appendLine()
            appendLine("अनिवार्य नियम:")
            appendLine("1. संपूर्ण सामग्री सरल, शुद्ध हिंदी में हो जो कक्षा ${request.className} के शासकीय विद्यालय के विद्यार्थियों के स्तर के अनुकूल हो।")
            appendLine("2. यदि धारा प्रवाह पठन या पठन बोध सामग्री हो, तो 'readingPassageHi' में रोचक छोटा अनुच्छेद और 'comprehensionQuestionsHi' में 2–3 समझ प्रश्न दें।")
            appendLine("3. शिक्षक निर्देश में स्पष्ट लिखें कि शिक्षक स्वयं व्यक्तिगत आकलन कर उच्चतम प्रदर्शित दक्षता पर ही टिक (√) लगाएँ।")
            appendLine("4. केवल JSON स्कीमा के अनुसार उत्तर दें।")
        }

        val (rawJson, modelUsed) = streamWithFallback(primaryMaterialModel, fallbackMaterialModel, prompt)
        if (rawJson.isBlank()) throw IllegalStateException("AI मॉडल से सामग्री प्राप्त नहीं हुई। कृपया पुनः प्रयास करें।")
        return parseMaterialJson(rawJson, request, modelUsed)
    }

    fun parseMaterialJson(
        rawJson: String,
        request: FlnMaterialRequest,
        modelUsed: String
    ): FlnAiAssessmentMaterial {
        val obj = JSONObject(rawJson)
        return FlnAiAssessmentMaterial(
            titleHi = obj.optString("titleHi").ifBlank { "कक्षा ${request.className} ${request.subject.labelHi} — ${request.materialCategoryHi}" },
            className = request.className,
            subject = request.subject,
            level = request.competency.level,
            competencyTitleHi = "स्तर ${request.competency.level}: ${request.competency.titleHi}",
            materialCategoryHi = request.materialCategoryHi,
            teacherInstructionsHi = obj.optString("teacherInstructionsHi"),
            scoringCriteriaHi = obj.optString("scoringCriteriaHi"),
            items = jsonArrayToStrings(obj.optJSONArray("items")),
            readingPassageHi = obj.optString("readingPassageHi"),
            comprehensionQuestionsHi = jsonArrayToStrings(obj.optJSONArray("comprehensionQuestionsHi")),
            aiModelUsed = modelUsed
        )
    }

    suspend fun generateRemedialPlan(request: FlnRemedialPlanRequest): FlnRemedialPlanDetail {
        val scopeLabel = when (request.planScope.uppercase()) {
            "GROUP" -> "समूह उपचारात्मक शिक्षण योजना (Group Remedial Plan)"
            "WEEKLY" -> "साप्ताहिक FLN सुधार योजना (Weekly FLN Improvement Plan)"
            "MONTHLY" -> "मासिक FLN प्रगति एवं उपचारात्मक योजना (Monthly FLN Plan)"
            else -> "व्यक्तिगत उपचारात्मक शिक्षण योजना (Individual Remedial Plan)"
        }
        val safeTargetLabel = AiPrivacyGuard.maskStudentDisplayName(request.studentOrGroupName, request.planScope)
        val prompt = buildString {
            appendLine("आप मध्य प्रदेश शासकीय विद्यालय एवं सांदीपनि विद्यालय (FLN मिशन अंकुर) के अनुभवी प्राथमिक शिक्षक मार्गदर्शक हैं।")
            appendLine("निम्नलिखित वास्तविक विद्यार्थी/समूह आकलन डेटा के आधार पर व्यावहारिक, प्रोत्साहक और शासकीय विद्यालय परिस्थितियों के अनुकूल हिंदी में $scopeLabel तैयार करें:")
            appendLine("- विद्यार्थी / समूह: $safeTargetLabel")
            appendLine("- कक्षा एवं अनुभाग: कक्षा ${request.className}-${request.section}")
            appendLine("- विषय: ${request.subject.labelHi}")
            appendLine("- वर्तमान दक्षता स्तर: स्तर ${request.currentLevel} (${request.currentLevelTitleHi})")
            appendLine("- लक्ष्य दक्षता स्तर: स्तर ${request.targetLevel} (${request.targetLevelTitleHi})")
            appendLine("- पहचानी गई सीखने की कमी: ${AiPrivacyGuard.sanitizePrompt(request.identifiedGapHi, listOf(request.studentOrGroupName)).sanitizedText}")
            appendLine("- प्रस्तावित पुनर्मूल्यांकन दिनांक: ${request.reassessmentDateDdMmYyyy}")
            appendLine()
            appendLine("अनिवार्य नियम:")
            appendLine("1. किसी भी विद्यार्थी के प्रति नकारात्मक या हीनतासूचक शब्दों का प्रयोग बिल्कुल न करें।")
            appendLine("2. शिक्षण-अधिगम सामग्री (TLM) केवल शासकीय विद्यालय में सहज उपलब्ध वस्तुएँ हों (चॉक, श्यामपट्ट, स्लेट, फ्लैश कार्ड, कंकड़, तीलियाँ, पाठ्यपुस्तक, कहानी कार्ड)।")
            appendLine("3. दैनिक गतिविधि खेल-आधारित, रोचक और 20–25 मिनट में कक्षा में करने योग्य हो।")
            appendLine("4. केवल JSON स्कीमा के अनुसार शुद्ध हिंदी में उत्तर दें।")
        }

        val (rawJson, modelUsed) = streamWithFallback(primaryRemedialModel, fallbackRemedialModel, prompt)
        if (rawJson.isBlank()) throw IllegalStateException("AI मॉडल से उपचारात्मक योजना प्राप्त नहीं हुई। कृपया पुनः प्रयास करें।")
        return parseRemedialPlanJson(rawJson, request, modelUsed)
    }

    fun parseRemedialPlanJson(
        rawJson: String,
        request: FlnRemedialPlanRequest,
        modelUsed: String
    ): FlnRemedialPlanDetail {
        val obj = JSONObject(rawJson)
        return FlnRemedialPlanDetail(
            planScope = request.planScope,
            studentName = request.studentOrGroupName,
            classAndSection = "कक्षा ${request.className}-${request.section}",
            subjectLabelHi = request.subject.labelHi,
            currentLevelLabel = "स्तर ${request.currentLevel}: ${request.currentLevelTitleHi}",
            targetLevelLabel = "स्तर ${request.targetLevel}: ${request.targetLevelTitleHi}",
            learningDifficultyHi = obj.optString("learningDifficultyHi").ifBlank { request.identifiedGapHi },
            dailyTeachingActivityHi = obj.optString("dailyTeachingActivityHi"),
            tlmMaterialsHi = obj.optString("tlmMaterialsHi"),
            practiceQuestionsHi = jsonArrayToStrings(obj.optJSONArray("practiceQuestionsHi")),
            suggestedDurationHi = obj.optString("suggestedDurationHi").ifBlank { "20 मिनट प्रतिदिन (2 सप्ताह)" },
            reassessmentDateDdMmYyyy = request.reassessmentDateDdMmYyyy,
            teacherRemarkHi = obj.optString("teacherRemarkHi"),
            weeklyScheduleHi = jsonArrayToStrings(obj.optJSONArray("weeklyScheduleHi")),
            aiModelUsed = modelUsed
        )
    }

    fun remedialPlanToJson(plan: FlnRemedialPlanDetail): String = JSONObject().apply {
        put("planScope", plan.planScope)
        put("studentName", plan.studentName)
        put("classAndSection", plan.classAndSection)
        put("subjectLabelHi", plan.subjectLabelHi)
        put("currentLevelLabel", plan.currentLevelLabel)
        put("targetLevelLabel", plan.targetLevelLabel)
        put("learningDifficultyHi", plan.learningDifficultyHi)
        put("dailyTeachingActivityHi", plan.dailyTeachingActivityHi)
        put("tlmMaterialsHi", plan.tlmMaterialsHi)
        put("practiceQuestionsHi", JSONArray(plan.practiceQuestionsHi))
        put("suggestedDurationHi", plan.suggestedDurationHi)
        put("reassessmentDateDdMmYyyy", plan.reassessmentDateDdMmYyyy)
        put("teacherRemarkHi", plan.teacherRemarkHi)
        put("weeklyScheduleHi", JSONArray(plan.weeklyScheduleHi))
        put("aiModelUsed", plan.aiModelUsed)
    }.toString()

    fun remedialPlanFromJson(raw: String): FlnRemedialPlanDetail? = runCatching {
        val obj = JSONObject(raw)
        FlnRemedialPlanDetail(
            planScope = obj.optString("planScope", "INDIVIDUAL"),
            studentName = obj.optString("studentName"),
            classAndSection = obj.optString("classAndSection"),
            subjectLabelHi = obj.optString("subjectLabelHi"),
            currentLevelLabel = obj.optString("currentLevelLabel"),
            targetLevelLabel = obj.optString("targetLevelLabel"),
            learningDifficultyHi = obj.optString("learningDifficultyHi"),
            dailyTeachingActivityHi = obj.optString("dailyTeachingActivityHi"),
            tlmMaterialsHi = obj.optString("tlmMaterialsHi"),
            practiceQuestionsHi = jsonArrayToStrings(obj.optJSONArray("practiceQuestionsHi")),
            suggestedDurationHi = obj.optString("suggestedDurationHi"),
            reassessmentDateDdMmYyyy = obj.optString("reassessmentDateDdMmYyyy"),
            teacherRemarkHi = obj.optString("teacherRemarkHi"),
            weeklyScheduleHi = jsonArrayToStrings(obj.optJSONArray("weeklyScheduleHi")),
            aiModelUsed = obj.optString("aiModelUsed")
        )
    }.getOrNull()

    fun materialToJson(mat: FlnAiAssessmentMaterial): String = JSONObject().apply {
        put("titleHi", mat.titleHi)
        put("className", mat.className)
        put("subject", mat.subject.name)
        put("level", mat.level)
        put("competencyTitleHi", mat.competencyTitleHi)
        put("materialCategoryHi", mat.materialCategoryHi)
        put("teacherInstructionsHi", mat.teacherInstructionsHi)
        put("scoringCriteriaHi", mat.scoringCriteriaHi)
        put("items", JSONArray(mat.items))
        put("readingPassageHi", mat.readingPassageHi)
        put("comprehensionQuestionsHi", JSONArray(mat.comprehensionQuestionsHi))
        put("aiModelUsed", mat.aiModelUsed)
    }.toString()

    fun materialFromJson(raw: String): FlnAiAssessmentMaterial? = runCatching {
        val obj = JSONObject(raw)
        FlnAiAssessmentMaterial(
            titleHi = obj.optString("titleHi"),
            className = obj.optString("className", "1"),
            subject = FlnSubject.safeValueOf(obj.optString("subject")),
            level = obj.optInt("level", 1),
            competencyTitleHi = obj.optString("competencyTitleHi"),
            materialCategoryHi = obj.optString("materialCategoryHi"),
            teacherInstructionsHi = obj.optString("teacherInstructionsHi"),
            scoringCriteriaHi = obj.optString("scoringCriteriaHi"),
            items = jsonArrayToStrings(obj.optJSONArray("items")),
            readingPassageHi = obj.optString("readingPassageHi"),
            comprehensionQuestionsHi = jsonArrayToStrings(obj.optJSONArray("comprehensionQuestionsHi")),
            aiModelUsed = obj.optString("aiModelUsed")
        )
    }.getOrNull()

    private fun jsonArrayToStrings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
    }
}
