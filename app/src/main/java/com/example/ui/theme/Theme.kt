package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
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
    outline = SubtleOutline
)

private val ColorErrorDark = androidx.compose.ui.graphics.Color(0xFFF87171)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = RoyalIndigoContainer,
    secondary = DarkSecondary,
    onSecondary = OnSaffronContainer,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = SaffronContainer,
    tertiary = EmeraldPresent,
    onTertiary = PureWhite,
    tertiaryContainer = OnEmeraldPresentContainer,
    onTertiaryContainer = EmeraldPresentContainer,
    error = ColorErrorDark,
    onError = CrimsonAbsentContainer,
    errorContainer = OnCrimsonAbsentContainer,
    onErrorContainer = CrimsonAbsentContainer,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkSurfaceVariant
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SandipaniSchoolTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    fontScaleMultiplier: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = (currentDensity.fontScale * fontScaleMultiplier).coerceIn(0.80f, 1.65f)
    )

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
