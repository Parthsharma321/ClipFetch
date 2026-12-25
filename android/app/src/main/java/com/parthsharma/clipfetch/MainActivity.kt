package com.parthsharma.clipfetch

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var progressBar: ProgressBar
    private lateinit var offlinePanel: LinearLayout
    private lateinit var offlineMsg: TextView

    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null
    private var pendingSharedUrl: String? = null
    private var pageLoadedOnce = false

    private val prefs by lazy { getSharedPreferences("clipfetch_prefs", Context.MODE_PRIVATE) }

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        fileUploadCallback?.onReceiveValue(uris)
        fileUploadCallback = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        swipeRefresh = findViewById(R.id.swipeRefresh)
        progressBar = findViewById(R.id.progressBar)
        offlinePanel = findViewById(R.id.offlinePanel)
        offlineMsg = findViewById(R.id.offlineMsg)

        setupWebView()
        setupControls()
        handleShareIntent(intent)
        loadServer()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
        injectSharedUrlIfReady()
    }

    private fun getServerUrl(): String {
        return prefs.getString("server_url", getString(R.string.default_server_url))
            ?.trim()
            ?.trimEnd('/')
            .orEmpty()
            .ifBlank { getString(R.string.default_server_url) }
    }

    private fun saveServerUrl(url: String) {
        val cleaned = url.trim().trimEnd('/').let {
            if (it.startsWith("http://") || it.startsWith("https://")) it else "http://$it"
        }
        prefs.edit().putString("server_url", cleaned).apply()
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
            val urlRegex = Regex("""https?://\S+""")
            val found = urlRegex.find(sharedText)?.value ?: sharedText.trim()
            if (found.isNotBlank()) {
                pendingSharedUrl = found
            }
        }
    }

    private fun injectSharedUrlIfReady() {
        val shared = pendingSharedUrl ?: return
        if (!pageLoadedOnce) return
        val jsUrl = JSONObject.quote(shared)
        val js = """
            (function() {
                var input = document.getElementById('urlInput');
                if (input) {
                    input.value = $jsUrl;
                    input.dispatchEvent(new Event('input', { bubbles: true }));
                    var form = document.getElementById('urlForm');
                    if (form) form.requestSubmit();
                }
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
        pendingSharedUrl = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        WebView.setWebContentsDebuggingEnabled(false)
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.setBackgroundColor(getColor(R.color.cf_bg))
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = false
            displayZoomControls = false
            allowFileAccess = true
            textZoom = 100
        }

        // Native Android DownloadManager for maximum speed & background downloads!
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            try {
                val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                val req = DownloadManager.Request(Uri.parse(url)).apply {
                    setMimeType(mimeType)
                    addRequestHeader("User-Agent", userAgent)
                    val cookies = CookieManager.getInstance().getCookie(url)
                    if (!cookies.isNullOrBlank()) addRequestHeader("Cookie", cookies)
                    setTitle(fileName)
                    setDescription("Downloading via ClipFetch")
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                    setAllowedOverMetered(true)
                    setAllowedOverRoaming(true)
                }
                val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                dm.enqueue(req)
                Toast.makeText(this, "Downloading: $fileName", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Opening download in browser...", Toast.LENGTH_SHORT).show()
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
                progressBar.progress = newProgress
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileUploadCallback?.onReceiveValue(null)
                fileUploadCallback = filePathCallback
                return try {
                    fileChooserParams?.createIntent()?.let { fileChooserLauncher.launch(it) }
                    true
                } catch (e: Exception) {
                    fileUploadCallback = null
                    false
                }
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                swipeRefresh.isRefreshing = false
                if (url != null && !url.startsWith("about:")) {
                    pageLoadedOnce = true
                    offlinePanel.visibility = View.GONE
                    webView.visibility = View.VISIBLE
                    injectSharedUrlIfReady()
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    swipeRefresh.isRefreshing = false
                    pageLoadedOnce = false
                    offlineMsg.text = "Could not connect to:\n${getServerUrl()}\n\nStart start-fast-wifi.bat (same Wi-Fi) or start-tailscale.bat (remote) on your PC."
                    offlinePanel.visibility = View.VISIBLE
                    webView.visibility = View.GONE
                }
            }
        }
    }

    private fun setupControls() {
        swipeRefresh.setColorSchemeColors(getColor(R.color.cf_accent))
        swipeRefresh.setProgressBackgroundColorSchemeColor(getColor(R.color.cf_surface))
        swipeRefresh.setOnRefreshListener {
            if (offlinePanel.visibility == View.VISIBLE) loadServer() else webView.reload()
        }

        findViewById<TextView>(R.id.btnRefresh).setOnClickListener {
            if (offlinePanel.visibility == View.VISIBLE) loadServer() else webView.reload()
        }
        findViewById<TextView>(R.id.btnServer).setOnClickListener { showServerDialog() }
        findViewById<TextView>(R.id.btnAbout).setOnClickListener { showAboutDialog() }
        findViewById<Button>(R.id.btnRetry).setOnClickListener { loadServer() }
        findViewById<Button>(R.id.btnChangeServer).setOnClickListener { showServerDialog() }
    }

    private fun loadServer() {
        offlinePanel.visibility = View.GONE
        webView.visibility = View.VISIBLE
        webView.loadUrl(getServerUrl())
    }

    private fun showServerDialog() {
        val input = EditText(this).apply {
            setText(getServerUrl())
            hint = "http://192.168.1.5:8000 or Tailscale URL"
            setPadding(48, 32, 48, 32)
            setSingleLine(true)
        }
        AlertDialog.Builder(this)
            .setTitle("ClipFetch Server URL")
            .setMessage("Same Wi-Fi/hotspot: use the URL from start-fast-wifi.bat (fastest!).\nRemote: use your Tailscale URL from start-tailscale.bat.")
            .setView(input)
            .setPositiveButton("Connect") { _, _ ->
                saveServerUrl(input.text.toString())
                loadServer()
            }
            .setNeutralButton("Use Tailscale") { _, _ ->
                saveServerUrl(getString(R.string.default_server_url))
                loadServer()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAboutDialog() {
        val licenseText = try {
            assets.open("LICENSE").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            "MIT License\n\nCopyright (c) 2026 ${BuildConfig.APP_AUTHOR}"
        }
        AlertDialog.Builder(this)
            .setTitle("ClipFetch v${BuildConfig.VERSION_NAME}")
            .setMessage("Developer: ${BuildConfig.APP_AUTHOR}\n\nSupports YouTube, Instagram, Facebook, X (Twitter), and Spotify.\nShare any link straight to ClipFetch from those apps!\n\n$licenseText")
            .setPositiveButton("Close", null)
            .show()
    }
}
