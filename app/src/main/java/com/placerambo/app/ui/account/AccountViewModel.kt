package com.placerambo.app.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.placerambo.app.data.model.Listing
import com.placerambo.app.data.model.PlatformSettings
import com.placerambo.app.data.repo.AuthRepository
import com.placerambo.app.data.repo.AuthState
import com.placerambo.app.data.repo.ListingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MyAdsState(
    val loading: Boolean = true,
    val error: Boolean = false,
    val items: List<Listing> = emptyList(),
    val settings: PlatformSettings = PlatformSettings(),
    /** Ad ids with a status change or delete in progress. */
    val busy: Set<String> = emptySet(),
)

enum class AccountEvent { Deleted, Saved, LoggedOut, Error }

/** The account page: who is signed in, their ads (website: viewAccount "listings"), sign out. */
@HiltViewModel
class AccountViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val listings: ListingRepository,
) : ViewModel() {
    val authState: StateFlow<AuthState> = auth.state

    private val _ads = MutableStateFlow(MyAdsState())
    val ads: StateFlow<MyAdsState> = _ads.asStateFlow()

    private val _events = Channel<AccountEvent>(Channel.BUFFERED)
    val events: Flow<AccountEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            auth.state.distinctUntilChangedBy { (it as? AuthState.SignedIn)?.user?.id }.collect { s ->
                if (s is AuthState.SignedIn) loadAds() else _ads.value = MyAdsState(loading = false)
            }
        }
        viewModelScope.launch { listings.changes.collect { loadAds() } }
    }

    fun loadAds() {
        val user = auth.currentUser ?: return
        viewModelScope.launch {
            _ads.update { it.copy(loading = it.items.isEmpty(), error = false) }
            try {
                val settings = runCatching { listings.settings() }.getOrDefault(_ads.value.settings)
                val mine = listings.mine(user.id)
                _ads.update { it.copy(loading = false, items = mine, settings = settings) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _ads.update { it.copy(loading = false, error = true) }
            }
        }
    }

    /** Sold ↔ active, active ↔ paused. */
    fun setStatus(x: Listing, status: String) = change(x.id) {
        listings.setStatus(x.id, status)
        _ads.update { s -> s.copy(items = s.items.map { if (it.id == x.id) it.copy(status = status) else it }) }
    }

    fun delete(x: Listing) = change(x.id) {
        listings.delete(x)
        _ads.update { s -> s.copy(items = s.items.filterNot { it.id == x.id }) }
        _events.send(AccountEvent.Deleted)
    }

    fun signOut() {
        viewModelScope.launch {
            auth.signOut()
            _events.send(AccountEvent.LoggedOut)
        }
    }

    private fun change(id: String, block: suspend () -> Unit) {
        if (id in _ads.value.busy) return
        viewModelScope.launch {
            _ads.update { it.copy(busy = it.busy + id) }
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _events.send(AccountEvent.Error)
            } finally {
                _ads.update { it.copy(busy = it.busy - id) }
            }
        }
    }
}
