package com.placerambo.app.domain

import com.placerambo.app.core.AppConfig
import java.net.URLEncoder
import kotlin.time.Clock
import kotlin.time.Instant

/** Formatting rules copied from js/app.js. Pure Kotlin, so they are unit-tested. */
object Format {
    private const val NBSP = ' '
    private const val DAY_MS = 86_400_000L

    /** 5900000 → "5 900 000" (fr-FR grouping, Latin digits in every language, as on the website). */
    fun number(n: Long): String {
        val digits = kotlin.math.abs(n).toString()
        val sb = StringBuilder()
        digits.forEachIndexed { i, c ->
            if (i > 0 && (digits.length - i) % 3 == 0) sb.append(NBSP)
            sb.append(c)
        }
        return (if (n < 0) "-" else "") + sb
    }

    fun number(n: Int) = number(n.toLong())

    /** Days between the ad's creation and now, like relTime() on the website. */
    fun daysSince(createdAt: Instant, now: Instant = Clock.System.now()): Long =
        Math.floorDiv(now.toEpochMilliseconds() - createdAt.toEpochMilliseconds(), DAY_MS)

    fun parseInstant(iso: String?): Instant? = iso?.let { runCatching { Instant.parse(it) }.getOrNull() }

    /** Digits only. */
    fun phoneDigits(phone: String?): String = phone.orEmpty().filter { it.isDigit() }

    /** International form without "+": 77 12 34 56 → 25377123456 (website: intl()). */
    fun phoneIntl(phone: String?): String {
        val d = phoneDigits(phone)
        return if (d.startsWith(AppConfig.PHONE_PREFIX)) d else AppConfig.PHONE_PREFIX + d
    }

    fun telUri(phone: String?) = "tel:+${phoneIntl(phone)}"

    /** https://wa.me/253…?text=<title> — PlaceRambo (website's prefilled message). */
    fun whatsAppUrl(phone: String?, title: String): String {
        val text = URLEncoder.encode("$title — PlaceRambo", "UTF-8").replace("+", "%20")
        return "https://wa.me/${phoneIntl(phone)}?text=$text"
    }

    /** "Moussa Garad" → "MG" (website: initials()). */
    fun initials(name: String?): String =
        name.orEmpty().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

    /** Keeps numbers such as phone numbers and versions left-to-right inside Arabic text (Unicode isolate). */
    fun ltr(text: String): String = buildString { append(LRI); append(text); append(PDI) }

    private const val LRI = '\u2066'
    private const val PDI = '\u2069'
}
