package com.placerambo.app.ui.post

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.placerambo.app.BuildConfig
import com.placerambo.app.R
import com.placerambo.app.core.AppConfig
import com.placerambo.app.data.model.Listing
import com.placerambo.app.domain.Catalog
import com.placerambo.app.domain.DraftField
import com.placerambo.app.domain.DraftPhoto
import com.placerambo.app.domain.Limits
import com.placerambo.app.domain.PostDraft
import com.placerambo.app.ui.account.Note
import com.placerambo.app.ui.components.BackTopBar
import com.placerambo.app.ui.components.EmptyState
import com.placerambo.app.ui.components.ErrorState
import com.placerambo.app.ui.components.FormField
import com.placerambo.app.ui.components.Labels
import com.placerambo.app.ui.components.ListingCard
import com.placerambo.app.ui.components.ListingImage
import com.placerambo.app.ui.components.LogoTopBar
import com.placerambo.app.ui.components.OptionPicker
import com.placerambo.app.ui.components.UiText
import com.placerambo.app.ui.components.asString
import com.placerambo.app.ui.components.cityName
import com.placerambo.app.ui.theme.RedAA
import com.placerambo.app.ui.theme.RedSoft
import java.io.File
import kotlin.time.Clock

/** Where the post screen goes when it is done. */
data class PostActions(
    val onListing: (String) -> Unit,
    /** Leave the edit screen (back, or saved). */
    val onClose: () -> Unit,
    val onSignIn: () -> Unit,
    val onSignUp: () -> Unit,
    val onSettings: () -> Unit,
)

/** Photo picker and camera, kept outside [PostScreen] so the screen can be tested without them. */
data class PhotoSources(val pick: () -> Unit, val camera: () -> Unit)

@Composable
fun PostDestination(actions: PostActions, vm: PostViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(Limits.PHOTOS_MAX)) { vm.addPhotos(it) }
    // The camera file must survive the activity being recreated while the camera app is open.
    var cameraPath by rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        cameraPath?.let { p -> vm.cameraDone(File(p), cameraUri(context, File(p)), ok) }
        cameraPath = null
    }
    val sources = PhotoSources(
        pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        camera = {
            val f = vm.newCameraFile()
            cameraPath = f.path
            runCatching { camera.launch(cameraUri(context, f)) }.onFailure { cameraPath = null }
        },
    )

    val message = state.message?.asString()
    LaunchedEffect(message) { if (message != null) { vm.messageShown(); snackbar.showSnackbar(message) } }

    val published = stringResource(R.string.published)
    val review = stringResource(R.string.submittedForReview)
    val saved = stringResource(R.string.saved)
    LaunchedEffect(state.result) {
        val r = state.result ?: return@LaunchedEffect
        // Website: toast, then open the new ad.
        Toast.makeText(context, if (r.waiting) review else if (r.edited) saved else published, Toast.LENGTH_LONG).show()
        vm.resultShown()
        if (r.edited) actions.onClose() else actions.onListing(r.id)
    }

    BackHandler(enabled = state.canGoBack) { if (!vm.back()) actions.onClose() }

    PostScreen(
        state = state, snackbar = snackbar, actions = actions, photos = sources,
        onBack = { if (!vm.back()) actions.onClose() }, onGuest = vm::postAsGuest, onRetry = vm::retryLoad,
        onCategory = vm::pickCategory, onEdit = vm::edit, onNext = vm::next,
        onRemovePhoto = vm::removePhoto, onMainPhoto = vm::makeMain,
    )
}

private fun cameraUri(context: android.content.Context, file: File) =
    FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.files", file)

/** Back goes to the previous step instead of leaving. */
val PostUiState.canGoBack: Boolean
    get() = saving != null || (gate == Gate.Form && (draft.step > firstStep || guest))

val PostUiState.firstStep get() = if (editing) 2 else 1

