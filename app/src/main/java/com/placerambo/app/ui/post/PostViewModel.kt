package com.placerambo.app.ui.post

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.placerambo.app.R
import com.placerambo.app.data.photo.PhotoProcessor
import com.placerambo.app.data.repo.AuthRepository
import com.placerambo.app.data.repo.AuthState
import com.placerambo.app.data.repo.ListingRepository
import com.placerambo.app.data.repo.PostException
import com.placerambo.app.data.repo.PostProblem
import com.placerambo.app.data.repo.PostRepository
import com.placerambo.app.data.repo.SessionRepository
import com.placerambo.app.domain.DraftField
import com.placerambo.app.domain.DraftPhoto
import com.placerambo.app.domain.Limits
import com.placerambo.app.domain.PostDraft
import com.placerambo.app.ui.components.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.placerambo.app.domain.Format
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import javax.inject.Inject

/** What the post tab shows before the form. */
enum class Gate {
    Loading,
    /** Signed out: post as a guest, or sign in (website: viewPost guest-choice). */
    ChooseGuest,
    /** The account is banned: posting is refused by the database, so say it before any work. */
    Banned,
    /** Edit of an ad that is gone or not the user's. */
    NotFound,
    LoadError,
    Form,
}

/** Saving progress shown on the Publish button. */
sealed interface Saving {
    data class Photos(val done: Int, val total: Int) : Saving
    data object Row : Saving
}

/** A saved ad. [waiting] = it will show after review (website: submittedForReview). */
data class PostResult(val id: String, val edited: Boolean, val waiting: Boolean)

data class PostUiState(
    val editing: Boolean = false,
    val gate: Gate = Gate.Loading,
    val draft: PostDraft = PostDraft(),
    val errors: Set<DraftField> = emptySet(),
    /** Photos being resized. */
    val preparing: Int = 0,
    val saving: Saving? = null,
    /** Shown once, in a snackbar. */
    val message: UiText? = null,
    val result: PostResult? = null,
    /** Signed out and chose "post as guest" (website: S.post.guest). */
    val guest: Boolean = false,
)

