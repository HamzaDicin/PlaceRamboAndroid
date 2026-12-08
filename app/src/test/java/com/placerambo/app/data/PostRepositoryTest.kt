package com.placerambo.app.data

import com.placerambo.app.data.repo.PostException
import com.placerambo.app.data.repo.PostProblem
import com.placerambo.app.data.repo.PostRepository
import com.placerambo.app.domain.PostDraft
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

class PostRepositoryTest {
    private val fake = FakeSupabase()
    private val repo = PostRepository(fake.client)
    private fun body(i: Int = fake.requests.size - 1) = (fake.requests[i].body as OutgoingContent).let {
        when (it) { is OutgoingContent.ByteArrayContent -> it.bytes().decodeToString(); else -> "" }
    }

    @Test fun photoGoesToTheUsersFolderAsJpeg() = runTest {
        fake.body = """{"Key":"listing-images/u1/x.jpg","Id":"1"}"""
        val f = File.createTempFile("photo", ".jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val url = repo.upload("u1", f.path)
        val req = fake.requests.single()
        assertTrue(req.url.encodedPath, req.url.encodedPath.startsWith("/storage/v1/object/listing-images/u1/"))
        assertTrue(req.url.encodedPath.endsWith(".jpg"))
        assertEquals("image/jpeg", req.body.contentType?.toString())
        assertTrue(url, url.startsWith("https://test.supabase.co/storage/v1/object/public/listing-images/u1/"))
    }

    @Test fun newAdIsInsertedWithTheOwnerAndReturned() = runTest {
        fake.body = rows(row("new1"))
        val d = PostDraft().pickCategory("cars").copy(title = "Hilux", phone = "77123456")
        val x = repo.create("u1", d.toRow(listOf("https://x/1.jpg")))
        assertEquals("new1", x.id)
        val req = fake.requests.single()
        assertEquals(HttpMethod.Post, req.method)
        val b = body()
        assertTrue(b, b.contains("\"user_id\":\"u1\"") && b.contains("\"title\":\"Hilux\"") && b.contains("\"images\":[\"https://x/1.jpg\"]"))
        assertTrue("moderation is set by the database", !b.contains("moderation") && !b.contains("featured"))
    }

    @Test fun editSendsNullsSoFieldsCanBeCleared() = runTest {
        val d = PostDraft().pickCategory("cars").copy(title = "Hilux", phone = "77123456", price = "")
        repo.update("a1", d.toRow(emptyList()))
        val req = fake.requests.single()
        assertEquals(HttpMethod.Patch, req.method)
        assertTrue(fake.lastQuery, fake.lastQuery.contains("id=eq.a1"))
        assertTrue(body(), body().contains("\"price\":null") && body().contains("\"district\":null"))
    }

    @Test fun errorsKeepTheWebsiteMeaning() = runTest {
        fake.status = HttpStatusCode.BadRequest
        fake.body = """{"code":"P0001","message":"guest_limit","hint":"Guests can post up to 3 ads a day."}"""
        val d = PostDraft().pickCategory("cars").copy(title = "Hilux", phone = "77123456")
        try { repo.create("u1", d.toRow(emptyList())); fail() } catch (e: PostException) { assertEquals(PostProblem.GuestLimit, e.problem) }
        fake.status = HttpStatusCode.Forbidden
        fake.body = """{"code":"42501","message":"new row violates row-level security policy for table \"listings\""}"""
        try { repo.create("u1", d.toRow(emptyList())); fail() } catch (e: PostException) { assertEquals(PostProblem.Banned, e.problem) }
    }
}
