package com.m1ca.browser.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m1ca.browser.ai.AgentTaskStatus
import com.m1ca.browser.browser.M1caBrowserController
import com.m1ca.browser.design.IconsaxGlyph
import com.m1ca.browser.design.IconsaxIcon
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caSpacing
import com.m1ca.browser.nativecore.M1caRustCore
import com.m1ca.browser.ui.components.AIMessageBubble
import com.m1ca.browser.ui.components.GlassButton
import com.m1ca.browser.ui.components.GlassButtonVariant
import com.m1ca.browser.ui.components.GlassCapsule
import com.m1ca.browser.ui.components.GlassCard
import com.m1ca.browser.ui.components.M1caFloatingComposer
import com.m1ca.browser.ui.navigation.M1caScreen

@Composable
fun AiWorkspaceSegmentBar(active: M1caScreen, onSelect: (M1caScreen) -> Unit) {
    val items = listOf(
        M1caScreen.AI_CHAT to "Chat",
        M1caScreen.AGENT_MODE to "Agent",
        M1caScreen.RESEARCH_MODE to "Research",
        M1caScreen.PAGE_SUMMARY to "Summary",
        M1caScreen.AGENT_TASKS to "Tasks"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (screen, label) ->
            val selected = active == screen
            GlassCapsule(
                selected = selected,
                onClick = { onSelect(screen) },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = if (selected) M1caColors.OnWhite else M1caColors.TextSecondary
                    )
                )
            }
        }
    }
}

@Composable
fun AiChatScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val activeTab = controller.activeTab

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .padding(horizontal = M1caSpacing.lg)
            .padding(bottom = M1caSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(16.dp))
        AiWorkspaceSegmentBar(active = M1caScreen.AI_CHAT, onSelect = onNavigate)
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("m1ca AI Chat", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = if (activeTab != null && !activeTab.isHome) "Context: ${activeTab.title}" else M1caRustCore.engineLabel,
                    style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlueSoft),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            GlassCapsule(selected = false, onClick = { controller.clearAiChat() }) {
                Text("Clear", style = MaterialTheme.typography.labelSmall)
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Summarize active page", "Page X-Ray audit", "Google latest Rust news").forEach { chip ->
                GlassCapsule(selected = false, onClick = { controller.sendAiChat(chip) }, contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)) {
                    Text(chip, style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary))
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(controller.chatMessages, key = { it.id }) { msg ->
                AIMessageBubble(
                    text = msg.text,
                    isUser = msg.isUser,
                    metaLabel = msg.meta,
                    actionLabel = msg.actionLabel,
                    onActionClick = msg.actionUrl?.let { url -> { onOpenUrl(url) } }
                )
            }
            if (controller.isAiThinking) {
                item { AIMessageBubble("Thinking on-device…", false, metaLabel = "m1ca AI") }
            }
        }

        Spacer(Modifier.height(10.dp))
        M1caFloatingComposer(
            value = input,
            onValueChange = { input = it },
            onSubmit = {
                val p = input
                input = ""
                controller.sendAiChat(p)
            },
            modeLabel = if (controller.config.aiApiKey.isNotBlank()) "BYOK" else "Auto",
            onModeClick = { onNavigate(M1caScreen.AGENT_MODE) },
            placeholder = "Ask m1ca AI about this page or Google…",
            isBusy = controller.isAiThinking
        )
    }
}

@Composable
fun AgentModeScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit
) {
    var goal by remember { mutableStateOf("") }

    fun runGoal(text: String) {
        controller.executeAgentGoal(
            goal = text,
            onOpenExplore = { onNavigate(M1caScreen.BROWSER_VIEW) },
            onOpenSummary = { onNavigate(M1caScreen.PAGE_SUMMARY) },
            onOpenReader = { onNavigate(M1caScreen.READER_MODE) },
            onOpenXRay = { onNavigate(M1caScreen.PAGE_XRAY) },
            onOpenSplit = { onNavigate(M1caScreen.SPLIT_VIEW) }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .padding(horizontal = M1caSpacing.lg)
            .padding(bottom = M1caSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(16.dp))
        AiWorkspaceSegmentBar(active = M1caScreen.AGENT_MODE, onSelect = onNavigate)
        Spacer(Modifier.height(12.dp))

        Text("Autonomous Agent", style = MaterialTheme.typography.headlineMedium)
        Text("Chain live browser actions, Split-View, Page X-Ray & Rust summarization.", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(14.dp))

        M1caFloatingComposer(
            value = goal,
            onValueChange = { goal = it },
            onSubmit = {
                val g = goal
                goal = ""
                runGoal(g)
            },
            modeLabel = "Agent",
            onModeClick = { onNavigate(M1caScreen.AGENT_TASKS) },
            placeholder = "e.g. Run Page X-Ray, Launch Split View, or Open google.com…"
        )

        Spacer(Modifier.height(16.dp))
        Text("UNIQUE AGENT PLAYBOOKS", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(10.dp))

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val playbooks = listOf(
                Triple("Launch Split-View Dual Browser", "Browse two live sites simultaneously with independent shields", "Launch split view"),
                Triple("Run Live Page X-Ray Inspector", "Audit scripts, iframes, localStorage & blocked tracker hosts", "Run page x-ray audit"),
                Triple("Rust On-Device Page Summary", "Extract key takeaways locally with zero cloud upload", "Summarize active page"),
                Triple("Distraction-Free Reader Mode", "Strip visual clutter from current article into clean typography", "Open reader mode"),
                Triple("Shred Session & Rotate Fingerprint", "Wipe all traces, cookies, caches & canvas noise seed", "Shred session now")
            )
            items(playbooks) { (title, desc, cmd) ->
                GlassCard(contentPadding = PaddingValues(14.dp), onClick = { runGoal(cmd) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconsaxIcon(IconsaxGlyph.FLASH, 18.dp, M1caColors.SkyBlue)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(2.dp))
                            Text(desc, style = MaterialTheme.typography.bodyMedium)
                        }
                        IconsaxIcon(IconsaxGlyph.ARROW_RIGHT, 14.dp, M1caColors.TextMuted)
                    }
                }
            }
        }
    }
}

