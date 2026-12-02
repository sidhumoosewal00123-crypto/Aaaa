package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkNavyColorScheme = darkColorScheme(
    primary = ElectricYellow,
    onPrimary = NavyDeep,
    primaryContainer = ElectricYellowContainer,
    onPrimaryContainer = ElectricYellowBright,
    secondary = InfoCyan,
    onSecondary = NavyDeep,
    secondaryContainer = NavyElevated,
    onSecondaryContainer = CrispWhite,
    tertiary = ProfitEmerald,
    onTertiary = NavyDeep,
    background = NavyDeep,
    onBackground = CrispWhite,
    surface = NavySurface,
    onSurface = CrispWhite,
    surfaceVariant = NavyCard,
    onSurfaceVariant = MutedBlueGrey,
    surfaceContainerLowest = NavyDeep,
    surfaceContainerLow = NavySurface,
    surfaceContainer = NavyCard,
    surfaceContainerHigh = NavyElevated,
    outline = NavyBorder,
    outlineVariant = SubtleBlueGrey,
    error = LossCoral,
    onError = CrispWhite
)

private val LightElectricColorScheme = lightColorScheme(
    primary = NavyDeep,
    onPrimary = CrispWhite,
    primaryContainer = ElectricYellow,
    onPrimaryContainer = NavyDeep,
    secondary = ElectricYellowDark,
    onSecondary = CrispWhite,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = NavyDeep,
    tertiary = ProfitEmeraldDark,
    onTertiary = CrispWhite,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted,
    surfaceContainerLowest = CrispWhite,
    surfaceContainerLow = LightBackground,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceVariant,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = LossCoralDark,
    onError = CrispWhite
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TasawarElectricTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkNavyColorScheme else LightElectricColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
