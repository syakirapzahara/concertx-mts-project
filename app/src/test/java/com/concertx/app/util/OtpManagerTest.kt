package com.concertx.app.util

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OtpManagerTest {

    private var fakeNow = 1_000_000L

    @Before
    fun setUp() {
        fakeNow = 1_000_000L
        OtpManager.nowProvider = { fakeNow }
        OtpManager.clear()
    }

    @After
    fun tearDown() {
        OtpManager.nowProvider = { System.currentTimeMillis() }
        OtpManager.clear()
    }

    @Test
    fun startNewFlow_generatesSixDigitCodeAndResetsResendAttempts() {
        val code = OtpManager.startNewFlow()
        assertEquals(6, code.length)
        assertTrue(code.all { it.isDigit() })
        assertEquals(OtpManager.MAX_RESEND, OtpManager.resendAttemptsLeft())
        assertTrue(OtpManager.isValid(code))
        assertFalse(OtpManager.isValid("000000".takeIf { it != code } ?: "999999"))
    }

    @Test
    fun otpExpiresAfterThreeMinutes() {
        val code = OtpManager.startNewFlow()

        // Exactly at 3 minutes boundary is still valid.
        fakeNow += OtpManager.EXPIRY_MS
        assertFalse(OtpManager.isExpired())
        assertTrue(OtpManager.isValid(code))

        // 1ms past 3 minutes is expired.
        fakeNow += 1L
        assertTrue(OtpManager.isExpired())
        assertFalse(OtpManager.isValid(code))
    }

    @Test
    fun resendAllowsMaxThreeAttemptsAndResetsExpiry() {
        OtpManager.startNewFlow()
        fakeNow += OtpManager.EXPIRY_MS + 10_000L
        assertTrue(OtpManager.isExpired())

        // Attempt 1..3 succeed and refresh expiry.
        repeat(OtpManager.MAX_RESEND) { idx ->
            val resent = OtpManager.resend()
            assertNotNull(resent)
            assertEquals(6, resent!!.length)
            assertFalse(OtpManager.isExpired())
            assertTrue(OtpManager.isValid(resent))
            assertEquals(OtpManager.MAX_RESEND - (idx + 1), OtpManager.resendAttemptsLeft())
        }

        // 4th attempt is rejected.
        assertNull(OtpManager.resend())
        assertEquals(0, OtpManager.resendAttemptsLeft())
    }

    @Test
    fun clearInvalidatesCode() {
        val code = OtpManager.startNewFlow()
        OtpManager.clear()
        assertFalse(OtpManager.isValid(code))
        assertTrue(OtpManager.isExpired())
    }
}
