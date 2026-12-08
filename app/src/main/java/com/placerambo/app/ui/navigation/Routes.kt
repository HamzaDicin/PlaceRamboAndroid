package com.placerambo.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data class SearchRoute(val q: String? = null, val category: String? = null, val city: String? = null)
@Serializable data class ListingRoute(val id: String)
@Serializable data object PostRoute
@Serializable data class EditListingRoute(val id: String)
@Serializable data object FavoritesRoute
@Serializable data object AccountRoute
@Serializable data object SettingsRoute
/** Sign in, or sign up when [signUp]. */
@Serializable data class AuthRoute(val signUp: Boolean = false)
/** Email link (confirm.html?token_hash=…&type=…) opened in the app. */
@Serializable data class AuthLinkRoute(val tokenHash: String, val type: String)
