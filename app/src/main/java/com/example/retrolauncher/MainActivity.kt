package com.example.retrolauncher

import android.annotation.SuppressLint
import android.hardware.input.InputManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.RenderProcessGoneDetail
import android.widget.Toast
import android.widget.TextView
import android.view.Gravity
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var inputManager: InputManager? = null
    private var lastGamepadCount = -1
    private val padPollHandler = Handler(Looper.getMainLooper())
    private val padPollRunnable = object : Runnable {
        override fun run() {
            notifyGamepadChangeIfNeeded()
            padPollHandler.postDelayed(this, 2000)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Keep the screen on while the emulator is in the foreground.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val createdWebView = try {
            WebView(this).apply {
                setBackgroundColor(0xFF0D1117.toInt())
                overScrollMode = WebView.OVER_SCROLL_NEVER
                isFocusable = true
                isFocusableInTouchMode = true
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
            }
        } catch (t: Throwable) {
            showFallbackError("تعذر تشغيل متصفح الويب على هذا الجهاز: ${t.message}")
            return
        }
        webView = createdWebView
        setContentView(webView)
        hideSystemBars()

        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = true
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            useWideViewPort = true
            loadWithOverviewMode = true
        }

        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                // Renderer died (common on low-memory TV boxes). Recreate instead of crashing.
                try { view?.destroy() } catch (_: Exception) {}
                val fresh = try { WebView(this@MainActivity) } catch (t: Throwable) { null }
                if (fresh != null) {
                    webView = fresh
                    fresh.setBackgroundColor(0xFF0D1117.toInt())
                    setContentView(fresh)
                    fresh.webViewClient = this
                    fresh.settings.javaScriptEnabled = true
                    fresh.settings.domStorageEnabled = true
                    fresh.loadUrl("file:///android_asset/index.html")
                }
                return true
            }
        }
        webView.loadUrl("file:///android_asset/index.html")

        inputManager = getSystemService(INPUT_SERVICE) as? InputManager
        lastGamepadCount = countGamepads()
    }

    override fun onResume() {
        super.onResume()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
        padPollHandler.post(padPollRunnable)
    }

    override fun onPause() {
        padPollHandler.removeCallbacks(padPollRunnable)
        super.onPause()
    }

    override fun onGenericMotionEvent(event: android.view.MotionEvent): Boolean {
        if (event.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK ||
            event.source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD
        ) {
            notifyGamepadChangeIfNeeded()
        }
        return super.onGenericMotionEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && event.device != null &&
            (event.device.supportsSource(InputDevice.SOURCE_GAMEPAD) ||
                event.device.supportsSource(InputDevice.SOURCE_JOYSTICK))
        ) {
            notifyGamepadChangeIfNeeded()
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun countGamepads(): Int {
        val ids = InputDevice.getDeviceIds()
        var count = 0
        for (id in ids) {
            val device = InputDevice.getDevice(id) ?: continue
            if (device.supportsSource(InputDevice.SOURCE_GAMEPAD) ||
                device.supportsSource(InputDevice.SOURCE_JOYSTICK)
            ) {
                count++
            }
        }
        return count
    }

    private fun notifyGamepadChangeIfNeeded() {
        val count = countGamepads()
        if (lastGamepadCount < 0) {
            lastGamepadCount = count
            return
        }
        if (count != lastGamepadCount) {
            val msg = if (count > lastGamepadCount) "تم توصيل يد تحكم" else "تم فصل يد التحكم"
            lastGamepadCount = count
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            webView.evaluateJavascript(
                "window.dispatchEvent(new Event('hjs-pad-changed'));" +
                    "if(window.__hjsPadToast)window.__hjsPadToast('" + msg + "');",
                null
            )
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (::webView.isInitialized) {
            webView.evaluateJavascript(
                "(function(){ return (window.hjsHandleBack && window.hjsHandleBack()) ? '1' : '0'; })()"
            ) { result ->
                if (result?.trim('"') != "1") {
                    @Suppress("DEPRECATION")
                    super.onBackPressed()
                }
            }
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            hideSystemBars()
        }
    }

    private fun showFallbackError(message: String) {
        val tv = TextView(this).apply {
            text = "H.J.S\n\n$message\n\nجرّب إعادة تشغيل التلفاز، أو حدّث WebView من متجر التطبيقات، ثم افتح التطبيق مرة أخرى."
            textSize = 18f
            setTextColor(0xFFF8FAFC.toInt())
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            setBackgroundColor(0xFF0F172A.toInt())
        }
        setContentView(tv)
    }

    private fun hideSystemBars() {
        try {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
        } catch (_: Exception) {}
    }
}
