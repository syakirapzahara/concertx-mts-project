package com.concertx.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.concertx.app.model.Concert
import com.concertx.app.model.Transaction
import com.concertx.app.model.TransactionItem
import com.concertx.app.model.User

/**
 * Central SQLite helper. Implements the ERD:
 *   users(userId PK, username UNIQUE, password, email, phone)
 *   concerts(concertId PK, title, artist, venue, city, latitude, longitude,
 *            date, price, image, description, stock)
 *   transactions(transactionId PK, userId FK, concertId FK, quantity)
 *
 * All create / read / update / delete operations for the app live here.
 */
class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_USERS (
                $COL_USER_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_USERNAME TEXT NOT NULL UNIQUE,
                $COL_PASSWORD TEXT NOT NULL,
                $COL_EMAIL TEXT NOT NULL,
                $COL_PHONE TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_CONCERTS (
                $COL_CONCERT_ID INTEGER PRIMARY KEY,
                $COL_TITLE TEXT NOT NULL,
                $COL_ARTIST TEXT NOT NULL,
                $COL_VENUE TEXT NOT NULL,
                $COL_CITY TEXT NOT NULL,
                $COL_LAT REAL NOT NULL,
                $COL_LNG REAL NOT NULL,
                $COL_DATE TEXT NOT NULL,
                $COL_PRICE INTEGER NOT NULL,
                $COL_IMAGE TEXT NOT NULL,
                $COL_DESC TEXT NOT NULL,
                $COL_STOCK INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_TRANSACTIONS (
                $COL_TRX_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_TRX_USER INTEGER NOT NULL,
                $COL_TRX_CONCERT INTEGER NOT NULL,
                $COL_TRX_QTY INTEGER NOT NULL,
                FOREIGN KEY($COL_TRX_USER) REFERENCES $TABLE_USERS($COL_USER_ID),
                FOREIGN KEY($COL_TRX_CONCERT) REFERENCES $TABLE_CONCERTS($COL_CONCERT_ID)
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_TRANSACTIONS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_CONCERTS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_USERS")
        onCreate(db)
    }

    // ---------------------------------------------------------------------
    // USER CRUD
    // ---------------------------------------------------------------------

    /** Returns true if a user with the given username already exists. */
    fun isUsernameTaken(username: String): Boolean {
        readableDatabase.rawQuery(
            "SELECT 1 FROM $TABLE_USERS WHERE $COL_USERNAME = ?",
            arrayOf(username)
        ).use { c -> return c.moveToFirst() }
    }

    /** Inserts a new user. userId auto-increments. Returns the new row id or -1. */
    fun insertUser(username: String, password: String, email: String, phone: String): Long {
        val values = ContentValues().apply {
            put(COL_USERNAME, username)
            put(COL_PASSWORD, password)
            put(COL_EMAIL, email)
            put(COL_PHONE, phone)
        }
        return writableDatabase.insert(TABLE_USERS, null, values)
    }

    /** Returns the user matching username + password, or null if none. */
    fun getUserByCredentials(username: String, password: String): User? {
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_USERS WHERE $COL_USERNAME = ? AND $COL_PASSWORD = ?",
            arrayOf(username, password)
        ).use { c ->
            if (c.moveToFirst()) return c.toUser()
        }
        return null
    }

    /** Returns the user with the given id, or null. */
    fun getUserById(userId: Int): User? {
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_USERS WHERE $COL_USER_ID = ?",
            arrayOf(userId.toString())
        ).use { c ->
            if (c.moveToFirst()) return c.toUser()
        }
        return null
    }

    // ---------------------------------------------------------------------
    // CONCERT CRUD (cached from the web service)
    // ---------------------------------------------------------------------

    /** Inserts or replaces a concert (used when caching the API response). */
    fun upsertConcert(concert: Concert) {
        val values = ContentValues().apply {
            put(COL_CONCERT_ID, concert.concertId)
            put(COL_TITLE, concert.title)
            put(COL_ARTIST, concert.artist)
            put(COL_VENUE, concert.venue)
            put(COL_CITY, concert.city)
            put(COL_LAT, concert.latitude)
            put(COL_LNG, concert.longitude)
            put(COL_DATE, concert.date)
            put(COL_PRICE, concert.price)
            put(COL_IMAGE, concert.image)
            put(COL_DESC, concert.description)
            put(COL_STOCK, concert.stock)
        }
        writableDatabase.insertWithOnConflict(
            TABLE_CONCERTS, null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    /**
     * Caches the concert list from the API. Preserves local stock for concerts
     * that already exist (so purchases are not wiped on refresh) and inserts
     * brand-new concerts as-is.
     */
    fun cacheConcerts(concerts: List<Concert>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (c in concerts) {
                val existingStock = getConcertStock(c.concertId)
                val toStore = if (existingStock != null) c.copy(stock = existingStock) else c
                upsertConcert(toStore)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun getConcertStock(concertId: Int): Int? {
        readableDatabase.rawQuery(
            "SELECT $COL_STOCK FROM $TABLE_CONCERTS WHERE $COL_CONCERT_ID = ?",
            arrayOf(concertId.toString())
        ).use { c ->
            if (c.moveToFirst()) return c.getInt(0)
        }
        return null
    }

    fun hasConcerts(): Boolean {
        readableDatabase.rawQuery("SELECT 1 FROM $TABLE_CONCERTS LIMIT 1", null).use { c ->
            return c.moveToFirst()
        }
    }

    fun getAllConcerts(): List<Concert> {
        val list = mutableListOf<Concert>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_CONCERTS ORDER BY $COL_DATE ASC", null
        ).use { c ->
            while (c.moveToNext()) list.add(c.toConcert())
        }
        return list
    }

    fun getConcertById(concertId: Int): Concert? {
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_CONCERTS WHERE $COL_CONCERT_ID = ?",
            arrayOf(concertId.toString())
        ).use { c ->
            if (c.moveToFirst()) return c.toConcert()
        }
        return null
    }

    /** Case-insensitive partial search over title, artist, city. */
    fun searchConcerts(keyword: String): List<Concert> {
        val list = mutableListOf<Concert>()
        val like = "%$keyword%"
        readableDatabase.rawQuery(
            """
            SELECT * FROM $TABLE_CONCERTS
            WHERE $COL_TITLE LIKE ? COLLATE NOCASE
               OR $COL_ARTIST LIKE ? COLLATE NOCASE
               OR $COL_CITY LIKE ? COLLATE NOCASE
            ORDER BY $COL_DATE ASC
            """.trimIndent(),
            arrayOf(like, like, like)
        ).use { c ->
            while (c.moveToNext()) list.add(c.toConcert())
        }
        return list
    }

    /** Decrements stock by [quantity] for a concert (never below 0). */
    fun decrementStock(concertId: Int, quantity: Int) {
        writableDatabase.execSQL(
            "UPDATE $TABLE_CONCERTS SET $COL_STOCK = MAX(0, $COL_STOCK - ?) WHERE $COL_CONCERT_ID = ?",
            arrayOf(quantity, concertId)
        )
    }

    // ---------------------------------------------------------------------
    // TRANSACTION CRUD
    // ---------------------------------------------------------------------

    fun insertTransaction(userId: Int, concertId: Int, quantity: Int): Long {
        val values = ContentValues().apply {
            put(COL_TRX_USER, userId)
            put(COL_TRX_CONCERT, concertId)
            put(COL_TRX_QTY, quantity)
        }
        return writableDatabase.insert(TABLE_TRANSACTIONS, null, values)
    }

    /** Transaction list for a user, joined with the concert for display fields. */
    fun getTransactionsForUser(userId: Int): List<TransactionItem> {
        val list = mutableListOf<TransactionItem>()
        readableDatabase.rawQuery(
            """
            SELECT t.$COL_TRX_ID, t.$COL_TRX_CONCERT, t.$COL_TRX_QTY,
                   c.$COL_TITLE, c.$COL_VENUE, c.$COL_DATE, c.$COL_IMAGE
            FROM $TABLE_TRANSACTIONS t
            INNER JOIN $TABLE_CONCERTS c ON t.$COL_TRX_CONCERT = c.$COL_CONCERT_ID
            WHERE t.$COL_TRX_USER = ?
            ORDER BY t.$COL_TRX_ID DESC
            """.trimIndent(),
            arrayOf(userId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    TransactionItem(
                        transactionId = c.getInt(0),
                        concertId = c.getInt(1),
                        quantity = c.getInt(2),
                        title = c.getString(3),
                        venue = c.getString(4),
                        date = c.getString(5),
                        image = c.getString(6)
                    )
                )
            }
        }
        return list
    }

    fun updateTransactionQuantity(transactionId: Int, quantity: Int): Int {
        val values = ContentValues().apply { put(COL_TRX_QTY, quantity) }
        return writableDatabase.update(
            TABLE_TRANSACTIONS, values,
            "$COL_TRX_ID = ?", arrayOf(transactionId.toString())
        )
    }

    fun deleteTransaction(transactionId: Int): Int {
        return writableDatabase.delete(
            TABLE_TRANSACTIONS, "$COL_TRX_ID = ?", arrayOf(transactionId.toString())
        )
    }

    // ---------------------------------------------------------------------
    // Cursor mappers
    // ---------------------------------------------------------------------

    private fun android.database.Cursor.toUser() = User(
        userId = getInt(getColumnIndexOrThrow(COL_USER_ID)),
        username = getString(getColumnIndexOrThrow(COL_USERNAME)),
        password = getString(getColumnIndexOrThrow(COL_PASSWORD)),
        email = getString(getColumnIndexOrThrow(COL_EMAIL)),
        phone = getString(getColumnIndexOrThrow(COL_PHONE))
    )

    private fun android.database.Cursor.toConcert() = Concert(
        concertId = getInt(getColumnIndexOrThrow(COL_CONCERT_ID)),
        title = getString(getColumnIndexOrThrow(COL_TITLE)),
        artist = getString(getColumnIndexOrThrow(COL_ARTIST)),
        venue = getString(getColumnIndexOrThrow(COL_VENUE)),
        city = getString(getColumnIndexOrThrow(COL_CITY)),
        latitude = getDouble(getColumnIndexOrThrow(COL_LAT)),
        longitude = getDouble(getColumnIndexOrThrow(COL_LNG)),
        date = getString(getColumnIndexOrThrow(COL_DATE)),
        price = getLong(getColumnIndexOrThrow(COL_PRICE)),
        image = getString(getColumnIndexOrThrow(COL_IMAGE)),
        description = getString(getColumnIndexOrThrow(COL_DESC)),
        stock = getInt(getColumnIndexOrThrow(COL_STOCK))
    )

    companion object {
        const val DB_NAME = "concertx.db"
        const val DB_VERSION = 1

        const val TABLE_USERS = "users"
        const val COL_USER_ID = "userId"
        const val COL_USERNAME = "username"
        const val COL_PASSWORD = "password"
        const val COL_EMAIL = "email"
        const val COL_PHONE = "phone"

        const val TABLE_CONCERTS = "concerts"
        const val COL_CONCERT_ID = "concertId"
        const val COL_TITLE = "title"
        const val COL_ARTIST = "artist"
        const val COL_VENUE = "venue"
        const val COL_CITY = "city"
        const val COL_LAT = "latitude"
        const val COL_LNG = "longitude"
        const val COL_DATE = "date"
        const val COL_PRICE = "price"
        const val COL_IMAGE = "image"
        const val COL_DESC = "description"
        const val COL_STOCK = "stock"

        const val TABLE_TRANSACTIONS = "transactions"
        const val COL_TRX_ID = "transactionId"
        const val COL_TRX_USER = "userId"
        const val COL_TRX_CONCERT = "concertId"
        const val COL_TRX_QTY = "quantity"
    }
}
