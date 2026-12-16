package com.concertx.app.util

import java.text.NumberFormat
import java.util.Locale

/** Formatting helpers shared across screens. */
object Formats {

    private val rupiah: NumberFormat =
        NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID")).apply {
            maximumFractionDigits = 0
        }

    fun rupiah(amount: Long): String = rupiah.format(amount)
}
