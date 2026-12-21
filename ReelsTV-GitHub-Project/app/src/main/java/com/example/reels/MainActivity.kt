package com.example.reels

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import java.io.ByteArrayInputStream

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private lateinit var webView: WebView
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var lastBackPress = 0L

    private val homeUrl = "https://reels.cc"
    private val allowedHost = "reels.cc"

    // Basic ad / popup network blocklist (add more as you find them)
    private val blockedHosts = listOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adservice.google.com", "popads.net", "popcash.net", "propellerads.com",
        "onclickads.net", "adsterra.com", "exoclick.com", "juicyads.com",
        "trafficjunky.net", "clickadu.com", "hilltopads.net", "adcash.com",
        "mc.yandex.ru", "outbrain.com", "taboola.com"
    )

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.BLACK)
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isFocusable = true
            isFocusableInTouchMode = true
        }
        root.addView(webView)
        setContentView(root)
        enterImmersiveMode()

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true
            useWideViewPort = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(true)
            setSupportZoom(false)
            builtInZoomControls = false
            userAgentString =
                "Mozilla/5.0 (Linux; Android 11; AFTMM) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }

        webView.webViewClient = object : WebViewClient() {

            override fun shouldOverrideUrlLoading(
                view: WebView, request: WebResourceRequest
            ): Boolean {
                if (!request.isForMainFrame) return false
                val host = request.url.host ?: return true
                val ok = host == allowedHost || host.endsWith(".$allowedHost")
                return !ok
            }

            override fun shouldInterceptRequest(
                view: WebView, request: WebResourceRequest
            ): WebResourceResponse? {
                val host = request.url.host ?: return null
                if (blockedHosts.any { host == it || host.endsWith(".$it") }) {
                    return WebResourceResponse(
                        "text/plain", "utf-8", ByteArrayInputStream(ByteArray(0))
                    )
                }
                return null
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
            }

            override fun onPageFinished(view: WebView, url: String?) {
                super.onPageFinished(view, url)
                view.evaluateJavascript(TV_INJECT_JS, null)
                view.requestFocus()
            }
        }

        webView.webChromeClient = object : WebChromeClient() {

            override fun onCreateWindow(
                view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?
            ): Boolean = false

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (customView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                customView = view
                customViewCallback = callback
                webView.visibility = View.GONE
                root.addView(
                    view, FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
                view.requestFocus()
                enterImmersiveMode()
            }

            override fun onHideCustomView() {
                customView?.let { root.removeView(it) }
                customView = null
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
                webView.visibility = View.VISIBLE
                webView.requestFocus()
                enterImmersiveMode()
            }

            override fun getDefaultVideoPoster(): Bitmap? =
                Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        }

        if (savedInstanceState == null) webView.loadUrl(homeUrl)
        else webView.restoreState(savedInstanceState)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            customView != null -> webView.webChromeClient?.onHideCustomView()
            webView.canGoBack() -> webView.goBack()
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPress < 2000) {
                    super.onBackPressed()
                } else {
                    lastBackPress = now
                    Toast.makeText(this, "Press Back again to exit", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun enterImmersiveMode() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersiveMode()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onResume() { super.onResume(); webView.onResume() }
    override fun onPause() { super.onPause(); webView.onPause() }

    override fun onDestroy() {
        root.removeAllViews()
        webView.destroy()
        super.onDestroy()
    }

    companion object {
        private const val TV_INJECT_JS = """
(function () {
  if (window.__tvInjected) { if (window.__tvRefresh) window.__tvRefresh(); return; }
  window.__tvInjected = true;

  var css = `
    html { scroll-behavior: smooth; }
    body { overflow-x: hidden; }

    [data-tv] { outline: none; transition: transform .15s ease, box-shadow .15s ease, outline-color .15s ease; }
    [data-tv]:focus, [data-tv]:focus-visible {
      outline: 3px solid #22c55e !important;
      outline-offset: 3px !important;
      box-shadow: 0 0 22px 4px rgba(34,197,94,.55) !important;
      transform: scale(1.06) !important;
      z-index: 50 !important;
      position: relative;
      border-radius: 12px;
    }
    nav [data-tv]:focus { transform: scale(1.12) !important; border-radius: 999px; }

    [class*="snow" i], [id*="snow" i],
    [class*="xmas" i], [id*="xmas" i],
    [class*="christmas" i], [id*="christmas" i],
    [class*="santa" i], [id*="santa" i],
    [class*="ornament" i], [id*="ornament" i],
    [class*="garland" i], [class*="festive" i], [class*="holiday" i],
    [class*="lightrope" i], [class*="light-rope" i], [class*="lightbulb" i],
    [class*="string-lights" i], [class*="fairy" i], [class*="icicle" i],
    [class*="sleigh" i], [class*="reindeer" i], [class*="candy-cane" i] { display: none !important; }

    [class*="ad-banner" i], [class*="adsbygoogle" i], [id*="google_ads" i],
    [class*="popunder" i], [id*="popunder" i], ins.adsbygoogle,
    iframe[src*="doubleclick"], iframe[src*="googlesyndication"],
    iframe[src*="adsterra"], iframe[src*="propeller"] { display: none !important; }
  `;
  var style = document.getElementById('__tvstyle');
  if (!style) {
    style = document.createElement('style');
    style.id = '__tvstyle';
    (document.head || document.documentElement).appendChild(style);
  }
  style.textContent = css;

  function sweepDecor() {
    document.querySelectorAll('canvas').forEach(function (c) {
      var cs = getComputedStyle(c);
      if ((cs.position === 'fixed' || cs.position === 'absolute') && cs.pointerEvents === 'none') {
        c.style.setProperty('display', 'none', 'important');
      }
    });
    var vw = window.innerWidth, vh = window.innerHeight;
    document.querySelectorAll('body *').forEach(function (el) {
      if (el.dataset && el.dataset.tvChecked) return;
      var cs = getComputedStyle(el);
      if (cs.position !== 'fixed' && cs.position !== 'absolute') return;
      if (el.closest('video, nav, header')) return;
      var r = el.getBoundingClientRect();
      if (r.width === 0 || r.height === 0) return;

      if (cs.position === 'fixed' && r.width < 160 && r.height < 160 &&
          (vw - r.right) < 220 && (vh - r.bottom) < 220 &&
          !el.querySelector('video')) {
        el.style.setProperty('display', 'none', 'important');
        return;
      }
      if (cs.pointerEvents === 'none' && el.children.length > 8) {
        var small = 0;
        for (var i = 0; i < el.children.length; i++) {
          var cr = el.children[i].getBoundingClientRect();
          if (cr.width < 40 && cr.height < 40) small++;
        }
        if (small / el.children.length > 0.8) {
          el.style.setProperty('display', 'none', 'important');
          return;
        }
      }
      if (cs.pointerEvents === 'none' && r.width > vw * 0.6 && r.height < 80 && r.top < 100 &&
          !el.textContent.trim()) {
        el.style.setProperty('display', 'none', 'important');
        return;
      }
      el.dataset.tvChecked = '1';
    });
    document.querySelectorAll('img, svg').forEach(function (m) {
      var s = ((m.getAttribute('src') || '') + (m.getAttribute('alt') || '') + (m.getAttribute('class') || '')).toLowerCase();
      if (/santa|xmas|christmas|snowflake|ornament|garland/.test(s)) {
        m.style.setProperty('display', 'none', 'important');
      }
    });
  }

  var SELECTORS = [
    'nav a', 'nav button', 'header a', 'header button',
    'a[href]', 'button', '[role="button"]', '[role="link"]', '[role="tab"]',
    'input', '[onclick]'
  ].join(',');

  function mark(el) {
    if (!el || el.disabled) return;
    if (!el.hasAttribute('data-tv')) {
      el.setAttribute('data-tv', '1');
      if (!el.hasAttribute('tabindex')) el.tabIndex = 0;
    }
  }

  function markAll() {
    document.querySelectorAll(SELECTORS).forEach(mark);
    document.querySelectorAll('img').forEach(function (img) {
      var r = img.getBoundingClientRect();
      if (r.width < 90 || r.height < 60) return;
      if (img.closest('video')) return;
      var t = img.closest('a, button, [role="button"], [role="link"], [data-tv]');
      if (!t) {
        t = img.parentElement;
        if (t && t.parentElement && t.children.length === 1 &&
            t.getBoundingClientRect().height <= r.height + 4 &&
            t.parentElement !== document.body) t = t.parentElement;
      }
      mark(t);
    });
  }

  function visibleFocusables() {
    var all = Array.prototype.slice.call(document.querySelectorAll('[data-tv]'));
    return all.filter(function (el) {
      if (el.offsetParent === null && getComputedStyle(el).position !== 'fixed') return false;
      var r = el.getBoundingClientRect();
      if (r.width < 4 || r.height < 4) return false;
      var cs = getComputedStyle(el);
      if (cs.visibility === 'hidden' || cs.display === 'none') return false;
      var p = el.parentElement;
      while (p) { if (p.hasAttribute && p.hasAttribute('data-tv')) return false; p = p.parentElement; }
      return true;
    });
  }

  function move(dir) {
    var list = visibleFocusables();
    if (!list.length) return false;
    var cur = document.activeElement;
    if (!cur || !cur.hasAttribute || !cur.hasAttribute('data-tv')) {
      var first = list.filter(function (e) {
        var r = e.getBoundingClientRect();
        return r.top >= 0 && r.top < window.innerHeight;
      })[0] || list[0];
      first.focus({ preventScroll: true });
      return true;
    }
    var cr = cur.getBoundingClientRect();
    var cx = cr.left + cr.width / 2, cy = cr.top + cr.height / 2;
    var best = null, bestScore = Infinity;
    list.forEach(function (el) {
      if (el === cur || cur.contains(el) || el.contains(cur)) return;
      var r = el.getBoundingClientRect();
      var x = r.left + r.width / 2, y = r.top + r.height / 2;
      var dx = x - cx, dy = y - cy, score;
      if (dir === 'right') { if (dx <= 4 || r.left < cr.left) return; score = Math.abs(dx) + 3 * Math.abs(dy); }
      else if (dir === 'left') { if (dx >= -4 || r.right > cr.right) return; score = Math.abs(dx) + 3 * Math.abs(dy); }
      else if (dir === 'down') { if (dy <= 4 || r.top < cr.top) return; score = Math.abs(dy) + 3 * Math.abs(dx); }
      else { if (dy >= -4 || r.bottom > cr.bottom) return; score = Math.abs(dy) + 3 * Math.abs(dx); }
      if (score < bestScore) { bestScore = score; best = el; }
    });
    if (best) { best.focus({ preventScroll: true }); return true; }
    return false;
  }

  var KEYMAP = { ArrowRight: 'right', ArrowLeft: 'left', ArrowDown: 'down', ArrowUp: 'up',
                 39: 'right', 37: 'left', 40: 'down', 38: 'up' };

  window.addEventListener('keydown', function (e) {
    var t = e.target;
    if (t && /^(INPUT|TEXTAREA|SELECT)$/.test(t.tagName) && !/^(ArrowUp|ArrowDown)$/.test(e.key)) return;
    if (document.fullscreenElement || document.webkitFullscreenElement) return;

    var dir = KEYMAP[e.key] || KEYMAP[e.keyCode];
    if (dir) {
      if (t && t.tagName === 'INPUT') return;
      if (move(dir)) { e.preventDefault(); e.stopPropagation(); }
      return;
    }
    if (e.key === 'Enter' || e.keyCode === 23 || e.keyCode === 13) {
      var a = document.activeElement;
      if (a && a.hasAttribute && a.hasAttribute('data-tv') && a.tagName !== 'INPUT') {
        e.preventDefault(); e.stopPropagation();
        a.click();
      }
    }
  }, true);

  document.addEventListener('focusin', function (e) {
    var el = e.target;
    if (el && el.hasAttribute && el.hasAttribute('data-tv')) {
      el.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'center' });
    }
  }, true);

  var timer = null;
  function refresh() {
    sweepDecor();
    markAll();
  }
  window.__tvRefresh = refresh;
  new MutationObserver(function () {
    clearTimeout(timer);
    timer = setTimeout(refresh, 250);
  }).observe(document.body, { childList: true, subtree: true });

  refresh();
  setTimeout(refresh, 1000);
  setTimeout(refresh, 3000);

  setTimeout(function () {
    if (document.activeElement && document.activeElement.hasAttribute &&
        document.activeElement.hasAttribute('data-tv')) return;
    var btns = Array.prototype.slice.call(document.querySelectorAll('[data-tv]'));
    var watch = btns.filter(function (b) { return /watch now/i.test(b.textContent || ''); })[0];
    (watch || btns[0]) && (watch || btns[0]).focus({ preventScroll: true });
  }, 1500);
})();
"""
    }
}
