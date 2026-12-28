package com.example.data.migration

import android.util.Log
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Lightweight HTTPS client for the Hostinger Laravel 12 MySQL API.
 * Uses only standard `HttpURLConnection` (no extra Gradle dependencies), enforces strict HTTPS + SSRF checks,
 * checks public connectivity via GET `/api/health` (`{ "ok": true, "db_connected": true }`),
 * fetches parity counts via authenticated GET `/api/admin/migration-status` using the volatile in-memory Bearer token,
 * and marks `DatabaseProviderManager` degraded automatically on network errors or HTTP 5xx responses.
 */
object HostingerApiClient {

    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 12_000
    const val MISSING_TOKEN_HINT_HI =
        "Connectivity OK — डेटा मिलान जाँचने के लिए Admin Bearer टोकन दर्ज करें।"

    fun nowIsoUtc(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }

    private data class HttpResponse(
        val code: Int,
        val body: String,
        val latencyMs: Long
    )

    private fun executeGet(urlString: String, bearerToken: String?): HttpResponse {
        val startMs = System.currentTimeMillis()
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
            }
            val code = conn.responseCode
            val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
            val bodyText = runCatching {
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            return HttpResponse(code = code, body = bodyText, latencyMs = latency)
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    suspend fun runLiveHealthCheck(
        rawBaseUrl: String,
        firebaseCounts: Map<String, Long>,
        firebaseErrors: Map<String, String> = emptyMap(),
        backupSourceCounts: Map<String, Int> = emptyMap()
    ): HostingerHealthCheckResult = withContext(Dispatchers.IO) {
        val checkedAt = nowIsoUtc()
        val validatedUrl = HostingerUrlValidator.validateAndNormalize(rawBaseUrl).getOrElse { err ->
            val res = HostingerHealthCheckResult(
                checkedAtIso = checkedAt,
                apiUrl = rawBaseUrl.trim(),
                apiReachable = false,
                databaseConnected = false,
                errorMessage = err.message ?: "अमान्य Hostinger API URL।"
            )
            DatabaseProviderManager.recordHealthCheck(res)
            return@withContext res
        }

        // Step 1: Public connectivity check — GET /api/health (no Bearer token sent; expects { "ok": true, "db_connected": true })
        val healthResp = try {
            executeGet("$validatedUrl/api/health", bearerToken = null)
        } catch (io: IOException) {
            val msg = "नेटवर्क त्रुटि: Hostinger API से संपर्क नहीं हो सका (${io.localizedMessage ?: "Connection failed"})।"
            DatabaseProviderManager.markApiDegraded(msg)
            val res = HostingerHealthCheckResult(
                checkedAtIso = checkedAt,
                apiUrl = validatedUrl,
                apiReachable = false,
                databaseConnected = false,
                errorMessage = msg
            )
            DatabaseProviderManager.recordHealthCheck(res)
            return@withContext res
        } catch (e: Exception) {
            val res = HostingerHealthCheckResult(
                checkedAtIso = checkedAt,
                apiUrl = validatedUrl,
                apiReachable = false,
                databaseConnected = false,
                errorMessage = e.localizedMessage ?: "Health Check में अप्रत्याशित त्रुटि।"
            )
            DatabaseProviderManager.recordHealthCheck(res)
            return@withContext res
        }

        if (healthResp.code >= 500) {
            val msg = "Hostinger API सर्वर त्रुटि (HTTP ${healthResp.code})। अस्थायी रूप से अनुपलब्ध।"
            DatabaseProviderManager.markApiDegraded(msg)
            val res = HostingerHealthCheckResult(
                checkedAtIso = checkedAt,
                apiUrl = validatedUrl,
                apiReachable = false,
                databaseConnected = false,
                httpStatusCode = healthResp.code,
                latencyMs = healthResp.latencyMs,
                errorMessage = msg
            )
            DatabaseProviderManager.recordHealthCheck(res)
            return@withContext res
        }

        if (healthResp.code !in 200..299) {
            val msg = when (healthResp.code) {
                404 -> "/api/health एंडपॉइंट नहीं मिला (HTTP 404)।"
                else -> "/api/health जाँच विफल (HTTP ${healthResp.code})।"
            }
            val res = HostingerHealthCheckResult(
                checkedAtIso = checkedAt,
                apiUrl = validatedUrl,
                apiReachable = healthResp.code < 500,
                databaseConnected = false,
                httpStatusCode = healthResp.code,
                latencyMs = healthResp.latencyMs,
                errorMessage = msg
            )
            DatabaseProviderManager.recordHealthCheck(res)
            return@withContext res
        }

        val publicHealth = parsePublicHealthJson(healthResp.body)
        if (!publicHealth.apiOk || !publicHealth.dbConnected) {
            val res = HostingerHealthCheckResult(
                checkedAtIso = checkedAt,
                apiUrl = validatedUrl,
                apiReachable = publicHealth.apiOk,
                databaseConnected = publicHealth.dbConnected,
                httpStatusCode = healthResp.code,
                latencyMs = healthResp.latencyMs,
                errorMessage = publicHealth.errorMessage
            )
            DatabaseProviderManager.recordHealthCheck(res)
            return@withContext res
        }

        // Step 2: Authenticated parity counts — GET /api/admin/migration-status (requires in-memory Bearer token)
        val bearerToken = HostingerSessionTokenStore.getToken()
        if (bearerToken.isNullOrBlank()) {
            val res = HostingerHealthCheckResult(
                checkedAtIso = checkedAt,
                apiUrl = validatedUrl,
                apiReachable = true,
                databaseConnected = true,
                httpStatusCode = healthResp.code,
                latencyMs = healthResp.latencyMs,
                tableParities = emptyList(),
                errorMessage = MISSING_TOKEN_HINT_HI
            )
            DatabaseProviderManager.recordHealthCheck(res)
            return@withContext res
        }

        val statusResp = try {
            executeGet("$validatedUrl/api/admin/migration-status", bearerToken = bearerToken)
        } catch (io: IOException) {
            val msg = "नेटवर्क त्रुटि: /api/admin/migration-status से संपर्क नहीं हो सका (${io.localizedMessage ?: "Connection failed"})।"
            DatabaseProviderManager.markApiDegraded(msg)
            val res = HostingerHealthCheckResult(
                checkedAtIso = checkedAt,
                apiUrl = validatedUrl,
                apiReachable = true,
                databaseConnected = true,
                httpStatusCode = healthResp.code,
                latencyMs = healthResp.latencyMs,
                errorMessage = msg
            )
            DatabaseProviderManager.recordHealthCheck(res)
            return@withContext res
        } catch (e: Exception) {
            val res = HostingerHealthCheckResult(
                checkedAtIso = checkedAt,
                apiUrl = validatedUrl,
                apiReachable = true,
                databaseConnected = true,
                httpStatusCode = healthResp.code,
                latencyMs = healthResp.latencyMs,
                errorMessage = e.localizedMessage ?: "Migration status जाँच में अप्रत्याशित त्रुटि।"
            )
            DatabaseProviderManager.recordHealthCheck(res)
            return@withContext res
        }

        val totalLatency = healthResp.latencyMs + statusResp.latencyMs
        if (statusResp.code >= 500) {
            val msg = "Hostinger /api/admin/migration-status सर्वर त्रुटि (HTTP ${statusResp.code})।"
            DatabaseProviderManager.markApiDegraded(msg)
            val res = HostingerHealthCheckResult(
                checkedAtIso = checkedAt,
                apiUrl = validatedUrl,
                apiReachable = true,
                databaseConnected = true,
                httpStatusCode = statusResp.code,
                latencyMs = totalLatency,
                errorMessage = msg
            )
            DatabaseProviderManager.recordHealthCheck(res)
            return@withContext res
        }

        if (statusResp.code !in 200..299) {
            val msg = when (statusResp.code) {
                401, 403 -> "Admin Bearer टोकन अस्वीकृत (HTTP ${statusResp.code})। कृपया मान्य टोकन दर्ज करें।"
                404 -> "/api/admin/migration-status एंडपॉइंट नहीं मिला (HTTP 404)।"
                else -> "/api/admin/migration-status जाँच विफल (HTTP ${statusResp.code})।"
            }
            val res = HostingerHealthCheckResult(
                checkedAtIso = checkedAt,
                apiUrl = validatedUrl,
                apiReachable = true,
                databaseConnected = true,
                httpStatusCode = statusResp.code,
                latencyMs = totalLatency,
                errorMessage = msg
            )
            DatabaseProviderManager.recordHealthCheck(res)
            return@withContext res
        }

        val parsedStatus = parseMigrationStatusJson(
            bodyText = statusResp.body,
            firebaseCounts = firebaseCounts,
            firebaseErrors = firebaseErrors,
            backupSourceCounts = backupSourceCounts
        )
        val result = HostingerHealthCheckResult(
            checkedAtIso = checkedAt,
            apiUrl = validatedUrl,
            apiReachable = parsedStatus.ok,
            databaseConnected = true,
            httpStatusCode = statusResp.code,
            latencyMs = totalLatency,
            tableParities = parsedStatus.parities,
            errorMessage = parsedStatus.errorMessage
        )
        DatabaseProviderManager.recordHealthCheck(result)
        result
    }

    private const val PARITY_LOG_TAG = "HostingerParity"

    data class FirestoreParityCountsResult(
        val counts: Map<String, Long>,
        val errors: Map<String, String> = emptyMap()
    )

    private fun extractShortErrorCode(err: Throwable): String {
        return when (err) {
            is FirebaseFirestoreException -> err.code.name
            else -> err::class.java.simpleName.ifBlank { "ERROR" }.uppercase(Locale.US)
        }
    }

    /**
     * Fetches server-side aggregate counts (`getCountFromServer`) for the 3 strict parity modules
     * plus informational modules, aligned with `FirebaseBackupExporter.kt` collection names.
     * Logs and records exact short Firestore error codes instead of swallowing failures as `0` or `—`.
     */
    suspend fun fetchFirestoreLogicalParityCountsWithErrors(
        db: FirebaseFirestore,
        ownerId: String
    ): FirestoreParityCountsResult = withContext(Dispatchers.IO) {
        val cleanOwner = ownerId.trim()
        val errors = LinkedHashMap<String, String>()

        suspend fun countCol(colName: String, scopeByOwner: Boolean): Long {
            if (scopeByOwner && cleanOwner.isNotBlank()) {
                val scopedResult = runCatching {
                    db.collection(colName)
                        .whereEqualTo("ownerId", cleanOwner)
                        .count()
                        .get(AggregateSource.SERVER)
                        .await()
                        .count
                }
                if (scopedResult.isSuccess) {
                    val scopedCount = scopedResult.getOrThrow()
                    if (scopedCount > 0L) {
                        return scopedCount
                    }
                    // Guard against ownerId mismatches or docs missing ownerId (matches FirebaseBackupExporter unscoped reads)
                    val unscopedCheck = runCatching {
                        db.collection(colName)
                            .count()
                            .get(AggregateSource.SERVER)
                            .await()
                            .count
                    }
                    if (unscopedCheck.isSuccess) {
                        val unscopedCount = unscopedCheck.getOrThrow()
                        if (unscopedCount > 0L) {
                            Log.w(
                                PARITY_LOG_TAG,
                                "ownerId mismatch on $colName: scoped($cleanOwner)=0, unscoped=$unscopedCount"
                            )
                            return unscopedCount
                        }
                    } else {
                        val code = extractShortErrorCode(unscopedCheck.exceptionOrNull()!!)
                        Log.w(PARITY_LOG_TAG, "Unscoped 0-check on $colName denied ($code); keeping scoped=0")
                    }
                    return 0L
                }
                val scopedCode = extractShortErrorCode(scopedResult.exceptionOrNull()!!)
                val unscopedResult = runCatching {
                    db.collection(colName)
                        .count()
                        .get(AggregateSource.SERVER)
                        .await()
                        .count
                }
                if (unscopedResult.isSuccess) {
                    val count = unscopedResult.getOrThrow()
                    Log.w(PARITY_LOG_TAG, "Scoped count on $colName failed ($scopedCode); unscoped fallback=$count")
                    return count
                }
                val unscopedCode = extractShortErrorCode(unscopedResult.exceptionOrNull()!!)
                val shortCode = if (scopedCode == unscopedCode) scopedCode else "$scopedCode/$unscopedCode"
                Log.w(PARITY_LOG_TAG, "Count failed on $colName: scoped=$scopedCode unscoped=$unscopedCode")
                errors[colName] = shortCode
                return -1L
            }

            val directResult = runCatching {
                db.collection(colName)
                    .count()
                    .get(AggregateSource.SERVER)
                    .await()
                    .count
            }
            if (directResult.isSuccess) {
                return directResult.getOrThrow()
            }
            val code = extractShortErrorCode(directResult.exceptionOrNull()!!)
            Log.w(PARITY_LOG_TAG, "Count failed on $colName: $code")
            errors[colName] = code
            return -1L
        }

        suspend fun sumCols(keyName: String, cols: List<Pair<String, Boolean>>): Long {
            var sum = 0L
            var anyOk = false
            val failedCodes = LinkedHashSet<String>()
            for ((col, scoped) in cols) {
                val c = countCol(col, scoped)
                if (c >= 0L) {
                    sum += c
                    anyOk = true
                } else {
                    errors[col]?.let { failedCodes.add(it) }
                }
            }
            if (!anyOk && failedCodes.isNotEmpty()) {
                errors[keyName] = failedCodes.joinToString(",")
            }
            return if (anyOk) sum else -1L
        }

        val counts = LinkedHashMap<String, Long>()
        counts["students"] = countCol("students", true)
        counts["pratibha_parv_sheets"] = countCol("pratibha_parv_sheets", true)
        counts["dakshata_marks_sheets"] = countCol("dakshata_marks_sheets", true)
        counts["competency_assessments"] = countCol("competency_assessments", true)
        counts["pratibha_parv_los"] = countCol("pratibha_parv_los", true)
        counts["learning_outcomes"] = countCol("learning_outcomes", true)

        val examCols = listOf(
            "pratibha_parv_exams" to true,
            "term_exam_schedules" to true,
            "dakshata_exams" to true,
            "mpbse_exam_configs" to false,
            "dakshata_exam_configs" to true
        )
        counts["exams"] = sumCols("exams", examCols)

        val markCols = listOf(
            "term_exam_marks" to true,
            "dakshata_marks_sheets" to true,
            "student_rubric_evaluations" to true,
            "competency_assessments" to true
        )
        counts["exam_marks"] = sumCols("exam_marks", markCols)

        counts["school_settings"] = countCol("school_settings", false)

        val counselingCols = listOf(
            "counseling_case_notes" to true,
            "ptm_counseling_records" to true,
            "student_psychometric_results" to true
        )
        counts["counseling_records"] = sumCols("counseling_records", counselingCols)

        val auditCols = listOf(
            "security_audit_logs" to true,
            "audit_logs" to true,
            "permission_audit_logs" to true
        )
        counts["security_audit_logs"] = sumCols("security_audit_logs", auditCols)

        FirestoreParityCountsResult(counts = counts, errors = errors)
    }

    /**
     * Backwards-compatible map-only wrapper around [fetchFirestoreLogicalParityCountsWithErrors].
     */
    suspend fun fetchFirestoreLogicalParityCounts(
        db: FirebaseFirestore,
        ownerId: String
    ): Map<String, Long> = fetchFirestoreLogicalParityCountsWithErrors(db, ownerId).counts

    internal data class ParsedPublicHealth(
        val apiOk: Boolean,
        val dbConnected: Boolean,
        val errorMessage: String?
    )

    internal data class ParsedMigrationStatus(
        val ok: Boolean,
        val parities: List<TableCountParity>,
        val errorMessage: String?
    )

    internal fun parsePublicHealthJson(bodyText: String): ParsedPublicHealth {
        if (bodyText.isBlank()) {
            return ParsedPublicHealth(
                apiOk = false,
                dbConnected = false,
                errorMessage = "/api/health से खाली उत्तर प्राप्त हुआ।"
            )
        }
        val json = runCatching { JSONObject(bodyText) }.getOrElse {
            return ParsedPublicHealth(
                apiOk = false,
                dbConnected = false,
                errorMessage = "/api/health उत्तर मान्य JSON नहीं है।"
            )
        }
        val statusStr = json.optString("status", "").lowercase(Locale.US)
        val apiOk = json.optBoolean("ok", statusStr == "ok" || statusStr == "healthy" || statusStr == "up")
        val dbStr = json.optString("database", "").lowercase(Locale.US)
        val dbConnected = json.optBoolean(
            "db_connected",
            json.optBoolean(
                "dbConnected",
                json.optBoolean("databaseConnected", dbStr == "connected" || dbStr == "ok" || dbStr == "up")
            )
        )
        val errorMsg = when {
            !apiOk -> "API स्थिति स्वस्थ नहीं है (${statusStr.ifBlank { "ok=false" }})।"
            !dbConnected -> "Hostinger MySQL डेटाबेस कनेक्टेड नहीं है (db_connected=false)।"
            else -> null
        }
        return ParsedPublicHealth(
            apiOk = apiOk,
            dbConnected = dbConnected,
            errorMessage = errorMsg
        )
    }

    private fun JSONObject?.optLongOrMissing(key: String): Long {
        if (this == null || !has(key) || isNull(key)) return -1L
        return when (val raw: Any? = opt(key)) {
            null -> -1L
            is Number -> raw.toLong()
            is String -> raw.trim().toLongOrNull() ?: -1L
            else -> -1L
        }
    }

    private fun JSONObject?.toLongMap(): Map<String, Long> {
        if (this == null) return emptyMap()
        val out = LinkedHashMap<String, Long>()
        val keys = keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = optLongOrMissing(k)
            if (v >= 0L) out[k] = v
        }
        return out
    }

