package com.placerambo.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.placerambo.app.R
import com.placerambo.app.domain.Catalog
import com.placerambo.app.domain.Format
import com.placerambo.app.domain.ListingQuery
import com.placerambo.app.ui.components.EmptyState
import com.placerambo.app.ui.components.ErrorState
import com.placerambo.app.ui.components.Labels
import com.placerambo.app.ui.components.ListingCard
import com.placerambo.app.ui.components.Skeleton
import com.placerambo.app.data.model.Listing

@Composable
fun SearchDestination(onListing: (String) -> Unit, onPost: () -> Unit, vm: SearchViewModel = hiltViewModel()) {
    val query by vm.query.collectAsStateWithLifecycle()
    val total by vm.total.collectAsStateWithLifecycle()
    val items = vm.results.collectAsLazyPagingItems()
    SearchScreen(
        query = query,
        total = total,
        items = items,
        onText = vm::setText,
        onCategory = vm::setCategory,
        onSort = vm::setSort,
        onApplyFilters = vm::applyFilters,
        onReset = vm::resetFilters,
        onListing = onListing,
        onPost = onPost,
    )
}

@Composable
fun SearchScreen(
    query: ListingQuery,
    total: Long?,
    items: LazyPagingItems<Listing>,
    onText: (String) -> Unit,
    onCategory: (String?) -> Unit,
    onSort: (ListingQuery.Sort) -> Unit,
    onApplyFilters: (ListingQuery) -> Unit,
    onReset: () -> Unit,
    onListing: (String) -> Unit,
    onPost: () -> Unit,
) {
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val gridState = rememberLazyGridState()

    Scaffold { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query.q,
                onValueChange = onText,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.searchPlaceholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.q.isNotEmpty()) {
                        IconButton(onClick = { onText("") }) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.clear_search)) }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                shape = MaterialTheme.shapes.medium,
            )

            Text(
                text = when {
                    query.q.isNotBlank() -> stringResource(R.string.resultsFor, query.q.trim())
                    query.category != null -> stringResource(Labels.category(query.category))
                    else -> stringResource(R.string.results)
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).semantics { heading() },
            )

            CategoryChips(query.category, onCategory)

            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = total?.let { if (it == 1L) stringResource(R.string.listingsCountOne) else stringResource(R.string.listingsCount, Format.number(it)) }.orEmpty(),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                )
                BadgedBox(badge = { if (query.hasFilters) Badge() }) {
                    OutlinedButton(onClick = { showFilters = true }) {
                        Icon(Icons.Outlined.FilterList, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.showFilters))
                    }
                }
                SortMenu(query.sort, onSort)
            }

            Results(items, gridState, onListing, onPost, Modifier.weight(1f))
        }
    }

    if (showFilters) {
        FilterSheet(
            initial = query,
            onApply = { onApplyFilters(it); showFilters = false },
            onReset = { onReset(); showFilters = false },
            onDismiss = { showFilters = false },
        )
    }
}

@Composable
private fun CategoryChips(selected: String?, onCategory: (String?) -> Unit) {
    val all = listOf<String?>(null) + Catalog.categories.map { it.slug }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(all, key = { it ?: "all" }) { slug ->
            FilterChip(
                selected = selected == slug,
                onClick = { onCategory(slug) },
                label = { Text(if (slug == null) stringResource(R.string.allCategories) else stringResource(Labels.category(slug))) },
            )
        }
    }
}

@Composable
private fun SortMenu(sort: ListingQuery.Sort, onSort: (ListingQuery.Sort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val label = stringResource(R.string.sortBy)
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = label) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ListingQuery.Sort.entries.forEach { s ->
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(sortLabel(s)),
                            fontWeight = if (s == sort) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = { onSort(s); open = false },
                )
            }
        }
    }
}

fun sortLabel(s: ListingQuery.Sort) = when (s) {
    ListingQuery.Sort.NEW -> R.string.sortNew
    ListingQuery.Sort.PRICE_ASC -> R.string.sortPriceAsc
    ListingQuery.Sort.PRICE_DESC -> R.string.sortPriceDesc
}

@Composable
private fun Results(
    items: LazyPagingItems<Listing>,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    onListing: (String) -> Unit,
    onPost: () -> Unit,
    modifier: Modifier,
) {
    val refresh = items.loadState.refresh
    val full = { span: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope -> GridItemSpan(span.maxLineSpan) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 148.dp),
        state = gridState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when {
            refresh is LoadState.Loading && items.itemCount == 0 ->
                items(6) { Skeleton(Modifier.fillMaxWidth().aspectRatio(0.72f)) }
            refresh is LoadState.Error && items.itemCount == 0 ->
                item(span = full) { ErrorState(onRetry = items::retry) }
            refresh is LoadState.NotLoading && items.itemCount == 0 ->
                item(span = full) { EmptyState(stringResource(R.string.noResults), stringResource(R.string.noResultsHint), onPost = onPost) }
            else -> {
                items(count = items.itemCount, key = items.itemKey { it.id }) { i ->
                    items[i]?.let { x -> ListingCard(x, onClick = { onListing(x.id) }) }
                }
                when (items.loadState.append) {
                    is LoadState.Loading -> item(span = full) {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                    is LoadState.Error -> item(span = full) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            TextButton(onClick = items::retry) { Text(stringResource(R.string.retry)) }
                        }
                    }
                    else -> Unit
                }
            }
        }
    }
}
