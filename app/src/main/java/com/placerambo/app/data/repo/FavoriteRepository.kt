package com.placerambo.app.data.repo

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

/** Favorites of the signed-in user (website: favorites() / toggleFavorite() in js/data.js). */
@Singleton
class FavoriteRepository @Inject constructor(private val supabase: SupabaseClient, session: SessionRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _ids = MutableStateFlow<List<String>>(emptyList())
    /** Listing ids, newest favorite first. */
    val ids: StateFlow<List<String>> = _ids.asStateFlow()

    init {
        // Load the favorites of whoever signs in; forget them on sign-out.
        scope.launch { session.userId.collect { runCatching { refresh(it) } } }
    }

    suspend fun refresh(userId: String?) {
        if (userId == null) { _ids.value = emptyList(); return }
        _ids.value = supabase.from(TABLE).select(Columns.list("listing_id")) {
            filter { eq("user_id", userId) }
            order("created_at", Order.DESCENDING)
        }.decodeList<Row>().map { it.listingId }
    }

    /** Adds or removes the ad. Returns true when it is now a favorite. */
    suspend fun toggle(userId: String, listingId: String): Boolean {
        val isFav = listingId in _ids.value
        if (isFav) {
            supabase.from(TABLE).delete { filter { eq("user_id", userId); eq("listing_id", listingId) } }
            _ids.update { it - listingId }
        } else {
            supabase.from(TABLE).insert(NewFavorite(userId, listingId))
            _ids.update { listOf(listingId) + (it - listingId) }
        }
        return !isFav
    }

    @Serializable private data class Row(@SerialName("listing_id") val listingId: String)
    @Serializable private data class NewFavorite(
        @SerialName("user_id") val userId: String,
        @SerialName("listing_id") val listingId: String,
    )

    companion object { const val TABLE = "favorites" }
}
