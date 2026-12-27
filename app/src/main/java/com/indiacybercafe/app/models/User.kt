package com.indiacybercafe.app.models

import androidx.annotation.Keep

@Keep
data class User(
    var uid: String = "",
    var fullName: String = "",
    var email: String = "",
    var mobileNumber: String = "",
    var profileImage: String = "",
    var createdAt: Long = System.currentTimeMillis(),
    var provider: String = "email"
)