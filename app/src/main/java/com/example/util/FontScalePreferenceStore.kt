package com.example.util

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * User-selectable font size presets available to all teachers and app users.
 * Default is strictly [MEDIUM] (1.0x scale).
 */
enum class AppFontSizeOption(
    val scaleFactor: Float,
    val percentLabel: String,
    val hindiLabel: String,
    val englishLabel: String
) {
    SMALL(0.88f, "88%", "छोटा", "Small"),
    MEDIUM(1.00f, "100%", "मध्यम (डिफ़ॉल्ट)", "Medium"),
    LARGE(1.15f, "115%", "बड़ा", "Large"),
    EXTRA_LARGE(1.30f, "130%", "अति बड़ा", "Extra Large");

    val canDecrease: Boolean
        get() = ordinal > 0

    val canIncrease: Boolean
        get() = ordinal < entries.lastIndex

    fun decreased(): AppFontSizeOption =
        if (canDecrease) entries[ordinal - 1] else this

    fun increased(): AppFontSizeOption =
        if (canIncrease) entries[ordinal + 1] else this

    companion object {
        val DEFAULT: AppFontSizeOption = MEDIUM

        fun fromName(raw: String?): AppFontSizeOption =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: DEFAULT
    }
}

private val Context.userDisplayPreferencesDataStore by preferencesDataStore(
    name = "sandipani_user_display_prefs"
)

/**
 * Persists client-only UI display preferences (such as app-wide font size) using Jetpack DataStore.
 */
object FontScalePreferenceStore {

    private val KEY_FONT_SIZE = stringPreferencesKey("app_font_size_option")

    fun observeFontSize(context: Context): Flow<AppFontSizeOption> =
        context.applicationContext.userDisplayPreferencesDataStore.data
            .map { prefs -> AppFontSizeOption.fromName(prefs[KEY_FONT_SIZE]) }
            .catch { emit(AppFontSizeOption.DEFAULT) }

    suspend fun saveFontSize(context: Context, option: AppFontSizeOption) {
        context.applicationContext.userDisplayPreferencesDataStore.edit { prefs ->
            prefs[KEY_FONT_SIZE] = option.name
        }
    }
}
