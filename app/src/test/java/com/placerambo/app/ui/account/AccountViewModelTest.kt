package com.placerambo.app.ui.account

import com.placerambo.app.data.FakeSupabase
import com.placerambo.app.data.repo.AuthRepository
import com.placerambo.app.data.repo.ListingRepository
import com.placerambo.app.data.row
import com.placerambo.app.data.rows
import com.placerambo.app.data.sessionJson
import com.placerambo.app.testutil.MainDispatcherRule
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AccountViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val fake = FakeSupabase()

    init {
        fake.responder = { path, q ->
            when {
                path.endsWith("/auth/v1/token") -> sessionJson() to HttpStatusCode.OK
                path.endsWith("get_my_profile") -> """{"full_name":"Awa"}""" to HttpStatusCode.OK
                path.endsWith("platform_settings") -> """[{"require_approval":false,"guest_requires_approval":true}]""" to HttpStatusCode.OK
                path.endsWith("/listings") && q.contains("user_id=eq.u1") -> rows(row("a1"), row("a2", status = "sold")) to HttpStatusCode.OK
                else -> "[]" to HttpStatusCode.OK
            }
        }
    }

    private suspend fun <T> real(block: suspend () -> T) = withContext(Dispatchers.Default) { withTimeout(5_000) { block() } }

    @Test fun signedInUserSeesTheirAdsAndCanChangeThem() = runTest {
        val auth = AuthRepository(fake.client)
        val vm = AccountViewModel(auth, ListingRepository(fake.client))
        auth.signIn("awa@example.com", "secret1")
        val ads = real { vm.ads.first { it.items.size == 2 } }
        assertEquals(listOf("a1", "a2"), ads.items.map { it.id })

        vm.setStatus(ads.items[0], "paused")
        real { vm.ads.first { s -> s.items.first().status == "paused" && s.busy.isEmpty() } }
        assertTrue(fake.requests.any { it.method == HttpMethod.Patch })

        vm.delete(ads.items[1])
        assertEquals(AccountEvent.Deleted, real { vm.events.first() })
        assertEquals(listOf("a1"), vm.ads.value.items.map { it.id })
    }
}
