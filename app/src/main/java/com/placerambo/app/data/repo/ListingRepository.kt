package com.placerambo.app.data.repo

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.placerambo.app.data.model.Listing
import com.placerambo.app.data.model.PlatformSettings
import com.placerambo.app.domain.ListingQuery
import com.placerambo.app.core.AppConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Count
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.PostgrestRequestBuilder
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

/** A page of ads plus the total number of matches (first page only). */
data class ListingPage(val items: List<Listing>, val total: Long?)

/** Reading ads. Every query mirrors listListings(), getListing(), countByCategory() and incrementViews() in js/data.js. */
@Singleton
class ListingRepository @Inject constructor(private val supabase: SupabaseClient) {
    private val _changes = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Fires after the user posted or edited an ad, so lists that show it can reload. */
    val changes: kotlinx.coroutines.flow.SharedFlow<Unit> = _changes

    fun notifyChanged() { _changes.tryEmit(Unit) }

    suspend fun page(query: ListingQuery, from: Long, to: Long, withCount: Boolean = false): ListingPage {
        if (query.ids != null && query.ids.isEmpty()) return ListingPage(emptyList(), 0)
        val result = supabase.from(TABLE).select(Columns.raw(Listing.COLUMNS)) {
            if (withCount) count(Count.EXACT)
            apply(query)
            range(from, to)
        }
        return ListingPage(result.decodeList<Listing>(), if (withCount) result.countOrNull() else null)
    }

    suspend fun list(query: ListingQuery, limit: Long): List<Listing> = page(query, 0, limit - 1).items

    suspend fun get(id: String): Listing? =
        supabase.from(TABLE).select(Columns.raw(Listing.COLUMNS)) { filter { eq("id", id) } }.decodeSingleOrNull<Listing>()

    /** Active ads per category. Same query as the website (one request, category column only). */
    suspend fun countByCategory(): Map<String, Int> =
        supabase.from(TABLE).select(Columns.list("category")) {
            filter { eq("status", "active") }
            limit(5000)
        }.decodeList<CategoryRow>().groupingBy { it.category }.eachCount()

    private val viewed = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    /**
     * Counts a view the first time an ad is opened while the app runs, like the website (S.viewed):
     * coming back to the same ad does not count again.
     */
    suspend fun incrementViewsOnce(id: String) {
        if (!viewed.add(id)) return
        try { incrementViews(id) } catch (e: Exception) { viewed.remove(id); throw e }
    }

    suspend fun incrementViews(id: String) {
        supabase.postgrest.rpc("increment_views", buildJsonObject { put("listing", id) })
    }

    suspend fun settings(): PlatformSettings =
        supabase.from("platform_settings").select(Columns.list("require_approval", "guest_requires_approval"))
            .decodeSingleOrNull<PlatformSettings>() ?: PlatformSettings()

    fun pagingSource(query: ListingQuery, onTotal: (Long?) -> Unit = {}): PagingSource<Int, Listing> =
        ListingPagingSource(this, query, onTotal)

    /** The user's own ads, every status, newest first (website: listListings({ userId, status: "any" })). */
    suspend fun mine(userId: String): List<Listing> =
        page(ListingQuery(userId = userId, anyStatus = true), 0, MINE_MAX - 1).items

    /** active, sold or paused. RLS lets only the owner (or an admin) change it. */
    suspend fun setStatus(id: String, status: String) {
        require(status in OWNER_STATUSES)
        supabase.from(TABLE).update(StatusPatch(status)) { filter { eq("id", id) } }
    }

    /**
     * Deletes the ad, then its photos from storage (the website leaves them behind).
     * Only photos in the owner's own folder are removed; a failure there does not undo the delete.
     */
    suspend fun delete(x: Listing) {
        supabase.from(TABLE).delete { filter { eq("id", x.id) } }
        val paths = x.images.mapNotNull { storagePath(it, x.userId) }
        if (paths.isNotEmpty()) {
            try { supabase.storage.from(AppConfig.STORAGE_BUCKET).delete(paths) } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            }
        }
    }

    @Serializable private data class CategoryRow(val category: String)
    @Serializable private data class StatusPatch(val status: String)

    companion object {
        const val TABLE = "listings"
        const val PAGE_SIZE = 20
        const val MINE_MAX = 500L
        val OWNER_STATUSES = setOf("active", "sold", "paused")

        /** ".../storage/v1/object/public/listing-images/{uid}/{file}" → "{uid}/{file}", only inside the owner's folder. */
        fun storagePath(url: String, ownerId: String): String? {
            val marker = "/object/public/${AppConfig.STORAGE_BUCKET}/"
            val path = url.substringAfter(marker, "").substringBefore('?')
            return path.takeIf { it.startsWith("$ownerId/") && !it.contains("..") }
        }
    }
}

/** The website's filters, applied to a Postgrest request. */
internal fun PostgrestRequestBuilder.apply(f: ListingQuery) {
    filter {
        if (!f.anyStatus) {
            if (f.includeSold) isIn("status", listOf("active", "sold")) else eq("status", "active")
        }
        f.userId?.let { eq("user_id", it) }
        f.category?.let { eq("category", it) }
        f.categories?.let { isIn("category", it) }
        f.city?.let { eq("city", it) }
        f.deal?.let { eq("deal_type", it) }
        f.condition?.let { eq("condition", it) }
        f.min?.let { gte("price", it) }
        f.max?.let { lte("price", it) }
        if (f.featured) eq("featured", true)
        f.ids?.let { isIn("id", it) }
        f.exclude?.let { neq("id", it) }
        // Every word must appear in the title, description or district. The website sends one or=(…) per word;
        // supabase-kt keeps only one or= parameter, so the groups go into a single and=(or(…),or(…)): same result.
        val words = f.words
        if (words.isNotEmpty()) {
            and {
                words.forEach { w ->
                    or {
                        ilike("title", "%$w%")
                        ilike("description", "%$w%")
                        ilike("district", "%$w%")
                    }
                }
            }
        }
    }
    when (f.sort) {
        ListingQuery.Sort.PRICE_ASC -> order("price", Order.ASCENDING, nullsFirst = false)
        ListingQuery.Sort.PRICE_DESC -> order("price", Order.DESCENDING, nullsFirst = false)
        ListingQuery.Sort.NEW -> order("created_at", Order.DESCENDING)
    }
}

class ListingPagingSource(
    private val repo: ListingRepository,
    private val query: ListingQuery,
    private val onTotal: (Long?) -> Unit,
) : PagingSource<Int, Listing>() {
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Listing> = try {
        val offset = params.key ?: 0
        val first = offset == 0
        val page = repo.page(query, offset.toLong(), (offset + params.loadSize - 1).toLong(), withCount = first)
        if (first) onTotal(page.total)
        LoadResult.Page(
            data = page.items,
            prevKey = if (first) null else maxOf(0, offset - params.loadSize),
            nextKey = if (page.items.size < params.loadSize) null else offset + page.items.size,
        )
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        LoadResult.Error(e)
    }

    override fun getRefreshKey(state: PagingState<Int, Listing>): Int? = null
}