    internal fun buildMigrationStatusParities(
        ok: Boolean,
        counts: Map<String, Long>,
        logicalCounts: Map<String, Long>,
        examsByModule: Map<String, Long>,
        firebaseCounts: Map<String, Long>,
        message: String = "",
        firebaseErrors: Map<String, String> = emptyMap(),
        backupSourceCounts: Map<String, Int> = emptyMap()
    ): ParsedMigrationStatus {
        if (!ok) {
            return ParsedMigrationStatus(
                ok = false,
                parities = emptyList(),
                errorMessage = message.ifBlank {
                    "/api/admin/migration-status ने ok=false लौटाया।"
                }
            )
        }

        fun backupFallbackHint(cols: List<String>): String {
            val found = cols.mapNotNull { col ->
                backupSourceCounts[col]?.let { "$col=$it" }
            }
            return if (found.isNotEmpty()) "last backup: ${found.joinToString(", ")}" else ""
        }

        fun appendErrAndBackup(baseNote: String, cols: List<String>, rowKey: String): Pair<String, String> {
            val errPairs = cols.mapNotNull { col ->
                firebaseErrors[col]?.takeIf { it.isNotBlank() }?.let { col to it }
            }
            val rowErr = firebaseErrors[rowKey]?.takeIf { it.isNotBlank() }.orEmpty()
            val shortCode = when {
                errPairs.isNotEmpty() -> errPairs.map { it.second }.distinct().joinToString(",")
                rowErr.isNotBlank() -> rowErr
                else -> ""
            }
            if (errPairs.isEmpty() && rowErr.isBlank()) {
                return baseNote to ""
            }
            val parts = mutableListOf<String>()
            if (baseNote.isNotBlank()) parts.add(baseNote)
            if (errPairs.isNotEmpty()) {
                parts.add("Firestore err: " + errPairs.joinToString(", ") { "${it.first}: ${it.second}" })
            } else {
                parts.add("Firestore err: $rowErr")
            }
            val backupHint = backupFallbackHint(errPairs.map { it.first }.ifEmpty { cols })
            if (backupHint.isNotBlank()) parts.add(backupHint)
            return parts.joinToString(" • ") to shortCode
        }

        val fbPpLos = firebaseCounts["pratibha_parv_los"] ?: -1L
        val fbLearningOutcomes = firebaseCounts["learning_outcomes"] ?: -1L
        val ppLosErr = firebaseErrors["pratibha_parv_los"]?.takeIf { it.isNotBlank() }
        val loOutErr = firebaseErrors["learning_outcomes"]?.takeIf { it.isNotBlank() }
        val hasExplicitLoCatalog = firebaseCounts.containsKey("lo_master_catalog")

        // Strictly fail lo_master_catalog (keep -1L, distinct from 0) if either constituent LO collection errored!
        val loHasConstituentError = ppLosErr != null || loOutErr != null ||
            (!hasExplicitLoCatalog && (fbPpLos < 0L || fbLearningOutcomes < 0L))
        val fbLoCatalog = when {
            hasExplicitLoCatalog -> firebaseCounts["lo_master_catalog"] ?: -1L
            loHasConstituentError -> -1L
            else -> fbPpLos + fbLearningOutcomes
        }
        val loBaseNote = when {
            fbPpLos >= 0L && fbLearningOutcomes >= 0L ->
                "pratibha_parv_los ($fbPpLos) + learning_outcomes ($fbLearningOutcomes)"
            fbPpLos >= 0L ->
                "pratibha_parv_los ($fbPpLos)"
            fbLearningOutcomes >= 0L ->
                "learning_outcomes ($fbLearningOutcomes)"
            else ->
                "pratibha_parv_los + learning_outcomes"
        }
        val (loNote, loErrCode) = if (loHasConstituentError && !hasExplicitLoCatalog) {
            val parts = mutableListOf<String>()
            parts.add(
                "pratibha_parv_los (${if (fbPpLos >= 0L) fbPpLos.toString() else ppLosErr ?: "MISSING"})"
            )
            parts.add(
                "learning_outcomes (${if (fbLearningOutcomes >= 0L) fbLearningOutcomes.toString() else loOutErr ?: "MISSING"})"
            )
            val errCodes = listOfNotNull(
                ppLosErr ?: ("MISSING".takeIf { fbPpLos < 0L }),
                loOutErr ?: ("MISSING".takeIf { fbLearningOutcomes < 0L })
            ).distinct().joinToString(",")
            val backupHint = backupFallbackHint(listOf("pratibha_parv_los", "learning_outcomes"))
            val text = buildString {
                append(parts.joinToString(" + "))
                if (backupHint.isNotBlank()) {
                    append(" • ")
                    append(backupHint)
                }
            }
            text to errCodes
        } else {
            loBaseNote to ""
        }

        val examsBreakdown = examsByModule.entries
            .filter { it.value >= 0L }
            .joinToString(", ") { "${it.key}: ${it.value}" }
        val examsBaseNote = buildString {
            append("mpbse_exam_configs → school_settings में संग्रहीत")
            if (examsBreakdown.isNotBlank()) {
                append(" • ")
                append(examsBreakdown)
            }
        }

        val (studentsNote, studentsErr) = appendErrAndBackup("", listOf("students"), "students")
        val (dakNote, dakErr) = appendErrAndBackup("", listOf("dakshata_marks_sheets"), "dakshata_marks_sheets")
        val (ppSheetNote, ppSheetErr) = appendErrAndBackup(
            "जिन शीट्स में 0 अंक दर्ज हैं वे exam_marks रो नहीं बनातीं",
            listOf("pratibha_parv_sheets"),
            "pratibha_parv_sheets"
        )
        val (compNote, compErr) = appendErrAndBackup("", listOf("competency_assessments"), "competency_assessments")
        val (examsNote, examsErr) = appendErrAndBackup(
            examsBaseNote,
            listOf(
                "pratibha_parv_exams",
                "term_exam_schedules",
                "dakshata_exams",
                "mpbse_exam_configs",
                "dakshata_exam_configs"
            ),
            "exams"
        )
        val (marksNote, marksErr) = appendErrAndBackup(
            "relational unpacked question/student rows",
            listOf("term_exam_marks", "dakshata_marks_sheets", "student_rubric_evaluations", "competency_assessments"),
            "exam_marks"
        )
        val (settingsNote, settingsErr) = appendErrAndBackup("", listOf("school_settings"), "school_settings")
        val (counselNote, counselErr) = appendErrAndBackup(
            "",
            listOf("counseling_case_notes", "ptm_counseling_records", "student_psychometric_results"),
            "counseling_records"
        )
        val (auditNote, auditErr) = appendErrAndBackup(
            "",
            listOf("security_audit_logs", "audit_logs", "permission_audit_logs"),
            "security_audit_logs"
        )

        val parities = listOf(
            // --- 3 Strict Parity Checks (Firebase vs Hostinger MySQL) ---
            TableCountParity(
                tableKey = "students",
                labelHi = "students",
                firebaseCount = firebaseCounts["students"] ?: -1L,
                mysqlCount = counts["students"] ?: -1L,
                isInformational = false,
                note = studentsNote,
                firebaseErrorCode = studentsErr
            ),
            TableCountParity(
                tableKey = "dakshata_marks_sheets",
                labelHi = "dakshata_marks_sheets",
                firebaseCount = firebaseCounts["dakshata_marks_sheets"] ?: -1L,
                mysqlCount = logicalCounts["dakshata_sheets"] ?: -1L,
                isInformational = false,
                note = dakNote,
                firebaseErrorCode = dakErr
            ),
            TableCountParity(
                tableKey = "lo_master_catalog",
                labelHi = "lo_master_catalog",
                firebaseCount = fbLoCatalog,
                mysqlCount = logicalCounts["lo_master_catalog"] ?: -1L,
                isInformational = false,
                note = loNote,
                firebaseErrorCode = loErrCode
            ),
            // --- 7 Informational / Unpacked Comparison Rows (do NOT block strict parity) ---
            TableCountParity(
                tableKey = "pratibha_parv_sheets",
                labelHi = "pratibha_parv_sheets",
                firebaseCount = firebaseCounts["pratibha_parv_sheets"] ?: -1L,
                mysqlCount = logicalCounts["pratibha_parv_sheets"] ?: -1L,
                isInformational = true,
                note = ppSheetNote,
                firebaseErrorCode = ppSheetErr
            ),
            TableCountParity(
                tableKey = "competency_assessments",
                labelHi = "competency_assessments",
                firebaseCount = firebaseCounts["competency_assessments"] ?: -1L,
                mysqlCount = logicalCounts["competency_assessments"] ?: -1L,
                isInformational = true,
                note = compNote,
                firebaseErrorCode = compErr
            ),
            TableCountParity(
                tableKey = "exams",
                labelHi = "exams (counts.exams)",
                firebaseCount = firebaseCounts["exams"] ?: -1L,
                mysqlCount = counts["exams"] ?: -1L,
                isInformational = true,
                note = examsNote,
                firebaseErrorCode = examsErr
            ),
            TableCountParity(
                tableKey = "exam_marks",
                labelHi = "exam_marks (unpacked)",
                firebaseCount = firebaseCounts["exam_marks"] ?: -1L,
                mysqlCount = counts["exam_marks"] ?: -1L,
                isInformational = true,
                note = marksNote,
                firebaseErrorCode = marksErr
            ),
            TableCountParity(
                tableKey = "school_settings",
                labelHi = "school_settings",
                firebaseCount = firebaseCounts["school_settings"] ?: -1L,
                mysqlCount = logicalCounts["school_settings"] ?: -1L,
                isInformational = true,
                note = settingsNote,
                firebaseErrorCode = settingsErr
            ),
            TableCountParity(
                tableKey = "counseling_records",
                labelHi = "counseling_records",
                firebaseCount = firebaseCounts["counseling_records"] ?: -1L,
                mysqlCount = logicalCounts["counseling_records"] ?: -1L,
                isInformational = true,
                note = counselNote,
                firebaseErrorCode = counselErr
            ),
            TableCountParity(
                tableKey = "security_audit_logs",
                labelHi = "security_audit_logs",
                firebaseCount = firebaseCounts["security_audit_logs"] ?: -1L,
                mysqlCount = logicalCounts["security_audit_logs"] ?: -1L,
                isInformational = true,
                note = auditNote,
                firebaseErrorCode = auditErr
            )
        )

        val strict = parities.filter { !it.isInformational }
        val errorMsg = when {
            strict.any { it.mysqlCount < 0L } ->
                "/api/admin/migration-status में सभी 3 मुख्य parity मान (students, dakshata_sheets, lo_master_catalog) उपलब्ध नहीं हैं।"
            strict.any { it.firebaseCount < 0L && it.firebaseErrorCode.isNotBlank() } ->
                "Firestore संख्या जाँच में त्रुटि मिली — नीचे दी गई पंक्तियों में सटीक error code देखें। डेटा सिंक/सत्यापन तक स्विच अवरुद्ध रहेगा।"
            strict.any { !it.isMatch } ->
                "मुख्य मॉड्यूल संख्या Firebase और Hostinger MySQL से मेल नहीं खाती — डेटा सिंक होने तक स्विच अवरुद्ध रहेगा।"
            else -> null
        }
        return ParsedMigrationStatus(
            ok = true,
            parities = parities,
            errorMessage = errorMsg
        )
    }

