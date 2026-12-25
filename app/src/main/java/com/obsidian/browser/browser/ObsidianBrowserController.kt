package com.obsidian.browser.browser

import android.app.DownloadManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewFeature
import com.obsidian.browser.ai.AgentTaskRecord
import com.obsidian.browser.ai.AgentTaskStatus
import com.obsidian.browser.ai.AiChatMessage
import com.obsidian.browser.ai.ObsidianAiEngine
import com.obsidian.browser.ai.PageSnapshot
import com.obsidian.browser.ai.PageSummaryResult
import com.obsidian.browser.ai.ResearchBrief
import com.obsidian.browser.data.Bookmark
import com.obsidian.browser.data.BookmarkStore
import com.obsidian.browser.data.DownloadRecord
import com.obsidian.browser.data.DownloadStore
import com.obsidian.browser.data.HistoryEntry
import com.obsidian.browser.privacy.AdBlockEngine
import com.obsidian.browser.privacy.AntiFingerprint
import com.obsidian.browser.privacy.CosmeticFilter
import com.obsidian.browser.privacy.PrivacyCleaner
import com.obsidian.browser.privacy.PrivacyConfig
import com.obsidian.browser.privacy.UrlResolver
import com.obsidian.browser.privacy.UrlSanitizer
import com.obsidian.browser.privacy.WebViewHardener
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

