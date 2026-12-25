package com.m1ca.browser.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.m1ca.browser.browser.M1caBrowserController
import com.m1ca.browser.data.TabSpace
import com.m1ca.browser.design.IconsaxGlyph
import com.m1ca.browser.design.IconsaxIcon
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caLogoBadge
import com.m1ca.browser.design.M1caRadius
import com.m1ca.browser.design.M1caSpacing
import com.m1ca.browser.design.SmokedGlassBox
import com.m1ca.browser.nativecore.M1caRustCore
import com.m1ca.browser.privacy.SearchEngine
import com.m1ca.browser.ui.components.BrowserTabCard
import com.m1ca.browser.ui.components.BrowserToolbar
import com.m1ca.browser.ui.components.GlassBottomSheet
import com.m1ca.browser.ui.components.GlassButton
import com.m1ca.browser.ui.components.GlassButtonVariant
import com.m1ca.browser.ui.components.GlassCapsule
import com.m1ca.browser.ui.components.GlassCard
import com.m1ca.browser.ui.components.GlassModal
import com.m1ca.browser.ui.components.GlassSearchBar
import com.m1ca.browser.ui.components.M1caFloatingComposer
import com.m1ca.browser.ui.components.PrivacyStatusCard
import com.m1ca.browser.ui.navigation.M1caScreen

/**
 * Screen 7: Home — Minimalist m1ca hub with signature smoked-glass composer, Google + Private engines,
 * unique quick-launch tools (Split View, Page X-Ray, Agent), emerald Privacy sparkline, and Bookmarks.
 */
