package com.m1ca.browser.ui.screens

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
import com.m1ca.browser.browser.M1caBrowserController
import com.m1ca.browser.design.IconsaxGlyph
import com.m1ca.browser.design.IconsaxIcon
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caSpacing
import com.m1ca.browser.ui.components.GlassButton
import com.m1ca.browser.ui.components.GlassButtonVariant
import com.m1ca.browser.ui.components.GlassCapsule
import com.m1ca.browser.ui.components.GlassCard
import com.m1ca.browser.ui.components.GlassSearchBar
import com.m1ca.browser.ui.navigation.M1caScreen

@Composable
fun LibrarySegmentBar(active: M1caScreen, onSelect: (M1caScreen) -> Unit) {
    val tabs = listOf(
        M1caScreen.BOOKMARKS to "Bookmarks",
        M1caScreen.HISTORY to "History",
        M1caScreen.DOWNLOADS to "Downloads",
        M1caScreen.TAB_MANAGER to "Spaces",
        M1caScreen.READER_MODE to "Reader"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { (screen, label) ->
            val selected = active == screen
            GlassCapsule(
                selected = selected,
                onClick = { onSelect(screen) },
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp)
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = if (selected) M1caColors.OnWhite else M1caColors.TextSecondary
                    )
                )
            }
        }
    }
}

