package com.placerambo.app.ui.auth

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.placerambo.app.R
import com.placerambo.app.ui.components.BackTopBar
import com.placerambo.app.ui.components.BusyButton
import com.placerambo.app.ui.components.FormField
import com.placerambo.app.ui.components.FormMessage

@Composable
fun AuthDestination(onBack: () -> Unit, onDone: () -> Unit, vm: AuthViewModel = hiltViewModel()) {
    val form by vm.form.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val welcome = form.welcome?.let { stringResource(R.string.welcome, it) }
    LaunchedEffect(welcome) {
        if (welcome != null) {
            Toast.makeText(context, welcome, Toast.LENGTH_SHORT).show()
            onDone()
        }
    }
    AuthScreen(
        form = form, onBack = onBack,
        onEmail = vm::setEmail, onPassword = vm::setPassword, onName = vm::setName, onPhone = vm::setPhone,
        onSubmit = vm::submit, onForgot = vm::forgotPassword, onSwitch = vm::switchMode,
    )
}

/** Sign in / create an account (website: authModal). */
@Composable
fun AuthScreen(
    form: AuthForm,
    onBack: () -> Unit,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onName: (String) -> Unit,
    onPhone: (String) -> Unit,
    onSubmit: () -> Unit,
    onForgot: () -> Unit,
    onSwitch: () -> Unit,
) {
    val title = stringResource(if (form.signUp) R.string.signUp else R.string.signIn)
    Scaffold(topBar = { BackTopBar(title, onBack) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (form.signUp) {
                FormField(form.name, onName, stringResource(R.string.fullName), error = form.nameError)
                FormField(form.phone, onPhone, stringResource(R.string.phone), error = form.phoneError, keyboardType = KeyboardType.Phone)
            }
            FormField(form.email, onEmail, stringResource(R.string.email), error = form.emailError, keyboardType = KeyboardType.Email)
            FormField(
                form.password, onPassword, stringResource(R.string.password), error = form.passwordError,
                hint = stringResource(R.string.passwordHint), password = true, imeAction = ImeAction.Go, onDone = onSubmit,
            )
            FormMessage(form.error, form.info)
            BusyButton(title, form.busy, onSubmit)
            if (!form.signUp) {
                TextButton(onClick = onForgot, enabled = !form.busy, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(R.string.forgotPassword))
                }
            }
            Row(Modifier.align(Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(if (form.signUp) R.string.haveAccount else R.string.noAccount), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onSwitch) { Text(stringResource(if (form.signUp) R.string.signIn else R.string.signUp)) }
            }
        }
    }
}
