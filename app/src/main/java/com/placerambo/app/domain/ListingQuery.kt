package com.placerambo.app.domain

/** Filters accepted by the website's listListings() in js/data.js. */
data class ListingQuery(
    val q: String = "",
    val category: String? = null,
    val categories: List<String>? = null,
    val city: String? = null,
    val deal: String? = null,
    val condition: String? = null,
    val min: Long? = null,
    val max: Long? = null,
    val featured: Boolean = false,
    /** Search shows sold ads too (website: includeSold). */
    val includeSold: Boolean = false,
    /** "My ads": every status (website: status "any"). */
    val anyStatus: Boolean = false,
    val userId: String? = null,
    val ids: List<String>? = null,
    val exclude: String? = null,
    val sort: Sort = Sort.NEW,
) {
    enum class Sort(val key: String) { NEW("new"), PRICE_ASC("price_asc"), PRICE_DESC("price_desc") }

    /** Search words exactly as the website builds them: characters , ( ) % * \ removed, at most 5 words. */
    val words: List<String>
        get() = q.replace(Regex("[,()%*\\\\]"), " ").trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(5)

    val hasFilters: Boolean
        get() = category != null || city != null || deal != null || condition != null || min != null || max != null

    fun resetFilters() = copy(category = null, city = null, deal = null, condition = null, min = null, max = null, sort = Sort.NEW)
}
