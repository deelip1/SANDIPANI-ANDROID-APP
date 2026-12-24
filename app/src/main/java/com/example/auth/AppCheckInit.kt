package com.example.auth

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

private const val TAG = "AppCheckInit"

// Firebase SDK and runtime harness contract keys — do not rename.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

// Dedicated app-private marker store to distinguish an explicit AI Studio / CI harness debug token
// from a real physical phone running a sideloaded debug APK without a registered debug secret.
private const val HARNESS_PREFS_NAME = "com.example.appcheck.harness_state"
private const val HARNESS_TOKEN_KEY = "registered_harness_debug_token"

@Volatile
private var installedProviderSignature: String? = null

@Volatile
private var activeProviderLabel: String = "UNINITIALIZED"

enum class AiDiagnosticCode(val code: String, val userGuidanceHi: String) {
    ERR_APPCHECK_TOKEN_EXPIRED(
        code = "ERR_APPCHECK_TOKEN_EXPIRED",
        userGuidanceHi = "App Check टोकन समाप्त/अमान्य था। कृपया 'पुनः प्रयास करें' दबाएँ; यदि समस्या बनी रहे तो डिवाइस की दिनांक/समय (Automatic date & time) जाँचें।"
    ),
    ERR_APPCHECK_UNREGISTERED_APK(
        code = "ERR_APPCHECK_UNREGISTERED_APK",
        userGuidanceHi = "यह ऐप बिल्ड Firebase App Check / Play Integrity पर सत्यापित नहीं है। कृपया अधिकृत Play Store / School Release APK उपयोग करें या Firebase Console में App Check जांचें।"
    ),
    ERR_APPCHECK_CLOCK_SKEW(
        code = "ERR_APPCHECK_CLOCK_SKEW",
        userGuidanceHi = "डिवाइस की दिनांक/समय स्वचालित (Automatic Date & Time) नहीं है, जिससे सुरक्षा टोकन अस्वीकृत हो रहा है। कृपया फोन सेटिंग में Automatic Date & Time चालू करें।"
    ),
    ERR_API_KEY_BLOCKED(
        code = "ERR_API_KEY_BLOCKED",
        userGuidanceHi = "Firebase / AI सेवा अनुरोध अस्वीकृत हुआ (ERR_API_KEY_BLOCKED)। कृपया एडमिन से Firebase AI Logic व App Check अनुमतियाँ जांचने को कहें।"
    ),
    ERR_AI_CREDITS_DEPLETED(
        code = "ERR_AI_CREDITS_DEPLETED",
        userGuidanceHi = "AI स्कैनिंग सेवा के क्रेडिट/कोटा अभी समाप्त हैं। कृपया Admin/Principal को सूचित करें। तब तक आप नीचे दिए विकल्पों से प्रश्न व LO जोड़ सकते हैं।"
    ),
    ERR_AI_RATE_LIMIT(
        code = "ERR_AI_RATE_LIMIT",
        userGuidanceHi = "AI सेवा की अस्थायी उपयोग सीमा (Rate Limit) पूर्ण हुई है। कृपया कुछ क्षण बाद पुनः प्रयास करें या नीचे दिए गैर-AI विकल्प चुनें।"
    ),
    ERR_NETWORK_TIMEOUT(
        code = "ERR_NETWORK_TIMEOUT",
        userGuidanceHi = "AI विश्लेषण समय सीमा से अधिक चला (Timeout)। कृपया नेटवर्क जांचें और कम पृष्ठों के साथ पुनः प्रयास करें।"
    ),
    ERR_OFFLINE(
        code = "ERR_OFFLINE",
        userGuidanceHi = "इंटरनेट कनेक्शन उपलब्ध नहीं है। AI स्कैनर चलाने के लिए सक्रिय नेटवर्क आवश्यक है।"
    ),
    ERR_UNKNOWN(
        code = "ERR_UNKNOWN",
        userGuidanceHi = "AI सेवा अस्थायी रूप से अनुपलब्ध है। कृपया पुनः प्रयास करें।"
    )
}

data class AppCheckDiagnosticsSnapshot(
    val providerLabel: String,
    val buildType: String,
    val autoTimeEnabled: Boolean,
    val hasRecaptchaSiteKey: Boolean
)

/**
 * Configures Firebase App Check before any Compose UI, ViewModel, or Firebase AI Logic call.
 * Must be called from MainActivity.onCreate() with the launch [intent].
 *
 * Provider selection:
 * 1. Debug build WITH an explicit `FIREBASE_APPCHECK_DEBUG_TOKEN` extra (or a previously persisted
 *    harness debug token on the Streaming Emulator / CI): persists the token synchronously with
 *    `.commit()` and installs [DebugAppCheckProviderFactory].
 * 2. Physical Android device running a downloaded Debug APK (no harness debug token extra) OR
 *    Release build: installs [RecaptchaAppCheckProviderFactory] using the provisioned
 *    `recaptcha_site_key` resource so Gemini / Firebase AI Logic receives valid attestation tokens
 *    instead of an unregistered random debug UUID.
 */
