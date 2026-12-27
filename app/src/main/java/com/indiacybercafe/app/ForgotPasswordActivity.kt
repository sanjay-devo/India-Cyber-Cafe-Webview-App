package com.indiacybercafe.app

import android.os.Bundle
import android.view.View
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.indiacybercafe.app.base.BaseActivity
import com.indiacybercafe.app.databinding.ActivityForgotPasswordBinding
import com.indiacybercafe.app.utils.UserDatabaseHelper

class ForgotPasswordActivity : BaseActivity() {

    private lateinit var binding: ActivityForgotPasswordBinding
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityForgotPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyWindowInsets(binding.root)

        auth = FirebaseAuth.getInstance()

        setupListeners()
    }

    private fun setupListeners() {
        binding.btnSendResetLink.setOnClickListener {
            performPasswordReset()
        }

        binding.tvBackToLogin.setOnClickListener {
            finish()
        }
    }

    private fun performPasswordReset() {
        val input = binding.etRegisteredInput.text.toString().trim()

        if (input.isEmpty()) {
            binding.etRegisteredInput.error = "Enter registered email or mobile number"
            return
        }

        showProgress(true)

        if (input.matches(Regex("^[0-9]{10}$"))) {
            findEmailAndSendReset(input)
        } else {
            sendResetEmail(input)
        }
    }

    private fun findEmailAndSendReset(mobile: String) {
        UserDatabaseHelper.lookupUserByPhone(mobile) { user ->
            if (user != null) {
                if (user.provider == "google" || user.authProvider == "google") {
                    showProgress(false)
                    Toast.makeText(
                        this,
                        "This account was created with Google Sign-In. Please log in using 'Continue with Google'.",
                        Toast.LENGTH_LONG
                    ).show()
                } else if (user.email.isNotEmpty()) {
                    sendResetEmail(user.email)
                } else {
                    showProgress(false)
                    Toast.makeText(this, "No registered email found for this account", Toast.LENGTH_SHORT).show()
                }
            } else {
                showProgress(false)
                Toast.makeText(this, "Mobile number not registered", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun sendResetEmail(email: String) {
        auth.sendPasswordResetEmail(email)
            .addOnCompleteListener { task ->
                showProgress(false)
                if (task.isSuccessful) {
                    Toast.makeText(
                        this,
                        "Password reset link sent to $email. Check your inbox!",
                        Toast.LENGTH_LONG
                    ).show()
                    finish()
                } else {
                    Toast.makeText(
                        this,
                        "Failed: ${task.exception?.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }

    private fun showProgress(show: Boolean) {
        binding.progressBar.visibility = if (show) View.VISIBLE else View.GONE
        binding.btnSendResetLink.isEnabled = !show
    }
}