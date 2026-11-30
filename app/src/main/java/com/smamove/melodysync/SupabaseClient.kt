package com.smamove.melodysync

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

object SupabaseClient {
    const val SUPABASE_URL = "https://dgtmeohltmyxvnttzrwy.supabase.co"
    const val PUBLISHABLE_KEY = "sb_publishable_RlqUt8FaOEQs8LRhigEQ5g_lQibHsVP" // Paste your full publishable key from the previous screen here

    val httpClient = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                isLenient = true
            })
        }
    }
}