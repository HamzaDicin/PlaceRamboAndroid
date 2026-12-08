package com.placerambo.app.ui.account

import com.placerambo.app.data.FakeSupabase
import com.placerambo.app.data.repo.AuthRepository
import com.placerambo.app.data.repo.AuthState
import com.placerambo.app.data.repo.ListingRepository
import com.placerambo.app.data.repo.PostRepository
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProfileViewModelDeleteTest {
    @get:Rule val main = MainDispatcherRule()
    private val fake = FakeSupabase()
    private val photo = "https://test.supabase.co/storage/v1/object/public/listing-images/u1/1-abc.jpg"
    private var rpcFails = false

    init {
        fake.responder = { path, q ->
            when {
                path.endsWith("/auth/v1/token") -> sessionJson() to HttpStatusCode.OK
                path.endsWith("get_my_profile") -> """{"full_name":"Awa"}""" to HttpStatusCode.OK
                path.endsWith("delete_my_account") -> if (rpcFails) """{"message":"x"}""" to HttpStatusCode.InternalServerError else "" to HttpStatusCode.NoContent
                path.endsWith("/listings") && q.contains("user_id=eq.u1") ->
                    rows(row("a1").replace("https://x/a.jpg", photo)) to HttpStatusCode.OK
                else -> "[]" to HttpStatusCode.OK
            }
        }
    }

    private suspend fun <T> real(block: suspend () -> T) = withContext(Dispatchers.Default) { withTimeout(5_000) { block() } }

    @Test fun deletesPhotosThenTheAccountAndSignsOut() = runTest {
        val auth = AuthRepository(fake.client)
        val vm = ProfileViewModel(auth, ListingRepository(fake.client), PostRepository(fake.client))
        auth.signIn("awa@example.com", "secret1")
        real { auth.state.first { it is AuthState.SignedIn } }

        vm.deleteAccount()
        val end = real { vm.deleting.first { it.done || it.error != null } }
        assertTrue("state $end requests ${fake.requests.map { it.method.value + " " + it.url.encodedPath }}", end.done)
        val paths = fake.requests.map { it.method to it.url.encodedPath }
        val storage = paths.indexOfFirst { it.first == HttpMethod.Delete && it.second.startsWith("/storage/v1/object/listing-images") }
        val rpc = paths.indexOfFirst { it.second.endsWith("/rpc/delete_my_account") }
        assertTrue("photos deleted: $paths", storage >= 0)
        assertTrue("account deleted after the photos: $paths", rpc > storage)
        real { auth.state.first { it !is AuthState.SignedIn } }
    }

    @Test fun aFailureIsShownAndTheUserStaysSignedIn() = runTest {
        rpcFails = true
        val auth = AuthRepository(fake.client)
        val vm = ProfileViewModel(auth, ListingRepository(fake.client), PostRepository(fake.client))
        auth.signIn("awa@example.com", "secret1")
        real { auth.state.first { it is AuthState.SignedIn } }

        vm.deleteAccount()
        val s = real { vm.deleting.first { it.error != null } }
        assertNotNull(s.error)
        assertTrue(auth.state.value is AuthState.SignedIn)
    }
}
