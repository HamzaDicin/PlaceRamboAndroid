package com.placerambo.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.placerambo.app.R
import com.placerambo.app.data.repo.AuthException
import com.placerambo.app.data.repo.AuthProblem

/** A message for the screen: a string resource, or text from the server as the website shows it. */
sealed interface UiText {
    data class Res(@StringRes val id: Int, val args: List<String> = emptyList()) : UiText
    data class Raw(val text: String) : UiText

    companion object {
        /** Auth errors with the website's wording; other server messages are shown as they come (website: err.message). */
        fun of(e: Throwable): UiText = when ((e as? AuthException)?.problem) {
            AuthProblem.WrongCredentials -> Res(R.string.authError)
            AuthProblem.EmailTaken -> Res(R.string.emailTaken)
            AuthProblem.WeakPassword -> Res(R.string.passwordHint)
            AuthProblem.InvalidEmail -> Res(R.string.emailInvalid)
            AuthProblem.TooManyEmails -> Res(R.string.tooManyEmails)
            AuthProblem.GuestDisabled -> Res(R.string.guestDisabled)
            AuthProblem.GuestLimit -> Res(R.string.guestLimit)
            AuthProblem.Network, null -> Res(R.string.error)
            AuthProblem.Other -> e.message?.takeIf { it.isNotBlank() && it.length < 200 }?.let(::Raw) ?: Res(R.string.error)
        }
    }
}

@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Res -> if (args.isEmpty()) stringResource(id) else stringResource(id, *args.toTypedArray())
    is UiText.Raw -> text
}

/** Field errors with the website's texts (the website shows "Champ obligatoire" for a bad phone too). */
fun com.placerambo.app.domain.AuthRules.Problem.toUiText(): UiText = UiText.Res(
    when (this) {
        com.placerambo.app.domain.AuthRules.Problem.InvalidEmail -> R.string.emailInvalid
        com.placerambo.app.domain.AuthRules.Problem.PasswordTooShort -> R.string.passwordHint
        com.placerambo.app.domain.AuthRules.Problem.PasswordMismatch -> R.string.passwordMismatch
        else -> R.string.required
    },
)
