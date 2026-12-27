package com.m1ca.browser.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.m1ca.browser.design.M1caStrings
import com.m1ca.browser.design.springClickable
import com.m1ca.browser.design.tr
import com.m1ca.browser.privacy.AdBlockEngine
import com.m1ca.browser.privacy.DevToolsBridge
import com.m1ca.browser.privacy.PopupShield
import com.m1ca.browser.privacy.RequestGate
import com.m1ca.browser.privacy.StreamAdShield
import com.m1ca.browser.privacy.TabIdentity
import com.m1ca.browser.ui.components.GlassButton
import com.m1ca.browser.ui.components.GlassButtonVariant
import com.m1ca.browser.ui.components.GlassCapsule
import com.m1ca.browser.ui.components.GlassCard
import com.m1ca.browser.ui.components.GlassModal
import com.m1ca.browser.ui.components.GlassToggle
import com.m1ca.browser.ui.navigation.M1caScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Locale

private class ChatAttachment(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val uploadMimeType: String,
    val sizeBytes: Long,
    val isImage: Boolean,
    val thumbnail: ImageBitmap?,
    val textSnippet: String?,
    val binaryBytes: ByteArray?,
    val tooLarge: Boolean
)

private val STANDARD_IMAGE_MIMES = setOf("image/jpeg", "image/png", "image/webp", "image/gif")

private fun readBytesCapped(context: Context, uri: Uri, maxBytes: Int): ByteArray? {
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val n = stream.read(buf)
                if (n <= 0) break
                total += n
                if (total > maxBytes) return@runCatching null
                out.write(buf, 0, n)
            }
            out.toByteArray()
        }
    }.getOrNull()
}

private fun compressImageToUnderCap(context: Context, uri: Uri, maxBytes: Int): Pair<ByteArray, String>? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxDim / sample > 1600) sample *= 2

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: return@runCatching null
        try {
            for (quality in listOf(85, 70, 55)) {
                val baos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                val bytes = baos.toByteArray()
                if (bytes.size <= maxBytes) return@runCatching bytes to "image/jpeg"
            }
            null
        } finally {
            bmp.recycle()
        }
    }.getOrNull()
}

private fun loadChatAttachment(context: Context, uri: Uri): ChatAttachment {
    var name = "attachment"
    var size = 0L
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (nIdx >= 0) name = c.getString(nIdx) ?: name
                if (sIdx >= 0) size = c.getLong(sIdx)
            }
        }
    }
    val rawMime = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.ROOT)
    val isImage = rawMime.startsWith("image/") ||
        listOf(".png", ".jpg", ".jpeg", ".webp", ".gif", ".heic", ".bmp").any { name.endsWith(it, ignoreCase = true) }

    val thumb: ImageBitmap? = if (isImage) {
        runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
            }
        }.getOrNull()
    } else null

    val isTextLike = !isImage && (
        rawMime.startsWith("text/") ||
            rawMime.contains("json") ||
            rawMime.contains("xml") ||
            listOf(".txt", ".md", ".kt", ".java", ".py", ".js", ".ts", ".rs", ".json", ".csv", ".html", ".css", ".xml", ".yaml", ".yml", ".toml", ".sh").any {
                name.endsWith(it, ignoreCase = true)
            }
        )
    val snippet: String? = if (isTextLike) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { r ->
                r.readText().take(3500)
            }
        }.getOrNull()
    } else null

    val maxCap = M1caAiEngine.MAX_ATTACHMENT_BYTES
    var uploadMime = rawMime.ifBlank {
        when {
            name.endsWith(".png", true) -> "image/png"
            name.endsWith(".webp", true) -> "image/webp"
            name.endsWith(".gif", true) -> "image/gif"
            name.endsWith(".pdf", true) -> "application/pdf"
            isImage -> "image/jpeg"
            else -> "application/octet-stream"
        }
    }
    var binaryBytes: ByteArray? = null
    var tooLarge = false

    if (isImage) {
        val raw = if (uploadMime in STANDARD_IMAGE_MIMES) readBytesCapped(context, uri, maxCap) else null
        if (raw != null && raw.isNotEmpty()) {
            binaryBytes = raw
            if (size <= 0L) size = raw.size.toLong()
        } else {
            val compressed = compressImageToUnderCap(context, uri, maxCap)
            if (compressed != null) {
                binaryBytes = compressed.first
                uploadMime = compressed.second
                size = compressed.first.size.toLong()
            } else {
                tooLarge = true
            }
        }
    } else if (!isTextLike) {
        val raw = readBytesCapped(context, uri, maxCap)
        if (raw != null && raw.isNotEmpty()) {
            binaryBytes = raw
            if (size <= 0L) size = raw.size.toLong()
        } else {
            tooLarge = true
        }
    }

    return ChatAttachment(
        uri = uri,
        name = name,
        mimeType = rawMime.ifBlank { uploadMime },
        uploadMimeType = uploadMime,
        sizeBytes = size,
        isImage = isImage,
        thumbnail = thumb,
        textSnippet = snippet,
        binaryBytes = binaryBytes,
        tooLarge = tooLarge
    )
}

private enum class AiComposerMode { CHAT, AGENT, RESEARCH }

/**
 * Single Unified Ask-Grade + Claude-Editorial Pro AI Workspace:
 * - True multi-turn Cloud AI (OpenAI / Claude / Gemini / OpenRouter / Groq / DeepSeek / Hermes) with 1024-token replies,
 *   Context Awareness toggle, persistent local AI Memory/Instructions, and Redaction Proof
 * - Real Browser Agent mode with step-by-step Checkpoint logs & Research Brief mode
 * - Checkpoint "Rewind" & "Retry" on every turn (inspired by thisisask.com)
 * - '+' Multimodal File & Vision Image Upload (4 MB auto-compressed JPEG + source code text extraction)
 * - Inline AI Provider quick-switch & AI Theme Studio + Reset modal (zero star icons!)
 */
