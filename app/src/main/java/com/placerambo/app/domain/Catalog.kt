package com.placerambo.app.domain

/**
 * Categories, cities and option values, copied from the website's js/i18n.js
 * (PR_CATEGORIES, PR_CITIES and the option lists in js/app.js). Names come from string resources.
 */
data class Category(
    val slug: String,
    val deals: List<String>,
    val attrs: List<String>,
    val usesCondition: Boolean = false,
    /** Default price unit when this category is picked (the website's `unit`). */
    val unit: String? = null,
)

object Catalog {
    val categories = listOf(
        Category("cars", listOf("sale", "rent"), listOf("brand", "model", "year", "mileage", "fuel", "gearbox"), usesCondition = true),
        Category("motorcycles", listOf("sale", "rent"), listOf("brand", "model", "year", "mileage", "engine"), usesCondition = true),
        Category("bajaj", listOf("sale", "rent"), listOf("brand", "year", "mileage"), usesCondition = true),
        Category("electronics", listOf("sale"), listOf("brand", "model"), usesCondition = true),
        Category("phones", listOf("sale"), listOf("brand", "model", "storage"), usesCondition = true),
        Category("home-rent", listOf("rent"), listOf("propertyType", "rooms", "bathrooms", "surface", "furnished"), unit = "month"),
        Category("home-sale", listOf("sale"), listOf("propertyType", "rooms", "bathrooms", "surface")),
        Category("land", listOf("sale"), listOf("surface", "document")),
        Category("fashion", listOf("sale"), listOf("size", "gender", "brand"), usesCondition = true),
        Category("home-garden", listOf("sale"), listOf("brand"), usesCondition = true),
        Category("jobs", listOf("service"), listOf("jobType")),
        Category("other", listOf("sale"), emptyList(), usesCondition = true),
    )
    private val bySlug = categories.associateBy { it.slug }
    fun category(slug: String?): Category = bySlug[slug] ?: bySlug.getValue("other")
    fun isCategory(slug: String?) = slug != null && slug in bySlug

    val cities = listOf("djibouti", "balbala", "ali-sabieh", "dikhil", "tadjourah", "obock", "arta")

    val deals = listOf("sale", "rent", "service")
    val conditions = listOf("new", "like-new", "used", "for-parts")
    val priceUnits = listOf("total", "month", "day")

    /** Attribute fields with a fixed list of values (select boxes on the website). */
    val attributeOptions: Map<String, List<String>> = mapOf(
        "fuel" to listOf("petrol", "diesel", "hybrid", "electric"),
        "gearbox" to listOf("manual", "auto"),
        "propertyType" to listOf("apartment", "villa", "house", "studio", "office"),
        "document" to listOf("title", "permit", "none"),
        "furnished" to listOf("yes", "no"),
        "gender" to listOf("men", "women", "kids", "unisex"),
        "jobType" to listOf("offer", "service"),
    )

    /** Attribute fields typed as numbers (inputmode="numeric" on the website). */
    val numericAttributes = setOf("year", "mileage", "engine", "rooms", "bathrooms", "surface")

    /** Home page rows, as on the website. */
    val propertyCategories = listOf("home-rent", "home-sale", "land")
    val vehicleCategories = listOf("cars", "motorcycles", "bajaj")
}
