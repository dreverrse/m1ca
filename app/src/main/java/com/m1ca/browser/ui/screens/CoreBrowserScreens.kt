package com.m1ca.browser.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.m1ca.browser.browser.M1caBrowserController
import com.m1ca.browser.data.Bookmark
import com.m1ca.browser.data.LiveFeedsEngine
import com.m1ca.browser.data.TabSpace
import com.m1ca.browser.design.IconsaxGlyph
import com.m1ca.browser.design.IconsaxIcon
import com.m1ca.browser.design.JetBrainsMonoFamily
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caLogoBadge
import com.m1ca.browser.design.M1caLogoMark
import com.m1ca.browser.design.M1caMotionTokens
import com.m1ca.browser.design.M1caRadius
import com.m1ca.browser.design.M1caSpacing
import com.m1ca.browser.design.SearchEngineBadge
import com.m1ca.browser.design.SmokedGlassBox
import com.m1ca.browser.design.WeatherConditionIcon
import com.m1ca.browser.design.rememberReducedMotion
import com.m1ca.browser.design.springClickable
import com.m1ca.browser.design.tr
import com.m1ca.browser.privacy.ContainerStore
import com.m1ca.browser.privacy.PageDryRun
import com.m1ca.browser.privacy.SearchEngine
import com.m1ca.browser.privacy.TabIdentity
import kotlinx.coroutines.delay
import com.m1ca.browser.ui.components.BrowserTabCard
import com.m1ca.browser.ui.components.BrowserToolbar
import com.m1ca.browser.ui.components.GlassBottomSheet
import com.m1ca.browser.ui.components.GlassButton
import com.m1ca.browser.ui.components.GlassButtonVariant
import com.m1ca.browser.ui.components.GlassCapsule
import com.m1ca.browser.ui.components.GlassCard
import com.m1ca.browser.ui.components.GlassModal
import com.m1ca.browser.ui.components.GlassSearchBar
import com.m1ca.browser.ui.components.M1caBorderBeam
import com.m1ca.browser.ui.components.M1caBorderBeamVariant
import com.m1ca.browser.ui.navigation.M1caScreen

private val AI_PLACEHOLDER_PROMPTS = listOf(
    "Ask anything or explore the web…",
    "Design a Kyoto matcha theme…",
    "Summarize today's AI research…",
    "Compare Rust and Go speeds…",
    "Build an OLED lavender theme…",
    "Explain quantum error correction…",
    "Browse anything with zero trackers…"
)

/**
 * Pure Clean Centered iPhone Home Screen:
 * - Top bar: Auto-Detect Weather pill + Dark/Light toggle + Burn
 * - Dead-Center Hero: PURE transparent m1ca stepped-M logo (NO text) + Centered Search Bar with
 *   directly clickable Search Engine switcher + live animated AI typewriter placeholder!
 * - Zero default shortcut clutter (YouTube, DuckDuckGo, GitHub, Google removed)
 */
