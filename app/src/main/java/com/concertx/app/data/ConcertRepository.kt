package com.concertx.app.data

import android.content.Context
import com.android.volley.Request
import com.android.volley.toolbox.JsonArrayRequest
import com.concertx.app.model.Concert
import org.json.JSONArray

/**
 * Fetches concert data from the JSON web service using Volley, parses it, and
 * caches it in SQLite. The rest of the app reads concerts from SQLite only.
 */
class ConcertRepository(private val context: Context) {

    private val db = DatabaseHelper.getInstance(context)

    /**
     * Fetches the concert list from the web service, parses each object,
     * caches the result in SQLite, then calls [onSuccess]. On any network or
     * parse error, [onError] is called with a readable message.
     */
    fun fetchAndCacheConcerts(
        tag: Any = REQUEST_TAG,
        onSuccess: (List<Concert>) -> Unit,
        onError: (String) -> Unit
    ) {
        val request = JsonArrayRequest(
            Request.Method.GET,
            CONCERTS_URL,
            null,
            { response ->
                try {
                    val concerts = parse(response)
                    db.cacheConcerts(concerts)
                    onSuccess(db.getAllConcerts())
                } catch (e: Exception) {
                    onError("Failed to parse concert data: ${e.message}")
                }
            },
            { error ->
                onError("Failed to load concerts: ${error.message ?: "network error"}")
            }
        ).apply {
            this.tag = tag
        }
        VolleySingleton.getInstance(context).requestQueue.add(request)
    }

    /** Cancels any in-flight requests associated with [tag]. */
    fun cancelRequests(tag: Any = REQUEST_TAG) {
        VolleySingleton.getInstance(context).requestQueue.cancelAll(tag)
    }

    /** Parses the JSON array into Concert objects. */
    private fun parse(array: JSONArray): List<Concert> {
        val list = mutableListOf<Concert>()
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            list.add(
                Concert(
                    concertId = o.getInt("concertId"),
                    title = o.getString("title"),
                    artist = o.getString("artist"),
                    venue = o.getString("venue"),
                    city = o.getString("city"),
                    latitude = o.getDouble("latitude"),
                    longitude = o.getDouble("longitude"),
                    date = o.getString("date"),
                    price = o.getLong("price"),
                    image = o.getString("image"),
                    description = o.getString("description"),
                    stock = o.getInt("stock")
                )
            )
        }
        return list
    }

    companion object {
        const val REQUEST_TAG = "concertx_fetch_concerts"
        const val CONCERTS_URL =
            "https://gist.githubusercontent.com/axelkrnwn/31139c9cfee4aca4acee3a36907a8c7e/raw/f4be1d6783d4331363e92b1bc450bf77259ea07c/concertx.json"
    }
}
