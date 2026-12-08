package com.placerambo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalDensity
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision

/** Category placeholder colours from the website (PH_COL): background and icon colour. */
private fun placeholderColors(category: String): Pair<Color, Color> = when (category) {
    "cars", "motorcycles", "bajaj" -> Color(0xFFFDECEB) to Color(0xFFB00603)
    "home-rent", "home-sale" -> Color(0xFFE4EFE6) to Color(0xFF1E5A36)
    "land" -> Color(0xFFEFE8DB) to Color(0xFF6E5528)
    "electronics", "phones" -> Color(0xFFEFEFEF) to Color(0xFF141414)
    "fashion" -> Color(0xFFF6E3E1) to Color(0xFF7A2E26)
    "home-garden" -> Color(0xFFEDE6F2) to Color(0xFF4A3560)
    else -> Color(0xFFE6EAF0) to Color(0xFF2E3B4E)
}

@Composable
fun CategoryPlaceholder(category: String, modifier: Modifier = Modifier, iconSize: Dp = 48.dp) {
    val (bg, ink) = placeholderColors(category)
    Box(modifier.background(bg), contentAlignment = Alignment.Center) {
        Icon(Labels.categoryIcon(category), contentDescription = null, tint = ink, modifier = Modifier.size(iconSize))
    }
}

/**
 * A listing photo. [decodeWidth] keeps memory low on small phones (cards decode at about 400 px).
 * Uses the disk cache, so a photo seen once is not downloaded again.
 */
@Composable
fun ListingImage(
    url: String?,
    category: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    decodeWidth: Dp? = 220.dp,
    contentScale: ContentScale = ContentScale.Crop,
    placeholderMemoryKey: String? = null,
) {
    if (url == null) {
        CategoryPlaceholder(category, modifier)
        return
    }
    val context = LocalContext.current
    val px = decodeWidth?.let { with(LocalDensity.current) { it.roundToPx() } }
    val request = ImageRequest.Builder(context)
        .data(url)
        .apply {
            if (px != null) { size(px, px); precision(Precision.INEXACT) }
            if (placeholderMemoryKey != null) placeholderMemoryCacheKey(placeholderMemoryKey)
        }
        .build()
    SubcomposeAsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
        loading = { Box(Modifier.fillMaxSize().background(Color(0xFFF1F1F1))) },
        error = { CategoryPlaceholder(category, Modifier.fillMaxWidth()) },
    )
}