@Composable
fun BookmarksScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(filter, controller.bookmarks.size) {
        if (filter.isBlank()) controller.bookmarks.toList()
        else controller.bookmarks.filter { it.title.contains(filter, true) || it.url.contains(filter, true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .padding(horizontal = M1caSpacing.lg)
    ) {
        Spacer(Modifier.height(16.dp))
        LibrarySegmentBar(active = M1caScreen.BOOKMARKS, onSelect = onNavigate)
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Bookmarks", style = MaterialTheme.typography.headlineMedium)
                Text("On-device JSON • Zero cloud sync", style = MaterialTheme.typography.bodyMedium)
            }
            if (controller.bookmarks.isNotEmpty()) {
                GlassCapsule(selected = false, onClick = { controller.clearAllBookmarks() }) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Danger))
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        GlassSearchBar(filter, { filter = it }, {}, placeholder = "Filter bookmarks…")
        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            GlassCard {
                Text("No saved bookmarks", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("Open any page in Explore, tap More, and choose Bookmark to save locally.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = M1caSpacing.FloatingNavClearance)
            ) {
                items(filtered, key = { it.url }) { bm ->
                    GlassCard(contentPadding = PaddingValues(14.dp), onClick = { onOpenUrl(bm.url) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconsaxIcon(IconsaxGlyph.BOOKMARK, 17.dp, M1caColors.SkyBlue)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bm.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(bm.url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconsaxIcon(
                                IconsaxGlyph.TRASH,
                                16.dp,
                                M1caColors.TextSecondary,
                                Modifier.clickable { controller.removeBookmark(bm.url) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .padding(horizontal = M1caSpacing.lg)
    ) {
        Spacer(Modifier.height(16.dp))
        LibrarySegmentBar(active = M1caScreen.HISTORY, onSelect = onNavigate)
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Session History", style = MaterialTheme.typography.headlineMedium)
                Text("RAM-only • Auto-wiped on exit", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Emerald))
            }
            if (controller.ephemeralHistory.isNotEmpty()) {
                GlassCapsule(selected = false, onClick = { controller.clearHistory() }) {
                    Text("Wipe Now", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Danger))
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        if (controller.ephemeralHistory.isEmpty()) {
            GlassCard {
                Text("Zero browsing history stored", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("m1ca never saves browsing history to disk. Current session pages self-destruct when you exit.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = M1caSpacing.FloatingNavClearance)
            ) {
                items(controller.ephemeralHistory, key = { it.id }) { entry ->
                    GlassCard(contentPadding = PaddingValues(14.dp), onClick = { onOpenUrl(entry.url) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconsaxIcon(IconsaxGlyph.CLOCK, 16.dp, M1caColors.TextSecondary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(entry.url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconsaxIcon(
                                IconsaxGlyph.CLOSE,
                                16.dp,
                                M1caColors.TextSecondary,
                                Modifier.clickable { controller.removeHistoryEntry(entry.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DownloadsScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .padding(horizontal = M1caSpacing.lg)
    ) {
        Spacer(Modifier.height(16.dp))
        LibrarySegmentBar(active = M1caScreen.DOWNLOADS, onSelect = onNavigate)
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Downloads", style = MaterialTheme.typography.headlineMedium)
                Text("${controller.downloads.size} file(s)", style = MaterialTheme.typography.bodyMedium)
            }
            if (controller.downloads.isNotEmpty()) {
                GlassCapsule(selected = false, onClick = { controller.clearDownloads() }) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Danger))
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        if (controller.downloads.isEmpty()) {
            GlassCard {
                IconsaxIcon(IconsaxGlyph.DOWNLOAD, 24.dp, M1caColors.SkyBlue)
                Spacer(Modifier.height(8.dp))
                Text("No downloads yet", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("Files downloaded while browsing in Explore are handled via Android DownloadManager and listed locally here.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = M1caSpacing.FloatingNavClearance)
            ) {
                items(controller.downloads, key = { it.id }) { item ->
                    GlassCard(contentPadding = PaddingValues(14.dp), onClick = { if (item.url.startsWith("http")) onOpenUrl(item.url) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconsaxIcon(IconsaxGlyph.DOWNLOAD, 18.dp, M1caColors.SkyBlue)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.fileName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val kb = if (item.sizeBytes > 0) "${item.sizeBytes / 1024} KB • " else ""
                                Text("$kb${item.status}", style = MaterialTheme.typography.labelSmall)
                            }
                            IconsaxIcon(
                                IconsaxGlyph.TRASH,
                                16.dp,
                                M1caColors.TextSecondary,
                                Modifier.clickable { controller.removeDownload(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dedicated full-screen distraction-free Reader Mode page (separate from floating nav so reading is unobstructed).
 */
@Composable
fun ReaderModeScreen(
    controller: M1caBrowserController,
    onBack: () -> Unit,
    onOpenSummary: () -> Unit,
    onOpenExplore: () -> Unit
) {
    LaunchedEffect(controller.activeTab?.url) { controller.refreshPageSnapshot() }
    var fontSize by remember { mutableIntStateOf(controller.config.readerFontSizeSp) }
    var useSerif by remember { mutableStateOf(controller.config.readerUseSerif) }
    val snap = controller.activePageSnapshot

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .padding(horizontal = M1caSpacing.lg)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                IconsaxIcon(IconsaxGlyph.ARROW_LEFT, 19.dp, M1caColors.TextPrimary)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassCapsule(selected = false, onClick = {
                    fontSize = (fontSize - 1).coerceAtLeast(13)
                    controller.config.readerFontSizeSp = fontSize
                }, contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)) {
                    Text("A−", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.TextPrimary))
                }
                GlassCapsule(selected = false, onClick = {
                    fontSize = (fontSize + 1).coerceAtMost(26)
                    controller.config.readerFontSizeSp = fontSize
                }, contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)) {
                    Text("A+", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.TextPrimary))
                }
                GlassCapsule(selected = useSerif, onClick = {
                    useSerif = !useSerif
                    controller.config.readerUseSerif = useSerif
                }, contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)) {
                    Text(
                        if (useSerif) "Serif" else "Sans",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (useSerif) M1caColors.OnWhite else M1caColors.TextSecondary
                        )
                    )
                }
                GlassCapsule(selected = true, onClick = onOpenSummary, contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)) {
                    Text("Summary", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.OnWhite))
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp)
        ) {
            if (snap == null || snap.paragraphs.isEmpty()) {
                GlassCard {
                    Text("No active article", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text("Open any article in Explore and switch to Reader Mode for ultra-clean typography.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    GlassButton("Open Explore", onOpenExplore, variant = GlassButtonVariant.PrimaryWhite)
                }
            } else {
                val family = if (useSerif) FontFamily.Serif else FontFamily.SansSerif
                Text(snap.title, style = MaterialTheme.typography.headlineMedium.copy(fontFamily = family))
                Spacer(Modifier.height(6.dp))
                Text("${snap.readTimeMinutes} min read • ${snap.wordCount} words", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.SkyBlueSoft))
                Spacer(Modifier.height(18.dp))
                snap.paragraphs.forEach { p ->
                    Text(
                        text = p,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = family,
                            fontSize = fontSize.sp,
                            lineHeight = (fontSize * 1.64f).sp,
                            color = M1caColors.TextPrimary
                        )
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}