@SuppressLint("ApplySharedPref", "DiscouragedApi")
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val siteKey = resolveRecaptchaSiteKey(context)

        if (BuildConfig.DEBUG) {
            val intentDebugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim().orEmpty()
            val harnessPrefs = context.getSharedPreferences(HARNESS_PREFS_NAME, Context.MODE_PRIVATE)
            val savedHarnessToken = harnessPrefs.getString(HARNESS_TOKEN_KEY, null)?.trim().orEmpty()
            val effectiveHarnessToken = intentDebugToken.ifEmpty { savedHarnessToken }

            if (effectiveHarnessToken.isNotEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val debugStorePrefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // CRITICAL: Synchronous commit() is mandatory so DebugAppCheckProviderFactory reads
                // the registered secret immediately before any Firebase AI Logic call runs.
                debugStorePrefs.edit()
                    .putString(DEBUG_SECRET_KEY, effectiveHarnessToken)
                    .commit()
                if (intentDebugToken.isNotEmpty() && intentDebugToken != savedHarnessToken) {
                    harnessPrefs.edit()
                        .putString(HARNESS_TOKEN_KEY, intentDebugToken)
                        .commit()
                }
                val signature = "DEBUG:$effectiveHarnessToken"
                if (installedProviderSignature != signature) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    installedProviderSignature = signature
                }
                activeProviderLabel = "DebugHarness"
                Log.d(TAG, "DebugAppCheckProviderFactory installed with harness debug secret.")
            } else if (!siteKey.isNullOrBlank()) {
                // Physical phone launching a downloaded debug APK from the launcher without a
                // harness debug token: use reCAPTCHA Enterprise attestation so Firebase App Check
                // does not fail with "Firebase App Check token is invalid."
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                ).edit().remove(DEBUG_SECRET_KEY).commit()

                installRecaptchaProvider(siteKey)
                activeProviderLabel = "RecaptchaEnterprise"
                Log.d(
                    TAG,
                    "No harness debug token found; installed RecaptchaAppCheckProviderFactory for real-device attestation."
                )
            } else {
                Log.w(TAG, "No debug token in Intent extra and no recaptcha_site_key found; falling back to DebugAppCheckProviderFactory.")
                if (installedProviderSignature != "DEBUG_FALLBACK") {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    installedProviderSignature = "DEBUG_FALLBACK"
                }
                activeProviderLabel = "DebugFallback"
            }
        } else {
            if (!siteKey.isNullOrBlank()) {
                installRecaptchaProvider(siteKey)
                activeProviderLabel = "RecaptchaEnterprise"
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for release build.")
            } else {
                activeProviderLabel = "MissingRecaptchaKey"
                Log.e(TAG, "recaptcha_site_key string resource not found or blank in release package.")
            }
        }
    } catch (t: Throwable) {
        Log.e(TAG, "Failed to initialize Firebase App Check", t)
    }
}

private fun installRecaptchaProvider(siteKey: String) {
    val signature = "RECAPTCHA:$siteKey"
    if (installedProviderSignature != signature) {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
        )
        installedProviderSignature = signature
    }
}

@SuppressLint("DiscouragedApi")
private fun resolveRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) return null
    return runCatching { context.getString(resId).trim() }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
}

/**
 * Runtime helper enforcing App Check token freshness & single force-refresh retry across all
 * Firebase AI Logic calls without ever weakening App Check enforcement or logging raw tokens.
 */
object AppCheckTokenHelper {

