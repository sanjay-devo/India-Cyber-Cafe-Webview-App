package com.indiacybercafe.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.FirebaseAuth
import com.indiacybercafe.app.base.BaseActivity
import com.indiacybercafe.app.databinding.ActivityMainBinding
import com.indiacybercafe.app.utils.UserSessionManager

class MainActivity : BaseActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var sessionManager: UserSessionManager
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    private val webUrl = "https://b.indiacybercafe.com/"
    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (fileUploadCallback == null) return@registerForActivityResult
        val data = result.data
        val resultUri = if (result.resultCode == RESULT_OK && data != null) {
            val clipData = data.clipData
            if (clipData != null) {
                val list = mutableListOf<Uri>()
                for (i in 0 until clipData.itemCount) {
                    list.add(clipData.getItemAt(i).uri)
                }
                list.toTypedArray()
            } else {
                data.data?.let { arrayOf(it) }
            }
        } else {
            null
        }
        fileUploadCallback?.onReceiveValue(resultUri)
        fileUploadCallback = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sessionManager = UserSessionManager(this)
        val currentUser = auth.currentUser

        if (currentUser == null || !sessionManager.isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupWebView()
        setupListeners()
        fetchTokenAndLoadWeb()
    }

    private fun fetchTokenAndLoadWeb() {
        val currentUser = auth.currentUser ?: return
        binding.progressBar.visibility = View.VISIBLE

        currentUser.getIdToken(false)
            .addOnSuccessListener {
                injectFirebaseSessionIntoWebView(binding.webView)
                binding.webView.loadUrl(webUrl)
            }
            .addOnFailureListener {
                injectFirebaseSessionIntoWebView(binding.webView)
                binding.webView.loadUrl(webUrl)
            }
    }

    private fun setupWebView() {
        val settings = binding.webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.setSupportZoom(true)
        settings.builtInZoomControls = false
        settings.allowFileAccess = true
        settings.allowContentAccess = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }

        binding.webView.addJavascriptInterface(IccNativeWebAppBridge(this), "IccNativeApp")

        binding.webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                binding.progressBar.visibility = View.VISIBLE
                binding.layoutWebError.visibility = View.GONE
                injectFirebaseSessionIntoWebView(view)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                binding.progressBar.visibility = View.GONE
                injectFirebaseSessionIntoWebView(view)
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    binding.progressBar.visibility = View.GONE
                    binding.layoutWebError.visibility = View.VISIBLE
                    binding.webView.visibility = View.GONE
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("tel:") || url.startsWith("mailto:") || url.startsWith("whatsapp:") || url.startsWith("intent:")) {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        startActivity(intent)
                    } catch (_: Exception) {
                    }
                    return true
                }
                return false
            }
        }

        binding.webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress < 100) {
                    binding.progressBar.visibility = View.VISIBLE
                } else {
                    binding.progressBar.visibility = View.GONE
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileUploadCallback?.onReceiveValue(null)
                fileUploadCallback = filePathCallback

                val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "*/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                }

                try {
                    fileChooserLauncher.launch(intent)
                } catch (e: Exception) {
                    fileUploadCallback = null
                    return false
                }
                return true
            }
        }
    }

    private fun injectFirebaseSessionIntoWebView(view: WebView?) {
        val currentUser = auth.currentUser
        val savedUser = sessionManager.getUser()

        if (currentUser == null) {
            val clearScript = """
                (function() {
                    try {
                        var apiKey = "AIzaSyBLzTryjnt2ASz98Lhr0XM0vBPMer-Ti7Y";
                        var storageKey = "firebase:authUser:" + apiKey + ":[DEFAULT]";
                        localStorage.removeItem(storageKey);
                        localStorage.removeItem("icc_user_session");
                        localStorage.removeItem("user");
                    } catch(e) {}
                })();
            """.trimIndent()
            view?.evaluateJavascript(clearScript, null)
            return
        }

        currentUser.getIdToken(false).addOnSuccessListener { tokenResult ->
            val idToken = tokenResult.token ?: ""
            val uid = currentUser.uid
            val email = (currentUser.email ?: savedUser?.email ?: "").replace("\"", "\\\"")
            val displayName = (currentUser.displayName ?: savedUser?.fullName ?: "User").replace("\"", "\\\"")
            val photoUrl = (currentUser.photoUrl?.toString() ?: savedUser?.profileImage ?: "").replace("\"", "\\\"")
            val phone = (currentUser.phoneNumber ?: savedUser?.mobileNumber ?: "").replace("\"", "\\\"")
            val role = (savedUser?.role ?: "user").replace("\"", "\\\"")
            val provider = (savedUser?.provider ?: "email").replace("\"", "\\\"")

            val syncScript = """
                (function() {
                    try {
                        var apiKey = "AIzaSyBLzTryjnt2ASz98Lhr0XM0vBPMer-Ti7Y";
                        var storageKey = "firebase:authUser:" + apiKey + ":[DEFAULT]";

                        var fbUserObj = {
                            uid: "$uid",
                            email: "$email",
                            displayName: "$displayName",
                            photoURL: "$photoUrl",
                            phoneNumber: "$phone",
                            emailVerified: ${currentUser.isEmailVerified},
                            isAnonymous: false,
                            providerData: [
                                {
                                    providerId: "$provider",
                                    uid: "$email",
                                    displayName: "$displayName",
                                    email: "$email",
                                    phoneNumber: "$phone",
                                    photoURL: "$photoUrl"
                                }
                            ],
                            stsTokenManager: {
                                apiKey: apiKey,
                                refreshToken: "$idToken",
                                accessToken: "$idToken",
                                expirationTime: ${System.currentTimeMillis() + 3600000L}
                            },
                            createdAt: "${currentUser.metadata?.creationTimestamp ?: System.currentTimeMillis()}",
                            lastLoginAt: "${System.currentTimeMillis()}"
                        };

                        var userProfileObj = {
                            uid: "$uid",
                            name: "$displayName",
                            fullName: "$displayName",
                            email: "$email",
                            phone: "$phone",
                            mobileNumber: "$phone",
                            avatar: "$photoUrl",
                            profileImage: "$photoUrl",
                            role: "$role",
                            provider: "$provider",
                            authProvider: "$provider",
                            phoneVerified: true,
                            profileCompleted: true
                        };

                        localStorage.setItem(storageKey, JSON.stringify(fbUserObj));
                        localStorage.setItem("icc_user_session", JSON.stringify(userProfileObj));
                        localStorage.setItem("user", JSON.stringify(userProfileObj));

                        window.dispatchEvent(new CustomEvent('icc_native_auth', {
                            detail: userProfileObj
                        }));
                    } catch(e) {
                        console.error('Session sync error:', e);
                    }
                })();
            """.trimIndent()

            view?.evaluateJavascript(syncScript, null)
        }
    }

    private fun setupListeners() {
        binding.btnRetryWeb.setOnClickListener {
            binding.layoutWebError.visibility = View.GONE
            binding.webView.visibility = View.VISIBLE
            fetchTokenAndLoadWeb()
        }

        handleCustomBackPress {
            if (binding.webView.canGoBack()) {
                binding.webView.goBack()
            } else {
                finish()
            }
        }
    }

    fun performLogout() {
        auth.signOut()
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).build()
        GoogleSignIn.getClient(this, gso).signOut()

        sessionManager.logout()

        CookieManager.getInstance().removeAllCookies(null)
        WebStorage.getInstance().deleteAllData()
        binding.webView.clearCache(true)
        binding.webView.clearHistory()

        Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show()
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    inner class IccNativeWebAppBridge(private val context: Context) {
        @JavascriptInterface
        fun isNativeApp(): Boolean = true

        @JavascriptInterface
        fun getUid(): String = auth.currentUser?.uid ?: ""

        @JavascriptInterface
        fun logout() {
            runOnUiThread {
                performLogout()
            }
        }
    }

    override fun onDestroy() {
        if (::binding.isInitialized) {
            binding.webView.destroy()
        }
        super.onDestroy()
    }
}