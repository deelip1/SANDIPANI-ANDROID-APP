package com.example.data.migration

import android.content.Context
import com.example.data.model.BusRoute
import com.example.data.model.TimetableEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean

const val DEFAULT_HOSTINGER_SYNC_BASE_URL = "https://api.digieduportal.in"

enum class SyncBackendMode(val wireValue: String, val labelHi: String, val labelEn: String) {
    FIREBASE("firebase", "Firebase", "Firebase (Default)"),
    HOSTINGER_MYSQL("mysql", "Hostinger MySQL", "Hostinger MySQL");

    companion object {
        fun fromWireValue(raw: String?): SyncBackendMode =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: FIREBASE
    }
}

data class SyncModuleStatusInfo(
    val key: String,
    val count: Long,
    val lastUpdated: String
)

data class HostingerSyncStatusResult(
    val ok: Boolean,
    val serverTime: String,
    val modules: Map<String, SyncModuleStatusInfo>
)

data class HostingerSyncUiState(
    val backendMode: SyncBackendMode = SyncBackendMode.FIREBASE,
    val apiBaseUrl: String = DEFAULT_HOSTINGER_SYNC_BASE_URL,
    val hasToken: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncAt: String = "",
    val pendingPushCount: Int = 0,
    val statusBannerMessage: String? = null,
    val statusBannerIsError: Boolean = false,
    val lastPushSummary: String = "",
    val lastPullSummary: String = "",
    val cachedCounts: Map<String, Int> = emptyMap(),
    val syncStatusDiagnostics: HostingerSyncStatusResult? = null,
    val isLoadingDiagnostics: Boolean = false,
    val diagnosticsError: String? = null
)

sealed interface TwoWaySyncOutcome {
    data object AlreadyInProgress : TwoWaySyncOutcome
    data class Success(
        val serverTime: String,
        val pushedSummary: String,
        val pulledSummary: String,
        val messageHi: String
    ) : TwoWaySyncOutcome
    data class Failure(
        val httpCode: Int = 0,
        val messageHi: String
    ) : TwoWaySyncOutcome
}

/**
 * Two-way incremental sync service for the Hostinger Laravel 12 MySQL backend
 * (`https://api.digieduportal.in`) using Sanctum Bearer authentication.
 *
 * - Firebase mode remains the default and 100% untouched.
 * - Uses strict HTTPS + SSRF validation via [HostingerUrlValidator].
 * - Never wipes local cache on network/auth/server errors.
 * - Prevents duplicate concurrent sync taps via an atomic lock.
 * - Never logs Bearer tokens or student PII.
 */
object HostingerSyncManager {

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    const val MSG_SESSION_EXPIRED_HI = "सत्र समाप्त हो गया है — कृपया MySQL टोकन/लॉगिन पुनः जांचें।"
    const val MSG_OFFLINE_CACHE_HI = "ऑफ़लाइन मोड — कैश डेटा दिखाया जा रहा है, इंटरनेट आने पर पुनः सिंक करें।"
    const val MSG_FORBIDDEN_HI = "अनुमति अस्वीकृत (HTTP 403) — कृपया Admin Sanctum टोकन अधिकार जांचें।"

    private val syncInFlight = AtomicBoolean(false)

    @Volatile
    private var appContextRef: Context? = null

    private val _state = MutableStateFlow(HostingerSyncUiState())
    val state: StateFlow<HostingerSyncUiState> = _state.asStateFlow()

