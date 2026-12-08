package com.placerambo.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.placerambo.app.R

/**
 * Readex Pro (Google Fonts, OFL), bundled as one variable font that covers Latin and Arabic.
 * Android 8+ uses the exact weights; Android 7 shows the regular cut with synthetic bold.
 */
private fun readex(weight: FontWeight) = Font(
    R.font.readex_pro,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val ReadexPro = FontFamily(
    readex(FontWeight.Light),
    readex(FontWeight.Normal),
    readex(FontWeight.Medium),
    readex(FontWeight.SemiBold),
    readex(FontWeight.Bold),
)

private val base = Typography()
private fun TextStyle.readex() = copy(fontFamily = ReadexPro)

val PlaceRamboTypography = Typography(
    displayLarge = base.displayLarge.readex(),
    displayMedium = base.displayMedium.readex(),
    displaySmall = base.displaySmall.readex(),
    headlineLarge = base.headlineLarge.readex().copy(fontWeight = FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.readex().copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.readex().copy(fontWeight = FontWeight.SemiBold, fontSize = 22.sp),
    titleLarge = base.titleLarge.readex().copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.readex().copy(fontWeight = FontWeight.Medium),
    titleSmall = base.titleSmall.readex().copy(fontWeight = FontWeight.Medium),
    bodyLarge = base.bodyLarge.readex(),
    bodyMedium = base.bodyMedium.readex(),
    bodySmall = base.bodySmall.readex(),
    labelLarge = base.labelLarge.readex().copy(fontWeight = FontWeight.Medium),
    labelMedium = base.labelMedium.readex(),
    labelSmall = base.labelSmall.readex(),
)
