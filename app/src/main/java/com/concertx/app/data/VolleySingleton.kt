package com.concertx.app.data

import android.content.Context
import com.android.volley.RequestQueue
import com.android.volley.toolbox.Volley

/** Application-wide Volley request queue. */
class VolleySingleton private constructor(context: Context) {

    val requestQueue: RequestQueue by lazy {
        Volley.newRequestQueue(context.applicationContext)
    }

    companion object {
        @Volatile
        private var instance: VolleySingleton? = null

        fun getInstance(context: Context): VolleySingleton =
            instance ?: synchronized(this) {
                instance ?: VolleySingleton(context).also { instance = it }
            }
    }
}
