package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StrikeOpsColorScheme = darkColorScheme(
    primary = TacticalGold,
    onPrimary = ObsidianBg,
    primaryContainer = TacticalGoldDim,
    onPrimaryContainer = TextPrimary,
    secondary = TacticalCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = SteelSurfaceHighest,
    onSecondaryContainer = TextPrimary,
    tertiary = TacticalEmerald,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SteelSurface,
    onSurface = TextPrimary,
    surfaceVariant = SteelSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    outline = SteelOutline,
    outlineVariant = SteelOutlineGold,
    error = TacticalCrimson,
    onError = TextPrimary
)

private val StrikeOpsShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@Composable
fun StrikeOpsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StrikeOpsColorScheme,
        typography = StrikeOpsTypography,
        shapes = StrikeOpsShapes,
        content = content
    )
}
