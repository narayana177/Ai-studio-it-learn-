package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
    SYSTEM("Follow System"),
    LIGHT("Light Mode"),
    DARK("Dark Mode"),
}

private val ITLearnLightColors = lightColorScheme(
    primary = AzurePrimary,
    onPrimary = Color.White,
    primaryContainer = IceBlue,
    onPrimaryContainer = Color(0xFF0A2E66),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF073659),
    tertiary = RoyalBlue,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0ECFF),
    onTertiaryContainer = Color(0xFF06204A),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FBFF),
    surfaceContainer = Color(0xFFF0F6FF),
    surfaceContainerHigh = Color(0xFFE8F1FF),
    surfaceContainerHighest = Color(0xFFDCE9FC),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = CoralError,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

private val ITLearnDarkColors = darkColorScheme(
    primary = LuminousBlue,
    onPrimary = DeepSapphire,
    primaryContainer = Color(0xFF1B4584),
    onPrimaryContainer = Color(0xFFF0F7FF),
    secondary = SkyCyan,
    onSecondary = DeepSapphire,
    secondaryContainer = Color(0xFF163563),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = Color(0xFF93C5FD),
    onTertiary = DeepSapphire,
    tertiaryContainer = Color(0xFF12305C),
    onTertiaryContainer = Color(0xFFEFF6FF),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF050E1D),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = Color(0xFF1E3E70),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkCoralError,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5C1520),
    onErrorContainer = Color(0xFFFEE2E2),
)

val ITLearnShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
@ReadOnlyComposable
fun isDarkAppearance(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.4f

@Composable
fun resolveIsDark(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun ITLearnTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isDark = resolveIsDark(themeMode)

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> ITLearnDarkColors
        else -> ITLearnLightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ITLearnTypography,
        shapes = ITLearnShapes,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides colorScheme.onBackground,
            content = content,
        )
    }
}
