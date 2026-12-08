package com.placerambo.app.ui.auth

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.placerambo.app.R
import com.placerambo.app.ui.components.UiText
import com.placerambo.app.ui.theme.PlaceRamboTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-w411dp-h900dp")
class AuthScreenTest {
    @get:Rule val compose = createComposeRule()
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private fun s(id: Int) = ctx.getString(id)

    @Test fun signUpAsksForNameAndPhoneAndShowsErrors() {
        val log = mutableListOf<String>()
        compose.setContent {
            PlaceRamboTheme {
                AuthScreen(
                    AuthForm(signUp = true, nameError = UiText.Res(R.string.required), info = UiText.Res(R.string.checkEmail)),
                    onBack = {}, onEmail = {}, onPassword = {}, onName = {}, onPhone = {},
                    onSubmit = { log += "submit" }, onForgot = {}, onSwitch = { log += "switch" },
                )
            }
        }
        compose.onNodeWithText(s(R.string.fullName)).assertIsDisplayed()
        compose.onNodeWithText(s(R.string.phone), substring = true).assertExists()
        compose.onNodeWithText(s(R.string.required)).assertExists()
        compose.onNodeWithText(s(R.string.checkEmail)).performScrollTo().assertIsDisplayed()
        compose.onNode(hasText(s(R.string.signUp)) and hasClickAction()).performScrollTo().performClick()
        assertEquals("submit", log.first())
    }
}
