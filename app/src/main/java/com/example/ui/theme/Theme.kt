package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val ColorBorderSubtle = HairlineBorder.copy(alpha = 0.55f)

private val PachiDarkColorScheme = darkColorScheme(
    primary = ElectricEmerald,
    onPrimary = ObsidianBg,
    primaryContainer = DeepEmeraldContainer,
    onPrimaryContainer = SoftEmeraldText,
    secondary = VividAmberGold,
    onSecondary = ObsidianBg,
    secondaryContainer = DeepAmberContainer,
    onSecondaryContainer = SoftAmberText,
    tertiary = SkyCyan,
    onTertiary = ObsidianBg,
    error = CrimsonCoral,
    onError = ObsidianBg,
    errorContainer = DeepCrimsonContainer,
    onErrorContainer = SoftCrimsonText,
    background = ObsidianBg,
    onBackground = IceWhite,
    surface = ObsidianBg,
    onSurface = IceWhite,
    surfaceVariant = SlateSurfaceHigh,
    onSurfaceVariant = SteelMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = SlateSurfaceHigh,
    surfaceContainerHighest = SlateSurfaceHighest,
    outline = HairlineBorder,
    outlineVariant = ColorBorderSubtle
)

val PachiShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PachiBorderTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PachiDarkColorScheme,
        typography = PachiTypography,
        shapes = PachiShapes,
        content = content
    )
}
