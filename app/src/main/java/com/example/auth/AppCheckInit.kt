package com.example.auth

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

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
            }
        } else {
            if (!siteKey.isNullOrBlank()) {
                installRecaptchaProvider(siteKey)
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for release build.")
            } else {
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
