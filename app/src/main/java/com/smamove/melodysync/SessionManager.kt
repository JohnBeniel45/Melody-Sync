package com.smamove.melodysync

import android.content.Context

object SessionManager {
    private const val PREF_NAME = "melodysync_session"
    private const val KEY_EMAIL = "user_email"
    private const val KEY_IS_GUEST = "is_guest"

    fun saveUserSession(context: Context, email: String) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_EMAIL, email)
            .putBoolean(KEY_IS_GUEST, false)
            .apply()
    }

    fun saveGuestSession(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_EMAIL, "Guest Musician")
            .putBoolean(KEY_IS_GUEST, true)
            .apply()
    }

    fun getUserEmail(context: Context): String? {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_EMAIL, null)
    }

    fun isGuest(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_IS_GUEST, false)
    }

    fun clearSession(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }
}