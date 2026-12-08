package com.placerambo.app.ui.auth

import androidx.lifecycle.SavedStateHandle
import com.placerambo.app.R
import com.placerambo.app.data.FakeSupabase
import com.placerambo.app.data.repo.AuthRepository
import com.placerambo.app.data.sessionJson
import com.placerambo.app.testutil.MainDispatcherRule
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Same outcomes as the website's confirm.html. */
@RunWith(RobolectricTestRunner::class)
class AuthLinkViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val fake = FakeSupabase()

    private fun vm(token: String, type: String) = AuthLinkViewModel(AuthRepository(fake.client), SavedStateHandle(mapOf("tokenHash" to token, "type" to type)))
    private suspend fun AuthLinkViewModel.settled() = withContext(Dispatchers.Default) { withTimeout(5_000) { state.first { it != LinkState.Checking } } }

    @Test fun confirmedSignup() = runTest {
        fake.responder = { _, _ -> sessionJson() to HttpStatusCode.OK }
        assertEquals(LinkState.Done(R.string.cf_confirmed, R.string.cf_confirmedP), vm("abc", "signup").settled())
        val body = (fake.requests.first().body as io.ktor.http.content.OutgoingContent.ByteArrayContent).bytes().decodeToString()
        assertTrue(body, body.contains("\"token_hash\":\"abc\"") && body.contains("\"type\":\"signup\""))
    }

    @Test fun passwordResetAsksForANewPassword() = runTest {
        fake.responder = { _, _ -> sessionJson() to HttpStatusCode.OK }
        val vm = vm("abc", "recovery")
        assertEquals(LinkState.ChoosePassword(R.string.cf_newPass), vm.settled())
        vm.setPassword("123")
        vm.savePassword()
        assertEquals(com.placerambo.app.ui.components.UiText.Res(R.string.cf_passHint), (vm.state.value as LinkState.ChoosePassword).error)
    }

    @Test fun usedLinkIsExpiredAndOffersAResend() = runTest {
        fake.responder = { _, _ -> """{"error_code":"otp_expired","msg":"Token has expired or is invalid"}""" to HttpStatusCode.Forbidden }
        assertEquals(LinkState.Expired(canResend = true), vm("abc", "email").settled())
    }

    @Test fun expiredResetLinkGivesTheWebsiteHint() = runTest {
        assertEquals(LinkState.Expired(canResend = false), vm("", "recovery").settled())
        assertTrue(fake.requests.isEmpty())
    }
}
