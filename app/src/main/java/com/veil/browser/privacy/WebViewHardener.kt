package com.veil.browser.privacy

import android.annotation.SuppressLint
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * Applies strict privacy, security, and performance hardening to every WebView instance.
 */
object WebViewHardener {

    @SuppressLint("SetJavaScriptEnabled")
    fun applySettings(
        webView: WebView,
        config: PrivacyConfig,
        existingScriptHandler: ScriptHandler? = null
    ): ScriptHandler? {
        val settings = webView.settings

        // Rendering & UX essentials
        settings.javaScriptEnabled = config.javaScriptEnabled
        settings.domStorageEnabled = true // Needed by modern sites; wiped completely on exit/burn
        settings.databaseEnabled = false
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true

        // Strict file & content isolation (prevents local file theft / UXSS)
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        @Suppress("DEPRECATION")
        settings.allowFileAccessFromFileURLs = false
        @Suppress("DEPRECATION")
        settings.allowUniversalAccessFromFileURLs = false

        // Privacy hardening: no geolocation, no form saving, no mixed HTTP content, no autoplay, no popups
        @Suppress("DEPRECATION")
        settings.setGeolocationEnabled(false)
        @Suppress("DEPRECATION")
        settings.saveFormData = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.mediaPlaybackRequiresUserGesture = config.blockAutoplay
        settings.javaScriptCanOpenWindowsAutomatically = !config.blockPopups
        settings.setSupportMultipleWindows(false)

        // Ephemeral cache policy: avoid writing persistent cache when possible
        settings.cacheMode = WebSettings.LOAD_DEFAULT

        // Safe Browsing on Android 8+ (local/privacy-safe check by WebView)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.safeBrowsingEnabled = true
        }

        // Generic User-Agent (hides device model, OEM, and build fingerprint)
        settings.userAgentString = if (config.desktopMode) {
            AntiFingerprint.GENERIC_DESKTOP_UA
        } else {
            AntiFingerprint.GENERIC_MOBILE_UA
        }

        // Cookie policy: allow first-party session cookies (wiped on exit), strictly block third-party cookies
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, !config.blockThirdPartyCookies)

        // Strip Android WebView's "X-Requested-With: com.veil.browser" header leak when supported
        if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
        }

        // Inject anti-fingerprinting script at document-start (BEFORE any website script runs!)
        existingScriptHandler?.remove()
        if (config.javaScriptEnabled && (config.antiFingerprint || config.blockPopups)) {
            val shieldJs = AntiFingerprint.buildShieldScript(
                antiFingerprint = config.antiFingerprint,
                blockPopups = config.blockPopups
            )
            if (shieldJs.isNotEmpty() && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                return WebViewCompat.addDocumentStartJavaScript(webView, shieldJs, setOf("*"))
            }
        }
        return null
    }
}
