package com.example

import com.example.auth.AiDiagnosticCode
import com.example.auth.AppCheckTokenHelper
import com.example.data.model.AuditLogAction
import com.example.data.model.GpsTrackingMode
import com.example.util.AiPrivacyGuard
import com.example.util.BusGpsTelemetryHelper
import com.example.util.DocumentVerificationHelper
import com.example.util.ExportAuditContext
import com.example.util.ExternalUrlGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException
import java.util.concurrent.TimeoutException

class SecurityPrivacyVerificationTest {

    @Test
    fun aiPrivacyGuard_redactsPiiAndSensitiveTermsWithoutBreakingPedagogy() {
        val raw = "Aarav Sharma Aadhaar 1234 5678 9012 Samagra 123456789 " +
            "Phone +91 9876543210 email parent@example.com GPS 23.42710, 75.78920 " +
            "needs counseling support for fraction division."
        val res = AiPrivacyGuard.sanitizePrompt(raw, namesToMask = listOf("Aarav Sharma"))

        assertTrue(res.wasRedacted)
        assertTrue(res.redactedCount >= 6)
        assertFalse(res.sanitizedText.contains("Aarav Sharma", ignoreCase = true))
        assertFalse(res.sanitizedText.contains("1234 5678 9012"))
        assertFalse(res.sanitizedText.contains("123456789"))
        assertFalse(res.sanitizedText.contains("9876543210"))
        assertFalse(res.sanitizedText.contains("parent@example.com"))
        assertFalse(res.sanitizedText.contains("23.42710"))
        assertTrue(res.sanitizedText.contains("fraction division"))
        assertTrue(res.categories.containsAll(setOf("STUDENT_NAME", "AADHAAR", "SAMAGRA_ID", "PHONE", "EMAIL", "GPS_COORDS", "COUNSELING_MARKER")))
    }

    @Test
    fun aiPrivacyGuard_masksIndividualStudentNamesInFlnPrompts() {
        val masked = AiPrivacyGuard.maskStudentDisplayName("Rohan Verma", scope = "INDIVIDUAL")
        assertFalse(masked.contains("Rohan", ignoreCase = true))
        assertEquals("समूह", AiPrivacyGuard.maskStudentDisplayName("   ", scope = "GROUP"))
        val groupLabel = AiPrivacyGuard.maskStudentDisplayName("Class 3-A Group 9876543210", scope = "GROUP")
        assertFalse(groupLabel.contains("9876543210"))
    }

    @Test
    fun documentVerificationHelper_producesDeterministicSha256RefsAndEscapesHtml() {
        val refA = DocumentVerificationHelper.computeVerificationRef("Prapatra1|7-B|2026-27")
        val refB = DocumentVerificationHelper.computeVerificationRef("Prapatra1|7-B|2026-27")
        val refC = DocumentVerificationHelper.computeVerificationRef("Prapatra1|7-A|2026-27")

        assertTrue(refA.matches(Regex("^DOC-[0-9A-F]{12}$")))
        assertEquals(refA, refB)
        assertNotEquals(refA, refC)

        val audit = ExportAuditContext(
            downloadedByName = "Principal <Test>",
            downloadedByRole = "PRINCIPAL",
            documentScope = "7-B",
            academicSession = "2026-27",
            timestampMillis = 1_766_000_000_000L
        )
        val html = DocumentVerificationHelper.buildWatermarkHtmlFooter("Prapatra-1", audit)
        assertTrue(html.contains("Internal School Record"))
        assertTrue(html.contains("Principal &lt;Test&gt;"))
        assertFalse(html.contains("<Test>"))
        assertTrue(html.contains("Ref: DOC-"))
    }

    @Test
    fun externalUrlGuard_enforcesHttpsAndBlocksLocalOrPrivateHosts() {
        assertTrue(ExternalUrlGuard.isSafeHttpsUrl("https://school-gps.example.org/hook"))
        assertFalse(ExternalUrlGuard.isSafeHttpsUrl("http://school-gps.example.org/hook"))
        assertFalse(ExternalUrlGuard.isSafeHttpsUrl("https://localhost/admin"))
        assertFalse(ExternalUrlGuard.isSafeHttpsUrl("https://127.0.0.1/status"))
        assertFalse(ExternalUrlGuard.isSafeHttpsUrl("https://192.168.1.10/router"))
        assertFalse(ExternalUrlGuard.isSafeHttpsUrl("https://10.0.0.5/internal"))
        assertFalse(ExternalUrlGuard.isSafeHttpsUrl("https://169.254.169.254/latest/meta-data"))
        assertFalse(ExternalUrlGuard.isSafeHttpsUrl("https://device.local/api"))

        assertTrue(ExternalUrlGuard.isSafeWhatsAppGroupUrl("https://chat.whatsapp.com/AbCdEfGhIj"))
        assertFalse(ExternalUrlGuard.isSafeWhatsAppGroupUrl("https://evil.example.com/chat.whatsapp.com"))
        assertTrue(ExternalUrlGuard.isSafeGoogleMapsUrl("https://maps.google.com/?q=23.42,75.78"))
        assertFalse(ExternalUrlGuard.isSafeGoogleMapsUrl("http://maps.google.com/?q=23.42,75.78"))
    }