@Composable
fun PostScreen(
    state: PostUiState,
    snackbar: SnackbarHostState,
    actions: PostActions,
    photos: PhotoSources,
    onBack: () -> Unit,
    onGuest: () -> Unit,
    onRetry: () -> Unit,
    onCategory: (String) -> Unit,
    onEdit: ((PostDraft) -> PostDraft) -> Unit,
    onNext: () -> Unit,
    onRemovePhoto: (DraftPhoto) -> Unit,
    onMainPhoto: (DraftPhoto) -> Unit,
) {
    val title = stringResource(if (state.editing) R.string.editTitle else R.string.postTitle)
    Scaffold(
        topBar = { if (state.editing) BackTopBar(title, onBack) else LogoTopBar(actions.onSettings) },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { if (state.gate == Gate.Form) StepButtons(state, onBack, onNext) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state.gate) {
                Gate.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                Gate.ChooseGuest -> GuestChoice(onGuest, actions.onSignIn, actions.onSignUp, Modifier.align(Alignment.Center))
                Gate.Banned -> Box(Modifier.padding(20.dp).align(Alignment.Center)) { Note(stringResource(R.string.bannedNotice)) }
                Gate.NotFound -> EmptyState(stringResource(R.string.notFound), null, Modifier.align(Alignment.Center))
                Gate.LoadError -> ErrorState(onRetry)
                Gate.Form -> Column(
                    Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!state.editing) Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                    Stepper(state.draft.step)
                    val d = state.draft
                    when (d.step) {
                        1 -> CategoryStep(d, state.errors, onCategory)
                        2 -> DetailsStep(d, state.errors, onEdit)
                        3 -> PhotosStep(d, state.preparing, photos, onRemovePhoto, onMainPhoto, onEdit)
                        else -> ContactStep(d, state.errors, state.guest, onEdit)
                    }
                }
            }
        }
    }
}

@Composable
private fun GuestChoice(onGuest: () -> Unit, onSignIn: () -> Unit, onSignUp: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.postTitle), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Button(onClick = onGuest, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.postAsGuest)) }
        Text(stringResource(R.string.guestIntro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Row(verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f))
            Text(stringResource(R.string.orAccount), Modifier.padding(horizontal = 10.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider(Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onSignIn) { Text(stringResource(R.string.signIn)) }
            OutlinedButton(onClick = onSignUp) { Text(stringResource(R.string.signUp)) }
        }
    }
}

private val stepNames = listOf(R.string.step1, R.string.step2, R.string.step3, R.string.step4)

