package com.concertx.app.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import android.widget.Toast
import androidx.core.content.ContextCompat

/**
 * Sends the OTP code to the user's registered phone number using the
 * Android SMS Manager API (compatible through Android SDK API 37).
 *
 * SEND_SMS is a runtime permission requested by the caller. If permission is
 * denied or the device has no telephony service, falls back to displaying the
 * OTP in a Toast so the flow remains testable without crashing.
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
            val smsManager: SmsManager? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }

            if (smsManager == null) {
                Toast.makeText(
                    context,
                    "SMS service unavailable. OTP (demo): $code",
                    Toast.LENGTH_LONG
                ).show()
                return false
            }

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
