package com.smamove.melodysync

import android.util.Log
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class CloudUserProfile(
    val email: String = "",
    val display_name: String = "",
    val streak_count: Int = 1,
    val last_streak_date: String? = null
)

@Serializable
data class UserProfilePayload(
    val email: String,
    val display_name: String,
    val streak_count: Int? = null,
    val last_streak_date: String? = null
)

@Serializable
data class UserProfileRow(
    val email: String = "",
    val display_name: String = "",
    val streak_count: Int? = null,
    val last_streak_date: String? = null
)

object ProfileRepository {
    private val jsonParser = Json { ignoreUnknownKeys = true }

    suspend fun fetchProfile(email: String): CloudUserProfile? {
        val normalizedEmail = email.trim().lowercase()
        if (normalizedEmail.isBlank()) return null

        return try {
            val encodedEmail = normalizedEmail.encodeURLParameter()
            val response = SupabaseClient.httpClient.get(
                "${SupabaseClient.SUPABASE_URL}/rest/v1/user_profiles?select=email,display_name,streak_count,last_streak_date&email=eq.$encodedEmail"
            ) {
                header("apikey", SupabaseClient.PUBLISHABLE_KEY)
                header("Authorization", "Bearer ${SupabaseClient.PUBLISHABLE_KEY}")
            }
            val body = response.bodyAsText()
            Log.d("SupabaseProfile", "Fetch Profile ($normalizedEmail) Status: ${response.status}, Body: $body")
            if (response.status.isSuccess()) {
                val rows = jsonParser.decodeFromString<List<UserProfileRow>>(body)
                rows.firstOrNull()?.let { row ->
                    CloudUserProfile(
                        email = row.email.ifBlank { normalizedEmail },
                        display_name = row.display_name,
                        streak_count = (row.streak_count ?: 1).coerceAtLeast(1),
                        last_streak_date = row.last_streak_date
                    )
                }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e("SupabaseProfile", "Fetch Profile Error: ${e.message}", e)
            null
        }
    }

    suspend fun fetchDisplayName(email: String): String? {
        return fetchProfile(email)?.display_name?.takeIf { it.isNotBlank() }
    }

    suspend fun saveDisplayName(email: String, displayName: String): Boolean {
        val normalizedEmail = email.trim().lowercase()
        val trimmedName = displayName.trim()
        if (normalizedEmail.isBlank() || trimmedName.isBlank()) return false

        return try {
            val existing = fetchProfile(normalizedEmail)
            val payload = UserProfilePayload(
                email = normalizedEmail,
                display_name = trimmedName,
                streak_count = existing?.streak_count ?: 1,
                last_streak_date = existing?.last_streak_date
            )
            val response = SupabaseClient.httpClient.post(
                "${SupabaseClient.SUPABASE_URL}/rest/v1/user_profiles?on_conflict=email"
            ) {
                header("apikey", SupabaseClient.PUBLISHABLE_KEY)
                header("Authorization", "Bearer ${SupabaseClient.PUBLISHABLE_KEY}")
                header("Prefer", "resolution=merge-duplicates,return=representation")
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            val body = response.bodyAsText()
            Log.d("SupabaseProfile", "Save Name ($normalizedEmail) Status: ${response.status}, Body: $body")
            response.status.isSuccess()
        } catch (e: Exception) {
            Log.e("SupabaseProfile", "Save Name Error: ${e.message}", e)
            false
        }
    }

    suspend fun saveStreak(
        email: String,
        streakCount: Int,
        lastStreakDate: String,
        fallbackDisplayName: String = "Musician"
    ): Boolean {
        val normalizedEmail = email.trim().lowercase()
        if (normalizedEmail.isBlank()) return false

        return try {
            val existing = fetchProfile(normalizedEmail)
            val effectiveName = existing?.display_name?.takeIf { it.isNotBlank() }
                ?: fallbackDisplayName.trim().ifBlank { "Musician" }

            val payload = UserProfilePayload(
                email = normalizedEmail,
                display_name = effectiveName,
                streak_count = streakCount.coerceAtLeast(1),
                last_streak_date = lastStreakDate
            )
            val response = SupabaseClient.httpClient.post(
                "${SupabaseClient.SUPABASE_URL}/rest/v1/user_profiles?on_conflict=email"
            ) {
                header("apikey", SupabaseClient.PUBLISHABLE_KEY)
                header("Authorization", "Bearer ${SupabaseClient.PUBLISHABLE_KEY}")
                header("Prefer", "resolution=merge-duplicates,return=representation")
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            val body = response.bodyAsText()
            Log.d("SupabaseProfile", "Save Streak ($normalizedEmail) Status: ${response.status}, Body: $body")
            response.status.isSuccess()
        } catch (e: Exception) {
            Log.e("SupabaseProfile", "Save Streak Error: ${e.message}", e)
            false
        }
    }
}