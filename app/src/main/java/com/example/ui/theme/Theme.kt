package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val LuminaDarkColorScheme = darkColorScheme(
    primary = CinemaCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = CinemaCyanDeep,
    onPrimaryContainer = TextPrimary,
    secondary = CinemaAmber,
    onSecondary = ObsidianVoid,
    secondaryContainer = Color(0xFF422A06),
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = CinemaMint,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = BorderSubtle,
    outlineVariant = Color(0xFF2B3952),
    error = CinemaCoral,
    onError = ObsidianVoid,
)

val LuminaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun LuminaTvTheme(
    accentOverride: Color? = null,
    content: @Composable () -> Unit,
) {
    val scheme = if (accentOverride != null) {
        LuminaDarkColorScheme.copy(primary = accentOverride)
    } else {
        LuminaDarkColorScheme
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = LuminaTypography,
        shapes = LuminaShapes,
        content = content,
    )
}
