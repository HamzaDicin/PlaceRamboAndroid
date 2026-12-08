package com.placerambo.app.domain

import com.placerambo.app.data.model.Listing
import com.placerambo.app.data.row
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The website's post rules (js/app.js: newPost, bindPost, readStep, validate). */
class PostDraftTest {
    @Test fun pickingACategoryUsesItsDefaults() {
        val car = PostDraft().pickCategory("cars")
        assertEquals(2, car.step)
        assertEquals("sale" to "total", car.deal to car.priceUnit)
        assertEquals("rent" to "month", PostDraft().pickCategory("home-rent").let { it.deal to it.priceUnit })
        assertEquals("service", PostDraft().pickCategory("jobs").deal)
    }

    @Test fun anotherCategoryClearsAttributesAndCondition() {
        val d = PostDraft().pickCategory("cars").setAttribute("brand", "Toyota").copy(condition = "used")
        assertEquals(mapOf("brand" to "Toyota"), d.pickCategory("cars").attributes)
        val other = d.pickCategory("phones")
        assertTrue(other.attributes.isEmpty())
        assertEquals("", other.condition)
    }

    @Test fun dealChangesThePriceUnitLikeTheWebsite() {
        val d = PostDraft().pickCategory("cars")
        assertEquals("day", d.pickDeal("rent").priceUnit)
        assertEquals("month", d.copy(priceUnit = "month").pickDeal("rent").priceUnit)
        assertEquals("total", d.pickDeal("rent").pickDeal("sale").priceUnit)
    }

    @Test fun eachStepChecksItsOwnFields() {
        assertEquals(setOf(DraftField.Category), PostDraft().problems())
        val d = PostDraft().pickCategory("cars")
        assertEquals(setOf(DraftField.Title), d.copy(title = " ab ").problems())
        assertTrue(d.copy(title = "abc").problems().isEmpty())
        assertTrue(d.copy(step = 3).problems().isEmpty())
        assertEquals(setOf(DraftField.Phone), d.copy(step = 4, phone = "77 12").problems())
        assertTrue(d.copy(step = 4, phone = "77 12 34 56").problems().isEmpty())
    }

    @Test fun rowIsCleanedForTheDatabase() {
        val d = PostDraft().pickCategory("home-rent").copy(
            title = "  Villa à Haramous  ", price = "150000", district = " ", condition = "used",
            attributes = mapOf("rooms" to "4", "surface" to "120", "brand" to "not for houses", "propertyType" to "villa"),
            phone = " 77 12 34 56 ",
        )
        val r = d.toRow(listOf("https://x/1.jpg"))
        assertEquals("Villa à Haramous", r.title)
        assertEquals(150000L, r.price)
        assertNull(r.district)
        assertNull("home-rent has no condition", r.condition)
        assertEquals(JsonPrimitive(4L), r.attributes["rooms"])
        assertEquals(JsonPrimitive(120L), r.attributes["surface"])
        assertEquals(JsonPrimitive("villa"), r.attributes["propertyType"])
        assertNull(r.attributes["brand"])
        assertEquals("77 12 34 56", r.contact_phone)
        assertNull(d.copy(price = "").toRow(emptyList()).price)
    }

    @Test fun existingAdOpensAtDetails() {
        val x = Json { ignoreUnknownKeys = true }.decodeFromString<Listing>(row("a1"))
        val d = PostDraft.from(x)
        assertEquals(2, d.step)
        assertEquals("Toyota", d.attributes["brand"])
        assertEquals(listOf(DraftPhoto.Remote("https://x/a.jpg"), DraftPhoto.Remote("https://x/b.jpg")), d.photos)
        assertEquals("1500000", d.price)
        assertEquals("77123456", d.phone)
    }
}
