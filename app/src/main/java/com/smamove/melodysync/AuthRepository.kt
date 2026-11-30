package com.smamove.melodysync

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object AuthRepository {

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    fun currentUserId(): String? = auth.currentUser?.uid

    fun currentUserEmail(): String? = auth.currentUser?.email

    fun signOut() {
        auth.signOut()
    }

    // 1. Sign Up a new user via Firebase Auth
    suspend fun signUp(email: String, password: String): Boolean {
        return suspendCancellableCoroutine { continuation ->
            auth.createUserWithEmailAndPassword(email.trim(), password)
                .addOnCompleteListener { task ->
                    if (!continuation.isActive) return@addOnCompleteListener
                    if (task.isSuccessful) {
                        Log.d("FirebaseAuth", "SignUp Success: ${auth.currentUser?.uid}")
                        continuation.resume(true)
                    } else {
                        Log.e("FirebaseAuth", "SignUp Error: ${task.exception?.message}", task.exception)
                        continuation.resume(false)
                    }
                }
        }
    }

    // 2. Sign In an existing user via Firebase Auth
    suspend fun signIn(email: String, password: String): Boolean {
        return suspendCancellableCoroutine { continuation ->
            auth.signInWithEmailAndPassword(email.trim(), password)
                .addOnCompleteListener { task ->
                    if (!continuation.isActive) return@addOnCompleteListener
                    if (task.isSuccessful) {
                        Log.d("FirebaseAuth", "SignIn Success: ${auth.currentUser?.uid}")
                        continuation.resume(true)
                    } else {
                        Log.e("FirebaseAuth", "SignIn Error: ${task.exception?.message}", task.exception)
                        continuation.resume(false)
                    }
                }
        }
    }
}