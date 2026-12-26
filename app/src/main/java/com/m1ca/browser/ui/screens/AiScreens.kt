package com.m1ca.browser.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m1ca.browser.ai.AgentTaskStatus
import com.m1ca.browser.ai.AiChatMessage
import com.m1ca.browser.ai.AiProvider
import com.m1ca.browser.ai.CustomThemeSpec
import com.m1ca.browser.ai.M1caAiEngine
import com.m1ca.browser.browser.M1caBrowserController
import com.m1ca.browser.design.IconsaxGlyph
import com.m1ca.browser.design.IconsaxIcon
import com.m1ca.browser.design.JetBrainsMonoFamily
import com.m1ca.browser.design.LoraSerifFamily
import com.m1ca.browser.design.M1caColors
import com.m1ca.browser.design.M1caLogoMark
import com.m1ca.browser.design.M1caRadius
import com.m1ca.browser.design.M1caSpacing
import com.m1ca.browser.design.springClickable
import com.m1ca.browser.nativecore.M1caRustCore
import com.m1ca.browser.privacy.PopupShield
import com.m1ca.browser.privacy.TabIdentity
import com.m1ca.browser.ui.components.AIMessageBubble
import com.m1ca.browser.ui.components.GlassButton
import com.m1ca.browser.ui.components.GlassButtonVariant
import com.m1ca.browser.ui.components.GlassCapsule
import com.m1ca.browser.ui.components.GlassCard
import com.m1ca.browser.ui.components.GlassModal
import com.m1ca.browser.ui.components.M1caFloatingComposer
import com.m1ca.browser.ui.navigation.M1caScreen
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

@Composable
fun AiWorkspaceSegmentBar(active: M1caScreen, onSelect: (M1caScreen) -> Unit) {
    val items = listOf(
        M1caScreen.AI_CHAT to "Chat",
        M1caScreen.AI_THEME_STUDIO to "Themes",
        M1caScreen.AGENT_MODE to "Agent",
        M1caScreen.RESEARCH_MODE to "Research",
        M1caScreen.PAGE_SUMMARY to "Summary",
        M1caScreen.AGENT_TASKS to "Tasks"
    )
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (screen, label) ->
            val selected = active == screen
            GlassCapsule(
                selected = selected,
                onClick = { onSelect(screen) },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium.copy(color = if (selected) M1caColors.OnWhite else M1caColors.TextSecondary))
            }
        }
    }
}

/**
 * Claude-Inspired Editorial AI Chat Screen:
 * - Minimalist top bar with model/provider switcher pill + quick Themes, Redaction, New Chat icons
 * - Signature Claude empty greeting in Lora editorial serif ("How can I help today?") + 2x2 starter cards
 * - Full-width borderless editorial AI responses with Copy & Open actions, paired with subtle user pill bubbles
 * - Iconic floating Claude-style rounded composer snug above the keyboard (zero dead gap!)
 */
