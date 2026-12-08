package com.placerambo.app.ui.post

import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.placerambo.app.R
import com.placerambo.app.data.FakeSupabase
import com.placerambo.app.data.photo.PhotoProcessor
import com.placerambo.app.data.repo.AuthRepository
import com.placerambo.app.data.repo.ListingRepository
import com.placerambo.app.data.repo.PostRepository
import com.placerambo.app.data.repo.SessionRepository
import com.placerambo.app.data.row
import com.placerambo.app.data.rows
import com.placerambo.app.data.sessionJson
import com.placerambo.app.data.userJson
import com.placerambo.app.domain.DraftField
import com.placerambo.app.domain.DraftPhoto
import com.placerambo.app.testutil.MainDispatcherRule
import com.placerambo.app.ui.components.UiText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
class PostViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val fake = FakeSupabase()
    private val auth = AuthRepository(fake.client)
    private val listings = ListingRepository(fake.client)
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private var banned = false
    private var insertError: Pair<String, HttpStatusCode>? = null

    init {
        fake.responder = { path, _ ->
            when {
                path.endsWith("/auth/v1/token") -> sessionJson() to HttpStatusCode.OK
                path.endsWith("/auth/v1/signup") -> sessionJson(userJson(id = "g1", email = null, anonymous = true, name = "Ali")) to HttpStatusCode.OK
                path.endsWith("get_my_profile") -> """{"full_name":"Awa","phone":"77000000"}""" to HttpStatusCode.OK
                path.endsWith("current_user_banned") -> "$banned" to HttpStatusCode.OK
                path.endsWith("platform_settings") -> """[{"require_approval":false,"guest_requires_approval":true}]""" to HttpStatusCode.OK
                path.contains("/storage/v1/object/listing-images/") -> """{"Key":"k","Id":"1"}""" to HttpStatusCode.OK
                path.contains("/storage/v1/object/") -> "[]" to HttpStatusCode.OK
                path.endsWith("/listings") && fake.requests.last().method == HttpMethod.Post ->
                    insertError ?: (rows(row("new1").replace("\"by_guest\":false", "\"by_guest\":true").replace("\"approved\"", "\"pending\"")) to HttpStatusCode.Created)
                path.endsWith("/listings") -> rows(row("a1")) to HttpStatusCode.OK
                else -> "[]" to HttpStatusCode.OK
            }
        }
    }

    private fun vm(editId: String? = null) = PostViewModel(
        auth, SessionRepository(fake.client), listings, PostRepository(fake.client), PhotoProcessor(context),
        SavedStateHandle(if (editId != null) mapOf("id" to editId) else emptyMap()),
    )

    private suspend fun PostViewModel.until(test: (PostUiState) -> Boolean) =
        withContext(Dispatchers.Default) { withTimeout(5_000) { state.first(test) } }

    private fun localPhoto() = File(context.cacheDir, "photos").apply { mkdirs() }.let { File(it, "p1.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) } }

    private fun PostViewModel.fillTo4() {
        pickCategory("cars")
        next() // title missing
        assertEquals(setOf(DraftField.Title), state.value.errors)
        edit { it.copy(title = "Toyota Hilux 2017") }
        assertTrue(state.value.errors.isEmpty())
        next()
        edit { it.copy(photos = listOf(DraftPhoto.Local(localPhoto().path)), price = "1500000") }
        next()
        assertEquals(4, state.value.draft.step)
    }

    @Test fun guestPostsWithoutAnAccount() = runTest {
        val vm = vm()
        assertEquals(Gate.ChooseGuest, vm.until { it.gate != Gate.Loading }.gate)
        assertTrue(fake.requests.isEmpty())
        vm.postAsGuest()
        assertEquals(Gate.Form, vm.state.value.gate)
        assertTrue(vm.state.value.guest)
        vm.fillTo4()
        vm.edit { it.copy(guestName = "Ali", phone = "77 12 34 56") }
        vm.next()
        val r = vm.until { it.result != null }.result!!
        assertEquals(PostResult("new1", edited = false, waiting = true), r)

        // The guest account is made first, then the photo goes to the guest's folder, then the ad.
        val paths = fake.requests.map { it.method.value + " " + it.url.encodedPath }
        val signup = paths.indexOfFirst { it.endsWith("/auth/v1/signup") }
        val upload = paths.indexOfFirst { it.contains("/listing-images/g1/") }
        val insert = paths.indexOfFirst { it == "POST /rest/v1/listings" }
        assertTrue(paths.toString(), signup in 0 until upload && upload < insert)
        val body = (fake.requests[insert].body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
        assertTrue(body, body.contains("\"user_id\":\"g1\"") && body.contains("/listing-images/g1/"))
    }

    @Test fun bannedAccountIsToldBeforeWriting() = runTest {
        banned = true
        auth.signIn("awa@example.com", "secret1")
        val vm = vm()
        assertEquals(Gate.Banned, vm.until { it.gate == Gate.Banned || it.gate == Gate.Form }.gate)
    }

    @Test fun guestLimitKeepsTheDraftAndUploadedPhotos() = runTest {
        insertError = """{"code":"P0001","message":"guest_limit"}""" to HttpStatusCode.BadRequest
        auth.signIn("awa@example.com", "secret1")
        val vm = vm()
        vm.until { it.gate == Gate.Form }
        assertEquals("77000000", vm.state.value.draft.phone) // from the profile, as on the website
        vm.fillTo4()
        vm.next()
        val s = vm.until { it.message != null }
        assertEquals(UiText.Res(R.string.guestLimit), s.message)
        assertEquals(4, s.draft.step)
        val photo = s.draft.photos.single() as DraftPhoto.Local
        assertTrue("uploaded once, kept for the next try", photo.url != null)

        insertError = null
        val uploads = fake.requests.count { it.url.encodedPath.contains("/listing-images/u1/") }
        vm.next()
        vm.until { it.result != null }
        assertEquals(uploads, fake.requests.count { it.url.encodedPath.contains("/listing-images/u1/") })
    }

    @Test fun ownerEditsAnAdAndRemovedPhotosAreDeleted() = runTest {
        auth.signIn("awa@example.com", "secret1")
        val vm = vm(editId = "a1")
        val s = vm.until { it.gate == Gate.Form }
        assertEquals(2, s.draft.step)
        assertEquals(false, vm.back()) // step 2 is the first step when editing
        vm.removePhoto(s.draft.photos[1])
        vm.edit { it.copy(title = "Toyota Hilux, very clean") }
        vm.next(); vm.next(); vm.next()
        val done = vm.until { it.result != null || it.message != null }
        assertEquals(done.message.toString(), PostResult("a1", edited = true, waiting = false), done.result)
        val patch = fake.requests.single { it.method == HttpMethod.Patch }
        val body = (patch.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
        assertTrue(body, body.contains("very clean") && body.contains("\"images\":[\"https://x/a.jpg\"]"))
        assertTrue("no insert when editing", fake.requests.none { it.method == HttpMethod.Post && it.url.encodedPath.endsWith("/listings") })
    }
}
