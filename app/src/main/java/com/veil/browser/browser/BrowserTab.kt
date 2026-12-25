package com.veil.browser.browser

import android.view.ViewGroup
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import com.veil.browser.privacy.UrlResolver
import java.util.UUID

/**
 * Represents a single isolated browser tab holding its own hardened WebView.
 */
class BrowserTab(
    val webView: WebView,
    val id: String = UUID.randomUUID().toString()
) {
    var title: String = "Tab Baru"
    var currentUrl: String = UrlResolver.HOME_URL
    var isHomePage: Boolean = true
    var isSecureHttps: Boolean = true
    var blockedCount: Int = 0
    var strippedParamsCount: Int = 0
    var pendingHttpFallbackUrl: String? = null
    var shieldScriptHandler: ScriptHandler? = null

    fun resetPageCounters() {
        blockedCount = 0
        strippedParamsCount = 0
    }

    fun destroy() {
        runCatching { shieldScriptHandler?.remove() }
        shieldScriptHandler = null
        runCatching {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.clearHistory()
            webView.clearCache(true)
            webView.clearFormData()
            webView.loadUrl("about:blank")
            webView.removeAllViews()
            webView.destroy()
        }
    }
}
