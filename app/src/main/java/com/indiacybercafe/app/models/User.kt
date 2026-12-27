package com.indiacybercafe.app.models

import androidx.annotation.Keep

@Keep
data class User(
    var uid: String = "",
    var fullName: String = "",
    var name: String = "",
    var email: String = "",
    var mobileNumber: String = "",
    var phone: String = "",
    var profileImage: String = "",
    var avatar: String = "",
    var role: String = "user",
    var provider: String = "email",
    var authProvider: String = "email",
    var phoneVerified: Boolean = false,
    var profileCompleted: Boolean = true,
    var createdAt: Long = System.currentTimeMillis(),
    var updatedAt: Long = System.currentTimeMillis()
)