/** Website: <ol class="stepper">. One description for screen readers: "Step 2 of 4: Details". */
@Composable
private fun Stepper(step: Int) {
    val current = stringResource(R.string.stepOf, step, PostDraft.STEPS, stringResource(stepNames[step - 1]))
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = current }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        stepNames.forEachIndexed { i, name ->
            val n = i + 1
            val (bg, fg) = when {
                n < step -> RedAA to Color.White
                n == step -> RedAA to Color.White
                else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(28.dp).background(bg, CircleShape), contentAlignment = Alignment.Center) {
                    if (n < step) Icon(Icons.Filled.Check, null, tint = fg, modifier = Modifier.size(16.dp))
                    else Text(n.toString(), color = fg, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    stringResource(name), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (n == step) FontWeight.Bold else FontWeight.Normal,
                    color = if (n == step) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StepButtons(state: PostUiState, onBack: () -> Unit, onNext: () -> Unit) {
    val last = state.draft.step == PostDraft.STEPS
    val label = when (val s = state.saving) {
        is Saving.Photos -> if (s.total > 0) stringResource(R.string.uploadingPhotos, s.done, s.total) else stringResource(R.string.publishing)
        Saving.Row -> stringResource(R.string.publishing)
        null -> stringResource(if (!last) R.string.next else if (state.editing) R.string.save else R.string.publish)
    }
    Surface(shadowElevation = 6.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // While saving, the progress text gets the whole width.
            val showPrev = state.draft.step > state.firstStep && state.saving == null
            if (showPrev) {
                // Back keeps its natural width (never cut, even with large text); Next takes the rest.
                OutlinedButton(onClick = onBack) { Text(stringResource(R.string.prev), maxLines = 1, softWrap = false) }
            }
            Button(onClick = onNext, enabled = state.saving == null && state.preparing == 0, modifier = Modifier.weight(1f)) {
                if (state.saving != null) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                    Spacer(Modifier.width(10.dp))
                }
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun Required(show: Boolean) {
    if (show) Text(stringResource(R.string.required), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}

private fun required(errors: Set<DraftField>, f: DraftField) = if (f in errors) UiText.Res(R.string.required) else null

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryStep(d: PostDraft, errors: Set<DraftField>, onCategory: (String) -> Unit) {
    Text(stringResource(R.string.chooseCategory), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Catalog.categories.chunked(3).forEach { line ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            line.forEach { c ->
                val on = c.slug == d.category
                Card(
                    onClick = { onCategory(c.slug) },
                    modifier = Modifier.weight(1f).semantics { selected = on },
                    colors = CardDefaults.cardColors(containerColor = if (on) RedSoft else MaterialTheme.colorScheme.surface),
                    border = if (on) androidx.compose.foundation.BorderStroke(2.dp, RedAA) else CardDefaults.outlinedCardBorder(),
                ) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(40.dp).background(RedSoft, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Labels.categoryIcon(c.slug), contentDescription = null, tint = RedAA)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(Labels.category(c.slug)), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    Required(DraftField.Category in errors)
}

@Composable
private fun DetailsStep(d: PostDraft, errors: Set<DraftField>, onEdit: ((PostDraft) -> PostDraft) -> Unit) {
    val c = d.categoryInfo ?: return
    Text(stringResource(Labels.category(c.slug)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    if (c.deals.size > 1) {
        Text(stringResource(R.string.dealType), style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            c.deals.forEachIndexed { i, deal ->
                SegmentedButton(
                    selected = d.deal == deal, onClick = { onEdit { it.pickDeal(deal) } },
                    shape = SegmentedButtonDefaults.itemShape(i, c.deals.size),
                ) { Text(stringResource(Labels.deal(deal))) }
            }
        }
    }
    FormField(
        d.title, { v -> onEdit { it.copy(title = v.take(Limits.TITLE_MAX)) } }, stringResource(R.string.f_title) + " *",
        error = required(errors, DraftField.Title), hint = stringResource(R.string.f_titleHint),
    )
    c.attrs.forEach { k -> AttributeField(k, d.attributes[k].orEmpty()) { v -> onEdit { it.setAttribute(k, v) } } }
    if (c.usesCondition) {
        OptionPicker(
            stringResource(R.string.f_condition), d.condition,
            listOf("" to "—") + Catalog.conditions.map { it to stringResource(Labels.condition(it)!!) },
            { v -> onEdit { it.copy(condition = v) } },
        )
    }
    FormField(
        d.description, { v -> onEdit { it.copy(description = v.take(Limits.DESCRIPTION_MAX)) } }, stringResource(R.string.f_description),
        hint = stringResource(R.string.f_descHint), singleLine = false, minLines = 4, imeAction = ImeAction.Default,
    )
    OptionPicker(stringResource(R.string.f_city) + " *", d.city, Catalog.cities.map { it to cityName(it) }, { v -> onEdit { it.copy(city = v) } })
    FormField(
        d.district, { v -> onEdit { it.copy(district = v.take(Limits.DISTRICT_MAX)) } }, stringResource(R.string.f_district),
        hint = stringResource(R.string.f_districtHint),
    )
}

@Composable
private fun AttributeField(key: String, value: String, onChange: (String) -> Unit) {
    val label = Labels.attribute(key)?.let { stringResource(it) } ?: key
    val options = Catalog.attributeOptions[key]
    if (options != null) {
        OptionPicker(label, value, listOf("" to "—") + options.map { it to (Labels.option(key, it)?.let { r -> stringResource(r) } ?: it) }, onChange)
    } else {
        val numeric = key in Catalog.numericAttributes
        FormField(
            value, { v -> onChange((if (numeric) v.filter(Char::isDigit) else v).take(PostDraft.ATTRIBUTE_MAX)) }, label,
            keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhotosStep(
    d: PostDraft,
    preparing: Int,
    sources: PhotoSources,
    onRemove: (DraftPhoto) -> Unit,
    onMain: (DraftPhoto) -> Unit,
    onEdit: ((PostDraft) -> PostDraft) -> Unit,
) {
    Text(stringResource(R.string.f_photos), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        d.photos.forEachIndexed { i, p -> PhotoTile(p, i == 0, d.category, onRemove, onMain) }
        repeat(preparing) {
            Box(Modifier.size(104.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(28.dp))
            }
        }
    }
    if (d.photos.size + preparing < Limits.PHOTOS_MAX) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = sources.pick, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.choosePhotos))
            }
            OutlinedButton(onClick = sources.camera, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.takePhoto))
            }
        }
    }
    Text(stringResource(R.string.f_photosHint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
    FormField(
        d.price, { v -> onEdit { it.copy(price = v.filter(Char::isDigit).take(PostDraft.PRICE_MAX_DIGITS)) } }, stringResource(R.string.f_price),
        keyboardType = KeyboardType.Number,
    )
    OptionPicker(
        stringResource(R.string.f_priceUnit), d.priceUnit,
        listOf("total" to stringResource(R.string.f_unitTotal), "month" to stringResource(R.string.f_unitMonth), "day" to stringResource(R.string.f_unitDay)),
        { v -> onEdit { it.copy(priceUnit = v) } },
    )
    CheckRow(stringResource(R.string.f_negotiable), d.negotiable) { v -> onEdit { it.copy(negotiable = v) } }
}

@Composable
private fun PhotoTile(p: DraftPhoto, main: Boolean, category: String, onRemove: (DraftPhoto) -> Unit, onMain: (DraftPhoto) -> Unit) {
    val url = when (p) { is DraftPhoto.Remote -> p.url; is DraftPhoto.Local -> "file://" + p.path }
    Box(Modifier.size(104.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))) {
        ListingImage(url, category, contentDescription = null, modifier = Modifier.fillMaxSize(), decodeWidth = 104.dp)
        if (main) {
            Text(
                stringResource(R.string.mainPhoto), color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp).background(RedAA, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        } else {
            IconButton(onClick = { onMain(p) }, modifier = Modifier.align(Alignment.BottomStart).size(40.dp)) {
                Icon(
                    Icons.Outlined.StarOutline, stringResource(R.string.makeMain), tint = Color.White,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(4.dp).size(16.dp),
                )
            }
        }
        IconButton(onClick = { onRemove(p) }, modifier = Modifier.align(Alignment.TopEnd).size(40.dp)) {
            Icon(
                Icons.Filled.Close, stringResource(R.string.removePhoto), tint = Color.White,
                modifier = Modifier.background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(4.dp).size(16.dp),
            )
        }
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox, onValueChange = onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ContactStep(d: PostDraft, errors: Set<DraftField>, asGuest: Boolean, onEdit: ((PostDraft) -> PostDraft) -> Unit) {
    Text(stringResource(R.string.contactSeller), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    if (asGuest) {
        Note(stringResource(R.string.guestNotice))
        FormField(d.guestName, { v -> onEdit { it.copy(guestName = v.take(Limits.NAME_MAX)) } }, stringResource(R.string.yourName))
    }
    FormField(
        d.phone, { v -> onEdit { it.copy(phone = v.take(Limits.PHONE_MAX)) } }, stringResource(R.string.f_phone) + " *",
        error = required(errors, DraftField.Phone), hint = stringResource(R.string.f_phoneHint), keyboardType = KeyboardType.Phone,
        prefix = "+${AppConfig.PHONE_PREFIX} ",
    )
    CheckRow(stringResource(R.string.f_whatsapp), d.whatsapp) { v -> onEdit { it.copy(whatsapp = v) } }
    Text(stringResource(R.string.details), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
    Box(Modifier.widthIn(max = 280.dp)) { ListingCard(preview(d), onClick = {}) }
}

/** How the ad will look in the lists (website: previewRow()). */
private fun preview(d: PostDraft) = Listing(
    id = "preview", userId = "", category = d.category, dealType = d.deal, title = d.title.ifBlank { "—" },
    price = d.price.toLongOrNull(), priceUnit = d.priceUnit, negotiable = d.negotiable, city = d.city, district = d.district.ifBlank { null },
    images = d.photos.map { when (it) { is DraftPhoto.Remote -> it.url; is DraftPhoto.Local -> "file://" + it.path } },
    createdAt = Clock.System.now().toString(),
)

