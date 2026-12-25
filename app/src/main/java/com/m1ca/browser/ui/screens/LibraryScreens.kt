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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m1ca.browser.browser.M1caBrowserController
import com.m1ca.browser.design.IconsaxGlyph
import com.m1ca.browser.design.IconsaxIcon
import com.m1ca.browser.design.JetBrainsMonoFamily
import com.m1ca.browser.design.LoraSerifFamily
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caSpacing
import com.m1ca.browser.design.PlusJakartaFontFamily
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
        M1caScreen.KNOWLEDGE_CARDS to "Cards",
        M1caScreen.HISTORY to "History",
        M1caScreen.DOWNLOADS to "Downloads",
        M1caScreen.TAB_MANAGER to "Spaces",
        M1caScreen.READER_MODE to "Reader"
    )
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { (screen, label) ->
            val selected = active == screen
            GlassCapsule(
                selected = selected,
                onClick = { onSelect(screen) },
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp)
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium.copy(color = if (selected) M1caColors.OnWhite else M1caColors.TextSecondary))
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

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Bookmarks", style = MaterialTheme.typography.headlineMedium)
                Text("Local JSON • Zero cloud sync", style = MaterialTheme.typography.bodyMedium)
            }
            if (controller.bookmarks.isNotEmpty()) {
                GlassCapsule(selected = false, onClick = { controller.clearAllBookmarks() }) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Danger))
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        GlassSearchBar(filter, { filter = it }, {}, placeholder = "Filter bookmarks…", useBackdropBlur = false)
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
                                Text(bm.url, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconsaxIcon(IconsaxGlyph.TRASH, 16.dp, M1caColors.TextSecondary, Modifier.clickable { controller.removeBookmark(bm.url) })
                        }
                    }
                }
            }
        }
    }
}

/**
 * Breakthrough Feature: Offline Glass Knowledge Cards — searchable web clips with Direct Answer + 3 Rust bullets.
 */
