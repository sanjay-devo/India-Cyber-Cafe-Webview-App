package com.indiacybercafe.app

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.webkit.ConsoleMessage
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

class MainActivity : BaseActivity() {

    private lateinit var binding: ActivityMainBinding
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    private val webUrl = "https://b.indiacybercafe.com/?app_mode=1"
    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null

    private var lastHandledCode: String? = null
    private var isAuthInProgress = false
    private val timeoutHandler = Handler(Looper.getMainLooper())
    private var timeoutRunnable: Runnable? = null

    private val codeRegex = Regex("^[A-Za-z0-9_-]{43}$")

    /** Code whose injection found window.ICCAppAuth undefined; retried once after onPageFinished. */
    private var injectRetryCode: String? = null
    @Volatile private var pageLoading = false

    /**
     * True only for a loaded page of our own site that runs the SPA (and so window.ICCAppAuth).
     * ROOT CAUSE: the website's Google button ran signInWithPopup/Redirect inside the WebView,
     * which navigated the WebView to india-cyber-cafe.firebaseapp.com/__/auth/handler before
     * accounts.google.com was intercepted. The code was then injected into that Firebase page
     * (no ICCAppAuth, already finished, so no onPageFinished retry) and nothing ever reported.
     */
    private fun isOurSpaPage(url: String?): Boolean {
        if (url.isNullOrEmpty()) return false
        val u = Uri.parse(url)
        val p = u.path ?: ""
        return u.host == "b.indiacybercafe.com" &&
                !p.startsWith("/auth/google-start") && !p.startsWith("/app-auth") && !p.startsWith("/__/auth")
    }

    companion object {
        private const val TAG = "appAuthBridge"
        private const val AUTH_TIMEOUT_MS = 45000L
    }

    private val authBridge by lazy {
        AuthBridge(
            onResultCallback = { jsonResult ->
                runOnUiThread {
                    handleAuthResultJson(jsonResult)
                }
            },
            onOpenGoogleLoginCallback = { url ->
                runOnUiThread {
                    val googleUrl = if (url.isNotEmpty()) url else "https://b.indiacybercafe.com/auth/google-start?app_mode=1"
                    launchChromeCustomTab(googleUrl)
                }
            },
            onOpenExternalUrlCallback = { url ->
                runOnUiThread {
                    Log.d(TAG, "openExternalUrl -> Custom Tab")
                    launchCustomTabExact(url)
                }
            }
        )
    }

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
            // Google Drive connect (or any non-login flow) returning from the Custom Tab.
            val next = data.getQueryParameter("next")
            if (data.getQueryParameter("code").isNullOrEmpty() && !next.isNullOrEmpty()) {
                intent.data = null
                if (next.startsWith("/") && !next.startsWith("//")) {
                    val sep = if (next.contains("?")) "&" else "?"
                    val target = "https://b.indiacybercafe.com$next${sep}app_mode=1"
                    Log.d(TAG, "Return from Custom Tab, loading $target")
                    binding.layoutWebError.visibility = View.GONE
                    binding.webView.visibility = View.VISIBLE
                    binding.webView.loadUrl(target)
                    return true
                }
                return false
            }

            val code = data.getQueryParameter("code")
            if (code.isNullOrEmpty() || !codeRegex.matches(code)) {
                Log.d("appAuthBridge", "Ignored intent: Code is null or does not match 43-char regex format")
                return false
            }

            if (code == lastHandledCode) {
                Log.d("appAuthBridge", "Duplicate code ignored")
                return true
            }

            lastHandledCode = code
            intent.data = null

