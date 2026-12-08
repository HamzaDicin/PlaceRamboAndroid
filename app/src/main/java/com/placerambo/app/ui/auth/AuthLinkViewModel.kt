package com.placerambo.app.ui.auth

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.placerambo.app.R
import com.placerambo.app.data.repo.AuthException
import com.placerambo.app.data.repo.AuthProblem
import com.placerambo.app.data.repo.AuthRepository
import com.placerambo.app.domain.AuthRules
import com.placerambo.app.ui.components.UiText
import com.placerambo.app.ui.components.toUiText
import com.placerambo.app.ui.navigation.AuthLinkRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Same steps and texts as the website's confirm.html (js/confirm.js). */
sealed interface LinkState {
    data object Checking : LinkState
    /** Confirmed, email changed or signed in: title and text keys from confirm.js. */
    data class Done(val title: Int, val text: Int) : LinkState
    /** Password reset or invite: choose a password. */
    data class ChoosePassword(val title: Int, val password: String = "", val saving: Boolean = false, val error: UiText? = null) : LinkState
    data class Expired(val canResend: Boolean, val email: String = "", val sending: Boolean = false, val message: UiText? = null, val sent: Boolean = false) : LinkState
    data object Offline : LinkState
}

@HiltViewModel
class AuthLinkViewModel @Inject constructor(
    private val auth: AuthRepository,
    savedState: SavedStateHandle,
) : ViewModel() {
    private val route = savedState.toRoute<AuthLinkRoute>()
    private val _state = MutableStateFlow<LinkState>(LinkState.Checking)
    val state: StateFlow<LinkState> = _state.asStateFlow()

    init { verify() }

    fun verify() {
        viewModelScope.launch {
            _state.value = LinkState.Checking
            if (route.tokenHash.isBlank()) {
                _state.value = LinkState.Expired(canResend = route.type == "email" || route.type == "signup")
                return@launch
            }
            try {
                auth.verifyEmailLink(route.tokenHash, route.type)
                _state.value = done(route.type)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = if ((e as? AuthException)?.problem == AuthProblem.Network) LinkState.Offline
                else LinkState.Expired(canResend = route.type == "email" || route.type == "signup")
            }
        }
    }

    private fun done(type: String): LinkState = when (type) {
        "recovery" -> LinkState.ChoosePassword(R.string.cf_newPass)
        "invite" -> LinkState.ChoosePassword(R.string.cf_invitePass)
        "email_change" -> LinkState.Done(R.string.cf_changed, R.string.cf_changedP)
        "magiclink" -> LinkState.Done(R.string.cf_signedIn, R.string.cf_signedInP)
        else -> LinkState.Done(R.string.cf_confirmed, R.string.cf_confirmedP)
    }

    fun setPassword(v: String) = _state.update { if (it is LinkState.ChoosePassword) it.copy(password = v.take(72), error = null) else it }

    fun savePassword() {
        val s = _state.value as? LinkState.ChoosePassword ?: return
        if (s.saving) return
        AuthRules.password(s.password)?.let { p -> _state.value = s.copy(error = UiText.Res(R.string.cf_passHint)); return }
        viewModelScope.launch {
            _state.value = s.copy(saving = true, error = null)
            try {
                auth.updatePassword(s.password)
                _state.value = LinkState.Done(R.string.cf_passSaved, R.string.cf_passSavedP)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = s.copy(saving = false, error = UiText.of(e))
            }
        }
    }

    fun setEmail(v: String) = _state.update { if (it is LinkState.Expired) it.copy(email = v.trim(), message = null) else it }

    fun resend() {
        val s = _state.value as? LinkState.Expired ?: return
        if (s.sending || s.email.isBlank()) return
        AuthRules.email(s.email)?.let { p -> _state.value = s.copy(message = p.toUiText()); return }
        viewModelScope.launch {
            _state.value = s.copy(sending = true, message = null)
            try {
                auth.resendConfirmation(s.email)
                _state.value = s.copy(sending = false, sent = true, message = UiText.Res(R.string.cf_resent))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = s.copy(sending = false, message = UiText.of(e))
            }
        }
    }
}
