package com.placerambo.app.data.repo

import com.placerambo.app.domain.Limits
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

/** Reports an ad (website: reportListing()). Works for guests too: reporter_id is then null. */
@Singleton
class ReportRepository @Inject constructor(private val supabase: SupabaseClient) {
    suspend fun report(listingId: String, reason: String, reporterId: String?) {
        supabase.from("reports").insert(NewReport(listingId, reason.trim().take(Limits.REPORT_MAX), reporterId))
    }

    @Serializable private data class NewReport(
        @SerialName("listing_id") val listingId: String,
        val reason: String,
        @SerialName("reporter_id") val reporterId: String?,
    )
}
