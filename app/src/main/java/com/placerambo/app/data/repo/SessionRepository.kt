package com.placerambo.app.data.repo

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/** Who is signed in. Null when signed out. Sign-in itself arrives in phase 3 (AuthRepository). */
@Singleton
class SessionRepository @Inject constructor(private val supabase: SupabaseClient) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val userId: StateFlow<String?> = supabase.auth.sessionStatus
        .map { (it as? SessionStatus.Authenticated)?.session?.user?.id }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, currentUserId())

    fun currentUserId(): String? = supabase.auth.currentUserOrNull()?.id
}