@Composable
fun AiChatScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0
    val listState = rememberLazyListState()

    var input by remember { mutableStateOf("") }
    var showRedactionModal by remember { mutableStateOf(false) }
    var showToolsModal by remember { mutableStateOf(false) }
    val activeTab = controller.activeTab
    val rev = controller.configRevision
    val provider = remember(rev) { AiProvider.fromName(controller.config.aiProvider) }
    val hasUserMessages = controller.chatMessages.any { it.isUser }

    LaunchedEffect(controller.chatMessages.size, controller.isAiThinking) {
        if (hasUserMessages && controller.chatMessages.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(controller.chatMessages.lastIndex) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .padding(horizontal = M1caSpacing.lg)
            .padding(bottom = if (isKeyboardOpen) 10.dp else M1caSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(12.dp))

        // Claude-style ultra-clean Top Bar: Model Pill (left) + minimal action icons (right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(M1caRadius.capsule))
                    .background(M1caColors.ElevatedSurface)
                    .border(0.75.dp, M1caColors.GlassBorder, RoundedCornerShape(M1caRadius.capsule))
                    .springClickable { showToolsModal = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                M1caLogoMark(height = 12.dp, tint = M1caColors.SkyBlue)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (provider == AiProvider.ON_DEVICE) "m1ca AI" else provider.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(5.dp))
                IconsaxIcon(IconsaxGlyph.ARROW_RIGHT, 11.dp, M1caColors.TextMuted)
            }

            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                ClaudeTopIconBtn(IconsaxGlyph.MAGIC_PEN, M1caColors.SkyBlue) {
                    onNavigate(M1caScreen.AI_THEME_STUDIO)
                }
                ClaudeTopIconBtn(IconsaxGlyph.SHIELD_TICK, M1caColors.Emerald) {
                    showRedactionModal = true
                }
                ClaudeTopIconBtn(IconsaxGlyph.ADD, M1caColors.TextPrimary) {
                    controller.clearAiChat()
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Conversation Body OR Iconic Claude Centered Serif Greeting
        if (!hasUserMessages) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                M1caLogoMark(height = 38.dp, tint = M1caColors.SkyBlue)
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "How can I help today?",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = LoraSerifFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 27.sp,
                        lineHeight = 34.sp
                    ),
                    textAlign = TextAlign.Center
                )
                if (activeTab != null && !activeTab.isHome) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(M1caRadius.capsule))
                            .background(M1caColors.ElevatedSurface)
                            .border(0.75.dp, M1caColors.GlassBorder, RoundedCornerShape(M1caRadius.capsule))
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconsaxIcon(IconsaxGlyph.GLOBAL, 12.dp, M1caColors.SkyBlue)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = activeTab.title.ifBlank { activeTab.currentHost.orEmpty() },
                            style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(26.dp))

                // Clean 2x2 Editorial Starter Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ClaudeStarterCard(
                        title = "Kyoto Matcha",
                        subtitle = "Generate browser theme",
                        glyph = IconsaxGlyph.MAGIC_PEN,
                        modifier = Modifier.weight(1f)
                    ) { controller.sendAiChat("Buat tema Kyoto Matcha") }
                    ClaudeStarterCard(
                        title = "Summarize",
                        subtitle = "Check clickbait & TL;DR",
                        glyph = IconsaxGlyph.DOCUMENT_TEXT,
                        modifier = Modifier.weight(1f)
                    ) { controller.sendAiChat("Check clickbait & summarize") }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ClaudeStarterCard(
                        title = "OLED Lavender",
                        subtitle = "Dark aesthetic prompt",
                        glyph = IconsaxGlyph.MOON,
                        modifier = Modifier.weight(1f)
                    ) { controller.sendAiChat("Buat tema OLED Lavender") }
                    ClaudeStarterCard(
                        title = "Privacy X-Ray",
                        subtitle = "Inspect page trackers",
                        glyph = IconsaxGlyph.SHIELD_TICK,
                        modifier = Modifier.weight(1f)
                    ) { controller.sendAiChat("Page X-Ray audit") }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(controller.chatMessages.filterIndexed { idx, m -> !(idx == 0 && !m.isUser) }, key = { it.id }) { msg ->
                    ClaudeChatEntry(
                        msg = msg,
                        onCopy = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("m1ca AI reply", msg.text))
                        },
                        onOpenUrl = msg.actionUrl?.let { url -> { onOpenUrl(url) } }
                    )
                }
                if (controller.isAiThinking) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            M1caLogoMark(height = 12.dp, tint = M1caColors.SkyBlue)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Thinking…",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = LoraSerifFamily,
                                    color = M1caColors.TextSecondary
                                )
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Iconic Claude Floating Rounded Composer
        ClaudeComposer(
            value = input,
            onValueChange = { input = it },
            providerLabel = if (provider == AiProvider.ON_DEVICE) "On-Device" else provider.displayName,
            activePageHost = activeTab?.takeIf { !it.isHome }?.currentHost,
            isBusy = controller.isAiThinking,
            onOpenTools = { showToolsModal = true },
            onOpenThemes = { onNavigate(M1caScreen.AI_THEME_STUDIO) },
            onOpenSettings = { onNavigate(M1caScreen.SETTINGS) },
            onSubmit = {
                val p = input.trim()
                if (p.isNotEmpty() && !controller.isAiThinking) {
                    input = ""
                    controller.sendAiChat(p)
                }
            }
        )
    }

    if (showToolsModal) {
        GlassModal(
            title = "AI Workspace",
            subtitle = "Switch tools or configure OpenAI, Claude, Gemini & Hermes.",
            onDismiss = { showToolsModal = false }
        ) {
            listOf(
                Triple("AI Theme Studio", "Restyle m1ca with a prompt", M1caScreen.AI_THEME_STUDIO),
                Triple("Autonomous Agent", "Run 1-tap playbooks", M1caScreen.AGENT_MODE),
                Triple("Page Summary", "Anti-clickbait & takeaways", M1caScreen.PAGE_SUMMARY),
                Triple("Research Mode", "Multi-engine brief", M1caScreen.RESEARCH_MODE),
                Triple("Agent Tasks", "Session execution log", M1caScreen.AGENT_TASKS),
                Triple("AI Provider & Keys", "OpenAI • Claude • Gemini • Hermes", M1caScreen.SETTINGS)
            ).forEach { (title, sub, dest) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(M1caRadius.sm))
                        .clickable {
                            showToolsModal = false
                            onNavigate(dest)
                        }
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        Text(sub, style = MaterialTheme.typography.labelSmall)
                    }
                    IconsaxIcon(IconsaxGlyph.ARROW_RIGHT, 13.dp, M1caColors.TextMuted)
                }
            }
        }
    }

    if (showRedactionModal) {
        val sampleText = input.ifBlank {
            controller.activePageSnapshot?.paragraphs?.take(2)?.joinToString("\n").orEmpty()
                .ifBlank { "Type a prompt or open a page to inspect what m1ca strips before sending to external AI." }
        }
        val diffText = remember(sampleText) { M1caAiEngine.buildRedactionDiffText(sampleText) }
        GlassModal(
            title = "AI Redaction Proof",
            subtitle = "URL query strings & token-shaped secrets are stripped locally before leaving your phone.",
            onDismiss = { showRedactionModal = false }
        ) {
            Text(
                text = diffText,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.TextPrimary)
            )
            Spacer(Modifier.height(12.dp))
            GlassButton("Close", { showRedactionModal = false }, Modifier.fillMaxWidth(), variant = GlassButtonVariant.PrimaryWhite)
        }
    }
}

