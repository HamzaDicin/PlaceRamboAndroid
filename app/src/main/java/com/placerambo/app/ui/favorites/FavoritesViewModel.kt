package com.placerambo.app.ui.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.placerambo.app.data.model.Listing
import com.placerambo.app.data.repo.AuthRepository
import com.placerambo.app.data.repo.AuthState
import com.placerambo.app.data.repo.FavoriteRepository
import com.placerambo.app.data.repo.ListingRepository
import com.placerambo.app.domain.ListingQuery
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FavoritesState(
    val signedIn: Boolean? = null,
    val loading: Boolean = true,
    val error: Boolean = false,
    val items: List<Listing> = emptyList(),
)

/** Saved ads (website: viewAccount "favorites"), newest favorite first, sold ones included. */
@HiltViewModel
class FavoritesViewModel @Inject constructor(
    auth: AuthRepository,
    private val favorites: FavoriteRepository,
    private val listings: ListingRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(FavoritesState())
    val state: StateFlow<FavoritesState> = _state.asStateFlow()
    private var lastIds: List<String> = emptyList()

    init {
        viewModelScope.launch {
            combine(auth.state, favorites.ids) { a, ids -> a to ids }.distinctUntilChanged().collect { (a, ids) ->
                when (a) {
                    AuthState.Loading -> Unit
                    AuthState.SignedOut -> _state.value = FavoritesState(signedIn = false, loading = false)
                    is AuthState.SignedIn -> load(ids)
                }
            }
        }
    }

    fun retry() = viewModelScope.launch { load(lastIds) }

    private suspend fun load(ids: List<String>) {
        lastIds = ids
        _state.value = _state.value.copy(signedIn = true, loading = _state.value.items.isEmpty(), error = false)
        try {
            val rows = if (ids.isEmpty()) emptyList() else listings.page(ListingQuery(ids = ids, includeSold = true), 0, ids.size.toLong() - 1).items
            val order = ids.withIndex().associate { it.value to it.index }
            _state.value = FavoritesState(signedIn = true, loading = false, items = rows.sortedBy { order[it.id] ?: Int.MAX_VALUE })
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _state.value = _state.value.copy(loading = false, error = true)
        }
    }
}
