package com.concertx.app.data

import android.content.Context

/**
 * Stores the logged-in user's session using SharedPreferences.
 * A session starts after a successful OTP and is cleared on logout.
 */
class SessionManager(context: Context) {

    private val prefs =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun startSession(userId: Int) {
        prefs.edit().putInt(KEY_USER_ID, userId).apply()
    }

    fun getUserId(): Int = prefs.getInt(KEY_USER_ID, -1)

    fun isLoggedIn(): Boolean = getUserId() != -1

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS = "concertx_session"
        private const val KEY_USER_ID = "user_id"
    }
}
