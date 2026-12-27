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
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.indiacybercafe.app.base.BaseActivity
import com.indiacybercafe.app.databinding.ActivityLoginBinding
import com.indiacybercafe.app.models.User
import com.indiacybercafe.app.utils.UserSessionManager

class LoginActivity : BaseActivity() {

    private lateinit var binding: ActivityLoginBinding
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
        binding = ActivityLoginBinding.inflate(layoutInflater)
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

        binding.btnLogin.setOnClickListener {
            performLogin()
        }

        binding.btnGoogleSignIn.setOnClickListener {
            showProgress(true)
            googleSignInClient.signOut().addOnCompleteListener {
                val intent = googleSignInClient.signInIntent
                googleSignInLauncher.launch(intent)
            }
        }

        binding.tvForgotPassword.setOnClickListener {
            startActivity(Intent(this, ForgotPasswordActivity::class.java))
        }

        binding.tvGoToRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
            finish()
        }
    }

    private fun performLogin() {
        val input = binding.etEmailOrMobile.text.toString().trim()
        val password = binding.etPassword.text.toString().trim()

        if (input.isEmpty()) {
            binding.etEmailOrMobile.error = "Enter email or mobile"
            return
        }
        if (password.isEmpty()) {
            binding.etPassword.error = "Enter password"
            return
        }

        showProgress(true)

        // Check if input is a 10-digit mobile number
        if (input.matches(Regex("^[0-9]{10}$"))) {
            findEmailByMobileAndLogin(input, password)
        } else {
            loginWithEmail(input, password)
        }
    }

    private fun findEmailByMobileAndLogin(mobile: String, pass: String) {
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
                            loginWithEmail(emailFound, pass)
                        } else {
                            showProgress(false)
                            Toast.makeText(this@LoginActivity, "No account linked to this mobile number", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        showProgress(false)
                        Toast.makeText(this@LoginActivity, "Mobile number not registered", Toast.LENGTH_SHORT).show()
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    showProgress(false)
                    Toast.makeText(this@LoginActivity, "Database error: ${error.message}", Toast.LENGTH_SHORT).show()
                }
            })
    }

    private fun loginWithEmail(email: String, pass: String) {
        auth.signInWithEmailAndPassword(email, pass)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    val uid = auth.currentUser?.uid ?: ""
                    fetchUserDataAndFinish(uid, auth.currentUser)
                } else {
                    showProgress(false)
                    Toast.makeText(this, "Login failed: ${task.exception?.message}", Toast.LENGTH_LONG).show()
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
                    fetchUserDataAndFinish(uid, firebaseUser)
                } else {
                    showProgress(false)
                    Toast.makeText(this, "Google auth failed", Toast.LENGTH_SHORT).show()
                }
            }
    }

    private fun fetchUserDataAndFinish(uid: String, firebaseUser: com.google.firebase.auth.FirebaseUser? = null) {
        val currentUser = firebaseUser ?: auth.currentUser
        val userRef = database.getReference("users").child(uid)
        userRef.get().addOnSuccessListener { snapshot ->
            showProgress(false)
            if (snapshot.exists()) {
                val user = snapshot.getValue(User::class.java)
                if (user != null) {
                    val photoUrl = currentUser?.photoUrl?.toString() ?: ""
                    if (user.profileImage.isEmpty() && photoUrl.isNotEmpty()) {
                        user.profileImage = photoUrl
                        userRef.child("profileImage").setValue(photoUrl)
                    }
                    sessionManager.saveUserSession(user)
                    Toast.makeText(this, "Logged in successfully!", Toast.LENGTH_SHORT).show()
                    navigateToMain()
                } else {
                    createDefaultUser(uid, currentUser)
                }
            } else {
                createDefaultUser(uid, currentUser)
            }
        }.addOnFailureListener {
            showProgress(false)
            createDefaultUser(uid, currentUser)
        }
    }

    private fun createDefaultUser(uid: String, firebaseUser: com.google.firebase.auth.FirebaseUser?) {
        val currentUser = firebaseUser ?: auth.currentUser
        val user = User(
            uid = uid,
            fullName = currentUser?.displayName ?: "User",
            email = currentUser?.email ?: "",
            mobileNumber = currentUser?.phoneNumber ?: "",
            profileImage = currentUser?.photoUrl?.toString() ?: "",
            createdAt = System.currentTimeMillis(),
            provider = if (currentUser?.providerData?.any { it.providerId == "google.com" } == true) "google" else "email"
        )
        database.getReference("users").child(uid).setValue(user)
        sessionManager.saveUserSession(user)
        navigateToMain()
    }

    private fun navigateToMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun showProgress(show: Boolean) {
        binding.progressBar.visibility = if (show) View.VISIBLE else View.GONE
        binding.btnLogin.isEnabled = !show
        binding.btnGoogleSignIn.isEnabled = !show
    }
}