            Log.d(TAG, "Code received via intent")
            startAuthLoadingAndTimeout()
            deliverCode(code)
            return true
        }
        return false
    }

    /**
     * Delivers a single-use code to the website exactly ONE way (redeeming it twice gives
     * invalid_code):
     *  - page already loaded -> inject window.ICCAppAuth.redeemCode(code), pendingCode stays null
     *  - no page yet         -> keep pendingCode and load the site, which pulls it on load
     */
    private fun deliverCode(code: String) {
        val current = binding.webView.url
        if (isOurSpaPage(current)) {
            authBridge.pendingCode = null
            Log.d(TAG, "Delivery: inject (page: $current, loading=$pageLoading)")
            binding.webView.post { injectRedeem(code, isRetry = false) }
        } else {
            authBridge.pendingCode = code
            Log.d(TAG, "Delivery: pending (page not our site: $current), loading $webUrl")
            binding.webView.loadUrl(webUrl)
        }
    }

    private fun injectRedeem(code: String, isRetry: Boolean) {
        val js = "(function(){if(window.ICCAppAuth&&window.ICCAppAuth.redeemCode){" +
                "window.ICCAppAuth.redeemCode('$code');return 'injected';}return 'missing';})()"
        binding.webView.evaluateJavascript(js) { value ->
            val res = value?.trim('"') ?: "null"
            Log.d(TAG, "Inject result=$res retry=$isRetry")
            if (res == "injected") {
                injectRetryCode = null
            } else if (!isRetry && pageLoading) {
                // ICCAppAuth not ready yet: retry once after the next onPageFinished.
                injectRetryCode = code
                Log.d(TAG, "ICCAppAuth undefined, will retry after onPageFinished")
            } else {
                // Page finished without ICCAppAuth (or retry failed). Code was never redeemed,
                // so hand it over via pull on a fresh load of our site.
                injectRetryCode = null
                authBridge.pendingCode = code
                Log.d(TAG, "ICCAppAuth missing (retry=$isRetry), falling back to pending pull + loadUrl")
                binding.webView.loadUrl(webUrl)
            }
        }
    }

    private fun startAuthLoadingAndTimeout() {
        isAuthInProgress = true
        binding.layoutAuthLoading.visibility = View.VISIBLE
        binding.tvAuthStatus.text = "Completing Google Sign-In...\nPlease wait"
        binding.layoutWebError.visibility = View.GONE

        timeoutRunnable?.let { timeoutHandler.removeCallbacks(it) }
        timeoutRunnable = Runnable {
            if (isAuthInProgress) {
                Log.d(TAG, "Authentication timeout after ${AUTH_TIMEOUT_MS / 1000}s (no onAuthResult)")
                showAuthFailure("Login link expired or timed out, please try again")
            }
        }
        timeoutHandler.postDelayed(timeoutRunnable!!, AUTH_TIMEOUT_MS)
    }

    private fun handleAuthResultJson(json: String) {
        timeoutRunnable?.let { timeoutHandler.removeCallbacks(it) }

        try {
            val resObj = JSONObject(json)
            val ok = resObj.optBoolean("ok", false)

            if (ok) {
                Log.d(TAG, "Redeemed successfully")
                isAuthInProgress = false
                injectRetryCode = null
                binding.layoutAuthLoading.visibility = View.GONE
                binding.layoutWebError.visibility = View.GONE
                binding.webView.visibility = View.VISIBLE
                // Optional safety net: if the page still doesn't see a signed-in user, reload once.
                binding.webView.postDelayed({
                    binding.webView.evaluateJavascript(
                        "(function(){try{return !!(window.ICCAppAuth&&window.ICCAppAuth.status().signedIn);}catch(e){return false;}})()"
                    ) { signedIn ->
                        if (signedIn != "true") {
                            Log.d(TAG, "ok=true but page not signed in, reloading")
                            binding.webView.reload()
                        }
                    }
                }, 1500)
            } else {
                val error = resObj.optString("error", "unknown_error")
                Log.d("appAuthBridge", "Failed: $error")

                val isExpiredOrInvalid = error == "invalid_code" || error == "expired_code" || error == "missing_code"
                val displayMsg = if (isExpiredOrInvalid) {
                    "Login link expired, please try again"
                } else if (error == "network_error" || error == "network_timeout") {
                    "Network error during authentication. Please check your connection and try again."
                } else if (error == "signin_timeout") {
                    "Sign-in took too long. Please try again."
                } else {
                    "Authentication failed: $error"
                }

                showAuthFailure(displayMsg)
            }
        } catch (e: Exception) {
            Log.d("appAuthBridge", "Failed: json parse error ${e.localizedMessage}")
            showAuthFailure("Authentication failed: Unable to parse result")
        }
    }

    private fun showAuthFailure(message: String) {
        isAuthInProgress = false
        timeoutRunnable?.let { timeoutHandler.removeCallbacks(it) }
        binding.layoutAuthLoading.visibility = View.GONE
        binding.layoutWebError.visibility = View.VISIBLE
        binding.tvWebErrorMsg.text = message
        binding.webView.visibility = View.GONE

        binding.btnRetryWeb.text = "Try Google Login Again"
        binding.btnRetryWeb.setOnClickListener {
            binding.layoutWebError.visibility = View.GONE
            binding.webView.visibility = View.VISIBLE
            launchChromeCustomTab("https://b.indiacybercafe.com/auth/google-start?app_mode=1")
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

        // Add Javascript Interfaces for Website Handoff
        binding.webView.addJavascriptInterface(authBridge, "AndroidAuthBridge")
        binding.webView.addJavascriptInterface(authBridge, "IccNativeApp")

        binding.webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                pageLoading = true
                Log.d(TAG, "onPageStarted url=$url")
                if (!isAuthInProgress) {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.layoutWebError.visibility = View.GONE
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                pageLoading = false
                binding.progressBar.visibility = View.GONE
                Log.d(TAG, "onPageFinished url=$url")
                injectRetryCode?.let { code ->
                    injectRetryCode = null
                    binding.webView.post { injectRedeem(code, isRetry = true) }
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

                // Google Drive (or other non-login) OAuth consent: open the exact URL in a Custom Tab
                // (Google blocks OAuth inside WebViews). login_hint in the URL pre-selects the account.
                if (isGoogleDriveOAuthUrl(url)) {
                    launchCustomTabExact(url)
                    return true
                }

                // If website loads /auth/google-start or accounts.google.com, open in Chrome Custom Tabs
                if (isGoogleAuthUrl(url)) {
                    val targetUrl = if (url.contains("app_mode=")) url else "https://b.indiacybercafe.com/auth/google-start?app_mode=1"
                    launchChromeCustomTab(targetUrl)
                    return true
                }

                // If WebView is directed to /app-auth/open or /app-auth/callback, intercept and run App Link handler
                if (url.contains("/app-auth/open") || url.contains("/app-auth/callback")) {
                    val uri = Uri.parse(url)
                    val code = uri.getQueryParameter("code")
                    if (!code.isNullOrEmpty() && codeRegex.matches(code)) {
                        if (code != lastHandledCode) {
                            lastHandledCode = code
                            Log.d(TAG, "Code received via shouldOverrideUrlLoading")
                            startAuthLoadingAndTimeout()
                            deliverCode(code)
                        }
                    }
                    return true
                }

                // Non-web schemes: UPI apps (Razorpay webview_intent), intent://, tel, mailto, whatsapp...
                if (!url.startsWith("http://") && !url.startsWith("https://") &&
                    !url.startsWith("about:") && !url.startsWith("javascript:") &&
                    !url.startsWith("data:") && !url.startsWith("blob:")) {
                    openExternalApp(url)
                    return true
                }
                return false
            }
        }

        binding.webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                val msg = consoleMessage?.message() ?: return super.onConsoleMessage(consoleMessage)
                if (msg.contains("appAuthBridge")) {
                    Log.d(TAG, "[web] $msg (${consoleMessage?.sourceId()}:${consoleMessage?.lineNumber()})")
                }
                return super.onConsoleMessage(consoleMessage)
            }

            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (!isAuthInProgress) {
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

                val acceptTypes = fileChooserParams?.acceptTypes
                val mode = fileChooserParams?.mode ?: FileChooserParams.MODE_OPEN
                val allowMultiple = (mode == FileChooserParams.MODE_OPEN_MULTIPLE)

                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiple)

                    if (!acceptTypes.isNullOrEmpty() && acceptTypes[0].isNotBlank()) {
                        val mimeType = acceptTypes[0]
                        type = mimeType
                        if (acceptTypes.size > 1) {
                            putExtra(Intent.EXTRA_MIME_TYPES, acceptTypes)
                        }
                    } else {
                        type = "*/*"
                    }
                }

                try {
                    val chooserIntent = Intent.createChooser(intent, "Select File")
                    fileChooserLauncher.launch(chooserIntent)
                } catch (e: Exception) {
                    fileUploadCallback?.onReceiveValue(null)
                    fileUploadCallback = null
                    return false
                }
                return true
            }
        }
    }

    /** Launches UPI / intent:// / other app deep links; for intent:// falls back to browser_fallback_url or Play Store. */
    private fun openExternalApp(url: String) {
        try {
            if (url.startsWith("intent:")) {
                val intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                }
                try {
                    startActivity(intent)
                } catch (_: Exception) {
                    val fallback = intent.getStringExtra("browser_fallback_url")
                    if (!fallback.isNullOrEmpty()) {
                        binding.webView.loadUrl(fallback)
                    } else intent.`package`?.let {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$it")))
                    }
                }
            } else {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
            Log.d(TAG, "Opened external app for scheme ${url.substringBefore(':')}")
        } catch (e: Exception) {
            Log.d(TAG, "No app for ${url.substringBefore(':')}: ${e.localizedMessage}")
            if (url.startsWith("upi:")) {
                Toast.makeText(this, "No UPI app found on this device", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun isGoogleDriveOAuthUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("accounts.google.com") &&
                (lower.contains("googleapis.com%2fauth%2fdrive") || lower.contains("googleapis.com/auth/drive"))
    }

    private fun launchCustomTabExact(url: String) {
        try {
            CustomTabsIntent.Builder().build().launchUrl(this, Uri.parse(url))
        } catch (_: Exception) {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}
        }
    }

    private fun isGoogleAuthUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("accounts.google.com") ||
                lower.contains("firebaseapp.com/__/auth") ||
                lower.contains("/__/auth/handler") ||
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

    override fun onDestroy() {
        timeoutRunnable?.let { timeoutHandler.removeCallbacks(it) }
        if (::binding.isInitialized) {
            binding.webView.destroy()
        }
        super.onDestroy()
    }
}

class AuthBridge(
    private val onResultCallback: (String) -> Unit,
    private val onOpenGoogleLoginCallback: (String) -> Unit,
    private val onOpenExternalUrlCallback: (String) -> Unit = {}
) {
    /** Opens an https URL exactly as given in a Chrome Custom Tab (e.g. Google Drive OAuth consent). */
    @JavascriptInterface
    fun openExternalUrl(url: String) {
        if (url.startsWith("https://")) onOpenExternalUrlCallback(url)
    }

    @Volatile
    var pendingCode: String? = null

    @JavascriptInterface
    fun getPendingAuthCode(): String? {
        val c = pendingCode
        pendingCode = null
        Log.d("appAuthBridge", "Website fetched pendingAuthCode: ${if (c != null) "code found" else "null"}")
        return c
    }

    @JavascriptInterface
    fun getPendingCustomToken(): String? = null

    @JavascriptInterface
    fun openGoogleLogin(url: String) {
        onOpenGoogleLoginCallback(url)
    }

    @JavascriptInterface
    fun onAuthResult(json: String) {
        Log.d("appAuthBridge", "onAuthResult received: $json")
        onResultCallback(json)
    }
}