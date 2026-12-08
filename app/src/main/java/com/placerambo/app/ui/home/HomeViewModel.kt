package com.placerambo.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.placerambo.app.data.model.Listing
import com.placerambo.app.data.repo.ListingRepository
import com.placerambo.app.domain.Catalog
import com.placerambo.app.domain.ListingQuery
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    /** True when the last load failed and nothing could be shown. */
    val error: Boolean = false,
    val counts: Map<String, Int> = emptyMap(),
    val featured: List<Listing> = emptyList(),
    val latest: List<Listing> = emptyList(),
    val property: List<Listing> = emptyList(),
    val vehicles: List<Listing> = emptyList(),
) {
    val isEmpty get() = latest.isEmpty() && featured.isEmpty()
}

/** Home page data: the same four requests as viewHome() on the website, plus the featured row. */
@HiltViewModel
class HomeViewModel @Inject constructor(private val listings: ListingRepository) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init { load(refresh = false) }

    fun refresh() = load(refresh = true)
    fun retry() = load(refresh = false)

    private fun load(refresh: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(loading = !refresh, refreshing = refresh, error = false) }
            try {
                val next = coroutineScope {
                    val featured = async { listings.list(ListingQuery(featured = true), ROW) }
                    val latest = async { listings.list(ListingQuery(), ROW) }
                    val property = async { listings.list(ListingQuery(categories = Catalog.propertyCategories), ROW) }
                    val vehicles = async { listings.list(ListingQuery(categories = Catalog.vehicleCategories), ROW) }
                    val counts = async { listings.countByCategory() }
                    HomeUiState(
                        loading = false, refreshing = false, error = false,
                        counts = counts.await(), featured = featured.await(), latest = latest.await(),
                        property = property.await(), vehicles = vehicles.await(),
                    )
                }
                _state.value = next
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep what is already on screen; show the error only when there is nothing.
                _state.update { it.copy(loading = false, refreshing = false, error = true) }
            }
        }
    }

    companion object { const val ROW = 8L }
}