@Composable
fun AiChatScreen(
    controller: M1caBrowserController,
    onNavigate: (M1caScreen) -> Unit,
    onOpenUrl: (String) -> Unit,
    openThemesOnLaunch: Boolean = false,
    onTypingActiveChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0
    val listState = rememberLazyListState()

    // Global AI Master Toggle (Ask-style privacy control)
    if (!M1caStrings.aiMasterEnabled) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(M1caColors.Canvas)
                .padding(horizontal = M1caSpacing.xl)
                .padding(bottom = M1caSpacing.FloatingNavClearance),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            M1caLogoMark(height = 38.dp, tint = M1caColors.TextMuted)
            Spacer(Modifier.height(16.dp))
            Text(
                text = tr("m1ca AI Sedang Nonaktif", "m1ca AI is Paused"),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = tr(
                    "Semua fitur AI dimatikan secara global. Aktifkan kembali kapan saja di sini atau di Pengaturan.",
                    "All AI features are globally disabled. Turn them back on anytime here or in Settings."
                ),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            GlassButton(
                text = tr("Aktifkan m1ca AI", "Enable m1ca AI"),
                onClick = { M1caStrings.setAiMasterEnabled(context, true) },
                glyph = IconsaxGlyph.CPU,
                variant = GlassButtonVariant.PrimaryWhite
            )
        }
        return
    }

    var input by remember { mutableStateOf("") }
    var composerMode by remember { mutableStateOf(AiComposerMode.CHAT) }
    var isComposerFocused by remember { mutableStateOf(false) }
    var attachment by remember { mutableStateOf<ChatAttachment?>(null) }
    var isLoadingAttachment by remember { mutableStateOf(false) }
    var isLocalAiBusy by remember { mutableStateOf(false) }
    var thinkingLabel by remember { mutableStateOf("") }
    var showMemoryModal by remember { mutableStateOf(false) }
    var showProviderModal by remember { mutableStateOf(false) }
    var showThemesModal by remember { mutableStateOf(openThemesOnLaunch) }
    var themePromptInput by remember { mutableStateOf("") }

    val isTypingActive = isComposerFocused || isKeyboardOpen || input.isNotEmpty()
    LaunchedEffect(isTypingActive) {
        onTypingActiveChanged(isTypingActive)
    }
    DisposableEffect(Unit) {
        onDispose { onTypingActiveChanged(false) }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            isLoadingAttachment = true
            scope.launch {
                val loaded = withContext(Dispatchers.IO) { loadChatAttachment(context, uri) }
                attachment = loaded
                isLoadingAttachment = false
            }
        }
    }

    val activeTab = controller.activeTab
    val rev = controller.configRevision
    val provider = remember(rev) { AiProvider.fromName(controller.config.aiProvider) }
    val hasCloudAi = remember(rev) { provider != AiProvider.ON_DEVICE && controller.config.aiApiKey.isNotBlank() }
    val isThinking = controller.isAiThinking || isLocalAiBusy
    val visibleMessages = controller.chatMessages.filterIndexed { idx, m -> !(idx == 0 && !m.isUser) }
    val hasUserMessages = visibleMessages.any { it.isUser }

    LaunchedEffect(visibleMessages.size, isThinking) {
        if (hasUserMessages && visibleMessages.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(visibleMessages.lastIndex) }
        }
    }

    fun dispatchPrompt(rawText: String, att: ChatAttachment? = null, mode: AiComposerMode = composerMode) {
        val text = rawText.trim()
        if (text.isEmpty() && att == null) return
        if (isThinking || isLoadingAttachment) return

        // 1. AGENT MODE — real multi-step browser execution with step-by-step checkpoint trace!
        if (mode == AiComposerMode.AGENT && att == null) {
            controller.chatMessages.add(AiChatMessage(text = text, isUser = true, meta = tr("Agent", "Agent")))
            isLocalAiBusy = true
            thinkingLabel = tr("Menjalankan tugas browser…", "Running browser agent…")
            var targetScreen: M1caScreen? = null
            var targetLabel: String? = null
            controller.executeAgentGoal(
                goal = text,
                onOpenExplore = { targetScreen = M1caScreen.BROWSER_VIEW; targetLabel = tr("Buka Halaman", "Open Page") },
                onOpenSummary = { targetScreen = null; targetLabel = null },
                onOpenReader = { targetScreen = M1caScreen.READER_MODE; targetLabel = tr("Buka Mode Baca", "Open Reader Mode") },
                onOpenXRay = { targetScreen = M1caScreen.PAGE_XRAY; targetLabel = tr("Buka Page X-Ray", "Open Page X-Ray") },
                onOpenSplit = { targetScreen = M1caScreen.SPLIT_VIEW; targetLabel = tr("Buka Split View", "Open Split View") }
            )
            scope.launch {
                delay(240)
                val latest = controller.agentTasks.firstOrNull()
                val stepsText = latest?.steps?.joinToString("\n") { "✓ $it" }.orEmpty()
                val summary = latest?.summary.orEmpty().ifBlank { tr("Tugas selesai dijalankan.", "Task completed.") }
                val body = if (stepsText.isNotBlank()) "$stepsText\n\n$summary" else summary
                controller.chatMessages.add(
                    AiChatMessage(
                        text = body,
                        isUser = false,
                        meta = tr("m1ca Agent • Checkpoint", "m1ca Agent • Checkpoint"),
                        actionLabel = targetLabel ?: latest?.targetUrl?.let { tr("Buka Tautan", "Open Link") },
                        actionUrl = latest?.targetUrl
                    )
                )
                isLocalAiBusy = false
                thinkingLabel = ""
                if (targetScreen == M1caScreen.SPLIT_VIEW || targetScreen == M1caScreen.READER_MODE || targetScreen == M1caScreen.PAGE_XRAY) {
                    onNavigate(targetScreen!!)
                }
            }
            return
        }

        // 2. RESEARCH MODE — multi-engine research brief right in the chat stream!
        if (mode == AiComposerMode.RESEARCH && att == null) {
            controller.chatMessages.add(AiChatMessage(text = text, isUser = true, meta = tr("Riset", "Research")))
            controller.runResearch(text)
            val brief = controller.currentResearchBrief
            if (brief != null) {
                val angles = brief.angles.joinToString("\n") { "• $it" }
                val sourcesList = brief.sources.joinToString("\n") { "→ ${it.provider}: ${it.note}" }
                controller.chatMessages.add(
                    AiChatMessage(
                        text = "${brief.overview}\n\n${tr("Sudut Riset:", "Research Angles:")}\n$angles\n\n${tr("Sumber Multi-Mesin:", "Multi-Engine Sources:")}\n$sourcesList",
                        isUser = false,
                        meta = tr("m1ca Riset", "m1ca Research"),
                        actionLabel = tr("Buka Sumber Utama", "Open Primary Source"),
                        actionUrl = brief.sources.firstOrNull()?.url
                    )
                )
            }
            return
        }

        // 3. MULTIMODAL BINARY / IMAGE ATTACHMENT PATH
        if (att != null && att.textSnippet == null) {
            val userAsk = text.ifBlank {
                if (att.isImage) tr("Analisis dan jelaskan gambar ini secara detail.", "Analyze and describe this image in detail.")
                else tr("Analisis file yang dilampirkan ini.", "Analyze this attached file.")
            }
            val label = if (att.isImage) "[${tr("Gambar", "Image")}: ${att.name}]" else "[File: ${att.name}]"

            if (att.tooLarge || att.binaryBytes == null || att.binaryBytes.isEmpty()) {
                controller.chatMessages.add(AiChatMessage(text = "$label\n$userAsk", isUser = true, meta = tr("Anda", "You")))
                controller.chatMessages.add(
                    AiChatMessage(
                        text = tr(
                            "File \"${att.name}\" melebihi batas 4 MB untuk lampiran multimodal.",
                            "File \"${att.name}\" exceeds the 4 MB multimodal attachment limit."
                        ),
                        isUser = false,
                        meta = "m1ca AI"
                    )
                )
                return
            }

            if (!hasCloudAi) {
                controller.chatMessages.add(AiChatMessage(text = "$label\n$userAsk", isUser = true, meta = tr("Anda", "You")))
                controller.chatMessages.add(
                    AiChatMessage(
                        text = tr(
                            "Analisis gambar/file biner membutuhkan AI cloud (OpenAI, Claude, Gemini, OpenRouter, atau Hermes). Ketuk pill model di kiri atas untuk menghubungkan API key.",
                            "Vision/binary analysis requires a cloud AI provider (OpenAI, Claude, Gemini, OpenRouter, or Hermes). Tap the model pill at top-left to connect your API key."
                        ),
                        isUser = false,
                        meta = "m1ca AI"
                    )
                )
                return
            }

            controller.chatMessages.add(AiChatMessage(text = "$label\n$userAsk", isUser = true, meta = tr("Anda", "You")))
            isLocalAiBusy = true
            thinkingLabel = tr("Menganalisis lampiran…", "Analyzing attachment…")
            val langHint = if (M1caStrings.isIndonesian) "Jawab dalam Bahasa Indonesia yang jelas dan terstruktur.\n" else ""
            controller.sendAiChatWithAttachment("$langHint$userAsk", att.uploadMimeType, att.binaryBytes) { reply ->
                isLocalAiBusy = false
                thinkingLabel = ""
                if (reply.isNotBlank()) {
                    controller.chatMessages.add(
                        AiChatMessage(
                            text = reply,
                            isUser = false,
                            meta = "${provider.displayName} Vision (${controller.config.aiModelName})"
                        )
                    )
                } else {
                    controller.chatMessages.add(
                        AiChatMessage(
                            text = tr(
                                "${provider.displayName} tidak mengembalikan respons untuk lampiran (${att.uploadMimeType}). Pastikan model \"${controller.config.aiModelName}\" mendukung Vision, API key valid, dan jeda 1.2 detik.",
                                "${provider.displayName} returned no reply for (${att.uploadMimeType}). Verify model \"${controller.config.aiModelName}\" supports Vision, API key is valid, and rate limit (1.2s)."
                            ),
                            isUser = false,
                            meta = "m1ca AI"
                        )
                    )
                }
            }
            return
        }

        // 4. THEME CREATION COMMAND (instant local or cloud AI theme)
        val lower = text.lowercase(Locale.ROOT)
        val wantsTheme = att == null && listOf(
            "buat tema", "bikin tema", "ubah tema", "ganti tema",
            "create theme", "make a theme", "design a theme", "generate theme"
        ).any { lower.contains(it) }
        if (wantsTheme) {
            controller.sendAiChat(text)
            return
        }

        // 5. TEXT / CODE ATTACHMENT OR PRO MULTI-TURN CLOUD AI / LOCAL RUST AI
        val displayUserText = if (att != null) {
            val ask = text.ifBlank { tr("Ringkas dan analisis file ini.", "Summarize and analyze this file.") }
            "[File: ${att.name}]\n$ask"
        } else text

        val promptWithFile = if (att != null) {
            val ask = text.ifBlank { "Summarize and analyze this uploaded file." }
            "$ask\n\nAttached file (${att.name}):\n${att.textSnippet.orEmpty()}"
        } else text

        if (hasCloudAi) {
            // Pro Multi-Turn Cloud AI: clean user bubble + full system prompt + AI Memory + Page Context + 6-turn history + 1024 tokens!
            val recentHistory = controller.chatMessages
                .filterIndexed { idx, m -> !(idx == 0 && !m.isUser) }
                .takeLast(6)
                .joinToString("\n") { m ->
                    val role = if (m.isUser) "User" else "Assistant"
                    "$role: ${M1caAiEngine.redactText(m.text, 450)}"
                }

            controller.chatMessages.add(AiChatMessage(text = displayUserText, isUser = true, meta = tr("Anda", "You")))
            isLocalAiBusy = true
            thinkingLabel = tr("${provider.displayName} sedang berpikir…", "${provider.displayName} is thinking…")

            val useContext = M1caStrings.aiContextAwareness && activeTab != null && !activeTab.isHome
            val proceedCloud: (com.m1ca.browser.ai.PageSnapshot?) -> Unit = { snap ->
                scope.launch {
                    val reply = withContext(Dispatchers.IO) {
                        val langInstr = if (M1caStrings.isIndonesian) {
                            "Respond in clear, concise, well-structured Bahasa Indonesia unless the user asks for another language."
                        } else {
                            "Respond in clear, concise, well-structured English unless the user asks for another language."
                        }
                        val memoryBlock = M1caStrings.aiUserMemory.takeIf { it.isNotBlank() }?.let {
                            "\nUser Preferences & Memory:\n${M1caAiEngine.redactText(it, 500)}"
                        }.orEmpty()
                        val pageBlock = if (useContext && snap != null && snap.paragraphs.isNotEmpty()) {
                            "\nActive Webpage (${M1caAiEngine.redactText(snap.title, 160)} — ${M1caAiEngine.redactText(snap.url, 160)}):\n${M1caAiEngine.redactedContext(snap)}"
                        } else ""

                        val systemPrompt = "You are m1ca Pro AI, a fast, accurate, privacy-first browser assistant. $langInstr$memoryBlock$pageBlock"
                        val fullUserPrompt = if (recentHistory.isNotBlank()) {
                            "Recent conversation:\n$recentHistory\n\nCurrent user message:\n${M1caAiEngine.redactText(promptWithFile, 2800)}"
                        } else {
                            M1caAiEngine.redactText(promptWithFile, 2800)
                        }
                        M1caAiEngine.callProviderText(systemPrompt, fullUserPrompt, controller.config, maxTokens = 1024)
                    }
                    isLocalAiBusy = false
                    thinkingLabel = ""
                    if (!reply.isNullOrBlank()) {
                        controller.chatMessages.add(
                            AiChatMessage(
                                text = reply,
                                isUser = false,
                                meta = "${provider.displayName} • ${controller.config.aiModelName}"
                            )
                        )
                    } else {
                        val fallback = M1caAiEngine.generateLocalChatReply(
                            text, snap, controller.sessionAdsBlocked, controller.sessionParamsStripped, controller.config.searchEngine
                        )
                        controller.chatMessages.add(
                            fallback.copy(
                                text = tr(
                                    "(${provider.displayName} tidak merespons — cek API key/model atau jeda 1.2 detik. Fallback lokal:)\n\n${fallback.text}",
                                    "(${provider.displayName} did not respond — check API key/model or 1.2s rate limit. Local fallback:)\n\n${fallback.text}"
                                ),
                                meta = tr("m1ca AI (Lokal)", "m1ca AI (Local)")
                            )
                        )
                    }
                }
            }

            if (useContext) {
                controller.refreshPageSnapshot { snap -> proceedCloud(snap) }
            } else {
                proceedCloud(null)
            }
        } else {
            // On-Device Rust AI path
            controller.sendAiChat(if (att != null) "$displayUserText\n\n${att.textSnippet.orEmpty()}" else text)
        }
    }

    fun sendCurrentMessage() {
        val text = input
        val att = attachment
        input = ""
        attachment = null
        dispatchPrompt(text, att, composerMode)
    }

    // Ask-style Checkpoint Rewind: roll back thread to a previous user turn and restore prompt for editing!
    fun rewindToMessage(msgId: String) {
        val idx = controller.chatMessages.indexOfFirst { it.id == msgId }
        if (idx < 0) return
        val userIdx = if (controller.chatMessages[idx].isUser) idx else (idx - 1 downTo 0).firstOrNull { controller.chatMessages[it].isUser } ?: return
        val restoredPrompt = controller.chatMessages[userIdx].text
        while (controller.chatMessages.size > userIdx) {
            controller.chatMessages.removeAt(controller.chatMessages.lastIndex)
        }
        input = restoredPrompt
    }

    fun retryFromAssistantMessage(msgId: String) {
        if (isThinking) return
        val idx = controller.chatMessages.indexOfFirst { it.id == msgId }
        if (idx <= 0) return
        val userIdx = (idx - 1 downTo 0).firstOrNull { controller.chatMessages[it].isUser } ?: return
        val promptToRetry = controller.chatMessages[userIdx].text
        while (controller.chatMessages.size > userIdx) {
            controller.chatMessages.removeAt(controller.chatMessages.lastIndex)
        }
        dispatchPrompt(promptToRetry, null, AiComposerMode.CHAT)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(M1caColors.Canvas)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { focusManager.clearFocus() }
            .padding(horizontal = M1caSpacing.lg)
            .padding(bottom = if (isTypingActive) 10.dp else M1caSpacing.FloatingNavClearance)
    ) {
        Spacer(Modifier.height(12.dp))

        // Clean Pro Top Bar: Inline Provider Switch Pill (left) + Themes, Memory/Context, New Chat (right)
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
                    .springClickable { showProviderModal = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                M1caLogoMark(height = 12.dp, tint = M1caColors.SkyBlue)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (hasCloudAi) "${provider.displayName} • ${controller.config.aiModelName}" else tr("m1ca AI (Lokal)", "m1ca AI (Local)"),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(5.dp))
                IconsaxIcon(IconsaxGlyph.ARROW_RIGHT, 11.dp, M1caColors.TextMuted)
            }

            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                ClaudeTopIconBtn(IconsaxGlyph.BRUSH, M1caColors.SkyBlue) {
                    showThemesModal = true
                }
                ClaudeTopIconBtn(
                    IconsaxGlyph.NOTE_FAVORITE,
                    if (M1caStrings.aiUserMemory.isNotBlank() || M1caStrings.aiContextAwareness) M1caColors.Emerald else M1caColors.TextSecondary
                ) {
                    showMemoryModal = true
                }
                ClaudeTopIconBtn(IconsaxGlyph.ADD, M1caColors.TextPrimary) {
                    attachment = null
                    input = ""
                    controller.clearAiChat()
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Conversation Stream OR Signature Editorial Greeting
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
                Spacer(Modifier.height(14.dp))
                Text(
                    text = tr("Apa yang bisa kubantu?", "How can I help today?"),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = LoraSerifFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 27.sp,
                        lineHeight = 34.sp
                    ),
                    textAlign = TextAlign.Center
                )
                if (!hasCloudAi) {
                    Spacer(Modifier.height(8.dp))
                    GlassCapsule(
                        selected = false,
                        onClick = { showProviderModal = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = tr("Hubungkan OpenAI / Claude / Gemini untuk AI penuh →", "Connect OpenAI / Claude / Gemini for full AI →"),
                            style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlue),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else if (activeTab != null && !activeTab.isHome && M1caStrings.aiContextAwareness) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(M1caRadius.capsule))
                            .background(M1caColors.ElevatedSurface)
                            .border(0.75.dp, M1caColors.GlassBorder, RoundedCornerShape(M1caRadius.capsule))
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconsaxIcon(IconsaxGlyph.GLOBAL, 12.dp, M1caColors.Emerald)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = activeTab.title.ifBlank { activeTab.currentHost.orEmpty() },
                            style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))

                // Clean 2x2 Pro Starter Cards (zero star icons!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ClaudeStarterCard(
                        title = tr("Ringkas Halaman", "Summarize Page"),
                        subtitle = tr("TL;DR & cek clickbait", "TL;DR & clickbait check"),
                        glyph = IconsaxGlyph.DOCUMENT_TEXT,
                        modifier = Modifier.weight(1f)
                    ) { dispatchPrompt(tr("Ringkas halaman aktif dan cek skor clickbait-nya", "Summarize the active page and check its clickbait score"), null, AiComposerMode.CHAT) }
                    ClaudeStarterCard(
                        title = tr("Tugas Agent", "Browser Agent"),
                        subtitle = tr("Buka, Split, atau X-Ray", "Open, Split, or X-Ray"),
                        glyph = IconsaxGlyph.FLASH,
                        modifier = Modifier.weight(1f)
                    ) { composerMode = AiComposerMode.AGENT; input = tr("Buka split view", "Open split view") }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ClaudeStarterCard(
                        title = tr("Unggah File", "Upload File"),
                        subtitle = tr("Gambar Vision atau kode", "Vision image or code"),
                        glyph = IconsaxGlyph.PAPERCLIP,
                        modifier = Modifier.weight(1f)
                    ) { filePicker.launch(arrayOf("image/*", "text/*", "application/pdf", "*/*")) }
                    ClaudeStarterCard(
                        title = tr("Tema Browser", "Style Browser"),
                        subtitle = tr("Buat tema dengan prompt", "Generate theme by prompt"),
                        glyph = IconsaxGlyph.BRUSH,
                        modifier = Modifier.weight(1f)
                    ) { showThemesModal = true }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(visibleMessages, key = { it.id }) { msg ->
                    ClaudeChatEntry(
                        msg = msg,
                        onCopy = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("m1ca AI reply", msg.text))
                        },
                        onRetry = if (!msg.isUser && !isThinking) ({ retryFromAssistantMessage(msg.id) }) else null,
                        onRewind = if (!isThinking) ({ rewindToMessage(msg.id) }) else null,
                        onOpenUrl = msg.actionUrl?.let { url -> { onOpenUrl(url) } }
                    )
                }
                if (isThinking) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            M1caLogoMark(height = 12.dp, tint = M1caColors.SkyBlue)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = thinkingLabel.ifBlank { tr("Sedang berpikir…", "Thinking…") },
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

        // Ask-Style + Claude Floating Composer with Mode Switcher, Context Awareness Pill & '+' Upload
        ClaudeComposer(
            value = input,
            onValueChange = { input = it },
            onFocusChanged = { isComposerFocused = it },
            mode = composerMode,
            onModeChange = { composerMode = it },
            contextEnabled = M1caStrings.aiContextAwareness,
            onToggleContext = { M1caStrings.setAiContextAwareness(context, !M1caStrings.aiContextAwareness) },
            attachment = attachment,
            isLoadingAttachment = isLoadingAttachment,
            hasCloudAi = hasCloudAi,
            onRemoveAttachment = { attachment = null },
            activePageHost = activeTab?.takeIf { !it.isHome }?.currentHost,
            isBusy = isThinking || isLoadingAttachment,
            onUploadClick = { filePicker.launch(arrayOf("image/*", "text/*", "application/pdf", "*/*")) },
            onOpenThemes = { showThemesModal = true },
            onSubmit = {
                focusManager.clearFocus()
                sendCurrentMessage()
            }
        )
    }

    // Inline Quick AI Provider & Model Switcher Modal (Ask-style BYOK with zero friction!)
    if (showProviderModal) {
        val cfg = controller.config
        var selectedProvider by remember { mutableStateOf(AiProvider.fromName(cfg.aiProvider)) }
        var endpoint by remember { mutableStateOf(cfg.aiEndpointUrl.ifBlank { selectedProvider.defaultEndpoint }) }
        var key by remember { mutableStateOf(cfg.aiApiKey) }
        var model by remember { mutableStateOf(cfg.aiModelName.ifBlank { selectedProvider.defaultModel }) }
        val host = AdBlockEngine.extractHost(endpoint.lowercase(Locale.ROOT)).orEmpty()
        val isCustomHost = selectedProvider != AiProvider.ON_DEVICE && host.isNotEmpty() && !RequestGate.isByokHostAllowed(host)

        GlassModal(
            title = tr("Penyedia & Model AI", "AI Provider & Model"),
            subtitle = tr(
                "Hubungkan OpenAI, Claude, Gemini, OpenRouter, Groq, DeepSeek, atau Hermes untuk obrolan & Vision penuh.",
                "Connect OpenAI, Claude, Gemini, OpenRouter, Groq, DeepSeek, or Hermes for full multi-turn & Vision AI."
            ),
            onDismiss = { showProviderModal = false }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiProvider.entries.forEach { p ->
                    val active = selectedProvider == p
                    GlassCapsule(
                        selected = active,
                        onClick = {
                            selectedProvider = p
                            if (p != AiProvider.ON_DEVICE) {
                                endpoint = p.defaultEndpoint
                                model = p.defaultModel
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            p.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (active) M1caColors.OnWhite else M1caColors.TextPrimary
                            )
                        )
                    }
                }
            }
            if (selectedProvider != AiProvider.ON_DEVICE) {
                Spacer(Modifier.height(12.dp))
                ModalInputField("API Key / Token", key, { key = it }, "sk-… / AIza… / Bearer token")
                Spacer(Modifier.height(10.dp))
                ModalInputField("Model", model, { model = it }, selectedProvider.defaultModel)
                Spacer(Modifier.height(10.dp))
                ModalInputField("HTTPS Endpoint", endpoint, { endpoint = it }, selectedProvider.defaultEndpoint)
                if (isCustomHost) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr("Host HTTPS kustom ($host) akan disetujui via RequestGate untuk sesi ini.", "Custom HTTPS host ($host) will be approved via RequestGate for this session."),
                        style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Amber)
                    )
                }
            } else {
                Spacer(Modifier.height(12.dp))
                Text(
                    tr("Berjalan 100% lokal di perangkat tanpa internet (ringkas halaman, clickbait, X-Ray, tema).", "Runs 100% locally offline (summaries, clickbait, X-Ray, themes)."),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(tr("Batal", "Cancel"), { showProviderModal = false }, Modifier.weight(1f), variant = GlassButtonVariant.SecondaryGlass)
                GlassButton(tr("Simpan", "Save"), {
                    cfg.aiProvider = selectedProvider.name
                    if (selectedProvider == AiProvider.ON_DEVICE) {
                        cfg.aiEndpointUrl = ""
                        cfg.aiApiKey = ""
                    } else {
                        cfg.aiEndpointUrl = endpoint.trim()
                        cfg.aiApiKey = key.trim()
                        cfg.aiModelName = model.trim().ifEmpty { selectedProvider.defaultModel }
                        if (isCustomHost && host.isNotEmpty()) {
                            cfg.sessionConfirmedByokHosts.add(host)
                        }
                    }
                    controller.bumpConfigRevision()
                    showProviderModal = false
                }, Modifier.weight(1f), variant = GlassButtonVariant.PrimaryWhite)
            }
        }
    }

    // Unified Saved AI Themes & Reset Modal
    if (showThemesModal) {
        val activeTheme = controller.activeAiTheme
        GlassModal(
            title = tr("Tema AI", "AI Themes"),
            subtitle = tr("Buat tema browser dari prompt, ganti tema tersimpan, atau reset ke bawaan.", "Create a custom browser theme by prompt, switch saved themes, or reset."),
            onDismiss = { showThemesModal = false }
        ) {
            ModalInputField(
                label = tr("Prompt Tema", "Theme Prompt"),
                value = themePromptInput,
                onValueChange = { themePromptInput = it },
                placeholder = tr("cth. Kyoto matcha krem, OLED lavender…", "e.g. Kyoto matcha cream, OLED lavender…")
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton(
                    text = if (controller.isGeneratingTheme) tr("Membuat…", "Styling…") else tr("Buat Tema", "Generate"),
                    onClick = {
                        val p = themePromptInput.trim()
                        if (p.isNotEmpty()) {
                            themePromptInput = ""
                            controller.generateAndApplyAiTheme(p)
                        }
                    },
                    enabled = themePromptInput.isNotBlank() && !controller.isGeneratingTheme,
                    glyph = IconsaxGlyph.BRUSH,
                    variant = GlassButtonVariant.PrimaryWhite,
                    modifier = Modifier.weight(1f)
                )
                if (activeTheme != null) {
                    GlassButton(
                        text = "Reset",
                        onClick = {
                            controller.resetToDefaultTheme()
                            showThemesModal = false
                        },
                        variant = GlassButtonVariant.Danger,
                        modifier = Modifier.weight(0.75f)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Kyoto Matcha", "OLED Lavender", "Warm Paper Serif", "Sakura Minimal", "Nordic Ice").forEach { idea ->
                    GlassCapsule(
                        selected = false,
                        onClick = { controller.generateAndApplyAiTheme(idea) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(idea, style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.TextPrimary))
                    }
                }
            }

            if (controller.savedAiThemes.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("${tr("TEMA TERSIMPAN", "SAVED THEMES")} (${controller.savedAiThemes.size})", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    controller.savedAiThemes.forEach { theme ->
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

    // Ask-Style AI Memory, Context Awareness & Redaction Proof Modal
    if (showMemoryModal) {
        var draftMemory by remember { mutableStateOf(M1caStrings.aiUserMemory) }
        val sampleText = input.ifBlank {
            controller.activePageSnapshot?.paragraphs?.take(2)?.joinToString("\n").orEmpty()
                .ifBlank { tr("Buka halaman web atau ketik prompt untuk melihat apa yang dibersihkan sebelum dikirim ke AI.", "Type a prompt or open a page to inspect what m1ca strips before sending to external AI.") }
        }
        val diffText = remember(sampleText) { M1caAiEngine.buildRedactionDiffText(sampleText) }
        GlassModal(
            title = tr("Memori & Privasi AI", "AI Memory & Privacy"),
            subtitle = tr("Atur konteks halaman, instruksi permanen, dan lihat bukti redaksi lokal.", "Configure page context, persistent instructions, and local redaction proof."),
            onDismiss = { showMemoryModal = false }
        ) {
            GlassToggle(
                checked = M1caStrings.aiContextAwareness,
                onCheckedChange = { M1caStrings.setAiContextAwareness(context, it) },
                title = tr("Konteks Halaman Aktif", "Page Context Awareness"),
                subtitle = tr("Sertakan ringkasan halaman web aktif (sudah diredaksi)", "Attach redacted active webpage context to prompts")
            )
            Spacer(Modifier.height(10.dp))
            ModalInputField(
                label = tr("Memori & Preferensi AI (Lokal)", "AI Memory & Instructions (Local)"),
                value = draftMemory,
                onValueChange = { draftMemory = it },
                placeholder = tr("cth. Jawab singkat, pakai poin, bahasa santai…", "e.g. Keep answers concise, bullet points, technical…")
            )
            Spacer(Modifier.height(10.dp))
            Text(tr("BUKTI REDAKSI LOKAL", "LOCAL REDACTION PROOF"), style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                text = diffText.take(650),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.TextSecondary)
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(tr("Tutup", "Close"), { showMemoryModal = false }, Modifier.weight(1f), variant = GlassButtonVariant.SecondaryGlass)
                GlassButton(tr("Simpan", "Save"), {
                    M1caStrings.setAiUserMemory(context, draftMemory)
                    showMemoryModal = false
                }, Modifier.weight(1f), variant = GlassButtonVariant.PrimaryWhite)
            }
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
    onRetry: (() -> Unit)?,
    onRewind: (() -> Unit)?,
    onOpenUrl: (() -> Unit)?
) {
    if (msg.isUser) {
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
                    text = msg.text.take(700).let { if (msg.text.length > 700) "$it…" else it },
                    style = MaterialTheme.typography.bodyLarge.copy(color = M1caColors.TextPrimary)
                )
            }
        }
    } else {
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
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                    Text(tr("Salin", "Copy"), style = MaterialTheme.typography.labelSmall)
                }
                if (onRetry != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(M1caRadius.capsule))
                            .clickable(onClick = onRetry)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconsaxIcon(IconsaxGlyph.REFRESH, 12.dp, M1caColors.TextMuted)
                        Spacer(Modifier.width(4.dp))
                        Text(tr("Ulangi", "Retry"), style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (onRewind != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(M1caRadius.capsule))
                            .clickable(onClick = onRewind)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconsaxIcon(IconsaxGlyph.ARROW_LEFT, 12.dp, M1caColors.SkyBlue)
                        Spacer(Modifier.width(4.dp))
                        Text("Rewind", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlue))
                    }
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
    onFocusChanged: (Boolean) -> Unit,
    mode: AiComposerMode,
    onModeChange: (AiComposerMode) -> Unit,
    contextEnabled: Boolean,
    onToggleContext: () -> Unit,
    attachment: ChatAttachment?,
    isLoadingAttachment: Boolean,
    hasCloudAi: Boolean,
    onRemoveAttachment: () -> Unit,
    activePageHost: String?,
    isBusy: Boolean,
    onUploadClick: () -> Unit,
    onOpenThemes: () -> Unit,
    onSubmit: () -> Unit
) {
    val canSend = (value.isNotBlank() || attachment != null) && !isBusy
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(M1caColors.ElevatedSurface)
            .border(0.75.dp, if (value.isNotEmpty() || attachment != null) M1caColors.SkyBlueBorder else M1caColors.GlassBorder, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        // Uploaded File / Image Preview Chip OR Context Awareness Toggle Pill
        if (isLoadingAttachment) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(M1caColors.Canvas)
                    .border(0.6.dp, M1caColors.GlassBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconsaxIcon(IconsaxGlyph.PAPERCLIP, 15.dp, M1caColors.SkyBlue)
                Spacer(Modifier.width(8.dp))
                Text(tr("Menyiapkan lampiran…", "Preparing attachment…"), style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.height(10.dp))
        } else if (attachment != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(M1caColors.Canvas)
                    .border(0.6.dp, M1caColors.GlassBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (attachment.thumbnail != null) {
                    Image(
                        bitmap = attachment.thumbnail,
                        contentDescription = attachment.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(M1caColors.SkyBlueFill),
                        contentAlignment = Alignment.Center
                    ) {
                        IconsaxIcon(
                            glyph = if (attachment.isImage) IconsaxGlyph.GALLERY else IconsaxGlyph.PAPERCLIP,
                            size = 16.dp,
                            tint = M1caColors.SkyBlue
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = attachment.name,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val kb = if (attachment.sizeBytes > 0) "${(attachment.sizeBytes / 1024).coerceAtLeast(1)} KB • " else ""
                    val (statusText, statusColor) = when {
                        attachment.tooLarge -> tr("Melebihi batas 4 MB", "Exceeds 4 MB limit") to M1caColors.Danger
                        attachment.textSnippet != null -> tr("Teks Siap", "Text Ready") to M1caColors.Emerald
                        attachment.binaryBytes != null && hasCloudAi -> (if (attachment.isImage) tr("Vision Siap", "Vision Ready") else tr("Multimodal Siap", "Multimodal Ready")) to M1caColors.Emerald
                        attachment.binaryBytes != null -> tr("Hubungkan AI Cloud untuk Vision", "Connect Cloud AI for Vision") to M1caColors.Amber
                        else -> (if (attachment.isImage) tr("Gambar", "Image") else "File") to M1caColors.TextSecondary
                    }
                    Text(
                        text = "$kb$statusText",
                        style = MaterialTheme.typography.labelSmall.copy(color = statusColor),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconsaxIcon(
                    glyph = IconsaxGlyph.CLOSE,
                    size = 16.dp,
                    tint = M1caColors.TextSecondary,
                    modifier = Modifier.clickable(onClick = onRemoveAttachment)
                )
            }
            Spacer(Modifier.height(10.dp))
        } else if (!activePageHost.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(M1caRadius.capsule))
                    .background(if (contextEnabled) M1caColors.Canvas else M1caColors.CanvasDeep)
                    .clickable(onClick = onToggleContext)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconsaxIcon(IconsaxGlyph.GLOBAL, 11.dp, if (contextEnabled) M1caColors.Emerald else M1caColors.TextMuted)
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (contextEnabled) activePageHost else tr("Konteks halaman: OFF", "Page context: OFF"),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        color = if (contextEnabled) M1caColors.TextPrimary else M1caColors.TextMuted
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            if (value.isEmpty()) {
                val ph = when {
                    attachment != null -> tr("Tanya tentang ${attachment.name}…", "Ask about ${attachment.name}…")
                    mode == AiComposerMode.AGENT -> tr("Perintahkan Agent (cth. buka split view, audit X-Ray)…", "Command Agent (e.g. open split view, audit X-Ray)…")
                    mode == AiComposerMode.RESEARCH -> tr("Masukkan topik riset multi-mesin…", "Enter a multi-engine research topic…")
                    else -> tr("Tanya m1ca AI…", "Ask m1ca AI…")
                }
                Text(
                    text = ph,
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
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { onFocusChanged(it.isFocused) }
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
            ) {
                // '+' Button = Upload File / Image directly!
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(M1caColors.Canvas)
                        .border(0.6.dp, M1caColors.GlassBorder, CircleShape)
                        .springClickable(onClick = onUploadClick),
                    contentAlignment = Alignment.Center
                ) {
                    IconsaxIcon(IconsaxGlyph.ADD, 16.dp, M1caColors.TextPrimary)
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(M1caColors.Canvas)
                        .border(0.6.dp, M1caColors.GlassBorder, CircleShape)
                        .springClickable(onClick = onOpenThemes),
                    contentAlignment = Alignment.Center
                ) {
                    IconsaxIcon(IconsaxGlyph.BRUSH, 15.dp, M1caColors.SkyBlue)
                }
                listOf(
                    AiComposerMode.CHAT to "Chat",
                    AiComposerMode.AGENT to "Agent",
                    AiComposerMode.RESEARCH to tr("Riset", "Research")
                ).forEach { (m, label) ->
                    val sel = mode == m
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(M1caRadius.capsule))
                            .background(if (sel) M1caColors.SkyBlue else M1caColors.Canvas)
                            .springClickable { onModeChange(m) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (sel) M1caColors.OnWhite else M1caColors.TextSecondary,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            maxLines = 1
                        )
                    }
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
        contentPadding = PaddingValues(13.dp),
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
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(0.75.dp, M1caColors.GlassBorderStrong, CircleShape)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(theme.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${if (theme.isDark) "Dark" else "Light"} • ${theme.fontStyle}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isActive) {
                IconsaxIcon(IconsaxGlyph.TICK_CIRCLE, 17.dp, M1caColors.Emerald)
                Spacer(Modifier.width(8.dp))
            }
            IconsaxIcon(IconsaxGlyph.TRASH, 15.dp, M1caColors.TextMuted, Modifier.clickable(onClick = onDelete))
        }
    }
}

private data class CdpDomNode(
    val nodeId: Int,
    val depth: Int,
    val tag: String,
    val attrsSummary: String,
    val textPreview: String,
    val childCount: Int
)

private data class CdpStyleProp(
    val name: String,
    val value: String
)

private data class CdpCookieRow(
    val name: String,
    val value: String,
    val domain: String,
    val secure: Boolean,
    val httpOnly: Boolean,
    val sameSite: String
)

private val KEY_CSS_PROPS = listOf(
    "display", "position", "width", "height", "color", "background-color",
    "font-family", "font-size", "font-weight", "line-height",
    "margin-top", "margin-bottom", "padding-top", "padding-bottom",
    "border-radius", "z-index", "opacity", "overflow", "flex-direction", "justify-content", "align-items"
)

private fun parseCdpDomTree(rootJson: String?): List<CdpDomNode> {
    if (rootJson.isNullOrBlank()) return emptyList()
    val root = runCatching { JSONObject(rootJson) }.getOrNull() ?: return emptyList()
    val out = mutableListOf<CdpDomNode>()
    fun walk(node: JSONObject, depth: Int) {
        if (out.size >= 160) return
        val nodeType = node.optInt("nodeType", 1)
        val nodeId = node.optInt("nodeId", 0)
        val children = node.optJSONArray("children")
        val childCount = node.optInt("childNodeCount", children?.length() ?: 0)
        when (nodeType) {
            9 -> { // Document
                if (children != null) {
                    for (i in 0 until children.length()) {
                        children.optJSONObject(i)?.let { walk(it, depth) }
                    }
                }
            }
            1 -> { // Element
                val tag = node.optString("localName").ifBlank { node.optString("nodeName", "node").lowercase(Locale.ROOT) }
                val attrsArr = node.optJSONArray("attributes")
                var idVal = ""
                var classVal = ""
                var extraVal = ""
                if (attrsArr != null) {
                    var i = 0
                    while (i + 1 < attrsArr.length()) {
                        val k = attrsArr.optString(i)
                        val v = attrsArr.optString(i + 1)
                        when (k) {
                            "id" -> if (v.isNotBlank()) idVal = "#$v"
                            "class" -> if (v.isNotBlank()) classVal = v.trim().split(Regex("\\s+")).take(2).joinToString("") { ".$it" }
                            "href", "src" -> if (extraVal.isEmpty() && v.isNotBlank()) extraVal = "$k=\"${v.take(28)}\""
                        }
                        i += 2
                    }
                }
                val summary = listOf(idVal, classVal, extraVal).filter { it.isNotEmpty() }.joinToString(" ")
                out.add(CdpDomNode(nodeId, depth, tag, summary, "", childCount))
                if (children != null) {
                    for (i in 0 until children.length()) {
                        children.optJSONObject(i)?.let { walk(it, depth + 1) }
                    }
                }
            }
            3 -> { // Text
                val txt = node.optString("nodeValue").trim().replace(Regex("\\s+"), " ")
                if (txt.isNotEmpty()) {
                    out.add(CdpDomNode(nodeId, depth, "#text", "", txt.take(80), 0))
                }
            }
        }
    }
    walk(root, 0)
    return out
}

private fun parseCdpComputedStyles(rawJson: String?): List<CdpStyleProp> {
    if (rawJson.isNullOrBlank()) return emptyList()
    val arr = runCatching { JSONArray(rawJson) }.getOrNull() ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val n = o.optString("name")
            val v = o.optString("value")
            if (n.isNotBlank() && v.isNotBlank()) add(CdpStyleProp(n, v))
        }
    }
}

private fun parseCdpCookies(rawJson: String?): List<CdpCookieRow> {
    if (rawJson.isNullOrBlank()) return emptyList()
    val arr = runCatching { JSONArray(rawJson) }.getOrNull() ?: return emptyList()
    return buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            add(
                CdpCookieRow(
                    name = o.optString("name"),
                    value = o.optString("value"),
                    domain = o.optString("domain"),
                    secure = o.optBoolean("secure", false),
                    httpOnly = o.optBoolean("httpOnly", false),
                    sameSite = o.optString("sameSite", "")
                )
            )
        }
    }
}

/**
 * Page X-Ray & DevTools Inspector — 3 clean responsive iOS tabs powered by Hermes Backend:
 * 1. Overview: DOM stats, PopupShield & StreamAdShield live counters, Per-Tab Identity salt + rotate, Rule-Attributed trackers
 * 2. 3rd-Party: Live ThirdPartyMap graph (1P / 3P / BLOCKED + exact blocklist rule attribution)
 * 3. DevTools: Chrome DevTools Protocol (DOM tree, Computed Styles, Runtime REPL, Cookies) + On-Page Element Picker & Gate Network
 *    Security: DevToolsBridge is strictly disabled on tab switch and DisposableEffect dispose.
 */
@Composable
fun PageXRayScreen(
    controller: M1caBrowserController,
    onBack: () -> Unit,
    onOpenAdBlock: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var activeTabIdx by remember { mutableIntStateOf(0) }
    var devToolsSubTab by remember { mutableIntStateOf(0) } // 0=DOM, 1=Picker, 2=Console, 3=Network
    var refreshTick by remember { mutableIntStateOf(0) }
    var popupBlockedCount by remember { mutableIntStateOf(0) }
    var streamAdsBlocked by remember { mutableIntStateOf(0) }
    var pickedElementJson by remember { mutableStateOf("") }
    var consoleJson by remember { mutableStateOf("[]") }
    var replInput by remember { mutableStateOf("") }
    var replOutput by remember { mutableStateOf("") }

    // CDP DevTools state
    var cdpConnected by remember { mutableStateOf(DevToolsBridge.isEnabled) }
    var cdpBusy by remember { mutableStateOf(false) }
    var cdpStatusNote by remember { mutableStateOf("Off — WebView debugging disabled for security") }
    var domDepth by remember { mutableIntStateOf(4) }
    var domNodes by remember { mutableStateOf<List<CdpDomNode>>(emptyList()) }
    var selectedNode by remember { mutableStateOf<CdpDomNode?>(null) }
    var computedStyles by remember { mutableStateOf<List<CdpStyleProp>>(emptyList()) }
    var styleFilter by remember { mutableStateOf("") }
    var isLoadingStyle by remember { mutableStateOf(false) }
    var cdpCookies by remember { mutableStateOf<List<CdpCookieRow>>(emptyList()) }

    val tab = controller.activeTab

    // Security invariant (BACKEND_CONTRACT.md §7): ALWAYS disable CDP when leaving X-Ray!
    DisposableEffect(Unit) {
        onDispose {
            if (DevToolsBridge.isEnabled) {
                controller.disableDevTools()
            }
        }
    }

    // Also auto-close CDP when switching away from DevTools tab
    LaunchedEffect(activeTabIdx) {
        if (activeTabIdx != 2 && DevToolsBridge.isEnabled) {
            controller.disableDevTools()
            cdpConnected = false
            cdpStatusNote = "Off — WebView debugging disabled for security"
        }
    }

    fun loadCdpDomAndCookies(depth: Int = domDepth) {
        scope.launch {
            cdpBusy = true
            val (domRaw, cookiesRaw) = withContext(Dispatchers.IO) {
                val dom = runCatching { controller.devToolsDomTree(depth) }.getOrNull()
                val ck = runCatching { controller.devToolsNetworkCookies() }.getOrNull()
                dom to ck
            }
            domNodes = parseCdpDomTree(domRaw)
            cdpCookies = parseCdpCookies(cookiesRaw)
            cdpBusy = false
            cdpStatusNote = if (domNodes.isNotEmpty()) {
                "CDP Live • ${domNodes.size} nodes • ${cdpCookies.size} cookies"
            } else {
                "CDP Live • Open a website in Explore to inspect DOM"
            }
        }
    }

    fun toggleCdp(connect: Boolean) {
        if (cdpBusy) return
        if (!connect) {
            controller.disableDevTools()
            cdpConnected = false
            domNodes = emptyList()
            selectedNode = null
            computedStyles = emptyList()
            cdpCookies = emptyList()
            cdpStatusNote = "Off — WebView debugging disabled for security"
            return
        }
        scope.launch {
            cdpBusy = true
            cdpStatusNote = "Connecting to WebView CDP socket…"
            val ok = withContext(Dispatchers.IO) {
                var connected = runCatching { controller.enableDevTools() }.getOrDefault(false)
                if (!connected) {
                    delay(240)
                    connected = runCatching { controller.enableDevTools() }.getOrDefault(false)
                }
                if (!connected) {
                    runCatching { controller.disableDevTools() }
                }
                connected
            }
            cdpConnected = ok
            cdpBusy = false
            if (ok) {
                loadCdpDomAndCookies(domDepth)
            } else {
                cdpStatusNote = "CDP unavailable (load a live webpage in Explore first)"
            }
        }
    }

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
            tab.webView.evaluateJavascript(StreamAdShield.READ_COUNT_JS) { raw ->
                runCatching {
                    val unquoted = org.json.JSONTokener(raw ?: "{}").nextValue()
                    val obj = when (unquoted) {
                        is String -> JSONObject(unquoted)
                        is JSONObject -> unquoted
                        else -> JSONObject()
                    }
                    streamAdsBlocked = obj.optInt("blocked", 0)
                }
            }
            controller.readInspectedElement { json ->
                if (json.isNotBlank()) pickedElementJson = json
            }
            controller.inspectConsole { json ->
                if (json.isNotBlank()) consoleJson = json
            }
        } else {
            popupBlockedCount = 0
            streamAdsBlocked = 0
        }
    }

    val snap = controller.activePageSnapshot
    val blockedHosts = tab?.blockedHosts?.toList().orEmpty()
    val siteAllowed = controller.adBlockEngine.isSiteAllowed(tab?.currentHost)
    val isYoutubeHost = StreamAdShield.isYoutube(tab?.currentHost)
    val isStreamHost = StreamAdShield.isStreamHost(tab?.currentHost)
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
            GlassCapsule(selected = false, onClick = {
                refreshTick++
                if (activeTabIdx == 2 && cdpConnected) loadCdpDomAndCookies(domDepth)
            }) {
                IconsaxIcon(IconsaxGlyph.REFRESH, 15.dp, M1caColors.TextPrimary)
            }
        }

        Spacer(Modifier.height(12.dp))
        // 3-tab iOS segmented bar: Overview | 3rd-Party | DevTools
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Overview", "3rd-Party (${thirdParty?.thirdPartyHosts ?: 0})", "DevTools").forEachIndexed { idx, label ->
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
                        XRayStat("Popups", "$popupBlockedCount")
                        XRayStat("Stream Ads", "$streamAdsBlocked")
                        XRayStat("Storage", "${snap?.storageKeyCount ?: 0}")
                    }
                }

                // Live Streaming Ad Shield Card (YouTube & HLS Streamers)
                if (isYoutubeHost || isStreamHost || streamAdsBlocked > 0) {
                    Spacer(Modifier.height(12.dp))
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("STREAMING AD SHIELD", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.Emerald))
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = if (isYoutubeHost) "YouTube Player Patch + Auto-Skip" else "HLS Manifest & Skip Shield",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isYoutubeHost) "Strips adPlacements/playerAds & fast-forwards in-stream ads."
                                    else "Filters .m3u8 ad segments & clicks skip controls automatically.",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(M1caRadius.capsule))
                                    .background(M1caColors.EmeraldFill)
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    "$streamAdsBlocked blocked",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.Emerald, fontWeight = FontWeight.Bold)
                                )
                            }
                        }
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
                // DEVTOOLS TAB (Chrome DevTools Protocol + On-Page Picker + Console + Network/Cookies)
                GlassCard(highlighted = cdpConnected) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (cdpConnected) M1caColors.Emerald else M1caColors.TextMuted)
                                )
                                Spacer(Modifier.width(7.dp))
                                Text("CHROME DEVTOOLS (CDP)", style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = cdpStatusNote,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    color = if (cdpConnected) M1caColors.Emerald else M1caColors.TextSecondary
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        GlassCapsule(
                            selected = cdpConnected,
                            onClick = { toggleCdp(!cdpConnected) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = when {
                                    cdpBusy -> "…"
                                    cdpConnected -> "Disconnect"
                                    else -> "Connect"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (cdpConnected) M1caColors.OnWhite else M1caColors.SkyBlue,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                // 4 sub-views inside DevTools: DOM | Picker | Console | Network
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("DOM Tree", "Picker", "Console", "Network & Cookies").forEachIndexed { idx, label ->
                        val active = devToolsSubTab == idx
                        GlassCapsule(
                            selected = active,
                            onClick = { devToolsSubTab = idx },
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (active) M1caColors.OnWhite else M1caColors.TextPrimary
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                when (devToolsSubTab) {
                    0 -> {
                        // CDP DOM TREE + COMPUTED STYLES
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("LIVE DOM TREE", style = MaterialTheme.typography.labelSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    listOf(2, 4, 6).forEach { d ->
                                        val isCur = domDepth == d
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (isCur) M1caColors.SkyBlueFill else M1caColors.Canvas)
                                                .clickable {
                                                    domDepth = d
                                                    if (cdpConnected) loadCdpDomAndCookies(d)
                                                }
                                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                "d=$d",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JetBrainsMonoFamily,
                                                    color = if (isCur) M1caColors.SkyBlue else M1caColors.TextSecondary
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            if (!cdpConnected) {
                                Text(
                                    "Tap Connect above to open the WebView CDP socket and inspect the live DOM tree & computed CSS cascade. Debugging auto-closes when you leave.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            } else if (domNodes.isEmpty()) {
                                Text("No DOM nodes loaded yet. Open a webpage in Explore, then tap Refresh.", style = MaterialTheme.typography.bodyMedium)
                            } else {
                                Text(
                                    "Tap any element node to inspect its computed CSS styles:",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Spacer(Modifier.height(8.dp))
                                domNodes.take(90).forEach { node ->
                                    val isSel = selectedNode?.nodeId == node.nodeId && node.tag != "#text"
                                    val indent = (node.depth.coerceAtMost(8) * 10).dp
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSel) M1caColors.SkyBlueFill else Color.Transparent)
                                            .clickable(enabled = node.tag != "#text" && node.nodeId > 0) {
                                                selectedNode = node
                                                isLoadingStyle = true
                                                scope.launch {
                                                    val raw = withContext(Dispatchers.IO) {
                                                        runCatching { controller.devToolsComputedStyle(node.nodeId) }.getOrNull()
                                                    }
                                                    computedStyles = parseCdpComputedStyles(raw)
                                                    isLoadingStyle = false
                                                }
                                            }
                                            .padding(start = indent + 4.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (node.tag == "#text") {
                                            Text(
                                                text = "\"${node.textPreview}\"",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JetBrainsMonoFamily,
                                                    color = M1caColors.TextSecondary
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        } else {
                                            Text(
                                                text = "<${node.tag}>",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JetBrainsMonoFamily,
                                                    color = M1caColors.SkyBlue,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            )
                                            if (node.attrsSummary.isNotBlank()) {
                                                Spacer(Modifier.width(5.dp))
                                                Text(
                                                    text = node.attrsSummary,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = JetBrainsMonoFamily,
                                                        color = M1caColors.TextPrimary
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // COMPUTED CSS PANEL FOR SELECTED DOM NODE
                        val sel = selectedNode
                        if (cdpConnected && sel != null) {
                            Spacer(Modifier.height(12.dp))
                            GlassCard(highlighted = true) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "COMPUTED STYLE • <${sel.tag}> #${sel.nodeId}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.SkyBlue),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconsaxIcon(IconsaxGlyph.CLOSE, 14.dp, M1caColors.TextSecondary, Modifier.clickable {
                                        selectedNode = null
                                        computedStyles = emptyList()
                                    })
                                }
                                Spacer(Modifier.height(8.dp))
                                ModalInputField("Filter CSS Property", styleFilter, { styleFilter = it }, "color, display, font, margin…")
                                Spacer(Modifier.height(8.dp))
                                if (isLoadingStyle) {
                                    Text("Reading CSS.getComputedStyleForNode…", style = MaterialTheme.typography.labelSmall)
                                } else {
                                    val q = styleFilter.trim().lowercase(Locale.ROOT)
                                    val visibleProps = remember(computedStyles, q) {
                                        if (q.isNotEmpty()) {
                                            computedStyles.filter {
                                                it.name.lowercase(Locale.ROOT).contains(q) ||
                                                    it.value.lowercase(Locale.ROOT).contains(q)
                                            }.take(40)
                                        } else {
                                            val byName = computedStyles.associateBy { it.name }
                                            KEY_CSS_PROPS.mapNotNull { byName[it] }
                                                .ifEmpty { computedStyles.take(24) }
                                        }
                                    }
                                    if (visibleProps.isEmpty()) {
                                        Text("No matching computed properties.", style = MaterialTheme.typography.bodyMedium)
                                    } else {
                                        visibleProps.forEach { prop ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = prop.name,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.TextSecondary),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(0.46f)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = prop.value,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.TextPrimary),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.End,
                                                    modifier = Modifier.weight(0.54f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // ON-PAGE ELEMENT PICKER
                        GlassCard {
                            Text("ON-PAGE ELEMENT PICKER", style = MaterialTheme.typography.labelSmall)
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
                    }

                    2 -> {
                        // CONSOLE & RUNTIME REPL (CDP Runtime.evaluate when connected, else Page JS)
                        GlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("CONSOLE & REPL", style = MaterialTheme.typography.labelSmall)
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (cdpConnected) M1caColors.EmeraldFill else M1caColors.SkyBlueFill)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            if (cdpConnected) "CDP Runtime" else "Page JS",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                color = if (cdpConnected) M1caColors.Emerald else M1caColors.SkyBlue
                                            )
                                        )
                                    }
                                }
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
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("document.title", "location.href", "document.scripts.length", "window.__m1caAdBlocked || 0").forEach { snippet ->
                                    GlassCapsule(
                                        selected = false,
                                        onClick = { replInput = snippet },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(snippet, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily))
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            ModalInputField("JS Expression", replInput, { replInput = it }, "document.title")
                            Spacer(Modifier.height(8.dp))
                            GlassButton(
                                text = if (cdpConnected) "Evaluate via CDP" else "Evaluate JS",
                                onClick = {
                                    val expr = replInput.trim()
                                    if (expr.isNotEmpty()) {
                                        if (cdpConnected) {
                                            scope.launch {
                                                val res = withContext(Dispatchers.IO) {
                                                    runCatching { controller.devToolsEvaluate(expr) }.getOrNull()
                                                }
                                                replOutput = res ?: "(no result)"
                                            }
                                        } else {
                                            controller.runConsoleExpression(expr) { res -> replOutput = res }
                                        }
                                    }
                                },
                                variant = GlassButtonVariant.PrimaryWhite,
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
                    }

                    else -> {
                        // NETWORK COOKIES (CDP) + TAB GATE NETWORK ROWS
                        GlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("CDP LIVE COOKIES (${cdpCookies.size})", style = MaterialTheme.typography.labelSmall)
                                if (cdpConnected) {
                                    Text("Refresh", style = MaterialTheme.typography.labelSmall.copy(color = M1caColors.SkyBlue), modifier = Modifier.clickable {
                                        loadCdpDomAndCookies(domDepth)
                                    })
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            if (!cdpConnected) {
                                Text("Connect CDP above to inspect active WebView cookies (HttpOnly, Secure, SameSite).", style = MaterialTheme.typography.bodyMedium)
                            } else if (cdpCookies.isEmpty()) {
                                Text("Zero cookies stored in this tab's isolated jar.", style = MaterialTheme.typography.bodyMedium)
                            } else {
                                cdpCookies.take(25).forEachIndexed { idx, ck ->
                                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = ck.name,
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.TextPrimary, fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = ck.domain,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, color = M1caColors.SkyBlue),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        val flags = buildList {
                                            if (ck.secure) add("Secure")
                                            if (ck.httpOnly) add("HttpOnly")
                                            if (ck.sameSite.isNotBlank()) add("SameSite=${ck.sameSite}")
                                        }.joinToString(" • ")
                                        Text(
                                            text = "${ck.value.take(40)}${if (ck.value.length > 40) "…" else ""}" + if (flags.isNotEmpty()) "  [$flags]" else "",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (idx != cdpCookies.take(25).lastIndex) {
                                        Box(Modifier.fillMaxWidth().height(0.5.dp).background(M1caColors.Divider))
                                    }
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
