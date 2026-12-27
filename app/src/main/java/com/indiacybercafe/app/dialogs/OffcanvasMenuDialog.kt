package com.indiacybercafe.app.dialogs

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.google.firebase.auth.FirebaseAuth
import com.indiacybercafe.app.R
import com.indiacybercafe.app.databinding.DialogOffcanvasMenuBinding
import com.indiacybercafe.app.utils.UserSessionManager

class OffcanvasMenuDialog(
    private val activity: Activity,
    private val sessionManager: UserSessionManager,
    private val onLogoutClick: () -> Unit
) : Dialog(activity, R.style.OffcanvasDialogTheme) {

    private lateinit var binding: DialogOffcanvasMenuBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        binding = DialogOffcanvasMenuBinding.inflate(layoutInflater)
        setContentView(binding.root)

        window?.let { win ->
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            win.setGravity(Gravity.END)
            win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }

        setupUserData()
        setupClickListeners()
    }

    private fun setupUserData() {
        val user = sessionManager.getUser()
        val currentUser = FirebaseAuth.getInstance().currentUser

        val rawName = user?.fullName?.ifEmpty { currentUser?.displayName } ?: currentUser?.displayName ?: "User"
        val firstName = if (rawName.isNotEmpty()) {
            val parts = rawName.trim().split(" ")
            parts.firstOrNull() ?: "User"
        } else {
            "User"
        }
        binding.tvOffcanvasName.text = "Hi, $firstName"
        binding.tvOffcanvasRole.text = "user"

        val profileImageUrl = when {
            user != null && user.profileImage.isNotEmpty() -> user.profileImage
            currentUser?.photoUrl != null -> currentUser.photoUrl.toString()
            else -> ""
        }

        if (profileImageUrl.isNotEmpty()) {
            Glide.with(activity)
                .load(profileImageUrl)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .placeholder(R.mipmap.ic_launcher_round)
                .error(R.mipmap.ic_launcher_round)
                .circleCrop()
                .into(binding.ivOffcanvasProfile)
        } else {
            binding.ivOffcanvasProfile.setImageResource(R.mipmap.ic_launcher_round)
        }

        // Check if user has a mobile number
        val hasMobile = (user?.mobileNumber?.isNotEmpty() == true) || (currentUser?.phoneNumber?.isNotEmpty() == true)
        if (!hasMobile) {
            binding.tvAddMobileBadge.visibility = View.VISIBLE
        } else {
            binding.tvAddMobileBadge.visibility = View.GONE
        }
    }

    private fun setupClickListeners() {
        binding.viewBackdrop.setOnClickListener { dismiss() }
        binding.btnOffcanvasClose.setOnClickListener { dismiss() }

        binding.menuHome.setOnClickListener {
            openWebUrl("https://b.indiacybercafe.com/")
        }
        binding.menuServices.setOnClickListener {
            openWebUrl("https://b.indiacybercafe.com/services")
        }
        binding.menuPriceList.setOnClickListener {
            openWebUrl("https://b.indiacybercafe.com/price-list")
        }
        binding.menuForms.setOnClickListener {
            openWebUrl("https://b.indiacybercafe.com/forms")
        }
        binding.menuMyDocuments.setOnClickListener {
            openWebUrl("https://b.indiacybercafe.com/documents")
        }
        binding.menuStore.setOnClickListener {
            openWebUrl("https://b.indiacybercafe.com/store")
        }
        binding.menuMyApplications.setOnClickListener {
            openWebUrl("https://b.indiacybercafe.com/applications")
        }
        binding.menuEditProfile.setOnClickListener {
            openWebUrl("https://b.indiacybercafe.com/profile")
        }

        // Social Media Buttons
        binding.btnSocialFacebook.setOnClickListener {
            openWebUrl("https://facebook.com/indiacybercafe")
        }
        binding.btnSocialInstagram.setOnClickListener {
            openWebUrl("https://instagram.com/indiacybercafe")
        }
        binding.btnSocialYoutube.setOnClickListener {
            openWebUrl("https://youtube.com/@indiacybercafe")
        }
        binding.btnSocialTwitter.setOnClickListener {
            openWebUrl("https://x.com/indiacybercafe")
        }
        binding.btnSocialLinkedin.setOnClickListener {
            openWebUrl("https://linkedin.com/company/indiacybercafe")
        }
        binding.btnSocialSnapchat.setOnClickListener {
            openWebUrl("https://snapchat.com/add/indiacybercafe")
        }
        binding.btnSocialTelegram.setOnClickListener {
            openWebUrl("https://t.me/indiacybercafe")
        }
        binding.btnSocialWhatsapp.setOnClickListener {
            openWebUrl("https://wa.me/919999999999")
        }

        binding.menuLogout.setOnClickListener {
            dismiss()
            onLogoutClick()
        }
    }

    private fun openWebUrl(url: String) {
        dismiss()
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            activity.startActivity(intent)
        } catch (_: Exception) {
        }
    }
}