@Composable
fun HomeScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val rev = controller.configRevision
    val cfg = controller.config
    var showBurnModal by remember { mutableStateOf(false) }
    var showEngineModal by remember { mutableStateOf(false) }
    var quickInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = M1caSpacing.lg)
    ) {
        Spacer(Modifier.height(18.dp))

        // Clean brand header with user's official m1ca logo
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                M1caLogoBadge(size = 38.dp, cornerRadius = 11.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("m1ca", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
                    Text(M1caRustCore.engineLabel, style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlueSoft))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassCapsule(
                    selected = false,
                    onClick = { onNavigate(M1caScreen.TAB_MANAGER) },
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconsaxIcon(IconsaxGlyph.TABS, 15.dp, M1caColors.TextPrimary)
                        Spacer(Modifier.width(5.dp))
                        Text("${controller.tabs.size}", style = MaterialTheme.typography.labelMedium)
                    }
                }
                GlassCapsule(
                    selected = false,
                    onClick = { showBurnModal = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    IconsaxIcon(IconsaxGlyph.BROOM, 15.dp, M1caColors.Danger)
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // Signature Floating Smoked-Glass Composer (matches reference!)
        M1caFloatingComposer(
            value = quickInput,
            onValueChange = { quickInput = it },
            onSubmit = {
                val q = quickInput
                quickInput = ""
                onOpenUrl(q)
            },
            modeLabel = remember(rev) { cfg.searchEngine.displayName },
            onModeClick = { showEngineModal = true },
            onAttachClick = { onNavigate(M1caScreen.SEARCH_SUGGESTIONS) },
            placeholder = "Search ${remember(rev) { cfg.searchEngine.displayName }} or type any URL…"
        )

        Spacer(Modifier.height(16.dp))

        // Unique Feature Navigation Strip (each opens its own clean dedicated page!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FeatureNavPill("Split View", IconsaxGlyph.SPLIT_VIEW) {
                controller.ensureSplitSecondaryTab("https://www.google.com")
                onNavigate(M1caScreen.SPLIT_VIEW)
            }
            FeatureNavPill("Page X-Ray", IconsaxGlyph.RADAR) {
                controller.refreshPageSnapshot()
                onNavigate(M1caScreen.PAGE_XRAY)
            }
            FeatureNavPill("AI Agent", IconsaxGlyph.MAGIC_STAR) { onNavigate(M1caScreen.AGENT_MODE) }
            FeatureNavPill("Research", IconsaxGlyph.GLOBAL) { onNavigate(M1caScreen.RESEARCH_MODE) }
            FeatureNavPill("Reader", IconsaxGlyph.DOCUMENT_TEXT) {
                controller.refreshPageSnapshot()
                onNavigate(M1caScreen.READER_MODE)
            }
        }

        Spacer(Modifier.height(16.dp))

        // Quick Destinations including Google
        Text("QUICK ACCESS", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(10.dp))
        val quickSites = listOf(
            Triple("Google", "G", "https://www.google.com"),
            Triple("DuckDuckGo", "D", "https://duckduckgo.com"),
            Triple("Wikipedia", "W", "https://en.wikipedia.org"),
            Triple("GitHub", "GH", "https://github.com")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickSites.forEach { (name, badge, url) ->
                GlassCard(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 6.dp),
                    onClick = { onOpenUrl(url) }
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (name == "Google") M1caColors.PureWhite else M1caColors.WhiteGlassFill)
                                .border(1.dp, M1caColors.GlassBorder, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (name == "Google") M1caColors.OnWhite else M1caColors.TextPrimary
                                )
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Live Emerald Sparkline Privacy Card -> Dedicated Privacy Dashboard
        PrivacyStatusCard(
            adsBlocked = controller.sessionAdsBlocked,
            paramsStripped = controller.sessionParamsStripped,
            httpsOnly = remember(rev) { cfg.httpsOnly },
            rustLabel = M1caRustCore.engineLabel,
            onClick = { onNavigate(M1caScreen.PRIVACY_DASHBOARD) }
        )

        Spacer(Modifier.height(18.dp))

        // Local Bookmarks Preview
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("LOCAL BOOKMARKS", style = MaterialTheme.typography.labelSmall)
            Text(
                "View All",
                style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.SkyBlueSoft),
                modifier = Modifier.clickable { onNavigate(M1caScreen.BOOKMARKS) }
            )
        }
        Spacer(Modifier.height(8.dp))

        if (controller.bookmarks.isEmpty()) {
            GlassCard(onClick = { onNavigate(M1caScreen.BOOKMARKS) }) {
                Text("No local bookmarks yet", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(3.dp))
                Text("Saved purely on-device with zero cloud sync.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                controller.bookmarks.take(4).forEach { bm ->
                    GlassCard(
                        contentPadding = PaddingValues(13.dp),
                        onClick = { onOpenUrl(bm.url) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconsaxIcon(IconsaxGlyph.BOOKMARK, 16.dp, M1caColors.SkyBlue)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bm.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(bm.url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(M1caSpacing.FloatingNavClearance))
    }

    if (showEngineModal) {
        GlassModal(
            title = "Search Engine",
            subtitle = "Choose Google or a zero-tracking engine.",
            onDismiss = { showEngineModal = false }
        ) {
            SearchEngine.entries.forEach { engine ->
                val active = cfg.searchEngine == engine
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(M1caRadius.sm))
                        .clickable {
                            cfg.searchEngine = engine
                            controller.bumpConfigRevision()
                            showEngineModal = false
                        }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(engine.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(engine.tag, style = MaterialTheme.typography.labelSmall)
                    }
                    if (active) IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 18.dp, M1caColors.Emerald)
                }
            }
        }
    }

    if (showBurnModal) {
        GlassModal(
            title = "Burn Session?",
            subtitle = "Shreds all open tabs, cookies, caches, storage, and RAM history immediately.",
            onDismiss = { showBurnModal = false }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Cancel", { showBurnModal = false }, Modifier.weight(1f), variant = GlassButtonVariant.SecondaryGlass)
                GlassButton("Burn Now", {
                    showBurnModal = false
                    controller.shredSession()
                }, Modifier.weight(1f), glyph = IconsaxGlyph.BROOM, variant = GlassButtonVariant.Danger)
            }
        }
    }
}

@Composable
private fun FeatureNavPill(label: String, glyph: Char, onClick: () -> Unit) {
    GlassCapsule(selected = false, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconsaxIcon(glyph = glyph, size = 15.dp, tint = M1caColors.TextPrimary)
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.TextPrimary))
        }
    }
}

/**
 * Screen 8: Browser View — Live WebView with clean smoked-glass toolbar, Live Element Zapper, Find in Page, and Tools Sheet.
 */
