package com.concertx.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.concertx.app.data.SessionManager
import com.concertx.app.databinding.ActivityOtpBinding
import com.concertx.app.ui.home.HomeActivity
import com.concertx.app.util.OtpManager
import com.concertx.app.util.SmsHelper

/**
 * OTP Page.
 * Validates the typed code against the generated OTP (must match and not be
 * expired), supports resend with a 30-second cooldown and a max of 3 attempts,
 * then starts the session and redirects to the Home Page.
 */
class OtpActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOtpBinding
    private lateinit var session: SessionManager

    private var userId: Int = -1
    private var phone: String = ""
    private var cooldownTimer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOtpBinding.inflate(layoutInflater)
        setContentView(binding.root)

        session = SessionManager(this)
        userId = intent.getIntExtra(EXTRA_USER_ID, -1)
        phone = intent.getStringExtra(EXTRA_PHONE).orEmpty()

        if (userId == -1) {
            finish()
            return
        }

        updateResendInfo()
        binding.btnSubmit.setOnClickListener { submitCode() }
        binding.tvResend.setOnClickListener { resendCode() }
    }

    private fun submitCode() {
        val code = binding.etOtp.text.toString().trim()

        // Validation: OTP field filled.
        if (code.isEmpty()) {
            toast("Please enter the OTP code")
            return
        }
        // Validation: code matches and has not expired.
        if (!OtpManager.isValid(code)) {
            if (OtpManager.isExpired()) {
                toast("The code has expired. Please resend")
            } else {
                toast("Incorrect OTP code")
            }
            return
        }

        // Start the session and go to Home.
        session.startSession(userId)
        val intent = Intent(this, HomeActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun resendCode() {
        val newCode = OtpManager.resend()
        if (newCode == null) {
            toast("Resend limit reached (max ${OtpManager.MAX_RESEND} per login)")
            binding.tvResend.isEnabled = false
            return
        }
        SmsHelper.sendOtp(this, phone, newCode)
        toast("A new code has been sent")
        startCooldown()
        updateResendInfo()
    }

    /** Disables the resend link for a 30-second cooldown with a live countdown. */
    private fun startCooldown() {
        binding.tvResend.isEnabled = false
        cooldownTimer?.cancel()
        cooldownTimer = object : CountDownTimer(OtpManager.RESEND_COOLDOWN_MS, 1000) {
            override fun onTick(msLeft: Long) {
                val seconds = (msLeft / 1000) + 1
                binding.tvResend.text = "Resend Code (${seconds}s)"
            }

            override fun onFinish() {
                binding.tvResend.text = getString(com.concertx.app.R.string.resend_code)
                binding.tvResend.isEnabled = OtpManager.resendAttemptsLeft() > 0
            }
        }.start()
    }

    private fun updateResendInfo() {
        val left = OtpManager.resendAttemptsLeft()
        binding.tvOtpInfo.text =
            "We sent a 6-digit code to your phone.\nResend attempts left: $left"
    }

    override fun onDestroy() {
        cooldownTimer?.cancel()
        super.onDestroy()
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    companion object {
        const val EXTRA_USER_ID = "extra_user_id"
        const val EXTRA_PHONE = "extra_phone"
    }
}
