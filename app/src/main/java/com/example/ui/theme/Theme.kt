package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LuminaDarkColorScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = OnAmber,
    primaryContainer = AmberContainer,
    onPrimaryContainer = AmberLight,
    secondary = StudioTeal,
    onSecondary = ObsidianCanvas,
    secondaryContainer = StudioTealContainer,
    onSecondaryContainer = StudioTeal,
    tertiary = StudioViolet,
    onTertiary = ObsidianCanvas,
    background = ObsidianCanvas,
    onBackground = TitaniumWhite,
    surface = StudioSurface,
    onSurface = TitaniumWhite,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = SilverText,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHighlight,
    outline = StudioBorder,
    outlineVariant = StudioBorder.copy(alpha = 0.55f),
    error = StudioCoral,
    onError = ObsidianCanvas,
    errorContainer = StudioCoralContainer,
    onErrorContainer = StudioCoral
)

val LuminaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LuminaStudioTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LuminaDarkColorScheme,
        typography = Typography,
        shapes = LuminaShapes,
        content = content
    )
}
