package com.placerambo.app.core

import com.placerambo.app.BuildConfig

/** Values shared with the website (js/config.js). */
object AppConfig {
    val supabaseUrl: String = BuildConfig.SUPABASE_URL
    val supabaseKey: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY
    val isConfigured: Boolean get() = supabaseUrl.startsWith("https://") && supabaseKey.isNotBlank()

    const val STORAGE_BUCKET = "listing-images"
    const val PHONE_PREFIX = "253"
    const val WEBSITE_URL = BuildConfig.WEBSITE_URL

    /** Deep link registered with supabase-kt (placerambo://auth-callback). */
    const val AUTH_SCHEME = "placerambo"
    const val AUTH_HOST = "auth-callback"

    fun listingShareUrl(id: String) = "$WEBSITE_URL/#listing-$id"
}
