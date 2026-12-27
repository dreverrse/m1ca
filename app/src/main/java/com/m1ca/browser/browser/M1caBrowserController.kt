package com.m1ca.browser.browser

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.View
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.ScriptHandler
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.m1ca.browser.ai.AgentTaskRecord
import com.m1ca.browser.ai.AgentTaskStatus
import com.m1ca.browser.ai.AiChatMessage
import com.m1ca.browser.ai.AiProvider
import com.m1ca.browser.ai.AiThemeEngine
import com.m1ca.browser.ai.AiThemeStore
import com.m1ca.browser.ai.CustomThemeSpec
import com.m1ca.browser.ai.M1caAiEngine
import com.m1ca.browser.ai.PageSnapshot
import com.m1ca.browser.ai.PageSummaryResult
import com.m1ca.browser.ai.ResearchBrief
import com.m1ca.browser.data.AiNewsItem
import com.m1ca.browser.data.Bookmark
import com.m1ca.browser.data.BookmarkStore
import com.m1ca.browser.data.DownloadRecord
import com.m1ca.browser.data.DownloadStore
import com.m1ca.browser.data.HistoryEntry
import com.m1ca.browser.data.KnowledgeCard
import com.m1ca.browser.data.KnowledgeStore
import com.m1ca.browser.data.LiveFeedsEngine
import com.m1ca.browser.data.TabSpace
import com.m1ca.browser.data.VibeMode
import com.m1ca.browser.data.WeatherSnapshot
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.download.TurboDownloadManager
import com.m1ca.browser.privacy.AdBlockEngine
import com.m1ca.browser.privacy.AntiFingerprint
import com.m1ca.browser.privacy.AuditLog
import com.m1ca.browser.privacy.BoostStore
import com.m1ca.browser.privacy.ContainerStore
import com.m1ca.browser.privacy.CosmeticFilter
import com.m1ca.browser.privacy.CredentialStore
import com.m1ca.browser.privacy.DevToolsBridge
import com.m1ca.browser.privacy.DnsProbe
import com.m1ca.browser.privacy.DohDnsService
import com.m1ca.browser.privacy.LoginFormJs
import com.m1ca.browser.privacy.PageDryRun
import com.m1ca.browser.privacy.PageInspector
import com.m1ca.browser.privacy.PopupShield
import com.m1ca.browser.privacy.PrivacyCleaner
import com.m1ca.browser.privacy.PrivacyConfig
import com.m1ca.browser.privacy.RequestGate
import com.m1ca.browser.privacy.SearchEngine
import com.m1ca.browser.privacy.SessionSandbox
import com.m1ca.browser.privacy.SitePermissions
import com.m1ca.browser.privacy.StreamAdShield
import com.m1ca.browser.privacy.TabIdentity
import com.m1ca.browser.privacy.ThirdPartyMap
import com.m1ca.browser.privacy.TunnelVpnService
import com.m1ca.browser.privacy.UrlGuard
import com.m1ca.browser.privacy.UrlResolver
import com.m1ca.browser.privacy.VideoDetector
import com.m1ca.browser.privacy.UrlSanitizer
import com.m1ca.browser.privacy.WebViewHardener
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

@Immutable
data class ContextMenuTarget(
    val url: String,
    val isImage: Boolean
)

