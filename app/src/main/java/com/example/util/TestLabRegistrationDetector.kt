package com.example.util

import com.example.data.model.AppNotification
import com.example.data.model.TeacherRegistration
import java.util.Locale

/**
 * Detects automated Play Pre-Launch / Firebase Test Lab crawler accounts
 * (e.g., `@cloudtestlabaccounts.com`, `"Nuage Laboratoire"`) so they are blocked
 * from polluting live pending teacher approvals and any pre-existing test-lab records
 * are automatically tagged as [TEST_LAB_BOT_TAG].
 */
object TestLabRegistrationDetector {

    const val TEST_LAB_BOT_TAG = "Test Lab Bot"

    private val CRAWLER_EMAIL_SUFFIXES = listOf(
        "@cloudtestlabaccounts.com"
    )

    private val CRAWLER_EMAIL_MARKERS = listOf(
        "@cloudtestlabaccounts."
    )

    private val CRAWLER_NAME_PATTERNS = listOf(
        "nuage laboratoire",
        "nuagelaboratoire",
        "test lab bot",
        "firebase test lab",
        "cloud test lab",
        "play pre-launch"
    )

    fun isTestLabEmail(email: String?): Boolean {
        val clean = email?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (clean.isBlank()) return false
        return CRAWLER_EMAIL_SUFFIXES.any { clean.endsWith(it) } ||
            CRAWLER_EMAIL_MARKERS.any { clean.contains(it) }
    }

    fun isTestLabCrawlerName(text: String?): Boolean {
        val normalized = text
            ?.trim()
            ?.replace(Regex("\\s+"), " ")
            ?.lowercase(Locale.ROOT)
            .orEmpty()
        if (normalized.isBlank()) return false
        return CRAWLER_NAME_PATTERNS.any { normalized.contains(it) }
    }

    fun isAutomatedTestLabAccount(
        email: String?,
        fullName: String? = null,
        designation: String? = null
    ): Boolean {
        return isTestLabEmail(email) ||
            isTestLabCrawlerName(fullName) ||
            isTestLabCrawlerName(designation)
    }

    fun isAutomatedTestLabRegistration(registration: TeacherRegistration?): Boolean {
        if (registration == null) return false
        return isAutomatedTestLabAccount(
            email = registration.email,
            fullName = registration.fullName,
            designation = registration.designation
        )
    }

    fun isAutomatedTestLabNotification(
        notification: AppNotification,
        matchedRegistration: TeacherRegistration? = null
    ): Boolean {
        if (isAutomatedTestLabRegistration(matchedRegistration)) return true
        return isAutomatedTestLabAccount(
            email = notification.applicantEmail,
            fullName = notification.applicantName,
            designation = notification.applicantDesignation
        ) || isTestLabCrawlerName(notification.actorName) ||
            isTestLabCrawlerName(notification.message)
    }

    const val BLOCKED_REGISTRATION_MESSAGE =
        "स्वचालित टेस्ट-लैब खाता (Test Lab Bot / @cloudtestlabaccounts.com) लाइव शिक्षक अनुमोदन सूची में पंजीकृत नहीं किया जा सकता। (Automated Test Lab accounts cannot create live pending teacher approvals.)"
}
