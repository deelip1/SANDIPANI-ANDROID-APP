package com.example.util

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 5 Global App Display Zoom presets (`85%` to `150%`) available to every user role.
 * Default is strictly [ZOOM_100] (`100% Default` / `1.0f` scale).
 */
enum class DisplayZoomOption(
    val scaleFactor: Float,
    val percentLabel: String,
    val displayLabelEn: String,
    val displayLabelHi: String
) {
    ZOOM_85(0.85f, "85%", "85%", "छोटा (85%)"),
    ZOOM_100(1.00f, "100%", "100% Default", "सामान्य (100% डिफ़ॉल्ट)"),
    ZOOM_115(1.15f, "115%", "115%", "बड़ा (115%)"),
    ZOOM_130(1.30f, "130%", "130%", "अति बड़ा (130%)"),
    ZOOM_150(1.50f, "150%", "150%", "अधिकतम (150%)");

    val canDecrease: Boolean
        get() = ordinal > 0

    val canIncrease: Boolean
        get() = ordinal < entries.lastIndex

    fun decreased(): DisplayZoomOption = if (canDecrease) entries[ordinal - 1] else this

    fun increased(): DisplayZoomOption = if (canIncrease) entries[ordinal + 1] else this

    fun toLegacyFontOption(): AppFontSizeOption = when (this) {
        ZOOM_85 -> AppFontSizeOption.ZOOM_80
        ZOOM_100 -> AppFontSizeOption.ZOOM_100
        ZOOM_115 -> AppFontSizeOption.ZOOM_110
        ZOOM_130 -> AppFontSizeOption.ZOOM_125
        ZOOM_150 -> AppFontSizeOption.ZOOM_150
    }

    companion object {
        val DEFAULT: DisplayZoomOption = ZOOM_100
        const val MIN_SCALE = 0.85f
        const val MAX_SCALE = 1.50f

        fun clampScale(scale: Float): Float =
            if (!scale.isFinite()) 1.0f else scale.coerceIn(MIN_SCALE, MAX_SCALE)

        fun fromScale(scale: Float?): DisplayZoomOption {
            if (scale == null || !scale.isFinite()) return DEFAULT
            val clamped = clampScale(scale)
            return entries.minByOrNull { abs(it.scaleFactor - clamped) } ?: DEFAULT
        }

        fun fromName(raw: String?): DisplayZoomOption {
            val cleaned = raw?.trim().orEmpty()
            if (cleaned.isBlank()) return DEFAULT
            val numeric = cleaned.removeSuffix("%").toFloatOrNull()
            if (numeric != null) {
                val normalized = if (numeric > 10f) numeric / 100f else numeric
                return fromScale(normalized)
            }
            return entries.firstOrNull {
                it.name.equals(cleaned, ignoreCase = true) ||
                    it.percentLabel.equals(cleaned, ignoreCase = true) ||
                    it.displayLabelEn.equals(cleaned, ignoreCase = true)
            } ?: DEFAULT
        }

        fun fromLegacyOption(option: AppFontSizeOption): DisplayZoomOption =
            fromScale(option.scaleFactor)
    }
}

/**
 * Legacy application zoom / font-scale enum (80% to 200%) kept for backward compatibility
 * with existing user preferences and tests.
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

        fun fromScale(scale: Float): AppFontSizeOption {
            val clamped = scale.coerceIn(0.80f, 2.00f)
            return entries.minByOrNull { abs(it.scaleFactor - clamped) } ?: DEFAULT
        }
    }
}

private val Context.userDisplayPreferencesDataStore by preferencesDataStore(
    name = "sandipani_user_display_prefs"
)

/**
 * Persists user-specific Global Display Zoom (`85%`–`150%`) using both synchronous
 * [SharedPreferences] (for instant zero-flicker startup) and Jetpack DataStore,
 * strictly isolated per authenticated user UID.
 */
object FontScalePreferenceStore {

    private const val PREFS_NAME = "sandipani_display_zoom_prefs_v1"
    private const val PREF_KEY_PREFIX = "zoom_scale_uid_"
    private const val PREF_KEY_GUEST = "zoom_scale_guest"
    private val LEGACY_KEY_FONT_SIZE = stringPreferencesKey("app_font_size_option")

    private val zoomRevisionFlow = MutableStateFlow(0L)

    private fun safeUidSegment(userId: String?): String =
        if (userId.isNullOrBlank()) "guest"
        else userId.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun prefKeyForUser(userId: String?): String =
        if (userId.isNullOrBlank()) PREF_KEY_GUEST else "$PREF_KEY_PREFIX${safeUidSegment(userId)}"

    private fun keyForUser(userId: String?) =
        if (userId.isNullOrBlank()) {
            stringPreferencesKey("app_zoom_option_guest")
        } else {
            stringPreferencesKey("app_zoom_option_uid_${safeUidSegment(userId)}")
        }

