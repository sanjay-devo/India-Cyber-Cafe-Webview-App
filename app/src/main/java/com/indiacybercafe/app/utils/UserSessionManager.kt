package com.indiacybercafe.app.utils

import android.content.Context
import android.content.SharedPreferences
import com.indiacybercafe.app.models.User

class UserSessionManager(context: Context) {

    private val pref: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREF_NAME = "ICCUserSession"
        private const val KEY_IS_LOGGED_IN = "isLoggedIn"
        private const val KEY_UID = "uid"
        private const val KEY_FULL_NAME = "fullName"
        private const val KEY_EMAIL = "email"
        private const val KEY_MOBILE = "mobileNumber"
        private const val KEY_PROFILE_IMAGE = "profileImage"
        private const val KEY_PROVIDER = "provider"
    }

    fun saveUserSession(user: User) {
        pref.edit().apply {
            putBoolean(KEY_IS_LOGGED_IN, true)
            putString(KEY_UID, user.uid)
            putString(KEY_FULL_NAME, user.fullName)
            putString(KEY_EMAIL, user.email)
            putString(KEY_MOBILE, user.mobileNumber)
            putString(KEY_PROFILE_IMAGE, user.profileImage)
            putString(KEY_PROVIDER, user.provider)
            apply()
        }
    }

    fun getUser(): User? {
        if (!isLoggedIn()) return null
        return User(
            uid = pref.getString(KEY_UID, "") ?: "",
            fullName = pref.getString(KEY_FULL_NAME, "") ?: "",
            email = pref.getString(KEY_EMAIL, "") ?: "",
            mobileNumber = pref.getString(KEY_MOBILE, "") ?: "",
            profileImage = pref.getString(KEY_PROFILE_IMAGE, "") ?: "",
            provider = pref.getString(KEY_PROVIDER, "email") ?: "email"
        )
    }

    fun isLoggedIn(): Boolean {
        return pref.getBoolean(KEY_IS_LOGGED_IN, false)
    }

    fun logout() {
        pref.edit().clear().apply()
    }
}