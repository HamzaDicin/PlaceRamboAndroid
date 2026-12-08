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

/** A Supabase client whose HTTP calls are recorded and answered with [body]. */
class FakeSupabase(var body: String = "[]", var status: HttpStatusCode = HttpStatusCode.OK) {
    val requests = mutableListOf<HttpRequestData>()

    val client: SupabaseClient = createSupabaseClient("https://test.supabase.co", "test-key") {
        httpEngine = MockEngine { request ->
            requests += request
            respond(
                body,
                status,
                headersOf(HttpHeaders.ContentType to listOf("application/json"), "Content-Range" to listOf("0-19/42")),
            )
        }
        install(Auth) { minimalConfig() }
        install(Postgrest)
        install(Storage)
    }

    /** Decoded query string of the last request, e.g. "status=eq.active&order=created_at.desc". */
    val lastQuery: String get() = requests.last().url.encodedQuery.let { java.net.URLDecoder.decode(it, "UTF-8") }
    val lastPath: String get() = requests.last().url.encodedPath
}
