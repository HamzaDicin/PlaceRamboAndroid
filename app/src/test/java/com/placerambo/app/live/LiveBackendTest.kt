package com.placerambo.app.live

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.placerambo.app.BuildConfig
import com.placerambo.app.data.model.Listing
import com.placerambo.app.data.photo.PhotoProcessor
import com.placerambo.app.data.repo.AuthRepository
import com.placerambo.app.data.repo.FavoriteRepository
import com.placerambo.app.data.repo.ListingRepository
import com.placerambo.app.data.repo.PostException
import com.placerambo.app.data.repo.PostProblem
import com.placerambo.app.data.repo.PostRepository
import com.placerambo.app.data.repo.SessionRepository
import com.placerambo.app.domain.ListingQuery
import com.placerambo.app.domain.PostDraft
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.minimalConfig
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.storage.storage
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * End-to-end check against the REAL Supabase project, with the app's own repositories.
 * Never runs in CI: only with PR_LIVE=1 (see docs/TESTING.md).
 *
 * It signs in as a guest, posts ads titled "[TEST]" with real photos, changes and edits them,
 * checks the guest limit, then deletes every ad and photo it made and the guest user, even when a step fails.
 * Guest ads wait for review when guest approval is on, so the public does not see them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveBackendTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }

    private fun client(): SupabaseClient = createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY) {
        defaultSerializer = KotlinXSerializer(json)
        httpEngine = OkHttp.create()
        install(Auth) { minimalConfig() }
        install(Postgrest)
        install(Storage) { resumable { cache = io.github.jan.supabase.storage.resumable.MemoryResumableCache() } }
    }

    private fun log(s: String) = println("LIVE: $s")

    private suspend fun status(url: String): Int = withContext(Dispatchers.IO) {
        (URL(url).openConnection() as HttpURLConnection).run { requestMethod = "GET"; connectTimeout = 15_000; readTimeout = 15_000; responseCode.also { disconnect() } }
    }

    private suspend fun photo(name: String, color: Int): String {
        val src = File(context.cacheDir, "$name.png")
        val bmp = Bitmap.createBitmap(2400, 1600, Bitmap.Config.ARGB_8888)
        Canvas(bmp).apply { drawColor(color); drawText("[TEST] PlaceRambo app", 200f, 800f, Paint().apply { textSize = 160f; this.color = Color.WHITE }) }
        src.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = Uri.parse("content://live/$name.png")
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) { src.inputStream() }
        return PhotoProcessor(context).prepare(uri)
    }

    /** File names in the user's own storage folder (read through the owner's SELECT policy). */
    private suspend fun stored(supabase: SupabaseClient, uid: String): List<String> =
        supabase.storage.from(com.placerambo.app.core.AppConfig.STORAGE_BUCKET).list(uid).map { it.name }

    @Test fun postEditAndDeleteOnTheRealBackend() = runBlocking {
        assumeTrue("set PR_LIVE=1 to run against the real backend", System.getenv("PR_LIVE") == "1")
        val supabase = client()
        val auth = AuthRepository(supabase)
        val session = SessionRepository(supabase)
        val listings = ListingRepository(supabase)
        val posts = PostRepository(supabase)
        val made = mutableListOf<Listing>()
        var failure: Throwable? = null

        try {
            auth.signInAsGuest("[TEST] Claude", "77000000")
            val uid = checkNotNull(session.currentUserId())
            assertTrue(supabase.auth.currentUserOrNull()!!.isAnonymous == true)
            log("guest $uid")
            assertFalse(auth.isBanned())

            // Photos: resized like the app does, uploaded into the guest's folder.
            val p1 = photo("live1", Color.rgb(238, 10, 6))
            val p2 = photo("live2", Color.BLACK)
            assertTrue("photo is small", File(p1).length() in 1..5L * 1024 * 1024)
            val u1 = posts.upload(uid, p1)
            val u2 = posts.upload(uid, p2)
            assertEquals(200, status(u1))
            log("uploaded $u1")

            // Post the ad.
            val draft = PostDraft().pickCategory("cars").copy(
                title = "[TEST] Ne pas répondre - test de l'app Android",
                description = "Annonce de test automatique, supprimée à la fin du test.",
                price = "1000", attributes = mapOf("brand" to "Test", "year" to "2020"), condition = "used",
                phone = "77000000", step = 4,
            )
            val ad = posts.create(uid, draft.toRow(listOf(u1, u2)))
            made += ad
            log("created ${ad.id} moderation=${ad.moderation} by_guest=${ad.byGuest}")
            assertEquals("pending", ad.moderation)
            assertTrue(ad.byGuest)
            assertEquals(listOf(u1, u2), ad.images)
            assertEquals(2020L.toString(), ad.attribute("year"))

            // The owner sees it in "my ads"; the public sees it only when approval is off.
            assertTrue(listings.mine(uid).any { it.id == ad.id })
            val settings = listings.settings()
            val publicView = ListingRepository(client()).get(ad.id)
            log("settings=$settings public=${publicView != null}")
            assertEquals(!ad.isWaitingForReview(settings), publicView != null)

            // Status: paused, then active again.
            listings.setStatus(ad.id, "paused")
            assertEquals("paused", listings.get(ad.id)!!.status)
            listings.setStatus(ad.id, "active")

            // Edit: new title, no price, first photo removed and deleted from storage.
            val edited = PostDraft.from(listings.get(ad.id)!!).copy(title = "[TEST] modifiée", price = "")
            posts.update(ad.id, edited.toRow(listOf(u2)))
            posts.deletePhotos(uid, listOf(u1))
            val after = listings.get(ad.id)!!
            assertEquals("[TEST] modifiée", after.title)
            assertNull(after.price)
            assertEquals(listOf(u2), after.images)
            assertEquals("pending", after.moderation)
            // Migration 005: the owner can read and delete their files, so the removed photo is really gone.
            val stored = stored(supabase, uid)
            assertFalse("removed photo is deleted: $stored", u1.substringAfterLast('/') in stored)
            assertTrue("kept photo is still stored: $stored", u2.substringAfterLast('/') in stored)

            // Favorites: on and off again.
            val favs = FavoriteRepository(supabase, session)
            assertTrue(favs.toggle(uid, ad.id))
            assertFalse(favs.toggle(uid, ad.id))

            // Guest limit: 3 ads a day. Two more pass, the next one is refused with the website's message.
            repeat(2) { made += posts.create(uid, draft.copy(title = "[TEST] limite ${it + 2}").toRow(emptyList())) }
            val limit = runCatching { posts.create(uid, draft.copy(title = "[TEST] limite 4").toRow(emptyList())) }
            limit.getOrNull()?.let { made += it }
            assertEquals(PostProblem.GuestLimit, (limit.exceptionOrNull() as? PostException)?.problem)
            log("guest limit ok")
        } catch (e: Throwable) {
            failure = e
        }
        // Clean up everything this test made: ads, then their photos (the first error above is kept).
        for (x in made) runCatching { listings.delete(listings.get(x.id) ?: x) }.onFailure { log("cleanup failed ${x.id}: $it") }
        val uid = session.currentUserId()
        val left = if (uid == null) emptyList() else
            runCatching { listings.page(ListingQuery(userId = uid, anyStatus = true), 0, 50).items }.getOrDefault(emptyList())
        log("ads left for $uid: ${left.size}")
        val photosLeft = if (uid == null) emptyList() else runCatching { stored(supabase, uid) }.getOrDefault(emptyList())
        log("photos left: $photosLeft")
        // Then the guest user itself (delete_my_account(), migration 006), so nothing of the test stays.
        val userGone = uid != null && runCatching { auth.deleteAccount() }
            .onFailure { log("could not delete the test user $uid: $it") }.isSuccess
        failure?.let { throw it }
        assertTrue("every [TEST] ad is deleted", left.isEmpty())
        assertTrue("every [TEST] photo is deleted: $photosLeft", photosLeft.isEmpty())
        assertTrue("the test user is deleted", userGone)
    }
}
