package com.example.data.migration

import kotlinx.coroutines.Dispatchers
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
        firebaseCounts: Map<String, Long>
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

        val parsedStatus = parseMigrationStatusJson(statusResp.body, firebaseCounts)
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

    internal fun parseMigrationStatusJson(
        bodyText: String,
        firebaseCounts: Map<String, Long>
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
        if (!ok) {
            return ParsedMigrationStatus(
                ok = false,
                parities = emptyList(),
                errorMessage = json.optString("message").ifBlank {
                    "/api/admin/migration-status ने ok=false लौटाया।"
                }
            )
        }
        val countsObj = json.optJSONObject("counts") ?: json.optJSONObject("tables")
        val parities = listOf(
            TableCountParity(
                tableKey = "students",
                labelHi = "विद्यार्थी (students)",
                firebaseCount = firebaseCounts["students"] ?: -1L,
                mysqlCount = countsObj?.optLong("students", -1L) ?: -1L
            ),
            TableCountParity(
                tableKey = "exams",
                labelHi = "परीक्षाएँ (exams)",
                firebaseCount = firebaseCounts["exams"] ?: -1L,
                mysqlCount = countsObj?.optLong("exams", -1L) ?: -1L
            ),
            TableCountParity(
                tableKey = "exam_marks",
                labelHi = "अंक प्रविष्टियाँ (exam_marks)",
                firebaseCount = firebaseCounts["exam_marks"] ?: -1L,
                mysqlCount = countsObj?.optLong("exam_marks", -1L) ?: -1L
            )
        )
        val errorMsg = when {
            parities.any { it.mysqlCount < 0L } ->
                "/api/admin/migration-status में students / exams / exam_marks की संख्या उपलब्ध नहीं है।"
            parities.any { !it.isMatch } ->
                "Firebase और Hostinger MySQL रिकॉर्ड संख्या मेल नहीं खाती — डेटा सिंक होने तक स्विच अवरुद्ध रहेगा।"
            else -> null
        }
        return ParsedMigrationStatus(
            ok = ok,
            parities = parities,
            errorMessage = errorMsg
        )
    }
}