    fun isAutoTimeEnabled(context: Context?): Boolean {
        if (context == null) return true
        return runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME, 1) == 1
        }.getOrDefault(true)
    }

    fun getDiagnosticsSnapshot(context: Context?): AppCheckDiagnosticsSnapshot =
        AppCheckDiagnosticsSnapshot(
            providerLabel = activeProviderLabel,
            buildType = if (BuildConfig.DEBUG) "debug" else "release",
            autoTimeEnabled = isAutoTimeEnabled(context),
            hasRecaptchaSiteKey = context?.let { resolveRecaptchaSiteKey(it) != null } ?: false
        )

    fun isBillingCreditsDepleted(error: Throwable?): Boolean {
        if (error == null) return false
        val msg = generateSequence(error) { it.cause }
            .take(5)
            .joinToString(" | ") { it.message.orEmpty() }
            .lowercase()
        return "prepayment" in msg ||
            "prepay" in msg ||
            "credits are depleted" in msg ||
            "insufficient balance" in msg ||
            "payment required" in msg ||
            ("billing" in msg && ("credit" in msg || "fund" in msg || "deplet" in msg || "paused" in msg || "aistudio.google.com" in msg || "cloud billing" in msg)) ||
            Regex("\\b402\\b").containsMatchIn(msg)
    }

    fun isRateLimitError(error: Throwable?): Boolean {
        if (error == null || isBillingCreditsDepleted(error)) return false
        val msg = generateSequence(error) { it.cause }
            .take(5)
            .joinToString(" | ") { it.message.orEmpty() }
            .lowercase()
        return "429" in msg || "quota" in msg || "resource_exhausted" in msg || "rate limit" in msg || "rate_limit" in msg
    }

    fun isAppCheckOrAuthRejection(error: Throwable?): Boolean {
        if (error == null) return false
        if (isBillingCreditsDepleted(error) || isRateLimitError(error)) return false
        val msg = generateSequence(error) { it.cause }
            .take(5)
            .joinToString(" | ") { it.message.orEmpty() }
            .lowercase()
        return "app check" in msg ||
            "appcheck" in msg ||
            "app_check" in msg ||
            "invalid-token" in msg ||
            "token is invalid" in msg ||
            "attestation" in msg ||
            Regex("\\b(?:401|403)\\b").containsMatchIn(msg)
    }

    fun classifyDiagnosticCode(error: Throwable?, context: Context? = null): AiDiagnosticCode {
        val raw = generateSequence(error) { it.cause }
            .take(5)
            .joinToString(" | ") { "${it.javaClass.simpleName}:${it.message.orEmpty()}" }
            .lowercase()
        return when {
            isBillingCreditsDepleted(error) ->
                AiDiagnosticCode.ERR_AI_CREDITS_DEPLETED
            isRateLimitError(error) ->
                AiDiagnosticCode.ERR_AI_RATE_LIMIT
            "unknownhostexception" in raw || "unable to resolve host" in raw || "network is unreachable" in raw ->
                AiDiagnosticCode.ERR_OFFLINE
            "timeout" in raw || "deadline exceeded" in raw ->
                AiDiagnosticCode.ERR_NETWORK_TIMEOUT
            "app check" in raw || "appcheck" in raw || "app_check" in raw || "token is invalid" in raw -> {
                if (context != null && !isAutoTimeEnabled(context)) {
                    AiDiagnosticCode.ERR_APPCHECK_CLOCK_SKEW
                } else if (activeProviderLabel == "DebugFallback" || activeProviderLabel == "MissingRecaptchaKey") {
                    AiDiagnosticCode.ERR_APPCHECK_UNREGISTERED_APK
                } else {
                    AiDiagnosticCode.ERR_APPCHECK_TOKEN_EXPIRED
                }
            }
            "api key" in raw || "api_key_blocked" in raw || Regex("\\b403\\b").containsMatchIn(raw) ->
                AiDiagnosticCode.ERR_API_KEY_BLOCKED
            else -> AiDiagnosticCode.ERR_UNKNOWN
        }
    }

    suspend fun ensureValidToken(forceRefresh: Boolean = false, timeoutMs: Long = 8_000L): Result<Unit> {
        return try {
            withTimeout(timeoutMs) {
                val appCheck = FirebaseAppCheck.getInstance()
                val tokenResult = appCheck.getAppCheckToken(forceRefresh).await()
                if (tokenResult.token.isBlank()) {
                    throw IllegalStateException("Empty Firebase App Check token returned.")
                }
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w(TAG, "App Check token pre-fetch notice (forceRefresh=$forceRefresh): ${t.javaClass.simpleName}")
            Result.failure(t)
        }
    }

    /**
     * Pre-fetches App Check token (if FirebaseApp is initialized) and executes [block].
     * If [block] fails with an App Check / 401 / 403 error, forces a single token refresh
     * via `getAppCheckToken(true)` and retries [block] once.
     */
    suspend fun <T> runWithAppCheckRefreshRetry(
        context: Context? = null,
        onRetryRefreshNotice: (() -> Unit)? = null,
        block: suspend () -> T
    ): T {
        val firebaseReady = runCatching { FirebaseApp.getInstance() }.isSuccess
        if (firebaseReady) {
            val prefetch = ensureValidToken(forceRefresh = false)
            if (prefetch.isFailure) {
                // Force one fresh token fetch before giving up to let Firebase SDK recover silently
                ensureValidToken(forceRefresh = true)
            }
        }
        return try {
            block()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            if (firebaseReady && isAppCheckOrAuthRejection(e)) {
                Log.w(TAG, "App Check rejection detected; forcing single token refresh retry (${e.javaClass.simpleName})")
                onRetryRefreshNotice?.invoke()
                ensureValidToken(forceRefresh = true)
                block()
            } else {
                throw e
            }
        }
    }
}

