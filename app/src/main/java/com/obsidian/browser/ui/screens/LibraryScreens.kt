package com.obsidian.browser.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obsidian.browser.browser.ObsidianBrowserController
import com.obsidian.browser.design.ObsidianColors
import com.obsidian.browser.design.ObsidianIcons
import com.obsidian.browser.design.ObsidianSpacing
import com.obsidian.browser.ui.components.GlassButton
import com.obsidian.browser.ui.components.GlassButtonVariant
import com.obsidian.browser.ui.components.GlassCapsule
import com.obsidian.browser.ui.components.GlassCard
import com.obsidian.browser.ui.components.GlassSearchBar
import com.obsidian.browser.ui.navigation.ObsidianScreen

@Composable
fun LibrarySegmentBar(active: ObsidianScreen, onSelect: (ObsidianScreen) -> Unit) {
    val tabs = listOf(
        ObsidianScreen.BOOKMARKS to "Bookmarks",
        ObsidianScreen.HISTORY to "History",
        ObsidianScreen.DOWNLOADS to "Downloads",
        ObsidianScreen.READER_MODE to "Reader",
        ObsidianScreen.TAB_MANAGER to "Tabs"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { (screen, label) ->
            GlassCapsule(
                selected = active == screen,
                onClick = { onSelect(screen) },
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = if (active == screen) ObsidianColors.IceBlueBright else ObsidianColors.TextSecondary
                    )
                )
            }
        }
    }
}

/**
 * Screen 19: Bookmarks (purely local, zero cloud sync)
 */
