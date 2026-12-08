package com.placerambo.app

import android.os.Bundle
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
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            PlaceRamboTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    PlaceRamboNavHost()
                }
            }
        }
    }
}