@Composable
fun KnowledgeCardsScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var filter by remember { mutableStateOf("") }
    val cards = remember(filter, controller.knowledgeCards.size) {
        if (filter.isBlank()) controller.knowledgeCards.toList()
        else controller.knowledgeCards.filter {
            it.title.contains(filter, true) || it.directAnswer.contains(filter, true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .padding(horizontal = M1caSpacing.lg)
    ) {
        Spacer(Modifier.height(16.dp))
        LibrarySegmentBar(active = M1caScreen.KNOWLEDGE_CARDS, onSelect = onNavigate)
        Spacer(Modifier.height(14.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Knowledge Cards", style = MaterialTheme.typography.headlineMedium)
                Text("Offline glass web clips • 100% local", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlueSoft))
            }
            if (controller.knowledgeCards.isNotEmpty()) {
                GlassCapsule(selected = false, onClick = { controller.clearKnowledgeCards() }) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Danger))
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        GlassSearchBar(filter, { filter = it }, {}, placeholder = "Search offline knowledge cards…", useBackdropBlur = false)
        Spacer(Modifier.height(12.dp))

        if (cards.isEmpty()) {
            GlassCard {
                IconsaxIcon(IconsaxGlyph.NOTE_FAVORITE, 24.dp, M1caColors.SkyBlue)
                Spacer(Modifier.height(8.dp))
                Text("No Knowledge Cards clipped yet", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("While reading any article in Explore or Page Summary, tap \"Clip Card\" to save its direct answer & 3 key points offline.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = M1caSpacing.FloatingNavClearance)
            ) {
                items(cards, key = { it.id }) { card ->
                    GlassCard(highlighted = true, contentPadding = PaddingValues(15.dp), onClick = { if (card.url.startsWith("http")) onOpenUrl(card.url) }) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(card.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            IconsaxIcon(IconsaxGlyph.TRASH, 15.dp, M1caColors.TextSecondary, Modifier.clickable { controller.removeKnowledgeCard(card.id) })
                        }
                        if (card.directAnswer.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(card.directAnswer, style = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextPrimary))
                        }
                        if (card.bullets.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            card.bullets.forEach { b ->
                                Text("• $b", style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(3.dp))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(card.url, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.SkyBlueSoft), maxLines = 1, overflow = TextOverflow.Ellipsis)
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

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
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
                Text("m1ca never saves browsing history to disk. Current session pages self-destruct on exit.", style = MaterialTheme.typography.bodyMedium)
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
                                Text(entry.url, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconsaxIcon(IconsaxGlyph.CLOSE, 16.dp, M1caColors.TextSecondary, Modifier.clickable { controller.removeHistoryEntry(entry.id) })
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

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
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
                Text("Files downloaded while browsing in Explore are handled via Android DownloadManager and tracked locally.", style = MaterialTheme.typography.bodyMedium)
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
                            IconsaxIcon(IconsaxGlyph.TRASH, 16.dp, M1caColors.TextSecondary, Modifier.clickable { controller.removeDownload(item.id) })
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dedicated Reader Mode with Bionic Speed-Reading + Local Podcast Listen Mode (TTS) + Lora Editorial Serif!
 */
@Composable
fun ReaderModeScreen(
    controller: M1caBrowserController,
    onBack: () -> Unit,
    onOpenSummary: () -> Unit,
    onOpenExplore: () -> Unit
) {
    LaunchedEffect(controller.activeTab?.url) { controller.refreshPageSnapshot() }
    DisposableEffect(Unit) {
        onDispose { controller.stopReaderSpeech() }
    }

    var fontSize by remember { mutableIntStateOf(controller.config.readerFontSizeSp) }
    var useSerif by remember { mutableStateOf(controller.config.readerUseSerif) }
    var bionicOn by remember { mutableStateOf(controller.config.bionicReadingEnabled) }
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
            Box(modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                IconsaxIcon(IconsaxGlyph.ARROW_LEFT, 19.dp, M1caColors.TextPrimary)
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlassCapsule(selected = false, onClick = {
                    fontSize = (fontSize - 1).coerceAtLeast(13); controller.config.readerFontSizeSp = fontSize
                }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Text("A−", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.TextPrimary))
                }
                GlassCapsule(selected = false, onClick = {
                    fontSize = (fontSize + 1).coerceAtMost(26); controller.config.readerFontSizeSp = fontSize
                }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Text("A+", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.TextPrimary))
                }
                GlassCapsule(selected = useSerif, onClick = {
                    useSerif = !useSerif; controller.config.readerUseSerif = useSerif
                }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(if (useSerif) "Lora" else "Jakarta", style = MaterialTheme.typography.labelSmall.copy(color = if (useSerif) M1caColors.OnWhite else M1caColors.TextSecondary))
                }
                GlassCapsule(selected = bionicOn, onClick = {
                    bionicOn = !bionicOn; controller.config.bionicReadingEnabled = bionicOn
                }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Text("Bionic", style = MaterialTheme.typography.labelSmall.copy(color = if (bionicOn) M1caColors.OnWhite else M1caColors.TextSecondary))
                }
                GlassCapsule(selected = controller.isSpeakingReader, onClick = { controller.toggleReaderSpeech() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconsaxIcon(
                            if (controller.isSpeakingReader) IconsaxGlyph.VOLUME_SLASH else IconsaxGlyph.VOLUME_HIGH,
                            13.dp,
                            if (controller.isSpeakingReader) M1caColors.OnWhite else M1caColors.TextPrimary
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (controller.isSpeakingReader) "Stop" else "Listen", style = MaterialTheme.typography.labelSmall.copy(color = if (controller.isSpeakingReader) M1caColors.OnWhite else M1caColors.TextPrimary))
                    }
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
                    Text("Open any article or AI News story in Explore and launch Reader Mode for Bionic Speed-Reading + Local TTS Listen.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    GlassButton("Open Explore", onOpenExplore, variant = GlassButtonVariant.PrimaryWhite)
                }
            } else {
                val family = if (useSerif) LoraSerifFamily else PlusJakartaFontFamily
                Text(snap.title, style = MaterialTheme.typography.headlineMedium.copy(fontFamily = family))
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${snap.readTimeMinutes} min read • ${snap.wordCount} words", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.SkyBlueSoft))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Clip Card", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Emerald), modifier = Modifier.clickable { controller.clipActivePageToKnowledgeCard() })
                        Text("Summary", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.PureWhite), modifier = Modifier.clickable(onClick = onOpenSummary))
                    }
                }
                Spacer(Modifier.height(18.dp))
                snap.paragraphs.forEach { para ->
                    val rendered: AnnotatedString = remember(para, bionicOn) {
                        if (bionicOn) toBionicText(para) else AnnotatedString(para)
                    }
                    Text(
                        text = rendered,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = family,
                            fontSize = fontSize.sp,
                            lineHeight = (fontSize * 1.64f).sp,
                            color = M1caColors.TextPrimary.copy(alpha = if (bionicOn) 0.84f else 1f)
                        )
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

private fun toBionicText(text: String): AnnotatedString = buildAnnotatedString {
    val words = text.split(' ')
    words.forEachIndexed { idx, word ->
        if (word.length >= 2) {
            val boldLen = ((word.length * 0.45f).toInt()).coerceAtLeast(1)
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = M1caColors.PureWhite)) {
                append(word.substring(0, boldLen))
            }
            append(word.substring(boldLen))
        } else {
            append(word)
        }
        if (idx != words.lastIndex) append(' ')
    }
}
