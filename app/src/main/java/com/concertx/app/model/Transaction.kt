package com.concertx.app.model

/**
 * Represents a ticket purchase, mapped to the "transactions" table.
 * Links a user to a concert with a quantity.
 */
data class Transaction(
    val transactionId: Int = 0,
    val userId: Int,
    val concertId: Int,
    val quantity: Int
)

/**
 * A transaction joined with its concert, used to render the transaction list
 * (poster, title, venue, date come from the concert).
 */
data class TransactionItem(
    val transactionId: Int,
    val concertId: Int,
    val quantity: Int,
    val title: String,
    val venue: String,
    val date: String,
    val image: String
)
