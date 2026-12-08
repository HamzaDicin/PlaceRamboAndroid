package com.placerambo.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import com.placerambo.app.R
import com.placerambo.app.data.model.Listing
import com.placerambo.app.domain.Format
import java.util.Calendar
import java.util.TimeZone
import kotlin.time.Instant

/** "5 900 000 FDJ / mois", or "Prix sur demande" (website: priceHTML()). */
@Composable
fun priceText(price: Long?, unit: String): String {
    if (price == null) return stringResource(R.string.onRequest)
    val base = "${Format.number(price)} ${stringResource(R.string.currency)}"
    return when (unit) {
        "month" -> "$base ${stringResource(R.string.perMonth)}"
        "day" -> "$base ${stringResource(R.string.perDay)}"
        else -> base
    }
}

@Composable fun priceText(x: Listing) = priceText(x.price, x.priceUnit)

/** "Aujourd'hui", "Hier", "Il y a 3 j", then the date (website: relTime()). */
@Composable
fun relativeTime(iso: String): String {
    val instant = Format.parseInstant(iso) ?: return ""
    val days = Format.daysSince(instant)
    return when {
        days <= 0 -> stringResource(R.string.today)
        days == 1L -> stringResource(R.string.yesterday)
        days < 30 -> stringResource(R.string.daysAgo, days.toString())
        else -> dateText(iso)
    }
}

/** "8 décembre 2026", or "décembre 2026" without the day (website: fmtDate()). Latin digits everywhere. */
@Composable
fun dateText(iso: String?, withDay: Boolean = true): String {
    val instant = iso?.let { Format.parseInstant(it) } ?: return ""
    val months = stringArrayResource(R.array.months)
    return formatDate(instant, months, withDay)
}

fun formatDate(instant: Instant, months: Array<String>, withDay: Boolean, zone: TimeZone = TimeZone.getDefault()): String {
    val c = Calendar.getInstance(zone).apply { timeInMillis = instant.toEpochMilliseconds() }
    val month = months[c.get(Calendar.MONTH)]
    val year = c.get(Calendar.YEAR)
    return if (withDay) "${c.get(Calendar.DAY_OF_MONTH)} $month $year" else "$month $year"
}

/** City and district: "Balbala, PK12". */
@Composable
fun placeText(x: Listing): String = cityName(x.city) + (x.district?.takeIf { it.isNotBlank() }?.let { ", $it" } ?: "")

/** Attribute value with unit or translation (website: attrValue()). */
@Composable
fun attributeValue(key: String, raw: String): String {
    Labels.option(key, raw)?.let { return stringResource(it) }
    val n = raw.toLongOrNull()
    return when {
        // Kept left-to-right so Arabic shows "120 000 km", not "km 120 000".
        key == "mileage" && n != null -> Format.ltr("${Format.number(n)} km")
        key == "surface" && n != null -> Format.ltr("${Format.number(n)} m²")
        else -> raw
    }
}
