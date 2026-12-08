package com.placerambo.app.ui.favorites

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.placerambo.app.R
import com.placerambo.app.ui.listing
import com.placerambo.app.ui.theme.PlaceRamboTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-w411dp-h900dp")
class FavoritesScreenTest {
    @get:Rule val compose = createComposeRule()
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private fun s(id: Int) = ctx.getString(id)
    private val log = mutableListOf<String>()

    private fun show(state: FavoritesState) = compose.setContent {
        PlaceRamboTheme { FavoritesScreen(state, onListing = { log += it }, onSignIn = { log += "signIn" }, onSignUp = {}, onRetry = {}) }
    }

    @Test fun signedOut() {
        show(FavoritesState(signedIn = false, loading = false))
        compose.onNodeWithText(s(R.string.loginForFav)).assertIsDisplayed()
        compose.onNodeWithText(s(R.string.signIn)).performClick()
        assertEquals(listOf("signIn"), log)
    }

    @Test fun empty() {
        show(FavoritesState(signedIn = true, loading = false))
        compose.onNodeWithText(s(R.string.emptyFavorites)).assertIsDisplayed()
    }

    @Test fun savedAdsOpen() {
        show(FavoritesState(signedIn = true, loading = false, items = listOf(listing("f1", status = "sold"))))
        compose.onNodeWithContentDescription("Toyota Hilux f1", substring = true).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf("f1"), log)
    }
}
