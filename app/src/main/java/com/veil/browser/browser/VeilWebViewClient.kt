package com.veil.browser.browser

import android.graphics.Bitmap
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewFeature
import com.veil.browser.privacy.AdBlockEngine
import com.veil.browser.privacy.AntiFingerprint
import com.veil.browser.privacy.CosmeticFilter
import com.veil.browser.privacy.PrivacyConfig
import com.veil.browser.privacy.UrlResolver
import com.veil.browser.privacy.UrlSanitizer
import java.util.Locale

/**
 * Privacy-hardened WebViewClient enforcing:
 * - Zero-network Ad & Tracker blocking via shouldInterceptRequest
 * - HTTPS-Only upgrades and insecure subresource blocking
 * - Tracking parameter stripping
 * - Strict SSL certificate validation (never silently accepts bad certs)
 * - Cosmetic ad hiding CSS + fallback anti-fingerprinting injection
 */
class VeilWebViewClient(
    private val tab: BrowserTab,
    private val adBlockEngine: AdBlockEngine,
    private val config: PrivacyConfig,
    private val callbacks: Callbacks
) : WebViewClient() {

    interface Callbacks {
        fun onPageStateChanged(tab: BrowserTab)
        fun onRequestBlocked(tab: BrowserTab)
        fun onTrackingParamsStripped(tab: BrowserTab, count: Int)
        fun onOpenHome(tab: BrowserTab)
        fun onShowMessage(message: String)
    }

    @Volatile
    private var currentPageHost: String? = null

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest
    ): WebResourceResponse? {
        val uri = request.url ?: return null
        val url = uri.toString()
        val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()

        // 1. Block ads & trackers before they touch the network
        if (config.adBlockEnabled && adBlockEngine.isBlockedUri(uri, currentPageHost)) {
            tab.blockedCount++
            callbacks.onRequestBlocked(tab)
            return adBlockEngine.emptyBlockedResponse()
        }

        // 2. Enforce HTTPS-Only for subresources (images, scripts, XHR, frames)
        if (config.httpsOnly && !request.isForMainFrame && scheme == "http") {
            val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
            if (host.isNotEmpty() &&
                !UrlResolver.isLocalHost(host) &&
                host !in config.sessionAllowedHttpHosts
            ) {
                tab.blockedCount++
                callbacks.onRequestBlocked(tab)
                return adBlockEngine.emptyBlockedResponse()
            }
        }

        return super.shouldInterceptRequest(view, request)
    }

    override fun shouldOverrideUrlLoading(
        view: WebView,
        request: WebResourceRequest
    ): Boolean {
        val rawUrl = request.url?.toString() ?: return true
        val lower = rawUrl.lowercase(Locale.ROOT)

        // Internal home page link
        if (lower == UrlResolver.HOME_URL || lower == "about:blank") {
            callbacks.onOpenHome(tab)
            return true
        }

        // Explicit user click from HTTPS-Only warning page to allow HTTP for this host (RAM-only)
        if (lower.startsWith("veil-allow-http://")) {
            val targetHttp = "http://" + rawUrl.substring("veil-allow-http://".length)
            val host = AdBlockEngine.extractHost(targetHttp)
            if (host != null) {
                config.sessionAllowedHttpHosts.add(host)
            }
            tab.pendingHttpFallbackUrl = null
            view.loadUrl(targetHttp, AntiFingerprint.privacyHeaders(httpsOnly = false))
            return true
        }

        // Block dangerous or non-web schemes silently (stops ad-redirect intent:// traps)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            callbacks.onShowMessage("Tautan eksternal diblokir demi privasi")
            return true
        }

        // Block top-level navigation to known ad/redirect/popunder domains
        if (config.adBlockEnabled && adBlockEngine.isBlocked(rawUrl, currentPageHost)) {
            tab.blockedCount++
            callbacks.onRequestBlocked(tab)
            callbacks.onShowMessage("Redirect iklan diblokir")
            return true
        }

        // Strip tracking query parameters (utm_*, fbclid, gclid, etc.)
        val sanitized = UrlSanitizer.sanitize(rawUrl)
        var targetUrl = sanitized.url
        if (sanitized.strippedCount > 0) {
            tab.strippedParamsCount += sanitized.strippedCount
            callbacks.onTrackingParamsStripped(tab, sanitized.strippedCount)
        }

        // HTTPS-Only automatic upgrade
        val upgraded = UrlResolver.upgradeToHttpsIfNeeded(
            url = targetUrl,
            httpsOnly = config.httpsOnly,
            allowedHttpHosts = config.sessionAllowedHttpHosts
        )
        if (upgraded != null) {
            tab.pendingHttpFallbackUrl = targetUrl
            targetUrl = upgraded
        } else {
            tab.pendingHttpFallbackUrl = null
        }

        // Load with privacy headers (DNT + Sec-GPC)
        if (targetUrl != rawUrl || request.isForMainFrame) {
            view.loadUrl(targetUrl, AntiFingerprint.privacyHeaders(config.httpsOnly))
            return true
        }
        return false
    }

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        if (url != null &&
            !url.startsWith("data:") &&
            url != "about:blank" &&
            url != UrlResolver.HOME_URL
        ) {
            tab.isHomePage = false
            tab.currentUrl = url
            tab.isSecureHttps = url.startsWith("https://", ignoreCase = true)
            currentPageHost = AdBlockEngine.extractHost(url)
            tab.resetPageCounters()
            callbacks.onPageStateChanged(tab)

            // Fallback anti-fingerprint injection when DOCUMENT_START_SCRIPT isn't supported
            if (config.javaScriptEnabled &&
                (config.antiFingerprint || config.blockPopups) &&
                !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
            ) {
                val js = AntiFingerprint.buildShieldScript(config.antiFingerprint, config.blockPopups)
                if (js.isNotEmpty()) {
                    view.evaluateJavascript(js, null)
                }
            }
        }
    }

    override fun onPageFinished(view: WebView, url: String?) {
        super.onPageFinished(view, url)
        if (url != null &&
            !url.startsWith("data:") &&
            url != "about:blank" &&
            url != UrlResolver.HOME_URL
        ) {
            tab.isHomePage = false
            tab.currentUrl = url
            tab.isSecureHttps = url.startsWith("https://", ignoreCase = true)
            tab.title = view.title?.takeIf { it.isNotBlank() } ?: (currentPageHost ?: url)
            tab.pendingHttpFallbackUrl = null

            // Inject lightweight cosmetic ad hiding CSS
            if (config.adBlockEnabled && config.javaScriptEnabled) {
                view.evaluateJavascript(CosmeticFilter.INJECTION_JS, null)
            }
            callbacks.onPageStateChanged(tab)
        }
    }

    override fun onReceivedError(
        view: WebView,
        request: WebResourceRequest,
        error: WebResourceError
    ) {
        if (!request.isForMainFrame) return
        val fallbackHttp = tab.pendingHttpFallbackUrl
        if (config.httpsOnly && fallbackHttp != null) {
            tab.pendingHttpFallbackUrl = null
            val reason = error.description?.toString()?.ifBlank { "Koneksi HTTPS ditolak" }
                ?: "Koneksi HTTPS ditolak"
            val html = StartPageHtml.buildHttpsWarningPage(fallbackHttp, reason)
            view.loadDataWithBaseURL(UrlResolver.HOME_URL, html, "text/html", "UTF-8", null)
            return
        }
        super.onReceivedError(view, request, error)
    }

    override fun onReceivedSslError(
        view: WebView,
        handler: SslErrorHandler,
        error: SslError
    ) {
        // Strict privacy & security: NEVER silently ignore invalid TLS/SSL certificates
        handler.cancel()
        val fallbackHttp = tab.pendingHttpFallbackUrl
        if (config.httpsOnly && fallbackHttp != null) {
            tab.pendingHttpFallbackUrl = null
            val html = StartPageHtml.buildHttpsWarningPage(
                fallbackHttp,
                "Sertifikat SSL situs tidak valid atau tidak dipercaya"
            )
            view.loadDataWithBaseURL(UrlResolver.HOME_URL, html, "text/html", "UTF-8", null)
        } else {
            callbacks.onShowMessage("Koneksi diblokir: Sertifikat SSL tidak valid!")
        }
    }
}
