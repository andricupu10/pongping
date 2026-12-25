package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TelemetryColorScheme = darkColorScheme(
    primary = ElectricMint,
    onPrimary = OnAccentDark,
    primaryContainer = ElectricMintDim,
    onPrimaryContainer = ElectricMint,
    secondary = SignalCyan,
    onSecondary = OnAccentDark,
    secondaryContainer = SignalCyanDim,
    onSecondaryContainer = SignalCyan,
    tertiary = UploadIndigo,
    onTertiary = InkPrimary,
    tertiaryContainer = UploadIndigoDim,
    onTertiaryContainer = UploadIndigo,
    background = ObsidianVoid,
    onBackground = InkPrimary,
    surface = CarbonDeck,
    onSurface = InkPrimary,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = CarbonDeck,
    surfaceContainer = ElevatedSlate,
    surfaceContainerHigh = HighSlate,
    surfaceContainerHighest = HairlineBorder,
    outline = HairlineBorder,
    outlineVariant = GridLine,
    error = CriticalCoral,
    onError = InkPrimary,
    errorContainer = CriticalCoralDim,
    onErrorContainer = CriticalCoral
)

private val TelemetryShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PingPulseTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TelemetryColorScheme,
        typography = AppTypography,
        shapes = TelemetryShapes,
        content = content
    )
}
