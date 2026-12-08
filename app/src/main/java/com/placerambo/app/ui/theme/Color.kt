package com.placerambo.app.ui.theme

import androidx.compose.ui.graphics.Color

/** Brand red from the website (#EE0A06): logo, badges, decoration. */
val BrandRed = Color(0xFFEE0A06)

/**
 * Same red, a touch darker, for text and for white text on red buttons.
 * #EE0A06 on white is 4.49:1, just under WCAG AA (4.5:1); #E00A06 is 4.97:1.
 */
val RedAA = Color(0xFFE00A06)
val RedDark = Color(0xFFB00603)
val RedSoft = Color(0xFFFDECEB)
val Ink = Color(0xFF141414)
val Ink2 = Color(0xFF3A3A3A)
val Muted = Color(0xFF666666)   // 5.7:1 on white
val Line = Color(0xFFE6E6E6)
val Surface2 = Color(0xFFF5F5F5)
val Green = Color(0xFF17663F)
val GreenSoft = Color(0xFFE3F3EA)
val Amber = Color(0xFF8A5A00)
val AmberSoft = Color(0xFFFFF3D6)
val WhatsApp = Color(0xFF128C4A)  // darker than #25D366 so white text passes AA
