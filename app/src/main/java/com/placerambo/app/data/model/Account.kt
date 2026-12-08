package com.placerambo.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The signed-in user's own profile row, from get_my_profile() (phone numbers are private to their owner). */
@Serializable
data class MyProfile(
    val id: String? = null,
    @SerialName("full_name") val fullName: String? = null,
    val phone: String? = null,
    val city: String? = null,
    @SerialName("is_verified") val isVerified: Boolean = false,
    @SerialName("is_banned") val isBanned: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
)

/** Who is using the app (website: api.user()). A guest is a Supabase anonymous user. */
data class AppUser(
    val id: String,
    val email: String?,
    val isGuest: Boolean,
    val fullName: String,
    val phone: String,
    val city: String?,
    val isVerified: Boolean,
    val isBanned: Boolean,
    val createdAt: String?,
    /** A new address waiting for confirmation (guest upgrade or email change). */
    val pendingEmail: String? = null,
)

/** Fields a user may change on their profile; the database protects the others. */
@Serializable
data class ProfilePatch(
    @SerialName("full_name") val fullName: String,
    val phone: String,
    val city: String?,
)
