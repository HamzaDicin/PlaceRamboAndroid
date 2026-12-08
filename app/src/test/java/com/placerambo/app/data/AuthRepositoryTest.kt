package com.placerambo.app.data

import com.placerambo.app.data.repo.AuthException
import com.placerambo.app.data.repo.AuthProblem
import com.placerambo.app.data.repo.AuthRepository
import com.placerambo.app.data.repo.AuthState
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Auth calls must match js/data.js: same endpoints, same metadata, links to the website's confirm.html. */
class AuthRepositoryTest {
    /** The session arrives on another thread: wait in real time. */
    private suspend fun <T> realTimeout(block: suspend () -> T): T =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { withTimeout(5_000) { block() } }

    private val fake = FakeSupabase()
    private val profile = """{"id":"u1","full_name":"Awa Ali","phone":"77123456","city":"balbala","is_verified":true,"is_banned":false,"created_at":"2026-03-01T09:00:00Z"}"""

    private fun answer(tokenBody: String = sessionJson(), signupBody: String = sessionJson()) {
        fake.responder = { path, _ ->
            when {
                path.endsWith("/auth/v1/token") -> tokenBody to HttpStatusCode.OK
                path.endsWith("/auth/v1/signup") -> signupBody to HttpStatusCode.OK
                path.endsWith("/rpc/get_my_profile") -> profile to HttpStatusCode.OK
                path.endsWith("/rpc/current_user_banned") -> "true" to HttpStatusCode.OK
                else -> "{}" to HttpStatusCode.OK
            }
        }
    }

    private fun HttpRequestData.text() = (body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString().orEmpty()
    private fun last(pathEnd: String) = fake.requests.last { it.url.encodedPath.endsWith(pathEnd) }

    @Test fun signInLoadsThePrivateProfile() = runTest {
        answer()
        val repo = AuthRepository(fake.client)
        repo.signIn(" awa@example.com ", "secret1")
        val body = last("/auth/v1/token").text()
        assertTrue(body, body.contains("\"email\":\"awa@example.com\"") && body.contains("\"password\":\"secret1\""))
        val user = realTimeout { (repo.state.first { it is AuthState.SignedIn } as AuthState.SignedIn).user }
        assertEquals("Awa Ali", user.fullName)
        assertEquals("77123456", user.phone)
        assertEquals("balbala", user.city)
        assertTrue(user.isVerified)
        assertFalse(user.isGuest)
    }

    @Test fun signUpSendsNameAndPhoneAndPointsLinksToTheWebsite() = runTest {
        answer(signupBody = userJson()) // no session: the account must be confirmed by email
        val needsConfirm = AuthRepository(fake.client).signUp("awa@example.com", "secret1", " Awa ", " 77 12 34 56 ")
        assertTrue(needsConfirm)
        val req = last("/auth/v1/signup")
        val body = req.text()
        assertTrue(body, body.contains("\"full_name\":\"Awa\"") && body.contains("\"phone\":\"77 12 34 56\""))
        assertEquals("https://placerambo.vercel.app/confirm.html", req.url.parameters["redirect_to"])
    }

    @Test fun guestIsAnAnonymousUserWithNameAndPhone() = runTest {
        answer(signupBody = sessionJson(userJson(email = null, anonymous = true, name = "Guest Awa")))
        val repo = AuthRepository(fake.client)
        repo.signInAsGuest("Guest Awa", "77123456")
        val body = last("/auth/v1/signup").text()
        assertFalse(body, body.contains("\"email\""))
        assertTrue(body, body.contains("\"full_name\":\"Guest Awa\""))
        val user = realTimeout { (repo.state.first { it is AuthState.SignedIn } as AuthState.SignedIn).user }
        assertTrue(user.isGuest)
    }

    @Test fun passwordResetLinkGoesToTheWebsite() = runTest {
        answer()
        AuthRepository(fake.client).resetPassword("awa@example.com")
        val req = last("/auth/v1/recover")
        assertTrue(req.text().contains("awa@example.com"))
        assertEquals("https://placerambo.vercel.app/confirm.html", req.url.parameters["redirect_to"])
    }

    @Test fun wrongPasswordIsTheWebsitesAuthError() = runTest {
        fake.responder = { _, _ -> """{"code":400,"error_code":"invalid_credentials","msg":"Invalid login credentials"}""" to HttpStatusCode.BadRequest }
        try {
            AuthRepository(fake.client).signIn("awa@example.com", "nope123")
            fail()
        } catch (e: AuthException) {
            assertEquals(AuthProblem.WrongCredentials, e.problem)
        }
    }

    @Test fun errorTextsMapLikeTheWebsite() {
        assertEquals(AuthProblem.GuestLimit, AuthRepository.toAuthException(RuntimeException("P0001: guest_limit")).problem)
        assertEquals(AuthProblem.GuestDisabled, AuthRepository.toAuthException(RuntimeException("Anonymous sign-ins are disabled")).problem)
        assertEquals(AuthProblem.Network, AuthRepository.toAuthException(java.net.UnknownHostException()).problem)
        assertEquals(AuthProblem.Other, AuthRepository.toAuthException(RuntimeException("boom")).problem)
    }

    @Test fun emailLinkTypesMatchConfirmJs() {
        assertEquals("RECOVERY", AuthRepository.otpType("recovery").toString().uppercase().substringAfterLast('.'))
        assertEquals(io.github.jan.supabase.auth.OtpType.Email.EMAIL_CHANGE, AuthRepository.otpType("email_change"))
        assertEquals(io.github.jan.supabase.auth.OtpType.Email.EMAIL, AuthRepository.otpType("anything"))
    }
}
