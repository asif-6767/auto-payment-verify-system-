package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NavyDarkColorScheme = darkColorScheme(
    primary = SubtleBlue,
    onPrimary = CrispWhite,
    primaryContainer = SoftBlueTint,
    onPrimaryContainer = PaleBlueSurface,
    secondary = IceBlue,
    onSecondary = ObsidianBlack,
    secondaryContainer = ElevatedNavy,
    onSecondaryContainer = CoolWhite,
    tertiary = StatusCyan,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = CrispWhite,
    surface = DeepNavy,
    onSurface = CrispWhite,
    surfaceVariant = SurfaceNavy,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = DeepNavy,
    surfaceContainer = MidnightNavy,
    surfaceContainerHigh = SurfaceNavy,
    surfaceContainerHighest = ElevatedNavy,
    outline = BorderNavy,
    outlineVariant = BorderNavy.copy(alpha = 0.6f),
    error = StatusCrimson,
    onError = CrispWhite,
    errorContainer = StatusCrimsonBg,
    onErrorContainer = CrispWhite
)

private val NavyLightColorScheme = lightColorScheme(
    primary = MidnightNavy,
    onPrimary = PureWhite,
    primaryContainer = PaleBlueSurface,
    onPrimaryContainer = MidnightNavy,
    secondary = SubtleBlue,
    onSecondary = PureWhite,
    secondaryContainer = SoftSlateSurface,
    onSecondaryContainer = NavyInk,
    tertiary = SubtleBlue,
    onTertiary = PureWhite,
    background = PorcelainWhite,
    onBackground = NavyInk,
    surface = PureWhite,
    onSurface = NavyInk,
    surfaceVariant = SoftSlateSurface,
    onSurfaceVariant = SlateInk,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = PorcelainWhite,
    surfaceContainer = SoftSlateSurface,
    surfaceContainerHigh = ColorTokens.LightCardHigh,
    outline = BorderLight,
    outlineVariant = BorderLight.copy(alpha = 0.6f),
    error = StatusCrimson,
    onError = PureWhite
)

private object ColorTokens {
    val LightCardHigh = androidx.compose.ui.graphics.Color(0xFFE2E8F0)
}

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AsifPaymentReaderTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NavyDarkColorScheme else NavyLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