@Composable
fun BookmarksScreen(
    controller: ObsidianBrowserController,
    onNavigate: (ObsidianScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(filter, controller.bookmarks.size) {
        if (filter.isBlank()) controller.bookmarks.toList()
        else controller.bookmarks.filter {
            it.title.contains(filter, true) || it.url.contains(filter, true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .padding(horizontal = ObsidianSpacing.lg)
    ) {
        Spacer(Modifier.height(18.dp))
        LibrarySegmentBar(active = ObsidianScreen.BOOKMARKS, onSelect = onNavigate)
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Bookmarks", style = MaterialTheme.typography.headlineMedium)
                Text("Stored locally only • zero cloud sync", style = MaterialTheme.typography.bodyMedium)
            }
            if (controller.bookmarks.isNotEmpty()) {
                GlassCapsule(selected = false, onClick = { controller.clearAllBookmarks() }) {
                    Text("Clear All", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.DangerRed))
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        GlassSearchBar(
            value = filter,
            onValueChange = { filter = it },
            onSubmit = {},
            placeholder = "Filter local bookmarks…"
        )
        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            GlassCard {
                Text("No saved bookmarks", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Open any webpage in Explore, tap the menu button, and choose Bookmark to save it privately on this device.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = ObsidianSpacing.FloatingNavClearance)
            ) {
                items(filtered, key = { it.url }) { bm ->
                    GlassCard(
                        contentPadding = PaddingValues(14.dp),
                        onClick = { onOpenUrl(bm.url) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(ObsidianIcons.BookmarkFilled, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bm.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(bm.url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable { controller.removeBookmark(bm.url) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(ObsidianIcons.Trash, "Delete", tint = ObsidianColors.TextSecondary, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 20: History (RAM-only ephemeral history, automatically shredded on exit)
 */
@Composable
fun HistoryScreen(
    controller: ObsidianBrowserController,
    onNavigate: (ObsidianScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .padding(horizontal = ObsidianSpacing.lg)
    ) {
        Spacer(Modifier.height(18.dp))
        LibrarySegmentBar(active = ObsidianScreen.HISTORY, onSelect = onNavigate)
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Session History", style = MaterialTheme.typography.headlineMedium)
                Text("RAM-only • Auto-wiped when browser closes", style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlue))
            }
            if (controller.ephemeralHistory.isNotEmpty()) {
                GlassCapsule(selected = false, onClick = { controller.clearHistory() }) {
                    Text("Wipe Now", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.DangerRed))
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (controller.ephemeralHistory.isEmpty()) {
            GlassCard {
                Text("Zero browsing history stored", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Liquid Obsidian never writes browsing history to disk. Pages visited during the current active session appear here temporarily and self-destruct on exit.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = ObsidianSpacing.FloatingNavClearance)
            ) {
                items(controller.ephemeralHistory, key = { it.id }) { entry ->
                    GlassCard(
                        contentPadding = PaddingValues(14.dp),
                        onClick = { onOpenUrl(entry.url) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(ObsidianIcons.History, null, tint = ObsidianColors.TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(entry.url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable { controller.removeHistoryEntry(entry.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(ObsidianIcons.Close, "Remove", tint = ObsidianColors.TextSecondary, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 21: Downloads
 */
@Composable
fun DownloadsScreen(
    controller: ObsidianBrowserController,
    onNavigate: (ObsidianScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .padding(horizontal = ObsidianSpacing.lg)
    ) {
        Spacer(Modifier.height(18.dp))
        LibrarySegmentBar(active = ObsidianScreen.DOWNLOADS, onSelect = onNavigate)
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Downloads", style = MaterialTheme.typography.headlineMedium)
                Text("${controller.downloads.size} file(s) recorded", style = MaterialTheme.typography.bodyMedium)
            }
            if (controller.downloads.isNotEmpty()) {
                GlassCapsule(selected = false, onClick = { controller.clearDownloads() }) {
                    Text("Clear List", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.DangerRed))
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (controller.downloads.isEmpty()) {
            GlassCard {
                Icon(ObsidianIcons.Download, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(26.dp))
                Spacer(Modifier.height(8.dp))
                Text("No downloads yet", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Files downloaded from webpages in Explore are queued through Android DownloadManager and tracked here locally.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = ObsidianSpacing.FloatingNavClearance)
            ) {
                items(controller.downloads, key = { it.id }) { item ->
                    GlassCard(
                        contentPadding = PaddingValues(14.dp),
                        onClick = { if (item.url.startsWith("http")) onOpenUrl(item.url) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(ObsidianIcons.Download, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.fileName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val kb = if (item.sizeBytes > 0) "${item.sizeBytes / 1024} KB • " else ""
                                Text("$kb${item.status}", style = MaterialTheme.typography.labelSmall)
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable { controller.removeDownload(item.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(ObsidianIcons.Trash, "Remove", tint = ObsidianColors.TextSecondary, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 22: Reader Mode (real live distraction-free article reader extracted from active WebView)
 */
@Composable
fun ReaderModeScreen(
    controller: ObsidianBrowserController,
    onNavigate: (ObsidianScreen) -> Unit
) {
    LaunchedEffect(controller.activeTab?.url) {
        controller.refreshPageSnapshot()
    }
    var fontSize by remember { mutableIntStateOf(controller.config.readerFontSizeSp) }
    var useSerif by remember { mutableStateOf(controller.config.readerUseSerif) }
    val snapshot = controller.activePageSnapshot

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .padding(horizontal = ObsidianSpacing.lg)
    ) {
        Spacer(Modifier.height(18.dp))
        LibrarySegmentBar(active = ObsidianScreen.READER_MODE, onSelect = onNavigate)
        Spacer(Modifier.height(12.dp))

        // Typography glass toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassCapsule(
                    selected = false,
                    onClick = {
                        fontSize = (fontSize - 1).coerceAtLeast(13)
                        controller.config.readerFontSizeSp = fontSize
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) { Text("A−", style = MaterialTheme.typography.labelLarge) }

                GlassCapsule(
                    selected = false,
                    onClick = {
                        fontSize = (fontSize + 1).coerceAtMost(26)
                        controller.config.readerFontSizeSp = fontSize
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) { Text("A+", style = MaterialTheme.typography.labelLarge) }

                GlassCapsule(
                    selected = useSerif,
                    onClick = {
                        useSerif = !useSerif
                        controller.config.readerUseSerif = useSerif
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        if (useSerif) "Serif" else "Sans",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (useSerif) ObsidianColors.IceBlueBright else ObsidianColors.TextSecondary
                        )
                    )
                }
            }

            GlassCapsule(
                selected = true,
                onClick = { onNavigate(ObsidianScreen.PAGE_SUMMARY) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("AI Summary", style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlueBright))
            }
        }

        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = ObsidianSpacing.FloatingNavClearance)
        ) {
            if (snapshot == null || snapshot.paragraphs.isEmpty()) {
                GlassCard {
                    Text("No readable article active", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Open any news article, blog post, or Wikipedia page in Explore, then switch to Reader Mode for ultra-clean, ad-free obsidian typography.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    GlassButton(
                        text = "Go to Explore",
                        onClick = { onNavigate(ObsidianScreen.BROWSER_VIEW) },
                        icon = ObsidianIcons.Explore,
                        variant = GlassButtonVariant.Primary
                    )
                }
            } else {
                val family = if (useSerif) FontFamily.Serif else FontFamily.SansSerif
                Text(
                    text = snapshot.title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = family)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${snapshot.readTimeMinutes} min read • ${snapshot.wordCount} words",
                    style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlue)
                )
                Spacer(Modifier.height(18.dp))
                snapshot.paragraphs.forEach { para ->
                    Text(
                        text = para,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = family,
                            fontSize = fontSize.sp,
                            lineHeight = (fontSize * 1.62f).sp,
                            color = ObsidianColors.TextPrimary
                        )
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}
