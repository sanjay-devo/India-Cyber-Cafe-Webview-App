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
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth
import com.indiacybercafe.app.base.BaseActivity
import com.indiacybercafe.app.databinding.ActivityMainBinding
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections
import java.util.HashSet

class MainActivity : BaseActivity() {

    private lateinit var binding: ActivityMainBinding
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    private val webUrl = "https://b.indiacybercafe.com/?app_mode=1"
    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null
    private var isExchangingCode = false
    private val processedCodes = Collections.synchronizedSet(HashSet<String>())
    private var pendingCustomToken: String? = null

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

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, 0, systemBars.right, systemBars.bottom)
            insets
        }

        setupWebView()
        setupListeners()

        if (!handleAuthCallbackIntent(intent)) {
            binding.webView.loadUrl(webUrl)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthCallbackIntent(intent)
    }

    private fun handleAuthCallbackIntent(intent: Intent?): Boolean {
        val data = intent?.data ?: return false
        val path = data.path ?: ""

        if (data.host == "b.indiacybercafe.com" &&
            (path.startsWith("/app-auth/open") || path.startsWith("/app-auth/callback"))
        ) {
            val code = data.getQueryParameter("code")
            if (!code.isNullOrEmpty()) {
                if (processedCodes.contains(code)) {
                    return true
                }
                processedCodes.add(code)
                intent.data = null

                redeemExchangeCode(code)
                return true
            } else {
                showAuthFailure("Missing exchange code in callback URL.")
                return true
            }
        }
        return false
    }

    private fun redeemExchangeCode(code: String) {
        if (code.isBlank()) {
            showAuthFailure("Invalid authentication callback code.")
            return
        }

        isExchangingCode = true
        runOnUiThread {
            binding.layoutAuthLoading.visibility = View.VISIBLE
            binding.tvAuthStatus.text = "Exchanging authentication code...\nPlease wait"
            binding.layoutWebError.visibility = View.GONE
        }

        Thread {
            var conn: HttpURLConnection? = null
            try {
                // Primary code redemption endpoint
                var endpointUrl = "https://b.indiacybercafe.com/api/auth/redeem-exchange-code"
                conn = URL(endpointUrl).openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                conn.setRequestProperty("Accept", "application/json")
                conn.doOutput = true
                conn.connectTimeout = 15000
                conn.readTimeout = 15000

                val jsonBody = JSONObject().apply {
                    put("code", code)
                }

                OutputStreamWriter(conn.outputStream, "UTF-8").use { writer ->
                    writer.write(jsonBody.toString())
                    writer.flush()
                }

                var statusCode = conn.responseCode

                // Fallback to /api/auth/mobile-session-exchange if 404/405
                if (statusCode == 404 || statusCode == 405) {
                    conn.disconnect()
                    endpointUrl = "https://b.indiacybercafe.com/api/auth/mobile-session-exchange"
                    conn = URL(endpointUrl).openConnection() as HttpURLConnection
                    conn.requestMethod = "POST"
                    conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    conn.setRequestProperty("Accept", "application/json")
                    conn.doOutput = true
                    conn.connectTimeout = 15000
                    conn.readTimeout = 15000

                    val fallbackBody = JSONObject().apply {
                        put("code", code)
                        put("action", "redeem")
                    }

                    OutputStreamWriter(conn.outputStream, "UTF-8").use { writer ->
                        writer.write(fallbackBody.toString())
                        writer.flush()
                    }
                    statusCode = conn.responseCode
                }

                val stream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
                val responseText = if (stream != null) {
                    BufferedReader(InputStreamReader(stream, "UTF-8")).use { it.readText() }
                } else ""

                val resJson = if (responseText.isNotEmpty()) {
                    try { JSONObject(responseText) } catch (_: Exception) { JSONObject() }
                } else JSONObject()

                if (statusCode in 200..299) {
                    val customToken = resJson.optString("customToken", resJson.optString("token", ""))
                    if (customToken.isNotEmpty()) {
                        runOnUiThread {
                            binding.tvAuthStatus.text = "Authenticating with Firebase..."
                        }
                        authenticateFirebaseNative(customToken)
                    } else {
                        val errMsg = resJson.optString("error", "No custom token returned by server")
                        runOnUiThread {
                            showAuthFailure("Exchange error: $errMsg")
                        }
                    }
                } else {
                    val errMsg = resJson.optString("error", resJson.optString("message", "HTTP $statusCode error"))
                    runOnUiThread {
                        showAuthFailure("Exchange error: $errMsg")
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    showAuthFailure("Connection error: ${e.localizedMessage}")
                }
            } finally {
                conn?.disconnect()
            }
        }.start()
    }

    private fun authenticateFirebaseNative(customToken: String) {
        auth.signInWithCustomToken(customToken)
            .addOnSuccessListener {
                pendingCustomToken = customToken
                runOnUiThread {
                    binding.tvAuthStatus.text = "Loading authenticated profile..."
                    binding.webView.loadUrl(webUrl)
                }
            }
            .addOnFailureListener { e ->
                // Fallback to WebView session bootstrap even if native SDK fails locally
                pendingCustomToken = customToken
                runOnUiThread {
                    binding.tvAuthStatus.text = "Loading website profile..."
                    binding.webView.loadUrl(webUrl)
                }
            }
    }

    private fun showAuthFailure(message: String) {
        isExchangingCode = false
        binding.layoutAuthLoading.visibility = View.GONE
        binding.layoutWebError.visibility = View.VISIBLE
        binding.tvWebErrorMsg.text = "Authentication failed: $message"
        binding.webView.visibility = View.GONE
    }

    private fun signInWebViewWithCustomToken(customToken: String) {
        runOnUiThread {
            binding.layoutAuthLoading.visibility = View.VISIBLE
            binding.tvAuthStatus.text = "Signing into website profile...\nPlease wait"
        }

        val script = """
            (function() {
                try {
                    var token = '$customToken';
                    var attempts = 0;
                    var maxAttempts = 40;

                    function doSignIn() {
                        attempts++;

                        if (window.ICC_AUTH_BOOTSTRAP && typeof window.ICC_AUTH_BOOTSTRAP === 'function') {
                            window.ICC_AUTH_BOOTSTRAP(token);
                            return;
                        }

                        window.dispatchEvent(new CustomEvent('icc_native_custom_token', {
                            detail: { customToken: token }
                        }));

                        window.postMessage({ type: 'ICC_NATIVE_CUSTOM_TOKEN', customToken: token }, '*');

                        if (window.firebase && window.firebase.auth) {
                            var auth = window.firebase.auth();
                            auth.signInWithCustomToken(token)
                                .then(function(userCredential) {
                                    if (window.IccNativeApp && window.IccNativeApp.onAuthSuccess) {
                                        window.IccNativeApp.onAuthSuccess();
                                    } else {
                                        window.location.href = 'https://b.indiacybercafe.com/?app_mode=1';
                                    }
                                })
                                .catch(function(err) {
                                    console.error('Custom token error:', err);
                                    if (window.IccNativeApp && window.IccNativeApp.onAuthError) {
                                        window.IccNativeApp.onAuthError(err.message || 'Custom token authentication failed');
                                    }
                                });
                            return;
                        }

                        if (attempts < maxAttempts) {
                            setTimeout(doSignIn, 250);
                        } else {
                            if (window.IccNativeApp && window.IccNativeApp.onAuthError) {
                                window.IccNativeApp.onAuthError('Website Firebase SDK initialization timed out');
                            }
                        }
                    }

                    doSignIn();
                } catch(e) {
                    if (window.IccNativeApp && window.IccNativeApp.onAuthError) {
                        window.IccNativeApp.onAuthError(e.message || 'Authentication script exception');
                    }
                }
            })();
        """.trimIndent()

        binding.webView.evaluateJavascript(script, null)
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
                if (!isExchangingCode) {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.layoutWebError.visibility = View.GONE
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                binding.progressBar.visibility = View.GONE

                val token = pendingCustomToken
                if (!token.isNullOrEmpty()) {
                    pendingCustomToken = null
                    signInWebViewWithCustomToken(token)
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    binding.progressBar.visibility = View.GONE
                    binding.layoutAuthLoading.visibility = View.GONE
                    binding.layoutWebError.visibility = View.VISIBLE
                    binding.webView.visibility = View.GONE
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false

                if (isGoogleAuthUrl(url)) {
                    val targetUrl = if (url.contains("app_mode=")) url else "https://b.indiacybercafe.com/auth/google-start?app_mode=1"
                    launchChromeCustomTab(targetUrl)
                    return true
                }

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
                if (!isExchangingCode) {
                    if (newProgress < 100) {
                        binding.progressBar.visibility = View.VISIBLE
                    } else {
                        binding.progressBar.visibility = View.GONE
                    }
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

    private fun isGoogleAuthUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("accounts.google.com") ||
                lower.contains("/api/auth/google-start") ||
                lower.contains("/auth/google-start") ||
                lower.contains("/auth/google") ||
                lower.contains("google.com/o/oauth2")
    }

    fun launchChromeCustomTab(url: String) {
        val targetUrl = if (url.contains("app_mode=")) {
            url
        } else if (url.contains("?")) {
            "$url&app_mode=1"
        } else {
            "$url?app_mode=1"
        }

        try {
            val builder = CustomTabsIntent.Builder()
            val customTabsIntent = builder.build()
            customTabsIntent.launchUrl(this, Uri.parse(targetUrl))
        } catch (_: Exception) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
            startActivity(intent)
        }
    }

    private fun setupListeners() {
        binding.btnRetryWeb.setOnClickListener {
            binding.layoutWebError.visibility = View.GONE
            binding.layoutAuthLoading.visibility = View.GONE
            binding.webView.visibility = View.VISIBLE
            binding.webView.loadUrl(webUrl)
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

        val logoutScript = """
            (function() {
                try {
                    if (window.firebase && window.firebase.auth) {
                        window.firebase.auth().signOut();
                    }
                    localStorage.clear();
                    sessionStorage.clear();
                } catch(e) {}
            })();
        """.trimIndent()
        binding.webView.evaluateJavascript(logoutScript, null)

        CookieManager.getInstance().removeAllCookies(null)
        WebStorage.getInstance().deleteAllData()
        binding.webView.clearCache(true)
        binding.webView.clearHistory()

        Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show()
        binding.webView.loadUrl("https://b.indiacybercafe.com/login?app_mode=1")
    }

    inner class IccNativeWebAppBridge(private val context: Context) {
        @JavascriptInterface
        fun isNativeApp(): Boolean = true

        @JavascriptInterface
        fun openGoogleLogin(url: String) {
            runOnUiThread {
                val googleUrl = if (url.isNotEmpty()) url else "https://b.indiacybercafe.com/auth/google-start?app_mode=1"
                launchChromeCustomTab(googleUrl)
            }
        }

        @JavascriptInterface
        fun onAuthSuccess() {
            runOnUiThread {
                isExchangingCode = false
                binding.layoutAuthLoading.visibility = View.GONE
                binding.layoutWebError.visibility = View.GONE
                binding.webView.visibility = View.VISIBLE
            }
        }

        @JavascriptInterface
        fun onAuthError(error: String) {
            runOnUiThread {
                showAuthFailure(error)
            }
        }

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