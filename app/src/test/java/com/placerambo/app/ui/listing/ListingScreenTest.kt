package com.placerambo.app.ui.listing

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.placerambo.app.domain.Format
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
class ListingScreenTest {
    @get:Rule val compose = createComposeRule()
    private var favClicks = 0
    private var reported: String? = null

    private fun show(state: ListingUiState) = compose.setContent {
        PlaceRamboTheme {
            ListingScreen(
                state = state, isFavorite = false, reporting = false, snackbar = SnackbarHostState(),
                actions = ListingActions(onBack = {}, onListing = {}, onCategory = {}, onLogin = {}),
                onRetry = {}, onFavorite = { favClicks++ }, onReport = { r, done -> reported = r; done() }, onLinkCopied = {},
            )
        }
    }

    @Test fun showsTheAdLikeTheWebsite() {
        show(ListingUiState.Ready(listing(), similar = listOf(listing("s1"))))
        compose.onNodeWithText("Toyota Hilux ad1").assertIsDisplayed()
        compose.onNodeWithText("${Format.number(1_500_000)} FDJ").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Négociable").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Publiée le 13 novembre 2026").assertExists()
        compose.onNodeWithText("12 vues").assertExists()
        // Translated attribute values and units
        compose.onNodeWithText("Diesel").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("${Format.number(120_000)} km", substring = true).assertExists()
        // Seller card
        compose.onNodeWithText("Mukhtar Ali").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Vérifié").assertExists()
        compose.onNodeWithText("Membre depuis mars 2026").assertExists()
        // Contact bar
        compose.onNodeWithText("Appeler").assertIsDisplayed()
        compose.onNodeWithText("WhatsApp").assertIsDisplayed()
        compose.onNodeWithText("Annonces similaires").assertExists()
    }

    @Test fun soldAdIsMarkedAndCannotBeContacted() {
        show(ListingUiState.Ready(listing(status = "sold")))
        compose.onNodeWithText("VENDU").assertIsDisplayed()
        compose.onNodeWithText("Appeler").assertDoesNotExist()
        compose.onNodeWithText("Afficher le numéro").assertDoesNotExist()
    }

    @Test fun favoriteAndReportWorkFromTheScreen() {
        show(ListingUiState.Ready(listing()))
        compose.onNodeWithContentDescription("Ajouter aux favoris").performClick()
        assertEquals(1, favClicks)

        compose.onNodeWithText("Signaler l'annonce").performScrollTo().performClick()
        compose.onNodeWithText("Pourquoi signalez-vous cette annonce ?").performClick()
        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("Arnaque")
        compose.onNodeWithText("Envoyer le signalement").performClick()
        assertEquals("Arnaque", reported)
        compose.onNodeWithText("Envoyer le signalement").assertDoesNotExist()
    }

    @Test fun missingAdSaysSo() {
        show(ListingUiState.NotFound)
        compose.onNodeWithText("Cette annonce n'existe plus.").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "ar-ldrtl")
    fun arabicUsesTheWebsiteCurrency() {
        show(ListingUiState.Ready(listing()))
        compose.onNodeWithText("${Format.number(1_500_000)} فرنك").performScrollTo().assertIsDisplayed()
    }
}

