package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.local.AppThemeMode
import com.example.data.local.HighlightTone

@Immutable
data class FolioExtendedColors(
    val hairline: Color,
    val cardBackground: Color,
    val mutedTertiary: Color,
    val sage: Color,
    val sageSoft: Color,
    val honeyWash: Color,
    val sageWash: Color,
    val clayWash: Color,
    val isDark: Boolean
) {
    fun highlightColor(tone: HighlightTone): Color = when (tone) {
        HighlightTone.HONEY -> honeyWash
        HighlightTone.SAGE -> sageWash
        HighlightTone.CLAY -> clayWash
    }
}

private val LightFolioColors = FolioExtendedColors(
    hairline = ParchmentHairline,
    cardBackground = ParchmentCard,
    mutedTertiary = MutedInkTertiary,
    sage = SageComplete,
    sageSoft = SageSoft,
    honeyWash = WarmHoneyWash,
    sageWash = SoftSageWash,
    clayWash = DustyClayWash,
    isDark = false
)

private val DarkFolioColors = FolioExtendedColors(
    hairline = EspressoHairline,
    cardBackground = EspressoCard,
    mutedTertiary = SoftStoneTertiary,
    sage = SageDarkComplete,
    sageSoft = SageDarkSoft,
    honeyWash = WarmHoneyWashDark,
    sageWash = SoftSageWashDark,
    clayWash = DustyClayWashDark,
    isDark = true
)

val LocalFolioColors = staticCompositionLocalOf { LightFolioColors }

private val FolioLightColorScheme = lightColorScheme(
    primary = TerracottaAccent,
    onPrimary = TerracottaOnAccent,
    primaryContainer = TerracottaSoft,
    onPrimaryContainer = MutedInkPrimary,
    secondary = SageComplete,
    onSecondary = TerracottaOnAccent,
    secondaryContainer = SageSoft,
    onSecondaryContainer = MutedInkPrimary,
    tertiary = MutedInkSecondary,
    onTertiary = TerracottaOnAccent,
    background = ParchmentBackground,
    onBackground = MutedInkPrimary,
    surface = ParchmentSurface,
    onSurface = MutedInkPrimary,
    surfaceVariant = ParchmentSurfaceHigh,
    onSurfaceVariant = MutedInkSecondary,
    surfaceContainerLowest = ParchmentCard,
    surfaceContainerLow = ParchmentCard,
    surfaceContainer = ParchmentSurface,
    surfaceContainerHigh = ParchmentSurfaceHigh,
    surfaceContainerHighest = ParchmentHairline,
    outline = ParchmentHairline,
    outlineVariant = ParchmentHairline,
    error = SoftErrorLight,
    onError = TerracottaOnAccent,
    errorContainer = SoftErrorContainerLight,
    onErrorContainer = MutedInkPrimary
)

private val FolioDarkColorScheme = darkColorScheme(
    primary = SoftClayAccent,
    onPrimary = SoftClayOnAccent,
    primaryContainer = SoftClayContainer,
    onPrimaryContainer = SoftCreamPrimary,
    secondary = SageDarkComplete,
    onSecondary = SoftClayOnAccent,
    secondaryContainer = SageDarkSoft,
    onSecondaryContainer = SoftCreamPrimary,
    tertiary = SoftStoneSecondary,
    onTertiary = SoftClayOnAccent,
    background = EspressoBackground,
    onBackground = SoftCreamPrimary,
    surface = EspressoSurface,
    onSurface = SoftCreamPrimary,
    surfaceVariant = EspressoSurfaceHigh,
    onSurfaceVariant = SoftStoneSecondary,
    surfaceContainerLowest = EspressoBackground,
    surfaceContainerLow = EspressoCard,
    surfaceContainer = EspressoSurface,
    surfaceContainerHigh = EspressoSurfaceHigh,
    surfaceContainerHighest = EspressoHairline,
    outline = EspressoHairline,
    outlineVariant = EspressoHairline,
    error = SoftErrorDark,
    onError = SoftClayOnAccent,
    errorContainer = SoftErrorContainerDark,
    onErrorContainer = SoftCreamPrimary
)

private val MonoLightFolioColors = FolioExtendedColors(
    hairline = MonoLightHairline,
    cardBackground = MonoLightCard,
    mutedTertiary = MonoLightInkTertiary,
    sage = MonoLightComplete,
    sageSoft = MonoLightCompleteSoft,
    honeyWash = WarmHoneyWash,
    sageWash = SoftSageWash,
    clayWash = DustyClayWash,
    isDark = false
)

