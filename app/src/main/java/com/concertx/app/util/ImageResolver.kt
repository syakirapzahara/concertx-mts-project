package com.concertx.app.util

import android.content.Context
import android.widget.ImageView
import com.bumptech.glide.Glide
import com.concertx.app.R

/**
 * Loads a concert poster from either a local drawable name (e.g. "lany", "niki", "tulus")
 * or an HTTP/HTTPS URL via Glide, falling back cleanly to a placeholder.
 */
object ImageResolver {

    fun posterResId(context: Context, imageName: String): Int {
        val normalized = imageName.trim().lowercase().substringBeforeLast('.')
        val id = context.resources.getIdentifier(
            normalized, "drawable", context.packageName
        )
        return if (id != 0) id else R.drawable.poster_placeholder
    }

    fun loadPoster(imageView: ImageView, imageSource: String) {
        val trimmed = imageSource.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            Glide.with(imageView)
                .load(trimmed)
                .placeholder(R.drawable.poster_placeholder)
                .error(R.drawable.poster_placeholder)
                .centerCrop()
                .into(imageView)
        } else {
            imageView.setImageResource(posterResId(imageView.context, trimmed))
        }
    }
}
