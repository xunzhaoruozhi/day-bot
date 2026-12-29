package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DayOsLightColorScheme = lightColorScheme(
    primary = MintPrimary,
    onPrimary = Color.White,
    primaryContainer = MintSoft,
    onPrimaryContainer = MintDeep,
    secondary = SkyAccent,
    onSecondary = Color.White,
    secondaryContainer = SkySoft,
    onSecondaryContainer = SkyDeep,
    tertiary = TwilightEnd,
    onTertiary = Color.White,
    tertiaryContainer = StatusPurpleBg,
    onTertiaryContainer = StatusPurple,
    background = CanvasWhite,
    onBackground = TextPrimary,
    surface = CardWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = TextSecondary,
    outline = CardBorder,
    outlineVariant = Color(0xFFDCE7F0),
    error = StatusDanger,
    onError = Color.White,
    errorContainer = StatusDangerBg,
    onErrorContainer = StatusDanger
)

val DayOsShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun DayOsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DayOsLightColorScheme,
        typography = DayOsTypography,
        shapes = DayOsShapes,
        content = content
    )
}
