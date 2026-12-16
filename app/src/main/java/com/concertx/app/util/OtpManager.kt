package com.concertx.app.util

import kotlin.random.Random

/**
 * Generates and validates OTP codes.
 *
 * - A code is six random digits (000000–999999).
 * - A code expires 3 minutes after it is sent.
 * - Resending is limited to a maximum of three attempts per login and the
 *   cooldown between resends is 30 seconds (enforced by OtpActivity).
 */
object OtpManager {

    const val EXPIRY_MS = 3 * 60 * 1000L        // 3 minutes
    const val RESEND_COOLDOWN_MS = 30 * 1000L   // 30 seconds
    const val MAX_RESEND = 3

    internal var nowProvider: () -> Long = { System.currentTimeMillis() }

    private var currentCode: String = ""
    private var generatedAt: Long = 0L
    private var resendCount: Int = 0

    /** Generates a fresh six-digit code and resets expiry. */
    fun generate(): String {
        currentCode = Random.nextInt(0, 1_000_000).toString().padStart(6, '0')
        generatedAt = nowProvider()
        return currentCode
    }

    /** Begins a new login OTP flow: fresh code, resend counter reset. */
    fun startNewFlow(): String {
        resendCount = 0
        return generate()
    }

    /**
     * Regenerates a code for a resend if attempts remain.
     * Returns the new code, or null if the resend limit has been reached.
     */
    fun resend(): String? {
        if (resendCount >= MAX_RESEND) return null
        resendCount++
        return generate()
    }

    fun resendAttemptsLeft(): Int = (MAX_RESEND - resendCount).coerceAtLeast(0)

    fun isExpired(): Boolean =
        currentCode.isEmpty() || (nowProvider() - generatedAt > EXPIRY_MS)

    /** True when [input] matches the current code and it has not expired. */
    fun isValid(input: String): Boolean =
        currentCode.isNotEmpty() && input == currentCode && !isExpired()

    /** Clears active OTP state after successful verification. */
    fun clear() {
        currentCode = ""
        generatedAt = 0L
        resendCount = 0
    }
}
