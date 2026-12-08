package com.placerambo.app.data.repo

import com.placerambo.app.core.AppConfig
import com.placerambo.app.data.model.Listing
import com.placerambo.app.domain.ListingRow
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Why saving an ad failed, with the website's texts (bindPost() error handling). */
enum class PostProblem { Banned, GuestDisabled, GuestLimit, Network, Other }

class PostException(val problem: PostProblem, message: String? = null, cause: Throwable? = null) : Exception(message, cause)

/** Writing ads: photo upload, insert and update. Mirrors createListing() and updateListing() in js/data.js. */
@Singleton
class PostRepository @Inject constructor(private val supabase: SupabaseClient) {
    private val bucket get() = supabase.storage.from(AppConfig.STORAGE_BUCKET)

    /** Uploads one prepared JPEG into the user's own folder ("{uid}/{time}-{random}.jpg", as the website) and returns its public URL. */
    suspend fun upload(userId: String, path: String): String = call {
        val bytes = withContext(Dispatchers.IO) { File(path).readBytes() }
        val name = "$userId/${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}.jpg"
        bucket.upload(name, bytes) { upsert = false; contentType = ContentType.Image.JPEG }
        bucket.publicUrl(name)
    }

    /** Inserts a new ad. The database sets moderation, by_guest, views and featured. */
    suspend fun create(userId: String, row: ListingRow): Listing = call {
        val body = JsonObject(rowJson(row) + ("user_id" to JsonPrimitive(userId)))
        supabase.from(ListingRepository.TABLE).insert(body) { select(Columns.raw(Listing.COLUMNS)) }.decodeSingle<Listing>()
    }

    /** Saves the owner's changes. RLS allows the owner only; the database keeps moderation as it is. */
    suspend fun update(id: String, row: ListingRow) = call {
        supabase.from(ListingRepository.TABLE).update(JsonObject(rowJson(row))) { filter { eq("id", id) } }
        Unit
    }

    /** Removes photos from storage, only inside [userId]'s folder. Errors are ignored: the ad is already saved. */
    suspend fun deletePhotos(userId: String, urls: Collection<String>) {
        val paths = urls.mapNotNull { ListingRepository.storagePath(it, userId) }
        if (paths.isEmpty()) return
        try { bucket.delete(paths) } catch (e: Exception) { if (e is CancellationException) throw e }
    }

    private suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: Exception) {
        if (e is CancellationException || e is PostException) throw e
        throw toPostException(e)
    }

    companion object {
        /** Nulls are sent on purpose, so clearing the price or the district on edit really clears it. */
        private val json = Json { explicitNulls = true; encodeDefaults = true }
        fun rowJson(row: ListingRow): Map<String, kotlinx.serialization.json.JsonElement> = json.encodeToJsonElement(ListingRow.serializer(), row).jsonObject

        fun toPostException(e: Throwable): PostException {
            val message = e.message.orEmpty()
            val problem = when {
                message.contains("guest_limit") -> PostProblem.GuestLimit
                message.contains("anonymous", ignoreCase = true) -> PostProblem.GuestDisabled
                // The insert policy refuses banned users ("row-level security").
                (e is PostgrestRestException && e.code == "42501") || message.contains("row-level security", ignoreCase = true) -> PostProblem.Banned
                e is io.ktor.client.plugins.HttpRequestTimeoutException || e is java.io.IOException ||
                    e is io.github.jan.supabase.exceptions.HttpRequestException -> PostProblem.Network
                else -> PostProblem.Other
            }
            return PostException(problem, message, e)
        }
    }
}