class BrowserTabItem(
    var webView: WebView,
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
    var deferredLoadUrl: String? = null
    var deferredLoadHeaders: Map<String, String> = emptyMap()
    var shieldScriptHandler: ScriptHandler? = null
    @Volatile
    var currentHost: String? = null
    /** Background tab whose WebView was destroyed to free memory; revived on select. */
    var frozen: Boolean = false
    var frozenUrl: String? = null
    var frozenTitle: String = "New Tab"
    /** Container profile this tab belongs to (see ContainerStore). */
    var containerId: String = ContainerStore.DEFAULT_ID
    /** Per-tab audio mute, kept across tab switches. */
    var muted: Boolean = false

    fun flushDeferredLoadIfAttached() {
        val target = deferredLoadUrl ?: return
        if (webView.isAttachedToWindow) {
            val hdrs = deferredLoadHeaders
            deferredLoadUrl = null
            deferredLoadHeaders = emptyMap()
            webView.onResume()
            webView.resumeTimers()
            webView.loadUrl(target, hdrs)
        }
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

class M1caBrowserController(
    private val context: Context,
    val config: PrivacyConfig,
    val adBlockEngine: AdBlockEngine,
    val bookmarkStore: BookmarkStore,
    val downloadStore: DownloadStore,
    val knowledgeStore: KnowledgeStore,
    private val onToast: (String) -> Unit,
    private val onAntiScreenshotToggle: (Boolean) -> Unit,
    private val onFullscreenChanged: (Boolean) -> Unit,
    private val onRequestFileChooser: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams?) -> Boolean,
    private val onThemeChanged: (Boolean, Int?) -> Unit = { _, _ -> }
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newFixedThreadPool(2)

    val tabs = mutableStateListOf<BrowserTabItem>()
    var activeTabIndex by mutableIntStateOf(-1)
        private set
    val activeTab: BrowserTabItem?
        get() = tabs.getOrNull(activeTabIndex)

    var splitSecondaryTab by mutableStateOf<BrowserTabItem?>(null)
        private set

    // Fullscreen HTML5 video state (YouTube, Vimeo, web players)
    var fullscreenVideoView by mutableStateOf<View?>(null)
        private set
    private var fullscreenCustomCallback: WebChromeClient.CustomViewCallback? = null

    // Daily-driver overlays & dialogs
    var isSearchOverlayOpen by mutableStateOf(false)
    var contextMenuTarget by mutableStateOf<ContextMenuTarget?>(null)
    var pendingExternalUri by mutableStateOf<String?>(null)

    // Unique modes
    var zapModeActive by mutableStateOf(false)
        private set
    var immersiveMode by mutableStateOf(config.immersiveMode)
        private set
    var vibeMode by mutableStateOf(config.vibeMode)
        private set
    var isDarkMode by mutableStateOf(config.appDarkMode)
        private set

    val themeStore = AiThemeStore(context)
    val savedAiThemes = mutableStateListOf<CustomThemeSpec>()
    var activeAiTheme by mutableStateOf<CustomThemeSpec?>(null)
        private set
    var isGeneratingTheme by mutableStateOf(false)
        private set

    fun updateDarkMode(enabled: Boolean) {
        config.appDarkMode = enabled
        config.activeThemeId = ""
        activeAiTheme = null
        isDarkMode = enabled
        M1caColors.applyCustomPalette(null, cornerRadiusDp = 16, fontStyle = "sans", fallbackDark = enabled)
        onThemeChanged(enabled, null)
        configRevision++
    }

    fun toggleDarkMode() {
        val next = !isDarkMode
        updateDarkMode(next)
        onToast(if (next) "Dark Mode ON" else "Light Mode ON")
    }

    fun applyAiTheme(theme: CustomThemeSpec) {
        val palette = theme.toM1caPalette()
        activeAiTheme = theme
        isDarkMode = theme.isDark
        config.appDarkMode = theme.isDark
        config.activeThemeId = theme.id
        M1caColors.applyCustomPalette(palette, cornerRadiusDp = theme.cornerRadiusDp, fontStyle = theme.fontStyle, fallbackDark = theme.isDark)
        onThemeChanged(theme.isDark, theme.canvasColorInt())
        configRevision++
    }

    fun resetToDefaultTheme() {
        updateDarkMode(isDarkMode)
        onToast("Default iPhone theme restored")
    }

    fun deleteAiTheme(id: String) {
        themeStore.remove(id)
        savedAiThemes.removeAll { it.id == id }
        if (activeAiTheme?.id == id) {
            updateDarkMode(isDarkMode)
        }
    }

    fun generateAndApplyAiTheme(prompt: String, onDone: ((CustomThemeSpec) -> Unit)? = null) {
        val clean = prompt.trim()
        if (clean.isEmpty() || isGeneratingTheme) return
        isGeneratingTheme = true
        bgExecutor.execute {
            val (theme, usedExternalAi) = AiThemeEngine.generateTheme(clean, config)
            themeStore.saveTheme(theme)
            mainHandler.post {
                savedAiThemes.removeAll { it.id == theme.id }
                savedAiThemes.add(0, theme)
                applyAiTheme(theme)
                isGeneratingTheme = false
                val src = if (usedExternalAi) AiProvider.fromName(config.aiProvider).displayName else "m1ca Local AI"
                onToast("Theme \"${theme.name}\" applied ($src)")
                onDone?.invoke(theme)
            }
        }
    }

    // Live Auto-Detect Weather
    var weather by mutableStateOf(
        WeatherSnapshot(
            city = if (config.weatherCity.equals(LiveFeedsEngine.AUTO_CITY, true)) "Auto" else config.weatherCity,
            temperatureC = 29,
            condition = "Partly Cloudy",
            windKmh = 8,
            isLive = false,
            weatherCode = 2,
            isDay = true,
            isAutoDetected = config.weatherCity.equals(LiveFeedsEngine.AUTO_CITY, true)
        )
    )
        private set
    val aiNews = mutableStateListOf<AiNewsItem>()
    var isFeedsLoading by mutableStateOf(false)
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

    // Built-in IDM-Style Multi-Thread Turbo Download Manager
    val turboDownloader = TurboDownloadManager(
        context = context,
        store = downloadStore,
        getThreadCount = { config.downloadThreads },
        onToast = onToast,
        configProvider = { config },
        adBlockProvider = { adBlockEngine }
    )

    /** Per-site CSS/JS the user owns. */
    val boostStore = BoostStore(context)

    /** Container profiles (separate identity namespaces). */
    val containerStore = ContainerStore(context)

    // -----------------------------------------------------------------------
    // URL guard, containers, boosts, mute, full tunnel, privacy export
    // -----------------------------------------------------------------------

    /** Non-null when the URL looks like a lookalike/phishing host; UI warns before load. */
    var urlWarning by mutableStateOf<UrlGuard.Verdict?>(null)
        private set

    /** Called by the UI before navigating; returns true when loading should continue. */
    fun guardNavigation(url: String, autoProceed: Boolean = false): Boolean {
        val host = runCatching { java.net.URI(url).host }.getOrNull().orEmpty()
        val verdict = UrlGuard.check(host)
        urlWarning = if (verdict.warn) verdict else null
        return !verdict.warn || autoProceed
    }

    fun dismissUrlWarning() {
        urlWarning = null
    }

    // Containers -----------------------------------------------------------------

    fun containers(): List<ContainerStore.Container> = containerStore.all()

    fun createContainer(name: String, color: Int, ephemeral: Boolean = false): ContainerStore.Container =
        containerStore.create(name, color, ephemeral)

    fun deleteContainer(id: String) {
        containerStore.remove(id)
        tabs.forEach { if (it.containerId == id) it.containerId = ContainerStore.DEFAULT_ID }
    }

    /** Moves the active tab into another container and reloads it there. */
    fun assignActiveTabToContainer(containerId: String) {
        val tab = activeTab ?: return
        tab.containerId = containerId
        TabIdentity.forget(tab.id)
        TabIdentity.switchTo(containerStore.saltPrefix(tab.id, containerId))
        if (!tab.isHome) loadInputInTab(tab, tab.url)
    }

    fun openInNewContainerTab(url: String, containerId: String) {
        val tab = createTab(initialUrl = null, switchTo = true)
        tab.containerId = containerId
        loadInputInTab(tab, url)
    }

    // Boosts ---------------------------------------------------------------------

    fun addBoost(host: String, css: String, js: String): BoostStore.Boost? =
        boostStore.add(host, css, js)

    fun removeBoost(id: String) = boostStore.remove(id)

    fun setBoostEnabled(id: String, enabled: Boolean) = boostStore.setEnabled(id, enabled)

    fun boostsFor(host: String?): List<BoostStore.Boost> = boostStore.matches(host)

    fun reapplyBoostsInActiveTab() {
        val tab = activeTab ?: return
        val js = boostStore.buildInjection(tab.currentHost)
        if (js.isNotEmpty()) tab.webView.evaluateJavascript(js, null)
    }

    // Mute -----------------------------------------------------------------------

    fun toggleMuteActiveTab(): Boolean {
        val tab = activeTab ?: return false
        tab.muted = !tab.muted
        tab.webView.evaluateJavascript(
            "document.querySelectorAll('video,audio').forEach(function(m){m.muted=${if (tab.muted) "true" else "false"};});",
            null
        )
        return tab.muted
    }

    fun isActiveTabMuted(): Boolean = activeTab?.muted == true

    // Full tunnel ----------------------------------------------------------------

    fun tunnelConsentIntent(): Intent? = runCatching { android.net.VpnService.prepare(context) }.getOrNull()

    fun startTunnel() {
        runCatching {
            context.startService(
                Intent(context, TunnelVpnService::class.java).setAction(TunnelVpnService.ACTION_START)
            )
        }
    }

    fun stopTunnel() {
        runCatching {
            context.startService(
                Intent(context, TunnelVpnService::class.java).setAction(TunnelVpnService.ACTION_STOP)
            )
        }
    }

    fun isTunnelActive(): Boolean = TunnelVpnService.running

    // Privacy report -------------------------------------------------------------

    /** Human-readable per-page privacy report: gate decisions, blocked rules, chain. */
    fun buildPrivacyReport(): String {
        val sb = StringBuilder()
        val chain = AuditLog.verifyChain()
        sb.append("m1ca privacy report\n")
        sb.append("page: ").append(activeTab?.url ?: "—").append('\n')
        sb.append("audit chain: ").append(if (chain.valid) "verified" else "BROKEN")
        if (chain.truncatedAtHead) sb.append(" (oldest entries dropped)")
        sb.append("\nentries: ").append(chain.entries).append("\n\n")

        val tp = activeTab?.currentHost?.let { ThirdPartyMap.summaryFor(it) }
        if (tp != null) {
            sb.append("requests: ").append(tp.totalRequests)
                .append("  third-party hosts: ").append(tp.thirdPartyHosts)
                .append("  blocked hosts: ").append(tp.blockedHosts).append('\n')
            tp.rows.take(40).forEach { row ->
                sb.append(if (row.isThirdParty) "  3p " else "  1p ")
                    .append(if (row.blocked) "BLOCK " else "allow ")
                    .append(row.host).append(" x").append(row.count).append('\n')
            }
            sb.append('\n')
        }
        sb.append("gate decisions (recent):\n").append(PageInspector.networkSummary(activeTab?.id.orEmpty()))
        sb.append("\n\nsession: ads blocked ").append(sessionAdsBlocked)
            .append(", params stripped ").append(sessionParamsStripped)
            .append(", https upgrades ").append(sessionHttpsUpgrades)
        return sb.toString()
    }

    // Reload / error recovery ----------------------------------------------------

    fun reloadActiveTabRobust() {
        val tab = activeTab ?: return
        if (tab.isHome) return
        if (tab.frozen) {
            thawTab(tab)
            return
        }
        tab.webView.reload()
    }

    fun stopLoadingActiveTab() {
        activeTab?.webView?.stopLoading()
    }

    fun isActiveTabLoading(): Boolean = (activeTab?.progress ?: 0) in 1..99

    // Library stores
    val bookmarks = mutableStateListOf<Bookmark>()
    val ephemeralHistory = mutableStateListOf<HistoryEntry>()
    val downloads = mutableStateListOf<DownloadRecord>()
    val knowledgeCards = mutableStateListOf<KnowledgeCard>()

    // Find-in-Page
    var isFindBarVisible by mutableStateOf(false)
    var findQuery by mutableStateOf("")
    var findActiveIndex by mutableIntStateOf(0)
    var findTotalMatches by mutableIntStateOf(0)

    // Live extracted DOM snapshot & Summary (Anti-Clickbait + Rust)
    var activePageSnapshot by mutableStateOf<PageSnapshot?>(null)
        private set
    var activePageSummary by mutableStateOf<PageSummaryResult?>(null)
        private set

    // Local Podcast Read-Aloud TTS for Reader Mode
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    var isSpeakingReader by mutableStateOf(false)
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
        knowledgeCards.addAll(knowledgeStore.getAll())
        savedAiThemes.addAll(themeStore.getAll())
        val savedActiveId = config.activeThemeId
        if (savedActiveId.isNotBlank()) {
            savedAiThemes.firstOrNull { it.id == savedActiveId }?.let { applyAiTheme(it) }
        }
        aiNews.addAll(LiveFeedsEngine.FALLBACK_AI_NEWS)
        chatMessages.add(
            AiChatMessage(
                text = "Welcome to m1ca AI.\nAsk anything, connect OpenAI / Claude / Gemini / Hermes, or type \"buat tema matcha\" to redesign the browser live.",
                isUser = false,
                meta = "m1ca AI"
            )
        )
        if (!restoreOpenTabs()) {
            createTab(initialUrl = null, space = TabSpace.FOCUS, switchTo = true)
        }
        turboDownloader.resumePersistedQueue()
        refreshHomeFeeds()
    }

    fun refreshHomeFeeds() {
        if (isFeedsLoading) return
        isFeedsLoading = true
        val city = config.weatherCity
        bgExecutor.execute {
            val w = LiveFeedsEngine.fetchWeather(city)
            val news = LiveFeedsEngine.fetchAiNews(8)
            mainHandler.post {
                weather = w
                if (news.isNotEmpty()) {
                    aiNews.clear()
                    aiNews.addAll(news)
                }
                isFeedsLoading = false
            }
        }
    }

    fun setWeatherCity(city: String) {
        config.weatherCity = city
        bumpConfigRevision()
        bgExecutor.execute {
            val w = LiveFeedsEngine.fetchWeather(city)
            mainHandler.post { weather = w }
        }
    }

    fun applyVibeMode(mode: VibeMode) {
        vibeMode = mode
        config.vibeMode = mode
        when (mode) {
            VibeMode.NORMAL -> {
                config.javaScriptEnabled = true
                config.immersiveMode = false
                config.autoWipeOnBackground = false
                immersiveMode = false
            }
            VibeMode.STUDY -> {
                config.bionicReadingEnabled = true
                config.immersiveMode = false
                immersiveMode = false
            }
            VibeMode.CINEMA -> {
                config.adBlockEnabled = true
                config.smartWebDarkMode = true
                config.immersiveMode = true
                immersiveMode = true
            }
            VibeMode.GHOST -> {
                config.javaScriptEnabled = false
                config.autoWipeOnBackground = true
                config.antiScreenshot = true
                config.adBlockEnabled = true
                config.httpsOnly = true
            }
        }
        applyPrivacySettings(reloadActive = activeTab?.isHome == false)
        onToast("Vibe: ${mode.label} — ${mode.tagline}")
    }

    fun toggleImmersiveMode() {
        immersiveMode = !immersiveMode
        config.immersiveMode = immersiveMode
        bumpConfigRevision()
    }

    private fun buildHardenedTab(space: TabSpace): BrowserTabItem {
        val tab = BrowserTabItem(webView = WebView(context), space = space)
        attachWebView(tab)
        return tab
    }

    /** Wires a fresh (or thawed) WebView to the tab. */
    private fun attachWebView(tab: BrowserTabItem) {
        val webView = tab.webView
        webView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        // Keep default WebView compositor (avoid forcing LAYER_TYPE_HARDWARE which causes black screens on Mali/Unisoc GPUs)
        webView.setBackgroundColor(0xFFFFFFFF.toInt())
        webView.setOnLongClickListener {
            val hit = webView.hitTestResult
            val extra = hit.extra
            if (!extra.isNullOrBlank() && (extra.startsWith("http://", true) || extra.startsWith("https://", true))) {
                val isImg = hit.type == WebView.HitTestResult.IMAGE_TYPE ||
                    hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                contextMenuTarget = ContextMenuTarget(url = extra, isImage = isImg)
                true
            } else false
        }
        webView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                v.post { tab.flushDeferredLoadIfAttached() }
            }
            override fun onViewDetachedFromWindow(v: View) = Unit
        })
        applyTabSettings(tab)
        webView.webViewClient = createWebViewClient(tab)
        webView.webChromeClient = createWebChromeClient(tab)
        webView.setDownloadListener { url, ua, disp, mime, len ->
            handleDownload(url, ua, disp, mime, len)
        }
    }

    private fun applyTabSettings(tab: BrowserTabItem) {
        tab.shieldScriptHandler = WebViewHardener.applySettings(tab.webView, config, tab.shieldScriptHandler)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            runCatching {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(tab.webView.settings, config.smartWebDarkMode)
            }
        }
        if (!tab.isHome && config.javaScriptEnabled) {
            tab.webView.evaluateJavascript(
                if (config.smartWebDarkMode) CosmeticFilter.SMART_DARK_ENABLE_JS else CosmeticFilter.SMART_DARK_DISABLE_JS,
                null
            )
        }
    }

    fun createTab(initialUrl: String? = null, space: TabSpace = TabSpace.FOCUS, switchTo: Boolean = true): BrowserTabItem {
        val tab = buildHardenedTab(space)
        tabs.add(tab)
        if (switchTo || activeTabIndex == -1) activeTabIndex = tabs.lastIndex
        if (!initialUrl.isNullOrBlank() && initialUrl != UrlResolver.HOME_URL) loadInputInTab(tab, initialUrl)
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

    fun exitFullscreenVideo() {
        val cb = fullscreenCustomCallback
        fullscreenCustomCallback = null
        fullscreenVideoView = null
        onFullscreenChanged(false)
        runCatching { cb?.onCustomViewHidden() }
    }

    fun launchPendingExternalUri() {
        val uriStr = pendingExternalUri ?: return
        pendingExternalUri = null
        runCatching {
            val intent = if (uriStr.startsWith("intent://", true)) {
                Intent.parseUri(uriStr, Intent.URI_INTENT_SCHEME)
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(uriStr))
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure {
            onToast("No installed app can open this link")
        }
    }

    fun shareCleanUrl(rawUrl: String, title: String = "m1ca") {
        if (rawUrl.isBlank() || rawUrl.startsWith("m1ca://")) return
        val clean = UrlSanitizer.sanitize(rawUrl).url
        runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, clean)
            }
            val chooser = Intent.createChooser(send, "Share clean link").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun downloadDirectUrl(url: String) {
        turboDownloader.enqueue(rawUrl = url, userAgent = AntiFingerprint.GENERIC_MOBILE_UA)
    }

    fun startTurboDownload(rawUrl: String): Boolean {
        val task = turboDownloader.enqueue(rawUrl = rawUrl, userAgent = AntiFingerprint.GENERIC_MOBILE_UA)
        if (task == null) {
            onToast("Enter a valid download URL")
            return false
        }
        return true
    }

    fun toggleZapMode() {
        val tab = activeTab ?: return
        if (tab.isHome) {
            onToast("Open a webpage first to zap elements")
            return
        }
        zapModeActive = !zapModeActive
        tab.webView.evaluateJavascript(
            if (zapModeActive) CosmeticFilter.ELEMENT_ZAPPER_ENABLE_JS else CosmeticFilter.ELEMENT_ZAPPER_DISABLE_JS,
            null
        )
        onToast(if (zapModeActive) "Element Zapper ON — tap any banner to erase" else "Element Zapper OFF")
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
            // Per-tab cookie jar: swap the jar before the page can make a request.
            TabIdentity.switchTo(tabs[index].id)
            val tab = tabs[index]
            if (tab.frozen) thawTab(tab)
            tab.webView.evaluateJavascript(
                "document.querySelectorAll('video,audio').forEach(function(m){m.muted=${if (tab.muted) "true" else "false"};});",
                null
            )
            refreshPageSnapshot()
            freezeIdleTabsLater()
        }
    }

    private companion object {
        const val MAX_LIVE_TABS = 4
    }

    /** Destroys background WebViews once more than MAX_LIVE_TABS are alive. */
    private fun freezeIdleTabsLater() {
        mainHandler.postDelayed({
            val activeId = activeTab?.id
            var liveCount = tabs.count { !it.frozen }
            for (t in tabs) {
                if (liveCount <= MAX_LIVE_TABS) break
                if (t.frozen || t.isHome) continue
                if (t.id == activeId || t.id == splitSecondaryTab?.id) continue
                if (!t.url.startsWith("http", true)) continue
                freezeTab(t)
                liveCount--
            }
        }, 500)
    }

    private fun freezeTab(tab: BrowserTabItem) {
        if (tab.frozen) return
        val url = tab.url
        if (url.isBlank() || url == UrlResolver.HOME_URL) return
        tab.frozenUrl = url
        tab.frozenTitle = tab.title
        tab.frozen = true
        val old = tab.webView
        runCatching { (old.parent as? ViewGroup)?.removeView(old) }
        runCatching { old.stopLoading() }
        runCatching { old.destroy() }
    }

    private fun thawTab(tab: BrowserTabItem) {
        val url = tab.frozenUrl ?: return
        tab.frozen = false
        tab.shieldScriptHandler = null
        tab.webView = WebView(context)
        attachWebView(tab)
        tab.isHome = false
        loadInputInTab(tab, url)
    }

    fun closeTab(index: Int) {
        if (index !in tabs.indices) return
        disableZapMode()
        val removed = tabs.removeAt(index)
        removed.destroy()
        TabIdentity.forget(removed.id)
        persistOpenTabs()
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
        isSearchOverlayOpen = false
        val tab = activeTab ?: createTab(switchTo = true)
        loadInputInTab(tab, rawInput)
    }

    fun loadInputInTab(tab: BrowserTabItem, rawInput: String) {
        val resolved = UrlResolver.resolveInput(rawInput, config.searchEngine, config.httpsOnly, config.sessionAllowedHttpHosts)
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
        tab.progress = 12
        tab.isHttps = targetUrl.startsWith("https://", true)
        tab.currentHost = AdBlockEngine.extractHost(targetUrl)
        val headers = AntiFingerprint.privacyHeaders(config.httpsOnly)
        if (tab.webView.isAttachedToWindow) {
            tab.deferredLoadUrl = null
            tab.webView.onResume()
            tab.webView.resumeTimers()
            tab.webView.loadUrl(targetUrl, headers)
        } else {
            // Defer loadUrl until the WebView is attached & laid out in BrowserView (prevents 0x0 black renders)
            tab.deferredLoadUrl = targetUrl
            tab.deferredLoadHeaders = headers
        }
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

    fun toggleAllowCurrentSite() {
        val host = activeTab?.currentHost ?: return
        if (adBlockEngine.isSiteAllowed(host)) {
            adBlockEngine.removeAllowedDomain(host)
            onToast("Shield re-enabled for $host")
        } else {
            adBlockEngine.allowDomain(host)
            onToast("Allowed $host in AdBlock")
        }
        bumpConfigRevision()
        reloadActiveTab()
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
            onToast("Removed from bookmarks")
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

    fun saveCustomBookmark(oldUrl: String?, title: String, url: String, pinnedToHome: Boolean): Boolean {
        val ok = bookmarkStore.upsert(oldUrl = oldUrl, title = title, rawUrl = url, pinnedToHome = pinnedToHome)
        if (ok) {
            reloadBookmarks()
            onToast(if (oldUrl == null) "Custom bookmark saved" else "Bookmark updated")
        } else {
            onToast("Enter a valid URL")
        }
        return ok
    }

    fun toggleBookmarkPin(url: String) {
        bookmarkStore.togglePin(url)
        reloadBookmarks()
    }

    fun clearAllBookmarks() {
        bookmarkStore.clearAll()
        reloadBookmarks()
        onToast("Bookmarks cleared")
    }

    private fun reloadBookmarks() {
        bookmarks.clear()
        bookmarks.addAll(bookmarkStore.getAll())
    }

    fun isUrlBookmarked(url: String): Boolean = bookmarks.any { it.url == url }

    fun clipActivePageToKnowledgeCard() {
        refreshPageSnapshot { snap ->
            if (snap.paragraphs.isEmpty()) {
                onToast("Open an article first to clip a Knowledge Card")
                return@refreshPageSnapshot
            }
            val sum = M1caAiEngine.summarizePage(snap)
            val card = KnowledgeCard(
                title = sum.title,
                url = UrlSanitizer.sanitize(sum.url).url,
                directAnswer = sum.analysis.directAnswer,
                bullets = sum.keyPoints.take(3)
            )
            knowledgeStore.saveCard(card)
            knowledgeCards.clear()
            knowledgeCards.addAll(knowledgeStore.getAll())
            onToast("Saved to Offline Knowledge Cards")
        }
    }

    fun removeKnowledgeCard(id: String) {
        knowledgeStore.remove(id)
        knowledgeCards.clear()
        knowledgeCards.addAll(knowledgeStore.getAll())
    }

    fun clearKnowledgeCards() {
        knowledgeStore.clearAll()
        knowledgeCards.clear()
        onToast("Knowledge Cards cleared")
    }

    fun toggleReaderSpeech() {
        if (isSpeakingReader) {
            stopReaderSpeech()
            return
        }
        val snap = activePageSnapshot
        if (snap == null || snap.paragraphs.isEmpty()) {
            onToast("No article text available to read aloud")
            return
        }
        val textToRead = (snap.title + ". " + snap.paragraphs.joinToString(" ")).take(3800)
        if (tts == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    tts?.language = Locale.getDefault()
                    tts?.speak(textToRead, TextToSpeech.QUEUE_FLUSH, null, "m1ca_reader")
                    mainHandler.post { isSpeakingReader = true }
                } else {
                    mainHandler.post { onToast("TTS engine unavailable on this device") }
                }
            }
        } else if (ttsReady) {
            tts?.speak(textToRead, TextToSpeech.QUEUE_FLUSH, null, "m1ca_reader")
            isSpeakingReader = true
        }
    }

    fun stopReaderSpeech() {
        runCatching { tts?.stop() }
        isSpeakingReader = false
    }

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
        tabs.forEach { applyTabSettings(it) }
        splitSecondaryTab?.let { applyTabSettings(it) }
        onAntiScreenshotToggle(config.antiScreenshot)
        configRevision++
        armIdleWipe()
        if (reloadActive) reloadActiveTab()
    }

    /** Re-arms (or disarms) the idle wipe timer from the current config. */
    fun armIdleWipe() {
        val minutes = config.idleWipeMinutes
        if (minutes <= 0) {
            SessionSandbox.disarmIdleWipe()
            return
        }
        val level = when (config.wipeLevel) {
            0 -> SessionSandbox.WipeLevel.LIGHT
            2 -> SessionSandbox.WipeLevel.DEEP
            else -> SessionSandbox.WipeLevel.STANDARD
        }
        SessionSandbox.armIdleWipe(context, minutes, level) {
            mainHandler.post { onToast("Idle wipe ran — session cleared") }
        }
    }

    /** Plain-text audit trail of this session's privacy decisions. */
    fun sessionAuditExport(): String = AuditLog.exportText()

    /** "blocked=N allowed=N upgraded=N" style summary for the stats surface. */
    fun sessionAuditSummary(): String = AuditLog.summary().entries.joinToString(", ") { "${it.key}=${it.value}" }

    // -----------------------------------------------------------------------
    // Trust surface — backend half of the six features (contract §4)
    // -----------------------------------------------------------------------

    /** Session receipt: audit log with its hash chain status in the header. */
    fun sessionReceipt(): String = AuditLog.exportText()

    fun auditChainVerified(): Boolean = AuditLog.verifyChain().valid

    /** Third-party map for the page in the active tab. */
    fun thirdPartySummaryForActiveTab(): ThirdPartyMap.Summary? =
        ThirdPartyMap.summaryFor(activeTab?.currentHost)

    /** Dry run: what would this page load, before opening it. Blocking fetch on a bg thread. */
    fun dryRunUrl(url: String, onResult: (PageDryRun.Report) -> Unit) {
        bgExecutor.execute {
            val report = PageDryRun.preview(url, config, adBlockEngine)
            mainHandler.post { onResult(report) }
        }
    }

    /** Arms tap-to-inspect on the active page and starts console capture. */
    fun activateInspectMode() {
        val tab = activeTab ?: return
        if (tab.isHome) {
            onToast("Open a webpage first to inspect elements")
            return
        }
        tab.webView.evaluateJavascript(PageInspector.elementPickerJs(), null)
        tab.webView.evaluateJavascript(PageInspector.CONSOLE_CAPTURE_JS, null)
        onToast("Inspect armed — tap an element")
    }

    fun stopInspectMode() {
        activeTab?.webView?.evaluateJavascript(PageInspector.DISABLE_PICKER_JS, null)
    }

    /** Reads (and clears) the last picked element as a JSON object string. */
    fun readInspectedElement(onResult: (String) -> Unit) {
        val wv = activeTab?.webView ?: return onResult("")
        wv.evaluateJavascript(PageInspector.READ_PICK_JS) { raw -> onResult(decodeJsStringPayload(raw)) }
    }

    /** Gate decisions for the active tab — rows for the network panel. */
    fun inspectNetworkRows(): List<AuditLog.Entry> = activeTab?.let { PageInspector.networkRows(it.id) } ?: emptyList()

    fun inspectNetworkSummary(): String = activeTab?.let { PageInspector.networkSummary(it.id) } ?: ""

    /** Console output captured since the page loaded, as a JSON array string. */
    fun inspectConsole(onResult: (String) -> Unit) {
        val wv = activeTab?.webView ?: return onResult("[]")
        wv.evaluateJavascript(PageInspector.READ_CONSOLE_JS) { raw -> onResult(decodeJsStringPayload(raw)) }
    }

    fun clearInspectConsole() {
        activeTab?.webView?.evaluateJavascript(PageInspector.CLEAR_CONSOLE_JS, null)
    }

    /** Evaluates an expression in the page for the console REPL. */
    fun runConsoleExpression(expression: String, onResult: (String) -> Unit) {
        val wv = activeTab?.webView ?: return onResult("")
        wv.evaluateJavascript(PageInspector.replJs(expression)) { raw -> onResult(decodeJsStringPayload(raw)) }
    }

    // -----------------------------------------------------------------------
    // Multimodal AI attachment (contract §6)
    // -----------------------------------------------------------------------

    /**
     * Sends a prompt with one attached file or image through the same BYOK
     * gate as sendAiChat. Runs on the background executor; result on main.
     */
    fun sendAiChatWithAttachment(
        prompt: String,
        mimeType: String,
        bytes: ByteArray,
        onResult: (String) -> Unit
    ) {
        val clean = prompt.trim().ifEmpty { "Describe this attachment." }
        bgExecutor.execute {
            val reply = M1caAiEngine.callProviderWithAttachment(clean, mimeType, bytes, null, config)
            mainHandler.post { onResult(reply.orEmpty()) }
        }
    }

    // -----------------------------------------------------------------------
    // DoH DNS tunnel (VpnService, DNS-only)
    // -----------------------------------------------------------------------

    /**
     * Null when the VPN consent is already granted; otherwise the Intent the
     * Activity must launch with a startActivityForResult launcher before
     * calling startDohDns().
     */
    fun dohDnsConsentIntent(): Intent? = runCatching { android.net.VpnService.prepare(context) }.getOrNull()

    fun startDohDns() {
        runCatching {
            context.startService(
                Intent(context, DohDnsService::class.java).setAction(DohDnsService.ACTION_START)
            )
        }
    }

    fun stopDohDns() {
        runCatching {
            context.startService(
                Intent(context, DohDnsService::class.java).setAction(DohDnsService.ACTION_STOP)
            )
        }
    }

    fun isDohDnsActive(): Boolean = DohDnsService.running

    // -----------------------------------------------------------------------
    // Video download offer + open-tab persistence
    // -----------------------------------------------------------------------

    data class VideoOffer(val url: String, val host: String, val title: String)

    /** Non-null while the UI should show its "Download video" popup. */
    var videoOffer by mutableStateOf<VideoOffer?>(null)
        private set

    private val offeredVideoUrls = java.util.Collections.synchronizedSet(HashSet<String>())

    private fun offerVideo(url: String, tab: BrowserTabItem) {
        if (url.isBlank() || videoOffer != null) return
        if (!offeredVideoUrls.add(url)) return
        if (offeredVideoUrls.size > 60) offeredVideoUrls.clear()
        videoOffer = VideoOffer(url = url, host = tab.currentHost.orEmpty(), title = tab.title)
    }

    private fun offerVideosFromJson(json: String, tab: BrowserTabItem) {
        if (json.isBlank()) return
        val arr = runCatching { org.json.JSONArray(json) }.getOrNull() ?: return
        for (i in 0 until arr.length()) {
            val url = arr.optString(i)
            if (url.isNotBlank()) {
                offerVideo(url, tab)
                if (videoOffer != null) return
            }
        }
    }

    /** User tapped the popup: queue the URL through the normal download gate. */
    fun acceptVideoOffer() {
        val offer = videoOffer ?: return
        videoOffer = null
        turboDownloader.enqueue(rawUrl = offer.url, userAgent = AntiFingerprint.GENERIC_MOBILE_UA)
    }

    fun dismissVideoOffer() {
        videoOffer = null
    }

    /** Saves open tabs (not the home tab) so they come back after leaving the app. */
    fun persistOpenTabs() {
        runCatching {
            val arr = org.json.JSONArray()
            var active = 0
            var index = 0
            for (t in tabs) {
                if (!t.isHome && t.url.isNotBlank() && t.url != UrlResolver.HOME_URL) {
                    arr.put(
                        org.json.JSONObject()
                            .put("url", t.url)
                            .put("title", t.title)
                            .put("space", t.space.name)
                    )
                    if (index == activeTabIndex) active = arr.length() - 1
                }
                index++
            }
            val root = org.json.JSONObject().put("active", active).put("tabs", arr)
            config.openTabsJson = root.toString()
        }
    }

    /** Recreates the previous session's tabs. Returns false when nothing was saved. */
    private fun restoreOpenTabs(): Boolean {
        val raw = config.openTabsJson
        if (raw.isBlank()) return false
        val root = runCatching { org.json.JSONObject(raw) }.getOrNull() ?: return false
        val arr = root.optJSONArray("tabs") ?: return false
        if (arr.length() == 0) return false
        val wanted = root.optInt("active", 0)
        var count = 0
        for (i in 0 until arr.length().coerceAtMost(12)) {
            val o = arr.optJSONObject(i) ?: continue
            val url = o.optString("url")
            if (url.isBlank()) continue
            val space = runCatching { TabSpace.valueOf(o.optString("space", "FOCUS")) }
                .getOrDefault(TabSpace.FOCUS)
            createTab(initialUrl = url, space = space, switchTo = count == wanted)
            count++
        }
        if (count == 0) return false
        if (activeTabIndex == -1) activeTabIndex = 0
        return true
    }

    // -----------------------------------------------------------------------
    // Per-site permissions (camera / microphone / location)
    // -----------------------------------------------------------------------

    data class PermissionPrompt(
        val host: String,
        val resource: SitePermissions.Resource,
        val webResources: List<String>
    )

    /** Non-null while the UI should show the "allow this site?" dialog. */
    var permissionPrompt by mutableStateOf<PermissionPrompt?>(null)
        private set

    private var pendingPermissionRequest: PermissionRequest? = null
    private var pendingGeoCallback: GeolocationPermissions.Callback? = null
    private var pendingGeoOrigin: String? = null

    /** UI answered the prompt. Call after requesting the matching Android runtime permission. */
    fun answerPermissionPrompt(allow: Boolean, remember: Boolean = true) {
        val prompt = permissionPrompt ?: return
        val request = pendingPermissionRequest
        val geo = pendingGeoCallback
        val geoOrigin = pendingGeoOrigin
        if (remember) {
            SitePermissions.set(
                context, prompt.host, prompt.resource,
                if (allow) SitePermissions.State.ALLOW else SitePermissions.State.DENY
            )
        }
        pendingPermissionRequest = null
        pendingGeoCallback = null
        pendingGeoOrigin = null
        permissionPrompt = null
        if (request != null) {
            if (allow) runCatching { request.grant(prompt.webResources.toTypedArray()) }
            else runCatching { request.deny() }
        }
        if (geo != null) geo.invoke(geoOrigin ?: "", allow, remember)
    }

    fun allowPermissionPrompt(remember: Boolean = true) = answerPermissionPrompt(true, remember)
    fun denyPermissionPrompt(remember: Boolean = true) = answerPermissionPrompt(false, remember)

    fun sitePermission(host: String, resource: SitePermissions.Resource): SitePermissions.State =
        SitePermissions.state(context, host.lowercase().removePrefix("www."), resource)

    fun setSitePermission(host: String, resource: SitePermissions.Resource, allow: Boolean) =
        SitePermissions.set(
            context, host.lowercase().removePrefix("www."), resource,
            if (allow) SitePermissions.State.ALLOW else SitePermissions.State.DENY
        )

    fun resetSitePermissions(host: String) =
        SitePermissions.clearHost(context, host.lowercase().removePrefix("www."))

    // -----------------------------------------------------------------------
    // Saved logins: encrypted store + in-page fill + capture on submit
    // -----------------------------------------------------------------------

    /** Credentials for the current host when the page shows a password field. */
    var loginSuggestions by mutableStateOf<List<CredentialStore.Credential>>(emptyList())
        private set

    data class PendingLogin(val host: String, val username: String, val password: String)

    /** Non-null when a login was submitted and is not saved yet — UI asks to save. */
    var pendingSaveLogin by mutableStateOf<PendingLogin?>(null)
        private set

    private var loginPollRunnable: Runnable? = null

    private fun startLoginCapturePolling(tab: BrowserTabItem) {
        stopLoginCapturePolling()
        val r = object : Runnable {
            override fun run() {
                val wv = tabs.firstOrNull { it.id == tab.id && !it.frozen }?.webView ?: return
                wv.evaluateJavascript(LoginFormJs.READ_CAPTURE_JS) { raw ->
                    val json = decodeJsStringPayload(raw)
                    if (json.contains("password")) {
                        val o = runCatching { org.json.JSONObject(json) }.getOrNull()
                        if (o != null) {
                            val host = SitePermissions.hostOf(o.optString("host"))
                            val user = o.optString("username")
                            val pass = o.optString("password")
                            val known = CredentialStore.listFor(context, host)
                                .any { it.username == user && it.password == pass }
                            if (host.isNotEmpty() && pass.isNotEmpty() && !known) {
                                pendingSaveLogin = PendingLogin(host, user, pass)
                            }
                            wv.evaluateJavascript(LoginFormJs.CLEAR_CAPTURE_JS, null)
                        }
                    }
                }
                mainHandler.postDelayed(this, 2_000)
            }
        }
        loginPollRunnable = r
        mainHandler.postDelayed(r, 1_500)
    }

    private fun stopLoginCapturePolling() {
        loginPollRunnable?.let { mainHandler.removeCallbacks(it) }
        loginPollRunnable = null
    }

    /** Fills the page's login form with a stored credential. */
    fun fillSavedLogin(credential: CredentialStore.Credential) {
        val wv = activeTab?.webView ?: return
        wv.evaluateJavascript(LoginFormJs.fillJs(credential.username, credential.password), null)
        loginSuggestions = emptyList()
    }

    /** UI answered "save this login?" */
    fun savePendingLogin(save: Boolean) {
        val p = pendingSaveLogin ?: return
        pendingSaveLogin = null
        if (save) CredentialStore.save(context, p.host, p.username, p.password)
    }

    fun deleteSavedLogin(host: String, username: String) {
        CredentialStore.remove(context, host.lowercase().removePrefix("www."), username)
        loginSuggestions = CredentialStore.listFor(context, activeTab?.currentHost.orEmpty())
    }

    fun savedLoginsFor(host: String): List<CredentialStore.Credential> =
        CredentialStore.listFor(context, host)

    /** System settings screen where the user picks m1ca as the autofill service. */
    fun autofillSettingsIntent(): Intent =
        Intent(android.provider.Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE)
            .setData(Uri.parse("package:${context.packageName}"))

    // -----------------------------------------------------------------------
    // DevTools-grade inspect (CDP over the WebView devtools socket)
    // -----------------------------------------------------------------------

    /** Opens the CDP channel. Call when the inspect surface becomes visible. */
    fun enableDevTools(): Boolean = DevToolsBridge.enable()

    /** Closes the channel and turns debugging off again. Call when the panel closes. */
    fun disableDevTools() = DevToolsBridge.disable()

    fun devToolsDomTree(maxDepth: Int = 4): String? = DevToolsBridge.domTree(maxDepth)

    fun devToolsComputedStyle(nodeId: Int): String? = DevToolsBridge.computedStyle(nodeId)

    fun devToolsEvaluate(expression: String): String? = DevToolsBridge.evaluate(expression)

    fun devToolsNetworkCookies(): String? = DevToolsBridge.networkCookies()

    /** evaluateJavascript hands back a JSON-encoded string literal; unwrap it. */
    private fun decodeJsStringPayload(raw: String?): String {
        if (raw.isNullOrEmpty() || raw == "null") return ""
        return runCatching {
            val value = org.json.JSONTokener(raw).nextValue()
            when (value) {
                is String -> value
                else -> value?.toString().orEmpty()
            }
        }.getOrDefault(raw)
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
        val lower = clean.lowercase(Locale.ROOT)
        val wantsTheme = listOf("buat tema", "bikin tema", "ubah tema", "ganti tema", "create theme", "make a theme", "design a theme", "generate theme").any { lower.contains(it) }
        if (wantsTheme) {
            generateAndApplyAiTheme(clean) { theme ->
                chatMessages.add(
                    AiChatMessage(
                        text = "Tema \"${theme.name}\" sudah dibuat dan langsung diterapkan!\nCanvas: ${theme.canvasHex} • Accent: ${theme.accentHex} • Font: ${theme.fontStyle}\nKamu bisa kelola atau reset kapan saja di AI Theme Studio.",
                        isUser = false,
                        meta = "m1ca Theme Architect"
                    )
                )
                isAiThinking = false
            }
            return
        }

        refreshPageSnapshot { snap ->
            bgExecutor.execute {
                val byokReply = M1caAiEngine.callOptionalByokApi(clean, snap, config)
                val provider = AiProvider.fromName(config.aiProvider)
                val replyMsg = if (byokReply != null) {
                    AiChatMessage(text = byokReply, isUser = false, meta = "${provider.displayName} (${config.aiModelName})")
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
                text = "Chat cleared. Ask anything about your active page, clickbait check, or run an Agent task.",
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
                agentTasks.add(0, AgentTaskRecord(taskId, clean, listOf("Initialized dual isolated WebViews", "Applied Rust Shield to both panes"), "Split-View ready.", AgentTaskStatus.COMPLETED))
                onOpenSplit()
            }
            lower.contains("x-ray") || lower.contains("xray") || lower.contains("audit") -> {
                refreshPageSnapshot { snap ->
                    agentTasks.add(0, AgentTaskRecord(taskId, clean, listOf("Scanned ${snap.scriptCount} scripts & ${snap.iframeCount} iframes", "Intercepted ${activeTab?.blockedCount ?: 0} trackers"), "X-Ray complete for ${snap.title}.", AgentTaskStatus.COMPLETED, snap.url))
                    onOpenXRay()
                }
            }
            lower.contains("clip") || lower.contains("knowledge") -> {
                clipActivePageToKnowledgeCard()
                agentTasks.add(0, AgentTaskRecord(taskId, clean, listOf("Extracted Rust direct answer", "Saved offline Knowledge Card"), "Clipped active article.", AgentTaskStatus.COMPLETED, activeTab?.url))
            }
            lower.contains("shred") || lower.contains("burn") || lower.contains("hapus sesi") -> {
                shredSession()
                agentTasks.add(0, AgentTaskRecord(taskId, clean, listOf("Destroyed active tabs", "Shredded cookies & caches", "Rotated anti-fingerprint seed"), "Complete ephemeral wipe done.", AgentTaskStatus.COMPLETED))
            }
            lower.contains("ringkas") || lower.contains("summar") || lower.contains("clickbait") -> {
                refreshPageSnapshot { snap ->
                    val sum = M1caAiEngine.summarizePage(snap)
                    agentTasks.add(0, AgentTaskRecord(taskId, clean, listOf("Analyzed clickbait score (${sum.analysis.clickbaitScore}/100)", "Measured ${sum.analysis.signalPercent}% signal", "Extracted Rust takeaways"), sum.analysis.directAnswer, AgentTaskStatus.COMPLETED, snap.url))
                    onOpenSummary()
                }
            }
            lower.contains("reader") || lower.contains("baca") -> {
                refreshPageSnapshot { snap ->
                    agentTasks.add(0, AgentTaskRecord(taskId, clean, listOf("Extracted clean article body", "Prepared Bionic + TTS Reader Mode"), "Opened ${snap.title} in Reader Mode.", AgentTaskStatus.COMPLETED, snap.url))
                    onOpenReader()
                }
            }
            else -> {
                val query = clean.removePrefix("open ").removePrefix("buka ").removePrefix("search ").removePrefix("cari ").trim()
                val targetUrl = UrlResolver.resolveInput(query, config.searchEngine, config.httpsOnly, config.sessionAllowedHttpHosts)
                loadInputInActiveTab(targetUrl)
                agentTasks.add(0, AgentTaskRecord(taskId, clean, listOf("Resolved via ${config.searchEngine.displayName}", "Sanitized URL trackers & enforced HTTPS"), "Loaded $targetUrl", AgentTaskStatus.COMPLETED, targetUrl))
                onOpenExplore()
            }
        }
    }

    fun runResearch(topic: String) {
        val clean = topic.trim()
        if (clean.isEmpty()) return
        val brief = M1caAiEngine.buildResearchBrief(clean, config.searchEngine)
        currentResearchBrief = brief
        agentTasks.add(0, AgentTaskRecord(goal = "Research: $clean", steps = listOf("Prepared ${brief.sources.size} engines (incl. Google & Brave)"), summary = brief.overview, status = AgentTaskStatus.COMPLETED, targetUrl = brief.sources.firstOrNull()?.url))
    }

    fun clearAgentTasks() = agentTasks.clear()

    fun shredSession() {
        stopReaderSpeech()
        exitFullscreenVideo()
        disableZapMode()
        closeFindInPage()
        val allViews = tabs.map { it.webView } + listOfNotNull(splitSecondaryTab?.webView)
        SessionSandbox.wipeDeep(context, allViews)
        config.clearSessionOverrides()
        sessionAdsBlocked = 0
        sessionParamsStripped = 0
        sessionHttpsUpgrades = 0
        adBlockEngine.resetSessionCounters()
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
        turboDownloader.shutdown()
        stopReaderSpeech()
        runCatching { tts?.shutdown() }
        tts = null
        exitFullscreenVideo()
        // Keep cookies and the open tabs: leaving the app must not log the user out.
        // A wipe here is explicit only (shredSession or autoWipeOnBackground).
        persistOpenTabs()
        config.clearSessionOverrides()
        tabs.forEach { it.destroy() }
        tabs.clear()
        splitSecondaryTab?.destroy()
        splitSecondaryTab = null
        activeTabIndex = -1
    }

    private fun handleDownload(url: String, ua: String?, disp: String?, mime: String?, len: Long) {
        turboDownloader.enqueue(
            rawUrl = url,
            userAgent = ua,
            contentDisposition = disp,
            mimeType = mime,
            expectedLength = len
        )
    }

    private fun createWebViewClient(tab: BrowserTabItem): WebViewClient = object : WebViewClient() {

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val uri = request.url ?: return null
            val rawUrl = uri.toString()
            val kind = if (request.isForMainFrame) {
                RequestGate.RequestKind.MAIN_FRAME
            } else {
                RequestGate.RequestKind.SUBRESOURCE
            }

            // One decision point for every network request the WebView issues.
            val decision = RequestGate.decide(
                url = rawUrl,
                kind = kind,
                config = config,
                adBlockEngine = adBlockEngine,
                pageHost = tab.currentHost
            )
            AuditLog.recordGateDecision(
                host = uri.host.orEmpty(),
                kind = kind,
                decision = decision,
                rule = if (decision is RequestGate.Decision.Block &&
                    decision.reason == RequestGate.Reason.BLOCKED_BY_LIST
                ) adBlockEngine.ruleFor(uri.host.orEmpty()) else "",
                tabId = tab.id
            )
            ThirdPartyMap.record(
                pageHost = tab.currentHost,
                requestHost = uri.host.orEmpty(),
                wasBlocked = decision is RequestGate.Decision.Block
            )
            if (request.isForMainFrame) TabIdentity.noteHost(tab.id, uri.host.orEmpty())
            if (!request.isForMainFrame && VideoDetector.looksLikeMedia(rawUrl)) offerVideo(rawUrl, tab)

            return when (decision) {
                is RequestGate.Decision.Allow -> super.shouldInterceptRequest(view, request)
                is RequestGate.Decision.Upgrade -> {
                    sessionHttpsUpgrades++
                    tab.pendingHttpFallbackUrl = rawUrl
                    mainHandler.post { view.loadUrl(decision.url, decision.headers) }
                    RequestGate.blockedResponse(RequestGate.Reason.CLEARTEXT_UPGRADED, "")
                }
                is RequestGate.Decision.Block -> {
                    if (decision.reason == RequestGate.Reason.BLOCKED_BY_LIST) {
                        mainHandler.post {
                            tab.blockedCount++
                            sessionAdsBlocked++
                            val reqHost = uri.host?.lowercase(Locale.ROOT).orEmpty()
                            if (reqHost.isNotEmpty() && reqHost !in tab.blockedHosts && tab.blockedHosts.size < 40) {
                                tab.blockedHosts.add(reqHost)
                            }
                        }
                    }
                    RequestGate.blockedResponse(decision.reason, decision.detail)
                }
                is RequestGate.Decision.NeedsConsent -> {
                    // Main-frame cleartext: show the warning page the controller already builds.
                    tab.pendingHttpFallbackUrl = decision.targetUrl
                    RequestGate.blockedResponse(RequestGate.Reason.CLEARTEXT_BLOCKED, decision.host)
                }
            }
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

            if (lower.startsWith("m1ca-retry://")) {
                val retryUrl = "https://" + rawUrl.substring("m1ca-retry://".length)
                view.loadUrl(retryUrl, AntiFingerprint.privacyHeaders(config.httpsOnly))
                return true
            }

            if (lower.startsWith("m1ca-tls-ok://")) {
                val target = "https://" + rawUrl.substring("m1ca-tls-ok://".length)
                AdBlockEngine.extractHost(target)?.let { config.sessionAllowedTlsHosts.add(it) }
                view.loadUrl(target, AntiFingerprint.privacyHeaders(config.httpsOnly))
                return true
            }

            if (lower.startsWith("m1ca-back://")) {
                if (view.canGoBack()) view.goBack()
                return true
            }

            if (lower.startsWith("m1ca-google://")) {
                val q = rawUrl.substring("m1ca-google://".length)
                view.loadUrl(SearchEngine.GOOGLE.buildSearchUrl(q), AntiFingerprint.privacyHeaders(config.httpsOnly))
                return true
            }

            // Smart External App Confirmation (instead of silent dead block!)
            if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
                if (lower.startsWith("javascript:") || lower.startsWith("file:") || lower.startsWith("content:")) {
                    return true
                }
                mainHandler.post { pendingExternalUri = rawUrl }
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

            // CRITICAL: Only intercept if we actually rewrote the URL; otherwise return false
            // so Chromium WebView natively handles Google/DuckDuckGo redirects without black screens!
            if (targetUrl != rawUrl && targetUrl != view.url) {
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
                    val js = AntiFingerprint.buildShieldScript(
                        config.antiFingerprint,
                        config.blockPopups,
                        TabIdentity.saltFor(tab.id)
                    )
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

                if (config.javaScriptEnabled) {
                    if (config.adBlockEnabled && config.cosmeticFilterEnabled) {
                        view.evaluateJavascript(
                            CosmeticFilter.injectionJsForHost(tab.currentHost, adBlockEngine.cosmeticRulesBlob()),
                            null
                        )
                    }
                    // Click-triggered ads: popups, popunders, target=_blank buttons,
                    // overlays injected after load. Cosmetic CSS only catches what
                    // exists at render time; this catches the rest.
                    if (config.blockPopups) {
                        view.evaluateJavascript(PopupShield.buildJs(true, tab.currentHost), null)
                    }
                    // YouTube in-stream ads are served from the same origin as the
                    // video; the ad decision lives in the player response, so it has
                    // to be stripped in-page. Other streamers get skip + manifest
                    // filtering. Empty string for a host that is neither.
                    val streamJs = StreamAdShield.buildJs(tab.currentHost)
                    if (streamJs.isNotEmpty()) view.evaluateJavascript(streamJs, null)
                    // Media detection: scan the DOM and read back what the player
                    // exposed, so the UI can offer "Download video".
                    view.evaluateJavascript(VideoDetector.scanJs(), null)
                    view.evaluateJavascript(VideoDetector.READ_FOUND_JS) { raw ->
                        offerVideosFromJson(decodeJsStringPayload(raw), tab)
                    }
                    // Saved-login affordance: only look for credentials when the page
                    // actually has a password field, and hook submit to capture new ones.
                    view.evaluateJavascript(LoginFormJs.CAPTURE_SUBMIT_JS, null)
                    view.evaluateJavascript(LoginFormJs.DETECT_JS) { raw ->
                        val json = decodeJsStringPayload(raw)
                        val hasPassword = runCatching { org.json.JSONObject(json) }
                            .getOrNull()?.optBoolean("hasPassword") == true
                        loginSuggestions = if (hasPassword) {
                            CredentialStore.listFor(context, tab.currentHost.orEmpty())
                        } else emptyList()
                    }
                    startLoginCapturePolling(tab)
                    // User-owned per-site CSS/JS (Boosts), applied last so they win.
                    val boostJs = boostStore.buildInjection(tab.currentHost)
                    if (boostJs.isNotEmpty()) view.evaluateJavascript(boostJs, null)
                    if (config.smartWebDarkMode) {
                        view.evaluateJavascript(CosmeticFilter.SMART_DARK_ENABLE_JS, null)
                    }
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
            val failedUrl = request.url?.toString().orEmpty()
            val reason = error.description?.toString()?.ifBlank { "Connection failed" } ?: "Connection failed"
            val fallback = tab.pendingHttpFallbackUrl
            if (config.httpsOnly && fallback != null) {
                tab.pendingHttpFallbackUrl = null
                view.loadDataWithBaseURL(UrlResolver.HOME_URL, buildHttpsWarningHtml(fallback, reason), "text/html", "UTF-8", null)
                return
            }
            if (failedUrl.startsWith("http://", true) || failedUrl.startsWith("https://", true)) {
                val failedHost = AdBlockEngine.extractHost(failedUrl).orEmpty()
                view.loadDataWithBaseURL(UrlResolver.HOME_URL, buildNetworkErrorHtml(failedUrl, reason), "text/html", "UTF-8", null)
                // ERR_CONNECTION_CLOSED on a blocked domain is usually DNS hijack, not a dead
                // server. Probe with DoH; when the answers disagree, say so instead of leaving
                // the generic "site unavailable" page.
                if (failedHost.isNotEmpty()) {
                    bgExecutor.execute {
                        val verdict = DnsProbe.probe(failedHost)
                        if (verdict.hijacked) {
                            mainHandler.post {
                                view.loadDataWithBaseURL(
                                    UrlResolver.HOME_URL,
                                    buildDnsBlockedHtml(failedHost, verdict.systemIps, verdict.dohIps),
                                    "text/html", "UTF-8", null
                                )
                            }
                        }
                    }
                }
                return
            }
            super.onReceivedError(view, request, error)
        }

        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            val failedUrl = error.url ?: tab.url
            val host = AdBlockEngine.extractHost(failedUrl).orEmpty()

            // Proceed only when the user accepted the risk for this host in this session.
            if (host.isNotEmpty() && host in config.sessionAllowedTlsHosts) {
                handler.proceed()
                return
            }

            // A broken subresource must not replace the page with an interstitial.
            val tabHost = AdBlockEngine.extractHost(tab.url).orEmpty()
            if (host.isNotEmpty() && tabHost.isNotEmpty() && host != tabHost) {
                handler.cancel()
                return
            }

            handler.cancel()
            mainHandler.post {
                val fallback = tab.pendingHttpFallbackUrl
                val label = sslErrorLabel(error.primaryError)
                if (config.httpsOnly && fallback != null) {
                    tab.pendingHttpFallbackUrl = null
                    view.loadDataWithBaseURL(UrlResolver.HOME_URL, buildHttpsWarningHtml(fallback, label), "text/html", "UTF-8", null)
                } else {
                    view.loadDataWithBaseURL(UrlResolver.HOME_URL, buildTlsWarningHtml(failedUrl, host, label), "text/html", "UTF-8", null)
                }
            }
        }
    }

    private fun sslErrorLabel(code: Int): String = when (code) {
        SslError.SSL_EXPIRED -> "expired certificate"
        SslError.SSL_NOTYETVALID -> "certificate not yet valid"
        SslError.SSL_IDMISMATCH -> "certificate does not match this hostname"
        SslError.SSL_UNTRUSTED -> "issuer is not trusted"
        SslError.SSL_DATE_INVALID -> "certificate dates are invalid"
        SslError.SSL_INVALID -> "malformed certificate"
        else -> "TLS handshake failed"
    }

    /**
     * TLS interstitial. Browsers show this page with a "proceed anyway" path;
     * without it a site whose certificate is wrong-name or expired is a dead end
     * with only a toast. Proceeding is per session and per host.
     */
    private fun buildTlsWarningHtml(failedUrl: String, host: String, label: String): String {
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val safeUrl = esc(failedUrl)
        val safeHost = esc(host)
        val safeLabel = esc(label)
        val proceedHref = "m1ca-tls-ok://" + failedUrl.removePrefix("https://").removePrefix("http://")
        val dark = config.appDarkMode
        val bg = if (dark) "#000000" else "#F2F2F7"
        val fg = if (dark) "#FFFFFF" else "#111111"
        val sub = if (dark) "#8E8E93" else "#6E6E73"
        val cardBg = if (dark) "#1C1C1E" else "#FFFFFF"
        val urlBg = if (dark) "#2C2C2E" else "#F2F2F7"
        val accent = if (dark) "#0A84FF" else "#007AFF"
        return """
            <!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <style>
              body{background:$bg;color:$fg;font-family:-apple-system,Roboto,sans-serif;padding:28px 18px;min-height:100vh;}
              .card{max-width:420px;margin:24px auto;background:$cardBg;border:1px solid rgba(128,128,128,0.18);border-radius:18px;padding:22px;}
              .pill{display:inline-block;padding:4px 10px;border-radius:999px;background:rgba(255,59,48,0.14);color:#FF3B30;font-size:11px;font-weight:700;margin-bottom:12px;}
              h2{font-size:18px;margin:0 0 10px;} p{font-size:13px;color:$sub;line-height:1.55;}
              .url{background:$urlBg;border-radius:10px;padding:10px;font-family:monospace;font-size:12px;color:$accent;word-break:break-all;margin:14px 0;}
              a.btn{display:block;text-align:center;text-decoration:none;padding:13px;border-radius:999px;font-weight:600;font-size:13px;margin-top:10px;background:$accent;color:#FFFFFF;}
              a.ghost{display:block;text-align:center;text-decoration:none;padding:13px;border-radius:999px;font-weight:600;font-size:13px;margin-top:10px;background:$urlBg;color:$fg;}
            </style></head><body>
              <div class="card">
                <div class="pill">NOT SECURE</div>
                <h2>Certificate problem on $safeHost</h2>
                <p>$safeLabel. m1ca did not open this page because the connection could not be verified.</p>
                <div class="url">$safeUrl</div>
                <a class="btn" href="$proceedHref">Continue anyway (this session only)</a>
                <a class="ghost" href="m1ca-back://">Go back</a>
              </div>
            </body></html>
        """.trimIndent()
    }

    private fun buildDnsBlockedHtml(host: String, systemIps: List<String>, dohIps: List<String>): String {
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val safeHost = esc(host)
        val sys = esc(systemIps.joinToString(", ").ifEmpty { "—" })
        val real = esc(dohIps.joinToString(", ").ifEmpty { "—" })
        val retryHref = "m1ca-retry://$safeHost/"
        val dark = config.appDarkMode
        val bg = if (dark) "#000000" else "#F2F2F7"
        val fg = if (dark) "#FFFFFF" else "#111111"
        val sub = if (dark) "#8E8E93" else "#6E6E73"
        val cardBg = if (dark) "#1C1C1E" else "#FFFFFF"
        val urlBg = if (dark) "#2C2C2E" else "#F2F2F7"
        val accent = if (dark) "#0A84FF" else "#007AFF"
        return """
            <!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <style>
              body{background:$bg;color:$fg;font-family:-apple-system,Roboto,sans-serif;padding:28px 18px;min-height:100vh;}
              .card{max-width:420px;margin:24px auto;background:$cardBg;border:1px solid rgba(128,128,128,0.18);border-radius:18px;padding:22px;}
              .pill{display:inline-block;padding:4px 10px;border-radius:999px;background:rgba(255,149,0,0.16);color:#FF9500;font-size:11px;font-weight:700;margin-bottom:12px;}
              h2{font-size:18px;margin:0 0 10px;} p{font-size:13px;color:$sub;line-height:1.55;}
              .url{background:$urlBg;border-radius:10px;padding:10px;font-family:monospace;font-size:12px;color:$accent;word-break:break-all;margin:14px 0;}
              code{background:$urlBg;border-radius:6px;padding:1px 5px;color:$fg;}
              a.btn{display:block;text-align:center;text-decoration:none;padding:13px;border-radius:999px;font-weight:600;font-size:13px;margin-top:10px;background:$accent;color:#FFFFFF;}
            </style></head><body>
              <div class="card">
                <div class="pill">DNS INTERCEPTED</div>
                <h2>$safeHost resolves to the wrong address</h2>
                <p>Your network's DNS handed back a blockpage instead of the real server, so the connection closed before TLS could start.</p>
                <div class="url">system DNS → $sys
DoH → $real</div>
                <p>Fix: Settings → Network &amp; internet → Private DNS → hostname <code>dns.google</code> (or <code>one.one.one.one</code>), then try again.</p>
                <a class="btn" href="$retryHref">Try again</a>
              </div>
            </body></html>
        """.trimIndent()
    }

    private fun createWebChromeClient(tab: BrowserTabItem): WebChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            tab.progress = newProgress
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
            if (!tab.isHome && !title.isNullOrBlank()) tab.title = title
        }

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
            if (view == null) {
                callback?.onCustomViewHidden()
                return
            }
            if (fullscreenVideoView != null) {
                callback?.onCustomViewHidden()
                return
            }
            fullscreenVideoView = view
            fullscreenCustomCallback = callback
            onFullscreenChanged(true)
        }

        override fun onHideCustomView() {
            exitFullscreenVideo()
        }

        override fun onShowFileChooser(
            webView: WebView?,
            filePathCallback: ValueCallback<Array<Uri>>?,
            fileChooserParams: FileChooserParams?
        ): Boolean {
            if (filePathCallback == null) return false
            return onRequestFileChooser(filePathCallback, fileChooserParams)
        }

        override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
            val cb = callback ?: return
            val host = SitePermissions.hostOf(origin)
            if (host.isEmpty()) {
                cb.invoke(origin, false, false)
                return
            }
            when (SitePermissions.state(context, host, SitePermissions.Resource.LOCATION)) {
                SitePermissions.State.ALLOW -> cb.invoke(origin, true, false)
                SitePermissions.State.DENY -> cb.invoke(origin, false, false)
                SitePermissions.State.ASK -> {
                    pendingGeoCallback = cb
                    pendingGeoOrigin = origin
                    permissionPrompt = PermissionPrompt(host, SitePermissions.Resource.LOCATION, emptyList())
                }
            }
        }

        override fun onPermissionRequest(request: PermissionRequest?) {
            val req = request ?: return
            val host = SitePermissions.hostOf(req.origin?.toString())
            val resources = req.resources?.toList().orEmpty()
            val mapped = resources.mapNotNull { SitePermissions.resourceFor(it) }
            if (host.isEmpty() || mapped.isEmpty()) {
                runCatching { req.deny() }
                return
            }
            val res = mapped.first()
            when (SitePermissions.state(context, host, res)) {
                SitePermissions.State.ALLOW -> runCatching { req.grant(resources.toTypedArray()) }
                SitePermissions.State.DENY -> runCatching { req.deny() }
                SitePermissions.State.ASK -> {
                    pendingPermissionRequest = req
                    permissionPrompt = PermissionPrompt(host, res, resources)
                }
            }
        }
    }

    private fun buildHttpsWarningHtml(httpUrl: String, reason: String): String {
        val safeUrl = httpUrl.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val safeReason = reason.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val allowHref = "m1ca-allow-http://" + httpUrl.removePrefix("http://").removePrefix("HTTP://")
        val dark = config.appDarkMode
        val bg = if (dark) "#000000" else "#F2F2F7"
        val fg = if (dark) "#FFFFFF" else "#111111"
        val sub = if (dark) "#8E8E93" else "#6E6E73"
        val cardBg = if (dark) "#1C1C1E" else "#FFFFFF"
        val urlBg = if (dark) "#2C2C2E" else "#F2F2F7"
        val urlFg = if (dark) "#0A84FF" else "#007AFF"
        return """
            <!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <style>
              body{background:$bg;color:$fg;font-family:-apple-system,Roboto,sans-serif;padding:28px 18px;min-height:100vh;}
              .card{max-width:420px;margin:24px auto;background:$cardBg;border:1px solid rgba(128,128,128,0.18);border-radius:18px;padding:22px;}
              .pill{display:inline-block;padding:4px 10px;border-radius:999px;background:rgba(255,59,48,0.14);color:#FF3B30;font-size:11px;font-weight:700;margin-bottom:12px;}
              h2{font-size:18px;margin:0 0 10px;} p{font-size:13px;color:$sub;line-height:1.55;}
              .url{background:$urlBg;border-radius:10px;padding:10px;font-family:monospace;font-size:12px;color:$urlFg;word-break:break-all;margin:14px 0;}
              a.btn{display:block;text-align:center;text-decoration:none;padding:13px;border-radius:999px;font-weight:600;font-size:13px;margin-top:10px;background:$urlFg;color:#FFFFFF;}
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

    private fun buildNetworkErrorHtml(failedUrl: String, reason: String): String {
        val host = AdBlockEngine.extractHost(failedUrl).orEmpty()
        val isDdg = host.contains("duckduckgo.com", true)
        val safeUrl = failedUrl.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val safeReason = reason.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val retryHref = "m1ca-retry://" + failedUrl.removePrefix("https://").removePrefix("http://")
        val dark = config.appDarkMode
        val bg = if (dark) "#000000" else "#F2F2F7"
        val fg = if (dark) "#FFFFFF" else "#111111"
        val sub = if (dark) "#8E8E93" else "#6E6E73"
        val cardBg = if (dark) "#1C1C1E" else "#FFFFFF"
        val urlBg = if (dark) "#2C2C2E" else "#F2F2F7"
        val urlFg = if (dark) "#0A84FF" else "#007AFF"
        val secBg = if (dark) "#2C2C2E" else "#E5E5EA"
        val ddgTip = if (isDdg) {
            "<p style=\"color:$urlFg;margin-top:8px;\">Catatan: DuckDuckGo sering diblokir DNS operator/ISP di Indonesia. Aktifkan Private DNS (<b>one.one.one.one</b> / <b>dns.quad9.net</b>) di Pengaturan Android, atau gunakan Google / Brave Search di bawah.</p>"
        } else ""
        return """
            <!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <style>
              body{background:$bg;color:$fg;font-family:-apple-system,Roboto,sans-serif;padding:28px 18px;min-height:100vh;}
              .card{max-width:420px;margin:28px auto;background:$cardBg;border:1px solid rgba(128,128,128,0.18);border-radius:18px;padding:22px;}
              .pill{display:inline-block;padding:4px 10px;border-radius:999px;background:rgba(0,122,255,0.14);color:$urlFg;font-size:11px;font-weight:700;margin-bottom:12px;}
              h2{font-size:18px;margin:0 0 8px;} p{font-size:13px;color:$sub;line-height:1.55;}
              .url{background:$urlBg;border-radius:10px;padding:10px;font-family:monospace;font-size:12px;color:$urlFg;word-break:break-all;margin:12px 0;}
              a.btn{display:block;text-align:center;text-decoration:none;padding:12px;border-radius:999px;font-weight:600;font-size:13px;margin-top:10px;}
              .primary{background:$urlFg;color:#FFFFFF;}
              .secondary{background:$secBg;color:$fg;}
            </style></head><body>
              <div class="card">
                <div class="pill">CONNECTION NOTICE</div>
                <h2>Situs tidak dapat dijangkau</h2>
                <p>Alasan: $safeReason</p>
                $ddgTip
                <div class="url">$safeUrl</div>
                <a class="btn primary" href="$retryHref">Coba Muat Ulang</a>
                <a class="btn secondary" href="https://www.google.com">Buka Google</a>
                <a class="btn secondary" href="https://search.brave.com">Buka Brave Search</a>
              </div>
            </body></html>
        """.trimIndent()
    }
}
