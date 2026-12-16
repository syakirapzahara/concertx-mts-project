package com.concertx.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.concertx.app.model.Concert
import com.concertx.app.model.TransactionItem
import com.concertx.app.model.User

/**
 * Central SQLite helper implementing Figure 1 ERD:
 *   Users(UserID PK, Email, Username UNIQUE, PhoneNumber, Password)
 *   Concerts(ConcertID PK, Title, Artist, Venue, City, Latitude, Longitude,
 *            Date, Price, Image, Description, Stock)
 *   "Transaction"(TransactionID PK, UserId FK, ConcertId FK, Quantity)
 *
 * Note: "Transaction" is a reserved keyword in SQLite, so it is always quoted
 * in SQL statements to match the ERD name safely without syntax errors.
 */
class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_USERS (
                $COL_USER_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_EMAIL TEXT NOT NULL,
                $COL_USERNAME TEXT NOT NULL UNIQUE,
                $COL_PHONE TEXT NOT NULL,
                $COL_PASSWORD TEXT NOT NULL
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
                FOREIGN KEY($COL_TRX_USER) REFERENCES $TABLE_USERS($COL_USER_ID) ON DELETE CASCADE,
                FOREIGN KEY($COL_TRX_CONCERT) REFERENCES $TABLE_CONCERTS($COL_CONCERT_ID) ON DELETE CASCADE
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Drop both current ERD table names and legacy v1 table names cleanly.
        db.execSQL("DROP TABLE IF EXISTS $TABLE_TRANSACTIONS")
        db.execSQL("DROP TABLE IF EXISTS transactions")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_CONCERTS")
        db.execSQL("DROP TABLE IF EXISTS concerts")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_USERS")
        db.execSQL("DROP TABLE IF EXISTS users")
        onCreate(db)
    }

    // ---------------------------------------------------------------------
    // USER CRUD
    // ---------------------------------------------------------------------

    /** Returns true if a user with the given username already exists (case-insensitive). */
    fun isUsernameTaken(username: String): Boolean {
        readableDatabase.rawQuery(
            "SELECT 1 FROM $TABLE_USERS WHERE $COL_USERNAME = ? COLLATE NOCASE LIMIT 1",
            arrayOf(username)
        ).use { c -> return c.moveToFirst() }
    }

    /** Inserts a new user. UserID auto-increments. Returns the new row id or -1. */
    fun insertUser(username: String, password: String, email: String, phone: String): Long {
        val values = ContentValues().apply {
            put(COL_EMAIL, email)
            put(COL_USERNAME, username)
            put(COL_PHONE, phone)
            put(COL_PASSWORD, password)
        }
        return writableDatabase.insert(TABLE_USERS, null, values)
    }

    /** Returns the user matching username + password, or null if none. */
    fun getUserByCredentials(username: String, password: String): User? {
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_USERS WHERE $COL_USERNAME = ? AND $COL_PASSWORD = ? LIMIT 1",
            arrayOf(username, password)
        ).use { c ->
            if (c.moveToFirst()) return c.toUser()
        }
        return null
    }

    /** Returns the user with the given UserID, or null. */
    fun getUserById(userId: Int): User? {
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_USERS WHERE $COL_USER_ID = ? LIMIT 1",
            arrayOf(userId.toString())
        ).use { c ->
            if (c.moveToFirst()) return c.toUser()
        }
        return null
    }

    // ---------------------------------------------------------------------
    // CONCERT CRUD (cached from the web service)
    // ---------------------------------------------------------------------

    /** Inserts or updates a concert without deleting existing foreign-key rows. */
    fun upsertConcert(concert: Concert) {
        upsertConcert(writableDatabase, concert)
    }

    private fun upsertConcert(db: SQLiteDatabase, concert: Concert) {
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
        // Use UPDATE-then-INSERT instead of CONFLICT_REPLACE so ON DELETE CASCADE
        // on "Transaction" is never triggered when refreshing cached concerts.
        val updated = db.update(
            TABLE_CONCERTS,
            values,
            "$COL_CONCERT_ID = ?",
            arrayOf(concert.concertId.toString())
        )
        if (updated == 0) {
            db.insert(TABLE_CONCERTS, null, values)
        }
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
                val existingStock = getConcertStock(db, c.concertId)
                val toStore = if (existingStock != null) c.copy(stock = existingStock) else c
                upsertConcert(db, toStore)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun getConcertStock(db: SQLiteDatabase, concertId: Int): Int? {
        db.rawQuery(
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
            "SELECT * FROM $TABLE_CONCERTS ORDER BY $COL_DATE ASC",
            null
        ).use { c ->
            while (c.moveToNext()) list.add(c.toConcert())
        }
        return list
    }

    fun getConcertById(concertId: Int): Concert? {
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_CONCERTS WHERE $COL_CONCERT_ID = ? LIMIT 1",
            arrayOf(concertId.toString())
        ).use { c ->
            if (c.moveToFirst()) return c.toConcert()
        }
        return null
    }

    /** Case-insensitive partial search over Title, Artist, or City. */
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

    /** Increments stock by [quantity] for a concert (e.g. when restoring tickets). */
    fun incrementStock(concertId: Int, quantity: Int) {
        writableDatabase.execSQL(
            "UPDATE $TABLE_CONCERTS SET $COL_STOCK = $COL_STOCK + ? WHERE $COL_CONCERT_ID = ?",
            arrayOf(quantity, concertId)
        )
    }

    // ---------------------------------------------------------------------
    // TRANSACTION CRUD
    // ---------------------------------------------------------------------

    /**
     * Atomically verifies available stock, inserts a new transaction, and
     * decrements the concert's stock in a single SQLite transaction.
     * Returns true if the purchase succeeded, false if stock was insufficient.
     */
    fun purchaseTickets(userId: Int, concertId: Int, quantity: Int): Boolean {
        if (quantity <= 0) return false
        val db = writableDatabase
        db.beginTransaction()
        try {
            val stock = getConcertStock(db, concertId) ?: return false
            if (quantity > stock) return false

            val values = ContentValues().apply {
                put(COL_TRX_USER, userId)
                put(COL_TRX_CONCERT, concertId)
                put(COL_TRX_QTY, quantity)
            }
            val rowId = db.insert(TABLE_TRANSACTIONS, null, values)
            if (rowId == -1L) return false

            db.execSQL(
                "UPDATE $TABLE_CONCERTS SET $COL_STOCK = $COL_STOCK - ? WHERE $COL_CONCERT_ID = ?",
                arrayOf(quantity, concertId)
            )
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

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

    /** Updates transaction quantity and keeps concert stock in sync safely. */
    fun updateTransactionQuantity(transactionId: Int, newQuantity: Int): Int {
        val db = writableDatabase
        db.beginTransaction()
        try {
            var concertId = -1
            var oldQuantity = 0
            db.rawQuery(
                "SELECT $COL_TRX_CONCERT, $COL_TRX_QTY FROM $TABLE_TRANSACTIONS WHERE $COL_TRX_ID = ?",
                arrayOf(transactionId.toString())
            ).use { c ->
                if (c.moveToFirst()) {
                    concertId = c.getInt(0)
                    oldQuantity = c.getInt(1)
                }
            }
            if (concertId == -1) return 0

            val values = ContentValues().apply { put(COL_TRX_QTY, newQuantity) }
            val rows = db.update(
                TABLE_TRANSACTIONS,
                values,
                "$COL_TRX_ID = ?",
                arrayOf(transactionId.toString())
            )
            if (rows > 0) {
                val delta = newQuantity - oldQuantity
                if (delta != 0) {
                    db.execSQL(
                        "UPDATE $TABLE_CONCERTS SET $COL_STOCK = MAX(0, $COL_STOCK - ?) WHERE $COL_CONCERT_ID = ?",
                        arrayOf(delta, concertId)
                    )
                }
            }
            db.setTransactionSuccessful()
            return rows
        } finally {
            db.endTransaction()
        }
    }

    /** Deletes a transaction and restores its booked quantity back to the concert stock. */
    fun deleteTransaction(transactionId: Int): Int {
        val db = writableDatabase
        db.beginTransaction()
        try {
            var concertId = -1
            var quantity = 0
            db.rawQuery(
                "SELECT $COL_TRX_CONCERT, $COL_TRX_QTY FROM $TABLE_TRANSACTIONS WHERE $COL_TRX_ID = ?",
                arrayOf(transactionId.toString())
            ).use { c ->
                if (c.moveToFirst()) {
                    concertId = c.getInt(0)
                    quantity = c.getInt(1)
                }
            }

            val rows = db.delete(
                TABLE_TRANSACTIONS,
                "$COL_TRX_ID = ?",
                arrayOf(transactionId.toString())
            )
            if (rows > 0 && concertId != -1 && quantity > 0) {
                db.execSQL(
                    "UPDATE $TABLE_CONCERTS SET $COL_STOCK = $COL_STOCK + ? WHERE $COL_CONCERT_ID = ?",
                    arrayOf(quantity, concertId)
                )
            }
            db.setTransactionSuccessful()
            return rows
        } finally {
            db.endTransaction()
        }
    }

    // ---------------------------------------------------------------------
    // Cursor mappers
    // ---------------------------------------------------------------------

    private fun Cursor.toUser() = User(
        userId = getInt(getColumnIndexOrThrow(COL_USER_ID)),
        username = getString(getColumnIndexOrThrow(COL_USERNAME)),
        password = getString(getColumnIndexOrThrow(COL_PASSWORD)),
        email = getString(getColumnIndexOrThrow(COL_EMAIL)),
        phone = getString(getColumnIndexOrThrow(COL_PHONE))
    )

    private fun Cursor.toConcert() = Concert(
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
        const val DB_VERSION = 2

        // Table & column names match Figure 1 ERD exactly.
        const val TABLE_USERS = "Users"
        const val COL_USER_ID = "UserID"
        const val COL_EMAIL = "Email"
        const val COL_USERNAME = "Username"
        const val COL_PHONE = "PhoneNumber"
        const val COL_PASSWORD = "Password"

        const val TABLE_CONCERTS = "Concerts"
        const val COL_CONCERT_ID = "ConcertID"
        const val COL_TITLE = "Title"
        const val COL_ARTIST = "Artist"
        const val COL_VENUE = "Venue"
        const val COL_CITY = "City"
        const val COL_LAT = "Latitude"
        const val COL_LNG = "Longitude"
        const val COL_DATE = "Date"
        const val COL_PRICE = "Price"
        const val COL_IMAGE = "Image"
        const val COL_DESC = "Description"
        const val COL_STOCK = "Stock"

        const val TABLE_TRANSACTIONS = "\"Transaction\""
        const val COL_TRX_ID = "TransactionID"
        const val COL_TRX_USER = "UserId"
        const val COL_TRX_CONCERT = "ConcertId"
        const val COL_TRX_QTY = "Quantity"

        @Volatile
        private var instance: DatabaseHelper? = null

        fun getInstance(context: Context): DatabaseHelper =
            instance ?: synchronized(this) {
                instance ?: DatabaseHelper(context.applicationContext).also { instance = it }
            }
    }
}
