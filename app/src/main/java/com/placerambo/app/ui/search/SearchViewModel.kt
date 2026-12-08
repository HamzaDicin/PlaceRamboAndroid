package com.placerambo.app.ui.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.placerambo.app.data.model.Listing
import com.placerambo.app.data.repo.ListingRepository
import com.placerambo.app.domain.Catalog
import com.placerambo.app.domain.ListingQuery
import com.placerambo.app.ui.navigation.SearchRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * Search (website: viewBrowse). The query text is debounced (250 ms, like the website); filters apply at once.
 * Results come 20 at a time (the website loads 60 in one go); the total comes with the first page.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val listings: ListingRepository,
    savedState: SavedStateHandle,
) : ViewModel() {

    private val initial: ListingQuery = savedState.toRoute<SearchRoute>().let { r ->
        ListingQuery(
            q = r.q.orEmpty(),
            category = r.category?.takeIf { Catalog.isCategory(it) },
            city = r.city?.takeIf { it in Catalog.cities },
            includeSold = true,
        )
    }

    private val _query = MutableStateFlow(initial)
    /** What the screen shows (text updates at once). */
    val query: StateFlow<ListingQuery> = _query.asStateFlow()

    private var lastSent: ListingQuery = initial

    private val _total = MutableStateFlow<Long?>(null)
    val total: StateFlow<Long?> = _total.asStateFlow()

    val results: Flow<PagingData<Listing>> = _query
        .debounce { if (it.q != lastSent.q) DEBOUNCE_MS else 0L }
        .distinctUntilChanged()
        .flatMapLatest { q ->
            lastSent = q
            _total.value = null
            Pager(PagingConfig(pageSize = ListingRepository.PAGE_SIZE, initialLoadSize = ListingRepository.PAGE_SIZE, enablePlaceholders = false)) {
                listings.pagingSource(q) { total -> _total.value = total }
            }.flow
        }
        .cachedIn(viewModelScope)

    fun setText(text: String) = _query.update { it.copy(q = text) }
    fun setCategory(slug: String?) = _query.update { it.copy(category = slug) }
    fun setSort(sort: ListingQuery.Sort) = _query.update { it.copy(sort = sort) }
    fun applyFilters(filters: ListingQuery) = _query.update {
        it.copy(category = filters.category, city = filters.city, deal = filters.deal, condition = filters.condition, min = filters.min, max = filters.max)
    }
    fun resetFilters() = _query.update { it.resetFilters() }

    companion object { const val DEBOUNCE_MS = 250L }
}

