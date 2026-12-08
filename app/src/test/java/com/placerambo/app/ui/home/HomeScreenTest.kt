package com.placerambo.app.ui.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import com.placerambo.app.ui.listing
import com.placerambo.app.ui.theme.PlaceRamboTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr")
class HomeScreenTest {
    @get:Rule val compose = createComposeRule()
    private val searches = mutableListOf<Pair<String?, String?>>()
    private val opened = mutableListOf<String>()

    private fun show(state: HomeUiState) = compose.setContent {
        PlaceRamboTheme {
            HomeScreen(
                state,
                HomeActions(onSearch = { q, c -> searches += q to c }, onListing = { opened += it }, onPost = {}, onSettings = {}),
                onRefresh = {}, onRetry = {},
            )
        }
    }

    @Test fun browsingFromHome() {
        show(HomeUiState(loading = false, counts = mapOf("cars" to 2, "land" to 1), latest = listOf(listing("l1"))))
        compose.onNodeWithText("Tout Djibouti se vend et se loue ici.").assertIsDisplayed()

        compose.onNodeWithText("Hilux").performClick() // popular search
        assertEquals("Hilux" to null, searches.last())

        compose.onNodeWithTag(HOME_LIST).performScrollToNode(hasText("2 annonces"))
        compose.onNodeWithText("2 annonces").assertIsDisplayed()
        compose.onNodeWithText("1 annonce").assertExists()
        compose.onNodeWithTag(HOME_LIST).performScrollToNode(hasText("Voitures"))
        compose.onNodeWithText("Voitures").performClick()
        assertEquals(null to "cars", searches.last())

        compose.onNodeWithTag(HOME_LIST).performScrollToNode(hasText("Annonces récentes"))
        compose.onNodeWithTag(HOME_LIST).performScrollToNode(hasContentDescription("Toyota Hilux l1", substring = true))
        // A card is one button whose description reads title, price, place and date.
        compose.onNodeWithContentDescription("Toyota Hilux l1", substring = true).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf("l1"), opened)
    }

    @Test fun errorWithNothingToShowOffersRetry() {
        show(HomeUiState(loading = false, error = true))
        compose.onNodeWithTag(HOME_LIST).performScrollToNode(hasText("Réessayer"))
        compose.onNodeWithText("Une erreur est survenue. Réessayez.").assertIsDisplayed()
    }
}
