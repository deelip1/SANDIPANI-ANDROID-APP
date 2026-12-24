package com.example.util

/**
 * Client-side Privacy Shield protecting all Gemini AI calls (Firebase AI Logic).
 * Redacts personally identifiable & sensitive student/staff tokens before any prompt
 * leaves the device so Aadhaar numbers, Samagra IDs, phone numbers, emails, GPS
 * coordinates, counseling markers, and explicit student names are never transmitted
 * to external AI models.
 */
object AiPrivacyGuard {

    data class RedactionResult(
        val sanitizedText: String,
        val redactedCount: Int,
        val categories: Set<String>
    ) {
        val wasRedacted: Boolean get() = redactedCount > 0
    }

    private val AADHAAR_REGEX = Regex("\\b\\d{4}[\\s-]?\\d{4}[\\s-]?\\d{4}\\b")
    private val SAMAGRA_REGEX = Regex("\\b\\d{9}\\b")
    private val PHONE_REGEX = Regex("(?:\\+91[\\s-]?|0)?\\b[6-9]\\d{9}\\b")
    private val EMAIL_REGEX = Regex("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b")
    private val GPS_COORDS_REGEX = Regex("\\b-?\\d{1,2}\\.\\d{4,}\\s*,\\s*-?\\d{1,3}\\.\\d{4,}\\b")
    private val SENSITIVE_COUNSELING_REGEX = Regex(
        "(?i)\\b(counseling|counselling|psychometric|self[- ]?harm|suicide|abuse|trauma|depression|anxiety|adhd|iq score|disability|bpl|minority|caste)\\b"
    )

    fun sanitizePrompt(
        input: String,
        namesToMask: List<String> = emptyList()
    ): RedactionResult {
        if (input.isBlank()) return RedactionResult(input, 0, emptySet())

        var text = input
        var count = 0
        val categories = linkedSetOf<String>()

        fun applyRegex(regex: Regex, placeholder: String, category: String) {
            val matches = regex.findAll(text).count()
            if (matches > 0) {
                count += matches
                categories += category
                text = regex.replace(text, placeholder)
            }
        }

        // Mask longer multi-word names first to prevent partial word leakage
        val cleanNames = namesToMask
            .map { it.trim() }
            .filter { it.length >= 3 && !it.equals("समूह", ignoreCase = true) && !it.equals("Group", ignoreCase = true) }
            .distinct()
            .sortedByDescending { it.length }

        for ((idx, name) in cleanNames.withIndex()) {
            val nameRegex = Regex(Regex.escape(name), RegexOption.IGNORE_CASE)
            val hits = nameRegex.findAll(text).count()
            if (hits > 0) {
                count += hits
                categories += "STUDENT_NAME"
                text = nameRegex.replace(text, "[विद्यार्थी-${idx + 1}]")
            }
        }

        applyRegex(EMAIL_REGEX, "[REDACTED_EMAIL]", "EMAIL")
        applyRegex(GPS_COORDS_REGEX, "[REDACTED_GPS]", "GPS_COORDS")
        applyRegex(AADHAAR_REGEX, "[REDACTED_AADHAAR]", "AADHAAR")
        applyRegex(PHONE_REGEX, "[REDACTED_PHONE]", "PHONE")
        applyRegex(SAMAGRA_REGEX, "[REDACTED_SAMAGRA_ID]", "SAMAGRA_ID")
        applyRegex(SENSITIVE_COUNSELING_REGEX, "[REDACTED_SENSITIVE_TERM]", "COUNSELING_MARKER")

        return RedactionResult(
            sanitizedText = text,
            redactedCount = count,
            categories = categories
        )
    }

    /**
     * Masks an explicit student name passed into structured FLN/remedial inputs while keeping
     * non-PII group labels intact.
     */
    fun maskStudentDisplayName(rawName: String, scope: String): String {
        val clean = rawName.trim()
        if (clean.isBlank()) return "समूह"
        if (scope.equals("GROUP", ignoreCase = true) ||
            scope.equals("WEEKLY", ignoreCase = true) ||
            scope.equals("MONTHLY", ignoreCase = true)
        ) {
            return sanitizePrompt(clean).sanitizedText.ifBlank { "कक्षा समूह" }
        }
        return "विद्यार्थी (FLN स्तर लक्ष्य)"
    }
}