@Composable
private fun ClaudeTopIconBtn(glyph: Char, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(M1caColors.ElevatedSurface)
            .border(0.75.dp, M1caColors.GlassBorder, CircleShape)
            .springClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        IconsaxIcon(glyph, 16.dp, tint)
    }
}

@Composable
private fun ClaudeStarterCard(
    title: String,
    subtitle: String,
    glyph: Char,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(M1caColors.ElevatedSurface)
            .border(0.75.dp, M1caColors.GlassBorder, RoundedCornerShape(16.dp))
            .springClickable(onClick = onClick)
            .padding(14.dp)
    ) {
        IconsaxIcon(glyph, 17.dp, M1caColors.SkyBlue)
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ClaudeChatEntry(
    msg: AiChatMessage,
    onCopy: () -> Unit,
    onOpenUrl: (() -> Unit)?
) {
    if (msg.isUser) {
        // Subtle right-aligned user pill (Claude iOS style)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(M1caColors.CanvasDeep)
                    .padding(horizontal = 15.dp, vertical = 11.dp)
            ) {
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyLarge.copy(color = M1caColors.TextPrimary)
                )
            }
        }
    } else {
        // Full-width borderless editorial AI response (signature Claude style!)
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                M1caLogoMark(height = 11.dp, tint = M1caColors.SkyBlue)
                Spacer(Modifier.width(7.dp))
                Text(
                    text = msg.meta.ifBlank { "m1ca AI" },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = M1caColors.TextSecondary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = msg.text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = M1caColors.TextPrimary,
                    lineHeight = 23.sp
                )
            )
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(M1caRadius.capsule))
                        .clickable(onClick = onCopy)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconsaxIcon(IconsaxGlyph.COPY, 13.dp, M1caColors.TextMuted)
                    Spacer(Modifier.width(4.dp))
                    Text("Copy", style = MaterialTheme.typography.labelSmall)
                }
                if (!msg.actionLabel.isNullOrBlank() && onOpenUrl != null) {
                    GlassCapsule(
                        selected = true,
                        onClick = onOpenUrl,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(msg.actionLabel, style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.OnWhite))
                    }
                }
            }
        }
    }
}

