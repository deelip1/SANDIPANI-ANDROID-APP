package com.example.data.migration

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.InetAddress
import java.net.URI
import java.util.Locale

enum class DataProviderMode(val wireValue: String, val labelHi: String, val labelEn: String) {
    FIREBASE("firebase", "Firebase Firestore (डिफ़ॉल्ट)", "Firebase Firestore (Default)"),
    MYSQL("mysql", "Hostinger MySQL API (Laravel 12)", "Hostinger MySQL API (Laravel 12)");

    companion object {
        fun fromWireValue(raw: String?): DataProviderMode =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: FIREBASE
    }
}

const val REQUIRED_STRICT_PARITY_COUNT = 3

data class TableCountParity(
    val tableKey: String,
    val labelHi: String,
    val firebaseCount: Long,
    val mysqlCount: Long,
    val isInformational: Boolean = false,
    val note: String = "",
    val firebaseErrorCode: String = ""
) {
    val isMatch: Boolean get() = firebaseCount >= 0L && mysqlCount >= 0L && firebaseCount == mysqlCount
    val diff: Long get() = mysqlCount - firebaseCount
}

data class HostingerHealthCheckResult(
    val checkedAtIso: String,
    val apiUrl: String,
    val apiReachable: Boolean,
    val databaseConnected: Boolean,
    val httpStatusCode: Int = 0,
    val latencyMs: Long = 0L,
    val tableParities: List<TableCountParity> = emptyList(),
    val errorMessage: String? = null
) {
    val strictParities: List<TableCountParity>
        get() = tableParities.filter { !it.isInformational }

    val informationalParities: List<TableCountParity>
        get() = tableParities.filter { it.isInformational }

    val hasParityMismatch: Boolean
        get() = strictParities.isNotEmpty() && strictParities.any { !it.isMatch }

    val canSafelySwitchToMysql: Boolean
        get() = apiReachable &&
            databaseConnected &&
            strictParities.size == REQUIRED_STRICT_PARITY_COUNT &&
            !hasParityMismatch
}

data class DataProviderState(
    val activeMode: DataProviderMode = DataProviderMode.FIREBASE,
    val configuredApiUrl: String = "",
    val hasSessionToken: Boolean = false,
    val isApiDegraded: Boolean = false,
    val degradedReasonHi: String = "",
    val lastHealthCheck: HostingerHealthCheckResult? = null,
    val lastSwitchedAtIso: String = "",
    val lastSwitchedBy: String = ""
)

/**
 * Volatile in-memory session store for optional Hostinger API Bearer tokens.
 * Tokens are NEVER written to SharedPreferences, DataStore, files, or logs,
 * and are wiped immediately on Logout or Rollback to Firebase.
 */
object HostingerSessionTokenStore {
    @Volatile
    private var activeBearerToken: String? = null

    fun setToken(rawToken: String?) {
        val cleaned = rawToken?.trim()?.removePrefix("Bearer ")?.removePrefix("bearer ")?.trim()
        activeBearerToken = cleaned?.takeIf { it.isNotEmpty() }
    }

    fun getToken(): String? = activeBearerToken

    fun hasToken(): Boolean = !activeBearerToken.isNullOrBlank()

    fun clear() {
        activeBearerToken = null
    }
}

/**
 * Strict URL validator for user/env-supplied Hostinger API base URLs.
 * Allows only valid public HTTPS endpoints to prevent cleartext transport and SSRF to loopback/private networks.
 */
object HostingerUrlValidator {

    private val BLOCKED_HOSTNAMES = setOf(
        "localhost",
        "localhost.localdomain",
        "metadata.google.internal",
        "metadata"
    )

