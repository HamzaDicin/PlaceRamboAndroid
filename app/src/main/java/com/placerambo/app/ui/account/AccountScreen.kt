package com.placerambo.app.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.placerambo.app.R
import com.placerambo.app.data.model.AppUser
import com.placerambo.app.data.model.Listing
import com.placerambo.app.data.repo.AuthState
import com.placerambo.app.domain.Format
import com.placerambo.app.ui.components.EmptyState
import com.placerambo.app.ui.components.ErrorState
import com.placerambo.app.ui.components.ListingImage
import com.placerambo.app.ui.components.LogoTopBar
import com.placerambo.app.ui.components.SignInPrompt
import com.placerambo.app.ui.components.priceText
import com.placerambo.app.ui.components.relativeTime
import com.placerambo.app.ui.theme.Amber
import com.placerambo.app.ui.theme.AmberSoft
import com.placerambo.app.ui.theme.Green
import com.placerambo.app.ui.theme.GreenSoft
import com.placerambo.app.ui.theme.Ink
import com.placerambo.app.ui.theme.RedAA
import com.placerambo.app.ui.theme.RedSoft

data class AccountActions(
    val onSignIn: () -> Unit,
    val onSignUp: () -> Unit,
    val onListing: (String) -> Unit,
    val onEdit: ((String) -> Unit)?,
    val onPost: () -> Unit,
    val onSettings: () -> Unit,
)

@Composable
fun AccountDestination(actions: AccountActions, vm: AccountViewModel = hiltViewModel()) {
    val auth by vm.authState.collectAsStateWithLifecycle()
    val ads by vm.ads.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val texts = mapOf(
        AccountEvent.Deleted to stringResource(R.string.deleted),
        AccountEvent.LoggedOut to stringResource(R.string.loggedOut),
        AccountEvent.Saved to stringResource(R.string.saved),
        AccountEvent.Error to stringResource(R.string.error),
    )
    LaunchedEffect(vm) { vm.events.collect { snackbar.showSnackbar(texts.getValue(it)) } }
    AccountScreen(
        auth = auth, ads = ads, snackbar = snackbar, actions = actions,
        onRetry = vm::loadAds, onStatus = vm::setStatus, onDelete = vm::delete, onSignOut = vm::signOut,
    )
}

@Composable
fun AccountScreen(
    auth: AuthState,
    ads: MyAdsState,
    snackbar: SnackbarHostState,
    actions: AccountActions,
    onRetry: () -> Unit,
    onStatus: (Listing, String) -> Unit,
    onDelete: (Listing) -> Unit,
    onSignOut: () -> Unit,
    profileContent: @Composable () -> Unit = { ProfileDestination() },
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = { LogoTopBar(onSettings = actions.onSettings) }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (auth) {
                AuthState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                AuthState.SignedOut -> SignInPrompt(
                    stringResource(R.string.account), stringResource(R.string.loginToPost),
                    stringResource(R.string.signIn), stringResource(R.string.signUp), actions.onSignIn, actions.onSignUp,
                    Modifier.align(Alignment.Center),
                )
                is AuthState.SignedIn -> Column(Modifier.fillMaxSize()) {
                    Header(auth.user, onSignOut = { if (auth.user.isGuest) confirmSignOut = true else onSignOut() })
                    PrimaryTabRow(selectedTabIndex = tab) {
                        Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.myListings)) })
                        Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.profile)) })
                    }
                    if (tab == 0) MyAds(auth.user, ads, actions, onRetry, onStatus, onDelete) else profileContent()
                }
            }
        }
    }
    if (confirmSignOut) {
        // Guests lose access to their ads when they sign out, so ask first (website: logout()).
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            text = { Text(stringResource(R.string.guestLogoutConfirm)) },
            confirmButton = { TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text(stringResource(R.string.logout)) } },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Header(user: AppUser, onSignOut: () -> Unit) {
    val guest = stringResource(R.string.guest)
    val name = user.fullName.ifBlank { if (user.isGuest) guest else user.email.orEmpty() }
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(48.dp).background(RedSoft, CircleShape), contentAlignment = Alignment.Center) {
            Text(Format.initials(name.ifBlank { guest }), color = RedAA, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                user.email ?: if (user.isGuest) guest else "", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        // With large text the label would squeeze the name: keep the icon, with the label read aloud.
        if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f) {
            androidx.compose.material3.IconButton(onClick = onSignOut) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = stringResource(R.string.logout))
            }
        } else {
            OutlinedButton(onClick = onSignOut, contentPadding = PaddingValues(horizontal = 12.dp)) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.logout), maxLines = 1)
            }
        }
    }
}

