package com.placerambo.app.domain

import com.placerambo.app.data.model.Listing
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** A photo of the ad being written: already online ([Remote]) or resized on this phone and waiting to upload ([Local]). */
sealed interface DraftPhoto {
    val key: String

    data class Remote(val url: String) : DraftPhoto { override val key get() = url }

    /** [path] is a resized JPEG in the app cache. [url] is set once it is uploaded. */
    data class Local(val path: String, val url: String? = null) : DraftPhoto { override val key get() = path }
}

/** Fields that can be wrong, each shown under its own field. */
enum class DraftField { Category, Title, Phone }

/**
 * The ad being posted or edited. Same fields, defaults and rules as `newPost()`, `readStep()` and
 * `validate()` in the website's js/app.js.
 */
data class PostDraft(
    val step: Int = 1,
    val category: String = "",
    val deal: String = "sale",
    val title: String = "",
    val description: String = "",
    /** Digits only, "" when there is no price. */
    val price: String = "",
    val priceUnit: String = "total",
    val negotiable: Boolean = false,
    val city: String = "djibouti",
    val district: String = "",
    val condition: String = "",
    /** Attribute key → text as typed; empty values are left out. */
    val attributes: Map<String, String> = emptyMap(),
    val photos: List<DraftPhoto> = emptyList(),
    val phone: String = "",
    val whatsapp: Boolean = true,
    val guestName: String = "",
) {
    val categoryInfo: Category? get() = if (Catalog.isCategory(category)) Catalog.category(category) else null
    val canAddPhotos get() = photos.size < Limits.PHOTOS_MAX

    /** Picking a category: new category → attributes and condition are cleared; deal and unit take its defaults. */
    fun pickCategory(slug: String): PostDraft {
        val c = Catalog.category(slug)
        val changed = slug != category
        val deal = c.deals.first()
        return copy(
            category = c.slug,
            deal = deal,
            priceUnit = c.unit ?: if (deal == "rent") "month" else "total",
            attributes = if (changed) emptyMap() else attributes,
            condition = if (changed) "" else condition,
            step = 2,
        )
    }

    /** Website: renting with a "total" price becomes per day; selling is always "total". */
    fun pickDeal(value: String): PostDraft = copy(
        deal = value,
        priceUnit = when {
            value == "rent" && priceUnit == "total" -> "day"
            value == "sale" -> "total"
            else -> priceUnit
        },
    )

    fun setAttribute(key: String, value: String): PostDraft =
        copy(attributes = if (value.isBlank()) attributes - key else attributes + (key to value))

    /** The fields of the current step that stop "Next". Empty when the step is fine. */
    fun problems(): Set<DraftField> = when (step) {
        1 -> if (categoryInfo == null) setOf(DraftField.Category) else emptySet()
        2 -> if (title.trim().length < Limits.TITLE_MIN) setOf(DraftField.Title) else emptySet()
        4 -> if (phoneDigits(phone).length < Limits.PHONE_MIN_DIGITS) setOf(DraftField.Phone) else emptySet()
        else -> emptySet()
    }

    /** The row to save, as the website's createListing() payload. [images] are the uploaded photo URLs, in order. */
    fun toRow(images: List<String>): ListingRow = ListingRow(
        category = category,
        deal_type = deal,
        title = title.trim().take(Limits.TITLE_MAX),
        description = description.trim().take(Limits.DESCRIPTION_MAX),
        price = price.filter(Char::isDigit).take(PRICE_MAX_DIGITS).toLongOrNull(),
        price_unit = priceUnit,
        negotiable = negotiable,
        city = city,
        district = district.trim().take(Limits.DISTRICT_MAX).ifEmpty { null },
        condition = condition.ifEmpty { null }.takeIf { categoryInfo?.usesCondition == true },
        attributes = attributesJson(),
        images = images,
        contact_phone = phone.trim().take(Limits.PHONE_MAX),
        whatsapp = whatsapp,
    )

    /** Only the category's own attributes. Number fields are saved as numbers when they hold digits (website: readStep). */
    fun attributesJson(): JsonObject {
        val keys = categoryInfo?.attrs.orEmpty()
        return JsonObject(
            attributes.filterKeys { it in keys }.mapNotNull { (k, raw) ->
                val v = raw.trim()
                if (v.isEmpty()) return@mapNotNull null
                val number = if (k in Catalog.numericAttributes) v.filter(Char::isDigit).take(PRICE_MAX_DIGITS).toLongOrNull() else null
                k to (if (number != null) JsonPrimitive(number) else JsonPrimitive(v.take(ATTRIBUTE_MAX)))
            }.toMap(),
        )
    }

    companion object {
        const val STEPS = 4
        const val PRICE_MAX_DIGITS = 15
        const val ATTRIBUTE_MAX = 60

        /** Website: telNum(). */
        fun phoneDigits(phone: String) = phone.filter(Char::isDigit)

        /** An empty ad, with the phone of the signed-in user (website: newPost()). */
        fun new(phone: String?) = PostDraft(phone = phone.orEmpty())

        /** An existing ad opened for editing, at step 2 (the category stays). */
        fun from(x: Listing) = PostDraft(
            step = 2,
            category = x.category,
            deal = x.dealType,
            title = x.title,
            description = x.description,
            price = x.price?.toString().orEmpty(),
            priceUnit = x.priceUnit,
            negotiable = x.negotiable,
            city = x.city,
            district = x.district.orEmpty(),
            condition = x.condition.orEmpty(),
            attributes = x.attributes.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.contentOrNull?.let { k to it } }.toMap(),
            photos = x.images.map { DraftPhoto.Remote(it) },
            phone = x.contactPhone.orEmpty(),
            whatsapp = x.whatsapp,
        )
    }
}

/** Columns the app writes to public.listings. user_id is added for a new ad; moderation fields are set by the database. */
@kotlinx.serialization.Serializable
@Suppress("PropertyName")
data class ListingRow(
    val category: String,
    val deal_type: String,
    val title: String,
    val description: String,
    val price: Long?,
    val price_unit: String,
    val negotiable: Boolean,
    val city: String,
    val district: String?,
    val condition: String?,
    val attributes: JsonObject,
    val images: List<String>,
    val contact_phone: String,
    val whatsapp: Boolean,
)
