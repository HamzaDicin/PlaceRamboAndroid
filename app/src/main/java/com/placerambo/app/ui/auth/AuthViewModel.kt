package com.placerambo.app.ui.auth

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.placerambo.app.R
import com.placerambo.app.data.repo.AuthRepository
import com.placerambo.app.domain.AuthRules
import com.placerambo.app.domain.Limits
import com.placerambo.app.ui.components.UiText
import com.placerambo.app.ui.components.toUiText
import com.placerambo.app.ui.navigation.AuthRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthForm(
    val signUp: Boolean = false,
    val email: String = "",
    val password: String = "",
    val name: String = "",
    val phone: String = "",
    val busy: Boolean = false,
    /** Red message under the form. */
    val error: UiText? = null,
    /** Green message ("check your email", "reset link sent"). */
    val info: UiText? = null,
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
    val nameError: UiText? = null,
    val phoneError: UiText? = null,
    /** Signed in: the screen closes and says welcome to this name. */
    val welcome: String? = null,
)

/** Sign in / sign up / forgot password (website: authModal). */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val auth: AuthRepository,
    savedState: SavedStateHandle,
) : ViewModel() {
    private val _form = MutableStateFlow(AuthForm(signUp = savedState.toRoute<AuthRoute>().signUp))
    val form: StateFlow<AuthForm> = _form.asStateFlow()

    fun switchMode() = _form.update { AuthForm(signUp = !it.signUp, email = it.email) }
    fun setEmail(v: String) = _form.update { it.copy(email = v.trim().take(254), emailError = null) }
    fun setPassword(v: String) = _form.update { it.copy(password = v.take(72), passwordError = null) }
    fun setName(v: String) = _form.update { it.copy(name = v.take(Limits.NAME_MAX), nameError = null) }
    fun setPhone(v: String) = _form.update { it.copy(phone = v.take(Limits.PHONE_MAX), phoneError = null) }

    fun submit() {
        val f = _form.value
        if (f.busy) return
        val checked = f.copy(
            emailError = AuthRules.email(f.email)?.toUiText(),
            passwordError = AuthRules.password(f.password)?.toUiText(),
            nameError = if (f.signUp) AuthRules.name(f.name)?.toUiText() else null,
            phoneError = if (f.signUp) AuthRules.phone(f.phone)?.toUiText() else null,
            error = null, info = null,
        )
        _form.value = checked
        if (listOf(checked.emailError, checked.passwordError, checked.nameError, checked.phoneError).any { it != null }) return

        run {
            if (f.signUp) {
                val needsConfirm = auth.signUp(f.email, f.password, f.name, f.phone)
                if (needsConfirm) {
                    _form.update { it.copy(busy = false, info = UiText.Res(R.string.checkEmail)) }
                    return@run
                }
            } else {
                auth.signIn(f.email, f.password)
            }
            auth.reload()
            val user = auth.currentUser
            _form.update { it.copy(busy = false, welcome = user?.fullName?.ifBlank { null } ?: user?.email.orEmpty()) }
        }
    }

    fun forgotPassword() {
        val f = _form.value
        if (f.busy) return
        if (f.email.isBlank()) {
            _form.update { it.copy(error = UiText.Res(R.string.enterEmailFirst), info = null) }
            return
        }
        AuthRules.email(f.email)?.let { p -> _form.update { it.copy(emailError = p.toUiText()) }; return }
        run {
            auth.resetPassword(f.email)
            _form.update { it.copy(busy = false, info = UiText.Res(R.string.resetSent)) }
        }
    }

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            _form.update { it.copy(busy = true, error = null, info = null) }
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _form.update { it.copy(busy = false, error = UiText.of(e)) }
            }
        }
    }
}
