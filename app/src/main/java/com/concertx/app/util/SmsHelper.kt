package com.concertx.app.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SmsManager
import android.widget.Toast
import androidx.core.content.ContextCompat

/**
 * Sends the OTP code to the user's registered phone number using the
 * Android SMS Manager API.
 *
 * SEND_SMS is a dangerous permission; the caller is responsible for requesting
 * it at runtime. If the permission is not granted (for example on an emulator
 * without SMS), we fall back to showing the code in a Toast so the OTP flow
 * remains demonstrable, and return false so callers know a real SMS was not sent.
 */
object SmsHelper {

    fun sendOtp(context: Context, phoneNumber: String, code: String): Boolean {
        val message = "Your ConcertX OTP code is $code. It expires in 3 minutes."

        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED

        if (!granted) {
            Toast.makeText(
                context,
                "SMS permission not granted. OTP (demo): $code",
                Toast.LENGTH_LONG
            ).show()
            return false
        }

        return try {
            @Suppress("DEPRECATION")
            val smsManager = SmsManager.getDefault()
            smsManager.sendTextMessage(phoneNumber, null, message, null, null)
            true
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Failed to send SMS. OTP (demo): $code",
                Toast.LENGTH_LONG
            ).show()
            false
        }
    }
}
