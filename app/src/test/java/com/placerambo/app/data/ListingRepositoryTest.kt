package com.placerambo.app.data

import com.placerambo.app.data.repo.ListingRepository
import com.placerambo.app.domain.ListingQuery
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The app must send the same queries as js/data.js. */
class ListingRepositoryTest {
    private val fake = FakeSupabase()
    private val repo = ListingRepository(fake.client)

    private fun params() = fake.lastQuery.split("&").toList()
    private fun has(expected: String) = assertTrue("missing $expected in ${fake.lastQuery}", params().contains(expected))

    @Test fun homeLatestIsActiveNewestFirst() = runTest {
        repo.list(ListingQuery(), limit = 8)
        assertEquals("/rest/v1/listings", fake.lastPath)
        has("status=eq.active")
        has("order=created_at.desc.nullslast") // created_at is never null: same order as the website
        assertTrue(params().any { it.startsWith("select=") && it.contains("seller:profiles!listings_user_id_fkey(full_name,created_at,is_verified)") })
        has("offset=0"); has("limit=8")
    }

    @Test fun searchUsesTheWebsitesFiltersAndPerWordMatching() = runTest {
        val q = ListingQuery(
            q = "Hilux, (2018)", category = "cars", city = "balbala", deal = "sale", condition = "used",
            min = 100_000, max = 5_000_000, includeSold = true, sort = ListingQuery.Sort.PRICE_ASC,
        )
        repo.page(q, 20, 39, withCount = true)
        val p = params()
        has("status=in.(active,sold)")
        has("category=eq.cars")
        has("city=eq.balbala")
        has("deal_type=eq.sale")
        has("condition=eq.used")
        has("price=gte.100000")
        has("price=lte.5000000")
        val and = params().single { it.startsWith("and=(") }
        assertTrue(and, and.contains("or(title.ilike.%Hilux%,description.ilike.%Hilux%,district.ilike.%Hilux%)"))
        assertTrue(and, and.contains("or(title.ilike.%2018%,description.ilike.%2018%,district.ilike.%2018%)"))
        has("order=price.asc.nullslast")
        has("offset=20"); has("limit=20")
        assertTrue("Prefer header: ${fake.requests.last().headers.entries()}", fake.requests.last().headers.getAll("Prefer").orEmpty().any { it.contains("count=exact") })
    }

    @Test fun rowsAndSimilarAds() = runTest {
        repo.list(ListingQuery(categories = listOf("home-rent", "home-sale", "land")), 8)
        has("category=in.(home-rent,home-sale,land)")
        repo.list(ListingQuery(category = "cars", exclude = "abc"), 8)
        has("id=neq.abc")
        repo.list(ListingQuery(featured = true), 8)
        has("featured=eq.true")
    }

    @Test fun priceDescendingPutsAdsWithoutPriceLast() = runTest {
        repo.list(ListingQuery(sort = ListingQuery.Sort.PRICE_DESC), 20)
        has("order=price.desc.nullslast")
    }

    @Test fun emptyIdListMakesNoRequest() = runTest {
        val page = repo.page(ListingQuery(ids = emptyList()), 0, 19)
        assertTrue(page.items.isEmpty())
        assertTrue(fake.requests.isEmpty())
    }

    @Test fun countsActiveAdsPerCategory() = runTest {
        fake.body = """[{"category":"cars"},{"category":"cars"},{"category":"land"}]"""
        val counts = repo.countByCategory()
        assertEquals(mapOf("cars" to 2, "land" to 1), counts)
        has("select=category")
        has("status=eq.active")
    }

    @Test fun viewCounterCallsTheRpc() = runTest {
        fake.body = ""
        repo.incrementViews("abc")
        assertEquals("/rest/v1/rpc/increment_views", fake.lastPath)
    }

    @Test fun decodesARealRow() = runTest {
        fake.body = """[{"id":"1","user_id":"u","category":"motorcycles","deal_type":"sale","title":"Moto hero","description":"",
            "price":175000,"price_unit":"total","negotiable":true,"city":"djibouti","district":"Balbala","condition":"like-new",
            "attributes":{"engine":100},"images":["https://x/a.jpg"],"contact_phone":"77000000","whatsapp":true,"status":"active",
            "featured":false,"views":2,"created_at":"2026-11-13T09:23:37.82265+00:00","moderation":"pending","moderation_note":null,
            "by_guest":false,"seller":{"full_name":"Mukhtar","created_at":"2026-11-13T09:18:08.872739+00:00","is_verified":false}}]"""
        val x = repo.list(ListingQuery(), 1).single()
        assertEquals(175000L, x.price)
        assertEquals("100", x.attribute("engine"))
        assertEquals("Mukhtar", x.seller?.fullName)
    }
}
