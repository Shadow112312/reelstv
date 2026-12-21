package com.example.reels

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.ByteArrayInputStream

class MainActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var webView: WebView
    private lateinit var progressBar: ProgressBar
    private lateinit var fullscreenContainer: FrameLayout

    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    companion object {
        private const val START_URL = "https://7reels.cc"
        private const val BG = "#111111"
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; AFTMM) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

        // Hosts (and all their subdomains) allowed to navigate in the main frame.
        private val ALLOWED_HOSTS = listOf(
            "7reels.cc", "reels.cc", "cloudflare.com", "challenges.cloudflare.com"
        )

        // Ad / tracker domains blocked in shouldInterceptRequest (suffix match).
        private val BLOCKED_HOSTS = setOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "google-analytics.com", "googletagmanager.com", "googletagservices.com",
            "adservice.google.com", "adnxs.com", "adsrvr.org", "taboola.com",
            "outbrain.com", "popads.net", "popcash.net", "propellerads.com",
            "onclickads.net", "exoclick.com", "exosrv.com", "juicyads.com",
            "trafficjunky.net", "trafficfactory.biz", "adsterra.com",
            "highperformanceformat.com", "profitablecpmrate.com", "revenuecpmgate.com",
            "clickadu.com", "hilltopads.net", "mgid.com", "histats.com",
            "mc.yandex.ru", "scorecardresearch.com", "hotjar.com",
            "amazon-adsystem.com", "criteo.com", "pubmatic.com", "rubiconproject.com",
            "openx.net", "smartadserver.com", "bidvertiser.com", "adcash.com",
            "a-ads.com", "ad-maven.com", "admaven.com", "clksite.com"
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Dark root so the screen never looks like a dead black screen
        root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor(BG))
        }

        webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor(BG))
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isFocusable = true
            isFocusableInTouchMode = true
        }

        progressBar = ProgressBar(this).apply {
            isIndeterminate = true
            layoutParams = FrameLayout.LayoutParams(140, 140, Gravity.CENTER)
        }

        fullscreenContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
        }

        root.addView(webView)
        root.addView(progressBar)
        root.addView(
            fullscreenContainer,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(root)

        setupWebView()
        setupBackHandling()

        webView.requestFocus()
        webView.loadUrl(START_URL)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.userAgentString = USER_AGENT
        settings.mediaPlaybackRequiresUserGesture = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(false)
        settings.cacheMode = WebSettings.LOAD_DEFAULT

        // Cookies: set OUTSIDE any WebView.apply { } block, using the webView field
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        webView.webViewClient = object : WebViewClient() {

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val uri = request.url
                val scheme = uri.scheme?.lowercase()
                // Block intent:, market:, etc.
                if (scheme != "http" && scheme != "https") return true
                // true = block, false = let WebView load it
                return !isAllowedHost(uri.host)
            }

            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                val host = request.url.host?.lowercase() ?: return null
                if (isBlockedHost(host)) {
                    return WebResourceResponse(
                        "text/plain", "utf-8", ByteArrayInputStream(ByteArray(0))
                    )
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                progressBar.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView, url: String?) {
                progressBar.visibility = View.GONE
                view.evaluateJavascript(INJECT_JS, null)
            }

            @RequiresApi(Build.VERSION_CODES.M)
            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (request.isForMainFrame) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(
                        this@MainActivity,
                        "Failed to load: ${error.description}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {

            override fun onProgressChanged(view: WebView, newProgress: Int) {
                if (newProgress >= 100) progressBar.visibility = View.GONE
            }

            // Block window.open pop-ups entirely
            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message?
            ): Boolean = false

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (customView != null) {
                    callback.onCustomViewHidden()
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
                setImmersive(true)
            }

            override fun onHideCustomView() {
                hideCustomView()
            }
        }
    }

    private fun hideCustomView() {
        val view = customView ?: return
        fullscreenContainer.removeView(view)
        fullscreenContainer.visibility = View.GONE
        customView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        webView.visibility = View.VISIBLE
        setImmersive(false)
        webView.requestFocus()
    }

    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    customView != null -> hideCustomView()
                    webView.canGoBack() -> webView.goBack()
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    private fun setImmersive(enable: Boolean) {
        WindowCompat.setDecorFitsSystemWindows(window, !enable)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (enable) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun isAllowedHost(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return ALLOWED_HOSTS.any { h == it || h.endsWith(".$it") }
    }

    private fun isBlockedHost(host: String): Boolean =
        BLOCKED_HOSTS.any { host == it || host.endsWith(".$it") }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onPause() {
        webView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
        super.onDestroy()
    }
}

