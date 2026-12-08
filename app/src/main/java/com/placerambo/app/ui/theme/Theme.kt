package com.placerambo.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = RedAA,
    onPrimary = Color.White,
    primaryContainer = RedSoft,
    onPrimaryContainer = RedDark,
    secondary = Ink,
    onSecondary = Color.White,
    secondaryContainer = Surface2,
    onSecondaryContainer = Ink,
    tertiary = Green,
    onTertiary = Color.White,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Surface2,
    onSurfaceVariant = Muted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAFA),
    surfaceContainer = Surface2,
    surfaceContainerHigh = Color(0xFFEFEFEF),
    surfaceContainerHighest = Color(0xFFE9E9E9),
    outline = Color(0xFF8C8C8C),
    outlineVariant = Line,
    error = RedDark,
    onError = Color.White,
)

val PlaceRamboShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Light theme only for v1 (the website has no dark mode). */
@Composable
fun PlaceRamboTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = PlaceRamboTypography,
        shapes = PlaceRamboShapes,
        content = content,
    )
}
