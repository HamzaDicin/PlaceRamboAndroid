package com.placerambo.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** A row of public.listings plus the embedded seller, as the website selects it. */
@Serializable
data class Listing(
    val id: String,
    @SerialName("user_id") val userId: String,
    val category: String,
    @SerialName("deal_type") val dealType: String = "sale",
    val title: String,
    val description: String = "",
    val price: Long? = null,
    @SerialName("price_unit") val priceUnit: String = "total",
    val negotiable: Boolean = false,
    val city: String,
    val district: String? = null,
    val condition: String? = null,
    val attributes: JsonObject = JsonObject(emptyMap()),
    val images: List<String> = emptyList(),
    @SerialName("contact_phone") val contactPhone: String? = null,
    val whatsapp: Boolean = true,
    val status: String = "active",
    val featured: Boolean = false,
    val views: Int = 0,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String? = null,
    val moderation: String = "approved",
    @SerialName("moderation_note") val moderationNote: String? = null,
    @SerialName("by_guest") val byGuest: Boolean = false,
    val seller: Seller? = null,
) {
    val isSold get() = status == "sold"

    /** Attribute value as text ("Toyota", "2017"), or null when empty. */
    fun attribute(key: String): String? {
        val v = attributes[key] as? JsonPrimitive ?: return null
        return v.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    }

    /** Shown to the owner as "Waiting for review" (website: modTag()). */
    fun isWaitingForReview(settings: PlatformSettings): Boolean =
        moderation == "pending" && (settings.requireApproval || (byGuest && settings.guestRequiresApproval))

    val isRejected get() = moderation == "rejected"

    companion object {
        /**
         * Columns the app shows. The website selects `*`; the app leaves out the full-text `search` column
         * and the moderation audit fields to save data. The embedded seller is the same.
         */
        const val COLUMNS = "id,user_id,category,deal_type,title,description,price,price_unit,negotiable,city,district," +
            "condition,attributes,images,contact_phone,whatsapp,status,featured,views,created_at,updated_at," +
            "moderation,moderation_note,by_guest,seller:profiles!listings_user_id_fkey(full_name,created_at,is_verified)"
    }
}

@Serializable
data class Seller(
    @SerialName("full_name") val fullName: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("is_verified") val isVerified: Boolean = false,
)

@Serializable
data class PlatformSettings(
    @SerialName("require_approval") val requireApproval: Boolean = false,
    /** The website treats a missing value as "on". */
    @SerialName("guest_requires_approval") val guestRequiresApproval: Boolean = true,
)
