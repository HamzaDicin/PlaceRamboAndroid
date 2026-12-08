package com.placerambo.app.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.placerambo.app.R
import com.placerambo.app.data.model.AppUser
import com.placerambo.app.data.repo.AuthState
import com.placerambo.app.domain.Catalog
import com.placerambo.app.ui.components.BusyButton
import com.placerambo.app.ui.components.FormField
import com.placerambo.app.ui.components.FormMessage
import com.placerambo.app.ui.components.UiText
import com.placerambo.app.ui.components.cityName

@Composable
fun ProfileDestination(vm: ProfileViewModel = hiltViewModel()) {
    val auth by vm.authState.collectAsStateWithLifecycle()
    val user = (auth as? AuthState.SignedIn)?.user ?: return
    val profile by vm.profile.collectAsStateWithLifecycle()
    val password by vm.password.collectAsStateWithLifecycle()
    val upgrade by vm.upgrade.collectAsStateWithLifecycle()
    val deleting by vm.deleting.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val deletedText = stringResource(R.string.accountDeleted)
    androidx.compose.runtime.LaunchedEffect(deleting.done) {
        if (deleting.done) android.widget.Toast.makeText(context, deletedText, android.widget.Toast.LENGTH_LONG).show()
    }
    // A guest who confirmed their email in the browser comes back here: read the account again.
    LifecycleResumeEffect(user.pendingEmail) {
        if (user.isGuest && user.pendingEmail != null) vm.refreshAccount()
        onPauseOrDispose { }
    }
    ProfileSection(
        user, profile, password, upgrade,
        onName = vm::setName, onPhone = vm::setPhone, onCity = vm::setCity, onSave = vm::saveProfile,
        onNewPassword = vm::setNewPassword, onConfirm = vm::setConfirm, onSavePassword = vm::savePassword,
        onUpgradeEmail = vm::setUpgradeEmail, onSendUpgrade = vm::sendUpgrade,
        deleting = deleting, onDeleteAccount = vm::deleteAccount,
    )
}

@Composable
fun ProfileSection(
    user: AppUser,
    profile: ProfileForm,
    password: PasswordForm,
    upgrade: UpgradeForm,
    onName: (String) -> Unit,
    onPhone: (String) -> Unit,
    onCity: (String?) -> Unit,
    onSave: () -> Unit,
    onNewPassword: (String) -> Unit,
    onConfirm: (String) -> Unit,
    onSavePassword: () -> Unit,
    onUpgradeEmail: (String) -> Unit,
    onSendUpgrade: () -> Unit,
    deleting: DeleteAccountState = DeleteAccountState(),
    onDeleteAccount: () -> Unit = {},
) {
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (user.isGuest) Upgrade(user, upgrade, onUpgradeEmail, onSendUpgrade)

        Section(stringResource(R.string.profile)) {
            FormField(profile.name, onName, stringResource(R.string.fullName), error = profile.nameError)
            FormField(profile.phone, onPhone, stringResource(R.string.phone), error = profile.phoneError, keyboardType = KeyboardType.Phone)
            CityPicker(profile.city, onCity)
            if (!user.email.isNullOrBlank()) {
                FormField(user.email, {}, stringResource(R.string.email), enabled = false)
            }
            FormMessage(profile.error, if (profile.saved) UiText.Res(R.string.saved) else null)
            BusyButton(stringResource(R.string.save), profile.saving, onSave)
        }

        if (!user.isGuest) {
            Section(stringResource(R.string.changePassword)) {
                FormField(password.password, onNewPassword, stringResource(R.string.newPasswordLabel), hint = stringResource(R.string.passwordHint), password = true)
                FormField(password.confirm, onConfirm, stringResource(R.string.confirmPassword), password = true, imeAction = ImeAction.Done, onDone = onSavePassword)
                FormMessage(password.error, if (password.done) UiText.Res(R.string.passwordUpdated) else null)
                BusyButton(stringResource(R.string.savePassword), password.saving, onSavePassword)
            }
        }

        DeleteAccount(deleting, onDeleteAccount)
    }
}

/** Google Play requires account deletion in the app. Asks once more before anything is removed. */
@Composable
private fun DeleteAccount(state: DeleteAccountState, onDelete: () -> Unit) {
    var confirm by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    Section(stringResource(R.string.deleteAccount)) {
        Text(stringResource(R.string.deleteAccountText), style = MaterialTheme.typography.bodyMedium)
        FormMessage(state.error, null)
        androidx.compose.material3.OutlinedButton(
            onClick = { confirm = true }, enabled = !state.busy, modifier = Modifier.fillMaxWidth(),
            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            if (state.busy) androidx.compose.material3.CircularProgressIndicator(Modifier.padding(end = 8.dp).size(18.dp), strokeWidth = 2.dp)
            Text(stringResource(R.string.deleteAccount))
        }
    }
    if (confirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirm = false },
            text = { Text(stringResource(R.string.deleteAccountConfirm)) },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = { confirm = false; onDelete() },
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.deleteAccount)) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Guest → account: add an email to the same user, so the ads are kept. */
@Composable
private fun Upgrade(user: AppUser, form: UpgradeForm, onEmail: (String) -> Unit, onSend: () -> Unit) {
    Section(stringResource(R.string.upgradeTitle)) {
        if (user.pendingEmail != null) {
            Note(stringResource(R.string.pendingEmail, user.pendingEmail))
        } else {
            Text(stringResource(R.string.upgradeText), style = MaterialTheme.typography.bodyMedium)
            FormField(form.email, onEmail, stringResource(R.string.email), error = form.error, keyboardType = KeyboardType.Email, imeAction = ImeAction.Send, onDone = onSend)
            BusyButton(stringResource(R.string.upgradeSend), form.sending, onSend)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = CardDefaults.outlinedCardBorder()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CityPicker(city: String?, onCity: (String?) -> Unit, label: String = stringResource(R.string.city), allowNone: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = city?.let { cityName(it) }.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.exposedDropdownSize()) {
            if (allowNone) DropdownMenuItem(text = { Text("—") }, onClick = { onCity(null); open = false })
            Catalog.cities.forEach { c -> DropdownMenuItem(text = { Text(cityName(c)) }, onClick = { onCity(c); open = false }) }
        }
    }
}