@HiltViewModel
class PostViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val session: SessionRepository,
    private val listings: ListingRepository,
    private val posts: PostRepository,
    private val photos: PhotoProcessor,
    savedState: SavedStateHandle,
) : ViewModel() {
    private val editId: String? = savedState.get<String>("id")
    private val _state = MutableStateFlow(PostUiState(editing = editId != null))
    val state: StateFlow<PostUiState> = _state.asStateFlow()

    /** Signed out and chose "post as guest": the guest account is made only when publishing (as the website). */
    private var guestChosen = false
    private var original: List<String> = emptyList()
    private var saveJob: Job? = null

    init {
        viewModelScope.launch { auth.state.collect { onAuth(it) } }
    }

    private fun onAuth(a: AuthState) {
        if (_state.value.saving != null) return
        when {
            a == AuthState.Loading -> setGate(Gate.Loading)
            // Signed in later (or the session came back): load the ad then, not only on the first state.
            editId != null -> if (a is AuthState.SignedIn) {
                if (_state.value.gate == Gate.Loading || _state.value.gate == Gate.NotFound) loadEdit(a.user.id)
            } else {
                setGate(Gate.NotFound)
            }
            a is AuthState.SignedIn -> {
                guestChosen = false
                _state.update { it.copy(guest = false) }
                if (_state.value.gate != Gate.Form && _state.value.gate != Gate.Banned) {
                    _state.update { it.copy(draft = if (it.draft == PostDraft()) PostDraft.new(a.user.phone) else it.draft) }
                    checkBan()
                }
            }
            guestChosen -> setGate(Gate.Form)
            else -> setGate(Gate.ChooseGuest)
        }
    }

    private fun setGate(g: Gate) = _state.update { it.copy(gate = g, guest = guestChosen) }

    private fun checkBan() {
        setGate(Gate.Loading)
        viewModelScope.launch {
            // If the check fails, the form opens; the database still refuses a banned user.
            val banned = runCatching { auth.isBanned() }.getOrDefault(false)
            setGate(if (banned) Gate.Banned else Gate.Form)
        }
    }

    private fun loadEdit(userId: String) {
        setGate(Gate.Loading)
        viewModelScope.launch {
            try {
                val x = listings.get(editId!!)
                if (x == null || x.userId != userId) { setGate(Gate.NotFound); return@launch }
                original = x.images
                _state.update { it.copy(draft = PostDraft.from(x)) }
                setGate(Gate.Form)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                setGate(Gate.LoadError)
            }
        }
    }

    fun retryLoad() { auth.currentUser?.let { if (editId != null) loadEdit(it.id) else checkBan() } }

    fun postAsGuest() { guestChosen = true; setGate(Gate.Form) }

    // ---- editing the draft ----
    fun edit(change: (PostDraft) -> PostDraft) {
        if (_state.value.saving != null) return
        _state.update { s ->
            val d = change(s.draft)
            // An error goes away once the field is fixed (website: input removes .bad).
            s.copy(draft = d, errors = s.errors intersect d.copy(step = s.draft.step).problems())
        }
    }

    fun pickCategory(slug: String) = edit { it.pickCategory(slug) }

    fun next() {
        val s = _state.value
        val problems = s.draft.problems()
        if (problems.isNotEmpty()) { _state.update { it.copy(errors = problems) }; return }
        if (s.draft.step < PostDraft.STEPS) _state.update { it.copy(draft = it.draft.copy(step = it.draft.step + 1), errors = emptySet()) } else publish()
    }

    fun back(): Boolean {
        val s = _state.value
        if (s.saving != null) return true
        val first = if (s.editing) 2 else 1
        if (s.gate != Gate.Form || s.draft.step <= first) {
            if (!s.editing && guestChosen && s.gate == Gate.Form && s.draft.step <= first) { guestChosen = false; setGate(Gate.ChooseGuest); return true }
            return false
        }
        _state.update { it.copy(draft = it.draft.copy(step = it.draft.step - 1), errors = emptySet()) }
        return true
    }

    fun addPhotos(uris: List<Uri>) {
        viewModelScope.launch { prepare(uris) }
    }

    private suspend fun prepare(uris: List<Uri>) {
        val room = Limits.PHOTOS_MAX - _state.value.draft.photos.size - _state.value.preparing
        val take = uris.take(room.coerceAtLeast(0))
        if (take.isEmpty()) return
        _state.update { it.copy(preparing = it.preparing + take.size) }
        for (uri in take) {
            val path = try { photos.prepare(uri) } catch (e: Exception) {
                if (e is CancellationException) throw e
                _state.update { it.copy(message = UiText.Res(R.string.photoError)) }
                null
            }
            _state.update { s ->
                val list = if (path != null && s.draft.photos.size < Limits.PHOTOS_MAX) s.draft.photos + DraftPhoto.Local(path) else s.draft.photos
                s.copy(preparing = s.preparing - 1, draft = s.draft.copy(photos = list))
            }
        }
    }

    fun newCameraFile() = photos.newCameraFile()

    /** The camera wrote [file] (or was cancelled): resize it like a picked photo, then drop the full-size original. */
    fun cameraDone(file: java.io.File, uri: Uri, ok: Boolean) {
        viewModelScope.launch {
            if (ok && file.length() > 0L) prepare(listOf(uri))
            photos.discard(file.path)
        }
    }

    fun removePhoto(p: DraftPhoto) {
        edit { d -> d.copy(photos = d.photos - p) }
        if (p is DraftPhoto.Local) photos.discard(p.path)
    }

    /** Website has no reordering; here the first photo is the main one and any photo can be moved first. */
    fun makeMain(p: DraftPhoto) = edit { d -> d.copy(photos = listOf(p) + (d.photos - p)) }

    fun messageShown() = _state.update { it.copy(message = null) }
    fun resultShown() {
        guestChosen = false
        _state.update { PostUiState(editing = it.editing, gate = it.gate, draft = if (it.editing) it.draft else PostDraft.new(auth.currentUser?.phone)) }
    }

    // ---- saving ----
    private fun publish() {
        if (saveJob?.isActive == true) return
        saveJob = viewModelScope.launch {
            try {
                val result = save()
                _state.update { it.copy(saving = null, result = result) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val problem = (e as? PostException)?.problem ?: AuthRepository.toAuthException(e).let { a ->
                    when (a.problem) {
                        com.placerambo.app.data.repo.AuthProblem.GuestDisabled -> PostProblem.GuestDisabled
                        com.placerambo.app.data.repo.AuthProblem.GuestLimit -> PostProblem.GuestLimit
                        com.placerambo.app.data.repo.AuthProblem.Network -> PostProblem.Network
                        else -> PostProblem.Other
                    }
                }
                // "row-level security" can mean other things: only say "banned" when the account really is.
                val shown = if (problem == PostProblem.Banned && !runCatching { auth.isBanned() }.getOrDefault(false)) PostProblem.Other else problem
                _state.update { it.copy(saving = null, message = shown.text()) }
                if (shown == PostProblem.Banned) setGate(Gate.Banned)
            }
        }
    }

    private suspend fun save(): PostResult {
        val start = _state.value.draft
        _state.update { it.copy(saving = Saving.Photos(0, start.photos.count { p -> p is DraftPhoto.Local && p.url == null })) }

        // The guest identity is made only now, with the name and phone of step 4 (website: signInAsGuest()).
        var uid = session.currentUserId()
        if (uid == null) {
            auth.signInAsGuest(start.guestName, start.phone)
            uid = session.currentUserId() ?: throw PostException(PostProblem.Other)
        } else if (!_state.value.editing) {
            if (auth.isBanned()) throw PostException(PostProblem.Banned)
            if (auth.currentUser?.isGuest == true && guestAdsToday(uid) >= Limits.GUEST_ADS_PER_DAY) throw PostException(PostProblem.GuestLimit)
        }

        // Upload the photos one by one; uploaded ones keep their URL, so "Publish" again resumes.
        val total = start.photos.count { it is DraftPhoto.Local && it.url == null }
        var done = 0
        for (p in start.photos) {
            if (p !is DraftPhoto.Local || p.url != null) continue
            val url = posts.upload(uid, p.path)
            done++
            _state.update { s ->
                s.copy(
                    draft = s.draft.copy(photos = s.draft.photos.map { if (it == p) p.copy(url = url) else it }),
                    saving = Saving.Photos(done, total),
                )
            }
        }
        _state.update { it.copy(saving = Saving.Row) }
        val d = _state.value.draft
        val images = d.photos.mapNotNull { if (it is DraftPhoto.Remote) it.url else (it as DraftPhoto.Local).url }
        val row = d.toRow(images)

        val result = if (editId != null) {
            posts.update(editId, row)
            posts.deletePhotos(uid, original - images.toSet())
            original = images
            // Since migration 004 a content change sends the ad back to review: say so when it will be hidden.
            val waiting = runCatching { listings.get(checkNotNull(editId))?.isWaitingForReview(listings.settings()) == true }.getOrDefault(false)
            PostResult(editId, edited = true, waiting = waiting)
        } else {
            val x = posts.create(uid, row)
            val settings = runCatching { listings.settings() }.getOrNull()
            PostResult(x.id, edited = false, waiting = settings?.let { x.isWaitingForReview(it) } ?: (x.moderation == "pending"))
        }
        listings.notifyChanged()
        d.photos.filterIsInstance<DraftPhoto.Local>().forEach { photos.discard(it.path) }
        if (editId != null) {
            _state.update { it.copy(draft = it.draft.copy(photos = images.map { u -> DraftPhoto.Remote(u) })) }
        }
        return result
    }

    private suspend fun guestAdsToday(uid: String): Int {
        val since = Clock.System.now() - 1.days
        return runCatching { listings.mine(uid).count { Format.parseInstant(it.createdAt)?.let { t -> t > since } == true } }.getOrDefault(0)
    }

    companion object {
        fun PostProblem.text(): UiText = when (this) {
            PostProblem.Banned -> UiText.Res(R.string.bannedNotice)
            PostProblem.GuestDisabled -> UiText.Res(R.string.guestDisabled)
            PostProblem.GuestLimit -> UiText.Res(R.string.guestLimit)
            PostProblem.Network -> UiText.Res(R.string.error)
            PostProblem.Other -> UiText.Res(R.string.error)
        }
    }
}
