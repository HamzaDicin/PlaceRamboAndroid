package com.placerambo.app.ui.home

import com.placerambo.app.data.FakeSupabase
import com.placerambo.app.data.repo.ListingRepository
import com.placerambo.app.data.row
import com.placerambo.app.data.rows
import com.placerambo.app.testutil.MainDispatcherRule
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val fake = FakeSupabase()

    private fun answerHome() {
        fake.responder = { _, q ->
            when {
                "select=category" in q.split("&") -> """[{"category":"cars"},{"category":"cars"},{"category":"land"}]"""
                q.contains("featured=eq.true") -> rows(row("f1", featured = true))
                q.contains("category=in.(home-rent,home-sale,land)") -> rows(row("p1", category = "land"))
                q.contains("category=in.(cars,motorcycles,bajaj)") -> rows(row("v1"), row("v2"))
                else -> rows(row("l1"), row("l2"), row("l3"))
            } to HttpStatusCode.OK
        }
    }

    @Test fun loadsTheRowsAndCountsLikeTheWebsite() = runTest {
        answerHome()
        val vm = HomeViewModel(ListingRepository(fake.client))
        val s = vm.state.first { !it.loading }
        assertFalse(s.error)
        assertEquals(listOf("f1"), s.featured.map { it.id })
        assertEquals(listOf("l1", "l2", "l3"), s.latest.map { it.id })
        assertEquals(listOf("p1"), s.property.map { it.id })
        assertEquals(listOf("v1", "v2"), s.vehicles.map { it.id })
        assertEquals(mapOf("cars" to 2, "land" to 1), s.counts)
        assertEquals(5, fake.requests.size)
    }

    @Test fun showsAnErrorThenRecoversOnRetry() = runTest {
        fake.status = HttpStatusCode.InternalServerError
        fake.body = """{"message":"boom"}"""
        val vm = HomeViewModel(ListingRepository(fake.client))
        val failed = vm.state.first { !it.loading }
        assertTrue(failed.error && failed.isEmpty)

        answerHome()
        vm.retry()
        val ok = vm.state.first { !it.loading && !it.error }
        assertEquals(3, ok.latest.size)
    }

    @Test fun refreshKeepsTheListWhileLoading() = runTest {
        answerHome()
        val vm = HomeViewModel(ListingRepository(fake.client))
        vm.state.first { !it.loading }
        vm.refresh()
        val s = vm.state.first { !it.refreshing }
        assertEquals(3, s.latest.size)
        assertFalse(s.loading)
    }
}
