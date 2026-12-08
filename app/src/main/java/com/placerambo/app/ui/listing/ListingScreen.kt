package com.placerambo.app.ui.listing

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.placerambo.app.R
import com.placerambo.app.core.AppConfig
import com.placerambo.app.data.model.Listing
import com.placerambo.app.domain.Catalog
import com.placerambo.app.domain.Format
import com.placerambo.app.domain.Limits
import com.placerambo.app.ui.components.BackTopBar
import com.placerambo.app.ui.components.EmptyState
import com.placerambo.app.ui.components.ErrorState
import com.placerambo.app.ui.components.Labels
import com.placerambo.app.ui.components.ListingCard
import com.placerambo.app.ui.components.Skeleton
import com.placerambo.app.ui.components.attributeValue
import com.placerambo.app.ui.components.categoryName
import com.placerambo.app.ui.components.dateText
import com.placerambo.app.ui.components.placeText
import com.placerambo.app.ui.components.priceText
import com.placerambo.app.ui.theme.Ink
import com.placerambo.app.ui.theme.RedAA
import com.placerambo.app.ui.theme.RedSoft
import com.placerambo.app.ui.theme.WhatsApp

data class ListingActions(
    val onBack: () -> Unit,
    val onListing: (String) -> Unit,
    val onCategory: (String) -> Unit,
    val onLogin: () -> Unit,
)

@Composable
fun ListingDestination(actions: ListingActions, vm: ListingViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val isFav by vm.isFavorite.collectAsStateWithLifecycle()
    val reporting by vm.reporting.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val texts = mapOf(
        ListingEvent.AddedFav to stringResource(R.string.addedFav),
        ListingEvent.RemovedFav to stringResource(R.string.removedFav),
        ListingEvent.LoginForFav to stringResource(R.string.loginForFav),
        ListingEvent.ReportSent to stringResource(R.string.reportSent),
        ListingEvent.Error to stringResource(R.string.error),
        ListingEvent.LinkCopied to stringResource(R.string.linkCopied),
    )
    val loginLabel = stringResource(R.string.signIn)
    LaunchedEffect(vm) {
        vm.events.collect { e ->
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(texts.getValue(e), actionLabel = if (e == ListingEvent.LoginForFav) loginLabel else null)
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) actions.onLogin()
        }
    }
    ListingScreen(
        state = state,
        isFavorite = isFav,
        reporting = reporting,
        snackbar = snackbar,
        actions = actions,
        onRetry = vm::retry,
        onFavorite = vm::toggleFavorite,
        onReport = vm::report,
        onLinkCopied = vm::linkCopied,
    )
}

@Composable
fun ListingScreen(
    state: ListingUiState,
    isFavorite: Boolean,
    reporting: Boolean,
    snackbar: SnackbarHostState,
    actions: ListingActions,
    onRetry: () -> Unit,
    onFavorite: () -> Unit,
    onReport: (String, () -> Unit) -> Unit,
    onLinkCopied: () -> Unit,
) {
    val context = LocalContext.current
    val ready = state as? ListingUiState.Ready
    val x = ready?.listing
    var viewer by rememberSaveable { mutableStateOf<Int?>(null) }
    var showReport by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BackTopBar(
                title = x?.let { categoryName(it.category) }.orEmpty(),
                onBack = actions.onBack,
                actions = {
                    if (x != null) {
                        val shareLabel = stringResource(R.string.share)
                        IconButton(onClick = { share(context, x, shareLabel) }) { Icon(Icons.Outlined.Share, contentDescription = shareLabel) }
                        FavoriteButton(isFavorite, onFavorite)
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { if (x != null && x.canContact) ContactBar(x) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                ListingUiState.Loading -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Skeleton(Modifier.fillMaxWidth().aspectRatio(4f / 3f))
                    Skeleton(Modifier.fillMaxWidth(0.7f).height(28.dp))
                    Skeleton(Modifier.fillMaxWidth(0.4f).height(28.dp))
                }
                ListingUiState.Error -> ErrorState(onRetry, Modifier.align(Alignment.Center))
                ListingUiState.NotFound -> EmptyState(stringResource(R.string.notFound), null, Modifier.align(Alignment.Center))
                is ListingUiState.Ready -> Details(
                    x = state.listing,
                    similar = state.similar,
                    isFavorite = isFavorite,
                    actions = actions,
                    onOpenPhoto = { viewer = it },
                    onFavorite = onFavorite,
                    onCopy = { copyLink(context, state.listing); onLinkCopied() },
                    onReport = { showReport = true },
                )
            }
        }
    }

    if (x != null) {
        viewer?.let { start -> PhotoViewer(x.images, start, x.category, x.title, onClose = { viewer = null }) }
        if (showReport) ReportDialog(reporting, onSend = { reason -> onReport(reason) { showReport = false } }, onDismiss = { showReport = false })
    }
}

/** Call and WhatsApp are shown only for ads still for sale with a phone number, like the website. */
private val Listing.canContact get() = !isSold && !contactPhone.isNullOrBlank()

