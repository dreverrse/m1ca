package com.m1ca.browser.browser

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
import com.m1ca.browser.ai.AgentTaskRecord
import com.m1ca.browser.ai.AgentTaskStatus
import com.m1ca.browser.ai.AiChatMessage
import com.m1ca.browser.ai.M1caAiEngine
import com.m1ca.browser.ai.PageSnapshot
import com.m1ca.browser.ai.PageSummaryResult
import com.m1ca.browser.ai.ResearchBrief
import com.m1ca.browser.data.Bookmark
import com.m1ca.browser.data.BookmarkStore
import com.m1ca.browser.data.DownloadRecord
import com.m1ca.browser.data.DownloadStore
import com.m1ca.browser.data.HistoryEntry
import com.m1ca.browser.data.TabSpace
import com.m1ca.browser.privacy.AdBlockEngine
import com.m1ca.browser.privacy.AntiFingerprint
import com.m1ca.browser.privacy.CosmeticFilter
import com.m1ca.browser.privacy.PrivacyCleaner
import com.m1ca.browser.privacy.PrivacyConfig
import com.m1ca.browser.privacy.UrlResolver
import com.m1ca.browser.privacy.UrlSanitizer
import com.m1ca.browser.privacy.WebViewHardener
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

class BrowserTabItem(
    val webView: WebView,
    var space: TabSpace = TabSpace.FOCUS,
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
    val blockedHosts = mutableStateListOf<String>()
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
 * Central reactive controller powering m1ca:
 * - Multi-tab engine with Tab Spaces (Focus / Research / Ghost)
 * - Dedicated Split-View Dual Browser (2 live hardened WebViews at once)
 * - Live Element Zapper (tap any webpage banner/overlay to vaporize it)
 * - Live Page X-Ray Inspector & Rust-accelerated Page Summary / AI Agent
 */
class M1caBrowserController(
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

    // Dedicated secondary tab for unique Split-View Dual Browser
    var splitSecondaryTab by mutableStateOf<BrowserTabItem?>(null)
        private set

    // Unique Live Element Zapper state
    var zapModeActive by mutableStateOf(false)
        private set

    // Reactive privacy metrics
    var sessionAdsBlocked by mutableIntStateOf(0)
        private set
    var sessionParamsStripped by mutableIntStateOf(0)
        private set
    var sessionHttpsUpgrades by mutableIntStateOf(0)
        private set
    var configRevision by mutableIntStateOf(0)
        private set

    // Library stores
    val bookmarks = mutableStateListOf<Bookmark>()
    val ephemeralHistory = mutableStateListOf<HistoryEntry>()
    val downloads = mutableStateListOf<DownloadRecord>()

    // Find-in-Page
    var isFindBarVisible by mutableStateOf(false)
    var findQuery by mutableStateOf("")
    var findActiveIndex by mutableIntStateOf(0)
    var findTotalMatches by mutableIntStateOf(0)

    // Live extracted DOM snapshot (powers Reader Mode, Page Summary, Page X-Ray & AI Chat)
    var activePageSnapshot by mutableStateOf<PageSnapshot?>(null)
        private set
    var activePageSummary by mutableStateOf<PageSummaryResult?>(null)
        private set

    // AI Chat, Agent Tasks & Research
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
                text = "Welcome to m1ca AI.\nAsk me to summarize the active page, run a live Page X-Ray, search Google privately, or launch an Agent workflow.",
                isUser = false,
                meta = "m1ca Rust AI"
            )
        )
        createTab(initialUrl = null, space = TabSpace.FOCUS, switchTo = true)
    }

    private fun buildHardenedTab(space: TabSpace): BrowserTabItem {
        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(0xFF111214.toInt())
        }
        val tab = BrowserTabItem(webView = webView, space = space)
        tab.shieldScriptHandler = WebViewHardener.applySettings(webView, config)
        webView.webViewClient = createWebViewClient(tab)
        webView.webChromeClient = createWebChromeClient(tab)
        webView.setDownloadListener { url, ua, disp, mime, len ->
            handleDownload(url, ua, disp, mime, len)
        }
        return tab
    }

    fun createTab(initialUrl: String? = null, space: TabSpace = TabSpace.FOCUS, switchTo: Boolean = true): BrowserTabItem {
        val tab = buildHardenedTab(space)
        tabs.add(tab)
        if (switchTo || activeTabIndex == -1) {
            activeTabIndex = tabs.lastIndex
        }
        if (!initialUrl.isNullOrBlank() && initialUrl != UrlResolver.HOME_URL) {
            loadInputInTab(tab, initialUrl)
        }
        return tab
    }

    fun ensureSplitSecondaryTab(defaultUrl: String = "https://www.google.com"): BrowserTabItem {
        val existing = splitSecondaryTab
        if (existing != null) return existing
        val tab = buildHardenedTab(TabSpace.RESEARCH)
        splitSecondaryTab = tab
        loadInputInTab(tab, defaultUrl)
        return tab
    }

    fun loadInSplitSecondary(rawInput: String) {
        val tab = ensureSplitSecondaryTab()
        loadInputInTab(tab, rawInput)
    }

    fun swapSplitPanes() {
        val primary = activeTab ?: return
        val secondary = splitSecondaryTab ?: return
        val pUrl = if (primary.isHome) "https://www.google.com" else primary.url
        val sUrl = if (secondary.isHome) "https://en.wikipedia.org" else secondary.url
        loadInputInTab(primary, sUrl)
        loadInputInTab(secondary, pUrl)
        onToast("Split panes swapped")
    }

    fun toggleZapMode() {
        val tab = activeTab ?: return
        if (tab.isHome) {
            onToast("Open a webpage first to zap elements")
            return
        }
        zapModeActive = !zapModeActive
        val js = if (zapModeActive) CosmeticFilter.ELEMENT_ZAPPER_ENABLE_JS else CosmeticFilter.ELEMENT_ZAPPER_DISABLE_JS
        tab.webView.evaluateJavascript(js, null)
        onToast(if (zapModeActive) "Element Zapper ON — tap any annoying banner to remove it" else "Element Zapper OFF")
    }

    fun disableZapMode() {
        if (!zapModeActive) return
        zapModeActive = false
        activeTab?.webView?.evaluateJavascript(CosmeticFilter.ELEMENT_ZAPPER_DISABLE_JS, null)
    }

    fun selectTab(index: Int) {
        if (index in tabs.indices) {
            disableZapMode()
            closeFindInPage()
            activeTabIndex = index
            refreshPageSnapshot()
        }
    }

    fun closeTab(index: Int) {
        if (index !in tabs.indices) return
        disableZapMode()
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
        disableZapMode()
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
            if (sanitized.strippedCount > 0) sessionParamsStripped += sanitized.strippedCount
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
        disableZapMode()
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
        if (tab.isHome || tab.url.startsWith("m1ca://")) {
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
        onToast("Download list cleared")
    }

    fun applyPrivacySettings(reloadActive: Boolean = false) {
        tabs.forEach { tab ->
            tab.shieldScriptHandler = WebViewHardener.applySettings(tab.webView, config, tab.shieldScriptHandler)
        }
        splitSecondaryTab?.let { sec ->
            sec.shieldScriptHandler = WebViewHardener.applySettings(sec.webView, config, sec.shieldScriptHandler)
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
            val empty = PageSnapshot("No active webpage", UrlResolver.HOME_URL, emptyList(), emptyList(), 0, 0, 0, 0, 0, 0, 1)
            activePageSnapshot = empty
            activePageSummary = M1caAiEngine.summarizePage(empty)
            onReady?.invoke(empty)
            return
        }
        M1caAiEngine.extractPageSnapshot(tab.webView, tab.title, tab.url) { snap ->
            activePageSnapshot = snap
            activePageSummary = M1caAiEngine.summarizePage(snap)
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
                val byokReply = M1caAiEngine.callOptionalByokApi(clean, snap, config)
                val replyMsg = if (byokReply != null) {
                    AiChatMessage(text = byokReply, isUser = false, meta = "BYOK (${config.aiModelName})")
                } else {
                    M1caAiEngine.generateLocalChatReply(clean, snap, sessionAdsBlocked, sessionParamsStripped, config.searchEngine)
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
                text = "Chat cleared. Ask anything about your active page or launch an Agent workflow.",
                isUser = false,
                meta = "m1ca Rust AI"
            )
        )
    }

    fun executeAgentGoal(
        goal: String,
        onOpenExplore: () -> Unit,
        onOpenSummary: () -> Unit,
        onOpenReader: () -> Unit,
        onOpenXRay: () -> Unit,
        onOpenSplit: () -> Unit
    ) {
        val clean = goal.trim()
        if (clean.isEmpty()) return
        val lower = clean.lowercase(Locale.ROOT)
        val taskId = UUID.randomUUID().toString()

        when {
            lower.contains("split") -> {
                ensureSplitSecondaryTab("https://www.google.com")
                agentTasks.add(
                    0,
                    AgentTaskRecord(
                        id = taskId,
                        goal = clean,
                        steps = listOf("Initialized dual isolated WebView panes", "Applied m1ca privacy shield to both panes"),
                        summary = "Dual Split-View Browser ready.",
                        status = AgentTaskStatus.COMPLETED
                    )
                )
                onOpenSplit()
            }
            lower.contains("x-ray") || lower.contains("xray") || lower.contains("audit") -> {
                refreshPageSnapshot { snap ->
                    agentTasks.add(
                        0,
                        AgentTaskRecord(
                            id = taskId,
                            goal = clean,
                            steps = listOf(
                                "Scanned DOM scripts (${snap.scriptCount}) & iframes (${snap.iframeCount})",
                                "Audited blocked trackers (${activeTab?.blockedCount ?: 0} on page)",
                                "Generated Page X-Ray Privacy Report"
                            ),
                            summary = "X-Ray complete for ${snap.title}.",
                            status = AgentTaskStatus.COMPLETED,
                            targetUrl = snap.url
                        )
                    )
                    onOpenXRay()
                }
            }
            lower.contains("shred") || lower.contains("burn") || lower.contains("hapus sesi") -> {
                shredSession()
                agentTasks.add(
                    0,
                    AgentTaskRecord(
                        id = taskId,
                        goal = clean,
                        steps = listOf("Destroyed active tabs", "Shredded cookies, cache & storage", "Rotated anti-fingerprint seed"),
                        summary = "Complete ephemeral privacy wipe executed.",
                        status = AgentTaskStatus.COMPLETED
                    )
                )
            }
            lower.contains("ringkas") || lower.contains("summar") -> {
                refreshPageSnapshot { snap ->
                    val sum = M1caAiEngine.summarizePage(snap)
                    agentTasks.add(
                        0,
                        AgentTaskRecord(
                            id = taskId,
                            goal = clean,
                            steps = listOf(
                                "Extracted DOM paragraphs from ${snap.title}",
                                "Scored sentences with Rust native summarizer",
                                "Built ${sum.keyPoints.size} key takeaways"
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
                            steps = listOf("Extracted clean article body", "Prepared distraction-free Reader Mode"),
                            summary = "Opened ${snap.title} in Reader Mode.",
                            status = AgentTaskStatus.COMPLETED,
                            targetUrl = snap.url
                        )
                    )
                    onOpenReader()
                }
            }
            else -> {
                val query = clean.removePrefix("open ").removePrefix("buka ").removePrefix("search ").removePrefix("cari ").trim()
                val targetUrl = UrlResolver.resolveInput(query, config.searchEngine, config.httpsOnly, config.sessionAllowedHttpHosts)
                loadInputInActiveTab(targetUrl)
                agentTasks.add(
                    0,
                    AgentTaskRecord(
                        id = taskId,
                        goal = clean,
                        steps = listOf(
                            "Resolved destination via ${config.searchEngine.displayName}",
                            "Sanitized URL trackers & enforced HTTPS-Only",
                            "Navigated active Explore tab"
                        ),
                        summary = "Loaded $targetUrl",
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
        val brief = M1caAiEngine.buildResearchBrief(clean, config.searchEngine)
        currentResearchBrief = brief
        agentTasks.add(
            0,
            AgentTaskRecord(
                goal = "Research: $clean",
                steps = listOf("Built ${brief.sources.size} search channels (incl. Google & Brave)", "Synthesized ${brief.angles.size} investigation angles"),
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
        disableZapMode()
        closeFindInPage()
        val allViews = tabs.map { it.webView } + listOfNotNull(splitSecondaryTab?.webView)
        PrivacyCleaner.shredAll(context, allViews)
        config.clearSessionOverrides()
        sessionAdsBlocked = 0
        sessionParamsStripped = 0
        sessionHttpsUpgrades = 0
        ephemeralHistory.clear()
        activePageSnapshot = null
        activePageSummary = null

        tabs.forEach { it.destroy() }
        tabs.clear()
        splitSecondaryTab?.destroy()
        splitSecondaryTab = null
        activeTabIndex = -1
        createTab(switchTo = true)
        onToast("Session burned — all traces shredded")
    }

    fun destroyAllOnExit() {
        val allViews = tabs.map { it.webView } + listOfNotNull(splitSecondaryTab?.webView)
        PrivacyCleaner.shredAll(context, allViews)
        config.clearSessionOverrides()
        tabs.forEach { it.destroy() }
        tabs.clear()
        splitSecondaryTab?.destroy()
        splitSecondaryTab = null
        activeTabIndex = -1
    }

    private fun handleDownload(url: String, ua: String?, disp: String?, mime: String?, len: Long) {
        val fileName = URLUtil.guessFileName(url, disp, mime)
        val status = runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val req = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(fileName)
                setDescription("m1ca Browser Download")
                if (!ua.isNullOrBlank()) addRequestHeader("User-Agent", ua)
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            dm.enqueue(req)
            "Queued in Android Downloads"
        }.getOrElse { "Logged locally" }

        downloadStore.add(DownloadRecord(fileName = fileName, url = url, mimeType = mime ?: "*/*", sizeBytes = len.coerceAtLeast(0L), status = status))
        downloads.clear()
        downloads.addAll(downloadStore.getAll())
        onToast("Downloading $fileName")
    }

    private fun createWebViewClient(tab: BrowserTabItem): WebViewClient = object : WebViewClient() {

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val uri = request.url ?: return null
            val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
            val reqHost = uri.host?.lowercase(Locale.ROOT).orEmpty()

            if (config.adBlockEnabled && adBlockEngine.isBlockedUri(uri, tab.currentHost)) {
                mainHandler.post {
                    tab.blockedCount++
                    sessionAdsBlocked++
                    if (reqHost.isNotEmpty() && reqHost !in tab.blockedHosts && tab.blockedHosts.size < 40) {
                        tab.blockedHosts.add(reqHost)
                    }
                }
                return adBlockEngine.emptyBlockedResponse()
            }

            if (config.httpsOnly && !request.isForMainFrame && scheme == "http") {
                if (reqHost.isNotEmpty() && !UrlResolver.isLocalHost(reqHost) && reqHost !in config.sessionAllowedHttpHosts) {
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

            if (lower.startsWith("m1ca-allow-http://")) {
                val targetHttp = "http://" + rawUrl.substring("m1ca-allow-http://".length)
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
                if (sanitized.strippedCount > 0) mainHandler.post { sessionParamsStripped += sanitized.strippedCount }
            }

            val upgraded = UrlResolver.upgradeToHttpsIfNeeded(targetUrl, config.httpsOnly, config.sessionAllowedHttpHosts)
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
                tab.blockedHosts.clear()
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
                if (ephemeralHistory.firstOrNull()?.url != url) {
                    ephemeralHistory.add(0, HistoryEntry(title = tab.title, url = url))
                    if (ephemeralHistory.size > 100) ephemeralHistory.removeLast()
                }
                if (activeTab?.id == tab.id) refreshPageSnapshot()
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
                    buildHttpsWarningHtml(fallback, "Untrusted TLS certificate"),
                    "text/html",
                    "UTF-8",
                    null
                )
            } else {
                mainHandler.post { onToast("Blocked invalid SSL certificate") }
            }
        }
    }

    private fun createWebChromeClient(tab: BrowserTabItem): WebChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            tab.progress = newProgress
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
            if (!tab.isHome && !title.isNullOrBlank()) tab.title = title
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
        val allowHref = "m1ca-allow-http://" + httpUrl.removePrefix("http://").removePrefix("HTTP://")
        return """
            <!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <style>
              body{background:#111214;color:#F5F6F8;font-family:-apple-system,Roboto,sans-serif;padding:28px 18px;}
              .card{max-width:420px;margin:24px auto;background:#1B1D21;border:1px solid rgba(255,255,255,0.16);border-radius:22px;padding:22px;}
              .pill{display:inline-block;padding:4px 10px;border-radius:999px;background:rgba(248,113,113,0.16);color:#F87171;font-size:11px;font-weight:700;margin-bottom:12px;}
              h2{font-size:18px;margin:0 0 10px;}
              p{font-size:13px;color:#A0A5B0;line-height:1.55;}
              .url{background:#0C0D0F;border:1px solid rgba(255,255,255,0.1);border-radius:10px;padding:10px;font-family:monospace;font-size:12px;color:#7CC2FF;word-break:break-all;margin:14px 0;}
              a.btn{display:block;text-align:center;text-decoration:none;padding:13px;border-radius:999px;font-weight:600;font-size:13px;margin-top:10px;background:#FFFFFF;color:#0D0E10;}
            </style></head><body>
              <div class="card">
                <div class="pill">HTTPS-ONLY SHIELD</div>
                <h2>Encrypted HTTPS unavailable</h2>
                <p>m1ca tried to upgrade this connection to HTTPS but failed ($safeReason).</p>
                <div class="url">$safeUrl</div>
                <a class="btn" href="$allowHref">Continue via HTTP (this session only)</a>
              </div>
            </body></html>
        """.trimIndent()
    }
}