@Composable
fun BrowserViewScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val tab = controller.activeTab
    val context = LocalContext.current
    var showToolsSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .padding(bottom = 78.dp)
    ) {
        BrowserToolbar(
            displayUrl = if (tab == null || tab.isHome) "" else (tab.currentHost ?: tab.url),
            isHttps = tab?.isHttps ?: true,
            blockedCount = tab?.blockedCount ?: 0,
            tabCount = controller.tabs.size,
            canGoBack = tab?.canGoBack ?: false,
            zapModeActive = controller.zapModeActive,
            onBack = { controller.goBack() },
            onAddressClick = { onNavigate(M1caScreen.SEARCH_SUGGESTIONS) },
            onShieldClick = {
                controller.refreshPageSnapshot()
                onNavigate(M1caScreen.PAGE_XRAY)
            },
            onZapToggle = { controller.toggleZapMode() },
            onTabsClick = { onNavigate(M1caScreen.TAB_MANAGER) },
            onMoreClick = { showToolsSheet = true }
        )

        if (controller.zapModeActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(M1caColors.SkyBlueFill)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Element Zapper active — tap any ad or modal on page to erase",
                    style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlueSoft)
                )
                Text(
                    "Done",
                    style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.PureWhite, fontWeight = FontWeight.Bold),
                    modifier = Modifier.clickable { controller.disableZapMode() }
                )
            }
        }

        if (tab != null && tab.progress in 1..99 && !tab.isHome) {
            LinearProgressIndicator(
                progress = { tab.progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = M1caColors.PureWhite,
                trackColor = M1caColors.Canvas
            )
        }

        if (controller.isFindBarVisible) {
            SmokedGlassBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(M1caRadius.capsule),
                surfaceColor = M1caColors.SmokeGlassStrong,
                borderColor = M1caColors.GlassBorderStrong
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (controller.findQuery.isEmpty()) Text("Find in page…", style = MaterialTheme.typography.bodyMedium)
                        BasicTextField(
                            value = controller.findQuery,
                            onValueChange = { controller.updateFindQuery(it) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextPrimary),
                            cursorBrush = SolidColor(M1caColors.PureWhite),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text("${controller.findActiveIndex}/${controller.findTotalMatches}", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.width(8.dp))
                    IconsaxIcon(IconsaxGlyph.ARROW_LEFT, 16.dp, modifier = Modifier.clickable { controller.findNext(false) })
                    Spacer(Modifier.width(8.dp))
                    IconsaxIcon(IconsaxGlyph.ARROW_RIGHT, 16.dp, modifier = Modifier.clickable { controller.findNext(true) })
                    Spacer(Modifier.width(8.dp))
                    IconsaxIcon(IconsaxGlyph.CLOSE, 16.dp, M1caColors.TextSecondary, Modifier.clickable { controller.closeFindInPage() })
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (tab == null || tab.isHome) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = M1caSpacing.xl),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    M1caLogoBadge(size = 56.dp, cornerRadius = 16.dp)
                    Spacer(Modifier.height(14.dp))
                    Text("m1ca Explore", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    Text("Tap the bar above or open a destination below.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassCapsule(selected = true, onClick = { onOpenUrl("https://www.google.com") }) {
                            Text("Google", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.OnWhite))
                        }
                        GlassCapsule(selected = false, onClick = { onOpenUrl("https://duckduckgo.com") }) {
                            Text("DuckDuckGo", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.TextPrimary))
                        }
                        GlassCapsule(selected = false, onClick = {
                            controller.ensureSplitSecondaryTab("https://www.google.com")
                            onNavigate(M1caScreen.SPLIT_VIEW)
                        }) {
                            Text("Split View", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.TextPrimary))
                        }
                    }
                }
            } else {
                WebViewHostBox(webView = tab.webView, modifier = Modifier.fillMaxSize())
            }
        }
    }

    if (showToolsSheet) {
        val isSaved = tab != null && !tab.isHome && controller.isUrlBookmarked(tab.url)
        GlassBottomSheet(title = "m1ca Page Tools", onDismiss = { showToolsSheet = false }) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolTile("Reload", IconsaxGlyph.REFRESH, Modifier.weight(1f)) {
                    showToolsSheet = false
                    controller.reloadActiveTab()
                }
                ToolTile(if (isSaved) "Saved" else "Bookmark", IconsaxGlyph.BOOKMARK, Modifier.weight(1f)) {
                    showToolsSheet = false
                    controller.toggleBookmarkForActiveTab()
                }
                ToolTile("Split View", IconsaxGlyph.SPLIT_VIEW, Modifier.weight(1f)) {
                    showToolsSheet = false
                    controller.ensureSplitSecondaryTab("https://www.google.com")
                    onNavigate(M1caScreen.SPLIT_VIEW)
                }
                ToolTile("X-Ray", IconsaxGlyph.RADAR, Modifier.weight(1f)) {
                    showToolsSheet = false
                    controller.refreshPageSnapshot()
                    onNavigate(M1caScreen.PAGE_XRAY)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolTile("Reader", IconsaxGlyph.DOCUMENT_TEXT, Modifier.weight(1f)) {
                    showToolsSheet = false
                    controller.refreshPageSnapshot()
                    onNavigate(M1caScreen.READER_MODE)
                }
                ToolTile("Summary", IconsaxGlyph.MAGIC_STAR, Modifier.weight(1f)) {
                    showToolsSheet = false
                    controller.refreshPageSnapshot()
                    onNavigate(M1caScreen.PAGE_SUMMARY)
                }
                ToolTile("Find", IconsaxGlyph.SEARCH, Modifier.weight(1f)) {
                    showToolsSheet = false
                    controller.isFindBarVisible = true
                }
                ToolTile("Forward", IconsaxGlyph.ARROW_RIGHT, Modifier.weight(1f)) {
                    showToolsSheet = false
                    controller.goForward()
                }
            }
            Spacer(Modifier.height(10.dp))
            SheetRow("Copy Clean URL", IconsaxGlyph.COPY) {
                showToolsSheet = false
                val url = tab?.url.orEmpty()
                if (url.isNotEmpty()) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("URL", url))
                }
            }
            SheetRow(
                if (controller.config.desktopMode) "Desktop Mode: ON" else "Switch to Desktop Mode",
                IconsaxGlyph.MONITOR
            ) {
                showToolsSheet = false
                controller.config.desktopMode = !controller.config.desktopMode
                controller.applyPrivacySettings(reloadActive = true)
            }
            SheetRow(
                if (controller.config.javaScriptEnabled) "Disable JavaScript (Ultra-Light)" else "Enable JavaScript",
                IconsaxGlyph.CODE
            ) {
                showToolsSheet = false
                controller.config.javaScriptEnabled = !controller.config.javaScriptEnabled
                controller.applyPrivacySettings(reloadActive = true)
            }
            Spacer(Modifier.height(8.dp))
            GlassButton(
                text = "Burn Session & Wipe Data",
                onClick = {
                    showToolsSheet = false
                    controller.shredSession()
                },
                glyph = IconsaxGlyph.BROOM,
                variant = GlassButtonVariant.Danger,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Screen 9 (Unique Separate Page): Split-View Dual Browser — Browse TWO live websites simultaneously!
 */
@Composable
fun SplitViewScreen(
    controller: M1caBrowserController,
    onBackToExplore: () -> Unit
) {
    LaunchedEffect(Unit) {
        if (controller.activeTab?.isHome == true) {
            controller.loadInputInActiveTab("https://en.wikipedia.org")
        }
        controller.ensureSplitSecondaryTab("https://www.google.com")
    }
    val topTab = controller.activeTab
    val bottomTab = controller.splitSecondaryTab
    var editingPane by remember { mutableStateOf<Int?>(null) }
    var paneUrlInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
    ) {
        // Dedicated Split-View Top Control Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(M1caColors.CanvasDeep)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconsaxIcon(
                    IconsaxGlyph.ARROW_LEFT,
                    19.dp,
                    modifier = Modifier.clickable(onClick = onBackToExplore)
                )
                Spacer(Modifier.width(10.dp))
                Text("Split-View Dual Browser", style = MaterialTheme.typography.titleMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassCapsule(selected = false, onClick = { controller.swapSplitPanes() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
                    Text("Swap", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary))
                }
                GlassCapsule(selected = true, onClick = onBackToExplore, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
                    Text("Full View", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.OnWhite))
                }
            }
        }

        // Top Pane Header + Live WebView
        SplitPaneBar(
            label = "Pane 1",
            host = topTab?.currentHost ?: topTab?.url.orEmpty(),
            onEdit = {
                paneUrlInput = topTab?.url.orEmpty()
                editingPane = 1
            }
        )
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (topTab != null) {
                WebViewHostBox(webView = topTab.webView, modifier = Modifier.fillMaxSize())
            }
        }

        // Frosted Divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(M1caColors.GlassBorderStrong)
        )

        // Bottom Pane Header + Live WebView
        SplitPaneBar(
            label = "Pane 2",
            host = bottomTab?.currentHost ?: bottomTab?.url.orEmpty(),
            onEdit = {
                paneUrlInput = bottomTab?.url.orEmpty()
                editingPane = 2
            }
        )
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (bottomTab != null) {
                WebViewHostBox(webView = bottomTab.webView, modifier = Modifier.fillMaxSize())
            }
        }
    }

    if (editingPane != null) {
        GlassModal(
            title = "Navigate Pane $editingPane",
            subtitle = "Enter any URL or Google search query.",
            onDismiss = { editingPane = null }
        ) {
            GlassSearchBar(
                value = paneUrlInput,
                onValueChange = { paneUrlInput = it },
                onSubmit = {
                    val target = paneUrlInput
                    val pane = editingPane
                    editingPane = null
                    if (pane == 1) controller.loadInputInActiveTab(target)
                    else controller.loadInSplitSecondary(target)
                }
            )
            Spacer(Modifier.height(12.dp))
            GlassButton(
                text = "Load Page",
                onClick = {
                    val target = paneUrlInput
                    val pane = editingPane
                    editingPane = null
                    if (pane == 1) controller.loadInputInActiveTab(target)
                    else controller.loadInSplitSecondary(target)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SplitPaneBar(label: String, host: String, onEdit: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(M1caColors.ElevatedSurface)
            .clickable(onClick = onEdit)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlueSoft))
            Spacer(Modifier.width(8.dp))
            Text(
                host.ifBlank { "Tap to load URL…" },
                style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconsaxIcon(IconsaxGlyph.SEARCH, 14.dp, M1caColors.TextSecondary)
    }
}

@Composable
fun WebViewHostBox(webView: android.webkit.WebView, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            android.widget.FrameLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        update = { host ->
            if (host.childCount != 1 || host.getChildAt(0) !== webView) {
                host.removeAllViews()
                (webView.parent as? ViewGroup)?.removeView(webView)
                host.addView(
                    webView,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
        }
    )
}

@Composable
private fun ToolTile(label: String, glyph: Char, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 4.dp),
        onClick = onClick
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconsaxIcon(glyph, 18.dp, M1caColors.TextPrimary)
            Spacer(Modifier.height(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary))
        }
    }
}

