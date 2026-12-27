package com.indiacybercafe.app

import android.os.Bundle
import android.view.View
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.indiacybercafe.app.base.BaseActivity
import com.indiacybercafe.app.databinding.ActivityForgotPasswordBinding
import com.indiacybercafe.app.models.User

class ForgotPasswordActivity : BaseActivity() {

    private lateinit var binding: ActivityForgotPasswordBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityForgotPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyWindowInsets(binding.root)

        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance()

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
        database.getReference("users")
            .orderByChild("mobileNumber")
            .equalTo(mobile)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (snapshot.exists()) {
                        var emailFound: String? = null
                        for (child in snapshot.children) {
                            val user = child.getValue(User::class.java)
                            if (user != null && user.email.isNotEmpty()) {
                                emailFound = user.email
                                break
                            }
                        }
                        if (emailFound != null) {
                            sendResetEmail(emailFound)
                        } else {
                            showProgress(false)
                            Toast.makeText(this@ForgotPasswordActivity, "No account linked to this mobile number", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        showProgress(false)
                        Toast.makeText(this@ForgotPasswordActivity, "Mobile number not registered", Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    showProgress(false)
                    Toast.makeText(this@ForgotPasswordActivity, "Database error: ${error.message}", Toast.LENGTH_SHORT).show()
                }
            })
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