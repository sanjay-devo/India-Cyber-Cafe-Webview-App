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
import com.indiacybercafe.app.base.BaseActivity
import com.indiacybercafe.app.databinding.ActivityMainBinding
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : BaseActivity() {

    private lateinit var binding: ActivityMainBinding
    private val webUrl = "https://b.indiacybercafe.com/?app_mode=1"
    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null
    private var isExchangingCode = false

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
        if (data.host == "b.indiacybercafe.com" &&
            (data.path?.startsWith("/app-auth/open") == true || data.path?.startsWith("/app-auth/callback") == true)
        ) {
            val code = data.getQueryParameter("code")
            if (!code.isNullOrEmpty() && !isExchangingCode) {
                redeemExchangeCode(code)
                return true
            }
        }
        return false
    }

    private fun redeemExchangeCode(code: String) {
        isExchangingCode = true
        binding.progressBar.visibility = View.VISIBLE

        Thread {
            try {
                val url = URL("https://b.indiacybercafe.com/api/auth/redeem-exchange-code")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("Accept", "application/json")
                conn.doOutput = true
                conn.connectTimeout = 10000
                conn.readTimeout = 10000

                val jsonBody = JSONObject().apply {
                    put("code", code)
                }

                OutputStreamWriter(conn.outputStream).use { writer ->
                    writer.write(jsonBody.toString())
                    writer.flush()
                }

                if (conn.responseCode == 200) {
                    val response = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                    val resJson = JSONObject(response)
                    val customToken = resJson.optString("customToken", "")

                    if (customToken.isNotEmpty()) {
                        runOnUiThread {
                            isExchangingCode = false
                            signInWebViewWithCustomToken(customToken)
                        }
                    } else {
                        runOnUiThread {
                            isExchangingCode = false
                            binding.progressBar.visibility = View.GONE
                            Toast.makeText(this, "Session exchange failed", Toast.LENGTH_SHORT).show()
                            binding.webView.loadUrl(webUrl)
                        }
                    }
                } else {
                    runOnUiThread {
                        isExchangingCode = false
                        binding.progressBar.visibility = View.GONE
                        Toast.makeText(this, "Exchange code expired or invalid", Toast.LENGTH_SHORT).show()
                        binding.webView.loadUrl(webUrl)
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    isExchangingCode = false
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this, "Network error during authentication", Toast.LENGTH_SHORT).show()
                    binding.webView.loadUrl(webUrl)
                }
            }
        }.start()
    }

    private fun signInWebViewWithCustomToken(customToken: String) {
        binding.progressBar.visibility = View.VISIBLE

        val script = """
            (function() {
                try {
                    var token = '$customToken';

                    // 1. Dispatch custom event for React/Next/Vite web app listener
                    window.dispatchEvent(new CustomEvent('icc_native_custom_token', {
                        detail: { customToken: token }
                    }));

                    // 2. Call custom website bootstrap function if defined on window
                    if (window.ICC_AUTH_BOOTSTRAP && typeof window.ICC_AUTH_BOOTSTRAP === 'function') {
                        window.ICC_AUTH_BOOTSTRAP(token);
                        return;
                    }

                    // 3. PostMessage fallback
                    window.postMessage({ type: 'ICC_NATIVE_CUSTOM_TOKEN', customToken: token }, '*');

                    // 4. Try window.firebase.auth() compat SDK if present
                    function executeSignIn() {
                        if (window.firebase && window.firebase.auth) {
                            var auth = window.firebase.auth();
                            auth.signInWithCustomToken(token)
                                .then(function() {
                                    window.location.href = 'https://b.indiacybercafe.com/?app_mode=1';
                                })
                                .catch(function(e) {
                                    console.error('Custom token sign-in error:', e);
                                    window.location.href = 'https://b.indiacybercafe.com/?app_mode=1';
                                });
                        } else {
                            setTimeout(function() {
                                if (window.location.pathname === '/app-auth/callback') {
                                    window.location.href = 'https://b.indiacybercafe.com/?app_mode=1';
                                }
                            }, 500);
                        }
                    }
                    executeSignIn();
                } catch(e) {
                    window.location.href = 'https://b.indiacybercafe.com/?app_mode=1';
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
                binding.progressBar.visibility = View.VISIBLE
                binding.layoutWebError.visibility = View.GONE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                binding.progressBar.visibility = View.GONE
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

                // Intercept Google Login to open in Chrome Custom Tabs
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