package com.placerambo.app.ui.auth

import androidx.lifecycle.SavedStateHandle
import com.placerambo.app.R
import com.placerambo.app.data.FakeSupabase
import com.placerambo.app.data.repo.AuthRepository
import com.placerambo.app.data.sessionJson
import com.placerambo.app.data.userJson
import com.placerambo.app.testutil.MainDispatcherRule
import com.placerambo.app.ui.components.UiText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AuthViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val fake = FakeSupabase()

    private fun vm(signUp: Boolean = false) = AuthViewModel(AuthRepository(fake.client), SavedStateHandle(mapOf("signUp" to signUp)))
    private suspend fun AuthViewModel.settled(): AuthForm = withContext(Dispatchers.Default) { withTimeout(5_000) { form.first { !it.busy } } }

    @Test fun formIsCheckedBeforeAnyRequest() = runTest {
        val vm = vm(signUp = true)
        vm.setEmail("not-an-email")
        vm.setPassword("123")
        vm.setPhone("12")
        vm.submit()
        val f = vm.form.value
        assertEquals(UiText.Res(R.string.emailInvalid), f.emailError)
        assertEquals(UiText.Res(R.string.passwordHint), f.passwordError)
        assertEquals(UiText.Res(R.string.required), f.nameError)
        assertEquals(UiText.Res(R.string.required), f.phoneError)
        assertTrue(fake.requests.isEmpty())
    }

    @Test fun signUpThatNeedsConfirmationSaysCheckYourEmail() = runTest {
        fake.responder = { _, _ -> userJson() to HttpStatusCode.OK }
        val vm = vm(signUp = true)
        vm.setName("Awa"); vm.setEmail("awa@example.com"); vm.setPassword("secret1")
        vm.submit()
        val f = vm.settled()
        assertEquals(UiText.Res(R.string.checkEmail), f.info)
        assertNull(f.welcome)
    }

    @Test fun signInWelcomesTheUserByName() = runTest {
        fake.responder = { path, _ ->
            if (path.endsWith("get_my_profile")) """{"full_name":"Awa Ali"}""" to HttpStatusCode.OK else sessionJson() to HttpStatusCode.OK
        }
        val vm = vm()
        vm.setEmail("awa@example.com"); vm.setPassword("secret1")
        vm.submit()
        val f = withContext(Dispatchers.Default) { withTimeout(5_000) { vm.form.first { it.welcome != null } } }
        assertEquals("Awa Ali", f.welcome)
    }

    @Test fun wrongPasswordShowsTheWebsiteMessage() = runTest {
        fake.responder = { _, _ -> """{"error_code":"invalid_credentials","msg":"Invalid login credentials"}""" to HttpStatusCode.BadRequest }
        val vm = vm()
        vm.setEmail("awa@example.com"); vm.setPassword("secret1")
        vm.submit()
        assertEquals(UiText.Res(R.string.authError), vm.settled().error)
    }

    @Test fun forgotPasswordNeedsTheEmailFirst() = runTest {
        val vm = vm()
        vm.forgotPassword()
        assertEquals(UiText.Res(R.string.enterEmailFirst), vm.form.value.error)
        fake.responder = { _, _ -> "{}" to HttpStatusCode.OK }
        vm.setEmail("awa@example.com")
        vm.forgotPassword()
        assertEquals(UiText.Res(R.string.resetSent), vm.settled().info)
        assertTrue(fake.requests.single().url.encodedPath.endsWith("/auth/v1/recover"))
    }
}
