package com.placerambo.app.ui.post

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.placerambo.app.R
import com.placerambo.app.domain.DraftField
import com.placerambo.app.domain.DraftPhoto
import com.placerambo.app.domain.PostDraft
import com.placerambo.app.ui.theme.PlaceRamboTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-w411dp-h900dp")
class PostScreenTest {
    @get:Rule val compose = createComposeRule()
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private fun s(id: Int) = ctx.getString(id)
    private val log = mutableListOf<String>()
    private val actions = PostActions(onListing = { log += "open:$it" }, onClose = { log += "close" }, onSignIn = { log += "signIn" }, onSignUp = {}, onSettings = {})

    private fun show(initial: PostUiState): () -> PostUiState {
        var state by mutableStateOf(initial)
        compose.setContent {
            PlaceRamboTheme {
                PostScreen(
                    state, SnackbarHostState(), actions, PhotoSources(pick = { log += "pick" }, camera = { log += "camera" }),
                    onBack = { log += "back" }, onGuest = { log += "guest" }, onRetry = {},
                    onCategory = { state = state.copy(draft = state.draft.pickCategory(it)) },
                    onEdit = { change -> state = state.copy(draft = change(state.draft)) },
                    onNext = { log += "next" }, onRemovePhoto = { log += "remove:${it.key}" }, onMainPhoto = { log += "main:${it.key}" },
                )
            }
        }
        return { state }
    }

    @Test fun signedOutChoosesGuestOrAccount() {
        show(PostUiState(gate = Gate.ChooseGuest))
        compose.onNodeWithText(s(R.string.guestIntro)).assertIsDisplayed()
        compose.onNodeWithText(s(R.string.postAsGuest)).performClick()
        compose.onNodeWithText(s(R.string.signIn)).performClick()
        assertEquals(listOf("guest", "signIn"), log)
    }

    @Test fun bannedAccountSeesWhy() {
        show(PostUiState(gate = Gate.Banned))
        compose.onNodeWithText(s(R.string.bannedNotice)).assertIsDisplayed()
    }

    @Test fun firstStepPicksACategoryAndStepsAreAnnounced() {
        val state = show(PostUiState(gate = Gate.Form, errors = setOf(DraftField.Category)))
        compose.onNodeWithContentDescription(ctx.getString(R.string.stepOf, 1, 4, s(R.string.step1))).assertExists()
        compose.onNodeWithText(s(R.string.required)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(s(R.string.cat_land)).performScrollTo().performClick()
        assertEquals("land", state().draft.category)
        compose.onNodeWithText(s(R.string.f_title) + " *").assertIsDisplayed()
    }

    @Test fun detailsStepShowsTheCategoryFields() {
        val state = show(PostUiState(gate = Gate.Form, draft = PostDraft().pickCategory("cars"), errors = setOf(DraftField.Title)))
        compose.onNodeWithText(s(R.string.rent)).performClick()
        assertEquals("rent" to "day", state().draft.deal to state().draft.priceUnit)
        compose.onNodeWithText(s(R.string.required)).assertExists()
        compose.onNodeWithText(s(R.string.a_mileage)).performScrollTo().performTextInput("120 000 km")
        assertEquals("120000", state().draft.attributes["mileage"])
        compose.onNodeWithText(s(R.string.next)).performClick()
        assertEquals("next", log.last())
    }

    @Test fun photosStepAddsAndManagesPhotos() {
        val d = PostDraft().pickCategory("cars").copy(step = 3, photos = listOf(DraftPhoto.Remote("https://x/a.jpg"), DraftPhoto.Remote("https://x/b.jpg")))
        show(PostUiState(gate = Gate.Form, draft = d))
        compose.onNodeWithText(s(R.string.mainPhoto)).assertIsDisplayed()
        compose.onNodeWithContentDescription(s(R.string.makeMain)).performClick()
        compose.onNode(hasText(s(R.string.choosePhotos)) and hasClickAction()).performClick()
        compose.onNode(hasText(s(R.string.takePhoto)) and hasClickAction()).performClick()
        assertEquals(listOf("main:https://x/b.jpg", "pick", "camera"), log)
    }

    @Test fun lastStepAsGuestAndWhileSaving() {
        val d = PostDraft().pickCategory("cars").copy(step = 4, title = "Hilux", phone = "77123456")
        show(PostUiState(gate = Gate.Form, guest = true, draft = d, saving = Saving.Photos(1, 3)))
        compose.onNodeWithText(s(R.string.guestNotice)).assertIsDisplayed()
        compose.onNodeWithText(s(R.string.yourName)).assertIsDisplayed()
        compose.onNodeWithText("+253", substring = true).assertExists()
        compose.onNodeWithText(ctx.getString(R.string.uploadingPhotos, 1, 3)).assertIsDisplayed().assertIsNotEnabled()
    }
}
