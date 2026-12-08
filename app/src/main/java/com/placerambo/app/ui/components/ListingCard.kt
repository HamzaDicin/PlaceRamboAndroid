package com.placerambo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.placerambo.app.R
import com.placerambo.app.data.model.Listing
import com.placerambo.app.ui.theme.Amber
import com.placerambo.app.ui.theme.Ink
import com.placerambo.app.ui.theme.RedAA

/** An ad in a list (website: card()). The whole card is one button for screen readers. */
@Composable
fun ListingCard(x: Listing, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val price = priceText(x)
    val place = placeText(x)
    val time = relativeTime(x.createdAt)
    val sold = stringResource(R.string.sold)
    val featured = stringResource(R.string.featured)
    val rent = stringResource(R.string.rent)
    val badge = when {
        x.isSold -> sold
        x.featured -> featured
        x.dealType == "rent" -> rent
        else -> null
    }
    val description = listOfNotNull(x.title, price, badge, place, time).joinToString(", ")

    Card(
        onClick = onClick,
        // One button with one description; the texts inside are not read a second time.
        modifier = modifier.semantics { contentDescription = description },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
    ) {
      Column(Modifier.clearAndSetSemantics { }) {
        Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
            ListingImage(
                url = x.images.firstOrNull(),
                category = x.category,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).alpha(if (x.isSold) 0.6f else 1f),
                placeholderMemoryKey = null,
            )
            if (badge != null) {
                val bg = when {
                    x.isSold -> Ink
                    x.featured -> Amber
                    else -> RedAA
                }
                Text(
                    badge,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(8.dp).background(bg, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            if (x.images.size > 1) {
                Row(
                    Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(Icons.Outlined.PhotoCamera, null, tint = Color.White, modifier = Modifier.size(12.dp))
                    Text(x.images.size.toString(), color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(price, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RedAA, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(x.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, minLines = 2)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Place, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    place, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
            }
            Text(time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
}
