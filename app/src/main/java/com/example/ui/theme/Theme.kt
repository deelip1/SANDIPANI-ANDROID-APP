package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import com.example.util.AppThemeOption

val LocalAppThemeOption = staticCompositionLocalOf { AppThemeOption.CLASSIC_LIGHT }

private val ClassicLightColorScheme = lightColorScheme(
    primary = RoyalIndigo,
    onPrimary = PureWhite,
    primaryContainer = RoyalIndigoContainer,
    onPrimaryContainer = OnRoyalIndigoContainer,
    secondary = SaffronGold,
    onSecondary = PureWhite,
    secondaryContainer = SaffronContainer,
    onSecondaryContainer = OnSaffronContainer,
    tertiary = EmeraldPresent,
    onTertiary = PureWhite,
    tertiaryContainer = EmeraldPresentContainer,
    onTertiaryContainer = OnEmeraldPresentContainer,
    error = CrimsonAbsent,
    onError = PureWhite,
    errorContainer = CrimsonAbsentContainer,
    onErrorContainer = OnCrimsonAbsentContainer,
    background = WarmAlabaster,
    onBackground = DeepSlateText,
    surface = PureWhite,
    onSurface = DeepSlateText,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = MutedSlateText,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = WarmAlabaster,
    surfaceContainer = WarmSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE9E6DF),
    outline = SubtleOutline
)

private val EyeComfortSepiaColorScheme = lightColorScheme(
    primary = SepiaPrimary,
    onPrimary = SepiaOnPrimary,
    primaryContainer = SepiaPrimaryContainer,
    onPrimaryContainer = SepiaOnPrimaryContainer,
    secondary = SepiaSecondary,
    onSecondary = PureWhite,
    secondaryContainer = SepiaSecondaryContainer,
    onSecondaryContainer = SepiaOnSecondaryContainer,
    tertiary = SepiaTertiary,
    onTertiary = PureWhite,
    tertiaryContainer = SepiaTertiaryContainer,
    onTertiaryContainer = SepiaOnTertiaryContainer,
    error = Color(0xFFB91C1C),
    onError = PureWhite,
    errorContainer = Color(0xFFFCE2DC),
    onErrorContainer = Color(0xFF6B1414),
    background = SepiaBackground,
    onBackground = SepiaTextPrimary,
    surface = SepiaSurface,
    onSurface = SepiaTextPrimary,
    surfaceVariant = SepiaSurfaceVariant,
    onSurfaceVariant = SepiaTextSecondary,
    surfaceContainerLowest = SepiaSurface,
    surfaceContainerLow = SepiaSurfaceContainerLow,
    surfaceContainer = SepiaSurfaceContainer,
    surfaceContainerHigh = SepiaSurfaceContainerHigh,
    outline = SepiaOutline
)

private val MidnightDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = Color(0xFF042F21),
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF5C0B0B),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    outline = DarkOutline
)

private val EmeraldAcademicColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = EmeraldSecondary,
    onSecondary = PureWhite,
    secondaryContainer = EmeraldSecondaryContainer,
    onSecondaryContainer = EmeraldOnSecondaryContainer,
    tertiary = EmeraldTertiary,
    onTertiary = PureWhite,
    tertiaryContainer = EmeraldTertiaryContainer,
    onTertiaryContainer = EmeraldOnTertiaryContainer,
    error = CrimsonAbsent,
    onError = PureWhite,
    errorContainer = CrimsonAbsentContainer,
    onErrorContainer = OnCrimsonAbsentContainer,
    background = EmeraldBackground,
    onBackground = EmeraldTextPrimary,
    surface = EmeraldSurface,
    onSurface = EmeraldTextPrimary,
    surfaceVariant = EmeraldSurfaceVariant,
    onSurfaceVariant = EmeraldTextSecondary,
    surfaceContainerLowest = EmeraldSurface,
    surfaceContainerLow = EmeraldSurfaceContainerLow,
    surfaceContainer = EmeraldSurfaceContainer,
    surfaceContainerHigh = EmeraldSurfaceContainerHigh,
    outline = EmeraldOutline
)

private val OceanicTealColorScheme = lightColorScheme(
    primary = OceanicPrimary,
    onPrimary = OceanicOnPrimary,
    primaryContainer = OceanicPrimaryContainer,
    onPrimaryContainer = OceanicOnPrimaryContainer,
    secondary = OceanicSecondary,
    onSecondary = PureWhite,
    secondaryContainer = OceanicSecondaryContainer,
    onSecondaryContainer = OceanicOnSecondaryContainer,
    tertiary = OceanicTertiary,
    onTertiary = PureWhite,
    tertiaryContainer = OceanicTertiaryContainer,
    onTertiaryContainer = OceanicOnTertiaryContainer,
    error = CrimsonAbsent,
    onError = PureWhite,
    errorContainer = CrimsonAbsentContainer,
    onErrorContainer = OnCrimsonAbsentContainer,
    background = OceanicBackground,
    onBackground = OceanicTextPrimary,
    surface = OceanicSurface,
    onSurface = OceanicTextPrimary,
    surfaceVariant = OceanicSurfaceVariant,
    onSurfaceVariant = OceanicTextSecondary,
    surfaceContainerLowest = OceanicSurface,
    surfaceContainerLow = OceanicSurfaceContainerLow,
    surfaceContainer = OceanicSurfaceContainer,
    surfaceContainerHigh = OceanicSurfaceContainerHigh,
    outline = OceanicOutline
)

fun colorSchemeForTheme(option: AppThemeOption): ColorScheme = when (option) {
    AppThemeOption.CLASSIC_LIGHT -> ClassicLightColorScheme
    AppThemeOption.EYE_COMFORT_SEPIA -> EyeComfortSepiaColorScheme
    AppThemeOption.MIDNIGHT_DARK -> MidnightDarkColorScheme
    AppThemeOption.EMERALD_ACADEMIC -> EmeraldAcademicColorScheme
    AppThemeOption.OCEANIC_TEAL -> OceanicTealColorScheme
}

@Composable
fun SandipaniSchoolTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    fontScaleMultiplier: Float = 1.0f,
    themeOption: AppThemeOption? = null,
    content: @Composable () -> Unit
) {
    val resolvedOption = themeOption ?: if (darkTheme) {
        AppThemeOption.MIDNIGHT_DARK
    } else {
        AppThemeOption.CLASSIC_LIGHT
    }
    val colorScheme = colorSchemeForTheme(resolvedOption)
    val isDarkEffective = resolvedOption.isDark

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDarkEffective
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDarkEffective
            }
        }
    }

    val currentDensity = LocalDensity.current
    val clampedMultiplier = fontScaleMultiplier.coerceIn(0.80f, 2.00f)
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = (currentDensity.fontScale * clampedMultiplier).coerceIn(0.75f, 2.50f)
    )

    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        LocalAppThemeOption provides resolvedOption
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