    internal fun parseMigrationStatusJson(
        bodyText: String,
        firebaseCounts: Map<String, Long>,
        firebaseErrors: Map<String, String> = emptyMap(),
        backupSourceCounts: Map<String, Int> = emptyMap()
    ): ParsedMigrationStatus {
        if (bodyText.isBlank()) {
            return ParsedMigrationStatus(
                ok = false,
                parities = emptyList(),
                errorMessage = "/api/admin/migration-status से खाली उत्तर प्राप्त हुआ।"
            )
        }
        val json = runCatching { JSONObject(bodyText) }.getOrElse {
            return ParsedMigrationStatus(
                ok = false,
                parities = emptyList(),
                errorMessage = "/api/admin/migration-status उत्तर मान्य JSON नहीं है।"
            )
        }
        val ok = json.optBoolean("ok", false)
        val countsObj = json.optJSONObject("counts") ?: json.optJSONObject("tables")
        val logicalObj = json.optJSONObject("logical_counts")
        val examsByModuleObj = logicalObj?.optJSONObject("exams_by_module")
        return buildMigrationStatusParities(
            ok = ok,
            counts = countsObj.toLongMap(),
            logicalCounts = logicalObj.toLongMap(),
            examsByModule = examsByModuleObj.toLongMap(),
            firebaseCounts = firebaseCounts,
            message = json.optString("message"),
            firebaseErrors = firebaseErrors,
            backupSourceCounts = backupSourceCounts
        )
    }
}
