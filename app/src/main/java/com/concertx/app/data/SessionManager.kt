package com.concertx.app.data

import android.content.Context

/**
 * Stores the logged-in user's session using SharedPreferences.
 * A session starts after a successful OTP verification and is cleared on logout.
 */
class SessionManager(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun startSession(userId: Int) {
        prefs.edit().putInt(KEY_USER_ID, userId).apply()
    }

    fun getUserId(): Int = prefs.getInt(KEY_USER_ID, NO_USER)

    fun isLoggedIn(): Boolean = getUserId() != NO_USER

    /**
     * Verifies that a saved session still points to an existing user in SQLite.
     * Clears any stale session automatically (e.g. after a database upgrade).
     */
    fun hasValidSession(db: DatabaseHelper): Boolean {
        val userId = getUserId()
        if (userId == NO_USER) return false
        val exists = db.getUserById(userId) != null
        if (!exists) clear()
        return exists
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS = "concertx_session"
        private const val KEY_USER_ID = "user_id"
        private const val NO_USER = -1
    }
}
