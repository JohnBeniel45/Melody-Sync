package com.smamove.melodysync

import android.util.Log
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.serialization.Serializable

@Serializable
data class AuthRequest(val email: String, val password: String)

object AuthRepository {

    // 1. Sign Up a new user via Supabase Auth
    suspend fun signUp(email: String, password: String): Boolean {
        return try {
            val response = SupabaseClient.httpClient.post("${SupabaseClient.SUPABASE_URL}/auth/v1/signup") {
                header("apikey", SupabaseClient.PUBLISHABLE_KEY)
                header("Authorization", "Bearer ${SupabaseClient.PUBLISHABLE_KEY}")
                contentType(ContentType.Application.Json)
                setBody(AuthRequest(email, password))
            }
            val body = response.bodyAsText()
            Log.d("SupabaseAuth", "SignUp Status: ${response.status}, Body: $body")
            response.status.isSuccess()
        } catch (e: Exception) {
            Log.e("SupabaseAuth", "SignUp Error: ${e.message}", e)
            false
        }
    }

    // 2. Sign In an existing user via Supabase Auth
    suspend fun signIn(email: String, password: String): Boolean {
        return try {
            val response = SupabaseClient.httpClient.post("${SupabaseClient.SUPABASE_URL}/auth/v1/token?grant_type=password") {
                header("apikey", SupabaseClient.PUBLISHABLE_KEY)
                header("Authorization", "Bearer ${SupabaseClient.PUBLISHABLE_KEY}")
                contentType(ContentType.Application.Json)
                setBody(AuthRequest(email, password))
            }
            val body = response.bodyAsText()
            Log.d("SupabaseAuth", "SignIn Status: ${response.status}, Body: $body")
            response.status.isSuccess()
        } catch (e: Exception) {
            Log.e("SupabaseAuth", "SignIn Error: ${e.message}", e)
            false
        }
    }
}