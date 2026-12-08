package com.placerambo.app.ui.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.placerambo.app.R
import com.placerambo.app.ui.components.EmptyState
import com.placerambo.app.ui.components.ErrorState
import com.placerambo.app.ui.components.ListingCard
import com.placerambo.app.ui.components.SignInPrompt

@Composable
fun FavoritesDestination(onListing: (String) -> Unit, onSignIn: () -> Unit, onSignUp: () -> Unit, vm: FavoritesViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    FavoritesScreen(state, onListing, onSignIn, onSignUp, onRetry = { vm.retry() })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(state: FavoritesState, onListing: (String) -> Unit, onSignIn: () -> Unit, onSignUp: () -> Unit, onRetry: () -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.myFavorites)) }) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.signedIn == false -> SignInPrompt(
                    stringResource(R.string.myFavorites), stringResource(R.string.loginForFav),
                    stringResource(R.string.signIn), stringResource(R.string.signUp), onSignIn, onSignUp, Modifier.align(Alignment.Center),
                )
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.error && state.items.isEmpty() -> ErrorState(onRetry, Modifier.align(Alignment.Center))
                state.items.isEmpty() -> EmptyState(stringResource(R.string.myFavorites), stringResource(R.string.emptyFavorites), Modifier.align(Alignment.Center))
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(148.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.items, key = { it.id }) { x -> ListingCard(x, onClick = { onListing(x.id) }) }
                }
            }
        }
    }
}
