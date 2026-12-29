package com.motologic.garage.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class GarageSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val bannerContainer: Color,
    val onBanner: Color,
    val onBannerMuted: Color,
    val bannerAccent: Color,
)

private val LightSemanticColors = GarageSemanticColors(
    success = Color(0xFF15803D),
    onSuccess = Color(0xFFFFFFFF),
    successContainer = Color(0xFFDCFCE7),
    onSuccessContainer = Color(0xFF166534),
    warning = Color(0xFFD97706),
    onWarning = Color(0xFFFFFFFF),
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF92400E),
    info = Color(0xFF1D4ED8),
    infoContainer = Color(0xFFDBEAFE),
    onInfoContainer = Color(0xFF1E3A8A),
    bannerContainer = Color(0xFF0F172A),
    onBanner = Color(0xFFFFFFFF),
    onBannerMuted = Color(0xFFCBD5E1),
    bannerAccent = Color(0xFF60A5FA),
)

private val DarkSemanticColors = GarageSemanticColors(
    success = Color(0xFF4ADE80),
    onSuccess = Color(0xFF052E16),
    successContainer = Color(0xFF14532D),
    onSuccessContainer = Color(0xFFBBF7D0),
    warning = Color(0xFFFBBF24),
    onWarning = Color(0xFF451A03),
    warningContainer = Color(0xFF78350F),
    onWarningContainer = Color(0xFFFEF3C7),
    info = Color(0xFF60A5FA),
    infoContainer = Color(0xFF1E3A8A),
    onInfoContainer = Color(0xFFDBEAFE),
    bannerContainer = Color(0xFF1E293B),
    onBanner = Color(0xFFF8FAFC),
    onBannerMuted = Color(0xFFCBD5E1),
    bannerAccent = Color(0xFF93C5FD),
)

private val LocalGarageColors = staticCompositionLocalOf { LightSemanticColors }

private val GarageLightColorScheme = lightColorScheme(
    primary = MotoBlueLight,
    onPrimary = Color.White,
    primaryContainer = MotoBlueContainerLight,
    onPrimaryContainer = MotoBlueOnContainerLight,
    secondary = SlateDark,
    onSecondary = Color.White,
    background = SlateBgLight,
    onBackground = SlateDark,
    surface = Color.White,
    onSurface = SlateDark,
    surfaceVariant = SlateSurfaceVariantLight,
    onSurfaceVariant = SlateOnVariantLight,
    outline = SlateOutlineLight,
    outlineVariant = SlateOutlineVariantLight,
    error = RedErrorLight,
    onError = Color.White,
    errorContainer = RedErrorContainerLight,
    onErrorContainer = RedOnErrorContainerLight,
)

private val GarageDarkColorScheme = darkColorScheme(
    primary = MotoBlueDark,
    onPrimary = MotoBlueOnDark,
    primaryContainer = MotoBlueContainerDark,
    onPrimaryContainer = MotoBlueOnContainerDark,
    secondary = SlateSurfaceVariantDark,
    onSecondary = SlateOnDark,
    background = SlateBgDark,
    onBackground = SlateOnDark,
    surface = SlateSurfaceDark,
    onSurface = SlateOnDark,
    surfaceVariant = SlateSurfaceVariantDark,
    onSurfaceVariant = SlateOnVariantDark,
    outline = SlateOutlineDark,
    outlineVariant = SlateOutlineVariantDark,
    error = RedErrorDark,
    onError = RedOnErrorDark,
    errorContainer = RedErrorContainerDark,
    onErrorContainer = RedOnErrorContainerDark,
)

object GarageThemeDefaults {
    val colors: GarageSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalGarageColors.current
}

@Composable
fun MotoLogicGarageTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) GarageDarkColorScheme else GarageLightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalGarageColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
