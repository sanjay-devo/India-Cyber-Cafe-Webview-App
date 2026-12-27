package com.indiacybercafe.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.google.firebase.auth.FirebaseAuth
import com.indiacybercafe.app.base.BaseActivity
import com.indiacybercafe.app.databinding.ActivityMainBinding
import com.indiacybercafe.app.utils.UserSessionManager

class MainActivity : BaseActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var sessionManager: UserSessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyWindowInsets(binding.root)

        sessionManager = UserSessionManager(this)

        setupProfileHeader()
    }

    override fun onResume() {
        super.onResume()
        setupProfileHeader()
    }

    private fun setupProfileHeader() {
        val user = sessionManager.getUser()
        if (user != null && sessionManager.isLoggedIn()) {
            binding.btnLoginHeader.visibility = View.GONE
            binding.ivProfile.visibility = View.VISIBLE

            if (user.profileImage.isNotEmpty()) {
                Glide.with(this)
                    .load(user.profileImage)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .placeholder(R.mipmap.ic_launcher_round)
                    .error(R.mipmap.ic_launcher_round)
                    .circleCrop()
                    .into(binding.ivProfile)
            } else {
                binding.ivProfile.setImageResource(R.mipmap.ic_launcher_round)
            }

            binding.ivProfile.setOnClickListener {
                showUserProfileDialog()
            }
        } else {
            binding.ivProfile.visibility = View.GONE
            binding.btnLoginHeader.visibility = View.VISIBLE

            binding.btnLoginHeader.setOnClickListener {
                startActivity(Intent(this, LoginActivity::class.java))
            }
        }
    }

    private fun showUserProfileDialog() {
        val user = sessionManager.getUser() ?: return
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Profile - ${user.fullName}")
        val message = "Email: ${user.email}\nMobile: ${if (user.mobileNumber.isNotEmpty()) user.mobileNumber else "N/A"}"
        builder.setMessage(message)
        builder.setPositiveButton("OK", null)
        builder.setNegativeButton("Log out") { _, _ ->
            sessionManager.logout()
            FirebaseAuth.getInstance().signOut()
            Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show()
            setupProfileHeader()
        }
        builder.show()
    }
}