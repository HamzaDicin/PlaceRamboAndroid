package com.placerambo.app.ui.listing

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.placerambo.app.R
import com.placerambo.app.domain.Format
import com.placerambo.app.ui.components.CategoryPlaceholder
import com.placerambo.app.ui.components.ListingImage

/** Swipeable photos with a "2 / 5" counter. Tapping a photo opens it full screen. */
@Composable
fun Gallery(images: List<String>, category: String, title: String, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (images.isEmpty()) {
        CategoryPlaceholder(category, modifier.fillMaxWidth().aspectRatio(4f / 3f), iconSize = 96.dp)
        return
    }
    val pager = rememberPagerState { images.size }
    val open = stringResource(R.string.open_photo)
    Box(modifier.fillMaxWidth().aspectRatio(4f / 3f).background(Color(0xFFF1F1F1))) {
        HorizontalPager(pager, modifier = Modifier.fillMaxSize(), key = { images[it] }) { i ->
            val cd = stringResource(R.string.photo_position, (i + 1).toString(), images.size.toString())
            ListingImage(
                url = images[i],
                category = category,
                contentDescription = "$title, $cd",
                decodeWidth = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clickable(onClickLabel = open, role = Role.Image) { onOpen(i) },
            )
        }
        if (images.size > 1) Counter(pager.currentPage, images.size, Modifier.align(Alignment.BottomEnd).padding(10.dp))
    }
}

@Composable
private fun Counter(page: Int, count: Int, modifier: Modifier) {
    Text(
        Format.ltr("${page + 1} / $count"),
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier.background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Full-screen photos: swipe between them, pinch or double-tap to zoom. */
@Composable
fun PhotoViewer(images: List<String>, start: Int, category: String, title: String, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val pager = rememberPagerState(initialPage = start) { images.size }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(pager, modifier = Modifier.fillMaxSize(), key = { images[it] }) { i ->
                val cd = stringResource(R.string.photo_position, (i + 1).toString(), images.size.toString())
                ZoomableImage(images[i], category, "$title, $cd")
            }
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(8.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.close), tint = Color.White)
            }
            if (images.size > 1) Counter(pager.currentPage, images.size, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp))
        }
    }
}

@Composable
private fun ZoomableImage(url: String, category: String, description: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier.fillMaxSize().clipToBounds()
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f })
            }
            .pointerInput(Unit) {
                // Zoom with two fingers; when zoomed in, one finger moves the photo. At 1x the pager swipes.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val zoom = event.calculateZoom()
                        if (zoom != 1f || scale > 1f) {
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            val pan = event.calculatePan()
                            val maxX = size.width * (scale - 1f) / 2f
                            val maxY = size.height * (scale - 1f) / 2f
                            offset = if (scale == 1f) Offset.Zero
                            else Offset((offset.x + pan.x).coerceIn(-maxX, maxX), (offset.y + pan.y).coerceIn(-maxY, maxY))
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        ListingImage(
            url = url,
            category = category,
            contentDescription = null,
            decodeWidth = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale; scaleY = scale
                translationX = offset.x; translationY = offset.y
            },
        )
    }
}
