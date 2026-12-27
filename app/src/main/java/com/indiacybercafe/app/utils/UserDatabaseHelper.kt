package com.indiacybercafe.app.utils

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.indiacybercafe.app.models.User

object UserDatabaseHelper {

    private val database: FirebaseDatabase by lazy { FirebaseDatabase.getInstance() }

    /**
     * Saves or updates a user in Firebase Realtime Database at users/{uid} while preserving
     * existing fields such as admin role, custom avatar, phone verification, and creation timestamp.
     */
    fun saveOrUpdateUser(user: User, onComplete: ((Boolean) -> Unit)? = null) {
        if (user.uid.isEmpty()) {
            onComplete?.invoke(false)
            return
        }

        val userRef = database.getReference("users").child(user.uid)
        userRef.get().addOnSuccessListener { snapshot ->
            val updates = mutableMapOf<String, Any>()

            val existingRole = snapshot.child("role").getValue(String::class.java)
            val existingAvatar = snapshot.child("avatar").getValue(String::class.java)
                ?: snapshot.child("profileImage").getValue(String::class.java)
            val existingPhone = snapshot.child("phone").getValue(String::class.java)
                ?: snapshot.child("mobileNumber").getValue(String::class.java)
            val existingPhoneVerified = snapshot.child("phoneVerified").getValue(Boolean::class.java)
            val existingCreatedAt = snapshot.child("createdAt").getValue(Long::class.java)

            val nameToUse = user.fullName.ifEmpty { user.name }
            val phoneToUse = user.mobileNumber.ifEmpty { user.phone }.ifEmpty { existingPhone ?: "" }
            val avatarToUse = user.profileImage.ifEmpty { user.avatar }.ifEmpty { existingAvatar ?: "" }
            val roleToUse = if (existingRole == "admin") "admin" else (user.role.ifEmpty { "user" })
            val providerToUse = user.provider.ifEmpty { user.authProvider }.ifEmpty { "email" }

            updates["uid"] = user.uid
            updates["name"] = nameToUse
            updates["fullName"] = nameToUse
            updates["email"] = user.email
            updates["phone"] = phoneToUse
            updates["mobileNumber"] = phoneToUse
            updates["avatar"] = avatarToUse
            updates["profileImage"] = avatarToUse
            updates["role"] = roleToUse
            updates["provider"] = providerToUse
            updates["authProvider"] = providerToUse
            updates["phoneVerified"] = existingPhoneVerified ?: (phoneToUse.isNotEmpty())
            updates["profileCompleted"] = true
            updates["createdAt"] = existingCreatedAt ?: user.createdAt
            updates["updatedAt"] = System.currentTimeMillis()

            userRef.updateChildren(updates).addOnCompleteListener { task ->
                onComplete?.invoke(task.isSuccessful)
            }
        }.addOnFailureListener {
            onComplete?.invoke(false)
        }
    }

    /**
     * Looks up user by 10-digit mobile number in Firebase Realtime Database.
     */
    fun lookupUserByPhone(phone: String, onResult: (User?) -> Unit) {
        val ref = database.getReference("users")

        ref.orderByChild("mobileNumber").equalTo(phone)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (snapshot.exists()) {
                        for (child in snapshot.children) {
                            val user = parseUser(child)
                            if (user.email.isNotEmpty()) {
                                onResult(user)
                                return
                            }
                        }
                    }
                    ref.orderByChild("phone").equalTo(phone)
                        .addListenerForSingleValueEvent(object : ValueEventListener {
                            override fun onDataChange(snap2: DataSnapshot) {
                                if (snap2.exists()) {
                                    for (child in snap2.children) {
                                        val user = parseUser(child)
                                        if (user.email.isNotEmpty()) {
                                            onResult(user)
                                            return
                                        }
                                    }
                                }
                                onResult(null)
                            }

                            override fun onCancelled(error: DatabaseError) {
                                onResult(null)
                            }
                        })
                }

                override fun onCancelled(error: DatabaseError) {
                    onResult(null)
                }
            })
    }

    /**
     * Parses a DataSnapshot into a User object with fallback fields.
     */
    fun parseUser(snapshot: DataSnapshot): User {
        val uid = snapshot.child("uid").getValue(String::class.java) ?: snapshot.key ?: ""
        val name = snapshot.child("name").getValue(String::class.java)
            ?: snapshot.child("fullName").getValue(String::class.java) ?: ""
        val email = snapshot.child("email").getValue(String::class.java) ?: ""
        val phone = snapshot.child("phone").getValue(String::class.java)
            ?: snapshot.child("mobileNumber").getValue(String::class.java) ?: ""
        val avatar = snapshot.child("avatar").getValue(String::class.java)
            ?: snapshot.child("profileImage").getValue(String::class.java) ?: ""
        val role = snapshot.child("role").getValue(String::class.java) ?: "user"
        val provider = snapshot.child("provider").getValue(String::class.java)
            ?: snapshot.child("authProvider").getValue(String::class.java) ?: "email"
        val phoneVerified = snapshot.child("phoneVerified").getValue(Boolean::class.java) ?: false
        val profileCompleted = snapshot.child("profileCompleted").getValue(Boolean::class.java) ?: true
        val createdAt = snapshot.child("createdAt").getValue(Long::class.java) ?: System.currentTimeMillis()
        val updatedAt = snapshot.child("updatedAt").getValue(Long::class.java) ?: System.currentTimeMillis()

        return User(
            uid = uid,
            fullName = name,
            name = name,
            email = email,
            mobileNumber = phone,
            phone = phone,
            profileImage = avatar,
            avatar = avatar,
            role = role,
            provider = provider,
            authProvider = provider,
            phoneVerified = phoneVerified,
            profileCompleted = profileCompleted,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }
}