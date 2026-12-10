package com.otzerhachassidus.car

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var browser: WebView
    private lateinit var searchBox: EditText
    private val homeUrl = "https://otzerhachassidus.com/"
    private val handler = Handler(Looper.getMainLooper())
    private val preferences by lazy { getSharedPreferences("otzar_car_state", MODE_PRIVATE) }
    private var pageLoading = false
    private var restoreScrollY = 0

    private val saveScrollRunnable = Runnable { savePosition() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(10, 6, 10, 6)
            setBackgroundColor(Color.rgb(18, 25, 35))
        }
        root.addView(TextView(this).apply {
            text = "אוצר החסידות"
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 6)
        }, LinearLayout.LayoutParams(-1, -2))

        val searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        searchBox = EditText(this).apply {
            hint = "חיפוש שיעור, ספר או נושא באתר…"
            textSize = 21f
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setPadding(12, 0, 12, 0)
            setBackgroundColor(Color.rgb(45, 57, 72))
        }
        searchRow.addView(searchBox, LinearLayout.LayoutParams(0, 58, 1f))
        searchRow.addView(button("חפש", 20f) { searchOnSite() }, LinearLayout.LayoutParams(112, 58))
        root.addView(searchRow)

        val savedUrl = preferences.getString("last_url", homeUrl)
            ?.takeIf { it.startsWith("https://otzerhachassidus.com/") } ?: homeUrl
        restoreScrollY = preferences.getInt("scroll_y", 0)

        browser = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    pageLoading = true
                    super.onPageStarted(view, url, favicon)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    pageLoading = false
                    if (url != null && url.startsWith("https://otzerhachassidus.com/")) {
                        preferences.edit().putString("last_url", url).apply()
                    }
                    applyReadableListStyle()
                    restoreSavedScroll()
                }
            }
            setOnScrollChangeListener { _, _, _, _, _ ->
                if (!pageLoading) {
                    handler.removeCallbacks(saveScrollRunnable)
                    handler.postDelayed(saveScrollRunnable, 450)
                }
            }
            setBackgroundColor(Color.WHITE)
        }
        root.addView(browser, LinearLayout.LayoutParams(-1, 0, 1f))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        controls.addView(button("▶ נגן", 23f) { media("play") }, LinearLayout.LayoutParams(0, 66, 1f))
        controls.addView(button("Ⅱ השהה", 23f) { media("pause") }, LinearLayout.LayoutParams(0, 66, 1f))
        controls.addView(button("■ עצור", 23f) { media("stop") }, LinearLayout.LayoutParams(0, 66, 1f))
        controls.addView(button("⌂ ראשי", 21f) {
            restoreScrollY = 0
            preferences.edit().putString("last_url", homeUrl).putInt("scroll_y", 0).apply()
            browser.loadUrl(homeUrl)
        }, LinearLayout.LayoutParams(0, 66, 1f))
        root.addView(controls)
        setContentView(root)

        if (savedInstanceState != null) {
            browser.restoreState(savedInstanceState)
        } else {
            browser.loadUrl(savedUrl)
        }
    }

    private fun applyReadableListStyle() {
        val css = """
            li, li a,
            .elementor-post__title, .entry-title, .post-title, .wp-block-post-title,
            .jet-listing-dynamic-link__link, .jet-listing-dynamic-field__content,
            .woocommerce-loop-product__title {
                font-size: 24px !important;
                line-height: 1.45 !important;
            }
            nav li a, .menu a, .elementor-nav-menu a {
                font-size: 23px !important;
                line-height: 1.4 !important;
            }
        """.trimIndent()
        val quotedCss = org.json.JSONObject.quote(css)
        browser.evaluateJavascript(
            "(function(){var s=document.getElementById('otzar-car-readable-list');" +
                "if(!s){s=document.createElement('style');s.id='otzar-car-readable-list';" +
                "document.head.appendChild(s);}s.textContent=$quotedCss;})();",
            null
        )
    }

    private fun restoreSavedScroll() {
        val y = restoreScrollY.coerceAtLeast(0)
        if (y == 0) return
        // Some pages load their lesson list after the initial page load; restore more than once.
        listOf(500L, 1400L, 2800L).forEach { delay ->
            handler.postDelayed({
                if (::browser.isInitialized) browser.scrollTo(0, y)
            }, delay)
        }
    }

    private fun savePosition() {
        if (!::browser.isInitialized) return
        val url = browser.url
        val edit = preferences.edit().putInt("scroll_y", browser.scrollY)
        if (url != null && url.startsWith("https://otzerhachassidus.com/")) {
            edit.putString("last_url", url)
        }
        edit.apply()
    }

    private fun button(label: String, size: Float, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = size
        isAllCaps = false
        setTextColor(Color.WHITE)
        setBackgroundColor(Color.rgb(31, 105, 145))
        setOnClickListener { action() }
    }

    private fun searchOnSite() {
        val query = searchBox.text.toString().trim()
        if (query.isEmpty()) return
        val quoted = org.json.JSONObject.quote(query)
        val js = """
            (function() {
              const q = $quoted;
              const fields = Array.from(document.querySelectorAll('input[type=search],input[type=text],input:not([type])'));
              const field = fields.find(e => e.offsetWidth > 0 && e.offsetHeight > 0);
              if (!field) { alert('לא נמצא שדה חיפוש בעמוד. אפשר לחפש באתר עצמו.'); return; }
              field.focus(); field.value = q;
              field.dispatchEvent(new Event('input', {bubbles:true}));
              field.dispatchEvent(new Event('change', {bubbles:true}));
              const form = field.closest('form');
              if (form) form.requestSubmit();
              else field.dispatchEvent(new KeyboardEvent('keydown', {key:'Enter', bubbles:true}));
            })();
        """.trimIndent()
        browser.evaluateJavascript(js, null)
    }

    private fun media(command: String) {
        val js = when (command) {
            "play" -> "document.querySelectorAll('audio,video').forEach(m => m.play().catch(()=>{}));"
            "pause" -> "document.querySelectorAll('audio,video').forEach(m => m.pause());"
            else -> "document.querySelectorAll('audio,video').forEach(m => {m.pause();m.currentTime=0;});"
        }
        browser.evaluateJavascript("try{$js}catch(e){}", null)
    }

    override fun onPause() {
        savePosition()
        super.onPause()
    }

    override fun onStop() {
        savePosition()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        savePosition()
        browser.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (browser.canGoBack()) browser.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        savePosition()
        handler.removeCallbacks(saveScrollRunnable)
        browser.destroy()
        super.onDestroy()
    }
}
