package com.placerambo.app.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.placerambo.app.R
import com.placerambo.app.ui.components.BusyButton
import com.placerambo.app.ui.components.FormField
import com.placerambo.app.ui.components.FormMessage
import com.placerambo.app.ui.components.UiText
import com.placerambo.app.ui.theme.Green
import com.placerambo.app.ui.theme.GreenSoft
import com.placerambo.app.ui.theme.RedAA
import com.placerambo.app.ui.theme.RedSoft

@Composable
fun AuthLinkDestination(onHome: () -> Unit, onPost: () -> Unit, vm: AuthLinkViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    AuthLinkScreen(state, onHome, onPost, vm::setPassword, vm::savePassword, vm::setEmail, vm::resend, vm::verify)
}

/** The app's copy of confirm.html: same steps, same texts (cf_* strings). */
@Composable
fun AuthLinkScreen(
    state: LinkState,
    onHome: () -> Unit,
    onPost: () -> Unit,
    onPassword: (String) -> Unit,
    onSavePassword: () -> Unit,
    onEmail: (String) -> Unit,
    onResend: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Image(painterResource(R.drawable.logo), contentDescription = stringResource(R.string.app_name), modifier = Modifier.height(36.dp))
        when (state) {
            LinkState.Checking -> {
                CircularProgressIndicator()
                Title(stringResource(R.string.cf_checking))
            }
            is LinkState.Done -> {
                Badge(Icons.Outlined.Check, ok = true)
                Title(stringResource(state.title))
                Body(stringResource(state.text))
                Button(onClick = onHome, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.home)) }
                OutlinedButton(onClick = onPost, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.cf_postAd)) }
            }
            is LinkState.ChoosePassword -> {
                Badge(Icons.Outlined.Check, ok = true)
                Title(stringResource(state.title))
                FormField(
                    state.password, onPassword, stringResource(R.string.cf_password), hint = stringResource(R.string.cf_passHint),
                    error = state.error, password = true, imeAction = ImeAction.Done, onDone = onSavePassword,
                )
                BusyButton(stringResource(R.string.cf_savePass), state.saving, onSavePassword)
            }
            is LinkState.Expired -> {
                Badge(Icons.Outlined.ErrorOutline, ok = false)
                Title(stringResource(R.string.cf_expired))
                Body(stringResource(R.string.cf_expiredP))
                if (state.canResend && !state.sent) {
                    FormField(state.email, onEmail, stringResource(R.string.cf_email), keyboardType = KeyboardType.Email, imeAction = ImeAction.Send, onDone = onResend)
                    FormMessage(state.message.takeIf { !state.sent }, null)
                    BusyButton(stringResource(R.string.cf_resend), state.sending, onResend)
                } else if (state.sent) {
                    FormMessage(null, UiText.Res(R.string.cf_resent))
                } else {
                    Body(stringResource(R.string.cf_resetHint))
                }
                OutlinedButton(onClick = onHome, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.home)) }
            }
            LinkState.Offline -> {
                Badge(Icons.Outlined.ErrorOutline, ok = false)
                Title(stringResource(R.string.cf_offline))
                Body(stringResource(R.string.cf_offlineP))
                Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.retry)) }
            }
        }
    }
}

@Composable
private fun Badge(icon: ImageVector, ok: Boolean) {
    Box(Modifier.size(64.dp).background(if (ok) GreenSoft else RedSoft, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = if (ok) Green else RedAA, modifier = Modifier.size(34.dp))
    }
}

@Composable
private fun Title(text: String) = Text(
    text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
    modifier = Modifier.semantics { heading() },
)

@Composable
private fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
