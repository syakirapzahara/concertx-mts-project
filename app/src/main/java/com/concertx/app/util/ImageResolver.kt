package com.concertx.app.util

import android.content.Context

/**
 * Maps a concert's `image` field (e.g. "lany") to a local drawable resource id.
 * The poster images ship in res/drawable (lany, niki, tulus). Unknown names
 * fall back to a placeholder so the list never crashes.
 */
object ImageResolver {

    fun posterResId(context: Context, imageName: String): Int {
        val id = context.resources.getIdentifier(
            imageName, "drawable", context.packageName
        )
        return if (id != 0) id else {
            context.resources.getIdentifier(
                "poster_placeholder", "drawable", context.packageName
            )
        }
    }
}
