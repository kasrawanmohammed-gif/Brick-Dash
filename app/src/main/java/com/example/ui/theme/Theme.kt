package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BrickDashColorScheme =
  darkColorScheme(
    primary = CyanElectric,
    onPrimary = ArcadeBgDeep,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanElectric,
    secondary = CoralVibrant,
    onSecondary = ArcadeBgDeep,
    secondaryContainer = CoralContainer,
    onSecondaryContainer = CoralVibrant,
    tertiary = AmberPrism,
    onTertiary = ArcadeBgDeep,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberPrism,
    background = ArcadeBgDeep,
    onBackground = TextPrimary,
    surface = ArcadeSurface,
    onSurface = TextPrimary,
    surfaceVariant = ArcadeSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ArcadeBgDeep,
    surfaceContainerLow = ArcadeSurface,
    surfaceContainer = ArcadeSurfaceElevated,
    surfaceContainerHigh = ArcadeSurfaceBright,
    outline = ArcadeOutline,
    outlineVariant = ArcadeOutline.copy(alpha = 0.5f),
    error = CoralVibrant,
    onError = ArcadeBgDeep,
  )

val BrickDashShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

@Composable
fun BrickDashTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = BrickDashColorScheme,
    typography = BrickDashTypography,
    shapes = BrickDashShapes,
    content = content,
  )
}