// Injected after each page load. Guarded so it only installs once per page.
private const val INJECT_JS = """
(function() {
  if (window.__fsTvInit) { window.__fsTvApply && window.__fsTvApply(); return; }
  window.__fsTvInit = true;

  var css = [
    /* hide ads / popups / snow / floating junk */
    'ins.adsbygoogle, [id^="google_ads"], [class*="advert"], [id*="advert"],',
    '.ad-banner, .ads, .ad-container, .ad-wrapper, [class*="banner-ad"],',
    'iframe[src*="doubleclick"], iframe[src*="googlesyndication"],',
    '[class*="popup"], [id*="popup"], [class*="pop-up"], [class*="modal-ad"],',
    '[class*="snow"], canvas[id*="snow"], canvas[class*="snow"],',
    '[class*="floating"], [id*="floating"], [class*="float-icon"], [class*="corner-icon"]',
    '{ display: none !important; visibility: hidden !important; }',

    /* D-pad focus highlight */
    'a:focus, button:focus, [tabindex]:focus, input:focus, select:focus,',
    '[role="button"]:focus, .card:focus, [class*="card"]:focus, [class*="item"]:focus',
    '{ outline: none !important; border: 3px solid #22c55e !important;',
    '  box-shadow: 0 0 12px rgba(34,197,94,.7) !important; border-radius: 8px; }'
  ].join('\n');

  var style = document.createElement('style');
  style.id = '__fsTvStyle';
  style.textContent = css;
  (document.head || document.documentElement).appendChild(style);

  function killFixedCanvases() {
    document.querySelectorAll('canvas').forEach(function(c) {
      if (c.closest('video, [class*="player"], [id*="player"]')) return;
      var s = getComputedStyle(c);
      if (s.position === 'fixed' || (s.position === 'absolute' && s.pointerEvents === 'none')) {
        c.style.setProperty('display', 'none', 'important');
      }
    });
  }

  function killFloatingCornerIcons() {
    document.querySelectorAll('body *').forEach(function(el) {
      var s = getComputedStyle(el);
      if (s.position !== 'fixed') return;
      var r = el.getBoundingClientRect();
      var small = r.width < 140 && r.height < 140;
      var corner = (r.left < 40 || window.innerWidth - r.right < 40) &&
                   (r.top < 40 || window.innerHeight - r.bottom < 200);
      if (small && corner && !el.closest('video, [class*="player"], nav, header')) {
        el.style.setProperty('display', 'none', 'important');
      }
    });
  }

  function makeFocusable() {
    document.querySelectorAll(
      'a, button, [role="button"], [onclick], [class*="card"], [class*="item"], [class*="poster"], [class*="thumb"]'
    ).forEach(function(el) {
      if (!el.hasAttribute('tabindex')) el.setAttribute('tabindex', '0');
    });
  }

  window.__fsTvApply = function() {
    makeFocusable();
    killFixedCanvases();
    killFloatingCornerIcons();
  };

  document.addEventListener('focusin', function(e) {
    try { e.target.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'center' }); } catch (x) {}
  }, true);

  // Debounced re-apply for dynamically loaded content
  var t = null;
  new MutationObserver(function() {
    clearTimeout(t);
    t = setTimeout(window.__fsTvApply, 300);
  }).observe(document.body, { childList: true, subtree: true });

  window.__fsTvApply();
})();
"""
