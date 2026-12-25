package com.obsidian.browser.ui.screens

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
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.obsidian.browser.browser.ObsidianBrowserController
import com.obsidian.browser.design.FrostedGlassContainer
import com.obsidian.browser.design.ObsidianColors
import com.obsidian.browser.design.ObsidianIcons
import com.obsidian.browser.design.ObsidianRadius
import com.obsidian.browser.design.ObsidianSpacing
import com.obsidian.browser.privacy.SearchEngine
import com.obsidian.browser.ui.components.BrowserTabCard
import com.obsidian.browser.ui.components.BrowserToolbar
import com.obsidian.browser.ui.components.GlassBottomSheet
import com.obsidian.browser.ui.components.GlassButton
import com.obsidian.browser.ui.components.GlassButtonVariant
import com.obsidian.browser.ui.components.GlassCapsule
import com.obsidian.browser.ui.components.GlassCard
import com.obsidian.browser.ui.components.GlassModal
import com.obsidian.browser.ui.components.GlassSearchBar
import com.obsidian.browser.ui.components.PrivacyStatusCard
import com.obsidian.browser.ui.navigation.ObsidianScreen

/**
 * Screen 7: Home
 */
@Composable
fun HomeScreen(
    controller: ObsidianBrowserController,
    onNavigate: (ObsidianScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val rev = controller.configRevision
    val cfg = controller.config
    var showBurnModal by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ObsidianSpacing.lg)
    ) {
        Spacer(Modifier.height(22.dp))

        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "LIQUID OBSIDIAN",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "Browse freely. Think smarter.",
                    style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlue)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassCapsule(
                    selected = false,
                    onClick = { onNavigate(ObsidianScreen.TAB_MANAGER) },
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(ObsidianIcons.Tabs, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("${controller.tabs.size}", style = MaterialTheme.typography.labelMedium)
                    }
                }
                GlassCapsule(
                    selected = false,
                    onClick = { showBurnModal = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Icon(ObsidianIcons.Burn, "Burn session", tint = ObsidianColors.DangerRed, modifier = Modifier.size(16.dp))
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // Floating Frosted Search Bar -> jumps straight to Screen 9 (Search & Suggestions)
        GlassSearchBar(
            value = "",
            onValueChange = {},
            onSubmit = {},
            readOnly = true,
            placeholder = "Search via ${cfg.searchEngine.displayName} or enter URL…",
            onClick = { onNavigate(ObsidianScreen.SEARCH_SUGGESTIONS) },
            trailingAction = {
                Icon(
                    imageVector = ObsidianIcons.Sparkle,
                    contentDescription = "AI",
                    tint = ObsidianColors.IceBlue,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onNavigate(ObsidianScreen.AI_CHAT) }
                )
            }
        )

        Spacer(Modifier.height(16.dp))

        // Live Privacy Status Card -> Screen 16 (Privacy Dashboard)
        PrivacyStatusCard(
            adsBlocked = controller.sessionAdsBlocked,
            trackersStripped = controller.sessionParamsStripped,
            httpsOnly = remember(rev) { cfg.httpsOnly },
            ephemeralActive = true,
            onClick = { onNavigate(ObsidianScreen.PRIVACY_DASHBOARD) }
        )

        Spacer(Modifier.height(18.dp))

        // Quick AI Actions Row
        Text(
            text = "AI WORKSPACE",
            style = MaterialTheme.typography.labelSmall
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickAiPill("AI Chat", ObsidianIcons.Sparkle) { onNavigate(ObsidianScreen.AI_CHAT) }
            QuickAiPill("Agent Mode", ObsidianIcons.Bolt) { onNavigate(ObsidianScreen.AGENT_MODE) }
            QuickAiPill("Research", ObsidianIcons.Globe) { onNavigate(ObsidianScreen.RESEARCH_MODE) }
            QuickAiPill("Page Summary", ObsidianIcons.Reader) {
                controller.refreshPageSnapshot()
                onNavigate(ObsidianScreen.PAGE_SUMMARY)
            }
            QuickAiPill("Tasks", ObsidianIcons.Tasks) { onNavigate(ObsidianScreen.AGENT_TASKS) }
        }

        Spacer(Modifier.height(20.dp))

        // Quick Private Destinations
        Text(text = "QUICK ACCESS", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(10.dp))
        val quickSites = listOf(
            "DuckDuckGo" to "https://duckduckgo.com",
            "Wikipedia" to "https://en.wikipedia.org",
            "Brave Search" to "https://search.brave.com",
            "GitHub" to "https://github.com"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickSites.forEach { (label, url) ->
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
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(ObsidianColors.IceBlueFill)
                                .border(1.dp, ObsidianColors.IceBlueBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label.first().toString(),
                                style = MaterialTheme.typography.labelLarge.copy(color = ObsidianColors.IceBlueBright)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.TextPrimary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // Local Bookmarks Preview
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "LOCAL BOOKMARKS", style = MaterialTheme.typography.labelSmall)
            Text(
                text = "View All",
                style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlue),
                modifier = Modifier.clickable { onNavigate(ObsidianScreen.BOOKMARKS) }
            )
        }
        Spacer(Modifier.height(10.dp))

        if (controller.bookmarks.isEmpty()) {
            GlassCard(onClick = { onNavigate(ObsidianScreen.BOOKMARKS) }) {
                Text(
                    text = "No local bookmarks yet",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Bookmarks stay 100% on-device with zero cloud sync. Open any page in Explore and tap Bookmark.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                controller.bookmarks.take(4).forEach { bm ->
                    GlassCard(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        onClick = { onOpenUrl(bm.url) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(ObsidianIcons.BookmarkFilled, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(16.dp))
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

        Spacer(Modifier.height(ObsidianSpacing.FloatingNavClearance))
    }

    if (showBurnModal) {
        GlassModal(
            title = "Burn Current Session?",
            subtitle = "Closes all tabs and immediately shreds cookies, cache, storage, and ephemeral history. Local bookmarks remain safe.",
            onDismiss = { showBurnModal = false }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    text = "Cancel",
                    onClick = { showBurnModal = false },
                    variant = GlassButtonVariant.Secondary,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = "Burn Now",
                    onClick = {
                        showBurnModal = false
                        controller.shredSession()
                    },
                    icon = ObsidianIcons.Burn,
                    variant = GlassButtonVariant.Danger,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun QuickAiPill(label: String, icon: ImageVector, onClick: () -> Unit) {
    GlassCapsule(selected = false, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * Screen 8: Browser View (live hardened WebView + frosted BrowserToolbar + Find in Page + GlassBottomSheet menu)
 */
@Composable
fun BrowserViewScreen(
    controller: ObsidianBrowserController,
    onNavigate: (ObsidianScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val tab = controller.activeTab
    val context = LocalContext.current
    var showMenuSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .padding(bottom = 78.dp)
    ) {
        BrowserToolbar(
            displayUrl = if (tab == null || tab.isHome) "" else (tab.currentHost ?: tab.url),
            isHttps = tab?.isHttps ?: true,
            blockedCount = tab?.blockedCount ?: 0,
            tabCount = controller.tabs.size,
            canGoBack = tab?.canGoBack ?: false,
            onBack = { controller.goBack() },
            onAddressClick = { onNavigate(ObsidianScreen.SEARCH_SUGGESTIONS) },
            onShieldClick = { onNavigate(ObsidianScreen.PRIVACY_DASHBOARD) },
            onTabsClick = { onNavigate(ObsidianScreen.TAB_MANAGER) },
            onReloadClick = { controller.reloadActiveTab() },
            onMoreClick = { showMenuSheet = true }
        )

        if (tab != null && tab.progress in 1..99 && !tab.isHome) {
            LinearProgressIndicator(
                progress = { tab.progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = ObsidianColors.IceBlue,
                trackColor = ObsidianColors.DeepBlack
            )
        }

        // Collapsible Glass Find-in-Page bar
        if (controller.isFindBarVisible) {
            FrostedGlassContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(ObsidianRadius.capsule),
                surfaceColor = ObsidianColors.GlassSurfaceStrong,
                borderColor = ObsidianColors.IceBlueBorder
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (controller.findQuery.isEmpty()) {
                            Text("Find in page…", style = MaterialTheme.typography.bodyMedium)
                        }
                        BasicTextField(
                            value = controller.findQuery,
                            onValueChange = { controller.updateFindQuery(it) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = ObsidianColors.TextPrimary),
                            cursorBrush = SolidColor(ObsidianColors.IceBlue),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        text = "${controller.findActiveIndex}/${controller.findTotalMatches}",
                        style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.IceBlue)
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        ObsidianIcons.Back, "Previous",
                        tint = ObsidianColors.TextPrimary,
                        modifier = Modifier.size(18.dp).clickable { controller.findNext(false) }
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        ObsidianIcons.Forward, "Next",
                        tint = ObsidianColors.TextPrimary,
                        modifier = Modifier.size(18.dp).clickable { controller.findNext(true) }
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        ObsidianIcons.Close, "Close find",
                        tint = ObsidianColors.TextSecondary,
                        modifier = Modifier.size(18.dp).clickable { controller.closeFindInPage() }
                    )
                }
            }
        }

        // Main WebView viewport — zero overlays blocking content readability!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (tab == null || tab.isHome) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = ObsidianSpacing.xl),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(ObsidianIcons.Explore, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(38.dp))
                    Spacer(Modifier.height(14.dp))
                    Text("Ready to Explore Privately", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Tap the address bar above or pick a destination below.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassCapsule(selected = true, onClick = { onOpenUrl("https://duckduckgo.com") }) {
                            Text("DuckDuckGo", style = MaterialTheme.typography.labelLarge.copy(color = ObsidianColors.IceBlueBright))
                        }
                        GlassCapsule(selected = false, onClick = { onOpenUrl("https://en.wikipedia.org") }) {
                            Text("Wikipedia", style = MaterialTheme.typography.labelLarge)
                        }
                        GlassCapsule(selected = false, onClick = { onNavigate(ObsidianScreen.SEARCH_SUGGESTIONS) }) {
                            Text("Search", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        android.widget.FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { host ->
                        val targetView = tab.webView
                        if (host.childCount != 1 || host.getChildAt(0) !== targetView) {
                            host.removeAllViews()
                            (targetView.parent as? ViewGroup)?.removeView(targetView)
                            host.addView(
                                targetView,
                                ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    }
                )
            }
        }
    }

    if (showMenuSheet) {
        val isBookmarked = tab != null && !tab.isHome && controller.isUrlBookmarked(tab.url)
        GlassBottomSheet(
            title = "Page Controls",
            onDismiss = { showMenuSheet = false }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SheetQuickTile("Forward", ObsidianIcons.Forward, Modifier.weight(1f)) {
                    showMenuSheet = false
                    controller.goForward()
                }
                SheetQuickTile(
                    if (isBookmarked) "Saved" else "Bookmark",
                    if (isBookmarked) ObsidianIcons.BookmarkFilled else ObsidianIcons.Bookmark,
                    Modifier.weight(1f)
                ) {
                    showMenuSheet = false
                    controller.toggleBookmarkForActiveTab()
                }
                SheetQuickTile("Reader", ObsidianIcons.Reader, Modifier.weight(1f)) {
                    showMenuSheet = false
                    controller.refreshPageSnapshot()
                    onNavigate(ObsidianScreen.READER_MODE)
                }
                SheetQuickTile("Summary", ObsidianIcons.Sparkle, Modifier.weight(1f)) {
                    showMenuSheet = false
                    controller.refreshPageSnapshot()
                    onNavigate(ObsidianScreen.PAGE_SUMMARY)
                }
            }
            Spacer(Modifier.height(12.dp))
            SheetActionRow("Find in Page", ObsidianIcons.Search) {
                showMenuSheet = false
                controller.isFindBarVisible = true
            }
            SheetActionRow("Copy Clean URL", ObsidianIcons.Copy) {
                showMenuSheet = false
                val url = tab?.url.orEmpty()
                if (url.isNotEmpty()) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("URL", url))
                }
            }
            SheetActionRow(
                if (controller.config.desktopMode) "Desktop Mode: ON (Tap to switch)" else "Switch to Desktop Mode",
                ObsidianIcons.Globe
            ) {
                showMenuSheet = false
                controller.config.desktopMode = !controller.config.desktopMode
                controller.applyPrivacySettings(reloadActive = true)
            }
            SheetActionRow(
                if (controller.config.javaScriptEnabled) "Disable JavaScript (Ultra-Light)" else "Enable JavaScript",
                ObsidianIcons.Bolt
            ) {
                showMenuSheet = false
                controller.config.javaScriptEnabled = !controller.config.javaScriptEnabled
                controller.applyPrivacySettings(reloadActive = true)
            }
            SheetActionRow("Privacy Dashboard & AdBlock", ObsidianIcons.Shield) {
                showMenuSheet = false
                onNavigate(ObsidianScreen.PRIVACY_DASHBOARD)
            }
            Spacer(Modifier.height(8.dp))
            GlassButton(
                text = "Burn Session & Clear Traces",
                onClick = {
                    showMenuSheet = false
                    controller.shredSession()
                },
                icon = ObsidianIcons.Burn,
                variant = GlassButtonVariant.Danger,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SheetQuickTile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 4.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.TextPrimary))
        }
    }
}

@Composable
private fun SheetActionRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ObsidianRadius.sm))
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = ObsidianColors.TextSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * Screen 9: Search & Suggestions
 */
@Composable
fun SearchSuggestionsScreen(
    controller: ObsidianBrowserController,
    onOpenUrl: (String) -> Unit,
    onAskAi: (String) -> Unit,
    onBack: () -> Unit
) {
    val activeUrl = controller.activeTab?.let { if (it.isHome) "" else it.url }.orEmpty()
    var query by remember { mutableStateOf(activeUrl) }
    var selectedEngine by remember { mutableStateOf(controller.config.searchEngine) }

    val matchingBookmarks = remember(query, controller.bookmarks.size) {
        if (query.isBlank()) controller.bookmarks.take(4)
        else controller.bookmarks.filter {
            it.title.contains(query, true) || it.url.contains(query, true)
        }.take(4)
    }
    val matchingHistory = remember(query, controller.ephemeralHistory.size) {
        if (query.isBlank()) controller.ephemeralHistory.take(4)
        else controller.ephemeralHistory.filter {
            it.title.contains(query, true) || it.url.contains(query, true)
        }.take(4)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .padding(horizontal = ObsidianSpacing.lg, vertical = ObsidianSpacing.lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(ObsidianIcons.Back, "Back", tint = ObsidianColors.TextPrimary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(6.dp))
            GlassSearchBar(
                value = query,
                onValueChange = { query = it },
                onSubmit = {
                    if (query.isNotBlank()) onOpenUrl(query)
                },
                placeholder = "Search privately or type URL…",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(14.dp))

        // Quick private search engine selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchEngine.entries.forEach { engine ->
                GlassCapsule(
                    selected = selectedEngine == engine,
                    onClick = {
                        selectedEngine = engine
                        controller.config.searchEngine = engine
                        controller.bumpConfigRevision()
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = engine.displayName,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (selectedEngine == engine) ObsidianColors.IceBlueBright else ObsidianColors.TextSecondary
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (query.isNotBlank()) {
                item {
                    GlassCard(
                        highlighted = true,
                        contentPadding = PaddingValues(14.dp),
                        onClick = { onOpenUrl(query) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(ObsidianIcons.Search, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Go / Search \"${query.trim()}\"", style = MaterialTheme.typography.titleMedium)
                                Text("Private search via ${selectedEngine.displayName} • HTTPS-Only", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                item {
                    GlassCard(
                        contentPadding = PaddingValues(14.dp),
                        onClick = { onAskAi(query) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(ObsidianIcons.Sparkle, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Ask Liquid Obsidian AI", style = MaterialTheme.typography.titleMedium)
                                Text("Analyze or research \"${query.trim()}\" privately", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            if (matchingBookmarks.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text("LOCAL BOOKMARKS", style = MaterialTheme.typography.labelSmall)
                }
                items(matchingBookmarks) { bm ->
                    GlassCard(
                        contentPadding = PaddingValues(12.dp),
                        onClick = { onOpenUrl(bm.url) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(ObsidianIcons.BookmarkFilled, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(16.dp))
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
                item {
                    Spacer(Modifier.height(4.dp))
                    Text("EPHEMERAL SESSION HISTORY", style = MaterialTheme.typography.labelSmall)
                }
                items(matchingHistory) { h ->
                    GlassCard(
                        contentPadding = PaddingValues(12.dp),
                        onClick = { onOpenUrl(h.url) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(ObsidianIcons.History, null, tint = ObsidianColors.TextSecondary, modifier = Modifier.size(16.dp))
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
 * Screen 10: Tab Manager
 */
@Composable
fun TabManagerScreen(
    controller: ObsidianBrowserController,
    onOpenBrowser: () -> Unit,
    onNavigate: (ObsidianScreen) -> Unit
) {
    var confirmBurn by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .padding(horizontal = ObsidianSpacing.lg)
    ) {
        Spacer(Modifier.height(20.dp))
        LibrarySegmentBar(active = ObsidianScreen.TAB_MANAGER, onSelect = onNavigate)
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Tab Manager", style = MaterialTheme.typography.headlineMedium)
                Text("${controller.tabs.size} isolated tab(s) active", style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassCapsule(
                    selected = true,
                    onClick = {
                        controller.createTab(switchTo = true)
                        onOpenBrowser()
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(ObsidianIcons.Plus, null, tint = ObsidianColors.IceBlueBright, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Tab", style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlueBright))
                    }
                }
                GlassCapsule(
                    selected = false,
                    onClick = { confirmBurn = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(ObsidianIcons.Burn, "Burn all", tint = ObsidianColors.DangerRed, modifier = Modifier.size(16.dp))
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = ObsidianSpacing.FloatingNavClearance)
        ) {
            itemsIndexed(controller.tabs, key = { _, t -> t.id }) { idx, tab ->
                BrowserTabCard(
                    title = tab.title,
                    url = tab.url,
                    isActive = idx == controller.activeTabIndex,
                    isHttps = tab.isHttps,
                    blockedCount = tab.blockedCount,
                    onSelect = {
                        controller.selectTab(idx)
                        onOpenBrowser()
                    },
                    onClose = { controller.closeTab(idx) }
                )
            }
        }
    }

    if (confirmBurn) {
        GlassModal(
            title = "Burn All Tabs?",
            subtitle = "Destroys all open tabs and wipes cookies, cache, storage, and session history.",
            onDismiss = { confirmBurn = false }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Cancel", { confirmBurn = false }, Modifier.weight(1f), variant = GlassButtonVariant.Secondary)
                GlassButton(
                    "Burn All",
                    {
                        confirmBurn = false
                        controller.shredSession()
                    },
                    Modifier.weight(1f),
                    icon = ObsidianIcons.Burn,
                    variant = GlassButtonVariant.Danger
                )
            }
        }
    }
}
