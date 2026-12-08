package com.placerambo.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.placerambo.app.BuildConfig
import com.placerambo.app.R
import com.placerambo.app.domain.Format
import com.placerambo.app.core.AppConfig
import com.placerambo.app.core.AppLanguage
import com.placerambo.app.core.LanguageManager
import com.placerambo.app.ui.components.BackTopBar

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val current = remember { LanguageManager.current(context) }
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxSize()) {
        BackTopBar(stringResource(R.string.settings), onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            SectionTitle(stringResource(R.string.language))
            Column(Modifier.selectableGroup()) {
                AppLanguage.entries.forEach { lang ->
                    val name = remember(lang) { LanguageManager.nativeName(context, lang) }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .selectable(selected = lang == current, role = Role.RadioButton) {
                                if (lang != current) LanguageManager.set(lang)
                            }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = lang == current, onClick = null)
                        Text(name, Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionTitle(stringResource(R.string.about))
            Text(
                stringResource(R.string.footerAbout),
                Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            LinkRow(stringResource(R.string.footerHow)) { uri.openUri(AppConfig.WEBSITE_URL) }
            // Shown once the policy is published (privacy.url in local.properties / PRIVACY_POLICY_URL in CI).
            if (BuildConfig.PRIVACY_POLICY_URL.isNotBlank()) {
                LinkRow(stringResource(R.string.privacy_policy)) { uri.openUri(BuildConfig.PRIVACY_POLICY_URL) }
            }
            Text(
                stringResource(R.string.app_version, Format.ltr(BuildConfig.VERSION_NAME)), // version stays left-to-right in Arabic
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun LinkRow(text: String, onClick: () -> Unit) {
    Text(
        text,
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = false, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        style = MaterialTheme.typography.bodyLarge,
    )
}
