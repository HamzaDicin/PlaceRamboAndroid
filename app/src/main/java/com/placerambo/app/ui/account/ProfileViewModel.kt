package com.placerambo.app.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.placerambo.app.R
import com.placerambo.app.data.model.ProfilePatch
import com.placerambo.app.data.repo.AuthRepository
import com.placerambo.app.data.repo.AuthState
import com.placerambo.app.domain.AuthRules
import com.placerambo.app.domain.Limits
import com.placerambo.app.ui.components.UiText
import com.placerambo.app.ui.components.toUiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileForm(
    val name: String = "",
    val phone: String = "",
    val city: String? = null,
    val nameError: UiText? = null,
    val phoneError: UiText? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: UiText? = null,
)

data class PasswordForm(
    val password: String = "",
    val confirm: String = "",
    val saving: Boolean = false,
    val error: UiText? = null,
    val done: Boolean = false,
)

data class UpgradeForm(
    val email: String = "",
    val sending: Boolean = false,
    val error: UiText? = null,
)

data class DeleteAccountState(val busy: Boolean = false, val error: UiText? = null, val done: Boolean = false)

/** Profile (name, phone, city), change password, the guest upgrade, and account deletion. */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val listings: com.placerambo.app.data.repo.ListingRepository,
    private val posts: com.placerambo.app.data.repo.PostRepository,
) : ViewModel() {
    private val _deleting = MutableStateFlow(DeleteAccountState())
    val deleting: StateFlow<DeleteAccountState> = _deleting.asStateFlow()

    val authState: StateFlow<AuthState> = auth.state

    private val _profile = MutableStateFlow(fromUser())
    val profile: StateFlow<ProfileForm> = _profile.asStateFlow()

    private val _password = MutableStateFlow(PasswordForm())
    val password: StateFlow<PasswordForm> = _password.asStateFlow()

    private val _upgrade = MutableStateFlow(UpgradeForm())
    val upgrade: StateFlow<UpgradeForm> = _upgrade.asStateFlow()

    private var edited = false

    init {
        // Fill the form once the profile has loaded, unless the user already started typing.
        viewModelScope.launch {
            auth.state.collect { if (it is AuthState.SignedIn && !edited && !_profile.value.saving) _profile.value = fromUser().copy(saved = _profile.value.saved) }
        }
    }

    private fun fromUser() = auth.currentUser.let { u -> ProfileForm(name = u?.fullName.orEmpty(), phone = u?.phone.orEmpty(), city = u?.city) }

    fun setName(v: String) = edit { _profile.update { it.copy(name = v.take(Limits.NAME_MAX), nameError = null, saved = false) } }
    fun setPhone(v: String) = edit { _profile.update { it.copy(phone = v.take(Limits.PHONE_MAX), phoneError = null, saved = false) } }
    fun setCity(v: String?) = edit { _profile.update { it.copy(city = v, saved = false) } }

    private fun edit(block: () -> Unit) { edited = true; block() }

    fun saveProfile() {
        val f = _profile.value
        if (f.saving) return
        // The website lets the name be empty; the app keeps that, and only checks the phone when one is given.
        val phoneError = AuthRules.phone(f.phone)?.toUiText()
        if (phoneError != null) { _profile.update { it.copy(phoneError = phoneError) }; return }
        viewModelScope.launch {
            _profile.update { it.copy(saving = true, error = null) }
            try {
                auth.updateProfile(ProfilePatch(f.name.trim(), f.phone.trim(), f.city))
                edited = false
                _profile.value = fromUser().copy(saved = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _profile.update { it.copy(saving = false, error = UiText.Res(R.string.error)) }
            }
        }
    }

    fun setNewPassword(v: String) = _password.update { it.copy(password = v.take(72), error = null, done = false) }
    fun setConfirm(v: String) = _password.update { it.copy(confirm = v.take(72), error = null, done = false) }

    fun savePassword() {
        val f = _password.value
        if (f.saving) return
        AuthRules.newPassword(f.password, f.confirm)?.let { p -> _password.update { it.copy(error = p.toUiText()) }; return }
        viewModelScope.launch {
            _password.update { it.copy(saving = true, error = null) }
            try {
                auth.updatePassword(f.password)
                _password.value = PasswordForm(done = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _password.update { it.copy(saving = false, error = UiText.of(e)) }
            }
        }
    }

    fun setUpgradeEmail(v: String) = _upgrade.update { it.copy(email = v.trim().take(254), error = null) }

    fun sendUpgrade() {
        val f = _upgrade.value
        if (f.sending) return
        AuthRules.email(f.email)?.let { p -> _upgrade.update { it.copy(error = p.toUiText()) }; return }
        viewModelScope.launch {
            _upgrade.update { it.copy(sending = true, error = null) }
            try {
                auth.addEmailToGuest(f.email)
                _upgrade.value = UpgradeForm()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _upgrade.update { it.copy(sending = false, error = UiText.of(e)) }
            }
        }
    }

    /** After confirming the email on the website, the guest comes back: read the account again. */
    fun refreshAccount() {
        viewModelScope.launch { runCatching { auth.refreshSession() } }
    }

    /** Photos first (storage does not cascade), then the account; ads and favorites go with it. */
    fun deleteAccount() {
        val user = auth.currentUser ?: return
        if (_deleting.value.busy) return
        _deleting.value = DeleteAccountState(busy = true)
        viewModelScope.launch {
            try {
                val photos = listings.mine(user.id).flatMap { it.images }
                posts.deletePhotos(user.id, photos)
                auth.deleteAccount()
                _deleting.value = DeleteAccountState(done = true)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _deleting.value = DeleteAccountState(error = UiText.Res(com.placerambo.app.R.string.error))
            }
        }
    }
}