class BrowserTabItem(
    val webView: WebView,
    val id: String = UUID.randomUUID().toString()
) {
    var title by mutableStateOf("New Tab")
    var url by mutableStateOf(UrlResolver.HOME_URL)
    var isHome by mutableStateOf(true)
    var isHttps by mutableStateOf(true)
    var progress by mutableIntStateOf(0)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var blockedCount by mutableIntStateOf(0)
    var pendingHttpFallbackUrl: String? = null
    var shieldScriptHandler: ScriptHandler? = null
    @Volatile
    var currentHost: String? = null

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

/**
 * Central reactive controller powering all 24 screens of Liquid Obsidian AI Browser.
 * Holds live hardened WebViews, privacy state, local stores, ephemeral history, Reader Mode, and AI/Agent state.
 */
class ObsidianBrowserController(
    private val context: Context,
    val config: PrivacyConfig,
    val adBlockEngine: AdBlockEngine,
    val bookmarkStore: BookmarkStore,
    val downloadStore: DownloadStore,
    private val onToast: (String) -> Unit,
    private val onAntiScreenshotToggle: (Boolean) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newSingleThreadExecutor()

    val tabs = mutableStateListOf<BrowserTabItem>()
    var activeTabIndex by mutableIntStateOf(-1)
        private set

    val activeTab: BrowserTabItem?
        get() = tabs.getOrNull(activeTabIndex)

    // Reactive privacy metrics
    var sessionAdsBlocked by mutableIntStateOf(0)
        private set
    var sessionParamsStripped by mutableIntStateOf(0)
        private set
    var sessionHttpsUpgrades by mutableIntStateOf(0)
        private set
    var configRevision by mutableIntStateOf(0)
        private set

    // Reactive library stores
    val bookmarks = mutableStateListOf<Bookmark>()
    val ephemeralHistory = mutableStateListOf<HistoryEntry>()
    val downloads = mutableStateListOf<DownloadRecord>()

    // Find-in-Page state
    var isFindBarVisible by mutableStateOf(false)
    var findQuery by mutableStateOf("")
    var findActiveIndex by mutableIntStateOf(0)
    var findTotalMatches by mutableIntStateOf(0)

    // Live extracted webpage snapshot (powers Reader Mode, Page Summary & AI Chat)
    var activePageSnapshot by mutableStateOf<PageSnapshot?>(null)
        private set
    var activePageSummary by mutableStateOf<PageSummaryResult?>(null)
        private set

    // AI Chat, Agent Tasks & Research Mode reactive state
    val chatMessages = mutableStateListOf<AiChatMessage>()
    var isAiThinking by mutableStateOf(false)
        private set
    val agentTasks = mutableStateListOf<AgentTaskRecord>()
    var currentResearchBrief by mutableStateOf<ResearchBrief?>(null)
        private set

    init {
        bookmarks.addAll(bookmarkStore.getAll())
        downloads.addAll(downloadStore.getAll())
        chatMessages.add(
            AiChatMessage(
                text = "Welcome to Liquid Obsidian AI. Browse freely. Think smarter.\nAsk me to summarize the active page, audit privacy, or launch a private search.",
                isUser = false,
                meta = "Obsidian On-Device AI"
            )
        )
        createTab(initialUrl = null, switchTo = true)
    }

    fun createTab(initialUrl: String? = null, switchTo: Boolean = true): BrowserTabItem {
        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(0xFF050608.toInt())
        }

        val tab = BrowserTabItem(webView)
        tab.shieldScriptHandler = WebViewHardener.applySettings(webView, config)

        webView.webViewClient = createWebViewClient(tab)
        webView.webChromeClient = createWebChromeClient(tab)
        webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
            handleDownload(url, userAgent, contentDisposition, mimetype, contentLength)
        }

        tabs.add(tab)
        if (switchTo || activeTabIndex == -1) {
            activeTabIndex = tabs.lastIndex
        }

        if (!initialUrl.isNullOrBlank() && initialUrl != UrlResolver.HOME_URL) {
            loadInputInTab(tab, initialUrl)
        }
        return tab
    }

    fun selectTab(index: Int) {
        if (index in tabs.indices) {
            closeFindInPage()
            activeTabIndex = index
            refreshPageSnapshot()
        }
    }

    fun closeTab(index: Int) {
        if (index !in tabs.indices) return
        val removed = tabs.removeAt(index)
        removed.destroy()
        if (tabs.isEmpty()) {
            activeTabIndex = -1
            createTab(switchTo = true)
        } else {
            activeTabIndex = when {
                index < activeTabIndex -> activeTabIndex - 1
                activeTabIndex >= tabs.size -> tabs.lastIndex
                else -> activeTabIndex
            }
        }
        refreshPageSnapshot()
    }

    fun loadInputInActiveTab(rawInput: String) {
        val tab = activeTab ?: createTab(switchTo = true)
        loadInputInTab(tab, rawInput)
    }

    fun loadInputInTab(tab: BrowserTabItem, rawInput: String) {
        val resolved = UrlResolver.resolveInput(
            rawInput = rawInput,
            searchEngine = config.searchEngine,
            httpsOnly = config.httpsOnly,
            allowedHttpHosts = config.sessionAllowedHttpHosts
        )
        if (resolved == UrlResolver.HOME_URL) {
            tab.isHome = true
            tab.url = UrlResolver.HOME_URL
            tab.title = "New Tab"
            tab.isHttps = true
            tab.webView.loadUrl("about:blank")
            return
        }

        var targetUrl = resolved
        if (config.urlSanitizerEnabled) {
            val sanitized = UrlSanitizer.sanitize(targetUrl)
            targetUrl = sanitized.url
            if (sanitized.strippedCount > 0) {
                sessionParamsStripped += sanitized.strippedCount
            }
        }

        val trimmed = rawInput.trim()
        if (trimmed.startsWith("http://", true) && targetUrl.startsWith("https://", true)) {
            tab.pendingHttpFallbackUrl = trimmed
            sessionHttpsUpgrades++
        } else {
            tab.pendingHttpFallbackUrl = null
        }

        tab.isHome = false
        tab.url = targetUrl
        tab.isHttps = targetUrl.startsWith("https://", true)
        tab.currentHost = AdBlockEngine.extractHost(targetUrl)
        tab.webView.loadUrl(targetUrl, AntiFingerprint.privacyHeaders(config.httpsOnly))
    }

    fun goBack(): Boolean {
        val tab = activeTab ?: return false
        return if (tab.webView.canGoBack()) {
            tab.webView.goBack()
            true
        } else false
    }

    fun goForward(): Boolean {
        val tab = activeTab ?: return false
        return if (tab.webView.canGoForward()) {
            tab.webView.goForward()
            true
        } else false
    }

    fun reloadActiveTab() {
        val tab = activeTab ?: return
        if (!tab.isHome) tab.webView.reload()
    }

    fun updateFindQuery(query: String) {
        findQuery = query
        val webView = activeTab?.webView ?: return
        if (query.isBlank()) {
            webView.clearMatches()
            findActiveIndex = 0
            findTotalMatches = 0
            return
        }
        webView.setFindListener { activeOrdinal, count, _ ->
            findActiveIndex = if (count > 0) activeOrdinal + 1 else 0
            findTotalMatches = count
        }
        webView.findAllAsync(query)
    }

    fun findNext(forward: Boolean) {
        activeTab?.webView?.findNext(forward)
    }

    fun closeFindInPage() {
        isFindBarVisible = false
        findQuery = ""
        findActiveIndex = 0
        findTotalMatches = 0
        activeTab?.webView?.clearMatches()
    }

    fun toggleBookmarkForActiveTab() {
        val tab = activeTab ?: return
        if (tab.isHome || tab.url.startsWith("obsidian://")) {
            onToast("Open a webpage to bookmark it")
            return
        }
        if (bookmarkStore.isBookmarked(tab.url)) {
            bookmarkStore.remove(tab.url)
            onToast("Removed from local bookmarks")
        } else {
            bookmarkStore.add(tab.title, tab.url)
            onToast("Saved to local bookmarks")
        }
        reloadBookmarks()
    }

    fun removeBookmark(url: String) {
        bookmarkStore.remove(url)
        reloadBookmarks()
    }

    fun clearAllBookmarks() {
        bookmarkStore.clearAll()
        reloadBookmarks()
        onToast("All local bookmarks cleared")
    }

    private fun reloadBookmarks() {
        bookmarks.clear()
        bookmarks.addAll(bookmarkStore.getAll())
    }

    fun isUrlBookmarked(url: String): Boolean = bookmarks.any { it.url == url }

    fun removeHistoryEntry(id: String) {
        ephemeralHistory.removeAll { it.id == id }
    }

    fun clearHistory() {
        ephemeralHistory.clear()
        onToast("Ephemeral session history cleared")
    }

    fun removeDownload(id: String) {
        downloadStore.remove(id)
        downloads.clear()
        downloads.addAll(downloadStore.getAll())
    }

    fun clearDownloads() {
        downloadStore.clearAll()
        downloads.clear()
        onToast("Download log cleared")
    }

    fun applyPrivacySettings(reloadActive: Boolean = false) {
        tabs.forEach { tab ->
            tab.shieldScriptHandler = WebViewHardener.applySettings(
                webView = tab.webView,
                config = config,
                existingScriptHandler = tab.shieldScriptHandler
            )
        }
        onAntiScreenshotToggle(config.antiScreenshot)
        configRevision++
        if (reloadActive) reloadActiveTab()
    }

    fun bumpConfigRevision() {
        configRevision++
    }

    fun refreshPageSnapshot(onReady: ((PageSnapshot) -> Unit)? = null) {
        val tab = activeTab
        if (tab == null || tab.isHome) {
            val empty = PageSnapshot("No active webpage", UrlResolver.HOME_URL, emptyList(), emptyList(), 0, 0, 1)
            activePageSnapshot = empty
            activePageSummary = ObsidianAiEngine.summarizePage(empty)
            onReady?.invoke(empty)
            return
        }
        ObsidianAiEngine.extractPageSnapshot(tab.webView, tab.title, tab.url) { snap ->
            activePageSnapshot = snap
            activePageSummary = ObsidianAiEngine.summarizePage(snap)
            onReady?.invoke(snap)
        }
    }

    fun sendAiChat(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        chatMessages.add(AiChatMessage(text = clean, isUser = true, meta = "You"))
        isAiThinking = true

        refreshPageSnapshot { snap ->
            bgExecutor.execute {
                val byokReply = ObsidianAiEngine.callOptionalByokApi(clean, snap, config)
                val replyMsg = if (byokReply != null) {
                    AiChatMessage(text = byokReply, isUser = false, meta = "BYOK LLM (${config.aiModelName})")
                } else {
                    ObsidianAiEngine.generateLocalChatReply(
                        prompt = clean,
                        snapshot = snap,
                        sessionBlocked = sessionAdsBlocked,
                        sessionStripped = sessionParamsStripped,
                        searchEngine = config.searchEngine
                    )
                }
                mainHandler.post {
                    chatMessages.add(replyMsg)
                    isAiThinking = false
                }
            }
        }
    }

    fun clearAiChat() {
        chatMessages.clear()
        chatMessages.add(
            AiChatMessage(
                text = "Chat cleared. Ask anything about the current page or run an Agent task.",
                isUser = false,
                meta = "Obsidian On-Device AI"
            )
        )
    }

    fun executeAgentGoal(goal: String, onOpenExplore: () -> Unit, onOpenSummary: () -> Unit, onOpenReader: () -> Unit) {
        val clean = goal.trim()
        if (clean.isEmpty()) return
        val lower = clean.lowercase(Locale.ROOT)
        val taskId = UUID.randomUUID().toString()

        when {
            lower.contains("shred") || lower.contains("burn") || lower.contains("hapus sesi") || lower.contains("bersihkan") -> {
                shredSession()
                agentTasks.add(
                    0,
                    AgentTaskRecord(
                        id = taskId,
                        goal = clean,
                        steps = listOf(
                            "Stopped active WebViews & cleared memory history",
                            "Shredded cookies, LocalStorage & IndexedDB",
                            "Rotated anti-fingerprinting canvas seed"
                        ),
                        summary = "Complete ephemeral privacy wipe finished.",
                        status = AgentTaskStatus.COMPLETED
                    )
                )
            }
            lower.contains("ringkas") || lower.contains("summar") -> {
                refreshPageSnapshot { snap ->
                    val sum = ObsidianAiEngine.summarizePage(snap)
                    agentTasks.add(
                        0,
                        AgentTaskRecord(
                            id = taskId,
                            goal = clean,
                            steps = listOf(
                                "Extracted DOM text from ${snap.title}",
                                "Scored key paragraphs on-device (${snap.wordCount} words)",
                                "Generated ${sum.keyPoints.size} structured takeaways"
                            ),
                            summary = sum.tldr,
                            status = AgentTaskStatus.COMPLETED,
                            targetUrl = snap.url
                        )
                    )
                    onOpenSummary()
                }
            }
            lower.contains("reader") || lower.contains("baca") -> {
                refreshPageSnapshot { snap ->
                    agentTasks.add(
                        0,
                        AgentTaskRecord(
                            id = taskId,
                            goal = clean,
                            steps = listOf(
                                "Stripped page clutter from ${snap.title}",
                                "Prepared distraction-free Reader Mode (${snap.readTimeMinutes} min read)"
                            ),
                            summary = "Opened ${snap.title} in Liquid Obsidian Reader Mode.",
                            status = AgentTaskStatus.COMPLETED,
                            targetUrl = snap.url
                        )
                    )
                    onOpenReader()
                }
            }
            lower.contains("audit") || lower.contains("priva") -> {
                agentTasks.add(
                    0,
                    AgentTaskRecord(
                        id = taskId,
                        goal = clean,
                        steps = listOf(
                            "Verified AdBlock engine (${adBlockEngine.builtInCount()}+ domains active)",
                            "Verified HTTPS-Only=${config.httpsOnly}, 3P Cookies blocked=${config.blockThirdPartyCookies}",
                            "Verified Anti-Fingerprint & Anti-WebRTC=${config.antiFingerprint}"
                        ),
                        summary = "Session shielded: $sessionAdsBlocked ads/trackers blocked, $sessionParamsStripped tracking params stripped.",
                        status = AgentTaskStatus.COMPLETED
                    )
                )
            }
            else -> {
                val query = clean.removePrefix("open ").removePrefix("buka ").removePrefix("search ").removePrefix("cari ").trim()
                val targetUrl = UrlResolver.resolveInput(
                    rawInput = query,
                    searchEngine = config.searchEngine,
                    httpsOnly = config.httpsOnly,
                    allowedHttpHosts = config.sessionAllowedHttpHosts
                )
                loadInputInActiveTab(targetUrl)
                agentTasks.add(
                    0,
                    AgentTaskRecord(
                        id = taskId,
                        goal = clean,
                        steps = listOf(
                            "Resolved safe HTTPS destination via ${config.searchEngine.displayName}",
                            "Applied URL tracking stripper & DNT/Sec-GPC headers",
                            "Navigated active Explore tab to destination"
                        ),
                        summary = "Loaded $targetUrl with Liquid Obsidian Privacy Shield.",
                        status = AgentTaskStatus.COMPLETED,
                        targetUrl = targetUrl
                    )
                )
                onOpenExplore()
            }
        }
    }

    fun runResearch(topic: String) {
        val clean = topic.trim()
        if (clean.isEmpty()) return
        val brief = ObsidianAiEngine.buildResearchBrief(clean, config.searchEngine)
        currentResearchBrief = brief
        agentTasks.add(
            0,
            AgentTaskRecord(
                goal = "Research: $clean",
                steps = listOf(
                    "Generated ${brief.sources.size} zero-tracking research channels",
                    "Synthesized ${brief.angles.size} investigation angles",
                    "Ready for private browsing & on-device Page Summary"
                ),
                summary = brief.overview,
                status = AgentTaskStatus.COMPLETED,
                targetUrl = brief.sources.firstOrNull()?.url
            )
        )
    }

    fun clearAgentTasks() {
        agentTasks.clear()
    }

    fun shredSession() {
        closeFindInPage()
        val views = tabs.map { it.webView }
        PrivacyCleaner.shredAll(context, views)
        config.clearSessionOverrides()
        sessionAdsBlocked = 0
        sessionParamsStripped = 0
        sessionHttpsUpgrades = 0
        ephemeralHistory.clear()
        activePageSnapshot = null
        activePageSummary = null

        tabs.forEach { it.destroy() }
        tabs.clear()
        activeTabIndex = -1
        createTab(switchTo = true)
        onToast("Session burned — cookies, cache & history wiped")
    }

    fun destroyAllOnExit() {
        val views = tabs.map { it.webView }
        PrivacyCleaner.shredAll(context, views)
        config.clearSessionOverrides()
        tabs.forEach { it.destroy() }
        tabs.clear()
        activeTabIndex = -1
    }

    private fun handleDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long
    ) {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val status = runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val req = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(fileName)
                setDescription("Liquid Obsidian Download")
                if (!userAgent.isNullOrBlank()) addRequestHeader("User-Agent", userAgent)
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            dm.enqueue(req)
            "Queued in Android Downloads"
        }.getOrElse {
            "Logged (open externally to save)"
        }

        val record = DownloadRecord(
            fileName = fileName,
            url = url,
            mimeType = mimeType ?: "*/*",
            sizeBytes = contentLength.coerceAtLeast(0L),
            status = status
        )
        downloadStore.add(record)
        downloads.clear()
        downloads.addAll(downloadStore.getAll())
        onToast("Downloading $fileName")
    }

    private fun createWebViewClient(tab: BrowserTabItem): WebViewClient = object : WebViewClient() {

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val uri = request.url ?: return null
            val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()

            if (config.adBlockEnabled && adBlockEngine.isBlockedUri(uri, tab.currentHost)) {
                mainHandler.post {
                    tab.blockedCount++
                    sessionAdsBlocked++
                }
                return adBlockEngine.emptyBlockedResponse()
            }

            if (config.httpsOnly && !request.isForMainFrame && scheme == "http") {
                val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
                if (host.isNotEmpty() && !UrlResolver.isLocalHost(host) && host !in config.sessionAllowedHttpHosts) {
                    mainHandler.post {
                        tab.blockedCount++
                        sessionAdsBlocked++
                    }
                    return adBlockEngine.emptyBlockedResponse()
                }
            }
            return super.shouldInterceptRequest(view, request)
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val rawUrl = request.url?.toString() ?: return true
            val lower = rawUrl.lowercase(Locale.ROOT)

            if (lower.startsWith("obsidian-allow-http://")) {
                val targetHttp = "http://" + rawUrl.substring("obsidian-allow-http://".length)
                AdBlockEngine.extractHost(targetHttp)?.let { config.sessionAllowedHttpHosts.add(it) }
                tab.pendingHttpFallbackUrl = null
                bumpConfigRevision()
                view.loadUrl(targetHttp, AntiFingerprint.privacyHeaders(httpsOnly = false))
                return true
            }

            if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
                mainHandler.post { onToast("External app scheme blocked for privacy") }
                return true
            }

            if (config.adBlockEnabled && adBlockEngine.isBlocked(rawUrl, tab.currentHost)) {
                mainHandler.post {
                    tab.blockedCount++
                    sessionAdsBlocked++
                    onToast("Ad redirect blocked")
                }
                return true
            }

            var targetUrl = rawUrl
            if (config.urlSanitizerEnabled) {
                val sanitized = UrlSanitizer.sanitize(rawUrl)
                targetUrl = sanitized.url
                if (sanitized.strippedCount > 0) {
                    mainHandler.post { sessionParamsStripped += sanitized.strippedCount }
                }
            }

            val upgraded = UrlResolver.upgradeToHttpsIfNeeded(
                url = targetUrl,
                httpsOnly = config.httpsOnly,
                allowedHttpHosts = config.sessionAllowedHttpHosts
            )
            if (upgraded != null) {
                tab.pendingHttpFallbackUrl = targetUrl
                targetUrl = upgraded
                mainHandler.post { sessionHttpsUpgrades++ }
            } else {
                tab.pendingHttpFallbackUrl = null
            }

            if (targetUrl != rawUrl || request.isForMainFrame) {
                view.loadUrl(targetUrl, AntiFingerprint.privacyHeaders(config.httpsOnly))
                return true
            }
            return false
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            if (url != null && !url.startsWith("data:") && url != "about:blank" && url != UrlResolver.HOME_URL) {
                tab.isHome = false
                tab.url = url
                tab.isHttps = url.startsWith("https://", true)
                tab.currentHost = AdBlockEngine.extractHost(url)
                tab.blockedCount = 0
                tab.canGoBack = view.canGoBack()
                tab.canGoForward = view.canGoForward()

                if (config.javaScriptEnabled &&
                    (config.antiFingerprint || config.blockPopups) &&
                    !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
                ) {
                    val js = AntiFingerprint.buildShieldScript(config.antiFingerprint, config.blockPopups)
                    if (js.isNotEmpty()) view.evaluateJavascript(js, null)
                }
            }
        }

        override fun onPageFinished(view: WebView, url: String?) {
            super.onPageFinished(view, url)
            if (url != null && !url.startsWith("data:") && url != "about:blank" && url != UrlResolver.HOME_URL) {
                tab.isHome = false
                tab.url = url
                tab.isHttps = url.startsWith("https://", true)
                tab.title = view.title?.takeIf { it.isNotBlank() } ?: (tab.currentHost ?: url)
                tab.canGoBack = view.canGoBack()
                tab.canGoForward = view.canGoForward()
                tab.pendingHttpFallbackUrl = null

                if (config.adBlockEnabled && config.cosmeticFilterEnabled && config.javaScriptEnabled) {
                    view.evaluateJavascript(CosmeticFilter.INJECTION_JS, null)
                }

                // Record in RAM-only ephemeral history (auto-wiped on exit/burn)
                if (ephemeralHistory.firstOrNull()?.url != url) {
                    ephemeralHistory.add(0, HistoryEntry(title = tab.title, url = url))
                    if (ephemeralHistory.size > 100) ephemeralHistory.removeLast()
                }

                if (activeTab?.id == tab.id) {
                    refreshPageSnapshot()
                }
            }
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (!request.isForMainFrame) return
            val fallback = tab.pendingHttpFallbackUrl
            if (config.httpsOnly && fallback != null) {
                tab.pendingHttpFallbackUrl = null
                val reason = error.description?.toString()?.ifBlank { "HTTPS unreachable" } ?: "HTTPS unreachable"
                view.loadDataWithBaseURL(UrlResolver.HOME_URL, buildHttpsWarningHtml(fallback, reason), "text/html", "UTF-8", null)
                return
            }
            super.onReceivedError(view, request, error)
        }

        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            handler.cancel()
            val fallback = tab.pendingHttpFallbackUrl
            if (config.httpsOnly && fallback != null) {
                tab.pendingHttpFallbackUrl = null
                view.loadDataWithBaseURL(
                    UrlResolver.HOME_URL,
                    buildHttpsWarningHtml(fallback, "Untrusted or invalid TLS certificate"),
                    "text/html",
                    "UTF-8",
                    null
                )
            } else {
                mainHandler.post { onToast("Blocked insecure SSL certificate") }
            }
        }
    }

    private fun createWebChromeClient(tab: BrowserTabItem): WebChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            tab.progress = newProgress
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
            if (!tab.isHome && !title.isNullOrBlank()) {
                tab.title = title
            }
        }

        override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
            callback?.invoke(origin, false, false)
        }

        override fun onPermissionRequest(request: PermissionRequest?) {
            request?.deny()
        }
    }

    private fun buildHttpsWarningHtml(httpUrl: String, reason: String): String {
        val safeUrl = httpUrl.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val safeReason = reason.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val allowHref = "obsidian-allow-http://" + httpUrl.removePrefix("http://").removePrefix("HTTP://")
        return """
            <!doctype html>
            <html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <style>
              body{background:#050608;color:#F3F6FA;font-family:-apple-system,Roboto,sans-serif;padding:28px 18px;}
              .card{max-width:420px;margin:24px auto;background:#111622;border:1px solid rgba(125,211,252,0.28);border-radius:20px;padding:22px;}
              .pill{display:inline-block;padding:4px 10px;border-radius:999px;background:rgba(248,113,113,0.16);color:#F87171;font-size:11px;font-weight:700;margin-bottom:12px;}
              h2{font-size:18px;margin:0 0 10px;}
              p{font-size:13px;color:#9BA7B8;line-height:1.55;}
              .url{background:#050608;border:1px solid rgba(255,255,255,0.1);border-radius:10px;padding:10px;font-family:monospace;font-size:12px;color:#7DD3FC;word-break:break-all;margin:14px 0;}
              a.btn{display:block;text-align:center;text-decoration:none;padding:12px;border-radius:999px;font-weight:600;font-size:13px;margin-top:10px;}
              .allow{background:rgba(125,211,252,0.16);color:#BAE6FD;border:1px solid rgba(125,211,252,0.4);}
            </style></head><body>
              <div class="card">
                <div class="pill">HTTPS-ONLY SHIELD</div>
                <h2>Encrypted HTTPS unavailable</h2>
                <p>Liquid Obsidian attempted to upgrade this connection to HTTPS but failed ($safeReason).</p>
                <div class="url">$safeUrl</div>
                <a class="btn allow" href="$allowHref">Continue via HTTP for this host (session only)</a>
              </div>
            </body></html>
        """.trimIndent()
    }
}
