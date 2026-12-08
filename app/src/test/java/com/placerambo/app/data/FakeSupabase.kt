package com.placerambo.app.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.minimalConfig
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf

/**
 * A Supabase client whose HTTP calls are recorded and answered with [body],
 * or by [responder] when set (it gets the decoded query and returns body and status).
 */
class FakeSupabase(var body: String = "[]", var status: HttpStatusCode = HttpStatusCode.OK) {
    val requests: MutableList<HttpRequestData> = java.util.Collections.synchronizedList(mutableListOf())
    var responder: ((path: String, query: String) -> Pair<String, HttpStatusCode>)? = null

    val client: SupabaseClient = createSupabaseClient("https://test.supabase.co", "test-key") {
        httpEngine = MockEngine { request ->
            requests += request
            val query = java.net.URLDecoder.decode(request.url.encodedQuery, "UTF-8")
            val (b, st) = responder?.invoke(request.url.encodedPath, query) ?: (body to status)
            respond(
                b,
                st,
                headersOf(HttpHeaders.ContentType to listOf("application/json"), "Content-Range" to listOf("0-19/42")),
            )
        }
        install(Auth) { minimalConfig() }
        install(Postgrest)
        // Photos are small (≤ 5 MB) and sent in one request; the resumable-upload cache stays in memory.
        install(Storage) { resumable { cache = io.github.jan.supabase.storage.resumable.MemoryResumableCache() } }
    }

    /** Decoded query string of the last request, e.g. "status=eq.active&order=created_at.desc". */
    val lastQuery: String get() = requests.last().url.encodedQuery.let { java.net.URLDecoder.decode(it, "UTF-8") }
    val lastPath: String get() = requests.last().url.encodedPath

    fun count(path: String) = requests.count { it.url.encodedPath == path }
}

/** A minimal listings row in the shape the API returns. */
fun row(id: String, category: String = "cars", title: String = "Ad $id", status: String = "active", phone: String? = "77123456", featured: Boolean = false) =
    """{"id":"$id","user_id":"u1","category":"$category","deal_type":"sale","title":"$title","description":"Desc","price":1500000,""" +
        """"price_unit":"total","negotiable":true,"city":"balbala","district":"PK12","condition":"used","attributes":{"brand":"Toyota","fuel":"diesel","mileage":"120000"},""" +
        """"images":["https://x/a.jpg","https://x/b.jpg"],"contact_phone":${phone?.let { "\"$it\"" } ?: "null"},"whatsapp":true,"status":"$status",""" +
        """"featured":$featured,"views":12,"created_at":"2026-11-13T09:23:37+00:00","moderation":"approved","by_guest":false,""" +
        """"seller":{"full_name":"Mukhtar Ali","created_at":"2026-03-01T09:00:00+00:00","is_verified":true}}"""

fun rows(vararg r: String) = r.joinToString(",", "[", "]")

fun userJson(id: String = "u1", email: String? = "awa@example.com", anonymous: Boolean = false, name: String = "Awa", newEmail: String? = null) =
    """{"id":"$id","aud":"authenticated","role":"authenticated","email":${email?.let { "\"$it\"" } ?: "\"\""},""" +
        """"is_anonymous":$anonymous,"created_at":"2026-03-01T09:00:00Z","app_metadata":{},"user_metadata":{"full_name":"$name"}""" +
        (newEmail?.let { ""","new_email":"$it"""" } ?: "") + "}"

fun sessionJson(user: String = userJson()) =
    """{"access_token":"access","token_type":"bearer","expires_in":3600,"expires_at":4102444800,"refresh_token":"refresh","user":$user}"""