    fun validateAndNormalize(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Hostinger API URL कॉन्फ़िगर नहीं है (HOSTINGER_API_URL सेट करें)।"))
        }
        val uri = runCatching { URI(trimmed) }.getOrElse {
            return Result.failure(IllegalArgumentException("अमान्य API URL प्रारूप।"))
        }
        val scheme = uri.scheme?.lowercase(Locale.US).orEmpty()
        if (scheme != "https") {
            return Result.failure(IllegalArgumentException("सुरक्षा नियम: केवल HTTPS API URL की अनुमति है।"))
        }
        if (uri.userInfo != null) {
            return Result.failure(IllegalArgumentException("URL में यूज़रनेम/पासवर्ड की अनुमति नहीं है।"))
        }
        val host = uri.host?.trim()?.lowercase(Locale.US).orEmpty()
        if (host.isBlank() || host in BLOCKED_HOSTNAMES || host.endsWith(".local")) {
            return Result.failure(IllegalArgumentException("लोकल/आंतरिक होस्ट URL अवरुद्ध है।"))
        }
        if (isLiteralPrivateOrLoopbackIp(host)) {
            return Result.failure(IllegalArgumentException("निजी या लूपबैक IP पता अनुमत नहीं है।"))
        }
        return Result.success(trimmed)
    }

    private fun isLiteralPrivateOrLoopbackIp(host: String): Boolean {
        val stripped = host.trimStart('[').trimEnd(']')
        val looksLikeIp = stripped.all { it.isDigit() || it == '.' || it == ':' || it in 'a'..'f' } &&
            (stripped.contains('.') || stripped.contains(':'))
        if (!looksLikeIp) return false
        return runCatching {
            val addr = InetAddress.getByName(stripped)
            addr.isAnyLocalAddress ||
                addr.isLoopbackAddress ||
                addr.isLinkLocalAddress ||
                addr.isSiteLocalAddress ||
                addr.isMulticastAddress ||
                // Block 169.254.0.0/16 cloud metadata explicitly
                (addr.address.size == 4 &&
                    (addr.address[0].toInt() and 0xFF) == 169 &&
                    (addr.address[1].toInt() and 0xFF) == 254)
        }.getOrDefault(false)
    }
}

/**
 * Single Data Provider Switch (`firebase` default | `mysql` Hostinger Laravel 12 API)
 * with auto-degraded detection and 1-click Rollback back to Firebase.
 * Only non-secret mode & URL override are persisted locally; Bearer tokens stay strictly in memory.
 */
object DatabaseProviderManager {

    private const val PREFS_NAME = "sandipani_data_provider_prefs"
    private const val KEY_ACTIVE_MODE = "active_mode"
    private const val KEY_API_URL_OVERRIDE = "api_url_override"
    private const val KEY_LAST_SWITCHED_AT = "last_switched_at_iso"
    private const val KEY_LAST_SWITCHED_BY = "last_switched_by"

    private val _state = MutableStateFlow(
        DataProviderState(
            activeMode = DataProviderMode.FIREBASE,
            configuredApiUrl = defaultEnvApiUrl(),
            hasSessionToken = HostingerSessionTokenStore.hasToken()
        )
    )
    val state: StateFlow<DataProviderState> = _state.asStateFlow()

    @Volatile
    private var appPrefsContext: Context? = null

    @Volatile
    private var lastBackupSourceCounts: Map<String, Int> = emptyMap()

    fun recordLastBackupSourceCounts(counts: Map<String, Int>) {
        lastBackupSourceCounts = counts.toMap()
    }

    fun getLastBackupSourceCounts(): Map<String, Int> = lastBackupSourceCounts

    fun defaultEnvApiUrl(): String =
        runCatching { BuildConfig.HOSTINGER_API_URL.trim().trimEnd('/') }.getOrDefault("")

    fun init(context: Context) {
        val appCtx = context.applicationContext
        appPrefsContext = appCtx
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedMode = DataProviderMode.fromWireValue(prefs.getString(KEY_ACTIVE_MODE, DataProviderMode.FIREBASE.wireValue))
        val overrideUrl = prefs.getString(KEY_API_URL_OVERRIDE, "").orEmpty().trim().trimEnd('/')
        val resolvedUrl = overrideUrl.ifBlank { defaultEnvApiUrl() }
        val lastAt = prefs.getString(KEY_LAST_SWITCHED_AT, "").orEmpty()
        val lastBy = prefs.getString(KEY_LAST_SWITCHED_BY, "").orEmpty()

        // If MySQL was persisted without a valid HTTPS URL, safely fall back to Firebase
        val safeMode = if (savedMode == DataProviderMode.MYSQL && HostingerUrlValidator.validateAndNormalize(resolvedUrl).isFailure) {
            prefs.edit().putString(KEY_ACTIVE_MODE, DataProviderMode.FIREBASE.wireValue).apply()
            DataProviderMode.FIREBASE
        } else {
            savedMode
        }

        _state.update {
            it.copy(
                activeMode = safeMode,
                configuredApiUrl = resolvedUrl,
                hasSessionToken = HostingerSessionTokenStore.hasToken(),
                lastSwitchedAtIso = lastAt,
                lastSwitchedBy = lastBy
            )
        }
    }

