package com.placerambo.app.data

import com.placerambo.app.data.model.Listing
import com.placerambo.app.data.repo.ListingRepository
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MyAdsRepositoryTest {
    private val fake = FakeSupabase()
    private val repo = ListingRepository(fake.client)
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun myAdsIncludeEveryStatus() = runTest {
        repo.mine("u1")
        val q = fake.lastQuery
        assertTrue(q, q.contains("user_id=eq.u1"))
        assertTrue(q, !q.contains("status="))
    }

    @Test fun statusChangeIsAnUpdateOfTheStatusOnly() = runTest {
        repo.setStatus("ad1", "paused")
        val req = fake.requests.last()
        assertEquals(HttpMethod.Patch, req.method)
        assertTrue(fake.lastQuery.contains("id=eq.ad1"))
        assertEquals("""{"status":"paused"}""", (req.body as OutgoingContent.ByteArrayContent).bytes().decodeToString())
    }

    @Test fun deleteAlsoRemovesTheOwnersPhotos() = runTest {
        fake.responder = { _, _ -> "[]" to HttpStatusCode.OK }
        val base = "https://test.supabase.co/storage/v1/object/public/listing-images"
        val x = json.decodeFromString<Listing>(row("ad1")).copy(
            userId = "u1",
            images = listOf("$base/u1/1-a.jpg", "$base/u1/2-b.jpg", "$base/someone-else/3.jpg", "https://elsewhere/x.jpg"),
        )
        repo.delete(x)
        assertEquals(HttpMethod.Delete, fake.requests[0].method)
        assertEquals("/rest/v1/listings", fake.requests[0].url.encodedPath)
        val storage = fake.requests[1]
        assertEquals("/storage/v1/object/listing-images", storage.url.encodedPath)
        val body = (storage.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
        assertTrue(body, body.contains("u1/1-a.jpg") && body.contains("u1/2-b.jpg") && !body.contains("someone-else"))
    }

    @Test fun storagePathOnlyInsideTheOwnersFolder() {
        val base = "https://p.supabase.co/storage/v1/object/public/listing-images"
        assertEquals("u1/a.jpg", ListingRepository.storagePath("$base/u1/a.jpg", "u1"))
        assertNull(ListingRepository.storagePath("$base/u2/a.jpg", "u1"))
        assertNull(ListingRepository.storagePath("$base/u1/../u2/a.jpg", "u1"))
        assertNull(ListingRepository.storagePath("https://x/a.jpg", "u1"))
    }
}
