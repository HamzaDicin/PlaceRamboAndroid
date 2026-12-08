package com.placerambo.app.ui.listing

import androidx.lifecycle.SavedStateHandle
import com.placerambo.app.data.FakeSupabase
import com.placerambo.app.data.repo.FavoriteRepository
import com.placerambo.app.data.repo.ListingRepository
import com.placerambo.app.data.repo.ReportRepository
import com.placerambo.app.data.repo.SessionRepository
import com.placerambo.app.data.row
import com.placerambo.app.data.rows
import com.placerambo.app.testutil.MainDispatcherRule
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ListingViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val fake = FakeSupabase()
    private val listings = ListingRepository(fake.client)
    private val session = SessionRepository(fake.client)

    init {
        fake.responder = { path, q ->
            when {
                path.endsWith("/rpc/increment_views") -> "" to HttpStatusCode.NoContent
                path.endsWith("/reports") -> "" to HttpStatusCode.Created
                q.contains("id=eq.ad1") -> rows(row("ad1")) to HttpStatusCode.OK
                q.contains("id=eq.gone") -> "[]" to HttpStatusCode.OK
                q.contains("id=neq.ad1") -> rows(row("s1"), row("s2")) to HttpStatusCode.OK
                else -> "[]" to HttpStatusCode.OK
            }
        }
    }

    private fun vm(id: String = "ad1") = ListingViewModel(
        listings, FavoriteRepository(fake.client, session), ReportRepository(fake.client), session,
        SavedStateHandle(mapOf("id" to id)),
    )

    @Test fun showsTheAdAndSimilarAdsAndCountsTheViewOnce() = runTest {
        val vm = vm()
        val ready = vm.state.first { it is ListingUiState.Ready && it.similar.isNotEmpty() } as ListingUiState.Ready
        assertEquals("ad1", ready.listing.id)
        assertEquals(listOf("s1", "s2"), ready.similar.map { it.id })
        assertTrue(fake.lastQueryOf { it.contains("id=neq.ad1") }.contains("category=eq.cars"))

        // Opening the same ad again in the same app session does not count a second view (website: S.viewed).
        vm().state.first { it is ListingUiState.Ready }
        assertEquals(1, fake.count("/rest/v1/rpc/increment_views"))
    }

    @Test fun missingAdIsNotFound() = runTest {
        assertEquals(ListingUiState.NotFound, vm("gone").state.first { it != ListingUiState.Loading })
    }

    @Test fun guestTappingFavoriteIsAskedToSignIn() = runTest {
        val vm = vm()
        vm.toggleFavorite()
        assertEquals(ListingEvent.LoginForFav, vm.events.first())
        assertFalse(vm.isFavorite.value)
        assertTrue(fake.requests.none { it.url.encodedPath.endsWith("/favorites") })
    }

    @Test fun guestCanReportWithoutAReporterId() = runTest {
        val vm = vm()
        var closed = false
        vm.report("  Arnaque  ") { closed = true }
        assertEquals(ListingEvent.ReportSent, vm.events.first())
        assertTrue(closed)
        val body = fake.requests.single { it.url.encodedPath.endsWith("/reports") }.bodyText()
        assertTrue(body, body.contains("\"listing_id\":\"ad1\"") && body.contains("\"reason\":\"Arnaque\""))
        assertFalse(body, body.contains("reporter_id\":\"")) // null for guests
    }

    @Test fun blankReportIsNotSent() = runTest {
        vm().report("   ") {}
        assertTrue(fake.requests.none { it.url.encodedPath.endsWith("/reports") })
    }

    private fun FakeSupabase.lastQueryOf(match: (String) -> Boolean): String =
        requests.map { java.net.URLDecoder.decode(it.url.encodedQuery, "UTF-8") }.last(match)

    private fun HttpRequestData.bodyText(): String = when (val b = body) {
        is OutgoingContent.ByteArrayContent -> b.bytes().decodeToString()
        else -> b.toString()
    }
}