@Composable
private fun SheetRow(label: String, glyph: Char, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(M1caRadius.sm))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconsaxIcon(glyph, 17.dp, M1caColors.TextSecondary)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * Screen 10: Search & Suggestions (Dedicated page with Google + Private Engines)
 */
@Composable
fun SearchSuggestionsScreen(
    controller: M1caBrowserController,
    onOpenUrl: (String) -> Unit,
    onAskAi: (String) -> Unit,
    onBack: () -> Unit
) {
    val activeUrl = controller.activeTab?.let { if (it.isHome) "" else it.url }.orEmpty()
    var query by remember { mutableStateOf(activeUrl) }
    var selectedEngine by remember { mutableStateOf(controller.config.searchEngine) }

    val matchingBookmarks = remember(query, controller.bookmarks.size) {
        if (query.isBlank()) controller.bookmarks.take(4)
        else controller.bookmarks.filter { it.title.contains(query, true) || it.url.contains(query, true) }.take(4)
    }
    val matchingHistory = remember(query, controller.ephemeralHistory.size) {
        if (query.isBlank()) controller.ephemeralHistory.take(4)
        else controller.ephemeralHistory.filter { it.title.contains(query, true) || it.url.contains(query, true) }.take(4)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .padding(horizontal = M1caSpacing.lg, vertical = M1caSpacing.lg)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                IconsaxIcon(IconsaxGlyph.ARROW_LEFT, 19.dp, M1caColors.TextPrimary)
            }
            Spacer(Modifier.width(6.dp))
            GlassSearchBar(
                value = query,
                onValueChange = { query = it },
                onSubmit = { if (query.isNotBlank()) onOpenUrl(query) },
                placeholder = "Search ${selectedEngine.displayName} or type URL…",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchEngine.entries.forEach { engine ->
                val active = selectedEngine == engine
                GlassCapsule(
                    selected = active,
                    onClick = {
                        selectedEngine = engine
                        controller.config.searchEngine = engine
                        controller.bumpConfigRevision()
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        engine.displayName,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (active) M1caColors.OnWhite else M1caColors.TextSecondary
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (query.isNotBlank()) {
                item {
                    GlassCard(highlighted = true, contentPadding = PaddingValues(14.dp), onClick = { onOpenUrl(query) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconsaxIcon(IconsaxGlyph.SEARCH, 17.dp, M1caColors.PureWhite)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Search \"${query.trim()}\" on ${selectedEngine.displayName}", style = MaterialTheme.typography.titleMedium)
                                Text("Protected by m1ca Rust Shield", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                item {
                    GlassCard(contentPadding = PaddingValues(14.dp), onClick = { onAskAi(query) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconsaxIcon(IconsaxGlyph.MAGIC_STAR, 17.dp, M1caColors.SkyBlue)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Ask m1ca AI Agent", style = MaterialTheme.typography.titleMedium)
                                Text("Analyze or research \"${query.trim()}\"", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            if (matchingBookmarks.isNotEmpty()) {
                item { Text("LOCAL BOOKMARKS", style = MaterialTheme.typography.labelSmall) }
                items(matchingBookmarks) { bm ->
                    GlassCard(contentPadding = PaddingValues(12.dp), onClick = { onOpenUrl(bm.url) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconsaxIcon(IconsaxGlyph.BOOKMARK, 16.dp, M1caColors.SkyBlue)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(bm.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(bm.url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            if (matchingHistory.isNotEmpty()) {
                item { Text("EPHEMERAL SESSION HISTORY", style = MaterialTheme.typography.labelSmall) }
                items(matchingHistory) { h ->
                    GlassCard(contentPadding = PaddingValues(12.dp), onClick = { onOpenUrl(h.url) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconsaxIcon(IconsaxGlyph.CLOCK, 16.dp, M1caColors.TextSecondary)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(h.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(h.url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 11: Tab Manager with Ephemeral Tab Spaces (Focus / Research / Ghost).
 */
@Composable
fun TabManagerScreen(
    controller: M1caBrowserController,
    onOpenBrowser: () -> Unit,
    onNavigate: (M1caScreen) -> Unit
) {
    var selectedSpace by remember { mutableStateOf<TabSpace?>(null) }
    var confirmBurn by remember { mutableStateOf(false) }

    val visibleTabs = controller.tabs.mapIndexed { idx, item -> idx to item }
        .filter { (_, tab) -> selectedSpace == null || tab.space == selectedSpace }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .padding(horizontal = M1caSpacing.lg)
    ) {
        Spacer(Modifier.height(18.dp))
        LibrarySegmentBar(active = M1caScreen.TAB_MANAGER, onSelect = onNavigate)
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Tab Spaces", style = MaterialTheme.typography.headlineMedium)
                Text("${controller.tabs.size} active isolated tab(s)", style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassCapsule(
                    selected = true,
                    onClick = {
                        controller.createTab(space = selectedSpace ?: TabSpace.FOCUS, switchTo = true)
                        onOpenBrowser()
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconsaxIcon(IconsaxGlyph.ADD, 14.dp, M1caColors.OnWhite)
                        Spacer(Modifier.width(4.dp))
                        Text("New Tab", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.OnWhite))
                    }
                }
                GlassCapsule(selected = false, onClick = { confirmBurn = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)) {
                    IconsaxIcon(IconsaxGlyph.BROOM, 16.dp, M1caColors.Danger)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        // Ephemeral Space Filter Pills
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassCapsule(selected = selectedSpace == null, onClick = { selectedSpace = null }) {
                Text("All", style = MaterialTheme.typography.labelSmall.copy(color = if (selectedSpace == null) M1caColors.OnWhite else M1caColors.TextSecondary))
            }
            TabSpace.entries.forEach { sp ->
                val active = selectedSpace == sp
                GlassCapsule(selected = active, onClick = { selectedSpace = sp }) {
                    Text(sp.label, style = MaterialTheme.typography.labelSmall.copy(color = if (active) M1caColors.OnWhite else M1caColors.TextSecondary))
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = M1caSpacing.FloatingNavClearance)
        ) {
            itemsIndexed(visibleTabs, key = { _, pair -> pair.second.id }) { _, (realIdx, tab) ->
                BrowserTabCard(
                    title = tab.title,
                    url = tab.url,
                    spaceName = tab.space.label,
                    isActive = realIdx == controller.activeTabIndex,
                    isHttps = tab.isHttps,
                    blockedCount = tab.blockedCount,
                    onSelect = {
                        controller.selectTab(realIdx)
                        onOpenBrowser()
                    },
                    onClose = { controller.closeTab(realIdx) }
                )
            }
        }
    }

    if (confirmBurn) {
        GlassModal(
            title = "Burn All Tabs?",
            subtitle = "Closes every tab across all spaces and shreds cookies, cache, storage & history.",
            onDismiss = { confirmBurn = false }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Cancel", { confirmBurn = false }, Modifier.weight(1f), variant = GlassButtonVariant.SecondaryGlass)
                GlassButton("Burn All", {
                    confirmBurn = false
                    controller.shredSession()
                }, Modifier.weight(1f), glyph = IconsaxGlyph.BROOM, variant = GlassButtonVariant.Danger)
            }
        }
    }
}
