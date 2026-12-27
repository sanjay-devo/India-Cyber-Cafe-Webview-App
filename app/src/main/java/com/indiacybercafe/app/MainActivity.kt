package com.indiacybercafe.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.indiacybercafe.app.base.BaseActivity
import com.indiacybercafe.app.databinding.ActivityMainBinding
import com.indiacybercafe.app.models.User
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
        val currentUser = FirebaseAuth.getInstance().currentUser

        if ((user != null && sessionManager.isLoggedIn()) || currentUser != null) {
            binding.btnLoginHeader.visibility = View.GONE
            binding.ivProfile.visibility = View.VISIBLE

            val profileImageUrl = when {
                user != null && user.profileImage.isNotEmpty() -> user.profileImage
                currentUser?.photoUrl != null -> {
                    val url = currentUser.photoUrl.toString()
                    if (user != null) {
                        user.profileImage = url
                        sessionManager.saveUserSession(user)
                        FirebaseDatabase.getInstance().getReference("users")
                            .child(user.uid)
                            .child("profileImage")
                            .setValue(url)
                    }
                    url
                }
                else -> ""
            }

            if (profileImageUrl.isNotEmpty()) {
                Glide.with(this)
                    .load(profileImageUrl)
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
        val user = sessionManager.getUser() ?: run {
            val fbUser = FirebaseAuth.getInstance().currentUser ?: return
            User(
                uid = fbUser.uid,
                fullName = fbUser.displayName ?: "User",
                email = fbUser.email ?: "",
                mobileNumber = fbUser.phoneNumber ?: "",
                profileImage = fbUser.photoUrl?.toString() ?: ""
            )
        }
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Profile - ${user.fullName.ifEmpty { "User" }}")
        val message = "Email: ${user.email.ifEmpty { "N/A" }}\nMobile: ${if (user.mobileNumber.isNotEmpty()) user.mobileNumber else "N/A"}"
        builder.setMessage(message)
        builder.setPositiveButton("OK", null)
        builder.setNegativeButton("Log out") { _, _ ->
            sessionManager.logout()
            FirebaseAuth.getInstance().signOut()
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).build()
            GoogleSignIn.getClient(this, gso).signOut()
            Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show()
            setupProfileHeader()
        }
        builder.show()
    }
}