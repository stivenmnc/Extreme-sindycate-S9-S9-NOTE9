package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ExtremeDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = ObsidianBlack,
    primaryContainer = ElectricBlueContainer,
    onPrimaryContainer = ElectricBlueBright,
    secondary = ElectricBlueDim,
    onSecondary = TextPrimary,
    secondaryContainer = ElevatedSlate,
    onSecondaryContainer = TextPrimary,
    tertiary = StatusCompatible,
    onTertiary = ObsidianBlack,
    tertiaryContainer = StatusCompatibleBg,
    onTertiaryContainer = StatusCompatible,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = DeepCarbon,
    onSurface = TextPrimary,
    surfaceVariant = DarkSlate,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = DeepCarbon,
    surfaceContainer = DarkSlate,
    surfaceContainerHigh = ElevatedSlate,
    outline = BorderSlate,
    outlineVariant = BorderSlate.copy(alpha = 0.6f),
    error = StatusError,
    onError = TextPrimary,
    errorContainer = StatusErrorBg,
    onErrorContainer = StatusError
)

private val ExtremeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ExtremeRootTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ExtremeDarkColorScheme,
        typography = ExtremeTypography,
        shapes = ExtremeShapes,
        content = content
    )
}
