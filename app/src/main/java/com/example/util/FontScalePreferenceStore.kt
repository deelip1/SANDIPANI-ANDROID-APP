package com.example.util

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Global application zoom / font-scale levels (80% to 200%) available across all screens.
 * Default is strictly [ZOOM_100] (100% / 1.0x scale).
 */
enum class AppFontSizeOption(
    val scaleFactor: Float,
    val percentLabel: String,
    val hindiLabel: String,
    val englishLabel: String
) {
    ZOOM_80(0.80f, "80%", "अति छोटा", "80%"),
    ZOOM_90(0.90f, "90%", "छोटा", "90%"),
    ZOOM_100(1.00f, "100%", "सामान्य (डिफ़ॉल्ट)", "100% (Default)"),
    ZOOM_110(1.10f, "110%", "थोड़ा बड़ा", "110%"),
    ZOOM_125(1.25f, "125%", "बड़ा", "125%"),
    ZOOM_150(1.50f, "150%", "अति बड़ा", "150%"),
    ZOOM_175(1.75f, "175%", "उच्च ज़ूम", "175%"),
    ZOOM_200(2.00f, "200%", "अधिकतम ज़ूम", "200%");

    val canDecrease: Boolean
        get() = ordinal > 0

    val canIncrease: Boolean
        get() = ordinal < entries.lastIndex

    fun decreased(): AppFontSizeOption =
        if (canDecrease) entries[ordinal - 1] else this

    fun increased(): AppFontSizeOption =
        if (canIncrease) entries[ordinal + 1] else this

    companion object {
        val DEFAULT: AppFontSizeOption = ZOOM_100

        // Legacy compatibility aliases
        val SMALL: AppFontSizeOption = ZOOM_90
        val MEDIUM: AppFontSizeOption = ZOOM_100
        val LARGE: AppFontSizeOption = ZOOM_110
        val EXTRA_LARGE: AppFontSizeOption = ZOOM_125

        fun fromName(raw: String?): AppFontSizeOption {
            val cleaned = raw?.trim().orEmpty()
            if (cleaned.isBlank()) return DEFAULT
            return when (cleaned.uppercase()) {
                "SMALL", "88%" -> ZOOM_90
                "MEDIUM", "100%", "DEFAULT" -> ZOOM_100
                "LARGE", "115%" -> ZOOM_110
                "EXTRA_LARGE", "130%" -> ZOOM_125
                else -> entries.firstOrNull {
                    it.name.equals(cleaned, ignoreCase = true) ||
                        it.percentLabel.equals(cleaned, ignoreCase = true)
                } ?: DEFAULT
            }
        }
    }
}

private val Context.userDisplayPreferencesDataStore by preferencesDataStore(
    name = "sandipani_user_display_prefs"
)

/**
 * Persists client-only UI zoom / display preferences using Jetpack DataStore,
 * strictly isolated per authenticated user UID so each user keeps their own zoom level
 * across login/logout sessions.
 */
object FontScalePreferenceStore {

    private val LEGACY_KEY_FONT_SIZE = stringPreferencesKey("app_font_size_option")

    private fun keyForUser(userId: String?) =
        if (userId.isNullOrBlank()) {
            stringPreferencesKey("app_zoom_option_guest")
        } else {
            val safeUid = userId.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
            stringPreferencesKey("app_zoom_option_uid_$safeUid")
        }

    fun observeFontSize(context: Context, userId: String? = null): Flow<AppFontSizeOption> {
        val userKey = keyForUser(userId)
        val isGuest = userId.isNullOrBlank()
        return context.applicationContext.userDisplayPreferencesDataStore.data
            .map { prefs ->
                val raw = prefs[userKey] ?: if (isGuest) prefs[LEGACY_KEY_FONT_SIZE] else null
                AppFontSizeOption.fromName(raw)
            }
            .catch { emit(AppFontSizeOption.DEFAULT) }
    }

    suspend fun saveFontSize(
        context: Context,
        option: AppFontSizeOption,
        userId: String? = null
    ) {
        val userKey = keyForUser(userId)
        context.applicationContext.userDisplayPreferencesDataStore.edit { prefs ->
            prefs[userKey] = option.name
        }
    }
}
