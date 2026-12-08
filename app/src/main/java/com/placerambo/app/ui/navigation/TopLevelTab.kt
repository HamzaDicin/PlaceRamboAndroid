package com.placerambo.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.graphics.vector.ImageVector
import com.placerambo.app.R

/** The website's bottom bar: Accueil · Chercher · Publier · Favoris · Compte. */
enum class TopLevelTab(
    val route: Any,
    @StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    HOME(HomeRoute, R.string.home, Icons.Outlined.Home, Icons.Filled.Home),
    SEARCH(SearchRoute(), R.string.search, Icons.Outlined.Search, Icons.Filled.Search),
    POST(PostRoute, R.string.post, Icons.Outlined.AddCircleOutline, Icons.Filled.AddCircle),
    FAVORITES(FavoritesRoute, R.string.favorites, Icons.Outlined.FavoriteBorder, Icons.Filled.Favorite),
    ACCOUNT(AccountRoute, R.string.account, Icons.Outlined.AccountCircle, Icons.Filled.AccountCircle),
}
