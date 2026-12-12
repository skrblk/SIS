package io.github.sykoram.sis

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ImageButton
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.drawerlayout.widget.DrawerLayout
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout

class MainActivity : AppCompatActivity() {
    lateinit var drawerLayout: DrawerLayout

    lateinit var webView: WebView

    lateinit var refreshLayout: SwipeRefreshLayout

    var pageFinished = true

    val webClient: WebViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            if (isUrlAllowed(request.url)) {
                return false
            }

            openExternalUrl(request.url)
            return true
        }

        override fun onPageStarted(view: WebView, url: String, bitmap: Bitmap?) {
            super.onPageStarted(view, url, bitmap)

            pageFinished = false

            if (!refreshLayout.isRefreshing) {
                refreshLayout.isRefreshing = true
            }

            if (isSisUrl(url)) {
                addPageIdentifiersToBody(view, url)

                resources.openRawResource(R.raw.script0)
                    .use { ins -> view.evaluateJavascript(readFileToString(ins), null) }
            }
        }

        override fun onPageFinished(view: WebView, url: String) {
            super.onPageFinished(view, url)

            if (isSisUrl(url)) {
                addPageIdentifiersToBody(view, url)

                resources.openRawResource(R.raw.script0)
                    .use { ins -> view.evaluateJavascript(readFileToString(ins), null) }
                resources.openRawResource(R.raw.script1)
                    .use { ins -> view.evaluateJavascript(readFileToString(ins), null) }
            }

            pageFinished = true
            onPageLoaded(view)
        }

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            return replaceRequestWithAssets(request, assets) ?: super.shouldInterceptRequest(view, request)
        }
    }

    val webChromeClient: WebChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            if (newProgress < 100 && !refreshLayout.isRefreshing) {
                refreshLayout.isRefreshing = true
            }
            if (newProgress == 100 && pageFinished) {
                onPageLoaded(view)
            }
        }
    }

    val downloadListener: DownloadListener =
        DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            if (url.isNullOrBlank()) {
                Toast.makeText(applicationContext, R.string.download_failed, Toast.LENGTH_SHORT).show()
                return@DownloadListener
            }

            val parsedUri = url.toUri()
            val scheme = parsedUri.scheme?.lowercase()
            if (scheme != "http" && scheme != "https") {
                openExternalUrl(parsedUri)
                return@DownloadListener
            }

            try {
                val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                val request = DownloadManager.Request(parsedUri)
                CookieManager.getInstance().getCookie(url)?.let { request.addRequestHeader("cookie", it) }
                if (!userAgent.isNullOrBlank()) {
                    request.addRequestHeader("User-Agent", userAgent)
                }
                if (!mimeType.isNullOrBlank()) {
                    request.setMimeType(mimeType)
                }
                request.setTitle(fileName)
                request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)

                Toast.makeText(applicationContext, R.string.downloading_file, Toast.LENGTH_LONG).show()
            } catch (_: Exception) {
                Toast.makeText(applicationContext, R.string.download_failed, Toast.LENGTH_SHORT).show()
            }
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_main)

        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true)
        }

        drawerLayout = findViewById(R.id.drawerLayout)
        applySystemBarInsets()

        findViewById<ImageButton>(R.id.openExternallyButton).setOnClickListener {
            openPageExternally()
        }
        findViewById<ImageButton>(R.id.refreshButton).setOnClickListener {
            refreshPage()
        }

        // open drawer on first run
        val settings = getSharedPreferences("SharedPrefsFile", 0)
        if (settings.getBoolean("first_run", true)) {
            drawerLayout.openDrawer(GravityCompat.START, true)
            settings.edit().putBoolean("first_run", false).apply()
        }

        webView = findViewById(R.id.webView)
        webView.webViewClient = webClient
        webView.webChromeClient = webChromeClient
        webView.setDownloadListener(downloadListener)
        webView.settings.cacheMode = WebSettings.LOAD_DEFAULT
        webView.settings.javaScriptEnabled = true
        webView.visibility = View.GONE
        webView.loadUrl("https://is.cuni.cz/studium/index.php")

        refreshLayout = findViewById(R.id.swipeRefreshLayout)
        refreshLayout.setColorSchemeResources(R.color.primary_blue)
        refreshLayout.isEnabled = false

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    when {
                        drawerLayout.isDrawerOpen(GravityCompat.START) -> {
                            drawerLayout.closeDrawer(GravityCompat.START)
                        }
                        webView.canGoBack() -> {
                            webView.goBack()
                        }
                        else -> {
                            isEnabled = false
                            onBackPressedDispatcher.onBackPressed()
                            isEnabled = true
                        }
                    }
                }
            },
        )
    }

    private fun applySystemBarInsets() {
        val mainContent = findViewById<View>(R.id.mainContent)
        val statusBarScrim = findViewById<View>(R.id.statusBarScrim)
        val drawerHeader = findViewById<View>(R.id.drawerHeader)
        val drawerFooterIcons = findViewById<View>(R.id.drawerFooterIcons)

        val drawerHeaderInitialTop = drawerHeader.paddingTop
        val drawerFooterInitialBottom = drawerFooterIcons.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(drawerLayout) { _, windowInsets ->
            val systemBars = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            val ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime())

            statusBarScrim.updateLayoutParams { height = systemBars.top }
            mainContent.setPadding(
                systemBars.left,
                0,
                systemBars.right,
                maxOf(systemBars.bottom, ime.bottom),
            )
            drawerHeader.setPadding(
                drawerHeader.paddingLeft,
                drawerHeaderInitialTop + systemBars.top,
                drawerHeader.paddingRight,
                drawerHeader.paddingBottom,
            )
            drawerFooterIcons.setPadding(
                drawerFooterIcons.paddingLeft,
                drawerFooterIcons.paddingTop,
                drawerFooterIcons.paddingRight,
                drawerFooterInitialBottom + systemBars.bottom,
            )
            windowInsets
        }
        ViewCompat.requestApplyInsets(drawerLayout)
    }

    private fun openExternalUrl(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(applicationContext, R.string.no_app_for_link, Toast.LENGTH_SHORT).show()
        }
    }

    fun onPageLoaded(view: WebView) {
        refreshLayout.isRefreshing = false
        if (view.visibility == View.GONE) {
            view.visibility = View.VISIBLE
        }

        CookieManager.getInstance().flush()
    }

    fun openPageExternally() {
        webView.url?.let {
            openExternalUrl(it.toUri())
            drawerLayout.closeDrawers()
        }
    }

    fun refreshPage() {
        webView.reload()
        drawerLayout.closeDrawers()
    }
}
