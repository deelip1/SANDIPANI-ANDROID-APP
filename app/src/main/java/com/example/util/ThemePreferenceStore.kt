package com.example.util

import android.content.Context
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/**
 * 5 built-in eye-friendly themes for Sandipani Vidyalaya (SVBP Sandipani HSS Shajapur).
 * Print & PDF outputs always use explicit ink-friendly pure white surfaces regardless of UI theme.
 */
enum class AppThemeOption(
    val titleEn: String,
    val titleHi: String,
    val subtitleEn: String,
    val subtitleHi: String,
    val isDark: Boolean,
    val previewBackground: Color,
    val previewSurface: Color,
    val previewPrimary: Color,
    val previewAccent: Color
) {
    CLASSIC_LIGHT(
        titleEn = "Sandipani Classic Light",
        titleHi = "संदीपनी क्लासिक लाइट",
        subtitleEn = "Crisp white & Royal Navy (Default)",
        subtitleHi = "स्वच्छ श्वेत एवं रॉयल नेवी (डिफ़ॉल्ट)",
        isDark = false,
        previewBackground = Color(0xFFFAF8F5),
        previewSurface = Color(0xFFFFFFFF),
        previewPrimary = Color(0xFF1D3983),
        previewAccent = Color(0xFFD97706)
    ),
    EYE_COMFORT_SEPIA(
        titleEn = "Eye-Comfort Warm (Sepia)",
        titleHi = "नेत्र-सुखद वार्म (सेपिया)",
        subtitleEn = "Soft warm ivory, low blue-light for long reading & marks entry",
        subtitleHi = "लंबे समय तक पठन, टाइमटेबल व अंक प्रविष्टि हेतु कोमल क्रीम थीम",
        isDark = false,
        previewBackground = Color(0xFFF6EFE0),
        previewSurface = Color(0xFFFBF6EC),
        previewPrimary = Color(0xFF7C4D1E),
        previewAccent = Color(0xFFB45309)
    ),
    MIDNIGHT_DARK(
        titleEn = "Midnight Dark Mode",
        titleHi = "मिडनाइट डार्क मोड",
        subtitleEn = "Low-glare dark slate for comfortable evening & night work",
        subtitleHi = "रात्रि व कम रोशनी में आरामदायक उपयोग हेतु लो-ग्लेयर डार्क स्लेट",
        isDark = true,
        previewBackground = Color(0xFF0B1120),
        previewSurface = Color(0xFF151E32),
        previewPrimary = Color(0xFF93C5FD),
        previewAccent = Color(0xFFFBBF24)
    ),
    EMERALD_ACADEMIC(
        titleEn = "Emerald Academic Green",
        titleHi = "एमराल्ड एकेडेमिक ग्रीन",
        subtitleEn = "Calm sage & emerald accents with soft neutral surfaces",
        subtitleHi = "शांत सेज व एमराल्ड रंग संयोजन, सौम्य न्यूट्रल सतह",
        isDark = false,
        previewBackground = Color(0xFFF2F7F4),
        previewSurface = Color(0xFFFBFEFC),
        previewPrimary = Color(0xFF047857),
        previewAccent = Color(0xFF0F766E)
    ),
    OCEANIC_TEAL(
        titleEn = "Oceanic Sky & Teal",
        titleHi = "ओशनिक स्काई व टील",
        subtitleEn = "Modern high-clarity sky blue & teal palette",
        subtitleHi = "आधुनिक स्पष्ट स्काई ब्लू व टील कलर पैलेट",
        isDark = false,
        previewBackground = Color(0xFFF0F7FB),
        previewSurface = Color(0xFFFAFDFF),
        previewPrimary = Color(0xFF0369A1),
        previewAccent = Color(0xFF0D9488)
    );

    companion object {
        val DEFAULT: AppThemeOption = CLASSIC_LIGHT

        /**
         * Parses a stored theme identifier cleanly; returns null if blank or unrecognized
         * so callers can fall back cleanly to the school-wide default theme.
         */
        fun fromNameOrNull(raw: String?): AppThemeOption? {
            val cleaned = raw?.trim().orEmpty()
            if (cleaned.isBlank()) return null
            val norm = cleaned.uppercase().replace('-', '_').replace(' ', '_')
            return when (norm) {
                "CLASSIC_LIGHT", "SANDIPANI_CLASSIC_LIGHT", "LIGHT", "DEFAULT" -> CLASSIC_LIGHT
                "EYE_COMFORT_SEPIA", "SEPIA", "WARM", "EYE_COMFORT_WARM" -> EYE_COMFORT_SEPIA
                "MIDNIGHT_DARK", "DARK", "MIDNIGHT", "NIGHT" -> MIDNIGHT_DARK
                "EMERALD_ACADEMIC", "EMERALD", "GREEN", "EMERALD_GREEN" -> EMERALD_ACADEMIC
                "OCEANIC_TEAL", "OCEANIC", "SKY_TEAL", "TEAL", "OCEANIC_SKY" -> OCEANIC_TEAL
                else -> entries.firstOrNull {
                    it.name.equals(norm, ignoreCase = true) ||
                        it.titleEn.equals(cleaned, ignoreCase = true)
                }
            }
        }

        fun fromName(raw: String?): AppThemeOption = fromNameOrNull(raw) ?: DEFAULT

        fun safeValueOf(raw: String?): AppThemeOption = fromName(raw)

        /**
         * Resolves effective theme priority:
         * 1. Explicit user theme preference (local or Firestore user profile)
         * 2. School-wide default theme configured by Super Admin
         * 3. Sandipani Classic Light fallback
         */
        fun resolveEffective(
            userPreferredTheme: String?,
            schoolDefaultTheme: String?
        ): AppThemeOption {
            fromNameOrNull(userPreferredTheme)?.let { return it }
            fromNameOrNull(schoolDefaultTheme)?.let { return it }
            return DEFAULT
        }
    }
}