@Composable
private fun MyAds(
    user: AppUser,
    state: MyAdsState,
    actions: AccountActions,
    onRetry: () -> Unit,
    onStatus: (Listing, String) -> Unit,
    onDelete: (Listing) -> Unit,
) {
    var toDelete by remember { mutableStateOf<Listing?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        if (user.isGuest) item(key = "guest") { Note(stringResource(R.string.guestAccountNote)) }
        item(key = "head") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.myListings), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Button(onClick = actions.onPost, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.postAd))
                }
            }
        }
        when {
            state.loading -> item(key = "loading") { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            state.error -> item(key = "error") { ErrorState(onRetry) }
            state.items.isEmpty() -> item(key = "empty") { EmptyState(stringResource(R.string.myListings), stringResource(R.string.emptyListings), onPost = actions.onPost) }
            else -> items(state.items, key = { it.id }) { x ->
                MyAdRow(x, state, actions, busy = x.id in state.busy, onStatus = onStatus, onDelete = { toDelete = x })
            }
        }
    }
    toDelete?.let { x ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            text = { Text(stringResource(R.string.deleteConfirm)) },
            confirmButton = {
                TextButton(onClick = { toDelete = null; onDelete(x) }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
fun Note(text: String) {
    Row(
        Modifier.fillMaxWidth().background(AmberSoft, RoundedCornerShape(12.dp)).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = Amber, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Ink)
    }
}

@Composable
private fun MyAdRow(
    x: Listing,
    state: MyAdsState,
    actions: AccountActions,
    busy: Boolean,
    onStatus: (Listing, String) -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { actions.onListing(x.id) }.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ListingImage(x.images.firstOrNull(), x.category, contentDescription = null, modifier = Modifier.size(84.dp).clip(RoundedCornerShape(10.dp)), decodeWidth = 84.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(x.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(priceText(x), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = RedAA)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ModerationTag(x, state)
                    if (!x.isRejected) StatusTag(x.status)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(" ${Format.number(x.views.toLong())}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(relativeTime(x.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (x.isRejected && !x.moderationNote.isNullOrBlank()) {
                    Text(x.moderationNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        FlowRow(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (actions.onEdit != null && x.status != "removed") {
                OutlinedButton(onClick = { actions.onEdit(x.id) }, enabled = !busy) { Text(stringResource(R.string.edit)) }
            }
            when (x.status) {
                "active" -> {
                    OutlinedButton(onClick = { onStatus(x, "sold") }, enabled = !busy) { Text(stringResource(R.string.markSold)) }
                    OutlinedButton(onClick = { onStatus(x, "paused") }, enabled = !busy) { Text(stringResource(R.string.pauseAd)) }
                }
                "sold" -> OutlinedButton(onClick = { onStatus(x, "active") }, enabled = !busy) { Text(stringResource(R.string.markActive)) }
                "paused" -> OutlinedButton(onClick = { onStatus(x, "active") }, enabled = !busy) { Text(stringResource(R.string.resumeAd)) }
            }
            OutlinedButton(
                onClick = onDelete, enabled = !busy,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.delete))
            }
        }
    }
}

/** Shown to the owner only (website: modTag()). */
@Composable
private fun ModerationTag(x: Listing, state: MyAdsState) {
    when {
        x.isRejected -> Tag(stringResource(R.string.modRejected), RedSoft, RedAA)
        x.isWaitingForReview(state.settings) -> Tag(stringResource(R.string.modPending), AmberSoft, Amber)
    }
}

@Composable
private fun StatusTag(status: String) {
    when (status) {
        "sold" -> Tag(stringResource(R.string.statusSold), Ink, Color.White)
        "paused" -> Tag(stringResource(R.string.statusPaused), MaterialTheme.colorScheme.surfaceContainerHigh, Ink)
        "active" -> Tag(stringResource(R.string.statusActive), GreenSoft, Green)
    }
}

@Composable
private fun Tag(text: String, bg: Color, fg: Color) {
    Text(
        text, color = fg, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.background(bg, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}
