package com.smamove.melodysync

import android.util.Log
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class VaultRiffPayload(
    val title: String,
    val chords: String,
    val notes: String,
    val owner_id: String
)

@Serializable
data class VaultRiffRow(
    val id: Int? = null,
    val title: String = "",
    val chords: String = "",
    val notes: String = "",
    val owner_id: String? = null
) {
    fun toRiffIdea(): RiffIdea {
        val parts = chords.split("|||")
        return RiffIdea(
            id = id?.toString() ?: java.util.UUID.randomUUID().toString(),
            title = title,
            progression = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: chords,
            tuning = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "Standard E (E-A-D-G-B-E)",
            tempoBpm = parts.getOrNull(2)?.toIntOrNull() ?: 100,
            keySignature = parts.getOrNull(3)?.takeIf { it.isNotBlank() } ?: "E Minor",
            dateCreated = parts.getOrNull(4)?.takeIf { it.isNotBlank() } ?: "Saved in Cloud",
            notes = notes
        )
    }
}

object VaultRepository {
    private val jsonParser = Json { ignoreUnknownKeys = true }

    suspend fun fetchRiffs(ownerEmail: String): List<RiffIdea> {
        val normalizedOwner = ownerEmail.trim().lowercase()
        if (normalizedOwner.isBlank()) return emptyList()

        return try {
            val encodedOwner = normalizedOwner.encodeURLParameter()
            val response = SupabaseClient.httpClient.get(
                "${SupabaseClient.SUPABASE_URL}/rest/v1/vault_riffs?select=id,title,chords,notes,owner_id&owner_id=eq.$encodedOwner&order=id.desc"
            ) {
                header("apikey", SupabaseClient.PUBLISHABLE_KEY)
                header("Authorization", "Bearer ${SupabaseClient.PUBLISHABLE_KEY}")
            }
            val body = response.bodyAsText()
            Log.d("SupabaseVault", "Fetch ($normalizedOwner) Status: ${response.status}, Body: $body")
            if (response.status.isSuccess()) {
                val rows = jsonParser.decodeFromString<List<VaultRiffRow>>(body)
                rows.map { it.toRiffIdea() }
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            Log.e("SupabaseVault", "Fetch Error: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun insertRiff(riff: RiffIdea, ownerEmail: String): RiffIdea? {
        val normalizedOwner = ownerEmail.trim().lowercase()
        if (normalizedOwner.isBlank()) return null

        return try {
            val packedChords = listOf(
                riff.progression,
                riff.tuning,
                riff.tempoBpm.toString(),
                riff.keySignature,
                riff.dateCreated
            ).joinToString("|||")

            val payload = VaultRiffPayload(
                title = riff.title,
                chords = packedChords,
                notes = riff.notes,
                owner_id = normalizedOwner
            )
            val response = SupabaseClient.httpClient.post(
                "${SupabaseClient.SUPABASE_URL}/rest/v1/vault_riffs"
            ) {
                header("apikey", SupabaseClient.PUBLISHABLE_KEY)
                header("Authorization", "Bearer ${SupabaseClient.PUBLISHABLE_KEY}")
                header("Prefer", "return=representation")
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            val body = response.bodyAsText()
            Log.d("SupabaseVault", "Insert ($normalizedOwner) Status: ${response.status}, Body: $body")
            if (response.status.isSuccess()) {
                val createdRows = jsonParser.decodeFromString<List<VaultRiffRow>>(body)
                createdRows.firstOrNull()?.toRiffIdea() ?: riff
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e("SupabaseVault", "Insert Error: ${e.message}", e)
            null
        }
    }

    suspend fun deleteRiff(id: String, ownerEmail: String): Boolean {
        val normalizedOwner = ownerEmail.trim().lowercase()
        return try {
            val numericId = id.toIntOrNull() ?: return true
            val encodedOwner = normalizedOwner.encodeURLParameter()
            val response = SupabaseClient.httpClient.delete(
                "${SupabaseClient.SUPABASE_URL}/rest/v1/vault_riffs?id=eq.$numericId&owner_id=eq.$encodedOwner"
            ) {
                header("apikey", SupabaseClient.PUBLISHABLE_KEY)
                header("Authorization", "Bearer ${SupabaseClient.PUBLISHABLE_KEY}")
            }
            Log.d("SupabaseVault", "Delete ($normalizedOwner) Status: ${response.status}")
            response.status.isSuccess()
        } catch (e: Exception) {
            Log.e("SupabaseVault", "Delete Error: ${e.message}", e)
            false
        }
    }
}