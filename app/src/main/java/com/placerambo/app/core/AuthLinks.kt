package com.placerambo.app.core

import android.net.Uri
import androidx.core.net.toUri
import com.placerambo.app.ui.navigation.AuthLinkRoute

/**
 * Email links the app can open: https://placerambo.vercel.app/confirm.html?token_hash=…&type=… (and the "placerampo"
 * spelling the email templates use), or placerambo://auth-callback with the same parameters.
 */
object AuthLinks {
    private val hosts = setOf("placerambo.vercel.app", "placerampo.vercel.app")
    private val paths = setOf("/confirm.html", "/confirm")

    fun isAuthLink(uri: Uri?): Boolean {
        if (uri == null) return false
        return (uri.scheme == "https" && uri.host in hosts && uri.path in paths) ||
            (uri.scheme == AppConfig.AUTH_SCHEME && uri.host == AppConfig.AUTH_HOST)
    }

    /** The route to show, or null when the link carries tokens that supabase-kt reads itself (#access_token=…). */
    fun route(uri: Uri?): AuthLinkRoute? {
        if (!isAuthLink(uri)) return null
        uri!!
        val fragment = uri.fragment?.let { "x:/?$it".toUri() }
        fun param(name: String) = uri.getQueryParameter(name) ?: fragment?.getQueryParameter(name)
        val type = param("type") ?: "email"
        if (param("error") != null || param("error_code") != null) return AuthLinkRoute(tokenHash = "", type = type)
        val tokenHash = param("token_hash")
        if (tokenHash != null) return AuthLinkRoute(tokenHash = tokenHash, type = type)
        if (param("access_token") != null || param("code") != null) return null
        // Incomplete link (website: "noLink"): shown as expired, with the same advice.
        return AuthLinkRoute(tokenHash = "", type = type)
    }
}
