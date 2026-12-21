package com.example.reels

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.*
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import org.json.JSONObject
import java.io.ByteArrayInputStream

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var rootContainer: FrameLayout
    private lateinit var fullscreenContainer: FrameLayout
    private lateinit var progressBar: ProgressBar
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    private val allowedDomains = listOf(
        "reels.cc", "7reels.cc", "cloudflare.com", "challenges.cloudflare.com"
    )

    private val adHosts = listOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "popads.net", "popcash.net", "adsterra.com", "exoclick.com",
        "propellerads.com", "juicyads.com", "trafficjunky.com", "adnxs.com",
        "outbrain.com", "taboola.com", "mgid.com", "revcontent.com",
        "onclickads.net", "hilltopads.net", "richpush.co", "pushame.com"
    )

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        rootContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#111111"))
        }

        fullscreenContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
        }

        progressBar = ProgressBar(this).apply {
            isIndeterminate = true
        }

        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#111111"))
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isFocusable = true
            isFocusableInTouchMode = true

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                cacheMode = WebSettings.LOAD_DEFAULT
                mediaPlaybackRequiresUserGesture = false
                allowFileAccess = false
                allowContentAccess = false
                setSupportMultipleWindows(false)
                javaScriptCanOpenWindowsAutomatically = false
                useWideViewPort = true
                loadWithOverviewMode = true
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                userAgentString = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            }

            webViewClient = object : WebViewClient() {

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val host = request?.url?.host?.lowercase() ?: return false
                    return !allowedDomains.any { host == it || host.endsWith(".$it") }
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val host = request?.url?.host?.lowercase()
                        ?: return super.shouldInterceptRequest(view, request)

                    if (adHosts.any { host == it || host.endsWith(".$it") }) {
                        return WebResourceResponse(
                            "text/plain",
                            "UTF-8",
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    progressBar.visibility = View.GONE
                    CookieManager.getInstance().flush()
                    injectTvUiEnhancements(view)
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (customView != null) {
                        hideCustomView()
                        return
                    }
                    customView = view
                    customViewCallback = callback
                    fullscreenContainer.addView(
                        view,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                    fullscreenContainer.visibility = View.VISIBLE
                    webView.visibility = View.GONE
                    toggleImmersiveMode(true)
                }

                override fun onHideCustomView() {
                    hideCustomView()
                }
            }
        }

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
            flush()
        }

        rootContainer.addView(
            webView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        rootContainer.addView(
            fullscreenContainer,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        rootContainer.addView(
            progressBar,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
        setContentView(rootContainer)

        webView.loadUrl("https://7reels.cc")
    }

    private fun hideCustomView() {
        if (customView == null) return
        fullscreenContainer.visibility = View.GONE
        fullscreenContainer.removeView(customView)
        customView = null
        customViewCallback?.onCustomViewHidden()
        webView.visibility = View.VISIBLE
        toggleImmersiveMode(false)
    }

    private fun toggleImmersiveMode(immersive: Boolean) {
        WindowCompat.setDecorFitsSystemWindows(window, !immersive)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (immersive) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun injectTvUiEnhancements(view: WebView?) {
        val css = """
            ins, [class*="ad-"], [id*="ad-"], [class*="ads-"], [class*="banner-ad"],
            [class*="popup"], [class*="pop-up"], [class*="overlay-ad"],
            iframe[src*="ads"], iframe[src*="doubleclick"],
            a[href*="discord"], [class*="discord"], [class*="avatar"], [class*="pfp"],
            [class*="snow"], [class*="xmas"], [class*="christmas"], [class*="santa"] {
                display: none !important;
                pointer-events: none !important;
            }
            body > div[style*="position: fixed"][style*="bottom"],
            body > a[style*="position: fixed"][style*="bottom"],
            body > button[style*="position: fixed"][style*="bottom"] {
                display: none !important;
            }
            a:focus, button:focus, input:focus, [tabindex="0"]:focus {
                outline: 3px solid #22c55e !important;
                outline-offset: 3px !important;
                transform: scale(1.05) !important;
                transition: transform 0.12s ease, outline 0.12s ease !important;
                z-index: 9999 !important;
            }
            ::-webkit-scrollbar { display: none !important; }
        """.trimIndent()

        val encodedCss = JSONObject.quote(css)
        val js = """
            (function() {
                var style = document.getElementById('tv-ui-style');
                if (!style) {
                    style = document.createElement('style');
                    style.id = 'tv-ui-style';
                    document.head.appendChild(style);
                }
                style.textContent = $encodedCss;
                function enhance() {
                    document.querySelectorAll('a, button, input, [role="button"], [onclick]').forEach(function(el) {
                        if (!el.hasAttribute('tabindex')) el.setAttribute('tabindex', '0');
                    });
                }
                enhance();
                if (!window.__tvObserver) {
                    window.__tvObserver = new MutationObserver(enhance);
                    window.__tvObserver.observe(document.body, { childList: true, subtree: true });
                    document.addEventListener('focusin', function(e) {
                        if (e.target && e.target.scrollIntoView) {
                            e.target.scrollIntoView({ behavior: 'smooth', block: 'nearest', inline: 'nearest' });
                        }
                    });
                }
            })();
        """.trimIndent()

        view?.evaluateJavascript(js, null)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (customView != null) {
                hideCustomView()
                return true
            }
            if (webView.canGoBack()) {
                webView.goBack()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onPause() {
        CookieManager.getInstance().flush()
        webView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        CookieManager.getInstance().flush()
        webView.destroy()
        super.onDestroy()
    }
}
