package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MechDarkColorScheme = darkColorScheme(
    primary = MechCyan,
    onPrimary = MechVoid,
    primaryContainer = MechPanelElevated,
    onPrimaryContainer = MechCyan,
    secondary = MechAmber,
    onSecondary = MechVoid,
    secondaryContainer = MechAmberGlow,
    onSecondaryContainer = MechAmberSoft,
    tertiary = MechEmerald,
    onTertiary = MechVoid,
    background = MechVoid,
    onBackground = MechTextPrimary,
    surface = MechObsidian,
    onSurface = MechTextPrimary,
    surfaceVariant = MechSlate,
    onSurfaceVariant = MechTextSecondary,
    surfaceContainerLowest = MechVoid,
    surfaceContainerLow = MechObsidian,
    surfaceContainer = MechSlate,
    surfaceContainerHigh = MechPanel,
    surfaceContainerHighest = MechPanelElevated,
    outline = MechBorder,
    outlineVariant = MechBorderBright,
    error = MechCrimson,
    onError = MechVoid,
)

private val MechShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun MechLabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MechDarkColorScheme,
        typography = MechTypography,
        shapes = MechShapes,
        content = content,
    )
}
