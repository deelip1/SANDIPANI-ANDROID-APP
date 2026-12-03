package com.example.util

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.userManualDataStore by preferencesDataStore(name = "sandipani_user_manual_prefs")

enum class ManualLanguageMode(val hindiLabel: String, val englishLabel: String) {
    BILINGUAL("दोनों (हिन्दी + Eng)", "Bilingual"),
    HINDI("केवल हिन्दी", "Hindi"),
    ENGLISH("English Only", "English");

    companion object {
        fun safeValueOf(raw: String?): ManualLanguageMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: BILINGUAL
    }
}

/**
 * Persists per-user first-login User Manual completion and preferred reading language
 * (Bilingual / Hindi / English) using Jetpack Preferences DataStore.
 */
object UserManualPreferenceStore {

    private val KEY_LANGUAGE_MODE = stringPreferencesKey("manual_language_mode")

    private fun firstLoginSeenKey(userKey: String) =
        booleanPreferencesKey(
            "manual_seen_${userKey.trim().lowercase().replace(Regex("[^a-z0-9_]"), "_").take(64)}"
        )

    fun observeHasSeenFirstLoginManual(context: Context, userKey: String): Flow<Boolean> {
        val cleanKey = userKey.trim()
        if (cleanKey.isBlank()) return kotlinx.coroutines.flow.flowOf(true)
        val prefKey = firstLoginSeenKey(cleanKey)
        return context.userManualDataStore.data.map { prefs -> prefs[prefKey] ?: false }
    }

    suspend fun hasSeenFirstLoginManualOnce(context: Context, userKey: String): Boolean {
        val cleanKey = userKey.trim()
        if (cleanKey.isBlank()) return true
        return observeHasSeenFirstLoginManual(context, cleanKey).first()
    }

    suspend fun markFirstLoginManualSeen(context: Context, userKey: String) {
        val cleanKey = userKey.trim()
        if (cleanKey.isBlank()) return
        val prefKey = firstLoginSeenKey(cleanKey)
        context.userManualDataStore.edit { prefs ->
            prefs[prefKey] = true
        }
    }

    fun observePreferredLanguage(context: Context): Flow<ManualLanguageMode> =
        context.userManualDataStore.data.map { prefs ->
            ManualLanguageMode.safeValueOf(prefs[KEY_LANGUAGE_MODE])
        }

    suspend fun savePreferredLanguage(context: Context, mode: ManualLanguageMode) {
        context.userManualDataStore.edit { prefs ->
            prefs[KEY_LANGUAGE_MODE] = mode.name
        }
    }
}
