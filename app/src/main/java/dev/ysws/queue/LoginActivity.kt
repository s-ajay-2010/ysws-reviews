package dev.ysws.queue

import android.annotation.SuppressLint
import android.app.Activity
import android.net.Uri
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient

/** Sign in to a YSWS site; its cookies (and Terra's localStorage token) are then used for scraping. */
class LoginActivity : Activity() {
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra("url")!!
        val store = Store(this)
        val terraHost = store.siteUrl("Terra")?.let { Uri.parse(it).host }
        CookieManager.getInstance().setAcceptCookie(true)
        val wv = WebView(this)
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
        wv.settings.javaScriptEnabled = true
        wv.settings.domStorageEnabled = true
        wv.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, u: String) {
                CookieManager.getInstance().flush()
                if (terraHost != null && Uri.parse(u).host == terraHost) {
                    view.evaluateJavascript("localStorage.getItem('terra_auth_token')") { v ->
                        val tok = v?.trim('"')?.takeIf { it != "null" && it.isNotBlank() }
                        if (tok != null) store.terraToken = tok
                    }
                }
            }
        }
        web = wv
        setContentView(wv)
        wv.loadUrl(url)
    }

    private var web: WebView? = null

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web?.canGoBack() == true) web?.goBack() else super.onBackPressed()
    }

    override fun onPause() { super.onPause(); CookieManager.getInstance().flush() }
}