@Composable
private fun ClaudeComposer(
    value: String,
    onValueChange: (String) -> Unit,
    providerLabel: String,
    activePageHost: String?,
    isBusy: Boolean,
    onOpenTools: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenSettings: () -> Unit,
    onSubmit: () -> Unit
) {
    val canSend = value.isNotBlank() && !isBusy
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(M1caColors.ElevatedSurface)
            .border(0.75.dp, if (value.isNotEmpty()) M1caColors.SkyBlueBorder else M1caColors.GlassBorder, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (!activePageHost.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(M1caRadius.capsule))
                    .background(M1caColors.Canvas)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconsaxIcon(IconsaxGlyph.GLOBAL, 11.dp, M1caColors.SkyBlue)
                Spacer(Modifier.width(5.dp))
                Text(
                    text = activePageHost,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            if (value.isEmpty()) {
                Text(
                    text = "Reply to m1ca…",
                    style = MaterialTheme.typography.bodyLarge.copy(color = M1caColors.TextMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                maxLines = 5,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = M1caColors.TextPrimary),
                cursorBrush = SolidColor(M1caColors.SkyBlue),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (canSend) onSubmit() }),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(M1caColors.Canvas)
                        .springClickable(onClick = onOpenTools),
                    contentAlignment = Alignment.Center
                ) {
                    IconsaxIcon(IconsaxGlyph.ADD, 15.dp, M1caColors.TextPrimary)
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(M1caColors.Canvas)
                        .springClickable(onClick = onOpenThemes),
                    contentAlignment = Alignment.Center
                ) {
                    IconsaxIcon(IconsaxGlyph.MAGIC_PEN, 14.dp, M1caColors.SkyBlue)
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(M1caRadius.capsule))
                        .background(M1caColors.Canvas)
                        .springClickable(onClick = onOpenSettings)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = providerLabel,
                        style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (canSend) M1caColors.SkyBlue else M1caColors.CanvasDeep)
                    .springClickable(enabled = canSend, onClick = onSubmit),
                contentAlignment = Alignment.Center
            ) {
                IconsaxIcon(
                    glyph = IconsaxGlyph.ARROW_UP,
                    size = 16.dp,
                    tint = if (canSend) M1caColors.OnWhite else M1caColors.TextMuted
                )
            }
        }
    }
}

/**
 * AI Generative Theme Studio — Users describe ANY browser aesthetic in a prompt and AI (Hermes / OpenAI /
 * Claude / Gemini / Local fallback) generates & applies a live solid color + font + radius theme!
 */
