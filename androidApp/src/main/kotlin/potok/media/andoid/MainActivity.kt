package potok.media.andoid

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.webkit.*
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.FrameLayout

/**
 * Hosts the Potok web UI (a hosted PWA) in a WebView. The UI is loaded from the public
 * URL [FRONTEND_URL]; its Service Worker handles caching/offline and silent updates, so
 * the app never needs rebuilding to ship web changes. Video playback is delegated to the
 * native [PlayerActivity] through the `AndroidBridge` JS interface.
 */
class MainActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var mainContainer: FrameLayout
    private lateinit var offlineLayout: LinearLayout
    private var offlineRetryButton: Button? = null
    private var isErrorState = false

    private var fpsTextView: TextView? = null
    private var frameCount = 0
    private var lastFpsUpdateTime = 0L
    private val fpsHandler = Handler(Looper.getMainLooper())
    private val fpsRunnable = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            val elapsed = now - lastFpsUpdateTime
            if (elapsed >= 1000) {
                val fps = (frameCount * 1000 / elapsed).toInt()
                val currentUrl = if (::webView.isInitialized) webView.url ?: "loading..." else "init..."
                fpsTextView?.text = "FPS: $fps\nURL: $currentUrl"
                frameCount = 0
                lastFpsUpdateTime = now
            }
            fpsHandler.postDelayed(this, 1000)
        }
    }

    private val frameMetricsListener = Window.OnFrameMetricsAvailableListener { _, _, _ ->
        frameCount++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)

        mainContainer = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#0f0f12"))
        }

        setupWebView()
        setupOfflineLayout()
        setupFpsCounter()

        mainContainer.addView(webView)
        mainContainer.addView(offlineLayout)
        fpsTextView?.let { mainContainer.addView(it) }

        setContentView(mainContainer)

        loadFrontend()
    }

    private fun setupFpsCounter() {
        fpsTextView = TextView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                setMargins(24, 24, 24, 0)
            }
            setTextColor(Color.GREEN)
            setBackgroundColor(Color.parseColor("#80000000"))
            setPadding(12, 6, 12, 6)
            textSize = 12f
            text = "FPS: --\nURL: --"
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )

            // Native D-pad focusability
            isFocusable = true
            isFocusableInTouchMode = true

            // Disable scrollbars and overscroll to reduce rendering overhead
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER

            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT

            // No zoom
            settings.setSupportZoom(false)
            settings.builtInZoomControls = false
            settings.displayZoomControls = false

            // Offscreen pre-rastering for smoother TV scrolling
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                settings.offscreenPreRaster = true
            }

            // High priority for the renderer process
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }

            // Allow cleartext player-server/TorrServer (LAN HTTP) from the HTTPS frontend
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW

            // TV User Agent so the React app applies TV layout rules
            settings.userAgentString = settings.userAgentString + " PotokTV/AndroidTV WebView"

            webViewClient = object : WebViewClient() {
                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    if (request?.isForMainFrame == true) {
                        showOfflineScreen()
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (!isErrorState) {
                        webView.visibility = View.VISIBLE
                        offlineLayout.visibility = View.GONE
                        webView.requestFocus()
                    }
                }
            }

            addJavascriptInterface(AndroidBridge(), "AndroidBridge")
            requestFocus()
        }
    }

    private fun setupOfflineLayout() {
        offlineLayout = LinearLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0f0f12"))
            visibility = View.GONE
        }

        val title = TextView(this).apply {
            text = "Связь потеряна"
            textSize = 28f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 16)
        }

        val desc = TextView(this).apply {
            text = "Не удалось загрузить приложение.\nПроверьте подключение к интернету."
            textSize = 16f
            setTextColor(Color.parseColor("#8e8e93"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
        }

        val retryBtn = Button(this).apply {
            text = "Повторить"
            setPadding(32, 16, 32, 16)
            setBackgroundColor(Color.parseColor("#6366f1"))
            setTextColor(Color.WHITE)
            isFocusable = true
            setOnClickListener { loadFrontend() }
        }
        offlineRetryButton = retryBtn

        offlineLayout.addView(title)
        offlineLayout.addView(desc)
        offlineLayout.addView(retryBtn)
    }

    private fun loadFrontend() {
        isErrorState = false
        offlineLayout.visibility = View.GONE
        webView.visibility = View.VISIBLE
        webView.loadUrl(FRONTEND_URL)
        webView.requestFocus()
    }

    private fun showOfflineScreen() {
        isErrorState = true
        webView.visibility = View.GONE
        offlineLayout.visibility = View.VISIBLE
        offlineRetryButton?.requestFocus()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Back: let the React router handle navigation steps
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_DOWN) {
            if (!isErrorState) {
                webView.evaluateJavascript(
                    "javascript:window.dispatchEvent(new CustomEvent('potok-back-pressed'));",
                    null
                )
                return true
            }
        }

        // Forward D-pad keys to the WebView (spatial navigation lives in the web app)
        if (webView.visibility == View.VISIBLE && !isErrorState) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER -> {
                    webView.requestFocus()
                    webView.dispatchKeyEvent(event)
                    return true
                }
            }
        }

        return super.dispatchKeyEvent(event)
    }

    override fun onPause() {
        super.onPause()
        webView.onPause()
        webView.pauseTimers()
        fpsHandler.removeCallbacks(fpsRunnable)
        try {
            window.removeOnFrameMetricsAvailableListener(frameMetricsListener)
        } catch (e: Exception) {
            // ignore
        }
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
        webView.resumeTimers()
        if (!isErrorState) webView.requestFocus() else offlineRetryButton?.requestFocus()
        window.addOnFrameMetricsAvailableListener(frameMetricsListener, fpsHandler)
        lastFpsUpdateTime = System.currentTimeMillis()
        frameCount = 0
        fpsHandler.postDelayed(fpsRunnable, 1000)
    }

    /** JavaScript bridge exposed to the web app as `window.AndroidBridge`. */
    inner class AndroidBridge {
        @JavascriptInterface
        fun playVideo(payloadJson: String) {
            try {
                val json = org.json.JSONObject(payloadJson)
                val intent = Intent(this@MainActivity, PlayerActivity::class.java).apply {
                    putExtra("video_url", json.optString("streamUrl", ""))
                    putExtra("title", json.optString("title", ""))
                    putExtra("media_id", json.optInt("id", 0))
                    putExtra("media_type", json.optString("mediaType", "movie"))
                    putExtra("season", json.optInt("season", 0))
                    putExtra("episode", json.optInt("episode", 0))
                }
                startActivity(intent)
            } catch (e: Exception) {
                android.util.Log.e("AndroidBridge", "Failed to parse playVideo payload", e)
            }
        }

        @JavascriptInterface
        fun exitApp() {
            finish()
        }

        @JavascriptInterface
        fun clearAppCache() {
            runOnUiThread {
                webView.clearCache(true)
                WebStorage.getInstance().deleteAllData()
                loadFrontend()
            }
        }
    }

    companion object {
        // Local test build (vite preview). Switch to "https://potok.rip" for production.
        const val FRONTEND_URL = "http://192.168.1.175:4173/"
    }
}