    @Test
    fun busGpsOnboarding_rejectsInsecureOrPrivateWebhooks() {
        assertNotNull(
            BusGpsTelemetryHelper.validateDeviceOnboarding(
                deviceIdOrImei = "GPS-1001",
                simOrProvider = "Airtel",
                trackingMode = GpsTrackingMode.HARDWARE_GPS_API,
                webhookOrApiEndpoint = "http://tracker.example.com/push"
            )
        )
        assertNotNull(
            BusGpsTelemetryHelper.validateDeviceOnboarding(
                deviceIdOrImei = "GPS-1001",
                simOrProvider = "Airtel",
                trackingMode = GpsTrackingMode.HARDWARE_GPS_API,
                webhookOrApiEndpoint = "https://192.168.0.50/push"
            )
        )
        assertNull(
            BusGpsTelemetryHelper.validateDeviceOnboarding(
                deviceIdOrImei = "GPS-1001",
                simOrProvider = "Airtel",
                trackingMode = GpsTrackingMode.HARDWARE_GPS_API,
                webhookOrApiEndpoint = "https://gps.svbpshajapur.edu.in/webhook"
            )
        )
    }

    @Test
    fun appCheckDiagnostics_classifiesErrorsWithoutLeakingSecrets() {
        assertEquals(AiDiagnosticCode.ERR_OFFLINE, AppCheckTokenHelper.classifyDiagnosticCode(UnknownHostException("no host")))
        assertEquals(AiDiagnosticCode.ERR_NETWORK_TIMEOUT, AppCheckTokenHelper.classifyDiagnosticCode(TimeoutException("timeout")))
        val rateLimitError = RuntimeException("HTTP 429 quota exceeded")
        assertEquals(AiDiagnosticCode.ERR_AI_RATE_LIMIT, AppCheckTokenHelper.classifyDiagnosticCode(rateLimitError))
        assertTrue(AppCheckTokenHelper.isRateLimitError(rateLimitError))
        assertTrue(AppCheckTokenHelper.isRateLimitError(RuntimeException("RESOURCE_EXHAUSTED: too many requests")))
        assertFalse(AppCheckTokenHelper.isAppCheckOrAuthRejection(rateLimitError))
        assertEquals(AiDiagnosticCode.ERR_APPCHECK_TOKEN_EXPIRED, AppCheckTokenHelper.classifyDiagnosticCode(RuntimeException("Firebase App Check token is invalid.")))
        assertEquals(AiDiagnosticCode.ERR_API_KEY_BLOCKED, AppCheckTokenHelper.classifyDiagnosticCode(RuntimeException("HTTP 403 API_KEY_BLOCKED")))
        val billingError = RuntimeException(
            "Your prepayment credits are depleted. Please go to AI Studio at https://aistudio.google.com/projects to manage your project and billing. See your progress at https://aistudio.google.com/billing."
        )
        assertEquals(AiDiagnosticCode.ERR_AI_CREDITS_DEPLETED, AppCheckTokenHelper.classifyDiagnosticCode(billingError))
        assertTrue(AppCheckTokenHelper.isBillingCreditsDepleted(billingError))
        assertFalse(AppCheckTokenHelper.isRateLimitError(billingError))
        assertFalse(AppCheckTokenHelper.isAppCheckOrAuthRejection(billingError))
        assertFalse(AiDiagnosticCode.ERR_AI_CREDITS_DEPLETED.userGuidanceHi.contains("aistudio.google.com"))
        assertTrue(AppCheckTokenHelper.isBillingCreditsDepleted(RuntimeException("HTTP 402 Payment Required")))
        assertEquals(AiDiagnosticCode.ERR_AI_CREDITS_DEPLETED, AppCheckTokenHelper.classifyDiagnosticCode(RuntimeException("Quota exceeded: insufficient balance")))
    }

    @Test
    fun auditLogAction_recognizesAllSecurityAuditEvents() {
        assertEquals(AuditLogAction.SECURITY_EXPORT_BULK, AuditLogAction.safeValueOf("SECURITY_EXPORT_BULK"))
        assertEquals(AuditLogAction.MARKSHEET_UNLOCKED, AuditLogAction.safeValueOf("MARKSHEET_UNLOCKED"))
        assertEquals(AuditLogAction.APPCHECK_VERIFICATION_FAILED, AuditLogAction.safeValueOf("APPCHECK_VERIFICATION_FAILED"))
        assertEquals(AuditLogAction.AI_PRIVACY_REDACTED, AuditLogAction.safeValueOf("AI_PRIVACY_REDACTED"))
    }
}
