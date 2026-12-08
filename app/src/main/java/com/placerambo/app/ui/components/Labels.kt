package com.placerambo.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Chair
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.ElectricRickshaw
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.House
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material.icons.outlined.Work
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.placerambo.app.R

/**
 * Explicit key → string resource maps (no getIdentifier(), so R8 can shrink resources safely).
 * Keys are the values stored in the database, as on the website.
 */
object Labels {
    @StringRes fun category(slug: String): Int = when (slug) {
        "cars" -> R.string.cat_cars
        "motorcycles" -> R.string.cat_motorcycles
        "bajaj" -> R.string.cat_bajaj
        "electronics" -> R.string.cat_electronics
        "phones" -> R.string.cat_phones
        "home-rent" -> R.string.cat_home_rent
        "home-sale" -> R.string.cat_home_sale
        "land" -> R.string.cat_land
        "fashion" -> R.string.cat_fashion
        "home-garden" -> R.string.cat_home_garden
        "jobs" -> R.string.cat_jobs
        else -> R.string.cat_other
    }

    fun categoryIcon(slug: String): ImageVector = when (slug) {
        "cars" -> Icons.Outlined.DirectionsCar
        "motorcycles" -> Icons.Outlined.TwoWheeler
        "bajaj" -> Icons.Outlined.ElectricRickshaw
        "electronics" -> Icons.Outlined.Tv
        "phones" -> Icons.Outlined.Smartphone
        "home-rent" -> Icons.Outlined.Key
        "home-sale" -> Icons.Outlined.House
        "land" -> Icons.Outlined.Landscape
        "fashion" -> Icons.Outlined.Checkroom
        "home-garden" -> Icons.Outlined.Chair
        "jobs" -> Icons.Outlined.Work
        else -> Icons.Outlined.GridView
    }

    /** Unknown city keys are shown as stored (website: cityName()). */
    @StringRes fun city(key: String): Int? = when (key) {
        "djibouti" -> R.string.city_djibouti
        "balbala" -> R.string.city_balbala
        "ali-sabieh" -> R.string.city_ali_sabieh
        "dikhil" -> R.string.city_dikhil
        "tadjourah" -> R.string.city_tadjourah
        "obock" -> R.string.city_obock
        "arta" -> R.string.city_arta
        else -> null
    }

    @StringRes fun deal(key: String): Int = when (key) {
        "rent" -> R.string.rent
        "service" -> R.string.service
        else -> R.string.sale
    }

    @StringRes fun condition(key: String): Int? = when (key) {
        "new" -> R.string.cond_new
        "like-new" -> R.string.cond_like_new
        "used" -> R.string.cond_used
        "for-parts" -> R.string.cond_for_parts
        else -> null
    }

    @StringRes fun attribute(key: String): Int? = when (key) {
        "brand" -> R.string.a_brand
        "model" -> R.string.a_model
        "year" -> R.string.a_year
        "mileage" -> R.string.a_mileage
        "fuel" -> R.string.a_fuel
        "gearbox" -> R.string.a_gearbox
        "engine" -> R.string.a_engine
        "propertyType" -> R.string.a_propertyType
        "rooms" -> R.string.a_rooms
        "bathrooms" -> R.string.a_bathrooms
        "surface" -> R.string.a_surface
        "furnished" -> R.string.a_furnished
        "document" -> R.string.a_document
        "size" -> R.string.a_size
        "gender" -> R.string.a_gender
        "storage" -> R.string.a_storage
        "jobType" -> R.string.a_jobType
        else -> null
    }

    /** Translated option value (fuel_diesel, pt_villa…), or null for free text. */
    @StringRes fun option(attr: String, value: String): Int? = when (attr) {
        "fuel" -> when (value) { "petrol" -> R.string.fuel_petrol; "diesel" -> R.string.fuel_diesel; "hybrid" -> R.string.fuel_hybrid; "electric" -> R.string.fuel_electric; else -> null }
        "gearbox" -> when (value) { "manual" -> R.string.gear_manual; "auto" -> R.string.gear_auto; else -> null }
        "propertyType" -> when (value) {
            "apartment" -> R.string.pt_apartment; "villa" -> R.string.pt_villa; "house" -> R.string.pt_house
            "studio" -> R.string.pt_studio; "office" -> R.string.pt_office; else -> null
        }
        "document" -> when (value) { "title" -> R.string.doc_title; "permit" -> R.string.doc_permit; "none" -> R.string.doc_none; else -> null }
        "furnished" -> when (value) { "yes" -> R.string.yes; "no" -> R.string.no; else -> null }
        "gender" -> when (value) { "men" -> R.string.g_men; "women" -> R.string.g_women; "kids" -> R.string.g_kids; "unisex" -> R.string.g_unisex; else -> null }
        "jobType" -> when (value) { "offer" -> R.string.job_offer; "service" -> R.string.job_service; else -> null }
        else -> null
    }
}

@Composable fun categoryName(slug: String) = stringResource(Labels.category(slug))
@Composable fun cityName(key: String) = Labels.city(key)?.let { stringResource(it) } ?: key