    fun init(context: Context) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        val mode = SecureSyncTokenStore.loadBackendMode(appCtx)
        val savedUrl = SecureSyncTokenStore.loadApiBaseUrl(appCtx)
            .ifBlank { DatabaseProviderManager.defaultEnvApiUrl() }
            .ifBlank { DEFAULT_HOSTINGER_SYNC_BASE_URL }
        val token = SecureSyncTokenStore.loadToken(appCtx)
        if (!token.isNullOrBlank()) {
            HostingerSessionTokenStore.setToken(token)
        }
        val lastSync = SecureSyncTokenStore.loadLastSyncAt(appCtx)
        val cachedCounts = runCatching { HostingerSyncLocalCache.getCachedCounts(appCtx) }.getOrDefault(emptyMap())
        val pendingCount = runCatching { HostingerSyncLocalCache.getPendingPushCount(appCtx) }.getOrDefault(0)
        _state.update {
            it.copy(
                backendMode = mode,
                apiBaseUrl = savedUrl,
                hasToken = !token.isNullOrBlank() || HostingerSessionTokenStore.hasToken(),
                lastSyncAt = lastSync,
                cachedCounts = cachedCounts,
                pendingPushCount = pendingCount
            )
        }
    }

    fun setBackendMode(context: Context, mode: SyncBackendMode) {
        SecureSyncTokenStore.saveBackendMode(context, mode)
        _state.update {
            it.copy(
                backendMode = mode,
                statusBannerMessage = if (mode == SyncBackendMode.FIREBASE) null else it.statusBannerMessage
            )
        }
    }

    fun updateApiBaseUrl(context: Context, rawUrl: String): Result<String> {
        val target = normalizeSyncBaseUrl(rawUrl.trim().ifBlank { DEFAULT_HOSTINGER_SYNC_BASE_URL })
        val validated = HostingerUrlValidator.validateAndNormalize(target).getOrElse {
            return Result.failure(it)
        }
        val normalized = normalizeSyncBaseUrl(validated)
        SecureSyncTokenStore.saveApiBaseUrl(context, normalized)
        _state.update { it.copy(apiBaseUrl = normalized) }
        return Result.success(normalized)
    }

    internal fun normalizeSyncBaseUrl(rawUrl: String): String {
        var cleaned = rawUrl.trim().trimEnd('/')
        while (cleaned.endsWith("/api", ignoreCase = true)) {
            cleaned = cleaned.dropLast(4).trimEnd('/')
        }
        return cleaned
    }

    fun saveSanctumToken(context: Context, rawToken: String) {
        SecureSyncTokenStore.saveToken(context, rawToken)
        HostingerSessionTokenStore.setToken(rawToken)
        DatabaseProviderManager.setSessionBearerToken(rawToken)
        _state.update {
            it.copy(
                hasToken = !SecureSyncTokenStore.loadToken(context).isNullOrBlank(),
                statusBannerMessage = null,
                statusBannerIsError = false
            )
        }
    }

    fun clearSanctumToken(context: Context) {
        SecureSyncTokenStore.clearToken(context)
        HostingerSessionTokenStore.clear()
        DatabaseProviderManager.clearSessionBearerToken()
        _state.update {
            it.copy(
                hasToken = false,
                syncStatusDiagnostics = null,
                diagnosticsError = null
            )
        }
    }

    fun dismissBanner() {
        _state.update { it.copy(statusBannerMessage = null, statusBannerIsError = false) }
    }

    fun onUserSignOut() {
        SecureSyncTokenStore.clearToken(appContextRef)
        _state.update {
            it.copy(
                hasToken = false,
                syncStatusDiagnostics = null,
                diagnosticsError = null
            )
        }
    }

    /**
     * Convenience overload for ViewModels without a Context reference.
     */
    fun recordLocalBusRouteChange(route: BusRoute) {
        recordLocalBusRouteChange(appContextRef, route)
    }

    /**
     * Records a locally saved/modified BusRoute so the next MySQL Push uploads it incrementally.
     * Safe no-op on errors — never impacts Firebase writes.
     */
    fun recordLocalBusRouteChange(context: Context?, route: BusRoute) {
        val ctx = context ?: appContextRef ?: return
        runCatching {
            val rec = SyncBusRouteRecord.fromBusRoute(route, HostingerApiClient.nowIsoUtc())
            HostingerSyncLocalCache.enqueueDirtyBusRoute(ctx, rec)
            val pending = HostingerSyncLocalCache.getPendingPushCount(ctx)
            val cached = HostingerSyncLocalCache.getCachedCounts(ctx)
            _state.update { it.copy(pendingPushCount = pending, cachedCounts = cached) }
        }
    }

    /**
     * Convenience overload for ViewModels without a Context reference.
     */
    fun recordLocalTimetableSlotChange(entry: TimetableEntry, session: String = "2026-27") {
        recordLocalTimetableSlotChange(appContextRef, entry, session)
    }

    /**
     * Records a locally saved/modified TimetableEntry so the next MySQL Push uploads it incrementally.
     * Safe no-op on errors — never impacts Firebase writes.
     */
    fun recordLocalTimetableSlotChange(
        context: Context?,
        entry: TimetableEntry,
        session: String = "2026-27"
    ) {
        val ctx = context ?: appContextRef ?: return
        runCatching {
            val rec = SyncTimetableSlotRecord.fromTimetableEntry(entry, session, HostingerApiClient.nowIsoUtc())
            HostingerSyncLocalCache.enqueueDirtyTimetableSlot(ctx, rec)
            val pending = HostingerSyncLocalCache.getPendingPushCount(ctx)
            val cached = HostingerSyncLocalCache.getCachedCounts(ctx)
            _state.update { it.copy(pendingPushCount = pending, cachedCounts = cached) }
        }
    }

    /**
     * Convenience overload for ViewModels without a Context reference.
     */
    fun recordLocalAttendanceChange(
        sessionId: String,
        dateIso: String,
        className: String,
        section: String,
        entries: Map<String, String>,
        markedByUid: String = "",
        markedByName: String = "",
        markedByRole: String = "",
        lockStatus: String = "DRAFT",
        approvalStatus: String = "PENDING_APPROVAL",
        recomputeCountsFromRecords: Boolean = false
    ) {
        recordLocalAttendanceChange(
            context = appContextRef,
            sessionId = sessionId,
            dateIso = dateIso,
            className = className,
            section = section,
            entries = entries,
            markedByUid = markedByUid,
            markedByName = markedByName,
            markedByRole = markedByRole,
            lockStatus = lockStatus,
            approvalStatus = approvalStatus,
            recomputeCountsFromRecords = recomputeCountsFromRecords
        )
    }

    /**
     * Records a locally saved/modified attendance session and all affected student entries
     * into the local MySQL dirty push queue (`attendance_sessions` and `attendance_records`)
     * with a fresh ISO-8601 UTC `updated_at` timestamp, and immediately updates `pendingPushCount`.
     * Safe no-op on errors — never impacts Firebase writes.
     */
    fun recordLocalAttendanceChange(
        context: Context?,
        sessionId: String,
        dateIso: String,
        className: String,
        section: String,
        entries: Map<String, String>,
        markedByUid: String = "",
        markedByName: String = "",
        markedByRole: String = "",
        lockStatus: String = "DRAFT",
        approvalStatus: String = "PENDING_APPROVAL",
        recomputeCountsFromRecords: Boolean = false
    ) {
        val ctx = context ?: appContextRef ?: return
        val cleanSessionId = sessionId.trim()
        if (cleanSessionId.isBlank() || entries.isEmpty()) return
        runCatching {
            val nowIso = HostingerApiClient.nowIsoUtc()
            var present = 0
            var absent = 0
            var leave = 0
            entries.values.forEach { rawStatus ->
                when (rawStatus.trim().uppercase(java.util.Locale.US)) {
                    "PRESENT" -> present++
                    "ABSENT" -> absent++
                    "LEAVE" -> leave++
                }
            }
            val sessionJson = HostingerSyncMergeEngine.buildAttendanceSessionJson(
                sessionId = cleanSessionId,
                dateIso = dateIso,
                className = className,
                section = section,
                totalStudents = entries.size,
                presentCount = present,
                absentCount = absent,
                leaveCount = leave,
                markedByUid = markedByUid,
                markedByName = markedByName,
                markedByRole = markedByRole,
                lockStatus = lockStatus,
                approvalStatus = approvalStatus,
                updatedAtIso = nowIso
            )
            val recordJsons = HostingerSyncMergeEngine.buildAttendanceRecordJsons(
                sessionId = cleanSessionId,
                dateIso = dateIso,
                className = className,
                section = section,
                entries = entries,
                updatedAtIso = nowIso
            )
            HostingerSyncLocalCache.enqueueDirtyAttendance(
                context = ctx,
                sessionObj = sessionJson,
                recordObjs = recordJsons,
                recomputeCountsFromRecords = recomputeCountsFromRecords
            )
            val pending = HostingerSyncLocalCache.getPendingPushCount(ctx)
            val cached = HostingerSyncLocalCache.getCachedCounts(ctx)
            _state.update { it.copy(pendingPushCount = pending, cachedCounts = cached) }
        }
    }

    /**
     * Convenience overload for ViewModels without a Context reference.
     */
    fun recordLocalSchoolHolidaysChange(holidayDatesIso: Set<String>) {
        recordLocalSchoolHolidaysChange(appContextRef, holidayDatesIso)
    }

    /**
     * Records the updated school holiday / non-working day calendar set into the local MySQL
     * dirty push queue (`school_holidays`) so both App and Hostinger Web portal stay in sync.
     * Safe no-op on errors — never impacts Firebase writes.
     */
    fun recordLocalSchoolHolidaysChange(context: Context?, holidayDatesIso: Set<String>) {
        val ctx = context ?: appContextRef ?: return
        runCatching {
            val nowIso = HostingerApiClient.nowIsoUtc()
            HostingerSyncLocalCache.enqueueDirtySchoolHolidays(
                context = ctx,
                holidayDatesIso = holidayDatesIso,
                updatedAtIso = nowIso
            )
            val pending = HostingerSyncLocalCache.getPendingPushCount(ctx)
            val cached = HostingerSyncLocalCache.getCachedCounts(ctx)
            _state.update { it.copy(pendingPushCount = pending, cachedCounts = cached) }
        }
    }

    private data class HttpResult(val code: Int, val body: String)

    private fun executeRequest(
        method: String,
        urlString: String,
        bearerToken: String,
        jsonBody: String? = null
    ): HttpResult {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $bearerToken")
                if (jsonBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
            }
            if (jsonBody != null) {
                conn.outputStream.use { out ->
                    out.write(jsonBody.toByteArray(StandardCharsets.UTF_8))
                    out.flush()
                }
            }
            val code = conn.responseCode
            val body = runCatching {
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            return HttpResult(code = code, body = body)
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    internal fun mapHttpOrNetworkErrorMessage(httpCode: Int, isNetworkOrTimeout: Boolean): String = when {
        isNetworkOrTimeout -> MSG_OFFLINE_CACHE_HI
        httpCode == 401 -> MSG_SESSION_EXPIRED_HI
        httpCode == 403 -> MSG_FORBIDDEN_HI
        httpCode == 404 -> "Hostinger Sync endpoint नहीं मिला (HTTP 404) — API Base URL जांचें।"
        httpCode == 422 -> "MySQL डेटा वैलिडेशन विफल (HTTP 422) — स्थानीय डेटा सुरक्षित रखा गया है।"
        httpCode >= 500 -> "Hostinger MySQL सर्वर त्रुटि (HTTP $httpCode) — कैश डेटा सुरक्षित दिखाया जा रहा है।"
        else -> "सिंक विफल (HTTP $httpCode) — कैश डेटा सुरक्षित दिखाया जा रहा है।"
    }

    private fun resolveToken(context: Context): String? =
        SecureSyncTokenStore.loadToken(context)?.takeIf { it.isNotBlank() }
            ?: HostingerSessionTokenStore.getToken()?.takeIf { it.isNotBlank() }

    private fun resolveValidatedBaseUrl(context: Context): Result<String> {
        val raw = _state.value.apiBaseUrl
            .ifBlank { SecureSyncTokenStore.loadApiBaseUrl(context) }
            .ifBlank { DEFAULT_HOSTINGER_SYNC_BASE_URL }
        return HostingerUrlValidator.validateAndNormalize(normalizeSyncBaseUrl(raw))
            .map(::normalizeSyncBaseUrl)
    }

    /**
     * Calls `GET /api/sync/status` to refresh live server row counts for the Super Admin Sync Status card.
     */
    suspend fun fetchSyncStatus(context: Context): Result<HostingerSyncStatusResult> = withContext(Dispatchers.IO) {
        val baseUrl = resolveValidatedBaseUrl(context).getOrElse { err ->
            val msg = err.message ?: "अमान्य Hostinger API URL।"
            _state.update { it.copy(isLoadingDiagnostics = false, diagnosticsError = msg) }
            return@withContext Result.failure(err)
        }
        val token = resolveToken(context)
        if (token.isNullOrBlank()) {
            _state.update { it.copy(isLoadingDiagnostics = false, diagnosticsError = MSG_SESSION_EXPIRED_HI) }
            return@withContext Result.failure(IllegalStateException(MSG_SESSION_EXPIRED_HI))
        }

        _state.update { it.copy(isLoadingDiagnostics = true, diagnosticsError = null) }
        val resp = try {
            executeRequest("GET", "$baseUrl/api/sync/status", token)
        } catch (_: SocketTimeoutException) {
            _state.update { it.copy(isLoadingDiagnostics = false, diagnosticsError = MSG_OFFLINE_CACHE_HI) }
            return@withContext Result.failure(IOException(MSG_OFFLINE_CACHE_HI))
        } catch (_: IOException) {
            _state.update { it.copy(isLoadingDiagnostics = false, diagnosticsError = MSG_OFFLINE_CACHE_HI) }
            return@withContext Result.failure(IOException(MSG_OFFLINE_CACHE_HI))
        }

        if (resp.code !in 200..299) {
            val msg = mapHttpOrNetworkErrorMessage(resp.code, isNetworkOrTimeout = false)
            _state.update { it.copy(isLoadingDiagnostics = false, diagnosticsError = msg) }
            return@withContext Result.failure(IllegalStateException(msg))
        }

        val parsed = parseSyncStatusJson(resp.body)
        if (parsed == null || !parsed.ok) {
            val msg = "Sync Status उत्तर मान्य नहीं है।"
            _state.update { it.copy(isLoadingDiagnostics = false, diagnosticsError = msg) }
            return@withContext Result.failure(IllegalStateException(msg))
        }

        _state.update {
            it.copy(
                isLoadingDiagnostics = false,
                syncStatusDiagnostics = parsed,
                diagnosticsError = null
            )
        }
        Result.success(parsed)
    }

    /**
     * Executes the safe 2-step incremental sync:
     * 1) Push pending local `bus_routes` and `timetable_slots` to `POST /api/sync/push`.
     * 2) Pull remote deltas from `GET /api/sync/pull?since=<last_sync_at>` (omitted on first full sync).
     * 3) Merge into local cache using Last-Write-Wins and save `server_time` as `last_sync_at`.
     */
    suspend fun performTwoWaySync(context: Context): TwoWaySyncOutcome = withContext(Dispatchers.IO) {
        if (!syncInFlight.compareAndSet(false, true)) {
            return@withContext TwoWaySyncOutcome.AlreadyInProgress
        }
        _state.update { it.copy(isSyncing = true) }
        try {
            val baseUrl = resolveValidatedBaseUrl(context).getOrElse { err ->
                val msg = err.message ?: "अमान्य Hostinger API URL।"
                _state.update { it.copy(statusBannerMessage = msg, statusBannerIsError = true) }
                return@withContext TwoWaySyncOutcome.Failure(messageHi = msg)
            }
            val token = resolveToken(context)
            if (token.isNullOrBlank()) {
                _state.update {
                    it.copy(
                        hasToken = false,
                        statusBannerMessage = MSG_SESSION_EXPIRED_HI,
                        statusBannerIsError = true
                    )
                }
                return@withContext TwoWaySyncOutcome.Failure(httpCode = 401, messageHi = MSG_SESSION_EXPIRED_HI)
            }

            // Step A: Push locally created/modified bus_routes, timetable_slots, attendance_sessions, attendance_records, and optional school_holidays
            val dirtyRoutes = HostingerSyncLocalCache.readDirtyBusRoutes(context)
            val dirtySlots = HostingerSyncLocalCache.readDirtyTimetableSlots(context)
            val dirtyAttSessions = HostingerSyncLocalCache.readDirtyAttendanceSessions(context)
            val dirtyAttRecords = HostingerSyncLocalCache.readDirtyAttendanceRecords(context)
            val dirtyHolidays = HostingerSyncLocalCache.readDirtySchoolHolidays(context)
            var pushSummary = "Push: 0 local changes"
            var pushedTotal = 0
            if (dirtyRoutes.isNotEmpty() || dirtySlots.isNotEmpty() || dirtyAttSessions.isNotEmpty() || dirtyAttRecords.isNotEmpty() || dirtyHolidays.isNotEmpty()) {
                val payload = JSONObject().apply {
                    put("bus_routes", JSONArray().apply { dirtyRoutes.forEach { put(it.toJson()) } })
                    put("timetable_slots", JSONArray().apply { dirtySlots.forEach { put(it.toJson()) } })
                    put("attendance_sessions", JSONArray().apply { dirtyAttSessions.forEach { put(it) } })
                    put("attendance_records", JSONArray().apply { dirtyAttRecords.forEach { put(it) } })
                    // Include school_holidays only when modified so existing Laravel servers stay 100% compatible.
                    if (dirtyHolidays.isNotEmpty()) {
                        put("school_holidays", JSONArray().apply { dirtyHolidays.forEach { put(it) } })
                    }
                }
                val pushResp = try {
                    executeRequest("POST", "$baseUrl/api/sync/push", token, payload.toString())
                } catch (_: IOException) {
                    _state.update { it.copy(statusBannerMessage = MSG_OFFLINE_CACHE_HI, statusBannerIsError = true) }
                    return@withContext TwoWaySyncOutcome.Failure(messageHi = MSG_OFFLINE_CACHE_HI)
                }

                val pushJson = runCatching { JSONObject(pushResp.body) }.getOrNull()
                if (pushResp.code !in 200..201) {
                    val msg = mapHttpOrNetworkErrorMessage(pushResp.code, isNetworkOrTimeout = false)
                    _state.update { it.copy(statusBannerMessage = msg, statusBannerIsError = true) }
                    return@withContext TwoWaySyncOutcome.Failure(httpCode = pushResp.code, messageHi = msg)
                }

                if (!HostingerSyncMergeEngine.isPushResponseSuccessful(pushResp.code, pushJson?.optBoolean("ok", false) == true)) {
                    val msg = pushJson?.optString("message").orEmpty()
                        .ifBlank { "MySQL Push अस्वीकृत — स्थानीय डेटा सुरक्षित रखा गया है।" }
                    _state.update { it.copy(statusBannerMessage = msg, statusBannerIsError = true) }
                    return@withContext TwoWaySyncOutcome.Failure(httpCode = pushResp.code, messageHi = msg)
                }

                fun holidayKeyOf(obj: JSONObject): String =
                    obj.optString("holiday_date")
                        .ifBlank { obj.optString("date") }
                        .ifBlank { obj.optString("id") }
                        .trim()

                HostingerSyncLocalCache.removePushedDirtyItems(
                    context = context,
                    pushedBusRouteKeys = dirtyRoutes.map { it.uniqueKey }.toSet(),
                    pushedTimetableKeys = dirtySlots.map { it.uniqueKey }.toSet(),
                    pushedAttendanceSessionKeys = dirtyAttSessions.map(HostingerSyncMergeEngine::attendanceSessionKey).toSet(),
                    pushedAttendanceRecordKeys = dirtyAttRecords.map(HostingerSyncMergeEngine::attendanceRecordKey).toSet(),
                    pushedHolidayKeys = dirtyHolidays.map(::holidayKeyOf).filter { it.isNotBlank() }.toSet(),
                    pushedBusRouteTimestamps = dirtyRoutes.associate {
                        it.uniqueKey to HostingerSyncMergeEngine.parseTimestampMillis(it.updatedAt)
                    },
                    pushedTimetableTimestamps = dirtySlots.associate {
                        it.uniqueKey to HostingerSyncMergeEngine.parseTimestampMillis(it.updatedAt)
                    },
                    pushedAttendanceSessionTimestamps = dirtyAttSessions.associate {
                        HostingerSyncMergeEngine.attendanceSessionKey(it) to HostingerSyncMergeEngine.parseTimestampMillis(
                            it.optString("updated_at").ifBlank { it.optString("updatedAt") }
                        )
                    },
                    pushedAttendanceRecordTimestamps = dirtyAttRecords.associate {
                        HostingerSyncMergeEngine.attendanceRecordKey(it) to HostingerSyncMergeEngine.parseTimestampMillis(
                            it.optString("updated_at").ifBlank { it.optString("updatedAt") }
                        )
                    },
                    pushedHolidayTimestamps = dirtyHolidays.mapNotNull { obj ->
                        val k = holidayKeyOf(obj)
                        if (k.isBlank()) null
                        else k to HostingerSyncMergeEngine.parseTimestampMillis(
                            obj.optString("updated_at").ifBlank { obj.optString("updatedAt") }
                        )
                    }.toMap()
                )
                val summaryObj = pushJson?.optJSONObject("summary")
                val pushedBus = summaryObj?.optInt("bus_routes", dirtyRoutes.size) ?: dirtyRoutes.size
                val pushedSlots = summaryObj?.optInt("timetable_slots", dirtySlots.size) ?: dirtySlots.size
                val pushedAttSessions = summaryObj?.optInt("attendance_sessions", dirtyAttSessions.size) ?: dirtyAttSessions.size
                val pushedAttRecords = summaryObj?.optInt("attendance_records", dirtyAttRecords.size) ?: dirtyAttRecords.size
                val pushedHolidays = if (dirtyHolidays.isNotEmpty()) {
                    summaryObj?.optInt("school_holidays", dirtyHolidays.size) ?: dirtyHolidays.size
                } else 0
                pushedTotal = pushedBus + pushedSlots + pushedAttSessions + pushedAttRecords + pushedHolidays
                pushSummary = if (pushedHolidays > 0) {
                    "Push: $pushedTotal (bus=$pushedBus, tt=$pushedSlots, att_sess=$pushedAttSessions, att_rec=$pushedAttRecords, hol=$pushedHolidays)"
                } else {
                    "Push: $pushedTotal (bus=$pushedBus, tt=$pushedSlots, att_sess=$pushedAttSessions, att_rec=$pushedAttRecords)"
                }
            }

            // Step B: Pull remote deltas since last_sync_at (omit `since` on first full sync)
            val lastSyncAt = SecureSyncTokenStore.loadLastSyncAt(context)
            val pullUrl = if (lastSyncAt.isNotBlank()) {
                val encoded = URLEncoder.encode(lastSyncAt, StandardCharsets.UTF_8.name())
                "$baseUrl/api/sync/pull?since=$encoded"
            } else {
                "$baseUrl/api/sync/pull"
            }

            val pullResp = try {
                executeRequest("GET", pullUrl, token)
            } catch (_: IOException) {
                _state.update { it.copy(statusBannerMessage = MSG_OFFLINE_CACHE_HI, statusBannerIsError = true) }
                return@withContext TwoWaySyncOutcome.Failure(messageHi = MSG_OFFLINE_CACHE_HI)
            }

            if (pullResp.code !in 200..299) {
                val msg = mapHttpOrNetworkErrorMessage(pullResp.code, isNetworkOrTimeout = false)
                _state.update { it.copy(statusBannerMessage = msg, statusBannerIsError = true) }
                return@withContext TwoWaySyncOutcome.Failure(httpCode = pullResp.code, messageHi = msg)
            }

            val parsedPull = parsePullResponseJson(pullResp.body)
            if (parsedPull == null || !parsedPull.ok) {
                val msg = "MySQL Pull उत्तर अमान्य था — कैश डेटा सुरक्षित रखा गया है।"
                _state.update { it.copy(statusBannerMessage = msg, statusBannerIsError = true) }
                return@withContext TwoWaySyncOutcome.Failure(httpCode = pullResp.code, messageHi = msg)
            }

            val updatedCacheCounts = HostingerSyncLocalCache.mergeAndPersistPulledData(
                context = context,
                busRoutes = parsedPull.busRoutes,
                timetableSlots = parsedPull.timetableSlots,
                busAssignments = parsedPull.busAssignments,
                attendanceSessions = parsedPull.attendanceSessions,
                attendanceRecords = parsedPull.attendanceRecords,
                counselingRecords = parsedPull.counselingRecords,
                schoolHolidays = parsedPull.schoolHolidays
            )

            // Step C: Checkpoint server_time as last_sync_at
            val newServerTime = parsedPull.serverTime.ifBlank { HostingerApiClient.nowIsoUtc() }
            SecureSyncTokenStore.saveLastSyncAt(context, newServerTime)

            val pulledTotal = parsedPull.busRoutes.size +
                parsedPull.timetableSlots.size +
                parsedPull.busAssignments.size +
                parsedPull.attendanceSessions.size +
                parsedPull.attendanceRecords.size +
                parsedPull.counselingRecords.size +
                parsedPull.schoolHolidays.size
            val pullSummary = if (parsedPull.schoolHolidays.isNotEmpty()) {
                "Pull: $pulledTotal (bus=${parsedPull.busRoutes.size}, tt=${parsedPull.timetableSlots.size}, att_sess=${parsedPull.attendanceSessions.size}, att_rec=${parsedPull.attendanceRecords.size}, hol=${parsedPull.schoolHolidays.size})"
            } else {
                "Pull: $pulledTotal (bus=${parsedPull.busRoutes.size}, tt=${parsedPull.timetableSlots.size}, att_sess=${parsedPull.attendanceSessions.size}, att_rec=${parsedPull.attendanceRecords.size})"
            }
            val msgHi = HostingerSyncMergeEngine.formatSyncSuccessMessage(pushedTotal, pulledTotal)

            _state.update {
                it.copy(
                    lastSyncAt = newServerTime,
                    pendingPushCount = HostingerSyncLocalCache.getPendingPushCount(context),
                    cachedCounts = updatedCacheCounts,
                    lastPushSummary = pushSummary,
                    lastPullSummary = pullSummary,
                    statusBannerMessage = null,
                    statusBannerIsError = false
                )
            }
            TwoWaySyncOutcome.Success(
                serverTime = newServerTime,
                pushedSummary = pushSummary,
                pulledSummary = pullSummary,
                messageHi = msgHi
            )
        } finally {
            syncInFlight.set(false)
            _state.update { it.copy(isSyncing = false) }
        }
    }

    internal data class ParsedPullPayload(
        val ok: Boolean,
        val serverTime: String,
        val busRoutes: List<SyncBusRouteRecord>,
        val timetableSlots: List<SyncTimetableSlotRecord>,
        val busAssignments: List<JSONObject>,
        val attendanceSessions: List<JSONObject>,
        val attendanceRecords: List<JSONObject>,
        val counselingRecords: List<JSONObject>,
        val schoolHolidays: List<JSONObject> = emptyList()
    )

    internal fun parseSyncStatusJson(body: String): HostingerSyncStatusResult? {
        if (body.isBlank()) return null
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val ok = json.optBoolean("ok", false)
        val serverTime = json.optString("server_time").orEmpty()
        val modulesObj = json.optJSONObject("modules")
        val modules = LinkedHashMap<String, SyncModuleStatusInfo>()
        if (modulesObj != null) {
            val keys = modulesObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val modObj = modulesObj.optJSONObject(key)
                if (modObj != null) {
                    modules[key] = SyncModuleStatusInfo(
                        key = key,
                        count = modObj.optLong("count", 0L),
                        lastUpdated = modObj.optString("last_updated").orEmpty()
                    )
                } else {
                    modules[key] = SyncModuleStatusInfo(
                        key = key,
                        count = modulesObj.optLong(key, 0L),
                        lastUpdated = ""
                    )
                }
            }
        }
        return HostingerSyncStatusResult(ok = ok, serverTime = serverTime, modules = modules)
    }

    internal fun parsePullResponseJson(body: String): ParsedPullPayload? {
        if (body.isBlank()) return null
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val ok = json.optBoolean("ok", false)
        val serverTime = json.optString("server_time").orEmpty()
        val dataObj = json.optJSONObject("data") ?: JSONObject()

        fun extractJsonObjects(key: String): List<JSONObject> {
            val arr = dataObj.optJSONArray(key) ?: return emptyList()
            val out = mutableListOf<JSONObject>()
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let(out::add)
            }
            return out
        }

        val busRoutes = extractJsonObjects("bus_routes").mapNotNull(SyncBusRouteRecord::fromJson)
        val timetableSlots = extractJsonObjects("timetable_slots").mapNotNull(SyncTimetableSlotRecord::fromJson)

        val holidayObjects = extractJsonObjects("school_holidays").ifEmpty {
            val rawDates = com.example.util.SchoolHolidayCalendarHelper.extractHolidayDatesFromJsonArray(
                dataObj.optJSONArray("school_holidays") ?: dataObj.optJSONArray("holiday_dates")
            )
            if (rawDates.isNotEmpty()) {
                com.example.util.SchoolHolidayCalendarHelper.buildHolidaySyncObjects(rawDates, serverTime)
            } else emptyList()
        }

        return ParsedPullPayload(
            ok = ok,
            serverTime = serverTime,
            busRoutes = busRoutes,
            timetableSlots = timetableSlots,
            busAssignments = extractJsonObjects("bus_student_assignments"),
            attendanceSessions = extractJsonObjects("attendance_sessions"),
            attendanceRecords = extractJsonObjects("attendance_records"),
            counselingRecords = extractJsonObjects("counseling_records"),
            schoolHolidays = holidayObjects
        )
    }
}