private val MonoDarkFolioColors = FolioExtendedColors(
    hairline = MonoDarkHairline,
    cardBackground = MonoDarkCard,
    mutedTertiary = MonoDarkInkTertiary,
    sage = MonoDarkComplete,
    sageSoft = MonoDarkCompleteSoft,
    honeyWash = WarmHoneyWashDark,
    sageWash = SoftSageWashDark,
    clayWash = DustyClayWashDark,
    isDark = true
)

private val FolioMonoLightColorScheme = lightColorScheme(
    primary = MonoLightAccent,
    onPrimary = MonoLightOnAccent,
    primaryContainer = MonoLightAccentSoft,
    onPrimaryContainer = MonoLightInkPrimary,
    secondary = MonoLightComplete,
    onSecondary = MonoLightOnAccent,
    secondaryContainer = MonoLightCompleteSoft,
    onSecondaryContainer = MonoLightInkPrimary,
    tertiary = MonoLightInkSecondary,
    onTertiary = MonoLightOnAccent,
    background = MonoLightBackground,
    onBackground = MonoLightInkPrimary,
    surface = MonoLightSurface,
    onSurface = MonoLightInkPrimary,
    surfaceVariant = MonoLightSurfaceHigh,
    onSurfaceVariant = MonoLightInkSecondary,
    surfaceContainerLowest = MonoLightCard,
    surfaceContainerLow = MonoLightCard,
    surfaceContainer = MonoLightSurface,
    surfaceContainerHigh = MonoLightSurfaceHigh,
    surfaceContainerHighest = MonoLightHairline,
    outline = MonoLightHairline,
    outlineVariant = MonoLightHairline,
    error = SoftErrorLight,
    onError = MonoLightOnAccent,
    errorContainer = SoftErrorContainerLight,
    onErrorContainer = MonoLightInkPrimary
)

private val FolioMonoDarkColorScheme = darkColorScheme(
    primary = MonoDarkAccent,
    onPrimary = MonoDarkOnAccent,
    primaryContainer = MonoDarkAccentSoft,
    onPrimaryContainer = MonoDarkInkPrimary,
    secondary = MonoDarkComplete,
    onSecondary = MonoDarkOnAccent,
    secondaryContainer = MonoDarkCompleteSoft,
    onSecondaryContainer = MonoDarkInkPrimary,
    tertiary = MonoDarkInkSecondary,
    onTertiary = MonoDarkOnAccent,
    background = MonoDarkBackground,
    onBackground = MonoDarkInkPrimary,
    surface = MonoDarkSurface,
    onSurface = MonoDarkInkPrimary,
    surfaceVariant = MonoDarkSurfaceHigh,
    onSurfaceVariant = MonoDarkInkSecondary,
    surfaceContainerLowest = MonoDarkBackground,
    surfaceContainerLow = MonoDarkCard,
    surfaceContainer = MonoDarkSurface,
    surfaceContainerHigh = MonoDarkSurfaceHigh,
    surfaceContainerHighest = MonoDarkHairline,
    outline = MonoDarkHairline,
    outlineVariant = MonoDarkHairline,
    error = SoftErrorDark,
    onError = MonoDarkOnAccent,
    errorContainer = SoftErrorContainerDark,
    onErrorContainer = MonoDarkInkPrimary
)

private val FolioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

object FolioTheme {
    val extendedColors: FolioExtendedColors
        @Composable get() = LocalFolioColors.current
}

@Composable
fun FolioTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    forceDarkStatusBarIcons: Boolean? = null,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val (colorScheme, extendedColors, isDark) = when (themeMode) {
        AppThemeMode.SYSTEM -> if (systemDark) {
            Triple(FolioDarkColorScheme, DarkFolioColors, true)
        } else {
            Triple(FolioLightColorScheme, LightFolioColors, false)
        }
        AppThemeMode.LIGHT -> Triple(FolioLightColorScheme, LightFolioColors, false)
        AppThemeMode.DARK -> Triple(FolioDarkColorScheme, DarkFolioColors, true)
        AppThemeMode.MONO_LIGHT -> Triple(FolioMonoLightColorScheme, MonoLightFolioColors, false)
        AppThemeMode.MONO_DARK -> Triple(FolioMonoDarkColorScheme, MonoDarkFolioColors, true)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                val lightIcons = forceDarkStatusBarIcons ?: !isDark
                controller.isAppearanceLightStatusBars = lightIcons
                controller.isAppearanceLightNavigationBars = lightIcons
            }
        }
    }

    CompositionLocalProvider(LocalFolioColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FolioTypography,
            shapes = FolioShapes,
            content = content
        )
    }
}
