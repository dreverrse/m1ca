package com.obsidian.browser.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.obsidian.browser.ai.AgentTaskStatus
import com.obsidian.browser.browser.ObsidianBrowserController
import com.obsidian.browser.design.ObsidianColors
import com.obsidian.browser.design.ObsidianIcons
import com.obsidian.browser.design.ObsidianSpacing
import com.obsidian.browser.ui.components.AIAgentComposer
import com.obsidian.browser.ui.components.AIMessageBubble
import com.obsidian.browser.ui.components.GlassButton
import com.obsidian.browser.ui.components.GlassButtonVariant
import com.obsidian.browser.ui.components.GlassCapsule
import com.obsidian.browser.ui.components.GlassCard
import com.obsidian.browser.ui.navigation.ObsidianScreen

@Composable
fun AiWorkspaceSegmentBar(active: ObsidianScreen, onSelect: (ObsidianScreen) -> Unit) {
    val items = listOf(
        ObsidianScreen.AI_CHAT to "Chat",
        ObsidianScreen.AGENT_MODE to "Agent",
        ObsidianScreen.RESEARCH_MODE to "Research",
        ObsidianScreen.PAGE_SUMMARY to "Summary",
        ObsidianScreen.AGENT_TASKS to "Tasks"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (screen, label) ->
            GlassCapsule(
                selected = active == screen,
                onClick = { onSelect(screen) },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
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
 * Screen 11: AI Chat
 */
@Composable
fun AiChatScreen(
    controller: ObsidianBrowserController,
    onNavigate: (ObsidianScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val activeTab = controller.activeTab

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .padding(horizontal = ObsidianSpacing.lg)
            .padding(bottom = ObsidianSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(18.dp))
        AiWorkspaceSegmentBar(active = ObsidianScreen.AI_CHAT, onSelect = onNavigate)
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("AI Chat", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = if (activeTab != null && !activeTab.isHome) {
                        "Context: ${activeTab.title}"
                    } else {
                        "100% private on-device assistant"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlue),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            GlassCapsule(selected = false, onClick = { controller.clearAiChat() }) {
                Text("Clear", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.TextSecondary))
            }
        }

        Spacer(Modifier.height(10.dp))

        // Quick prompt chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "Summarize active page",
                "Audit privacy status",
                "Search privacy news"
            ).forEach { chip ->
                GlassCapsule(
                    selected = false,
                    onClick = { controller.sendAiChat(chip) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(chip, style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.TextPrimary))
                }
            }
        }

        Spacer(Modifier.height(12.dp))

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
                item {
                    AIMessageBubble(
                        text = "Analyzing on-device…",
                        isUser = false,
                        metaLabel = "Obsidian AI"
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        AIAgentComposer(
            value = input,
            onValueChange = { input = it },
            onSend = {
                val prompt = input
                input = ""
                controller.sendAiChat(prompt)
            },
            isProcessing = controller.isAiThinking,
            placeholder = "Ask about this page, privacy, or search…"
        )
    }
}

/**
 * Screen 12: Agent Mode
 */
@Composable
fun AgentModeScreen(
    controller: ObsidianBrowserController,
    onNavigate: (ObsidianScreen) -> Unit
) {
    var goal by remember { mutableStateOf("") }

    fun runGoal(text: String) {
        controller.executeAgentGoal(
            goal = text,
            onOpenExplore = { onNavigate(ObsidianScreen.BROWSER_VIEW) },
            onOpenSummary = { onNavigate(ObsidianScreen.PAGE_SUMMARY) },
            onOpenReader = { onNavigate(ObsidianScreen.READER_MODE) }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .padding(horizontal = ObsidianSpacing.lg)
            .padding(bottom = ObsidianSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(18.dp))
        AiWorkspaceSegmentBar(active = ObsidianScreen.AGENT_MODE, onSelect = onNavigate)
        Spacer(Modifier.height(14.dp))

        Text("Agent Mode", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Execute real browser actions autonomously — navigation, extraction, privacy audits, and session shredding.",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(14.dp))

        AIAgentComposer(
            value = goal,
            onValueChange = { goal = it },
            onSend = {
                val g = goal
                goal = ""
                runGoal(g)
            },
            placeholder = "e.g. Open wikipedia.org, Summarize page, or Audit privacy…"
        )

        Spacer(Modifier.height(16.dp))
        Text("ONE-TAP AGENT PLAYBOOKS", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val playbooks = listOf(
                Triple("Summarize Current Webpage", "Extract DOM paragraphs & build key takeaways locally", "Summarize active page"),
                Triple("Launch Clean Reader Mode", "Strip clutter from active page into distraction-free reading", "Open Reader Mode"),
                Triple("Run Privacy Shield Audit", "Verify AdBlock, HTTPS-Only, WebRTC & Anti-FP telemetry", "Audit privacy shield"),
                Triple("Open Private Wikipedia Search", "Navigate securely with DNT, Sec-GPC & tracking stripper", "Open https://en.wikipedia.org"),
                Triple("Shred Session & Rotate Identity", "Wipe cookies, storage, history & canvas noise seed", "Shred session now")
            )
            items(playbooks) { (title, desc, command) ->
                GlassCard(
                    contentPadding = PaddingValues(14.dp),
                    onClick = { runGoal(command) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(ObsidianIcons.Bolt, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(2.dp))
                            Text(desc, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            if (controller.agentTasks.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("LATEST EXECUTION", style = MaterialTheme.typography.labelSmall)
                        Text(
                            "All Tasks",
                            style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlue),
                            modifier = Modifier.clickable { onNavigate(ObsidianScreen.AGENT_TASKS) }
                        )
                    }
                }
                val latest = controller.agentTasks.first()
                item {
                    GlassCard(highlighted = true, contentPadding = PaddingValues(14.dp)) {
                        Text(latest.goal, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(latest.summary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/**
 * Screen 13: Research Mode
 */
@Composable
fun ResearchModeScreen(
    controller: ObsidianBrowserController,
    onNavigate: (ObsidianScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var topic by remember { mutableStateOf("") }
    val brief = controller.currentResearchBrief

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .padding(horizontal = ObsidianSpacing.lg)
            .padding(bottom = ObsidianSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(18.dp))
        AiWorkspaceSegmentBar(active = ObsidianScreen.RESEARCH_MODE, onSelect = onNavigate)
        Spacer(Modifier.height(14.dp))

        Text("Research Mode", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Build a multi-source, zero-tracking investigation brief across independent indexes.",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(14.dp))

        AIAgentComposer(
            value = topic,
            onValueChange = { topic = it },
            onSend = {
                val t = topic
                topic = ""
                controller.runResearch(t)
            },
            placeholder = "Enter a topic to research privately…"
        )

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Browser Fingerprinting", "Android Privacy", "Local LLMs", "Zero-Knowledge Proofs").forEach { preset ->
                GlassCapsule(
                    selected = brief?.topic == preset,
                    onClick = { controller.runResearch(preset) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(preset, style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.TextPrimary))
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (brief == null) {
            GlassCard {
                Icon(ObsidianIcons.Globe, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(26.dp))
                Spacer(Modifier.height(10.dp))
                Text("Start a Private Research Brief", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Type any subject above or tap a starter topic. Liquid Obsidian generates curated zero-tracking channels you can inspect directly in Explore.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    GlassCard(highlighted = true) {
                        Text(brief.topic, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(brief.overview, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        brief.angles.forEach { angle ->
                            Text(
                                text = "• $angle",
                                style = MaterialTheme.typography.bodyMedium.copy(color = ObsidianColors.TextPrimary)
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
                item {
                    Text("ZERO-TRACKING SOURCES", style = MaterialTheme.typography.labelSmall)
                }
                items(brief.sources) { source ->
                    GlassCard(
                        contentPadding = PaddingValues(14.dp),
                        onClick = { onOpenUrl(source.url) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(source.title, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(2.dp))
                                Text("${source.provider} • ${source.note}", style = MaterialTheme.typography.bodyMedium)
                            }
                            Spacer(Modifier.width(8.dp))
                            Icon(ObsidianIcons.Forward, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 14: Page Summary (real live on-device extraction from active WebView)
 */
@Composable
fun PageSummaryScreen(
    controller: ObsidianBrowserController,
    onNavigate: (ObsidianScreen) -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(controller.activeTab?.url) {
        controller.refreshPageSnapshot()
    }
    val summary = controller.activePageSummary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianColors.DeepBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ObsidianSpacing.lg)
            .padding(bottom = ObsidianSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(18.dp))
        AiWorkspaceSegmentBar(active = ObsidianScreen.PAGE_SUMMARY, onSelect = onNavigate)
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Page Summary", style = MaterialTheme.typography.headlineMedium)
                Text("Extracted locally on-device • zero cloud upload", style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlue))
            }
            GlassCapsule(selected = false, onClick = { controller.refreshPageSnapshot() }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(ObsidianIcons.Reload, null, tint = ObsidianColors.IceBlue, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Refresh", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.TextPrimary))
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (summary != null) {
            GlassCard(highlighted = true) {
                Text(summary.title, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(summary.url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassCapsule(selected = true, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
                        Text("${summary.readTimeMinutes} min read", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.IceBlueBright))
                    }
                    GlassCapsule(selected = false, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
                        Text("${summary.wordCount} words", style = MaterialTheme.typography.labelSmall)
                    }
                    GlassCapsule(selected = false, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
                        Text("${summary.linkCount} links", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("TL;DR", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.IceBlue))
                Spacer(Modifier.height(4.dp))
                Text(summary.tldr, style = MaterialTheme.typography.bodyLarge)
            }

            if (summary.keyPoints.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                GlassCard {
                    Text("KEY TAKEAWAYS", style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.IceBlue))
                    Spacer(Modifier.height(10.dp))
                    summary.keyPoints.forEach { pt ->
                        Text("• $pt", style = MaterialTheme.typography.bodyMedium.copy(color = ObsidianColors.TextPrimary))
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            if (summary.headings.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                GlassCard {
                    Text("DOCUMENT OUTLINE", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(8.dp))
                    summary.headings.forEach { h ->
                        Text("— $h", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    text = "Copy Summary",
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val text = "${summary.title}\n\n${summary.tldr}\n\n" +
                            summary.keyPoints.joinToString("\n") { "• $it" }
                        cm.setPrimaryClip(ClipData.newPlainText("Summary", text))
                    },
                    icon = ObsidianIcons.Copy,
                    variant = GlassButtonVariant.Secondary,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = "Reader Mode",
                    onClick = { onNavigate(ObsidianScreen.READER_MODE) },
                    icon = ObsidianIcons.Reader,
                    variant = GlassButtonVariant.Primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Screen 15: Agent Tasks
 */
@Composable
fun AgentTasksScreen(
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
        AiWorkspaceSegmentBar(active = ObsidianScreen.AGENT_TASKS, onSelect = onNavigate)
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Agent Tasks", style = MaterialTheme.typography.headlineMedium)
                Text("${controller.agentTasks.size} session task(s)", style = MaterialTheme.typography.bodyMedium)
            }
            if (controller.agentTasks.isNotEmpty()) {
                GlassCapsule(selected = false, onClick = { controller.clearAgentTasks() }) {
                    Text("Clear Log", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (controller.agentTasks.isEmpty()) {
            GlassCard {
                Text("No agent tasks recorded yet", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Run any playbook in Agent Mode or start a brief in Research Mode to inspect step-by-step execution here.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(12.dp))
                GlassButton(
                    text = "Open Agent Mode",
                    onClick = { onNavigate(ObsidianScreen.AGENT_MODE) },
                    icon = ObsidianIcons.Bolt
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = ObsidianSpacing.FloatingNavClearance)
            ) {
                items(controller.agentTasks, key = { it.id }) { task ->
                    GlassCard(highlighted = task.status == AgentTaskStatus.RUNNING) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(task.goal, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            GlassCapsule(
                                selected = task.status == AgentTaskStatus.COMPLETED,
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    task.status.name,
                                    style = MaterialTheme.typography.labelSmall.copy(color = ObsidianColors.IceBlueBright)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        task.steps.forEach { step ->
                            Text("✓ $step", style = MaterialTheme.typography.bodyMedium.copy(color = ObsidianColors.TextPrimary))
                            Spacer(Modifier.height(3.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(task.summary, style = MaterialTheme.typography.bodyMedium)
                        if (!task.targetUrl.isNullOrBlank() && task.targetUrl.startsWith("http")) {
                            Spacer(Modifier.height(10.dp))
                            GlassCapsule(selected = true, onClick = { onOpenUrl(task.targetUrl) }) {
                                Text("Open Destination", style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlueBright))
                            }
                        }
                    }
                }
            }
        }
    }
}
