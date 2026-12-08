package com.placerambo.app.data.repo

import com.placerambo.app.core.AppConfig
import com.placerambo.app.data.model.AppUser
import com.placerambo.app.data.model.MyProfile
import com.placerambo.app.data.model.ProfilePatch
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

/** Whether we know yet who is signed in (the saved session loads at start). */
sealed interface AuthState {
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val user: AppUser) : AuthState
}

/** Why an auth call failed, mapped to the website's texts. */
enum class AuthProblem { WrongCredentials, EmailTaken, WeakPassword, InvalidEmail, TooManyEmails, GuestDisabled, GuestLimit, Network, Other }

class AuthException(val problem: AuthProblem, message: String? = null, cause: Throwable? = null) : Exception(message, cause)

/**
 * Sign-in, sign-up, guests and the own profile. Every call mirrors js/data.js. Email links (confirmation,
 * password reset) point to the website's confirm.html, as the website's own calls do, so no new redirect URL is needed.
 */
@Singleton
class AuthRepository @Inject constructor(private val supabase: SupabaseClient) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    private val _state = MutableStateFlow<AuthState>(AuthState.Loading)
    val state: StateFlow<AuthState> = _state.asStateFlow()

    val currentUser: AppUser? get() = (_state.value as? AuthState.SignedIn)?.user

    init {
        scope.launch {
            supabase.auth.sessionStatus
                .distinctUntilChangedBy { (it as? SessionStatus.Authenticated)?.session?.user?.let { u -> u.id + u.email + u.isAnonymous } ?: it::class.simpleName }
                .collect { status ->
                    when (status) {
                        is SessionStatus.Authenticated -> status.session.user?.let { load(it) }
                        is SessionStatus.NotAuthenticated -> _state.value = AuthState.SignedOut
                        is SessionStatus.Initializing -> _state.value = AuthState.Loading
                        is SessionStatus.RefreshFailure -> if (_state.value is AuthState.Loading) _state.value = AuthState.SignedOut
                    }
                }
        }
    }

    /** Reads the private profile (website: _loadUser). Falls back to the sign-up data when it cannot be read. */
    private suspend fun load(info: UserInfo) {
        val profile = runCatching {
            val text = supabase.postgrest.rpc("get_my_profile").data
            if (text.isBlank() || text == "null") null else json.decodeFromString<MyProfile>(text)
        }.getOrNull()
        _state.value = AuthState.SignedIn(toUser(info, profile))
    }

    /** Asks Supabase for a fresh session, e.g. after the email was confirmed in a browser. */
    suspend fun refreshSession() {
        if (supabase.auth.currentSessionOrNull() == null) return
        supabase.auth.refreshCurrentSession()
        reload()
    }

    suspend fun reload() {
        supabase.auth.currentUserOrNull()?.let { load(it) }
    }

    suspend fun signIn(email: String, password: String) = call {
        supabase.auth.signInWith(Email) { this.email = email.trim(); this.password = password }
    }

    /** Returns true when the account must first be confirmed by email (website: needsConfirm). */
    suspend fun signUp(email: String, password: String, fullName: String, phone: String): Boolean = call {
        supabase.auth.signUpWith(Email, redirectUrl = CONFIRM_URL) {
            this.email = email.trim()
            this.password = password
            data = buildJsonObject { put("full_name", fullName.trim()); put("phone", phone.trim()) }
        }
        supabase.auth.currentSessionOrNull() == null
    }

    /** Posting without an account: an anonymous user with the guest's name and phone (website: signInAsGuest). */
    suspend fun signInAsGuest(name: String, phone: String) = call {
        supabase.auth.signInAnonymously(data = buildJsonObject { put("full_name", name.trim()); put("phone", phone.trim()) })
    }

    suspend fun resetPassword(email: String) = call {
        supabase.auth.resetPasswordForEmail(email.trim(), redirectUrl = CONFIRM_URL)
    }

    suspend fun updatePassword(password: String) = call {
        supabase.auth.updateUser { this.password = password }
    }

    /**
     * Guest upgrade: adds an email to the anonymous user. Supabase sends a confirmation email; once confirmed,
     * the same user (same id, same ads) is a normal account and can choose a password.
     */
    suspend fun addEmailToGuest(email: String) = call {
        supabase.auth.updateUser(redirectUrl = CONFIRM_URL) { this.email = email.trim() }
        reload()
    }

    /** Email link opened in the app (website: confirm.js verifyOtp). */
    suspend fun verifyEmailLink(tokenHash: String, type: String) = call {
        supabase.auth.verifyEmailOtp(type = otpType(type), tokenHash = tokenHash)
    }

    suspend fun resendConfirmation(email: String) = call {
        supabase.auth.resendEmail(OtpType.Email.SIGNUP, email.trim())
    }

    suspend fun signOut() {
        try { supabase.auth.signOut() } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Offline: forget the session on this phone anyway.
            supabase.auth.clearSession()
        }
    }

    suspend fun updateProfile(patch: ProfilePatch) {
        val id = currentUser?.id ?: return
        call { supabase.from("profiles").update(patch) { filter { eq("id", id) } } }
        reload()
    }

    /**
     * Deletes the signed-in user for good (delete_my_account(), migration 006). The database removes the
     * profile, ads and favorites with it; the caller deletes the photos first. Then the session is forgotten.
     */
    suspend fun deleteAccount() = call {
        supabase.postgrest.rpc("delete_my_account")
        supabase.auth.clearSession()
    }

    /** current_user_banned(), checked before posting. */
    suspend fun isBanned(): Boolean = call {
        supabase.postgrest.rpc("current_user_banned").data.trim() == "true"
    }

    private suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        throw toAuthException(e)
    }

    companion object {
        val CONFIRM_URL = "${AppConfig.WEBSITE_URL}/confirm.html"

        fun otpType(type: String): OtpType.Email = when (type) {
            "signup" -> OtpType.Email.SIGNUP
            "recovery" -> OtpType.Email.RECOVERY
            "invite" -> OtpType.Email.INVITE
            "magiclink" -> OtpType.Email.MAGIC_LINK
            "email_change" -> OtpType.Email.EMAIL_CHANGE
            else -> OtpType.Email.EMAIL
        }

        fun toUser(info: UserInfo, profile: MyProfile?): AppUser {
            val meta = info.userMetadata ?: JsonObject(emptyMap())
            fun metaText(key: String) = (meta[key] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull.orEmpty()
            return AppUser(
                id = info.id,
                email = info.email?.takeIf { it.isNotBlank() },
                isGuest = info.isAnonymous == true,
                fullName = profile?.fullName?.takeIf { it.isNotBlank() } ?: metaText("full_name"),
                phone = profile?.phone ?: "",
                city = profile?.city,
                isVerified = profile?.isVerified == true,
                isBanned = profile?.isBanned == true,
                createdAt = profile?.createdAt ?: info.createdAt?.toString(),
                pendingEmail = info.newEmail?.takeIf { it.isNotBlank() },
            )
        }

        /** Same rules as the website: "anonymous" → guestDisabled, "guest_limit" → guestLimit. */
        fun toAuthException(e: Throwable): AuthException {
            if (e is AuthException) return e
            val message = e.message.orEmpty()
            val problem = when {
                e is AuthRestException && e.errorCode == AuthErrorCode.InvalidCredentials -> AuthProblem.WrongCredentials
                e is AuthRestException && (e.errorCode == AuthErrorCode.UserAlreadyExists || e.errorCode == AuthErrorCode.EmailExists) -> AuthProblem.EmailTaken
                e is AuthRestException && e.errorCode == AuthErrorCode.WeakPassword -> AuthProblem.WeakPassword
                e is AuthRestException && e.errorCode == AuthErrorCode.EmailAddressInvalid -> AuthProblem.InvalidEmail
                e is AuthRestException && e.errorCode == AuthErrorCode.OverEmailSendRateLimit -> AuthProblem.TooManyEmails
                e is AuthRestException && e.errorCode == AuthErrorCode.AnonymousProviderDisabled -> AuthProblem.GuestDisabled
                message.contains("guest_limit") -> AuthProblem.GuestLimit
                message.contains("anonymous", ignoreCase = true) -> AuthProblem.GuestDisabled
                e is io.ktor.client.plugins.HttpRequestTimeoutException || e is java.io.IOException ||
                    e is io.github.jan.supabase.exceptions.HttpRequestException -> AuthProblem.Network
                else -> AuthProblem.Other
            }
            return AuthException(problem, (e as? AuthRestException)?.errorDescription ?: message, e)
        }
    }
}
