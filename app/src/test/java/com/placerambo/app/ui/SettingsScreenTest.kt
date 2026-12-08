package com.placerambo.app.ui

import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import com.placerambo.app.ui.settings.SettingsScreen
import com.placerambo.app.ui.theme.PlaceRamboTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    @Config(qualifiers = "fr")
    fun frenchIsTheDefaultAndAllLanguagesAreListedInTheirOwnName() {
        compose.setContent { PlaceRamboTheme { SettingsScreen(onBack = {}) } }
        compose.onNodeWithText("Paramètres").assertIsDisplayed()
        compose.onNodeWithText("Langue").assertIsDisplayed()
        listOf("Français", "English", "العربية", "Af-Soomaali").forEach { compose.onNodeWithText(it).assertExists() }
    }

    @Test
    @Config(qualifiers = "ar-ldrtl")
    fun arabicIsRightToLeft() {
        var direction: LayoutDirection? = null
        compose.setContent {
            direction = LocalLayoutDirection.current
            PlaceRamboTheme { SettingsScreen(onBack = {}) }
        }
        compose.onNodeWithText("الإعدادات").assertIsDisplayed()
        assertEquals(LayoutDirection.Rtl, direction)
    }
}
