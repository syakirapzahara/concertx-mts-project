package com.concertx.app.model

/**
 * Represents a concert, mapped to the "concerts" table.
 * Data originates from the JSON web service and is cached locally in SQLite.
 */
data class Concert(
    val concertId: Int,
    val title: String,
    val artist: String,
    val venue: String,
    val city: String,
    val latitude: Double,
    val longitude: Double,
    val date: String,
    val price: Long,
    val image: String,
    val description: String,
    val stock: Int
)