/**
 * Synchronous SharedPreferences-backed theme store for instant zero-flicker startup,
 * isolated per authenticated user UID with school-wide default fallback.
 */
object ThemePreferenceStore {
    private const val PREFS_NAME = "sandipani_theme_prefs_v1"
    private const val KEY_SCHOOL_DEFAULT = "school_default_theme"
    private const val KEY_GUEST_THEME = "user_theme_guest"

    private val revisionFlow = MutableStateFlow(0L)

    private fun userKey(userId: String?): String {
        if (userId.isNullOrBlank()) return KEY_GUEST_THEME
        val safeUid = userId.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "user_theme_uid_$safeUid"
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getUserThemeRawSync(context: Context, userId: String?): String? =
        runCatching { prefs(context).getString(userKey(userId), null) }.getOrNull()

    fun getSchoolDefaultThemeRawSync(context: Context): String? =
        runCatching { prefs(context).getString(KEY_SCHOOL_DEFAULT, null) }.getOrNull()

    fun getEffectiveThemeSync(context: Context, userId: String?): AppThemeOption =
        AppThemeOption.resolveEffective(
            userPreferredTheme = getUserThemeRawSync(context, userId),
            schoolDefaultTheme = getSchoolDefaultThemeRawSync(context)
        )

    fun getSavedThemeSync(context: Context, userId: String?): AppThemeOption =
        getEffectiveThemeSync(context, userId)

    fun getSchoolDefaultThemeSync(context: Context): AppThemeOption =
        AppThemeOption.fromName(getSchoolDefaultThemeRawSync(context))

    fun observeEffectiveTheme(context: Context, userId: String?): Flow<AppThemeOption> =
        revisionFlow.asStateFlow().map {
            getEffectiveThemeSync(context, userId)
        }

    fun observeTheme(context: Context, userId: String?): Flow<AppThemeOption> =
        observeEffectiveTheme(context, userId)

    fun observeSchoolDefaultTheme(context: Context): Flow<AppThemeOption> =
        revisionFlow.asStateFlow().map {
            getSchoolDefaultThemeSync(context)
        }

    fun saveUserThemeLocal(context: Context, option: AppThemeOption, userId: String?) {
        runCatching {
            prefs(context).edit()
                .putString(userKey(userId), option.name)
                .apply()
        }
        revisionFlow.value = revisionFlow.value + 1L
    }

    fun saveUserTheme(context: Context, option: AppThemeOption, userId: String?) =
        saveUserThemeLocal(context, option, userId)

    /**
     * Syncs a remote Firestore `preferredTheme` into local storage without triggering
     * unnecessary writes if already matching.
     */
    fun syncRemoteUserThemeIfPresent(context: Context, userId: String?, remoteThemeRaw: String?) {
        val parsed = AppThemeOption.fromNameOrNull(remoteThemeRaw) ?: return
        val currentLocal = getUserThemeRawSync(context, userId)
        if (!parsed.name.equals(currentLocal, ignoreCase = true)) {
            saveUserThemeLocal(context, parsed, userId)
        }
    }

    fun saveSchoolDefaultThemeLocal(context: Context, option: AppThemeOption) {
        val current = getSchoolDefaultThemeRawSync(context)
        if (!option.name.equals(current, ignoreCase = true)) {
            runCatching {
                prefs(context).edit()
                    .putString(KEY_SCHOOL_DEFAULT, option.name)
                    .apply()
            }
            revisionFlow.value = revisionFlow.value + 1L
        }
    }

    fun saveSchoolDefaultTheme(context: Context, option: AppThemeOption) =
        saveSchoolDefaultThemeLocal(context, option)

    fun syncFromRemote(
        context: Context,
        userId: String?,
        remotePreferredThemeKey: String?,
        remoteSchoolDefaultKey: String?
    ) {
        AppThemeOption.fromNameOrNull(remoteSchoolDefaultKey)?.let {
            saveSchoolDefaultThemeLocal(context, it)
        }
        syncRemoteUserThemeIfPresent(context, userId, remotePreferredThemeKey)
    }
}
