package com.concertx.app.model

/**
 * Represents a registered user, mapped to the "users" table.
 * userId auto-increments as required by the case.
 */
data class User(
    val userId: Int = 0,
    val username: String,
    val password: String,
    val email: String,
    val phone: String
)