@Composable
private fun FavoriteButton(isFavorite: Boolean, onFavorite: () -> Unit) {
    IconButton(onClick = onFavorite) {
        Icon(
            if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = stringResource(if (isFavorite) R.string.fav_remove else R.string.fav_add),
            tint = if (isFavorite) RedAA else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun Details(
    x: Listing,
    similar: List<Listing>,
    isFavorite: Boolean,
    actions: ListingActions,
    onOpenPhoto: (Int) -> Unit,
    onFavorite: () -> Unit,
    onCopy: () -> Unit,
    onReport: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Gallery(x.images, x.category, x.title, onOpen = onOpenPhoto)
        if (x.isSold) {
            Text(
                stringResource(R.string.sold).uppercase(),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth().background(Ink).padding(vertical = 10.dp, horizontal = 16.dp),
            )
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Header(x)
            Specs(x)
            if (x.description.isNotBlank()) {
                Block(stringResource(R.string.description)) { Text(x.description, style = MaterialTheme.typography.bodyLarge) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallAction(Icons.Outlined.Link, stringResource(R.string.copyLink), onCopy)
                SmallAction(if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, stringResource(R.string.favorites), onFavorite)
                SmallAction(Icons.Outlined.Flag, stringResource(R.string.report), onReport)
            }
            SellerCard(x)
        }
        Text(
            stringResource(R.string.similar), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
        )
        if (similar.isEmpty()) {
            Text(stringResource(R.string.noResults), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
        } else {
            LazyRow(contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(similar, key = { it.id }) { s -> ListingCard(s, onClick = { actions.onListing(s.id) }, modifier = Modifier.width(188.dp)) }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Header(x: Listing) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (x.isSold) Tag(stringResource(R.string.sold), Ink, Color.White)
            Tag(stringResource(Labels.deal(x.dealType)), RedSoft, RedAA)
            if (x.negotiable) Tag(stringResource(R.string.negotiable), MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)
        }
        Text(x.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        Text(priceText(x), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = RedAA)
        Meta(Icons.Outlined.Place, placeText(x))
        Meta(Icons.Outlined.AccessTime, stringResource(R.string.postedOn, dateText(x.createdAt)))
        Meta(Icons.Outlined.Visibility, stringResource(R.string.views, Format.number(x.views.toLong())))
    }
}

@Composable
private fun Tag(text: String, bg: Color, fg: Color) {
    Text(
        text, color = fg, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.background(bg, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun Meta(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Block(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        content()
    }
}

/** Condition, the category's attributes and the place (website: specs). */
@Composable
private fun Specs(x: Listing) {
    val rows = buildList {
        x.condition?.let { c -> Labels.condition(c)?.let { add(stringResource(R.string.condition) to stringResource(it)) } }
        Catalog.category(x.category).attrs.forEach { key ->
            val raw = x.attribute(key) ?: return@forEach
            val label = Labels.attribute(key) ?: return@forEach
            add(stringResource(label) to attributeValue(key, raw))
        }
        add(stringResource(R.string.city) to placeText(x))
    }
    Block(stringResource(R.string.details)) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            rows.forEachIndexed { i, (k, v) ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(k, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SmallAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun SellerCard(x: Listing) {
    val name = x.seller?.fullName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.privateSeller)
    var reveal by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(48.dp).background(RedSoft, CircleShape), contentAlignment = Alignment.Center) {
                    Text(Format.initials(name), color = RedAA, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (x.seller?.isVerified == true) {
                            Icon(Icons.Filled.Verified, contentDescription = stringResource(R.string.verified), tint = RedAA, modifier = Modifier.size(18.dp))
                        }
                    }
                    x.seller?.createdAt?.let {
                        Text(
                            stringResource(R.string.memberSince, dateText(it, withDay = false)),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (x.canContact) {
                if (!reveal) {
                    OutlinedButton(onClick = { reveal = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Call, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.showNumber))
                    }
                } else {
                    OutlinedButton(onClick = { dial(context, x) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Call, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        // Phone numbers stay left-to-right in Arabic.
                        Text(Format.ltr("+${AppConfig.PHONE_PREFIX} ${x.contactPhone}"))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = RedAA, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.safetyTip), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ContactBar(x: Listing) {
    val context = LocalContext.current
    Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { dial(context, x) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Call, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.callBtn))
            }
            if (x.whatsapp) {
                Button(
                    onClick = { open(context, Format.whatsAppUrl(x.contactPhone, x.title)) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsApp, contentColor = Color.White),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.whatsappBtn))
                }
            }
        }
    }
}

@Composable
private fun ReportDialog(sending: Boolean, onSend: (String) -> Unit, onDismiss: () -> Unit) {
    var reason by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.report)) },
        text = {
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it.take(Limits.REPORT_MAX) },
                label = { Text(stringResource(R.string.reportReason)) },
                minLines = 3,
                supportingText = { Text("${reason.length} / ${Limits.REPORT_MAX}") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { onSend(reason) }, enabled = reason.isNotBlank() && !sending) { Text(stringResource(R.string.reportSend)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun dial(context: Context, x: Listing) =
    startSafely(context, Intent(Intent.ACTION_DIAL, Format.telUri(x.contactPhone).toUri()))

private fun open(context: Context, url: String) =
    startSafely(context, Intent(Intent.ACTION_VIEW, url.toUri()))

private fun share(context: Context, x: Listing, chooserTitle: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, x.title)
        putExtra(Intent.EXTRA_TEXT, "${x.title} — PlaceRambo\n${AppConfig.listingShareUrl(x.id)}")
    }
    startSafely(context, Intent.createChooser(send, chooserTitle))
}

private fun copyLink(context: Context, x: Listing) {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText("PlaceRambo", AppConfig.listingShareUrl(x.id)))
}

private fun startSafely(context: Context, intent: Intent) {
    try { context.startActivity(intent) } catch (_: android.content.ActivityNotFoundException) { }
}
