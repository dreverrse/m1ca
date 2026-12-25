package com.obsidian.browser.privacy

import android.annotation.SuppressLint
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

object WebViewHardener {

    @SuppressLint("SetJavaScriptEnabled")
    fun applySettings(
        webView: WebView,
        config: PrivacyConfig,
        existingScriptHandler: ScriptHandler? = null
    ): ScriptHandler? {
        val settings = webView.settings
        settings.javaScriptEnabled = config.javaScriptEnabled
        settings.domStorageEnabled = true
        settings.databaseEnabled = false
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true

        settings.allowFileAccess = false
        settings.allowContentAccess = false
        @Suppress("DEPRECATION")
        settings.allowFileAccessFromFileURLs = false
        @Suppress("DEPRECATION")
        settings.allowUniversalAccessFromFileURLs = false

        @Suppress("DEPRECATION")
        settings.setGeolocationEnabled(false)
        @Suppress("DEPRECATION")
        settings.saveFormData = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.mediaPlaybackRequiresUserGesture = config.blockAutoplay
        settings.javaScriptCanOpenWindowsAutomatically = !config.blockPopups
        settings.setSupportMultipleWindows(false)
        settings.cacheMode = WebSettings.LOAD_DEFAULT

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.safeBrowsingEnabled = true
        }

        settings.userAgentString = if (config.desktopMode) {
            AntiFingerprint.GENERIC_DESKTOP_UA
        } else {
            AntiFingerprint.GENERIC_MOBILE_UA
        }

        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(webView, !config.blockThirdPartyCookies)

        if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
        }

        existingScriptHandler?.remove()
        if (config.javaScriptEnabled && (config.antiFingerprint || config.blockPopups)) {
            val shieldJs = AntiFingerprint.buildShieldScript(config.antiFingerprint, config.blockPopups)
            if (shieldJs.isNotEmpty() && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                return WebViewCompat.addDocumentStartJavaScript(webView, shieldJs, setOf("*"))
            }
        }
        return null
    }
}
