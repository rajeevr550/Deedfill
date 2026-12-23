package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DeedFillDarkColorScheme = darkColorScheme(
    primary = DarkTealPrimary,
    onPrimary = DarkOnTeal,
    primaryContainer = DarkTealContainer,
    onPrimaryContainer = DarkOnTealContainer,
    secondary = DarkBrassSecondary,
    onSecondary = DarkOnBrass,
    secondaryContainer = DarkBrassContainer,
    onSecondaryContainer = DarkOnBrassContainer,
    tertiary = DarkIndigoTertiary,
    onTertiary = DarkOnIndigo,
    tertiaryContainer = DarkIndigoContainer,
    onTertiaryContainer = DarkOnIndigoContainer,
    background = ObsidianBackground,
    onBackground = ObsidianOnSurface,
    surface = ObsidianBackground,
    onSurface = ObsidianOnSurface,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = ObsidianOnSurfaceMuted,
    surfaceContainerLowest = ObsidianLowest,
    surfaceContainerLow = ObsidianLow,
    surfaceContainer = ObsidianContainer,
    surfaceContainerHigh = ObsidianHigh,
    surfaceContainerHighest = ObsidianHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = ErrorCrimson,
    onError = OnErrorCrimson,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val DeedFillLightColorScheme = lightColorScheme(
    primary = CivicTealPrimary,
    onPrimary = OnCivicTeal,
    primaryContainer = CivicTealContainer,
    onPrimaryContainer = OnCivicTealContainer,
    secondary = BrassGoldSecondary,
    onSecondary = OnBrassGold,
    secondaryContainer = BrassGoldContainer,
    onSecondaryContainer = OnBrassGoldContainer,
    tertiary = IndigoInkTertiary,
    onTertiary = OnIndigoInk,
    tertiaryContainer = IndigoInkContainer,
    onTertiaryContainer = OnIndigoInkContainer,
    background = ParchmentBackground,
    onBackground = OnInkSurface,
    surface = SurfaceWhite,
    onSurface = OnInkSurface,
    surfaceVariant = SurfaceVariantWarm,
    onSurfaceVariant = OnSurfaceMuted,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    outline = OutlineWarm,
    outlineVariant = OutlineVariantWarm,
    error = ErrorCrimson,
    onError = OnErrorCrimson,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

val DeedFillShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DeedFillTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DeedFillDarkColorScheme else DeedFillLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = DeedFillShapes,
        content = content
    )
}
