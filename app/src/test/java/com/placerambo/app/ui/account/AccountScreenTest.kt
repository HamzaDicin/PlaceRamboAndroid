package com.placerambo.app.ui.account

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.placerambo.app.R
import com.placerambo.app.data.model.AppUser
import com.placerambo.app.data.repo.AuthState
import com.placerambo.app.ui.listing
import com.placerambo.app.ui.theme.PlaceRamboTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-w411dp-h900dp")
class AccountScreenTest {
    @get:Rule val compose = createComposeRule()
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private fun s(id: Int) = ctx.getString(id)
    private val log = mutableListOf<String>()
    private val actions = AccountActions(
        onSignIn = { log += "signIn" }, onSignUp = { log += "signUp" }, onListing = { log += "open:$it" },
        onEdit = null, onPost = { log += "post" }, onSettings = {},
    )
    private fun user(guest: Boolean) = AppUser("u1", if (guest) null else "awa@example.com", guest, if (guest) "" else "Awa Ali", "", null, false, false, null)

    private fun show(auth: AuthState, ads: MyAdsState = MyAdsState(loading = false)) = compose.setContent {
        PlaceRamboTheme {
            AccountScreen(
                auth, ads, SnackbarHostState(), actions,
                onRetry = {}, onStatus = { x, st -> log += "${x.id}:$st" }, onDelete = { log += "delete:${it.id}" },
                onSignOut = { log += "signOut" }, profileContent = {},
            )
        }
    }

    @Test fun signedOutVisitorIsAskedToSignIn() {
        show(AuthState.SignedOut)
        compose.onNodeWithText(s(R.string.loginToPost)).assertIsDisplayed()
        compose.onNodeWithText(s(R.string.signIn)).performClick()
        assertEquals(listOf("signIn"), log)
    }

    @Test fun ownerManagesTheirAds() {
        val rejected = listing("r1").copy(moderation = "rejected", moderationNote = "Photos floues")
        val paused = listing("p1", status = "paused")
        show(AuthState.SignedIn(user(guest = false)), MyAdsState(loading = false, items = listOf(listing("a1"), paused, rejected)))
        compose.onNodeWithText("Awa Ali").assertIsDisplayed()
        compose.onNodeWithText(s(R.string.modRejected)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Photos floues").assertExists()
        compose.onNodeWithText(s(R.string.statusPaused)).assertExists()
        compose.onNodeWithText(s(R.string.resumeAd)).performScrollTo().performClick()
        compose.onAllNodesWithText(s(R.string.pauseAd))[0].performScrollTo().performClick()
        assertEquals(listOf("p1:active", "a1:paused"), log)

        // Deleting asks first.
        compose.onAllNodesWithText(s(R.string.delete))[0].performScrollTo().performClick()
        compose.onNodeWithText(s(R.string.deleteConfirm)).assertIsDisplayed()
        compose.onAllNodesWithText(s(R.string.delete)).fetchSemanticsNodes().size.let { assertTrue(it >= 2) }
        compose.onNodeWithText(s(R.string.cancel)).performClick()
        assertTrue(log.none { it.startsWith("delete") })
        compose.onAllNodesWithText(s(R.string.delete))[0].performScrollTo().performClick()
        compose.onAllNodesWithText(s(R.string.delete)).fetchSemanticsNodes().size // dialog open
        compose.onNodeWithText(s(R.string.deleteConfirm)).assertIsDisplayed()
        compose.onAllNodesWithText(s(R.string.delete)).let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
        assertEquals("delete:a1", log.last())
    }

    @Test fun guestSeesTheNoteAndConfirmsSignOut() {
        show(AuthState.SignedIn(user(guest = true)))
        compose.onNodeWithText(s(R.string.guestAccountNote)).assertIsDisplayed()
        compose.onNodeWithText(s(R.string.emptyListings)).assertExists()
        compose.onNodeWithText(s(R.string.logout)).performClick()
        compose.onNodeWithText(s(R.string.guestLogoutConfirm)).assertIsDisplayed()
        assertTrue(log.isEmpty())
        compose.onAllNodesWithText(s(R.string.logout))[1].performClick()
        assertEquals(listOf("signOut"), log)
    }
}
