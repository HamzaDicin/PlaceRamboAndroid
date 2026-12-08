package com.placerambo.app.core

import android.net.Uri
import com.placerambo.app.ui.navigation.AuthLinkRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AuthLinksTest {
    private fun route(s: String) = AuthLinks.route(Uri.parse(s))

    @Test fun emailTemplateLinksOnBothSpellings() {
        assertEquals(AuthLinkRoute("abc", "recovery"), route("https://placerampo.vercel.app/confirm.html?token_hash=abc&type=recovery"))
        assertEquals(AuthLinkRoute("abc", "signup"), route("https://placerambo.vercel.app/confirm?token_hash=abc&type=signup"))
        assertEquals(AuthLinkRoute("abc", "email"), route("placerambo://auth-callback?token_hash=abc"))
    }

    @Test fun errorsAndIncompleteLinksShowTheExpiredPage() {
        assertEquals(AuthLinkRoute("", "signup"), route("https://placerambo.vercel.app/confirm.html?type=signup#error=access_denied&error_code=otp_expired"))
        assertEquals(AuthLinkRoute("", "email"), route("https://placerambo.vercel.app/confirm.html"))
    }

    @Test fun tokensInTheAddressAreLeftToSupabase() {
        assertNull(route("placerambo://auth-callback#access_token=a&refresh_token=b&type=signup"))
    }

    @Test fun otherLinksAreIgnored() {
        assertFalse(AuthLinks.isAuthLink(Uri.parse("https://placerambo.vercel.app/#listing-1")))
        assertFalse(AuthLinks.isAuthLink(Uri.parse("https://evil.example/confirm.html?token_hash=a")))
    }
}