@Composable
fun HomeScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit,
    onOpenUrl: (String) -> Unit,
    onSearchActiveChanged: (Boolean) -> Unit = {}
) {
    val rev = controller.configRevision
    val cfg = controller.config
    val weather = controller.weather
    val currentEngine = remember(rev) { cfg.searchEngine }
    val focusManager = LocalFocusManager.current

    var searchQuery by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var showEnginePicker by remember { mutableStateOf(false) }
    var showCityModal by remember { mutableStateOf(false) }
    var showBurnModal by remember { mutableStateOf(false) }

    LaunchedEffect(isSearchFocused, searchQuery) {
        onSearchActiveChanged(isSearchFocused || searchQuery.isNotEmpty())
    }

    // Smooth random AI typewriter placeholder animation (pauses automatically while user types)
    var animatedPlaceholder by remember { mutableStateOf("") }
    LaunchedEffect(searchQuery.isEmpty()) {
        if (searchQuery.isNotEmpty()) return@LaunchedEffect
        var idx = (System.currentTimeMillis() % AI_PLACEHOLDER_PROMPTS.size).toInt()
        while (true) {
            val target = AI_PLACEHOLDER_PROMPTS[idx % AI_PLACEHOLDER_PROMPTS.size]
            for (c in 1..target.length) {
                animatedPlaceholder = target.substring(0, c)
                delay(42L)
            }
            delay(1900L)
            for (c in target.length downTo 0) {
                animatedPlaceholder = target.substring(0, c)
                delay(22L)
            }
            delay(260L)
            idx = (idx + 1) % AI_PLACEHOLDER_PROMPTS.size
        }
    }

    val pinnedBookmarks = controller.bookmarks.filter { it.pinnedToHome }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                focusManager.clearFocus()
                showEnginePicker = false
            }
    ) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewportHeight)
                .padding(horizontal = M1caSpacing.xl)
        ) {
            Spacer(Modifier.height(14.dp))

            // Clean Top Row: Auto-Detect Weather Pill (left) + Dark/Light & Burn buttons (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(M1caRadius.capsule))
                        .background(M1caColors.ElevatedSurface)
                        .border(0.75.dp, M1caColors.GlassBorder, RoundedCornerShape(M1caRadius.capsule))
                        .springClickable { showCityModal = true }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WeatherConditionIcon(
                        weatherCode = weather.weatherCode,
                        isDay = weather.isDay,
                        size = 24.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${weather.temperatureC}°",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Spacer(Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = weather.city,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = weather.condition,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (controller.tabs.any { !it.isHome } || controller.tabs.size > 1) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(M1caColors.ElevatedSurface)
                            .border(0.75.dp, M1caColors.GlassBorder, CircleShape)
                            .springClickable { onNavigate(M1caScreen.TAB_MANAGER) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(21.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.3.dp, M1caColors.TextPrimary, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (controller.tabs.size > 99) ":D" else "${controller.tabs.size}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = M1caColors.TextPrimary,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(M1caColors.ElevatedSurface)
                        .border(0.75.dp, M1caColors.GlassBorder, CircleShape)
                        .springClickable { controller.toggleDarkMode() },
                    contentAlignment = Alignment.Center
                ) {
                    IconsaxIcon(
                        glyph = if (controller.isDarkMode) IconsaxGlyph.SUN else IconsaxGlyph.MOON,
                        size = 18.dp,
                        tint = M1caColors.SkyBlue
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(M1caColors.ElevatedSurface)
                        .border(0.75.dp, M1caColors.GlassBorder, CircleShape)
                        .springClickable { showBurnModal = true },
                    contentAlignment = Alignment.Center
                ) {
                    IconsaxIcon(IconsaxGlyph.BROOM, 18.dp, M1caColors.Danger)
                }
            }

            // Vertically center the Pure Logo + Search Bar cleanly on every screen size
            Spacer(Modifier.weight(1f))

            // PURE transparent stepped-M m1ca logo (ZERO background, ZERO text label!)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                M1caLogoMark(height = 56.dp, tint = M1caColors.TextPrimary)
            }

            Spacer(Modifier.height(26.dp))

            // Centered Clean Solid Search Bar with Libraries.dev line beam when actively querying
            val reducedMotion = rememberReducedMotion()
            M1caBorderBeam(
                active = isSearchFocused && searchQuery.isNotBlank(),
                variant = M1caBorderBeamVariant.LINE,
                cornerRadius = M1caRadius.capsule,
                strength = 0.8f,
                modifier = Modifier.fillMaxWidth()
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(M1caRadius.capsule))
                    .background(M1caColors.ElevatedSurface)
                    .border(
                        width = if (showEnginePicker || searchQuery.isNotEmpty()) 1.2.dp else 0.75.dp,
                        color = if (showEnginePicker || searchQuery.isNotEmpty()) M1caColors.SkyBlue else M1caColors.GlassBorder,
                        shape = RoundedCornerShape(M1caRadius.capsule)
                    )
                    .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(M1caRadius.capsule))
                        .background(M1caColors.Canvas)
                        .springClickable { showEnginePicker = !showEnginePicker }
                        .padding(start = 5.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SearchEngineBadge(engine = currentEngine, size = 26.dp)
                    Spacer(Modifier.width(5.dp))
                    IconsaxIcon(
                        glyph = if (showEnginePicker) IconsaxGlyph.ARROW_UP else IconsaxGlyph.ARROW_RIGHT,
                        size = 11.dp,
                        tint = M1caColors.TextSecondary
                    )
                }

                Spacer(Modifier.width(10.dp))

                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = if (animatedPlaceholder.isEmpty()) "│" else "$animatedPlaceholder│",
                            style = MaterialTheme.typography.bodyLarge.copy(color = M1caColors.TextMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = M1caColors.TextPrimary),
                        cursorBrush = SolidColor(M1caColors.SkyBlue),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                if (searchQuery.isNotBlank()) {
                                    val target = searchQuery
                                    searchQuery = ""
                                    showEnginePicker = false
                                    focusManager.clearFocus()
                                    onOpenUrl(target)
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isSearchFocused = it.isFocused }
                    )
                }

                if (searchQuery.isNotEmpty()) {
                    IconsaxIcon(
                        glyph = IconsaxGlyph.CLOSE,
                        size = 16.dp,
                        tint = M1caColors.TextSecondary,
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .clickable {
                                searchQuery = ""
                                focusManager.clearFocus()
                            }
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(M1caColors.SkyBlue)
                            .springClickable {
                                val target = searchQuery
                                searchQuery = ""
                                showEnginePicker = false
                                focusManager.clearFocus()
                                onOpenUrl(target)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        IconsaxIcon(IconsaxGlyph.ARROW_UP, 16.dp, M1caColors.OnWhite)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(M1caColors.Canvas)
                            .springClickable { controller.isSearchOverlayOpen = true },
                        contentAlignment = Alignment.Center
                    ) {
                        IconsaxIcon(IconsaxGlyph.SEARCH, 16.dp, M1caColors.SkyBlue)
                    }
                }
            }
            }

            // Inline Search Engine Switcher (asymmetric Transitions.dev open/close curve)
            AnimatedVisibility(
                visible = showEnginePicker,
                enter = M1caMotionTokens.dropdownEnter(reducedMotion),
                exit = M1caMotionTokens.dropdownExit(reducedMotion)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SearchEngine.entries.forEach { engine ->
                            val active = engine == currentEngine
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(M1caRadius.capsule))
                                    .background(if (active) M1caColors.SkyBlue else M1caColors.ElevatedSurface)
                                    .border(0.75.dp, if (active) M1caColors.SkyBlue else M1caColors.GlassBorder, RoundedCornerShape(M1caRadius.capsule))
                                    .springClickable {
                                        cfg.searchEngine = engine
                                        controller.bumpConfigRevision()
                                        showEnginePicker = false
                                    }
                                    .padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SearchEngineBadge(engine = engine, size = 22.dp)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = engine.displayName,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = if (active) M1caColors.OnWhite else M1caColors.TextPrimary
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Only show user-pinned custom bookmarks if the user explicitly pinned any (otherwise 100% clean!)
            if (pinnedBookmarks.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    pinnedBookmarks.forEach { bm ->
                        CustomIosBookmarkShortcut(bookmark = bm) { onOpenUrl(bm.url) }
                    }
                }
            }

            Spacer(Modifier.weight(1.25f))
            Spacer(Modifier.height(M1caSpacing.FloatingNavClearance))
        }
    }

    if (showCityModal) {
        GlassModal(
            title = "Weather Location",
            subtitle = "Auto-detects your city without GPS, or pick manually.",
            onDismiss = { showCityModal = false }
        ) {
            val isAuto = cfg.weatherCity.equals(LiveFeedsEngine.AUTO_CITY, true)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(M1caRadius.sm))
                    .clickable {
                        controller.setWeatherCity(LiveFeedsEngine.AUTO_CITY)
                        showCityModal = false
                    }
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto Detect (Recommended)", style = MaterialTheme.typography.titleMedium)
                    Text("Current: ${weather.city} • ${weather.temperatureC}°C", style = MaterialTheme.typography.labelSmall)
                }
                if (isAuto) {
                    GlassCapsule(
                        selected = false,
                        onClick = {
                            controller.setWeatherCity(LiveFeedsEngine.AUTO_CITY)
                            showCityModal = false
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text("Refresh", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlue))
                    }
                    Spacer(Modifier.width(6.dp))
                    IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 18.dp, M1caColors.Emerald)
                }
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(M1caColors.Divider))
            LiveFeedsEngine.CITY_PRESETS.forEach { preset ->
                val selected = !isAuto && preset.name.equals(weather.city, true)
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

    if (showBurnModal) {
        GlassModal(
            title = "Burn Session?",
            subtitle = "Clears all open tabs, cookies, cache, and history immediately.",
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
private fun CustomIosBookmarkShortcut(
    bookmark: Bookmark,
    onClick: () -> Unit
) {
    val initial = bookmark.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "M"
    Column(
        modifier = Modifier
            .width(60.dp)
            .springClickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(M1caColors.ElevatedSurface)
                .border(0.75.dp, M1caColors.GlassBorder, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleLarge.copy(
                    color = M1caColors.SkyBlue,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = bookmark.title,
            style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextSecondary),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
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
    var isDryRunning by remember { mutableStateOf(false) }
    var dryRunReport by remember { mutableStateOf<PageDryRun.Report?>(null) }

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

    // Zero-glitch translucent frosted glass overlay adapted to Light & Dark mode
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.SearchOverlayScrim.copy(alpha = 0.86f))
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
                        contentPadding = PaddingValues(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SearchEngineBadge(engine = engine, size = 20.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                engine.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (active) M1caColors.OnWhite else M1caColors.TextPrimary
                                )
                            )
                        }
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
                                M1caLogoMark(height = 13.dp, tint = M1caColors.SkyBlue)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Ask m1ca AI", style = MaterialTheme.typography.titleMedium)
                                    Text("Analyze or research \"${query.trim()}\" privately", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    if (query.trim().contains(".") && !query.trim().contains(" ")) {
                        item {
                            GlassCard(
                                contentPadding = PaddingValues(14.dp),
                                onClick = {
                                    if (!isDryRunning) {
                                        val raw = query.trim()
                                        val target = if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) raw else "https://$raw"
                                        isDryRunning = true
                                        controller.dryRunUrl(target) { rep ->
                                            dryRunReport = rep
                                            isDryRunning = false
                                        }
                                    }
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconsaxIcon(IconsaxGlyph.RADAR, 17.dp, M1caColors.Emerald)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            if (isDryRunning) "Running Dry-Run Preview…" else "Dry-Run Privacy Preview",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            dryRunReport?.summary() ?: "Check trackers & HTTPS upgrades before opening",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (matchingBookmarks.isNotEmpty()) {
                    item { Text("Bookmarks", style = MaterialTheme.typography.labelMedium) }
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
                    item { Text("Session history", style = MaterialTheme.typography.labelMedium) }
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
    val density = LocalDensity.current
    val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0
    var showToolsSheet by remember { mutableStateOf(false) }
    var showBoostSheet by remember { mutableStateOf(false) }
    var showContainerSheet by remember { mutableStateOf(false) }
    var muteUiTick by remember { mutableStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
    ) {
        // Non-overlapping solid pill top toolbar — never covers Google search input or website headers,
        // and smoothly auto-hides while typing inside a webpage!
        val browserReducedMotion = rememberReducedMotion()
        AnimatedVisibility(
            visible = !controller.immersiveMode && !(isKeyboardOpen && !controller.isFindBarVisible),
            enter = M1caMotionTokens.panelEnter(browserReducedMotion),
            exit = M1caMotionTokens.panelExit(browserReducedMotion)
        ) {
            BrowserToolbar(
                displayUrl = if (tab == null || tab.isHome) "" else (tab.currentHost ?: tab.url),
                isHttps = tab?.isHttps ?: true,
                blockedCount = tab?.blockedCount ?: 0,
                tabCount = controller.tabs.size,
                canGoBack = tab?.canGoBack ?: false,
                zapModeActive = controller.zapModeActive,
                isLoading = controller.isActiveTabLoading(),
                onBack = { controller.goBack() },
                onHome = { onNavigate(M1caScreen.HOME) },
                onAddressClick = { controller.isSearchOverlayOpen = true },
                onReload = { controller.reloadActiveTabRobust() },
                onStop = { controller.stopLoadingActiveTab() },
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
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(M1caRadius.capsule))
                    .background(M1caColors.ElevatedSurface)
                    .border(0.75.dp, M1caColors.SkyBlueBorder, RoundedCornerShape(M1caRadius.capsule))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = M1caColors.SkyBlue,
                trackColor = M1caColors.CanvasDeep.copy(alpha = 0.5f)
            )
        }

        if (controller.isFindBarVisible) {
            SmokedGlassBox(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(M1caRadius.capsule),
                surfaceColor = M1caColors.SmokeGlassStrong,
                borderColor = M1caColors.GlassBorderStrong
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

        if (controller.loginSuggestions.isNotEmpty() && tab != null && !tab.isHome) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 3.dp)
                    .clip(RoundedCornerShape(M1caRadius.capsule))
                    .background(M1caColors.ElevatedSurface)
                    .border(0.75.dp, M1caColors.SkyBlueBorder, RoundedCornerShape(M1caRadius.capsule))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconsaxIcon(IconsaxGlyph.LOCK, 14.dp, M1caColors.SkyBlue)
                Text(
                    text = "Fill:",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = M1caColors.TextSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                controller.loginSuggestions.forEach { cred ->
                    GlassCapsule(
                        selected = true,
                        onClick = { controller.fillSavedLogin(cred) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = cred.username.ifBlank { cred.host },
                            style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.OnWhite),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Webpage viewport sits strictly below the top bar so top inputs (like Google Search) are NEVER occluded!
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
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
                // Key on tab.id + tab.webView so thawed background tabs always mount their fresh WebView!
                val currentWebView = tab.webView
                key(tab.id, currentWebView) {
                    WebViewHostBox(
                        webView = currentWebView,
                        onAttached = { tab.flushDeferredLoadIfAttached() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (tab != null && !tab.isHome && tab.progress in 1..25) {
                GlassCapsule(
                    selected = false,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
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
    }

    if (showToolsSheet) {
        val isSaved = tab != null && !tab.isHome && controller.isUrlBookmarked(tab.url)
        val siteAllowed = controller.adBlockEngine.isSiteAllowed(tab?.currentHost)
        val isMuted = remember(muteUiTick, tab?.id) { controller.isActiveTabMuted() }
        val activeContainer = remember(tab?.containerId) { controller.containerStore.find(tab?.containerId) }

        GlassBottomSheet(title = tr("Alat Halaman m1ca", "m1ca Page Tools"), onDismiss = { showToolsSheet = false }) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolTile(tr("Muat Ulang", "Reload"), IconsaxGlyph.REFRESH, Modifier.weight(1f)) {
                    showToolsSheet = false; controller.reloadActiveTabRobust()
                }
                ToolTile(if (isSaved) tr("Tersimpan", "Saved") else "Bookmark", IconsaxGlyph.BOOKMARK, Modifier.weight(1f)) {
                    showToolsSheet = false; controller.toggleBookmarkForActiveTab()
                }
                ToolTile(if (isMuted) tr("Bunyikan", "Unmute") else tr("Bisukan", "Mute"), if (isMuted) IconsaxGlyph.VOLUME_HIGH else IconsaxGlyph.VOLUME_SLASH, Modifier.weight(1f)) {
                    controller.toggleMuteActiveTab()
                    muteUiTick++
                    showToolsSheet = false
                }
                ToolTile(tr("Bagikan", "Share"), IconsaxGlyph.SHARE, Modifier.weight(1f)) {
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
                ToolTile(tr("Mode Baca", "Reader"), IconsaxGlyph.BOOK, Modifier.weight(1f)) {
                    showToolsSheet = false
                    controller.refreshPageSnapshot()
                    onNavigate(M1caScreen.READER_MODE)
                }
                ToolTile(tr("Tanya AI", "Ask AI"), IconsaxGlyph.CPU, Modifier.weight(1f)) {
                    showToolsSheet = false
                    controller.refreshPageSnapshot()
                    onNavigate(M1caScreen.AI_CHAT)
                }
            }
            Spacer(Modifier.height(10.dp))
            SheetRow(tr("Ke Beranda", "Go to Home"), IconsaxGlyph.HOME) {
                showToolsSheet = false
                onNavigate(M1caScreen.HOME)
            }
            SheetRow(tr("Unduhan (Turbo IDM)", "Downloads (Turbo IDM)"), IconsaxGlyph.DOWNLOAD) {
                showToolsSheet = false
                onNavigate(M1caScreen.DOWNLOADS)
            }
            SheetRow(
                "${tr("Container Profil", "Container Profile")}: ${activeContainer?.name ?: "Personal"}",
                IconsaxGlyph.LAYER
            ) {
                showToolsSheet = false
                showContainerSheet = true
            }
            SheetRow(tr("Site Boosts (CSS/JS Situs)", "Site Boosts (Per-Site CSS/JS)"), IconsaxGlyph.BRUSH) {
                showToolsSheet = false
                showBoostSheet = true
            }
            SheetRow(tr("Inspeksi Elemen (DevTools)", "Inspect Element (DevTools)"), IconsaxGlyph.CODE) {
                showToolsSheet = false
                controller.activateInspectMode()
            }
            SheetRow(
                if (controller.zapModeActive) tr("Element Zapper: AKTIF", "Element Zapper: ON") else tr("Element Zapper (Hapus Iklan)", "Element Zapper (Erase Ads)"),
                IconsaxGlyph.FLASH
            ) {
                showToolsSheet = false
                controller.toggleZapMode()
            }
            SheetRow(tr("Cari di Halaman", "Find in Page"), IconsaxGlyph.SEARCH) {
                showToolsSheet = false; controller.isFindBarVisible = true
            }
            SheetRow(
                if (controller.config.smartWebDarkMode) tr("Mode Gelap Web: AKTIF", "Smart Web Dark Mode: ON") else tr("Mode Gelap Web: MATI", "Smart Web Dark Mode: OFF"),
                IconsaxGlyph.MOON
            ) {
                showToolsSheet = false
                controller.config.smartWebDarkMode = !controller.config.smartWebDarkMode
                controller.applyPrivacySettings(reloadActive = false)
            }
            SheetRow(
                if (controller.immersiveMode) tr("Keluar Layar Penuh", "Exit Immersive Mode") else tr("Baca Layar Penuh", "Immersive Fullscreen Reading"),
                IconsaxGlyph.MAXIMIZE
            ) {
                showToolsSheet = false; controller.toggleImmersiveMode()
            }
            if (tab != null && !tab.isHome && !tab.currentHost.isNullOrBlank()) {
                SheetRow(
                    if (siteAllowed) tr("Aktifkan AdBlock di ${tab.currentHost}", "Re-enable AdBlock on ${tab.currentHost}") else tr("Izinkan ${tab.currentHost} di AdBlock", "Whitelist ${tab.currentHost} in AdBlock"),
                    IconsaxGlyph.SHIELD_TICK
                ) {
                    showToolsSheet = false; controller.toggleAllowCurrentSite()
                }
            }
            SheetRow(
                if (controller.config.desktopMode) tr("Mode Desktop: AKTIF", "Desktop Mode: ON") else tr("Mode Desktop: MATI", "Desktop Mode: OFF"),
                IconsaxGlyph.MONITOR
            ) {
                showToolsSheet = false
                controller.config.desktopMode = !controller.config.desktopMode
                controller.applyPrivacySettings(reloadActive = true)
            }
            SheetRow(tr("Salin URL Bersih", "Copy Clean URL"), IconsaxGlyph.COPY) {
                showToolsSheet = false
                val url = tab?.url.orEmpty()
                if (url.isNotEmpty()) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("URL", url))
                }
            }
            Spacer(Modifier.height(8.dp))
            GlassButton(
                text = tr("Hapus Sesi & Bersihkan Data", "Burn Session & Wipe Data"),
                onClick = { showToolsSheet = false; controller.shredSession() },
                glyph = IconsaxGlyph.BROOM,
                variant = GlassButtonVariant.Danger,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showContainerSheet) {
        val containers = controller.containers()
        GlassModal(
            title = tr("Container Profil", "Container Profiles"),
            subtitle = tr("Pisahkan cookie & sesi tab ini ke profil container terisolasi.", "Isolate this tab's cookies & identity inside a separate container."),
            onDismiss = { showContainerSheet = false }
        ) {
            containers.forEach { c ->
                val isCurrent = (tab?.containerId ?: ContainerStore.DEFAULT_ID) == c.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(M1caRadius.sm))
                        .clickable {
                            controller.assignActiveTabToContainer(c.id)
                            showContainerSheet = false
                        }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color(c.color)))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (c.ephemeral) tr("Sementara (hapus saat tutup)", "Ephemeral") else tr("Persisten", "Persistent"), style = MaterialTheme.typography.labelSmall)
                    }
                    if (isCurrent) IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 17.dp, M1caColors.Emerald)
                }
            }
            Spacer(Modifier.height(10.dp))
            GlassButton(tr("Tutup", "Close"), { showContainerSheet = false }, Modifier.fillMaxWidth(), variant = GlassButtonVariant.SecondaryGlass)
        }
    }

    if (showBoostSheet) {
        val hostDefault = tab?.currentHost.orEmpty().removePrefix("www.")
        var boostHost by remember(hostDefault) { mutableStateOf(hostDefault) }
        var boostCss by remember { mutableStateOf("") }
        var boostJs by remember { mutableStateOf("") }
        val boosts = controller.boostStore.boosts.toList()
        val boostRev = controller.boostStore.revision
        GlassModal(
            title = tr("Site Boosts (CSS/JS)", "Site Boosts (CSS/JS)"),
            subtitle = tr("Ubah tampilan atau skrip situs secara permanen dengan CSS/JS milikmu.", "Customize any site with your own persistent CSS & JavaScript."),
            onDismiss = { showBoostSheet = false }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlassCapsule(selected = false, onClick = { boostCss = "body { font-size: 18px !important; line-height: 1.7 !important; }" }, contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp)) {
                    Text(tr("Font Besar", "Larger Text"), style = MaterialTheme.typography.labelSmall)
                }
                GlassCapsule(selected = false, onClick = { boostCss = "[class*='cookie'],[id*='cookie'],[class*='consent']{display:none!important;}" }, contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp)) {
                    Text(tr("Hapus Cookie Banner", "Hide Cookie Banner"), style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.height(8.dp))
            ModalInputField("Domain", boostHost, { boostHost = it }, "example.com")
            Spacer(Modifier.height(8.dp))
            ModalInputField("Custom CSS", boostCss, { boostCss = it }, "body { font-size: 18px; }")
            Spacer(Modifier.height(8.dp))
            ModalInputField("Custom JS (opsional)", boostJs, { boostJs = it }, "console.log('boost');")
            Spacer(Modifier.height(10.dp))
            GlassButton(
                text = tr("Simpan & Terapkan", "Save & Apply"),
                onClick = {
                    if (boostHost.isNotBlank() && (boostCss.isNotBlank() || boostJs.isNotBlank())) {
                        controller.addBoost(boostHost, boostCss, boostJs)
                        controller.reapplyBoostsInActiveTab()
                        boostCss = ""; boostJs = ""
                    }
                },
                enabled = boostHost.isNotBlank() && (boostCss.isNotBlank() || boostJs.isNotBlank()),
                glyph = IconsaxGlyph.BRUSH,
                variant = GlassButtonVariant.PrimaryWhite,
                modifier = Modifier.fillMaxWidth()
            )
            if (boosts.isNotEmpty() && boostRev >= 0) {
                Spacer(Modifier.height(12.dp))
                Text("${tr("BOOST AKTIF", "ACTIVE BOOSTS")} (${boosts.size})", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(6.dp))
                boosts.forEach { b ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(b.hostPattern, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (b.enabled) tr("Aktif", "Enabled") else tr("Nonaktif", "Paused"), style = MaterialTheme.typography.labelSmall)
                        }
                        GlassCapsule(
                            selected = b.enabled,
                            onClick = {
                                controller.setBoostEnabled(b.id, !b.enabled)
                                controller.reapplyBoostsInActiveTab()
                            },
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(if (b.enabled) "ON" else "OFF", style = MaterialTheme.typography.labelSmall.copy(color = if (b.enabled) M1caColors.OnWhite else M1caColors.TextSecondary))
                        }
                        Spacer(Modifier.width(8.dp))
                        IconsaxIcon(IconsaxGlyph.TRASH, 15.dp, M1caColors.Danger, Modifier.clickable { controller.removeBoost(b.id) })
                    }
                }
            }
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
            if (topTab != null) {
                val topWv = topTab.webView
                key(topTab.id, topWv) {
                    WebViewHostBox(topWv, onAttached = { topTab.flushDeferredLoadIfAttached() }, modifier = Modifier.fillMaxSize())
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(M1caColors.GlassBorderStrong))
        SplitPaneBar("Pane 2", bottomTab?.currentHost ?: bottomTab?.url.orEmpty()) {
            paneUrlInput = bottomTab?.url.orEmpty(); editingPane = 2
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (bottomTab != null) {
                val bottomWv = bottomTab.webView
                key(bottomTab.id, bottomWv) {
                    WebViewHostBox(bottomWv, onAttached = { bottomTab.flushDeferredLoadIfAttached() }, modifier = Modifier.fillMaxSize())
                }
            }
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
    onOpenTab: (isHomeTab: Boolean) -> Unit,
    onBack: () -> Unit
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
        Spacer(Modifier.height(14.dp))

        // Clean Chrome-style Top Bar: Back + New Tab pill + Tab count + Burn All
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(M1caColors.ElevatedSurface)
                        .border(0.75.dp, M1caColors.GlassBorder, CircleShape)
                        .springClickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    IconsaxIcon(IconsaxGlyph.ARROW_LEFT, 18.dp, M1caColors.TextPrimary)
                }
                Spacer(Modifier.width(10.dp))
                GlassCapsule(
                    selected = true,
                    onClick = {
                        controller.createTab(space = selectedSpace ?: TabSpace.FOCUS, switchTo = true)
                        onOpenTab(true)
                    },
                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconsaxIcon(IconsaxGlyph.ADD, 15.dp, M1caColors.OnWhite)
                        Spacer(Modifier.width(5.dp))
                        Text("New Tab", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.OnWhite))
                    }
                }
            }

            Spacer(Modifier.width(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${controller.tabs.size} tab",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        color = M1caColors.TextSecondary
                    ),
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(M1caColors.ElevatedSurface)
                        .border(0.75.dp, M1caColors.GlassBorder, CircleShape)
                        .springClickable { confirmBurn = true },
                    contentAlignment = Alignment.Center
                ) {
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
            GlassCapsule(
                selected = selectedSpace == null,
                onClick = { selectedSpace = null },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    "All (${controller.tabs.size})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (selectedSpace == null) M1caColors.OnWhite else M1caColors.TextSecondary
                    )
                )
            }
            TabSpace.entries.forEach { sp ->
                val active = selectedSpace == sp
                GlassCapsule(
                    selected = active,
                    onClick = { selectedSpace = sp },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        sp.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (active) M1caColors.OnWhite else M1caColors.TextSecondary
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Chrome-style 2-Column Visual Tab Card Grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            gridItemsIndexed(visibleTabs, key = { _, pair -> pair.second.id }) { _, (realIdx, tab) ->
                val displayTitle = if (tab.isHome) tr("Tab Baru", "New Tab") else (if (tab.frozen) tab.frozenTitle else tab.title).ifBlank { tab.currentHost ?: "Tab" }
                val displayUrl = if (tab.frozen) (tab.frozenUrl ?: tab.url) else tab.url
                val tabContainer = controller.containerStore.find(tab.containerId)
                ChromeStyleTabCard(
                    title = displayTitle,
                    host = if (tab.isHome) tr("Halaman Awal", "Start Page") else (tab.currentHost ?: displayUrl),
                    url = displayUrl,
                    spaceName = tabContainer?.takeIf { it.id != ContainerStore.DEFAULT_ID }?.name ?: tab.space.label,
                    containerColor = tabContainer?.takeIf { it.id != ContainerStore.DEFAULT_ID }?.color,
                    isHome = tab.isHome,
                    isFrozen = tab.frozen,
                    isMuted = tab.muted,
                    isActive = realIdx == controller.activeTabIndex,
                    isHttps = tab.isHttps,
                    blockedCount = tab.blockedCount,
                    identitySalt = TabIdentity.saltFor(tab.id),
                    onSelect = {
                        controller.selectTab(realIdx)
                        onOpenTab(tab.isHome)
                    },
                    onClose = { controller.closeTab(realIdx) }
                )
            }
        }
    }

    if (confirmBurn) {
        GlassModal("Close & Burn All Tabs?", { confirmBurn = false }, subtitle = "Destroys every tab and shreds all cookies, cache & history.") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Cancel", { confirmBurn = false }, Modifier.weight(1f), variant = GlassButtonVariant.SecondaryGlass)
                GlassButton("Burn All", { confirmBurn = false; controller.shredSession(); onOpenTab(true) }, Modifier.weight(1f), glyph = IconsaxGlyph.BROOM, variant = GlassButtonVariant.Danger)
            }
        }
    }
}

@Composable
private fun ChromeStyleTabCard(
    title: String,
    host: String,
    url: String,
    spaceName: String,
    containerColor: Int?,
    isHome: Boolean,
    isFrozen: Boolean,
    isMuted: Boolean,
    isActive: Boolean,
    isHttps: Boolean,
    blockedCount: Int,
    identitySalt: Int,
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    val cardShape = RoundedCornerShape(18.dp)
    val initial = host.removePrefix("www.").firstOrNull()?.uppercaseChar()?.toString() ?: "M"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(192.dp)
            .clip(cardShape)
            .background(M1caColors.ElevatedSurface)
            .border(
                width = if (isActive) 2.dp else 0.75.dp,
                color = if (isActive) M1caColors.SkyBlue else M1caColors.GlassBorder,
                shape = cardShape
            )
            .springClickable(onClick = onSelect)
            .padding(8.dp)
    ) {
        // Chrome Card Header: Lock + Title + Close X
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconsaxIcon(
                glyph = if (isHome) IconsaxGlyph.HOME else if (isHttps) IconsaxGlyph.LOCK else IconsaxGlyph.UNLOCK,
                size = 12.dp,
                tint = if (isActive) M1caColors.SkyBlue else if (isHttps) M1caColors.Emerald else M1caColors.Amber
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = M1caColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(M1caColors.CanvasDeep)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                IconsaxIcon(IconsaxGlyph.CLOSE, 12.dp, M1caColors.TextSecondary)
            }
        }

        Spacer(Modifier.height(6.dp))

        // Chrome Card Webpage Preview Area
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(M1caColors.Canvas)
                .border(0.5.dp, M1caColors.Divider, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (isHome) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        M1caLogoMark(height = 22.dp, tint = M1caColors.TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text("Start Page", style = MaterialTheme.typography.labelSmall)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (isActive) M1caColors.SkyBlueFill else M1caColors.ElevatedSurface)
                            .border(0.75.dp, if (isActive) M1caColors.SkyBlueBorder else M1caColors.GlassBorder, CircleShape),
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
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = host,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            color = M1caColors.TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val pathPreview = url.substringAfter(host, "").take(28)
                    if (pathPreview.isNotBlank() && pathPreview != "/") {
                        Text(
                            text = pathPreview,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                color = M1caColors.TextMuted
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Bottom Mini Status Strip inside Card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (containerColor != null) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Color(containerColor)))
                        Spacer(Modifier.width(4.dp))
                    }
                    if (isMuted) {
                        IconsaxIcon(IconsaxGlyph.VOLUME_SLASH, 11.dp, M1caColors.Amber)
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = if (isFrozen) "Sleeping • $spaceName" else "$spaceName • #$identitySalt",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            color = if (isFrozen) M1caColors.SkyBlue else M1caColors.TextMuted
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (blockedCount > 0) {
                    Text(
                        text = "${blockedCount}×",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            color = M1caColors.Emerald,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
