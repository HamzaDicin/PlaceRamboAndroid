package com.placerambo.app.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.placerambo.app.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import com.placerambo.app.ui.post.PostActions
import com.placerambo.app.ui.post.PostDestination
import androidx.compose.runtime.LaunchedEffect
import com.placerambo.app.ui.account.AccountActions
import com.placerambo.app.ui.account.AccountDestination
import com.placerambo.app.ui.auth.AuthDestination
import com.placerambo.app.ui.auth.AuthLinkDestination
import com.placerambo.app.ui.favorites.FavoritesDestination
import com.placerambo.app.ui.home.HomeActions
import com.placerambo.app.ui.home.HomeDestination
import com.placerambo.app.ui.listing.ListingActions
import com.placerambo.app.ui.listing.ListingDestination
import com.placerambo.app.ui.search.SearchDestination
import com.placerambo.app.ui.settings.SettingsScreen

@Composable
fun PlaceRamboNavHost(
    navController: NavHostController = rememberNavController(),
    pendingLink: AuthLinkRoute? = null,
    onLinkShown: () -> Unit = {},
    online: Boolean = true,
) {
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val showBottomBar = TopLevelTab.entries.any { tab -> destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true }

    val openListing: (String) -> Unit = { id -> navController.navigate(ListingRoute(id)) }
    val signIn: () -> Unit = { navController.navigate(AuthRoute(signUp = false)) }
    val signUp: () -> Unit = { navController.navigate(AuthRoute(signUp = true)) }

    LaunchedEffect(pendingLink) {
        pendingLink?.let {
            navController.navigate(it) { launchSingleTop = true }
            onLinkShown()
        }
    }

    Scaffold(
        // Screens draw their own top bars; only the bottom bar's space is taken here.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            androidx.compose.foundation.layout.Column {
                OfflineBanner(visible = !online, padBottom = !showBottomBar)
                if (showBottomBar) {
                    NavigationBar {
                        TopLevelTab.entries.forEach { tab ->
                            val selected = destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navController.navigateToTab(tab) },
                                icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                                label = { androidx.compose.material3.Text(stringResource(tab.label)) },
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable<HomeRoute> {
                HomeDestination(
                    HomeActions(
                        onSearch = { q, category -> navController.navigate(SearchRoute(q = q?.takeIf { it.isNotBlank() }, category = category)) },
                        onListing = openListing,
                        onPost = { navController.navigateToTab(TopLevelTab.POST) },
                        onSettings = { navController.navigate(SettingsRoute) },
                    ),
                )
            }
            composable<SearchRoute> {
                SearchDestination(onListing = openListing, onPost = { navController.navigateToTab(TopLevelTab.POST) })
            }
            composable<ListingRoute> {
                ListingDestination(
                    ListingActions(
                        onBack = { navController.popBackStack() },
                        onListing = openListing,
                        onCategory = { navController.navigate(SearchRoute(category = it)) },
                        onLogin = signIn,
                    ),
                )
            }
            composable<PostRoute> {
                PostDestination(
                    PostActions(
                        onListing = openListing,
                        onClose = { navController.navigateToTab(TopLevelTab.HOME) },
                        onSignIn = signIn,
                        onSignUp = signUp,
                        onSettings = { navController.navigate(SettingsRoute) },
                    ),
                )
            }
            composable<EditListingRoute> {
                PostDestination(
                    PostActions(
                        onListing = openListing,
                        onClose = { navController.popBackStack() },
                        onSignIn = signIn,
                        onSignUp = signUp,
                        onSettings = { navController.navigate(SettingsRoute) },
                    ),
                )
            }
            composable<FavoritesRoute> { FavoritesDestination(onListing = openListing, onSignIn = signIn, onSignUp = signUp) }
            composable<AccountRoute> {
                AccountDestination(
                    AccountActions(
                        onSignIn = signIn,
                        onSignUp = signUp,
                        onListing = openListing,
                        onEdit = { id -> navController.navigate(EditListingRoute(id)) },
                        onPost = { navController.navigateToTab(TopLevelTab.POST) },
                        onSettings = { navController.navigate(SettingsRoute) },
                    ),
                )
            }
            composable<AuthRoute> { AuthDestination(onBack = { navController.popBackStack() }, onDone = { navController.popBackStack() }) }
            composable<AuthLinkRoute> {
                AuthLinkDestination(
                    onHome = { navController.navigateToTab(TopLevelTab.HOME) },
                    onPost = { navController.navigateToTab(TopLevelTab.POST) },
                )
            }
            composable<SettingsRoute> { SettingsScreen(onBack = { navController.popBackStack() }) }
        }
    }
}

fun NavHostController.navigateToTab(tab: TopLevelTab) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Shown above the bottom bar while there is no connection. Announced once by screen readers. */
@Composable
fun OfflineBanner(visible: Boolean, padBottom: Boolean) {
    androidx.compose.animation.AnimatedVisibility(visible) {
        androidx.compose.foundation.layout.Row(
            Modifier
                .fillMaxWidth()
                .background(com.placerambo.app.ui.theme.Ink)
                .then(if (padBottom) Modifier.navigationBarsPadding() else Modifier)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Icon(androidx.compose.material.icons.Icons.Outlined.CloudOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
            androidx.compose.material3.Text(
                stringResource(R.string.offline_banner), color = Color.White,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            )
        }
    }
}
