package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MorphLabDarkColorScheme = darkColorScheme(
    primary = ElectricIris,
    onPrimary = AlabasterText,
    primaryContainer = ElectricIrisContainer,
    onPrimaryContainer = ElectricIrisBright,
    secondary = LuminousCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = LuminousCyanContainer,
    onSecondaryContainer = LuminousCyan,
    tertiary = EmeraldMatch,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = AlabasterText,
    surface = GraphiteSurface,
    onSurface = AlabasterText,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = GraphiteSurface,
    surfaceContainer = GraphiteElevated,
    surfaceContainerHigh = GraphiteHigh,
    surfaceContainerHighest = ColorFallback.HighHighest,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder.copy(alpha = 0.55f),
    error = CoralError,
    onError = AlabasterText,
    errorContainer = CoralContainer,
    onErrorContainer = CoralError
)

private object ColorFallback {
    val HighHighest = androidx.compose.ui.graphics.Color(0xFF2B3040)
}

val MorphLabShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MorphLabTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MorphLabDarkColorScheme,
        typography = MorphLabTypography,
        shapes = MorphLabShapes,
        content = content
    )
}
