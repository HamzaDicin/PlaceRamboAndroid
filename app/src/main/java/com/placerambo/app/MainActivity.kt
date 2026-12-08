package com.placerambo.app

import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.placerambo.app.core.AuthLinks
import com.placerambo.app.ui.navigation.AuthLinkRoute
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.handleDeeplinks
import javax.inject.Inject
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.placerambo.app.ui.navigation.PlaceRamboNavHost
import com.placerambo.app.ui.theme.PlaceRamboTheme
import dagger.hilt.android.AndroidEntryPoint

/** Single activity. AppCompatActivity so the per-app language works on every Android version. */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var supabase: SupabaseClient
    @Inject lateinit var connectivity: com.placerambo.app.core.Connectivity

    /** An email link waiting to be shown. */
    private var pendingLink by mutableStateOf<AuthLinkRoute?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        setContent {
            val online by connectivity.online.collectAsStateWithLifecycle(initialValue = true)
            PlaceRamboTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    PlaceRamboNavHost(pendingLink = pendingLink, onLinkShown = { pendingLink = null }, online = online)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        val uri = intent?.data ?: return
        if (!AuthLinks.isAuthLink(uri)) return
        val route = AuthLinks.route(uri)
        // Links with tokens in the address (older Supabase links) are read by supabase-kt itself.
        if (route == null) supabase.handleDeeplinks(intent) else pendingLink = route
    }
}
