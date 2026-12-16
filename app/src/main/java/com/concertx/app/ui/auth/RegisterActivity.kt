package com.concertx.app.ui.auth

import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.concertx.app.data.DatabaseHelper
import com.concertx.app.databinding.ActivityRegisterBinding

/**
 * Register Page.
 * Validates all registration rules, stores a new user in SQLite (userId
 * auto-increments), then returns the user to the Login Page.
 */
class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private lateinit var db: DatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = DatabaseHelper.getInstance(this)

        binding.btnRegister.setOnClickListener { attemptRegister() }
        binding.tvToLogin.setOnClickListener { finish() } // back to Login
    }

    private fun attemptRegister() {
        val username = binding.etUsername.text.toString().trim()
        val password = binding.etPassword.text.toString()
        val email = binding.etEmail.text.toString().trim()
        val phone = binding.etPhone.text.toString().trim()

        // Validation: all fields filled.
        if (username.isEmpty() || password.isEmpty() || email.isEmpty() || phone.isEmpty()) {
            toast("All fields must be filled")
            return
        }
        // Validation: username unique.
        if (db.isUsernameTaken(username)) {
            toast("Username is already registered")
            return
        }
        // Validation: password length at least five characters.
        if (password.length < 5) {
            toast("Password must be at least 5 characters")
            return
        }
        // Validation: valid email format (contains '@' and a domain).
        if (!email.contains("@") || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            toast("Please enter a valid email address")
            return
        }
        // Validation: phone is digits only, length 10-13.
        if (!phone.all { it.isDigit() } || phone.length < 10 || phone.length > 13) {
            toast("Phone number must be 10-13 digits")
            return
        }

        // Store the user. userId auto-increments in the database.
        val id = db.insertUser(username, password, email, phone)
        if (id == -1L) {
            toast("Registration failed. Please try again")
            return
        }

        toast("Registration successful. Please log in")
        finish() // return to the Login Page
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
