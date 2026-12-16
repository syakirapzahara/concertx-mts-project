package com.concertx.app.ui.auth

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.concertx.app.data.DatabaseHelper
import com.concertx.app.data.SessionManager
import com.concertx.app.databinding.ActivityLoginBinding
import com.concertx.app.model.User
import com.concertx.app.ui.home.HomeActivity
import com.concertx.app.util.OtpManager
import com.concertx.app.util.SmsHelper

/**
 * Login Page.
 * Validates credentials against SQLite, then generates and sends an OTP via
 * the SMS Manager API before redirecting to the OTP Page.
 */
class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var db: DatabaseHelper
    private lateinit var session: SessionManager

    // The user that passed credential validation, pending OTP.
    private var pendingUser: User? = null

    private val smsPermissionLauncher =
        registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
        ) { _ ->
            // Whether granted or not, we continue: SmsHelper falls back gracefully.
            proceedWithOtp()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = DatabaseHelper.getInstance(this)
        session = SessionManager(this)

        // If a valid session already exists in SQLite, skip straight to Home.
        if (session.hasValidSession(db)) {
            goHome()
            return
        }

        binding.btnLogin.setOnClickListener { attemptLogin() }
        binding.tvToRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun attemptLogin() {
        val username = binding.etUsername.text.toString().trim()
        val password = binding.etPassword.text.toString()

        // Validation: username filled.
        if (username.isEmpty()) {
            toast("Username must be filled")
            return
        }
        // Validation: password filled.
        if (password.isEmpty()) {
            toast("Password must be filled")
            return
        }
        // Validation: credentials registered in the database.
        val user = db.getUserByCredentials(username, password)
        if (user == null) {
            toast("Username or password is incorrect")
            return
        }

        pendingUser = user
        ensureSmsPermissionThenOtp()
    }

    private fun ensureSmsPermissionThenOtp() {
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            proceedWithOtp()
        } else {
            smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
        }
    }

    private fun proceedWithOtp() {
        val user = pendingUser ?: return
        // Generate a fresh six-digit OTP and send it via SMS.
        val code = OtpManager.startNewFlow()
        SmsHelper.sendOtp(this, user.phone, code)

        // Redirect to the OTP Page, passing the user id to start a session later.
        val intent = Intent(this, OtpActivity::class.java).apply {
            putExtra(OtpActivity.EXTRA_USER_ID, user.userId)
            putExtra(OtpActivity.EXTRA_PHONE, user.phone)
        }
        startActivity(intent)
    }

    private fun goHome() {
        startActivity(Intent(this, HomeActivity::class.java))
        finish()
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
