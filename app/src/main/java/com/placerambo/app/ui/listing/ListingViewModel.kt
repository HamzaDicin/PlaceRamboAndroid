package com.placerambo.app.ui.listing

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.placerambo.app.data.model.Listing
import com.placerambo.app.data.repo.FavoriteRepository
import com.placerambo.app.data.repo.ListingRepository
import com.placerambo.app.data.repo.ReportRepository
import com.placerambo.app.data.repo.SessionRepository
import com.placerambo.app.domain.ListingQuery
import com.placerambo.app.ui.navigation.ListingRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ListingUiState {
    data object Loading : ListingUiState
    data object Error : ListingUiState
    data object NotFound : ListingUiState
    data class Ready(val listing: Listing, val similar: List<Listing> = emptyList()) : ListingUiState
}

/** One-off messages shown in a snackbar. */
enum class ListingEvent { AddedFav, RemovedFav, LoginForFav, ReportSent, LinkCopied, Error }

@HiltViewModel
class ListingViewModel @Inject constructor(
    private val listings: ListingRepository,
    private val favorites: FavoriteRepository,
    private val reports: ReportRepository,
    private val session: SessionRepository,
    savedState: SavedStateHandle,
) : ViewModel() {
    val id: String = savedState.toRoute<ListingRoute>().id

    private val _state = MutableStateFlow<ListingUiState>(ListingUiState.Loading)
    val state: StateFlow<ListingUiState> = _state.asStateFlow()

    val isFavorite: StateFlow<Boolean> = combine(favorites.ids, session.userId) { ids, user -> user != null && id in ids }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _events = Channel<ListingEvent>(Channel.BUFFERED)
    val events: Flow<ListingEvent> = _events.receiveAsFlow()

    private val _reporting = MutableStateFlow(false)
    val reporting: StateFlow<Boolean> = _reporting.asStateFlow()

    init {
        load()
        // Count the view (once per ad while the app runs, like the website). A failure here is not shown.
        viewModelScope.launch {
            try { listings.incrementViewsOnce(id) } catch (e: CancellationException) { throw e } catch (_: Exception) { }
        }
        viewModelScope.launch { runCatching { favorites.refresh(session.currentUserId()) } }
    }

    fun retry() = load()

    fun linkCopied() { _events.trySend(ListingEvent.LinkCopied) }

    private fun load() {
        viewModelScope.launch {
            _state.value = ListingUiState.Loading
            try {
                val x = listings.get(id)
                if (x == null) { _state.value = ListingUiState.NotFound; return@launch }
                _state.value = ListingUiState.Ready(x)
                val similar = runCatching { listings.list(ListingQuery(category = x.category, exclude = x.id), SIMILAR) }.getOrDefault(emptyList())
                _state.update { if (it is ListingUiState.Ready) it.copy(similar = similar) else it }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = ListingUiState.Error
            }
        }
    }

    fun toggleFavorite() {
        val user = session.currentUserId()
        if (user == null) { _events.trySend(ListingEvent.LoginForFav); return }
        viewModelScope.launch {
            try {
                val now = favorites.toggle(user, id)
                _events.send(if (now) ListingEvent.AddedFav else ListingEvent.RemovedFav)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _events.send(ListingEvent.Error)
            }
        }
    }

    /** Returns through [events]; the dialog closes on success. */
    fun report(reason: String, onDone: () -> Unit) {
        if (reason.isBlank() || _reporting.value) return
        viewModelScope.launch {
            _reporting.value = true
            try {
                reports.report(id, reason, session.currentUserId())
                onDone()
                _events.send(ListingEvent.ReportSent)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _events.send(ListingEvent.Error)
            } finally {
                _reporting.value = false
            }
        }
    }

    companion object { const val SIMILAR = 8L }
}
