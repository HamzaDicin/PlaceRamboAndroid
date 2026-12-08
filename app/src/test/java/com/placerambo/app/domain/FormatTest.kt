package com.placerambo.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Instant

class FormatTest {
    @Test fun groupsThousandsWithSpacesLikeTheWebsite() {
        assertEquals("5 900 000", Format.number(5_900_000))
        assertEquals("950", Format.number(950))
        assertEquals("1 000", Format.number(1000))
        assertEquals("0", Format.number(0))
    }

    @Test fun daysSincePosting() {
        val now = Instant.parse("2026-12-08T12:00:00Z")
        assertEquals(0, Format.daysSince(Instant.parse("2026-12-08T01:00:00Z"), now))
        assertEquals(1, Format.daysSince(Instant.parse("2026-12-07T11:00:00Z"), now))
        assertEquals(30, Format.daysSince(Instant.parse("2026-11-08T12:00:00Z"), now))
        assertEquals("2026-11-13T09:23:37.822650Z", Format.parseInstant("2026-11-13T09:23:37.82265+00:00").toString())
    }

    @Test fun phoneLinksUseCountryPrefix253() {
        assertEquals("25377123456", Format.phoneIntl("77 12 34 56"))
        assertEquals("25377123456", Format.phoneIntl("+253 77 12 34 56"))
        assertEquals("tel:+25377123456", Format.telUri("77-12-34-56"))
        assertEquals("https://wa.me/25377123456?text=Hilux%202018%20%E2%80%94%20PlaceRambo", Format.whatsAppUrl("77123456", "Hilux 2018"))
    }

    @Test fun initials() {
        assertEquals("MG", Format.initials("Moussa Garad Motors"))
        assertEquals("?", Format.initials("  "))
    }

    @Test fun searchWordsAreCleanedLikeTheWebsite() {
        assertEquals(listOf("Land", "Cruiser"), ListingQuery(q = "  Land,Cruiser ").words)
        assertEquals(listOf("a", "b", "c", "d", "e"), ListingQuery(q = "a b c d e f g").words)
        assertEquals(listOf("100", "m2"), ListingQuery(q = "100% (m2)*").words)
    }
}
