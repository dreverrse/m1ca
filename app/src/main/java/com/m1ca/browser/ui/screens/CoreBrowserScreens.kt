package com.m1ca.browser.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.m1ca.browser.browser.M1caBrowserController
import com.m1ca.browser.data.Bookmark
import com.m1ca.browser.data.LiveFeedsEngine
import com.m1ca.browser.data.TabSpace
import com.m1ca.browser.data.VibeMode
import com.m1ca.browser.design.DuckDuckGoLogoBadge
import com.m1ca.browser.design.GitHubLogoBadge
import com.m1ca.browser.design.GoogleLogoBadge
import com.m1ca.browser.design.IconsaxGlyph
import com.m1ca.browser.design.IconsaxIcon
import com.m1ca.browser.design.JetBrainsMonoFamily
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caLogoBadge
import com.m1ca.browser.design.M1caRadius
import com.m1ca.browser.design.M1caSpacing
import com.m1ca.browser.design.SmokedGlassBox
import com.m1ca.browser.design.ToolIconBadge
import com.m1ca.browser.design.WikipediaLogoBadge
import com.m1ca.browser.design.YouTubeLogoBadge
import com.m1ca.browser.design.springClickable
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
import com.m1ca.browser.ui.navigation.M1caScreen
import java.util.Locale

/**
 * Firefox Desktop (PC) inspired Home Screen:
 * - Top bar: Live Weather Pill (Open-Meteo, no GPS!) + Vibe Mode pill + Burn
 * - Centered Hero: m1ca Logo + Wordmark + Centered Frosted Search Bar (triggers Transparent Blurred Search Overlay)
 * - 4x2 Top Sites / Shortcuts Grid (Google, YouTube, Wikipedia, GitHub, DuckDuckGo, Brave, Split View, X-Ray)
 * - Compact Live Privacy & Data Saved Strip
 * - Editorial "AI Pulse" News Feed (hidden in Study Vibe Mode for zero distraction)
 */
