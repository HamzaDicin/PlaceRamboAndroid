package com.placerambo.app.ui.search

import androidx.lifecycle.SavedStateHandle
import androidx.paging.testing.asSnapshot
import com.placerambo.app.data.FakeSupabase
import com.placerambo.app.data.repo.ListingRepository
import com.placerambo.app.data.row
import com.placerambo.app.data.rows
import com.placerambo.app.domain.ListingQuery
import com.placerambo.app.testutil.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SearchViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val fake = FakeSupabase(body = rows(row("a"), row("b")))

    private fun vm(args: Map<String, Any?> = emptyMap()) = SearchViewModel(ListingRepository(fake.client), SavedStateHandle(args))

    @Test fun routeArgumentsBecomeTheFirstQuery() = runTest {
        val vm = vm(mapOf("q" to "hilux", "category" to "cars", "city" to "balbala"))
        assertEquals(ListingQuery(q = "hilux", category = "cars", city = "balbala", includeSold = true), vm.query.value)
        val items = vm.results.asSnapshot()
        assertEquals(listOf("a", "b"), items.map { it.id })
        val q = fake.lastQuery
        assertTrue(q, q.contains("category=eq.cars") && q.contains("city=eq.balbala") && q.contains("status=in.(active,sold)"))
        assertTrue(q, q.contains("title.ilike.%hilux%"))
        assertEquals(42L, vm.total.value) // from Content-Range: 0-19/42
    }

    @Test fun unknownCategoryOrCityFromALinkIsIgnored() {
        val vm = vm(mapOf("category" to "spaceships", "city" to "paris"))
        assertEquals(null, vm.query.value.category)
        assertEquals(null, vm.query.value.city)
    }

    @Test fun filtersSortAndResetChangeTheQuery() = runTest {
        val vm = vm()
        vm.applyFilters(ListingQuery(category = "home-rent", city = "djibouti", deal = "rent", min = 50_000, max = 200_000, condition = "new"))
        vm.setSort(ListingQuery.Sort.PRICE_ASC)
        vm.results.asSnapshot()
        val q = fake.lastQuery
        listOf("category=eq.home-rent", "city=eq.djibouti", "deal_type=eq.rent", "price=gte.50000", "price=lte.200000", "condition=eq.new", "order=price.asc.nullslast")
            .forEach { assertTrue("$it in $q", q.contains(it)) }
        assertTrue(vm.query.value.hasFilters)

        vm.resetFilters()
        assertFalse(vm.query.value.hasFilters)
        assertEquals(ListingQuery.Sort.NEW, vm.query.value.sort)
    }

    @Test fun typingKeepsTheTextAndSearchesForIt() = runTest {
        val vm = vm()
        vm.setText("iphone 13")
        assertEquals("iphone 13", vm.query.value.q)
        vm.results.asSnapshot()
        val q = fake.lastQuery
        assertTrue(q, q.contains("title.ilike.%iphone%") && q.contains("title.ilike.%13%"))
    }

    @Test fun emptyResultIsEmpty() = runTest {
        fake.body = "[]"
        val vm = vm(mapOf("q" to "zzz"))
        assertTrue(vm.results.asSnapshot().isEmpty())
    }
}