@Composable
fun AiThemeStudioScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    val provider = AiProvider.fromName(controller.config.aiProvider)
    val activeTheme = controller.activeAiTheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .padding(horizontal = M1caSpacing.lg)
            .padding(bottom = M1caSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(16.dp))
        AiWorkspaceSegmentBar(active = M1caScreen.AI_THEME_STUDIO, onSelect = onNavigate)
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("AI Theme Studio", style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "Powered by ${provider.displayName} • Redesign m1ca with a prompt",
                    style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlue),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (activeTheme != null) {
                Spacer(Modifier.width(8.dp))
                GlassCapsule(selected = false, onClick = { controller.resetToDefaultTheme() }) {
                    Text("Reset", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Danger))
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        M1caFloatingComposer(
            value = prompt,
            onValueChange = { prompt = it },
            onSubmit = {
                val p = prompt
                prompt = ""
                controller.generateAndApplyAiTheme(p)
            },
            modeLabel = if (controller.isGeneratingTheme) "Styling…" else "Generate",
            onModeClick = {
                if (prompt.isNotBlank()) {
                    val p = prompt
                    prompt = ""
                    controller.generateAndApplyAiTheme(p)
                }
            },
            placeholder = "e.g. Kyoto matcha cream minimal, OLED purple neon, warm magazine paper…",
            isBusy = controller.isGeneratingTheme
        )

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "Kyoto Matcha Cream",
                "OLED Black Lavender",
                "Warm Editorial Paper Serif",
                "Sakura Pastel Minimal",
                "Cyber Terminal Mono",
                "Nordic Ice Blue"
            ).forEach { idea ->
                GlassCapsule(
                    selected = false,
                    onClick = { controller.generateAndApplyAiTheme(idea) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(idea, style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary))
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("SAVED AI THEMES (${controller.savedAiThemes.size})", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))

        if (controller.savedAiThemes.isEmpty()) {
            GlassCard {
                IconsaxIcon(IconsaxGlyph.MAGIC_PEN, 22.dp, M1caColors.SkyBlue)
                Spacer(Modifier.height(8.dp))
                Text("Create your first AI browser theme", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Type any vibe, color, or style above — or tap an inspiration pill — to instantly restyle m1ca's colors, cards, dock, and font.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(controller.savedAiThemes, key = { it.id }) { theme ->
                    AiThemeItemCard(
                        theme = theme,
                        isActive = activeTheme?.id == theme.id,
                        onApply = { controller.applyAiTheme(theme) },
                        onDelete = { controller.deleteAiTheme(theme.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AiThemeItemCard(
    theme: CustomThemeSpec,
    isActive: Boolean,
    onApply: () -> Unit,
    onDelete: () -> Unit
) {
    val swatches = listOf(theme.canvasHex, theme.surfaceHex, theme.accentHex, theme.textPrimaryHex)
    GlassCard(
        highlighted = isActive,
        contentPadding = PaddingValues(14.dp),
        onClick = onApply
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                swatches.forEach { hex ->
                    val color = runCatching {
                        Color((0xFF000000L or hex.removePrefix("#").toLong(16)).toInt())
                    }.getOrDefault(M1caColors.SkyBlue)
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(0.75.dp, M1caColors.GlassBorderStrong, CircleShape)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(theme.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${if (theme.isDark) "Dark" else "Light"} • ${theme.fontStyle} • ${theme.cornerRadiusDp}dp",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isActive) {
                IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 18.dp, M1caColors.Emerald)
                Spacer(Modifier.width(10.dp))
            }
            IconsaxIcon(IconsaxGlyph.TRASH, 16.dp, M1caColors.TextMuted, Modifier.clickable(onClick = onDelete))
        }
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
            .background(M1caColors.StudioBackdropBrush)
            .padding(horizontal = M1caSpacing.lg)
            .padding(bottom = M1caSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(16.dp))
        AiWorkspaceSegmentBar(active = M1caScreen.AGENT_MODE, onSelect = onNavigate)
        Spacer(Modifier.height(12.dp))

        Text("Autonomous Agent", style = MaterialTheme.typography.headlineMedium)
        Text("Run Rust Anti-Clickbait, Split-View, Page X-Ray & Knowledge Clips in one tap.", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(14.dp))

        M1caFloatingComposer(
            value = goal,
            onValueChange = { goal = it },
            onSubmit = { val g = goal; goal = ""; runGoal(g) },
            modeLabel = "Agent",
            onModeClick = { onNavigate(M1caScreen.AGENT_TASKS) },
            placeholder = "e.g. Check clickbait, Clip knowledge card, Launch split view…"
        )

        Spacer(Modifier.height(16.dp))
        Text("AGENT PLAYBOOKS", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(10.dp))

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val playbooks = listOf(
                Triple("Anti-Clickbait & Rust Summary", "Detect sensational titles, signal ratio & extract direct answer", "Check clickbait and summarize"),
                Triple("Clip Page to Knowledge Card", "Save clean direct answer + 3 key points offline in Library", "Clip knowledge card"),
                Triple("Launch Split-View Dual Browser", "Browse two live sites simultaneously with independent shields", "Launch split view"),
                Triple("Live Page X-Ray Inspector", "Audit scripts, iframes, localStorage & intercepted tracker hosts", "Run page x-ray audit"),
                Triple("Bionic + Podcast Reader Mode", "Strip clutter, enable Bionic reading & local TTS narration", "Open reader mode"),
                Triple("Shred Session & Rotate Seed", "Wipe all traces, cookies, caches & canvas noise seed", "Shred session now")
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
            .background(M1caColors.StudioBackdropBrush)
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
            onSubmit = { val t = topic; topic = ""; controller.runResearch(t) },
            modeLabel = "Multi-Engine",
            onModeClick = {},
            placeholder = "Enter a topic to research across engines…"
        )

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("On-Device AI", "Rust Android JNI", "Browser Privacy", "Quantum ML").forEach { preset ->
                GlassCapsule(selected = brief?.topic == preset, onClick = { controller.runResearch(preset) }) {
                    Text(preset, style = MaterialTheme.typography.labelSmall.copy(color = if (brief?.topic == preset) M1caColors.OnWhite else M1caColors.TextPrimary))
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
                Text("Type any topic above or pick a starter pill to launch curated channels.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    GlassCard(highlighted = true) {
                        Text(brief.topic, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(brief.overview, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        brief.angles.forEach { a ->
                            Text("• $a", style = MaterialTheme.typography.bodyMedium.copy(color = M1caColors.TextPrimary))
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

/**
 * Page Summary + Breakthrough Rust Anti-Clickbait & Signal-to-Noise Analyzer + Clip to Knowledge Card!
 */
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
            .background(M1caColors.StudioBackdropBrush)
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
                    if (summary?.poweredByRust == true) "Rust Native Anti-Clickbait + Summary" else "On-Device Extraction",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.Emerald)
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
            // Breakthrough Anti-Clickbait & Signal Card
            val analysis = summary.analysis
            val scoreColor = when {
                analysis.clickbaitScore >= 60 -> M1caColors.Danger
                analysis.clickbaitScore >= 35 -> M1caColors.Amber
                else -> M1caColors.Emerald
            }

            GlassCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "ANTI-CLICKBAIT SIGNAL",
                        style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlueSoft),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${analysis.verdict} (${analysis.clickbaitScore}/100)",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = scoreColor),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(analysis.directAnswer, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassCapsule(selected = true, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("${analysis.signalPercent}% signal", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.OnWhite))
                    }
                    GlassCapsule(selected = false, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("${summary.readTimeMinutes}m • ${summary.wordCount}w", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily))
                    }
                }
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
                    text = "Clip Card",
                    onClick = { controller.clipActivePageToKnowledgeCard() },
                    glyph = IconsaxGlyph.NOTE_FAVORITE,
                    variant = GlassButtonVariant.SecondaryGlass,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = "Reader",
                    onClick = { onNavigate(M1caScreen.READER_MODE) },
                    glyph = IconsaxGlyph.DOCUMENT_TEXT,
                    variant = GlassButtonVariant.PrimaryWhite,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            GlassButton(
                text = "Copy Direct Answer & Bullets",
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = "${summary.title}\n\n${analysis.directAnswer}\n\n" + summary.keyPoints.joinToString("\n") { "• $it" }
                    cm.setPrimaryClip(ClipData.newPlainText("m1ca summary", clip))
                },
                glyph = IconsaxGlyph.COPY,
                variant = GlassButtonVariant.SecondaryGlass,
                modifier = Modifier.fillMaxWidth()
            )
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
            .background(M1caColors.StudioBackdropBrush)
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
            Column(modifier = Modifier.weight(1f)) {
                Text("Agent Tasks", style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${controller.agentTasks.size} session run(s)", style = MaterialTheme.typography.bodyMedium)
            }
            if (controller.agentTasks.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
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
                Text("Run any Agent playbook or Research brief to inspect step-by-step execution here.", style = MaterialTheme.typography.bodyMedium)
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
                            Text(task.status.name, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.Emerald))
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
 * Page X-Ray & Trust Inspector — 3 clean responsive iOS tabs powered by Hermes Backend:
 * 1. Overview: DOM stats, PopupShield click-ad counter, Per-Tab Identity salt + rotate, Rule-Attributed trackers
 * 2. 3rd-Party: Live ThirdPartyMap graph (1P / 3P / BLOCKED + exact blocklist rule attribution)
 * 3. Inspect: Element picker result, per-tab Network Gate rows, Console capture & JS REPL
 */
@Composable
fun PageXRayScreen(
    controller: M1caBrowserController,
    onBack: () -> Unit,
    onOpenAdBlock: () -> Unit
) {
    var activeTabIdx by remember { mutableIntStateOf(0) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var popupBlockedCount by remember { mutableIntStateOf(0) }
    var pickedElementJson by remember { mutableStateOf("") }
    var consoleJson by remember { mutableStateOf("[]") }
    var replInput by remember { mutableStateOf("") }
    var replOutput by remember { mutableStateOf("") }

    val tab = controller.activeTab

    LaunchedEffect(tab?.url, refreshTick) {
        controller.refreshPageSnapshot()
        if (tab != null && !tab.isHome) {
            tab.webView.evaluateJavascript(PopupShield.READ_COUNT_JS) { raw ->
                runCatching {
                    val unquoted = org.json.JSONTokener(raw ?: "{}").nextValue()
                    val obj = when (unquoted) {
                        is String -> JSONObject(unquoted)
                        is JSONObject -> unquoted
                        else -> JSONObject()
                    }
                    popupBlockedCount = obj.optInt("blocked", 0)
                }
            }
            controller.readInspectedElement { json ->
                if (json.isNotBlank()) pickedElementJson = json
            }
            controller.inspectConsole { json ->
                if (json.isNotBlank()) consoleJson = json
            }
        }
    }

    val snap = controller.activePageSnapshot
    val blockedHosts = tab?.blockedHosts?.toList().orEmpty()
    val siteAllowed = controller.adBlockEngine.isSiteAllowed(tab?.currentHost)
    val mbSaved = String.format(Locale.ROOT, "%.1f MB", controller.sessionAdsBlocked * 0.085)
    val secSaved = String.format(Locale.ROOT, "%.1fs", controller.sessionAdsBlocked * 0.14)
    val thirdParty = remember(tab?.currentHost, refreshTick, controller.sessionAdsBlocked) {
        controller.thirdPartySummaryForActiveTab()
    }
    val networkRows = remember(tab?.id, refreshTick, controller.sessionAdsBlocked) {
        controller.inspectNetworkRows().asReversed().take(40)
    }
    val networkSummary = remember(tab?.id, refreshTick, controller.sessionAdsBlocked) {
        controller.inspectNetworkSummary()
    }
    val tabSalt = remember(tab?.id, refreshTick) { tab?.let { TabIdentity.saltFor(it.id) } ?: 0 }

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                    IconsaxIcon(IconsaxGlyph.ARROW_LEFT, 19.dp, M1caColors.TextPrimary)
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Page X-Ray", style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Saved $mbSaved & $secSaved", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.Emerald), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.width(8.dp))
            GlassCapsule(selected = false, onClick = { refreshTick++ }) {
                IconsaxIcon(IconsaxGlyph.REFRESH, 15.dp, M1caColors.TextPrimary)
            }
        }

        Spacer(Modifier.height(12.dp))
        // 3-tab iOS segmented bar: Overview | 3rd-Party | Inspect
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Overview", "3rd-Party (${thirdParty?.thirdPartyHosts ?: 0})", "Inspect").forEachIndexed { idx, label ->
                val selected = activeTabIdx == idx
                GlassCapsule(
                    selected = selected,
                    onClick = { activeTabIdx = idx; refreshTick++ },
                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp)
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (selected) M1caColors.OnWhite else M1caColors.TextPrimary
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        when (activeTabIdx) {
            0 -> {
                // OVERVIEW TAB
                GlassCard(highlighted = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(snap?.title ?: "No active webpage", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(snap?.url ?: "Open a site in Explore", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier.size(46.dp).clip(CircleShape).background(M1caColors.EmeraldFill),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(grade, style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.Emerald, fontWeight = FontWeight.Bold))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        XRayStat("Scripts", "${snap?.scriptCount ?: 0}")
                        XRayStat("Iframes", "${snap?.iframeCount ?: 0}")
                        XRayStat("Popups", "$popupBlockedCount")
                        XRayStat("Storage", "${snap?.storageKeyCount ?: 0}")
                    }
                }

                // Per-Tab Identity Isolation Card (Cookie Jar + Canvas Salt)
                if (tab != null) {
                    Spacer(Modifier.height(12.dp))
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("PER-TAB IDENTITY", style = MaterialTheme.typography.labelSmall)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "Isolated Jar • Salt #$tabSalt",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("Unique cookie partition & canvas fingerprint seed for this tab.", style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.width(8.dp))
                            GlassCapsule(
                                selected = false,
                                onClick = {
                                    TabIdentity.rotate(tab.id)
                                    refreshTick++
                                },
                                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text("Rotate", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlue))
                            }
                        }
                    }
                }

                // Rule-Attributed Blocked Trackers
                Spacer(Modifier.height(12.dp))
                GlassCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("BLOCKED TRACKERS & RULES", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${tab?.blockedCount ?: 0} blocked", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.Emerald))
                    }
                    Spacer(Modifier.height(10.dp))
                    if (blockedHosts.isEmpty()) {
                        Text("Clean! No third-party ad or tracker hosts detected on this page.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        blockedHosts.forEach { host ->
                            val rule = controller.adBlockEngine.ruleFor(host)
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconsaxIcon(IconsaxGlyph.SHIELD_TICK, 14.dp, M1caColors.Emerald)
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(host, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.TextPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if (rule.isNotBlank()) "Rule: $rule" else "Matched by heuristic",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                if (tab != null && !tab.isHome && !tab.currentHost.isNullOrBlank()) {
                    GlassButton(
                        text = if (siteAllowed) "Re-enable Shield for ${tab.currentHost}" else "Whitelist ${tab.currentHost}",
                        onClick = { controller.toggleAllowCurrentSite() },
                        glyph = IconsaxGlyph.SHIELD_TICK,
                        variant = GlassButtonVariant.SecondaryGlass,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                }
                GlassButton(
                    text = "Manage AdBlock Rules",
                    onClick = onOpenAdBlock,
                    glyph = IconsaxGlyph.CPU,
                    variant = GlassButtonVariant.PrimaryWhite,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            1 -> {
                // THIRD-PARTY MAP TAB
                GlassCard(highlighted = true) {
                    Text("THIRD-PARTY HOST MAP", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        XRayStat("Requests", "${thirdParty?.totalRequests ?: 0}")
                        XRayStat("3rd-Party", "${thirdParty?.thirdPartyHosts ?: 0}")
                        XRayStat("Blocked", "${thirdParty?.blockedHosts ?: 0}")
                    }
                }

                Spacer(Modifier.height(12.dp))
                val rows = thirdParty?.rows.orEmpty()
                if (rows.isEmpty()) {
                    GlassCard {
                        Text("No network graph recorded yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text("Load a webpage in Explore to see every first-party and third-party host it contacts.", style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    GlassCard {
                        rows.forEachIndexed { idx, row ->
                            val badgeColor = when {
                                row.blocked -> M1caColors.Danger
                                row.isThirdParty -> M1caColors.Amber
                                else -> M1caColors.Emerald
                            }
                            val badgeText = when {
                                row.blocked -> "BLOCKED"
                                row.isThirdParty -> "3P"
                                else -> "1P"
                            }
                            val rule = if (row.blocked) controller.adBlockEngine.ruleFor(row.host) else ""
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(badgeColor.copy(alpha = 0.14f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(badgeText, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = badgeColor, fontWeight = FontWeight.Bold))
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(row.host, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.TextPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (rule.isNotBlank()) {
                                        Text("Rule: $rule", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("${row.count}×", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily))
                            }
                            if (idx != rows.lastIndex) {
                                Box(Modifier.fillMaxWidth().height(0.5.dp).background(M1caColors.Divider))
                            }
                        }
                    }
                }
            }

            else -> {
                // INSPECT TAB (Element Picker + Network Gate + Console REPL)
                GlassCard {
                    Text("ELEMENT INSPECTOR", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassButton(
                            text = "Pick on Page",
                            onClick = {
                                controller.activateInspectMode()
                                onBack()
                            },
                            glyph = IconsaxGlyph.CODE,
                            variant = GlassButtonVariant.PrimaryWhite,
                            modifier = Modifier.weight(1f)
                        )
                        GlassButton(
                            text = "Read Pick",
                            onClick = {
                                controller.readInspectedElement { json ->
                                    pickedElementJson = json
                                }
                            },
                            variant = GlassButtonVariant.SecondaryGlass,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pickedElementJson.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        val el = remember(pickedElementJson) { runCatching { JSONObject(pickedElementJson) }.getOrNull() }
                        if (el != null) {
                            Text(
                                text = "<${el.optString("tag")}> ${el.optInt("width")}×${el.optInt("height")}px",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.SkyBlue)
                            )
                            Text(el.optString("path"), style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "display: ${el.optString("display")} • pos: ${el.optString("position")} • z: ${el.optString("zIndex")} • font: ${el.optString("fontSize")}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily)
                            )
                            val txt = el.optString("text")
                            if (txt.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(txt, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Text("Tap \"Pick on Page\", touch any element in Explore, then return here to inspect its DOM path & styles.", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                Spacer(Modifier.height(12.dp))
                GlassCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("CONSOLE & REPL", style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Refresh", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlue), modifier = Modifier.clickable {
                                controller.inspectConsole { consoleJson = it }
                            })
                            Text("Clear", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Danger), modifier = Modifier.clickable {
                                controller.clearInspectConsole()
                                consoleJson = "[]"
                                replOutput = ""
                            })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    ModalInputField("JS Expression", replInput, { replInput = it }, "document.title")
                    Spacer(Modifier.height(8.dp))
                    GlassButton(
                        text = "Evaluate JS",
                        onClick = {
                            if (replInput.isNotBlank()) {
                                controller.runConsoleExpression(replInput) { res -> replOutput = res }
                            }
                        },
                        variant = GlassButtonVariant.SecondaryGlass,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (replOutput.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("⇒ $replOutput", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.Emerald))
                    }
                    val logs = remember(consoleJson) {
                        runCatching {
                            val arr = JSONArray(consoleJson)
                            buildList {
                                for (i in 0 until arr.length()) {
                                    val o = arr.optJSONObject(i) ?: continue
                                    add(o.optString("level", "log") to o.optString("msg", ""))
                                }
                            }.takeLast(15).asReversed()
                        }.getOrDefault(emptyList())
                    }
                    if (logs.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        logs.forEach { (lvl, msg) ->
                            val col = if (lvl == "error") M1caColors.Danger else if (lvl == "warn") M1caColors.Amber else M1caColors.TextSecondary
                            Text("[$lvl] $msg", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = col), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(3.dp))
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                GlassCard {
                    Text("TAB GATE NETWORK", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(networkSummary.ifBlank { "No requests recorded." }, style = MaterialTheme.typography.bodyMedium)
                    if (networkRows.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        networkRows.take(20).forEach { entry ->
                            val col = when (entry.decision) {
                                "block" -> M1caColors.Danger
                                "upgrade" -> M1caColors.SkyBlue
                                else -> M1caColors.Emerald
                            }
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(entry.decision.uppercase(Locale.ROOT), style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = col, fontWeight = FontWeight.Bold))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.host, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.TextPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (entry.rule.isNotBlank()) {
                                        Text("Rule: ${entry.rule}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun XRayStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