    fun updateApiUrlOverride(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) {
            val envUrl = defaultEnvApiUrl()
            appPrefsContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                ?.edit()
                ?.remove(KEY_API_URL_OVERRIDE)
                ?.apply()
            _state.update { it.copy(configuredApiUrl = envUrl, lastHealthCheck = null) }
            return Result.success(envUrl)
        }
        val validated = HostingerUrlValidator.validateAndNormalize(trimmed).getOrElse {
            return Result.failure(it)
        }
        appPrefsContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_API_URL_OVERRIDE, validated)
            ?.apply()
        _state.update { it.copy(configuredApiUrl = validated, lastHealthCheck = null) }
        return Result.success(validated)
    }

    fun setSessionBearerToken(rawToken: String?) {
        HostingerSessionTokenStore.setToken(rawToken)
        _state.update { it.copy(hasSessionToken = HostingerSessionTokenStore.hasToken()) }
    }

    fun clearSessionBearerToken() {
        HostingerSessionTokenStore.clear()
        _state.update { it.copy(hasSessionToken = false) }
    }

    fun recordHealthCheck(result: HostingerHealthCheckResult) {
        _state.update { current ->
            val degraded = current.activeMode == DataProviderMode.MYSQL &&
                (!result.apiReachable || !result.databaseConnected || result.httpStatusCode >= 500)
            current.copy(
                lastHealthCheck = result,
                isApiDegraded = degraded,
                degradedReasonHi = if (degraded) {
                    result.errorMessage ?: "Hostinger MySQL API अस्थायी रूप से अनुपलब्ध है।"
                } else {
                    ""
                }
            )
        }
    }

    fun markApiDegraded(reasonHi: String) {
        _state.update { current ->
            if (current.activeMode != DataProviderMode.MYSQL) current
            else current.copy(isApiDegraded = true, degradedReasonHi = reasonHi)
        }
    }

    fun clearDegradedState() {
        _state.update { it.copy(isApiDegraded = false, degradedReasonHi = "") }
    }

    /**
     * Switches to Hostinger MySQL ONLY after a passing live `/api/health` + exact count parity check.
     */
    fun switchToMysqlMode(actorName: String, nowIso: String): Result<Unit> {
        val current = _state.value
        val validUrl = HostingerUrlValidator.validateAndNormalize(current.configuredApiUrl)
            .getOrElse { return Result.failure(it) }
        val health = current.lastHealthCheck
            ?: return Result.failure(IllegalStateException("स्विच से पहले लाइव /api/health जाँच अनिवार्य है।"))
        if (!health.apiReachable || !health.databaseConnected) {
            return Result.failure(IllegalStateException("Hostinger API या MySQL डेटाबेस कनेक्शन उपलब्ध नहीं है।"))
        }
        if (health.hasParityMismatch || health.strictParities.size != REQUIRED_STRICT_PARITY_COUNT) {
            return Result.failure(
                IllegalStateException("मुख्य मॉड्यूल संख्या (students, dakshata_marks_sheets, lo_master_catalog) Firebase से मेल नहीं खाती। स्विच अवरुद्ध किया गया।")
            )
        }
        if (!health.apiUrl.equals(validUrl, ignoreCase = true)) {
            return Result.failure(IllegalStateException("API URL बदला गया है — कृपया दोबारा Health Check चलाएँ।"))
        }

        appPrefsContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_ACTIVE_MODE, DataProviderMode.MYSQL.wireValue)
            ?.putString(KEY_LAST_SWITCHED_AT, nowIso)
            ?.putString(KEY_LAST_SWITCHED_BY, actorName)
            ?.apply()

        _state.update {
            it.copy(
                activeMode = DataProviderMode.MYSQL,
                isApiDegraded = false,
                degradedReasonHi = "",
                lastSwitchedAtIso = nowIso,
                lastSwitchedBy = actorName
            )
        }
        return Result.success(Unit)
    }

    /**
     * Instant 1-Click Rollback back to Firebase Firestore (zero-downtime safety valve).
     */
    fun rollbackToFirebase(actorName: String, nowIso: String, clearToken: Boolean = false) {
        if (clearToken) {
            HostingerSessionTokenStore.clear()
        }
        appPrefsContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_ACTIVE_MODE, DataProviderMode.FIREBASE.wireValue)
            ?.putString(KEY_LAST_SWITCHED_AT, nowIso)
            ?.putString(KEY_LAST_SWITCHED_BY, actorName)
            ?.apply()

        _state.update {
            it.copy(
                activeMode = DataProviderMode.FIREBASE,
                hasSessionToken = HostingerSessionTokenStore.hasToken(),
                isApiDegraded = false,
                degradedReasonHi = "",
                lastSwitchedAtIso = nowIso,
                lastSwitchedBy = actorName
            )
        }
    }

    fun onUserSignOut() {
        HostingerSessionTokenStore.clear()
        lastBackupSourceCounts = emptyMap()
        _state.update { it.copy(hasSessionToken = false) }
    }

    val isUsingMysql: Boolean
        get() = _state.value.activeMode == DataProviderMode.MYSQL
}
