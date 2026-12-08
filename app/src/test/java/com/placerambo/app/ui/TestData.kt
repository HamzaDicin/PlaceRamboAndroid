package com.placerambo.app.ui

import com.placerambo.app.data.model.Listing
import com.placerambo.app.data.row
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }

fun listing(id: String = "ad1", status: String = "active", phone: String? = "77123456", category: String = "cars", featured: Boolean = false): Listing =
    json.decodeFromString(row(id, category = category, title = "Toyota Hilux $id", status = status, phone = phone, featured = featured))
