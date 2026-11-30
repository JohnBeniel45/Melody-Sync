package com.smamove.melodysync

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object VaultRepository {

    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private fun vaultCollection() = firestore.collection("vault_riffs")

    private fun docToRiffIdea(docId: String, data: Map<String, Any?>): RiffIdea {
        val title = data["title"] as? String ?: ""
        val chords = data["chords"] as? String ?: ""
        val notes = data["notes"] as? String ?: ""
        val parts = chords.split("|||")

        return RiffIdea(
            id = docId,
            title = title,
            progression = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: chords,
            tuning = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "Standard E (E-A-D-G-B-E)",
            tempoBpm = parts.getOrNull(2)?.toIntOrNull() ?: 100,
            keySignature = parts.getOrNull(3)?.takeIf { it.isNotBlank() } ?: "E Minor",
            dateCreated = parts.getOrNull(4)?.takeIf { it.isNotBlank() } ?: "Saved in Cloud",
            notes = notes
        )
    }

    suspend fun fetchRiffs(ownerEmail: String): List<RiffIdea> {
        val normalizedOwner = ownerEmail.trim().lowercase()
        if (normalizedOwner.isBlank()) return emptyList()

        return suspendCancellableCoroutine { continuation ->
            vaultCollection()
                .whereEqualTo("owner_id", normalizedOwner)
                .orderBy("created_at_ms", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener { snapshot ->
                    if (!continuation.isActive) return@addOnSuccessListener
                    val riffs = snapshot.documents.map { doc ->
                        docToRiffIdea(doc.id, doc.data.orEmpty())
                    }
                    Log.d("FirebaseVault", "Fetch ($normalizedOwner) Count: ${riffs.size}")
                    continuation.resume(riffs)
                }
                .addOnFailureListener { e ->
                    if (!continuation.isActive) return@addOnFailureListener
                    Log.e("FirebaseVault", "Fetch Error: ${e.message}", e)
                    continuation.resume(emptyList())
                }
        }
    }

    suspend fun insertRiff(riff: RiffIdea, ownerEmail: String): RiffIdea? {
        val normalizedOwner = ownerEmail.trim().lowercase()
        if (normalizedOwner.isBlank()) return null

        val packedChords = listOf(
            riff.progression,
            riff.tuning,
            riff.tempoBpm.toString(),
            riff.keySignature,
            riff.dateCreated
        ).joinToString("|||")

        val docRef = vaultCollection().document()
        val nowMs = System.currentTimeMillis()
        val payload = mapOf(
            "title" to riff.title,
            "chords" to packedChords,
            "notes" to riff.notes,
            "owner_id" to normalizedOwner,
            "created_at_ms" to nowMs
        )

        return suspendCancellableCoroutine { continuation ->
            docRef.set(payload)
                .addOnSuccessListener {
                    if (!continuation.isActive) return@addOnSuccessListener
                    Log.d("FirebaseVault", "Insert ($normalizedOwner) Success: ${docRef.id}")
                    continuation.resume(riff.copy(id = docRef.id))
                }
                .addOnFailureListener { e ->
                    if (!continuation.isActive) return@addOnFailureListener
                    Log.e("FirebaseVault", "Insert Error: ${e.message}", e)
                    continuation.resume(null)
                }
        }
    }

    suspend fun deleteRiff(id: String, ownerEmail: String): Boolean {
        val normalizedOwner = ownerEmail.trim().lowercase()
        if (id.isBlank() || normalizedOwner.isBlank()) return false

        return suspendCancellableCoroutine { continuation ->
            val docRef = vaultCollection().document(id)
            docRef.get()
                .addOnSuccessListener { snapshot ->
                    if (!continuation.isActive) return@addOnSuccessListener
                    if (!snapshot.exists()) {
                        continuation.resume(true)
                        return@addOnSuccessListener
                    }
                    val docOwner = (snapshot.getString("owner_id") ?: "").trim().lowercase()
                    if (docOwner != normalizedOwner) {
                        Log.w("FirebaseVault", "Delete blocked: owner mismatch for $id")
                        continuation.resume(false)
                        return@addOnSuccessListener
                    }
                    docRef.delete()
                        .addOnSuccessListener {
                            if (!continuation.isActive) return@addOnSuccessListener
                            Log.d("FirebaseVault", "Delete ($normalizedOwner) Success: $id")
                            continuation.resume(true)
                        }
                        .addOnFailureListener { e ->
                            if (!continuation.isActive) return@addOnFailureListener
                            Log.e("FirebaseVault", "Delete Error: ${e.message}", e)
                            continuation.resume(false)
                        }
                }
                .addOnFailureListener { e ->
                    if (!continuation.isActive) return@addOnFailureListener
                    Log.e("FirebaseVault", "Delete Lookup Error: ${e.message}", e)
                    continuation.resume(false)
                }
        }
    }
}