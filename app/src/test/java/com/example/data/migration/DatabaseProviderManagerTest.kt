package com.example.data.migration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DatabaseProviderManagerTest {

    @Before
    fun setUp() {
        DatabaseProviderManager.rollbackToFirebase("test", "2026-12-24T00:00:00Z", clearToken = true)
        DatabaseProviderManager.updateApiUrlOverride("")
    }

    @Test
    fun `canonical backup specs include all 13 required migration collections`() {
        val expectedKeys = listOf(
            "users",
            "role_permissions",
            "user_permissions",
            "teacher_allocations",
            "students",
            "exams",
            "pratibha_parv_questions",
            "pratibha_parv_responses",
            "exam_blueprints",
            "exam_marks",
            "pratibha_parv_snapshots",
            "counseling",
            "security_audit_logs"
        )
        assertEquals(expectedKeys, CANONICAL_BACKUP_SPECS.map { it.exportKey })
    }

    @Test
    fun `url validator accepts public https and blocks cleartext loopback private and metadata hosts`() {
        assertEquals(
            "https://api.sandipanischool.in",
            HostingerUrlValidator.validateAndNormalize("https://api.sandipanischool.in/").getOrThrow()
        )
        assertTrue(HostingerUrlValidator.validateAndNormalize("http://api.sandipanischool.in").isFailure)
        assertTrue(HostingerUrlValidator.validateAndNormalize("https://localhost/api").isFailure)
        assertTrue(HostingerUrlValidator.validateAndNormalize("https://127.0.0.1").isFailure)
        assertTrue(HostingerUrlValidator.validateAndNormalize("https://192.168.1.50").isFailure)
        assertTrue(HostingerUrlValidator.validateAndNormalize("https://169.254.169.254").isFailure)
        assertTrue(HostingerUrlValidator.validateAndNormalize("https://user:pass@api.example.com").isFailure)
        assertTrue(HostingerUrlValidator.validateAndNormalize("").isFailure)
    }

    @Test
    fun `session bearer token is stored in memory only and cleared on sign out`() {
        assertNull(HostingerSessionTokenStore.getToken())
        DatabaseProviderManager.setSessionBearerToken("Bearer secret_token_123")
        assertEquals("secret_token_123", HostingerSessionTokenStore.getToken())
        assertTrue(DatabaseProviderManager.state.value.hasSessionToken)

        DatabaseProviderManager.onUserSignOut()
        assertNull(HostingerSessionTokenStore.getToken())
        assertFalse(DatabaseProviderManager.state.value.hasSessionToken)
    }

    @Test
    fun `switch guard blocks mismatch and allows exact parity with instant rollback`() {
        val url = "https://api.sandipanischool.in"
        DatabaseProviderManager.updateApiUrlOverride(url)

        val mismatchHealth = HostingerHealthCheckResult(
            checkedAtIso = "2026-12-24T07:00:00Z",
            apiUrl = url,
            apiReachable = true,
            databaseConnected = true,
            httpStatusCode = 200,
            tableParities = listOf(
                TableCountParity("students", "students", 420, 418),
                TableCountParity("exams", "exams", 12, 12),
                TableCountParity("exam_marks", "exam_marks", 1800, 1800)
            ),
            errorMessage = "Count mismatch"
        )
        assertFalse(mismatchHealth.canSafelySwitchToMysql)
        DatabaseProviderManager.recordHealthCheck(mismatchHealth)
        assertTrue(DatabaseProviderManager.switchToMysqlMode("Deelip Jaiswal", "2026-12-24T07:01:00Z").isFailure)
        assertEquals(DataProviderMode.FIREBASE, DatabaseProviderManager.state.value.activeMode)

        val matchHealth = HostingerHealthCheckResult(
            checkedAtIso = "2026-12-24T07:02:00Z",
            apiUrl = url,
            apiReachable = true,
            databaseConnected = true,
            httpStatusCode = 200,
            tableParities = listOf(
                TableCountParity("students", "students", 420, 420),
                TableCountParity("exams", "exams", 12, 12),
                TableCountParity("exam_marks", "exam_marks", 1800, 1800)
            )
        )
        assertTrue(matchHealth.canSafelySwitchToMysql)
        DatabaseProviderManager.recordHealthCheck(matchHealth)
        assertTrue(DatabaseProviderManager.switchToMysqlMode("Deelip Jaiswal", "2026-12-24T07:02:05Z").isSuccess)
        assertEquals(DataProviderMode.MYSQL, DatabaseProviderManager.state.value.activeMode)

        DatabaseProviderManager.markApiDegraded("HTTP 503 Service Unavailable")
        assertTrue(DatabaseProviderManager.state.value.isApiDegraded)

        DatabaseProviderManager.rollbackToFirebase("Deelip Jaiswal", "2026-12-24T07:03:00Z")
        assertEquals(DataProviderMode.FIREBASE, DatabaseProviderManager.state.value.activeMode)
        assertFalse(DatabaseProviderManager.state.value.isApiDegraded)
    }

    @Test
    fun `switching url after health check invalidates previous health check`() {
        val url1 = "https://api-one.sandipanischool.in"
        val url2 = "https://api-two.sandipanischool.in"
        DatabaseProviderManager.updateApiUrlOverride(url1)
        DatabaseProviderManager.recordHealthCheck(
            HostingerHealthCheckResult(
                checkedAtIso = "2026-12-24T07:00:00Z",
                apiUrl = url1,
                apiReachable = true,
                databaseConnected = true,
                httpStatusCode = 200,
                tableParities = listOf(
                    TableCountParity("students", "students", 10, 10),
                    TableCountParity("exams", "exams", 2, 2),
                    TableCountParity("exam_marks", "exam_marks", 50, 50)
                )
            )
        )
        DatabaseProviderManager.updateApiUrlOverride(url2)
        assertNull(DatabaseProviderManager.state.value.lastHealthCheck)
        assertTrue(DatabaseProviderManager.switchToMysqlMode("Deelip Jaiswal", "2026-12-24T07:01:00Z").isFailure)
    }

    @Test
    fun `connectivity only health check without bearer token keeps mysql switch locked`() {
        val url = "https://api.sandipanischool.in"
        DatabaseProviderManager.updateApiUrlOverride(url)
        val connectivityOnly = HostingerHealthCheckResult(
            checkedAtIso = "2026-12-24T08:30:00Z",
            apiUrl = url,
            apiReachable = true,
            databaseConnected = true,
            httpStatusCode = 200,
            tableParities = emptyList(),
            errorMessage = HostingerApiClient.MISSING_TOKEN_HINT_HI
        )
        assertFalse(connectivityOnly.canSafelySwitchToMysql)
        DatabaseProviderManager.recordHealthCheck(connectivityOnly)
        assertFalse(DatabaseProviderManager.state.value.isApiDegraded)
        assertTrue(DatabaseProviderManager.switchToMysqlMode("Deelip Jaiswal", "2026-12-24T08:30:05Z").isFailure)
        assertEquals(DataProviderMode.FIREBASE, DatabaseProviderManager.state.value.activeMode)
    }
}