    private fun scaleKeyForUser(userId: String?) =
        if (userId.isNullOrBlank()) {
            floatPreferencesKey("app_display_zoom_scale_guest")
        } else {
            floatPreferencesKey("app_display_zoom_scale_uid_${safeUidSegment(userId)}")
        }

    fun getSavedZoomScaleSync(context: Context, userId: String? = null): Float {
        val raw = runCatching {
            val sp = prefs(context)
            val key = prefKeyForUser(userId)
            if (sp.contains(key)) sp.getFloat(key, 1.0f) else null
        }.getOrNull()
        return DisplayZoomOption.clampScale(raw ?: 1.0f)
    }

    fun getSavedDisplayZoomOptionSync(context: Context, userId: String? = null): DisplayZoomOption =
        DisplayZoomOption.fromScale(getSavedZoomScaleSync(context, userId))

    fun observeZoomScale(context: Context, userId: String? = null): Flow<Float> {
        val userKey = keyForUser(userId)
        val floatKey = scaleKeyForUser(userId)
        val isGuest = userId.isNullOrBlank()
        val dataStoreFlow = context.applicationContext.userDisplayPreferencesDataStore.data
            .map { prefs ->
                val storedFloat = prefs[floatKey]
                if (storedFloat != null && storedFloat.isFinite()) {
                    DisplayZoomOption.clampScale(storedFloat)
                } else {
                    val raw = prefs[userKey] ?: if (isGuest) prefs[LEGACY_KEY_FONT_SIZE] else null
                    if (!raw.isNullOrBlank()) {
                        DisplayZoomOption.fromScale(AppFontSizeOption.fromName(raw).scaleFactor).scaleFactor
                    } else {
                        null
                    }
                }
            }
            .catch { emit(null) }

        return combine(zoomRevisionFlow, dataStoreFlow) { _, dsScale ->
            val sp = prefs(context)
            val spKey = prefKeyForUser(userId)
            if (sp.contains(spKey)) {
                DisplayZoomOption.clampScale(sp.getFloat(spKey, 1.0f))
            } else {
                DisplayZoomOption.clampScale(dsScale ?: 1.0f)
            }
        }
    }

    fun observeDisplayZoomOption(context: Context, userId: String? = null): Flow<DisplayZoomOption> =
        observeZoomScale(context, userId).map { DisplayZoomOption.fromScale(it) }

    fun saveZoomScaleLocalSync(context: Context, scale: Float, userId: String? = null) {
        val clamped = DisplayZoomOption.clampScale(scale)
        runCatching {
            prefs(context).edit()
                .putFloat(prefKeyForUser(userId), clamped)
                .apply()
        }
        zoomRevisionFlow.value = zoomRevisionFlow.value + 1L
    }

    suspend fun saveZoomScale(context: Context, scale: Float, userId: String? = null) {
        val clamped = DisplayZoomOption.clampScale(scale)
        saveZoomScaleLocalSync(context, clamped, userId)
        val userKey = keyForUser(userId)
        val floatKey = scaleKeyForUser(userId)
        val option = DisplayZoomOption.fromScale(clamped)
        runCatching {
            context.applicationContext.userDisplayPreferencesDataStore.edit { prefs ->
                prefs[floatKey] = clamped
                prefs[userKey] = option.name
            }
        }
    }

    suspend fun saveDisplayZoomOption(
        context: Context,
        option: DisplayZoomOption,
        userId: String? = null
    ) {
        saveZoomScale(context, option.scaleFactor, userId)
    }

    fun syncFromRemoteZoomScale(
        context: Context,
        userId: String?,
        remoteZoomScale: Double?
    ) {
        if (remoteZoomScale == null || !remoteZoomScale.isFinite() || remoteZoomScale <= 0.0) return
        val clamped = DisplayZoomOption.clampScale(remoteZoomScale.toFloat())
        val currentLocal = getSavedZoomScaleSync(context, userId)
        if (abs(currentLocal - clamped) > 0.01f) {
            saveZoomScaleLocalSync(context, clamped, userId)
        }
    }

    fun formatPercentLabel(scale: Float): String =
        "${(DisplayZoomOption.clampScale(scale) * 100f).roundToInt()}%"

    fun observeFontSize(context: Context, userId: String? = null): Flow<AppFontSizeOption> =
        observeZoomScale(context, userId).map { scale ->
            AppFontSizeOption.fromScale(scale)
        }

    suspend fun saveFontSize(
        context: Context,
        option: AppFontSizeOption,
        userId: String? = null
    ) {
        saveZoomScale(context, DisplayZoomOption.clampScale(option.scaleFactor), userId)
    }
}
