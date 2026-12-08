package com.zukatune.app.auth

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.zukatune.app.data.spotify.SpotifyAuthClient

/**
 * Isolated 1-tap Spotify WebView login Activity hosted in `android:process=":login"`.
 * Captures `sp_dc` / `sp_key` cookies from open.spotify.com without requiring a Developer Client ID.
 */
class SpotifyLoginActivity : ComponentActivity() {

    private var webView: WebView? = null
    private var progressBar: ProgressBar? = null
    private var completed = false
    private val handler = Handler(Looper.getMainLooper())
    private val cookiePollRunnable = object : Runnable {
        override fun run() {
            if (completed || isFinishing) return
            tryCaptureCookies()
            if (!completed && !isFinishing) {
                handler.postDelayed(this, COOKIE_POLL_MS)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0A0A0D"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            fitsSystemWindows = true
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#13141A"))
            val padH = dp(12)
            val padV = dp(8)
            setPadding(padH, padV, padH, padV)
        }

        val btnCancel = Button(this).apply {
            text = "Batal"
            setTextColor(Color.parseColor("#9BA0B0"))
            setBackgroundColor(Color.TRANSPARENT)
            isAllCaps = false
            setOnClickListener {
                setResult(Activity.RESULT_CANCELED)
                finish()
            }
        }

        val titleView = TextView(this).apply {
            text = "Masuk Spotify"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val btnDone = Button(this).apply {
            text = "Selesai"
            setTextColor(Color.parseColor("#1DB954"))
            setBackgroundColor(Color.TRANSPARENT)
            isAllCaps = false
            setOnClickListener { tryCaptureCookies() }
        }

        header.addView(btnCancel)
        header.addView(titleView)
        header.addView(btnDone)
        root.addView(
            header,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = false
            max = 100
            visibility = View.GONE
        }
        progressBar = progress
        root.addView(
            progress,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3))
        )

        val wv = WebView(this)
        webView = wv
        root.addView(
            wv,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        setContentView(root)

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(wv, true)

        if (intent.getBooleanExtra(EXTRA_CLEAR_COOKIES, true)) {
            cookieManager.removeAllCookies(null)
            cookieManager.flush()
        }

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = CHROME_MOBILE_UA
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressBar?.apply {
                    this.progress = newProgress
                    visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
                }
            }
        }

        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString().orEmpty()
                if (url.contains("open.spotify.com")) {
                    tryCaptureCookies()
                }
                return false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val u = url.orEmpty()
                if (u.contains("open.spotify.com") || u.contains("accounts.spotify.com")) {
                    tryCaptureCookies()
                }
            }
        }

        wv.loadUrl(SpotifyAuthClient.LOGIN_URL)
        handler.postDelayed(cookiePollRunnable, COOKIE_POLL_MS)
    }

    private fun tryCaptureCookies() {
        if (completed) return
        val cm = CookieManager.getInstance()
        cm.flush()
        val combined = listOfNotNull(
            cm.getCookie("https://open.spotify.com"),
            cm.getCookie("https://accounts.spotify.com")
        ).joinToString("; ")
        val pairs = parseCookiePairs(combined)
        val spDc = pairs["sp_dc"].orEmpty().trim()
        if (spDc.isBlank() || spDc.equals("null", ignoreCase = true) || spDc.equals("deleted", ignoreCase = true)) {
            return
        }
        val spKey = pairs["sp_key"].orEmpty().trim()
        deliverSuccessAndFinish(spDc, spKey)
    }

    private fun parseCookiePairs(cookieHeader: String): Map<String, String> {
        if (cookieHeader.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        cookieHeader.split(';').forEach { part ->
            val idx = part.indexOf('=')
            if (idx > 0) {
                val k = part.substring(0, idx).trim()
                val v = part.substring(idx + 1).trim()
                if (k.isNotEmpty() && v.isNotEmpty()) out[k] = v
            }
        }
        return out
    }

    private fun deliverSuccessAndFinish(spDc: String, spKey: String) {
        if (completed) return
        completed = true
        handler.removeCallbacks(cookiePollRunnable)
        val data = Intent().apply {
            putExtra(EXTRA_SP_DC, spDc)
            if (spKey.isNotEmpty()) putExtra(EXTRA_SP_KEY, spKey)
        }
        setResult(Activity.RESULT_OK, data)
        clearWebViewSessionData(webView)
        finish()
    }

    private fun clearWebViewSessionData(view: WebView?) {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
        runCatching { WebStorage.getInstance().deleteAllData() }
        runCatching {
            view?.clearCache(true)
            view?.clearHistory()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(cookiePollRunnable)
        clearWebViewSessionData(webView)
        webView?.apply {
            stopLoading()
            webChromeClient = null
            webViewClient = WebViewClient()
            removeAllViews()
            destroy()
        }
        webView = null
        super.onDestroy()

        Handler(Looper.getMainLooper()).postDelayed({
            Process.killProcess(Process.myPid())
        }, 600L)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    companion object {
        const val EXTRA_SP_DC = "extra_spotify_sp_dc"
        const val EXTRA_SP_KEY = "extra_spotify_sp_key"
        const val EXTRA_CLEAR_COOKIES = "extra_spotify_clear_cookies"
        private const val COOKIE_POLL_MS = 1_200L
        private const val CHROME_MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        fun createIntent(context: Context, clearExistingCookies: Boolean = true): Intent =
            Intent(context, SpotifyLoginActivity::class.java).apply {
                putExtra(EXTRA_CLEAR_COOKIES, clearExistingCookies)
            }
    }
}