@Composable
fun HomeScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val rev = controller.configRevision
    val cfg = controller.config
    val weather = controller.weather
    val mbSaved = remember(controller.sessionAdsBlocked) {
        String.format(Locale.ROOT, "%.1f MB", controller.sessionAdsBlocked * 0.085)
    }

    var showCityModal by remember { mutableStateOf(false) }
    var showVibeModal by remember { mutableStateOf(false) }
    var showBurnModal by remember { mutableStateOf(false) }
    var showAddBookmarkModal by remember { mutableStateOf(false) }
    val pinnedBookmarks = controller.bookmarks.filter { it.pinnedToHome }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.StudioBackdropBrush)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = M1caSpacing.lg)
    ) {
        Spacer(Modifier.height(14.dp))

        // Top Bar: Responsive Weather Widget (left, never overflows!) + Vibe Mode & Burn (right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassCapsule(
                modifier = Modifier.weight(1f),
                selected = false,
                onClick = { showCityModal = true },
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconsaxIcon(
                        glyph = if (weather.condition.contains("Clear", true)) IconsaxGlyph.SUN else IconsaxGlyph.CLOUD_SUNNY,
                        size = 15.dp,
                        tint = M1caColors.SkyBlue
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${weather.temperatureC}°C",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                        maxLines = 1
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${weather.city} • ${weather.condition}",
                        style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            GlassCapsule(
                selected = false,
                onClick = { controller.toggleDarkMode() },
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp)
            ) {
                IconsaxIcon(
                    glyph = if (controller.isDarkMode) IconsaxGlyph.SUN else IconsaxGlyph.MOON,
                    size = 15.dp,
                    tint = M1caColors.SkyBlue
                )
            }
            GlassCapsule(
                selected = controller.vibeMode != VibeMode.NORMAL,
                onClick = { showVibeModal = true },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text(
                    text = controller.vibeMode.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (controller.vibeMode != VibeMode.NORMAL) M1caColors.OnWhite else M1caColors.TextPrimary
                    ),
                    maxLines = 1
                )
            }
            GlassCapsule(
                selected = false,
                onClick = { showBurnModal = true },
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp)
            ) {
                IconsaxIcon(IconsaxGlyph.BROOM, 15.dp, M1caColors.Danger)
            }
        }

        Spacer(Modifier.height(26.dp))

        // Firefox PC-Style Centered Brand Lockup
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            M1caLogoBadge(size = 46.dp, cornerRadius = 13.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                text = "m1ca",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        Spacer(Modifier.height(18.dp))

        // Centered Frosted Search Bar -> launches Transparent Blurred Search Overlay!
        M1caFloatingComposer(
            value = "",
            onValueChange = {},
            onSubmit = { controller.isSearchOverlayOpen = true },
            modeLabel = remember(rev) { cfg.searchEngine.displayName },
            onModeClick = { controller.isSearchOverlayOpen = true },
            onAttachClick = { onNavigate(M1caScreen.AI_CHAT) },
            readOnly = true,
            onClick = { controller.isSearchOverlayOpen = true },
            placeholder = "Search with ${remember(rev) { cfg.searchEngine.displayName }} or enter address"
        )

        Spacer(Modifier.height(22.dp))

        // Firefox PC-Style Top Sites Grid with crisp authentic brand logos (Google, YouTube, Wikipedia, GitHub, DuckDuckGo)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ShortcutLogoTile("Google", Modifier.weight(1f), { GoogleLogoBadge() }) { onOpenUrl("https://www.google.com") }
            ShortcutLogoTile("YouTube", Modifier.weight(1f), { YouTubeLogoBadge() }) { onOpenUrl("https://m.youtube.com") }
            ShortcutLogoTile("Wikipedia", Modifier.weight(1f), { WikipediaLogoBadge() }) { onOpenUrl("https://en.wikipedia.org") }
            ShortcutLogoTile("GitHub", Modifier.weight(1f), { GitHubLogoBadge() }) { onOpenUrl("https://github.com") }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ShortcutLogoTile("DuckDuckGo", Modifier.weight(1f), { DuckDuckGoLogoBadge() }) { onOpenUrl("https://duckduckgo.com") }
            ShortcutLogoTile("Split View", Modifier.weight(1f), { ToolIconBadge(IconsaxGlyph.SPLIT_VIEW, M1caColors.SkyBlue, M1caColors.SkyBlueFill) }) {
                controller.ensureSplitSecondaryTab("https://www.google.com")
                onNavigate(M1caScreen.SPLIT_VIEW)
            }
            ShortcutLogoTile("Page X-Ray", Modifier.weight(1f), { ToolIconBadge(IconsaxGlyph.RADAR, M1caColors.Emerald, M1caColors.EmeraldFill) }) {
                controller.refreshPageSnapshot()
                onNavigate(M1caScreen.PAGE_XRAY)
            }
            ShortcutLogoTile("Cards", Modifier.weight(1f), { ToolIconBadge(IconsaxGlyph.NOTE_FAVORITE, M1caColors.SkyBlue, M1caColors.SkyBlueFill) }) {
                onNavigate(M1caScreen.KNOWLEDGE_CARDS)
            }
        }

        Spacer(Modifier.height(18.dp))

        // Custom Pinned Bookmarks Strip (User-customizable Home Shortcuts!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "MY BOOKMARKS",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassCapsule(
                    selected = true,
                    onClick = { showAddBookmarkModal = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconsaxIcon(IconsaxGlyph.ADD, 12.dp, M1caColors.OnWhite)
                        Spacer(Modifier.width(4.dp))
                        Text("Custom", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.OnWhite))
                    }
                }
                Text(
                    "Manage",
                    style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.SkyBlue),
                    modifier = Modifier.clickable { onNavigate(M1caScreen.BOOKMARKS) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        if (pinnedBookmarks.isEmpty()) {
            GlassCard(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                onClick = { showAddBookmarkModal = true }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconsaxIcon(IconsaxGlyph.BOOKMARK, 16.dp, M1caColors.SkyBlue)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Tap + Custom to pin your favorite websites here",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pinnedBookmarks.forEach { bm ->
                    CustomPinnedBookmarkTile(bookmark = bm) { onOpenUrl(bm.url) }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Sleek Single-Line Live Shield + Data Saved Bar
        GlassCard(
            highlighted = false,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            onClick = { onNavigate(M1caScreen.PRIVACY_DASHBOARD) }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconsaxIcon(IconsaxGlyph.SHIELD_TICK, 17.dp, M1caColors.Emerald)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${controller.sessionAdsBlocked} blocked • $mbSaved saved",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Shield", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlue))
                    Spacer(Modifier.width(4.dp))
                    IconsaxIcon(IconsaxGlyph.ARROW_RIGHT, 12.dp, M1caColors.SkyBlue)
                }
            }
        }

        // Firefox PC-Style Editorial Feed: AI Pulse (auto-hidden in Study Vibe Mode!)
        if (controller.vibeMode != VibeMode.STUDY) {
            Spacer(Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconsaxIcon(IconsaxGlyph.MAGIC_STAR, 15.dp, M1caColors.SkyBlue)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "AI Pulse — Today in AI",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(M1caRadius.capsule))
                        .clickable { controller.refreshHomeFeeds() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconsaxIcon(IconsaxGlyph.REFRESH, 13.dp, M1caColors.TextSecondary)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (controller.isFeedsLoading) "Updating…" else "Refresh",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                controller.aiNews.forEach { item ->
                    GlassCard(
                        contentPadding = PaddingValues(15.dp),
                        onClick = { onOpenUrl(item.url) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.source.uppercase(Locale.ROOT),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = M1caColors.SkyBlueSoft
                                )
                            )
                            Text(item.tag, style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = item.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Local Bookmarks Quick List (non-pinned or recent)
        val unpinnedBookmarks = controller.bookmarks.filterNot { it.pinnedToHome }
        if (unpinnedBookmarks.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SAVED BOOKMARKS", style = MaterialTheme.typography.labelSmall)
                Text(
                    "See All",
                    style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.SkyBlue),
                    modifier = Modifier.clickable { onNavigate(M1caScreen.BOOKMARKS) }
                )
            }
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                unpinnedBookmarks.take(4).forEach { bm ->
                    GlassCard(contentPadding = PaddingValues(13.dp), onClick = { onOpenUrl(bm.url) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconsaxIcon(IconsaxGlyph.BOOKMARK, 16.dp, M1caColors.SkyBlue)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bm.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(bm.url, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(M1caSpacing.FloatingNavClearance))
    }

    if (showAddBookmarkModal) {
        CustomBookmarkModal(
            editing = null,
            defaultPinned = true,
            onDismiss = { showAddBookmarkModal = false },
            onSave = { title, url, pinned ->
                if (controller.saveCustomBookmark(null, title, url, pinned)) {
                    showAddBookmarkModal = false
                }
            }
        )
    }

    if (showCityModal) {
        GlassModal(
            title = "Weather City",
            subtitle = "Zero GPS permission — choose city manually via Open-Meteo.",
            onDismiss = { showCityModal = false }
        ) {
            LiveFeedsEngine.CITY_PRESETS.forEach { preset ->
                val selected = preset.name.equals(weather.city, true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(M1caRadius.sm))
                        .clickable {
                            controller.setWeatherCity(preset.name)
                            showCityModal = false
                        }
                        .padding(vertical = 9.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(preset.name, style = MaterialTheme.typography.titleMedium)
                    if (selected) IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 17.dp, M1caColors.Emerald)
                }
            }
        }
    }

    if (showVibeModal) {
        GlassModal(
            title = "Vibe Mode",
            subtitle = "Adapt m1ca's interface and shield instantaneously.",
            onDismiss = { showVibeModal = false }
        ) {
            VibeMode.entries.forEach { mode ->
                val selected = controller.vibeMode == mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(M1caRadius.sm))
                        .clickable {
                            controller.applyVibeMode(mode)
                            showVibeModal = false
                        }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mode.label, style = MaterialTheme.typography.titleMedium)
                        Text(mode.tagline, style = MaterialTheme.typography.labelSmall)
                    }
                    if (selected) IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 18.dp, M1caColors.Emerald)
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
private fun ShortcutLogoTile(
    label: String,
    modifier: Modifier,
    badge: @Composable () -> Unit,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 4.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            badge()
            Spacer(Modifier.height(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CustomPinnedBookmarkTile(
    bookmark: Bookmark,
    onClick: () -> Unit
) {
    val initial = bookmark.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "M"
    GlassCard(
        modifier = Modifier.width(82.dp),
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(vertical = 11.dp, horizontal = 6.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(M1caColors.SkyBlueFill)
                    .border(1.dp, M1caColors.SkyBlueBorder, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = M1caColors.SkyBlue,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = bookmark.title,
                style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Zero-Glitch Translucent Frosted Search Overlay — floats cleanly over Home or Browser View!
 * Features Paste & Go clipboard detection, Google + Private search engine capsules, and instant suggestions.
 */
@Composable
fun TransparentSearchOverlay(
    controller: M1caBrowserController,
    onOpenUrl: (String) -> Unit,
    onAskAi: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activeUrl = controller.activeTab?.let { if (it.isHome) "" else it.url }.orEmpty()
    var query by remember { mutableStateOf(activeUrl) }
    var selectedEngine by remember { mutableStateOf(controller.config.searchEngine) }

    val clipboardUrl = remember {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val text = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
            if (text.startsWith("http://", true) || text.startsWith("https://", true) || (text.contains(".") && !text.contains(" "))) {
                text
            } else null
        }.getOrNull()
    }

    val matchingBookmarks = remember(query, controller.bookmarks.size) {
        if (query.isBlank()) controller.bookmarks.take(3)
        else controller.bookmarks.filter { it.title.contains(query, true) || it.url.contains(query, true) }.take(3)
    }
    val matchingHistory = remember(query, controller.ephemeralHistory.size) {
        if (query.isBlank()) controller.ephemeralHistory.take(3)
        else controller.ephemeralHistory.filter { it.title.contains(query, true) || it.url.contains(query, true) }.take(3)
    }

    // Zero-glitch translucent frosted scrim adapted to Light & Dark mode
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.SearchOverlayScrim)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(remember { MutableInteractionSource() }, null, onClick = {})
                .padding(horizontal = M1caSpacing.lg, vertical = M1caSpacing.lg)
        ) {
            // Transparent floating search header
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(M1caColors.SmokeGlass)
                        .border(1.dp, M1caColors.GlassBorder, CircleShape)
                        .springClickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    IconsaxIcon(IconsaxGlyph.ARROW_LEFT, 18.dp, M1caColors.TextPrimary)
                }
                Spacer(Modifier.width(8.dp))
                GlassSearchBar(
                    value = query,
                    onValueChange = { query = it },
                    onSubmit = {
                        if (query.isNotBlank()) {
                            onDismiss()
                            onOpenUrl(query)
                        }
                    },
                    placeholder = "Search ${selectedEngine.displayName} or URL…",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))

            // Search engine selector strip (Google + DuckDuckGo + Brave + Startpage + Qwant + Mojeek)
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
                                color = if (active) M1caColors.OnWhite else M1caColors.TextPrimary
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Smart Paste & Go clipboard detection
                if (!clipboardUrl.isNullOrBlank()) {
                    item {
                        GlassCard(
                            highlighted = true,
                            contentPadding = PaddingValues(13.dp),
                            onClick = {
                                onDismiss()
                                onOpenUrl(clipboardUrl)
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconsaxIcon(IconsaxGlyph.CLIPBOARD, 17.dp, M1caColors.SkyBlue)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Paste & Go", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        clipboardUrl,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (query.isNotBlank()) {
                    item {
                        GlassCard(
                            highlighted = true,
                            contentPadding = PaddingValues(14.dp),
                            onClick = {
                                onDismiss()
                                onOpenUrl(query)
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconsaxIcon(IconsaxGlyph.SEARCH, 17.dp, M1caColors.SkyBlue)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Go / Search \"${query.trim()}\"", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("via ${selectedEngine.displayName} • Rust Shield ON", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    item {
                        GlassCard(
                            contentPadding = PaddingValues(14.dp),
                            onClick = {
                                onDismiss()
                                onAskAi(query)
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconsaxIcon(IconsaxGlyph.MAGIC_STAR, 17.dp, M1caColors.SkyBlue)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Ask m1ca AI", style = MaterialTheme.typography.titleMedium)
                                    Text("Analyze or research \"${query.trim()}\" privately", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                if (matchingBookmarks.isNotEmpty()) {
                    item { Text("BOOKMARKS", style = MaterialTheme.typography.labelSmall) }
                    items(matchingBookmarks) { bm ->
                        GlassCard(
                            contentPadding = PaddingValues(12.dp),
                            onClick = {
                                onDismiss()
                                onOpenUrl(bm.url)
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconsaxIcon(IconsaxGlyph.BOOKMARK, 16.dp, M1caColors.SkyBlue)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bm.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(bm.url, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                if (matchingHistory.isNotEmpty()) {
                    item { Text("SESSION HISTORY", style = MaterialTheme.typography.labelSmall) }
                    items(matchingHistory) { h ->
                        GlassCard(
                            contentPadding = PaddingValues(12.dp),
                            onClick = {
                                onDismiss()
                                onOpenUrl(h.url)
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconsaxIcon(IconsaxGlyph.CLOCK, 16.dp, M1caColors.TextSecondary)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(h.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(h.url, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Browser View — supports Fullscreen Video, Immersive Mode, Live Element Zapper, Smart Web Dark Mode,
 * Share Clean URL, Clip to Knowledge Card, and 1-tap Site Whitelist.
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.StudioBackdropBrush)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
        ) {
            AnimatedVisibility(
                visible = !controller.immersiveMode,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it }
            ) {
                BrowserToolbar(
                    displayUrl = if (tab == null || tab.isHome) "" else (tab.currentHost ?: tab.url),
                    isHttps = tab?.isHttps ?: true,
                    blockedCount = tab?.blockedCount ?: 0,
                    tabCount = controller.tabs.size,
                    canGoBack = tab?.canGoBack ?: false,
                    zapModeActive = controller.zapModeActive,
                    onBack = { controller.goBack() },
                    onAddressClick = { controller.isSearchOverlayOpen = true },
                    onShieldClick = {
                        controller.refreshPageSnapshot()
                        onNavigate(M1caScreen.PAGE_XRAY)
                    },
                    onZapToggle = { controller.toggleZapMode() },
                    onTabsClick = { onNavigate(M1caScreen.TAB_MANAGER) },
                    onMoreClick = { showToolsSheet = true }
                )
            }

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
                        "Element Zapper active — tap any ad or modal on page",
                        style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlueSoft),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Done",
                        style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlue, fontWeight = FontWeight.Bold),
                        modifier = Modifier.clickable { controller.disableZapMode() }
                    )
                }
            }

            if (tab != null && tab.progress in 1..99 && !tab.isHome) {
                LinearProgressIndicator(
                    progress = { tab.progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = M1caColors.SkyBlue,
                    trackColor = M1caColors.CanvasDeep
                )
            }

            if (controller.isFindBarVisible) {
                SmokedGlassBox(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(M1caRadius.capsule),
                    surfaceColor = M1caColors.SmokeGlassStrong,
                    borderColor = M1caColors.GlassBorderStrong,
                    useBackdropBlur = true
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (controller.findQuery.isEmpty()) Text("Find in page…", style = MaterialTheme.typography.bodyMedium)
                            BasicTextField(
                                value = controller.findQuery,
                                onValueChange = { controller.updateFindQuery(it) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextPrimary),
                                cursorBrush = SolidColor(M1caColors.SkyBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text("${controller.findActiveIndex}/${controller.findTotalMatches}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily))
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
                        modifier = Modifier.fillMaxSize().padding(horizontal = M1caSpacing.xl),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        M1caLogoBadge(size = 56.dp, cornerRadius = 16.dp)
                        Spacer(Modifier.height(14.dp))
                        Text("m1ca Explore", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text("Tap the bar above or open a destination below.", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(18.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassCapsule(selected = true, onClick = { onOpenUrl("https://www.google.com") }) {
                                Text("Google", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.OnWhite))
                            }
                            GlassCapsule(selected = false, onClick = { onOpenUrl("https://m.youtube.com") }) {
                                Text("YouTube", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.TextPrimary))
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
                    WebViewHostBox(
                        webView = tab.webView,
                        onAttached = { tab.flushDeferredLoadIfAttached() },
                        modifier = Modifier.fillMaxSize()
                    )
                    if (tab.progress in 1..25) {
                        GlassCapsule(
                            selected = false,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 14.dp)
                        ) {
                            Text(
                                text = "Loading ${tab.currentHost ?: "page"}…",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = M1caColors.TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Unobtrusive floating exit-immersive pill when Immersive Mode is ON
        if (controller.immersiveMode) {
            GlassCapsule(
                selected = false,
                onClick = { controller.toggleImmersiveMode() },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconsaxIcon(IconsaxGlyph.MAXIMIZE, 14.dp, M1caColors.TextPrimary)
                    Spacer(Modifier.width(5.dp))
                    Text("Show Bar", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary))
                }
            }
        }
    }

    if (showToolsSheet) {
        val isSaved = tab != null && !tab.isHome && controller.isUrlBookmarked(tab.url)
        val siteAllowed = controller.adBlockEngine.isSiteAllowed(tab?.currentHost)

        GlassBottomSheet(title = "m1ca Page Tools", onDismiss = { showToolsSheet = false }) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolTile("Reload", IconsaxGlyph.REFRESH, Modifier.weight(1f)) {
                    showToolsSheet = false; controller.reloadActiveTab()
                }
                ToolTile(if (isSaved) "Saved" else "Bookmark", IconsaxGlyph.BOOKMARK, Modifier.weight(1f)) {
                    showToolsSheet = false; controller.toggleBookmarkForActiveTab()
                }
                ToolTile("Clip Card", IconsaxGlyph.NOTE_FAVORITE, Modifier.weight(1f)) {
                    showToolsSheet = false; controller.clipActivePageToKnowledgeCard()
                }
                ToolTile("Share", IconsaxGlyph.SHARE, Modifier.weight(1f)) {
                    showToolsSheet = false
                    tab?.let { controller.shareCleanUrl(it.url, it.title) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            }
            Spacer(Modifier.height(10.dp))
            SheetRow("Find in Page", IconsaxGlyph.SEARCH) {
                showToolsSheet = false; controller.isFindBarVisible = true
            }
            SheetRow(
                if (controller.config.smartWebDarkMode) "Smart Web Dark Mode: ON" else "Smart Web Dark Mode: OFF",
                IconsaxGlyph.MOON
            ) {
                showToolsSheet = false
                controller.config.smartWebDarkMode = !controller.config.smartWebDarkMode
                controller.applyPrivacySettings(reloadActive = false)
            }
            SheetRow(
                if (controller.immersiveMode) "Exit Immersive Mode" else "Immersive Fullscreen Reading",
                IconsaxGlyph.MAXIMIZE
            ) {
                showToolsSheet = false; controller.toggleImmersiveMode()
            }
            if (tab != null && !tab.isHome && !tab.currentHost.isNullOrBlank()) {
                SheetRow(
                    if (siteAllowed) "Re-enable AdBlock on ${tab.currentHost}" else "Whitelist ${tab.currentHost} in AdBlock",
                    IconsaxGlyph.SHIELD_TICK
                ) {
                    showToolsSheet = false; controller.toggleAllowCurrentSite()
                }
            }
            SheetRow(
                if (controller.config.desktopMode) "Desktop Mode: ON" else "Desktop Mode: OFF",
                IconsaxGlyph.MONITOR
            ) {
                showToolsSheet = false
                controller.config.desktopMode = !controller.config.desktopMode
                controller.applyPrivacySettings(reloadActive = true)
            }
            SheetRow("Copy Clean URL", IconsaxGlyph.COPY) {
                showToolsSheet = false
                val url = tab?.url.orEmpty()
                if (url.isNotEmpty()) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("URL", url))
                }
            }
            Spacer(Modifier.height(8.dp))
            GlassButton(
                text = "Burn Session & Wipe Data",
                onClick = { showToolsSheet = false; controller.shredSession() },
                glyph = IconsaxGlyph.BROOM,
                variant = GlassButtonVariant.Danger,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun SplitViewScreen(
    controller: M1caBrowserController,
    onBackToExplore: () -> Unit
) {
    LaunchedEffect(Unit) {
        if (controller.activeTab?.isHome == true) controller.loadInputInActiveTab("https://en.wikipedia.org")
        controller.ensureSplitSecondaryTab("https://www.google.com")
    }
    val topTab = controller.activeTab
    val bottomTab = controller.splitSecondaryTab
    var editingPane by remember { mutableStateOf<Int?>(null) }
    var paneUrlInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(M1caColors.StudioBackdropBrush)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(M1caColors.SmokeGlassStrong)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconsaxIcon(IconsaxGlyph.ARROW_LEFT, 19.dp, modifier = Modifier.clickable(onClick = onBackToExplore))
                Spacer(Modifier.width(10.dp))
                Text(
                    "Split-View",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassCapsule(selected = false, onClick = { controller.swapSplitPanes() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
                    Text("Swap", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary))
                }
                GlassCapsule(selected = true, onClick = onBackToExplore, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
                    Text("Full View", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.OnWhite))
                }
            }
        }

        SplitPaneBar("Pane 1", topTab?.currentHost ?: topTab?.url.orEmpty()) {
            paneUrlInput = topTab?.url.orEmpty(); editingPane = 1
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (topTab != null) WebViewHostBox(topTab.webView, onAttached = { topTab.flushDeferredLoadIfAttached() }, modifier = Modifier.fillMaxSize())
        }
        Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(M1caColors.GlassBorderStrong))
        SplitPaneBar("Pane 2", bottomTab?.currentHost ?: bottomTab?.url.orEmpty()) {
            paneUrlInput = bottomTab?.url.orEmpty(); editingPane = 2
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (bottomTab != null) WebViewHostBox(bottomTab.webView, onAttached = { bottomTab.flushDeferredLoadIfAttached() }, modifier = Modifier.fillMaxSize())
        }
    }

    if (editingPane != null) {
        GlassModal("Navigate Pane $editingPane", { editingPane = null }, subtitle = "Enter URL or Google query.") {
            GlassSearchBar(paneUrlInput, { paneUrlInput = it }, {
                val target = paneUrlInput; val pane = editingPane; editingPane = null
                if (pane == 1) controller.loadInputInActiveTab(target) else controller.loadInSplitSecondary(target)
            })
            Spacer(Modifier.height(12.dp))
            GlassButton("Load Page", {
                val target = paneUrlInput; val pane = editingPane; editingPane = null
                if (pane == 1) controller.loadInputInActiveTab(target) else controller.loadInSplitSecondary(target)
            }, Modifier.fillMaxWidth())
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
            Text(host.ifBlank { "Tap to load URL…" }, style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.TextPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconsaxIcon(IconsaxGlyph.SEARCH, 14.dp, M1caColors.TextSecondary)
    }
}

@Composable
fun WebViewHostBox(
    webView: android.webkit.WebView,
    onAttached: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            android.widget.FrameLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
        },
        update = { host ->
            if (host.childCount != 1 || host.getChildAt(0) !== webView) {
                host.removeAllViews()
                (webView.parent as? ViewGroup)?.removeView(webView)
                host.addView(webView, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            }
            host.post {
                webView.onResume()
                webView.resumeTimers()
                onAttached()
            }
        }
    )
}

@Composable
private fun ToolTile(label: String, glyph: Char, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(modifier = modifier, contentPadding = PaddingValues(vertical = 10.dp, horizontal = 4.dp), onClick = onClick) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconsaxIcon(glyph, 18.dp, M1caColors.TextPrimary)
            Spacer(Modifier.height(5.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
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
            .background(M1caColors.StudioBackdropBrush)
            .padding(horizontal = M1caSpacing.lg)
    ) {
        Spacer(Modifier.height(16.dp))
        LibrarySegmentBar(active = M1caScreen.TAB_MANAGER, onSelect = onNavigate)
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Tab Spaces", style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${controller.tabs.size} isolated tab(s)", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassCapsule(selected = true, onClick = {
                    controller.createTab(space = selectedSpace ?: TabSpace.FOCUS, switchTo = true)
                    onOpenBrowser()
                }) {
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                    onSelect = { controller.selectTab(realIdx); onOpenBrowser() },
                    onClose = { controller.closeTab(realIdx) }
                )
            }
        }
    }

    if (confirmBurn) {
        GlassModal("Burn All Tabs?", { confirmBurn = false }, subtitle = "Destroys every tab and shreds all cookies, cache & history.") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Cancel", { confirmBurn = false }, Modifier.weight(1f), variant = GlassButtonVariant.SecondaryGlass)
                GlassButton("Burn All", { confirmBurn = false; controller.shredSession() }, Modifier.weight(1f), glyph = IconsaxGlyph.BROOM, variant = GlassButtonVariant.Danger)
            }
        }
    }
}