@Composable
fun ResearchModeScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var topic by remember { mutableStateOf("") }
    val brief = controller.currentResearchBrief

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .padding(horizontal = M1caSpacing.lg)
            .padding(bottom = M1caSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(16.dp))
        AiWorkspaceSegmentBar(active = M1caScreen.RESEARCH_MODE, onSelect = onNavigate)
        Spacer(Modifier.height(12.dp))

        Text("Research Mode", style = MaterialTheme.typography.headlineMedium)
        Text("Multi-engine research across Google, DuckDuckGo, Wikipedia & Brave.", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))

        M1caFloatingComposer(
            value = topic,
            onValueChange = { topic = it },
            onSubmit = {
                val t = topic
                topic = ""
                controller.runResearch(t)
            },
            modeLabel = "Multi-Engine",
            onModeClick = {},
            placeholder = "Enter a topic to research across engines…"
        )

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Rust Mobile Engine", "Anti-Fingerprinting", "AI Agents", "Android WebView").forEach { preset ->
                GlassCapsule(selected = brief?.topic == preset, onClick = { controller.runResearch(preset) }) {
                    Text(
                        preset,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (brief?.topic == preset) M1caColors.OnWhite else M1caColors.TextPrimary
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        if (brief == null) {
            GlassCard {
                IconsaxIcon(IconsaxGlyph.GLOBAL, 24.dp, M1caColors.SkyBlue)
                Spacer(Modifier.height(8.dp))
                Text("Start a Multi-Source Brief", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("Type any topic above or pick a starter pill. Open sources directly in Explore or Split View.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    GlassCard(highlighted = true) {
                        Text(brief.topic, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(brief.overview, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        brief.angles.forEach { angle ->
                            Text("• $angle", style = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextPrimary))
                            Spacer(Modifier.height(3.dp))
                        }
                    }
                }
                items(brief.sources) { src ->
                    GlassCard(contentPadding = PaddingValues(14.dp), onClick = { onOpenUrl(src.url) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(src.title, style = MaterialTheme.typography.titleMedium)
                                Text("${src.provider} • ${src.note}", style = MaterialTheme.typography.bodyMedium)
                            }
                            IconsaxIcon(IconsaxGlyph.ARROW_RIGHT, 15.dp, M1caColors.TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PageSummaryScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(controller.activeTab?.url) { controller.refreshPageSnapshot() }
    val summary = controller.activePageSummary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = M1caSpacing.lg)
            .padding(bottom = M1caSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(16.dp))
        AiWorkspaceSegmentBar(active = M1caScreen.PAGE_SUMMARY, onSelect = onNavigate)
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Page Summary", style = MaterialTheme.typography.headlineMedium)
                Text(
                    if (summary?.poweredByRust == true) "Accelerated by Rust Native Core" else "100% On-Device Extraction",
                    style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Emerald)
                )
            }
            GlassCapsule(selected = false, onClick = { controller.refreshPageSnapshot() }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconsaxIcon(IconsaxGlyph.REFRESH, 14.dp, M1caColors.TextPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("Refresh", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary))
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        if (summary != null) {
            GlassCard(highlighted = true) {
                Text(summary.title, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(summary.url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassCapsule(selected = true, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("${summary.readTimeMinutes} min read", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.OnWhite))
                    }
                    GlassCapsule(selected = false, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("${summary.wordCount} words", style = MaterialTheme.typography.labelSmall)
                    }
                    GlassCapsule(selected = false, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("${summary.linkCount} links", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("TL;DR", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlueSoft))
                Spacer(Modifier.height(4.dp))
                Text(summary.tldr, style = MaterialTheme.typography.bodyLarge)
            }

            if (summary.keyPoints.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                GlassCard {
                    Text("KEY TAKEAWAYS", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlueSoft))
                    Spacer(Modifier.height(8.dp))
                    summary.keyPoints.forEach { pt ->
                        Text("• $pt", style = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextPrimary))
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    text = "Copy",
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Summary", "${summary.title}\n\n${summary.tldr}"))
                    },
                    glyph = IconsaxGlyph.COPY,
                    variant = GlassButtonVariant.SecondaryGlass,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = "Reader Mode",
                    onClick = { onNavigate(M1caScreen.READER_MODE) },
                    glyph = IconsaxGlyph.DOCUMENT_TEXT,
                    variant = GlassButtonVariant.PrimaryWhite,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun AgentTasksScreen(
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
        AiWorkspaceSegmentBar(active = M1caScreen.AGENT_TASKS, onSelect = onNavigate)
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Agent Tasks", style = MaterialTheme.typography.headlineMedium)
                Text("${controller.agentTasks.size} recorded run(s)", style = MaterialTheme.typography.bodyMedium)
            }
            if (controller.agentTasks.isNotEmpty()) {
                GlassCapsule(selected = false, onClick = { controller.clearAgentTasks() }) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        if (controller.agentTasks.isEmpty()) {
            GlassCard {
                Text("No tasks recorded yet", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("Execute any Agent playbook or Research brief to see step-by-step execution logs here.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = M1caSpacing.FloatingNavClearance)
            ) {
                items(controller.agentTasks, key = { it.id }) { task ->
                    GlassCard(highlighted = task.status == AgentTaskStatus.RUNNING) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(task.goal, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(task.status.name, style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Emerald))
                        }
                        Spacer(Modifier.height(8.dp))
                        task.steps.forEach { step ->
                            Text("✓ $step", style = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextPrimary))
                            Spacer(Modifier.height(2.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(task.summary, style = MaterialTheme.typography.bodyMedium)
                        if (!task.targetUrl.isNullOrBlank() && task.targetUrl.startsWith("http")) {
                            Spacer(Modifier.height(10.dp))
                            GlassCapsule(selected = true, onClick = { onOpenUrl(task.targetUrl) }) {
                                Text("Open Destination", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.OnWhite))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Unique Dedicated Page: Live Page X-Ray Inspector — inspects active DOM scripts, iframes, storage,
 * blocked tracker domains, and computes live Privacy Grade.
 */
@Composable
fun PageXRayScreen(
    controller: M1caBrowserController,
    onBack: () -> Unit,
    onOpenAdBlock: () -> Unit
) {
    LaunchedEffect(controller.activeTab?.url) { controller.refreshPageSnapshot() }
    val snap = controller.activePageSnapshot
    val tab = controller.activeTab
    val blockedHosts = tab?.blockedHosts?.toList().orEmpty()
    val grade = when {
        tab == null || tab.isHome -> "A+"
        !tab.isHttps -> "C"
        (snap?.iframeCount ?: 0) > 4 -> "B+"
        else -> "A+"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = M1caSpacing.lg, vertical = M1caSpacing.lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    IconsaxIcon(IconsaxGlyph.ARROW_LEFT, 19.dp, M1caColors.TextPrimary)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Page X-Ray", style = MaterialTheme.typography.headlineMedium)
                    Text("Live DOM & tracker telemetry scanner", style = MaterialTheme.typography.bodyMedium)
                }
            }
            GlassCapsule(selected = false, onClick = { controller.refreshPageSnapshot() }) {
                IconsaxIcon(IconsaxGlyph.REFRESH, 15.dp, M1caColors.TextPrimary)
            }
        }

        Spacer(Modifier.height(16.dp))

        GlassCard(highlighted = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(snap?.title ?: "No active webpage", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(snap?.url ?: "Open a site in Explore", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(M1caColors.EmeraldFill),
                    contentAlignment = Alignment.Center
                ) {
                    Text(grade, style = MaterialTheme.typography.titleLarge.copy(color = M1caColors.Emerald, fontWeight = FontWeight.Bold))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                XRayStat("Scripts", "${snap?.scriptCount ?: 0}")
                XRayStat("Iframes", "${snap?.iframeCount ?: 0}")
                XRayStat("Images", "${snap?.imageCount ?: 0}")
                XRayStat("Storage", "${snap?.storageKeyCount ?: 0}")
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("INTERCEPTED TRACKERS ON PAGE", style = MaterialTheme.typography.labelSmall)
                Text("${tab?.blockedCount ?: 0} blocked", style = MaterialTheme.typography.labelMedium.copy(color = M1caColors.Emerald))
            }
            Spacer(Modifier.height(10.dp))
            if (blockedHosts.isEmpty()) {
                Text("Clean! No third-party ad or tracker hosts detected on this page.", style = MaterialTheme.typography.bodyMedium)
            } else {
                blockedHosts.forEach { host ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconsaxIcon(IconsaxGlyph.SHIELD_TICK, 14.dp, M1caColors.Emerald)
                        Spacer(Modifier.width(8.dp))
                        Text(host, style = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextPrimary))
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        GlassButton(
            text = "Manage AdBlock Rules",
            onClick = onOpenAdBlock,
            glyph = IconsaxGlyph.SHIELD_TICK,
            variant = GlassButtonVariant.PrimaryWhite,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun XRayStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
