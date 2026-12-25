package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val GoyShakanColorScheme = darkColorScheme(
    primary = CyanGlow,
    onPrimary = ObsidianDeep,
    secondary = CoralNode,
    onSecondary = ObsidianDeep,
    tertiary = AmberNode,
    onTertiary = ObsidianDeep,
    background = ObsidianDeep,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianMid,
    onSurfaceVariant = TextSecondary,
    error = CrimsonArmored,
    onError = TextPrimary,
    outline = ObsidianGlassBorder,
)

private val GoyShakanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun GoyShakanTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = GoyShakanColorScheme,
            typography = Typography,
            shapes = GoyShakanShapes,
            content = content,
        )
    }
}
