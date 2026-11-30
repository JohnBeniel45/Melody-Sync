package com.smamove.melodysync

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class CloudUserProfile(
    val email: String = "",
    val display_name: String = "",
    val streak_count: Int = 1,
    val last_streak_date: String? = null
)

object ProfileRepository {

    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private fun docIdForEmail(email: String): String {
        return email.trim().lowercase().replace("/", "_")
    }

    private fun profileDoc(email: String) =
        firestore.collection("user_profiles").document(docIdForEmail(email))

    suspend fun fetchProfile(email: String): CloudUserProfile? {
        val normalizedEmail = email.trim().lowercase()
        if (normalizedEmail.isBlank()) return null

        return suspendCancellableCoroutine { continuation ->
            profileDoc(normalizedEmail).get()
                .addOnSuccessListener { snapshot ->
                    if (!continuation.isActive) return@addOnSuccessListener
                    if (snapshot != null && snapshot.exists()) {
                        val streak = (snapshot.getLong("streak_count")?.toInt() ?: 1).coerceAtLeast(1)
                        val profile = CloudUserProfile(
                            email = snapshot.getString("email")?.ifBlank { normalizedEmail } ?: normalizedEmail,
                            display_name = snapshot.getString("display_name") ?: "",
                            streak_count = streak,
                            last_streak_date = snapshot.getString("last_streak_date")
                        )
                        Log.d("FirebaseProfile", "Fetch Profile ($normalizedEmail) Success: $profile")
                        continuation.resume(profile)
                    } else {
                        Log.d("FirebaseProfile", "Fetch Profile ($normalizedEmail): Not found")
                        continuation.resume(null)
                    }
                }
                .addOnFailureListener { e ->
                    if (!continuation.isActive) return@addOnFailureListener
                    Log.e("FirebaseProfile", "Fetch Profile Error: ${e.message}", e)
                    continuation.resume(null)
                }
        }
    }

    suspend fun fetchDisplayName(email: String): String? {
        return fetchProfile(email)?.display_name?.takeIf { it.isNotBlank() }
    }

    suspend fun saveDisplayName(email: String, displayName: String): Boolean {
        val normalizedEmail = email.trim().lowercase()
        val trimmedName = displayName.trim()
        if (normalizedEmail.isBlank() || trimmedName.isBlank()) return false

        val data = mapOf(
            "email" to normalizedEmail,
            "display_name" to trimmedName
        )

        return suspendCancellableCoroutine { continuation ->
            profileDoc(normalizedEmail).set(data, SetOptions.merge())
                .addOnSuccessListener {
                    if (!continuation.isActive) return@addOnSuccessListener
                    Log.d("FirebaseProfile", "Save Name ($normalizedEmail) Success")
                    continuation.resume(true)
                }
                .addOnFailureListener { e ->
                    if (!continuation.isActive) return@addOnFailureListener
                    Log.e("FirebaseProfile", "Save Name Error: ${e.message}", e)
                    continuation.resume(false)
                }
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

        val existing = fetchProfile(normalizedEmail)
        val effectiveName = existing?.display_name?.takeIf { it.isNotBlank() }
            ?: fallbackDisplayName.trim().ifBlank { "Musician" }

        val data = mapOf(
            "email" to normalizedEmail,
            "display_name" to effectiveName,
            "streak_count" to streakCount.coerceAtLeast(1),
            "last_streak_date" to lastStreakDate
        )

        return suspendCancellableCoroutine { continuation ->
            profileDoc(normalizedEmail).set(data, SetOptions.merge())
                .addOnSuccessListener {
                    if (!continuation.isActive) return@addOnSuccessListener
                    Log.d("FirebaseProfile", "Save Streak ($normalizedEmail) Success")
                    continuation.resume(true)
                }
                .addOnFailureListener { e ->
                    if (!continuation.isActive) return@addOnFailureListener
                    Log.e("FirebaseProfile", "Save Streak Error: ${e.message}", e)
                    continuation.resume(false)
                }
        }
    }
}