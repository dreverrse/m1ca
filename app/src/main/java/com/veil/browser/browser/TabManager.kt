package com.veil.browser.browser

import android.content.Context
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import com.veil.browser.bookmarks.BookmarkStore
import com.veil.browser.privacy.AdBlockEngine
import com.veil.browser.privacy.AntiFingerprint
import com.veil.browser.privacy.PrivacyCleaner
import com.veil.browser.privacy.PrivacyConfig
import com.veil.browser.privacy.UrlResolver
import com.veil.browser.privacy.UrlSanitizer
import java.util.concurrent.atomic.AtomicInteger

/**
 * Manages multiple isolated WebView tabs, session block counters, and complete ephemeral shredding.
 */
class TabManager(
    private val context: Context,
    private val container: ViewGroup,
    private val adBlockEngine: AdBlockEngine,
    private val config: PrivacyConfig,
    private val bookmarkStore: BookmarkStore,
    private val listener: Listener
) {

    interface Listener {
        fun onActiveTabChanged(tab: BrowserTab)
        fun onTabsCountChanged(count: Int)
        fun onProgressChanged(tab: BrowserTab, progress: Int)
        fun onBlockedCountUpdated(tab: BrowserTab, sessionTotal: Int)
        fun onShowMessage(message: String)
    }

    private val tabs = mutableListOf<BrowserTab>()
    private var activeIndex: Int = -1
    private val sessionBlockedTotal = AtomicInteger(0)
    private val sessionStrippedParams = AtomicInteger(0)

    val activeTab: BrowserTab?
        get() = tabs.getOrNull(activeIndex)

    val allTabs: List<BrowserTab>
        get() = tabs.toList()

    val tabCount: Int
        get() = tabs.size

    fun totalBlockedThisSession(): Int = sessionBlockedTotal.get()

    fun totalStrippedParamsThisSession(): Int = sessionStrippedParams.get()

    fun createTab(initialUrl: String? = null, switchTo: Boolean = true): BrowserTab {
        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(0xFF0B0E14.toInt())
        }

        val tab = BrowserTab(webView)
        tab.shieldScriptHandler = com.veil.browser.privacy.WebViewHardener.applySettings(webView, config)

        webView.webViewClient = VeilWebViewClient(
            tab = tab,
            adBlockEngine = adBlockEngine,
            config = config,
            callbacks = object : VeilWebViewClient.Callbacks {
                override fun onPageStateChanged(tab: BrowserTab) {
                    webView.post {
                        if (activeTab?.id == tab.id) {
                            listener.onActiveTabChanged(tab)
                        }
                    }
                }

                override fun onRequestBlocked(tab: BrowserTab) {
                    val total = sessionBlockedTotal.incrementAndGet()
                    webView.post {
                        listener.onBlockedCountUpdated(tab, total)
                    }
                }

                override fun onTrackingParamsStripped(tab: BrowserTab, count: Int) {
                    sessionStrippedParams.addAndGet(count)
                }

                override fun onOpenHome(tab: BrowserTab) {
                    webView.post { loadHome(tab) }
                }

                override fun onShowMessage(message: String) {
                    webView.post { listener.onShowMessage(message) }
                }
            }
        )

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (activeTab?.id == tab.id) {
                    listener.onProgressChanged(tab, newProgress)
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!tab.isHomePage && !title.isNullOrBlank()) {
                    tab.title = title
                    if (activeTab?.id == tab.id) {
                        listener.onActiveTabChanged(tab)
                    }
                }
            }

            // Deny all geolocation requests unconditionally
            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                callback?.invoke(origin, false, false)
            }

            // Deny camera, microphone, protected-media/DRM permissions by default
            override fun onPermissionRequest(request: PermissionRequest?) {
                request?.deny()
            }
        }

        tabs.add(tab)
        listener.onTabsCountChanged(tabs.size)

        if (switchTo || activeIndex == -1) {
            switchToTab(tabs.lastIndex)
        }

        if (initialUrl.isNullOrBlank() || initialUrl == UrlResolver.HOME_URL) {
            loadHome(tab)
        } else {
            loadUrlInTab(tab, initialUrl)
        }

        return tab
    }

    fun switchToTab(index: Int) {
        if (index !in tabs.indices) return
        activeIndex = index
        val target = tabs[index]
        container.removeAllViews()
        (target.webView.parent as? ViewGroup)?.removeView(target.webView)
        container.addView(target.webView)
        listener.onActiveTabChanged(target)
    }

    fun closeTab(index: Int) {
        if (index !in tabs.indices) return
        val removed = tabs.removeAt(index)
        removed.destroy()

        if (tabs.isEmpty()) {
            activeIndex = -1
            createTab(switchTo = true)
            return
        }

        val nextIndex = when {
            index < activeIndex -> activeIndex - 1
            activeIndex >= tabs.size -> tabs.lastIndex
            else -> activeIndex
        }
        listener.onTabsCountChanged(tabs.size)
        switchToTab(nextIndex)
    }

    fun loadInputInActiveTab(rawInput: String) {
        val tab = activeTab ?: createTab(switchTo = true)
        val resolved = UrlResolver.resolveInput(
            rawInput = rawInput,
            searchEngine = config.searchEngine,
            httpsOnly = config.httpsOnly,
            allowedHttpHosts = config.sessionAllowedHttpHosts
        )
        if (resolved == UrlResolver.HOME_URL) {
            loadHome(tab)
            return
        }

        val sanitized = UrlSanitizer.sanitize(resolved)
        if (sanitized.strippedCount > 0) {
            tab.strippedParamsCount += sanitized.strippedCount
            sessionStrippedParams.addAndGet(sanitized.strippedCount)
        }

        // Remember original HTTP URL if input was explicitly http:// and got upgraded
        val trimmed = rawInput.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) &&
            sanitized.url.startsWith("https://", ignoreCase = true)
        ) {
            tab.pendingHttpFallbackUrl = trimmed
        } else {
            tab.pendingHttpFallbackUrl = null
        }

        loadUrlInTab(tab, sanitized.url)
    }

    fun loadUrlInTab(tab: BrowserTab, url: String) {
        tab.isHomePage = false
        tab.currentUrl = url
        tab.isSecureHttps = url.startsWith("https://", ignoreCase = true)
        tab.webView.loadUrl(url, AntiFingerprint.privacyHeaders(config.httpsOnly))
        if (activeTab?.id == tab.id) {
            listener.onActiveTabChanged(tab)
        }
    }

    fun loadHome(tab: BrowserTab) {
        tab.isHomePage = true
        tab.currentUrl = UrlResolver.HOME_URL
        tab.title = "Beranda Veil"
        tab.isSecureHttps = true
        tab.pendingHttpFallbackUrl = null
        tab.resetPageCounters()
        val html = StartPageHtml.buildHomePage(
            config = config,
            bookmarks = bookmarkStore.getAll(),
            sessionBlockedTotal = sessionBlockedTotal.get()
        )
        tab.webView.loadDataWithBaseURL(UrlResolver.HOME_URL, html, "text/html", "UTF-8", null)
        if (activeTab?.id == tab.id) {
            listener.onActiveTabChanged(tab)
        }
    }

    fun refreshHomeIfActive() {
        val tab = activeTab ?: return
        if (tab.isHomePage) {
            loadHome(tab)
        }
    }

    fun applyPrivacyConfigToAllTabs(reloadActive: Boolean = false) {
        tabs.forEach { tab ->
            tab.shieldScriptHandler = com.veil.browser.privacy.WebViewHardener.applySettings(
                webView = tab.webView,
                config = config,
                existingScriptHandler = tab.shieldScriptHandler
            )
        }
        val current = activeTab ?: return
        if (current.isHomePage) {
            loadHome(current)
        } else if (reloadActive) {
            current.webView.reload()
        }
    }

    fun shredAllTabsAndReset() {
        val webViews = tabs.map { it.webView }
        PrivacyCleaner.shredAll(context, webViews)
        config.clearSessionOverrides()
        sessionBlockedTotal.set(0)
        sessionStrippedParams.set(0)

        container.removeAllViews()
        tabs.forEach { it.destroy() }
        tabs.clear()
        activeIndex = -1

        createTab(switchTo = true)
        listener.onShowMessage("Sesi dibakar: cookie, cache & riwayat dihapus total")
    }

    fun destroyAllOnExit() {
        val webViews = tabs.map { it.webView }
        PrivacyCleaner.shredAll(context, webViews)
        config.clearSessionOverrides()
        container.removeAllViews()
        tabs.forEach { it.destroy() }
        tabs.clear()
        activeIndex = -1
    }
}
