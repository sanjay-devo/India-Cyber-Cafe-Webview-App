package com.indiacybercafe.app

import android.content.Intent
import android.os.Bundle
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.FirebaseDatabase
import com.indiacybercafe.app.base.BaseActivity
import com.indiacybercafe.app.databinding.ActivityRegisterBinding
import com.indiacybercafe.app.models.User
import com.indiacybercafe.app.utils.UserDatabaseHelper
import com.indiacybercafe.app.utils.UserSessionManager

class RegisterActivity : BaseActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var database: FirebaseDatabase
    private lateinit var googleSignInClient: GoogleSignInClient
    private lateinit var sessionManager: UserSessionManager
    private var isPasswordVisible = false

    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                account?.idToken?.let { firebaseAuthWithGoogle(it) }
            } catch (e: Exception) {
                showProgress(false)
                Toast.makeText(this, "Google sign in failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        } else {
            showProgress(false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyWindowInsets(binding.root)

        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance()
        sessionManager = UserSessionManager(this)

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)

        setupListeners()
    }

    private fun setupListeners() {
        binding.btnTogglePassword.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            if (isPasswordVisible) {
                binding.etPassword.transformationMethod = HideReturnsTransformationMethod.getInstance()
                binding.btnTogglePassword.setImageResource(R.drawable.ic_eye)
            } else {
                binding.etPassword.transformationMethod = PasswordTransformationMethod.getInstance()
                binding.btnTogglePassword.setImageResource(R.drawable.ic_eye_off)
            }
            binding.etPassword.setSelection(binding.etPassword.text?.length ?: 0)
        }

        binding.btnRegister.setOnClickListener {
            performRegistration()
        }

        binding.btnGoogleSignIn.setOnClickListener {
            showProgress(true)
            googleSignInClient.signOut().addOnCompleteListener {
                val intent = googleSignInClient.signInIntent
                googleSignInLauncher.launch(intent)
            }
        }

        binding.tvGoToLogin.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    private fun performRegistration() {
        val fullName = binding.etFullName.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()
        val mobile = binding.etMobile.text.toString().trim()
        val password = binding.etPassword.text.toString().trim()

        if (fullName.isEmpty()) {
            binding.etFullName.error = "Enter full name"
            return
        }
        if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = "Enter valid email"
            return
        }
        if (mobile.length != 10) {
            binding.etMobile.error = "Enter 10-digit mobile number"
            return
        }
        if (password.length < 6) {
            binding.etPassword.error = "Password must be at least 6 characters"
            return
        }

        showProgress(true)

        UserDatabaseHelper.lookupUserByPhone(mobile) { existingUser ->
            if (existingUser != null) {
                showProgress(false)
                Toast.makeText(this, "An account is already linked to this mobile number. Please Log in.", Toast.LENGTH_LONG).show()
                return@lookupUserByPhone
            }

            auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this) { task ->
                    if (task.isSuccessful) {
                        val firebaseUser = auth.currentUser
                        val uid = firebaseUser?.uid ?: ""
                        val photoUrl = firebaseUser?.photoUrl?.toString() ?: ""
                        val user = User(
                            uid = uid,
                            fullName = fullName,
                            name = fullName,
                            email = email,
                            mobileNumber = mobile,
                            phone = mobile,
                            profileImage = photoUrl,
                            avatar = photoUrl,
                            role = "user",
                            provider = "email",
                            authProvider = "email",
                            phoneVerified = true,
                            profileCompleted = true,
                            createdAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                        saveUserToDatabase(user)
                    } else {
                        showProgress(false)
                        Toast.makeText(this, "Registration failed: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                    }
                }
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    val firebaseUser = auth.currentUser
                    val uid = firebaseUser?.uid ?: ""
                    val userRef = database.getReference("users").child(uid)

                    userRef.get().addOnSuccessListener { snapshot ->
                        if (snapshot.exists()) {
                            val user = UserDatabaseHelper.parseUser(snapshot)
                            val photoUrl = firebaseUser?.photoUrl?.toString() ?: ""
                            if (user.profileImage.isEmpty() && photoUrl.isNotEmpty()) {
                                user.profileImage = photoUrl
                                user.avatar = photoUrl
                            }
                            UserDatabaseHelper.saveOrUpdateUser(user) {
                                showProgress(false)
                                sessionManager.saveUserSession(user)
                                navigateToMain()
                            }
                        } else {
                            createGoogleUserInDb(uid, firebaseUser)
                        }
                    }.addOnFailureListener {
                        createGoogleUserInDb(uid, firebaseUser)
                    }
                } else {
                    showProgress(false)
                    Toast.makeText(this, "Google auth failed", Toast.LENGTH_SHORT).show()
                }
            }
    }

    private fun createGoogleUserInDb(uid: String, firebaseUser: com.google.firebase.auth.FirebaseUser?) {
        val displayName = firebaseUser?.displayName ?: ""
        val user = User(
            uid = uid,
            fullName = displayName,
            name = displayName,
            email = firebaseUser?.email ?: "",
            mobileNumber = firebaseUser?.phoneNumber ?: "",
            phone = firebaseUser?.phoneNumber ?: "",
            profileImage = firebaseUser?.photoUrl?.toString() ?: "",
            avatar = firebaseUser?.photoUrl?.toString() ?: "",
            role = "user",
            provider = "google",
            authProvider = "google",
            phoneVerified = false,
            profileCompleted = true,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        saveUserToDatabase(user)
    }

    private fun saveUserToDatabase(user: User) {
        UserDatabaseHelper.saveOrUpdateUser(user) { success ->
            showProgress(false)
            sessionManager.saveUserSession(user)
            Toast.makeText(this, "Account created successfully!", Toast.LENGTH_SHORT).show()
            navigateToMain()
        }
    }

    private fun navigateToMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun showProgress(show: Boolean) {
        binding.progressBar.visibility = if (show) View.VISIBLE else View.GONE
        binding.btnRegister.isEnabled = !show
        binding.btnGoogleSignIn.isEnabled = !show
    }
}