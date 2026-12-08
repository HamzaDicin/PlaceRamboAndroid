package com.placerambo.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.placerambo.app.R
import com.placerambo.app.data.model.Listing
import com.placerambo.app.domain.Catalog
import com.placerambo.app.domain.Format
import com.placerambo.app.ui.components.EmptyState
import com.placerambo.app.ui.components.ErrorState
import com.placerambo.app.ui.components.Labels
import com.placerambo.app.ui.components.ListingCard
import com.placerambo.app.ui.components.LogoTopBar
import com.placerambo.app.ui.components.Skeleton
import com.placerambo.app.ui.theme.RedAA
import com.placerambo.app.ui.theme.RedSoft

/** What the home screen can ask the app to open. */
data class HomeActions(
    val onSearch: (q: String?, category: String?) -> Unit,
    val onListing: (String) -> Unit,
    val onPost: () -> Unit,
    val onSettings: () -> Unit,
)

@Composable
fun HomeDestination(actions: HomeActions, vm: HomeViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    HomeScreen(state, actions, onRefresh = vm::refresh, onRetry = vm::retry)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(state: HomeUiState, actions: HomeActions, onRefresh: () -> Unit, onRetry: () -> Unit) {
    Scaffold(topBar = { LogoTopBar(onSettings = actions.onSettings) }) { padding ->
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = onRefresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), modifier = Modifier.fillMaxSize().testTag(HOME_LIST)) {
                item(key = "hero") { Hero(onSearch = { actions.onSearch(it, null) }) }
                item(key = "popular") { Popular(onPick = { actions.onSearch(it, null) }) }
                item(key = "cats") { Categories(state.counts, loaded = !state.loading, onPick = { actions.onSearch(null, it) }) }

                if (state.error && state.isEmpty) {
                    item(key = "error") { ErrorState(onRetry = onRetry) }
                } else {
                    if (state.featured.isNotEmpty()) {
                        item(key = "featured") { ListingRow(stringResource(R.string.featured), null, state.featured, false, actions.onListing, null) }
                    }
                    item(key = "latest") {
                        ListingRow(stringResource(R.string.recentListings), null, state.latest, state.loading, actions.onListing, onSeeAll = { actions.onSearch(null, null) }, onPost = actions.onPost)
                    }
                    item(key = "property") {
                        ListingRow(stringResource(R.string.realEstateTitle), stringResource(R.string.realEstateSub), state.property, state.loading, actions.onListing, onSeeAll = { actions.onSearch(null, "home-rent") })
                    }
                    item(key = "vehicles") {
                        ListingRow(stringResource(R.string.vehiclesTitle), null, state.vehicles, state.loading, actions.onListing, onSeeAll = { actions.onSearch(null, "cars") })
                    }
                }
                item(key = "how") { HowItWorks() }
                item(key = "safety") { Safety(actions.onPost) }
            }
        }
    }
}

@Composable
private fun Hero(onSearch: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().background(RedSoft).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.heroTitle), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.heroSub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.searchPlaceholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch(text.trim()) }),
            shape = MaterialTheme.shapes.medium,
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
        )
        Button(onClick = { onSearch(text.trim()) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Search, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.searchBtn))
        }
    }
}

@Composable
private fun Popular(onPick: (String) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.popular), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            stringArrayResource(R.array.popular_searches).forEach { p ->
                AssistChip(onClick = { onPick(p) }, label = { Text(p) })
            }
        }
    }
}

@Composable
private fun SectionHead(title: String, sub: String?, onSeeAll: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onSeeAll != null) TextButton(onClick = onSeeAll) { Text(stringResource(R.string.seeAll)) }
    }
}

@Composable
private fun Categories(counts: Map<String, Int>, loaded: Boolean, onPick: (String) -> Unit) {
    SectionHead(stringResource(R.string.browseCategories), null, null)
    // A fixed grid inside the scrolling page: 3 tiles per line.
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Catalog.categories.chunked(3).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                line.forEach { c -> CategoryTile(c.slug, counts[c.slug] ?: 0, loaded, onPick, Modifier.weight(1f)) }
                repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CategoryTile(slug: String, count: Int, loaded: Boolean, onPick: (String) -> Unit, modifier: Modifier) {
    val countText = when {
        !loaded -> ""
        count == 1 -> stringResource(R.string.listingsCountOne)
        else -> stringResource(R.string.listingsCount, Format.number(count.toLong()))
    }
    Card(
        onClick = { onPick(slug) },
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(44.dp).background(RedSoft, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Labels.categoryIcon(slug), contentDescription = null, tint = RedAA)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(Labels.category(slug)), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(countText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ListingRow(
    title: String,
    sub: String?,
    items: List<Listing>,
    loading: Boolean,
    onListing: (String) -> Unit,
    onSeeAll: (() -> Unit)?,
    onPost: (() -> Unit)? = null,
) {
    SectionHead(title, sub, onSeeAll)
    when {
        loading -> LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), userScrollEnabled = false) {
            items(3) { Skeleton(Modifier.width(CARD_WIDTH).aspectRatio(0.72f)) }
        }
        items.isEmpty() -> EmptyState(stringResource(R.string.noResults), stringResource(R.string.noResultsHint), onPost = onPost)
        else -> LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { it.id }) { x -> ListingCard(x, onClick = { onListing(x.id) }, modifier = Modifier.width(CARD_WIDTH)) }
        }
    }
}

@Composable
private fun HowItWorks() {
    SectionHead(stringResource(R.string.howTitle), null, null)
    val steps = listOf(R.string.how1t to R.string.how1d, R.string.how2t to R.string.how2d, R.string.how3t to R.string.how3d)
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        steps.forEachIndexed { i, (t, d) ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(32.dp).background(RedAA, CircleShape), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(t), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(d), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Safety(onPost: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(16.dp).padding(top = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.safetyTitle), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            listOf(R.string.safety1, R.string.safety2, R.string.safety3).forEach {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Shield, contentDescription = null, tint = RedAA, modifier = Modifier.size(20.dp))
                    Text(stringResource(it), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Button(onClick = onPost) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.postAd))
            }
        }
    }
}

private val CARD_WIDTH = 188.dp
const val HOME_LIST = "home_list"
