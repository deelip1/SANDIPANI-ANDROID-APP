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

    private fun threeStrictParities(studentsMysql: Long = 420): List<TableCountParity> = listOf(
        TableCountParity("students", "students", 420, studentsMysql),
        TableCountParity("dakshata_marks_sheets", "dakshata_marks_sheets", 12, 12),
        TableCountParity("lo_master_catalog", "lo_master_catalog", 66, 66)
    )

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
            tableParities = threeStrictParities(studentsMysql = 418),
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
            tableParities = threeStrictParities(studentsMysql = 420) + listOf(
                TableCountParity("pratibha_parv_sheets", "pratibha_parv_sheets", 24, 19, isInformational = true),
                TableCountParity("competency_assessments", "competency_assessments", 8, 6, isInformational = true),
                TableCountParity("exams", "exams (counts.exams)", 12, 9, isInformational = true),
                TableCountParity("exam_marks", "exam_marks (unpacked)", 20, 4800, isInformational = true)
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
                tableParities = threeStrictParities(studentsMysql = 420)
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

    @Test
    fun `buildMigrationStatusParities evaluates 3 strict checks and 7 informational rows`() {
        val fbCounts = mapOf(
            "students" to 420L,
            "pratibha_parv_sheets" to 24L,
            "dakshata_marks_sheets" to 12L,
            "competency_assessments" to 8L,
            "pratibha_parv_los" to 52L,
            "learning_outcomes" to 14L,
            "exams" to 22L,
            "exam_marks" to 44L,
            "school_settings" to 1L,
            "counseling_records" to 15L,
            "security_audit_logs" to 90L
        )
        val parsed = HostingerApiClient.buildMigrationStatusParities(
            ok = true,
            counts = mapOf(
                "students" to 420L,
                "exams" to 18L,
                "exam_marks" to 5420L
            ),
            logicalCounts = mapOf(
                "pratibha_parv_sheets" to 19L,
                "dakshata_sheets" to 12L,
                "competency_assessments" to 5L,
                "lo_master_catalog" to 66L,
                "school_settings" to 1L,
                "counseling_records" to 15L,
                "security_audit_logs" to 90L
            ),
            examsByModule = mapOf(
                "pratibha_parv" to 8L,
                "dakshata" to 6L,
                "term" to 4L
            ),
            firebaseCounts = fbCounts
        )
        assertTrue(parsed.ok)
        assertNull(parsed.errorMessage)
        assertEquals(3, parsed.parities.count { !it.isInformational })
        assertEquals(7, parsed.parities.count { it.isInformational })

        val health = HostingerHealthCheckResult(
            checkedAtIso = "2026-12-24T10:25:00Z",
            apiUrl = "https://api.sandipanischool.in",
            apiReachable = true,
            databaseConnected = true,
            httpStatusCode = 200,
            tableParities = parsed.parities,
            errorMessage = parsed.errorMessage
        )
        // Informational differences (pratibha_parv_sheets 24 vs 19, competency_assessments 8 vs 5, exams, exam_marks) must NOT block MySQL switch
        assertTrue(health.canSafelySwitchToMysql)
        val loRow = parsed.parities.first { it.tableKey == "lo_master_catalog" }
        assertEquals(66L, loRow.firebaseCount)
        assertTrue(loRow.note.contains("pratibha_parv_los (52)"))
        assertTrue(loRow.note.contains("learning_outcomes (14)"))
        val ppRow = parsed.parities.first { it.tableKey == "pratibha_parv_sheets" }
        assertTrue(ppRow.isInformational)
        assertTrue(ppRow.note.contains("exam_marks"))
        val examsRow = parsed.parities.first { it.tableKey == "exams" }
        assertTrue(examsRow.isInformational)
        assertTrue(examsRow.note.contains("school_settings"))
        assertTrue(examsRow.note.contains("pratibha_parv: 8"))
    }

    @Test
    fun `lo_master_catalog and dakshata errors stay distinct from 0 and show error code plus backup fallback`() {
        val parsed = HostingerApiClient.buildMigrationStatusParities(
            ok = true,
            counts = mapOf("students" to 2498L, "exams" to 176L, "exam_marks" to 973L),
            logicalCounts = mapOf(
                "dakshata_sheets" to 1L,
                "lo_master_catalog" to 24L,
                "pratibha_parv_sheets" to 5L,
                "competency_assessments" to 2L,
                "school_settings" to 4L,
                "counseling_records" to 0L,
                "security_audit_logs" to 10L
            ),
            examsByModule = emptyMap(),
            firebaseCounts = mapOf(
                "students" to 2498L,
                "dakshata_marks_sheets" to -1L,
                "pratibha_parv_los" to -1L,
                "learning_outcomes" to 0L,
                "pratibha_parv_sheets" to 5L,
                "competency_assessments" to 2L,
                "exams" to 21L,
                "exam_marks" to 5L,
                "school_settings" to 2L,
                "counseling_records" to 0L,
                "security_audit_logs" to 4L
            ),
            firebaseErrors = mapOf(
                "dakshata_marks_sheets" to "PERMISSION_DENIED",
                "pratibha_parv_los" to "PERMISSION_DENIED",
                "audit_logs" to "PERMISSION_DENIED"
            ),
            backupSourceCounts = mapOf(
                "dakshata_marks_sheets" to 1,
                "pratibha_parv_los" to 24,
                "audit_logs" to 6
            )
        )
        assertTrue(parsed.ok)

        val dakRow = parsed.parities.first { it.tableKey == "dakshata_marks_sheets" }
        assertEquals(-1L, dakRow.firebaseCount)
        assertFalse(dakRow.isMatch)
        assertEquals("PERMISSION_DENIED", dakRow.firebaseErrorCode)
        assertTrue(dakRow.note.contains("PERMISSION_DENIED"))
        assertTrue(dakRow.note.contains("last backup: dakshata_marks_sheets=1"))

        val loRow = parsed.parities.first { it.tableKey == "lo_master_catalog" }
        assertEquals(-1L, loRow.firebaseCount) // must NOT silently collapse to 0!
        assertFalse(loRow.isMatch)
        assertEquals("PERMISSION_DENIED", loRow.firebaseErrorCode)
        assertTrue(loRow.note.contains("pratibha_parv_los (PERMISSION_DENIED)"))
        assertTrue(loRow.note.contains("learning_outcomes (0)"))
        assertTrue(loRow.note.contains("last backup: pratibha_parv_los=24"))

        val auditRow = parsed.parities.first { it.tableKey == "security_audit_logs" }
        assertTrue(auditRow.isInformational)
        assertEquals(4L, auditRow.firebaseCount)
        assertEquals("PERMISSION_DENIED", auditRow.firebaseErrorCode)
        assertTrue(auditRow.note.contains("audit_logs: PERMISSION_DENIED"))
        assertTrue(auditRow.note.contains("last backup: audit_logs=6"))

        val health = HostingerHealthCheckResult(
            checkedAtIso = "2026-12-24T12:00:00Z",
            apiUrl = "https://api.sandipanischool.in",
            apiReachable = true,
            databaseConnected = true,
            httpStatusCode = 200,
            tableParities = parsed.parities,
            errorMessage = parsed.errorMessage
        )
        assertFalse(health.canSafelySwitchToMysql)
        assertTrue(parsed.errorMessage.orEmpty().contains("error code"))
    }

    @Test
    fun `in-memory last backup source counts are stored and cleared on sign out`() {
        DatabaseProviderManager.recordLastBackupSourceCounts(mapOf("dakshata_marks_sheets" to 1, "pratibha_parv_los" to 24))
        assertEquals(24, DatabaseProviderManager.getLastBackupSourceCounts()["pratibha_parv_los"])
        DatabaseProviderManager.onUserSignOut()
        assertTrue(DatabaseProviderManager.getLastBackupSourceCounts().isEmpty())
    }
}
