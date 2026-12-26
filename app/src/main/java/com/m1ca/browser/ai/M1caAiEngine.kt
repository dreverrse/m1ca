package com.m1ca.browser.ai

import android.webkit.WebView
import androidx.compose.runtime.Immutable
import com.m1ca.browser.nativecore.M1caRustCore
import com.m1ca.browser.privacy.AdBlockEngine
import com.m1ca.browser.privacy.AuditLog
import com.m1ca.browser.privacy.PrivacyConfig
import com.m1ca.browser.privacy.RequestGate
import com.m1ca.browser.privacy.SearchEngine
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import kotlin.math.max

@Immutable
data class PageSnapshot(
    val title: String,
    val url: String,
    val paragraphs: List<String>,
    val headings: List<String>,
    val linkCount: Int,
    val scriptCount: Int,
    val imageCount: Int,
    val iframeCount: Int,
    val storageKeyCount: Int,
    val wordCount: Int,
    val readTimeMinutes: Int
)

@Immutable
data class ArticleAnalysis(
    val clickbaitScore: Int,
    val verdict: String,
    val signalPercent: Int,
    val directAnswer: String,
    val poweredByRust: Boolean
)

@Immutable
data class PageSummaryResult(
    val title: String,
    val url: String,
    val tldr: String,
    val keyPoints: List<String>,
    val headings: List<String>,
    val wordCount: Int,
    val readTimeMinutes: Int,
    val linkCount: Int,
    val analysis: ArticleAnalysis,
    val poweredByRust: Boolean
)

@Immutable
data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val meta: String = if (isUser) "You" else "m1ca AI",
    val actionLabel: String? = null,
    val actionUrl: String? = null
)

enum class AgentTaskStatus { RUNNING, COMPLETED, FAILED }

@Immutable
data class AgentTaskRecord(
    val id: String = UUID.randomUUID().toString(),
    val goal: String,
    val steps: List<String>,
    val summary: String,
    val status: AgentTaskStatus,
    val targetUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
data class ResearchSource(
    val title: String,
    val provider: String,
    val url: String,
    val note: String
)

@Immutable
data class ResearchBrief(
    val topic: String,
    val overview: String,
    val angles: List<String>,
    val sources: List<ResearchSource>,
    val createdAt: Long = System.currentTimeMillis()
)

object M1caAiEngine {

    private val PAGE_XRAY_EXTRACT_JS = """
        (function(){
          try{
            var title = document.title || location.hostname || 'Untitled';
            var url = location.href || '';
            var root = document.querySelector('article') || document.querySelector('main') || document.body;
            var headingNodes = root ? root.querySelectorAll('h1,h2,h3') : [];
            var headings = [];
            for(var i=0; i<headingNodes.length && headings.length<10; i++){
              var ht = (headingNodes[i].innerText || '').trim().replace(/\s+/g,' ');
              if(ht.length >= 3 && ht.length <= 140) headings.push(ht);
            }
            var pNodes = root ? root.querySelectorAll('p, li') : [];
            var paragraphs = [];
            for(var j=0; j<pNodes.length && paragraphs.length<60; j++){
              var pt = (pNodes[j].innerText || '').trim().replace(/\s+/g,' ');
              if(pt.length >= 40) paragraphs.push(pt);
            }
            if(paragraphs.length === 0 && root){
              var raw = (root.innerText || '').split(/\n+/).map(function(s){return s.trim();}).filter(function(s){return s.length>=35;});
              paragraphs = raw.slice(0, 40);
            }
            var storageKeys = 0;
            try { storageKeys = (window.localStorage ? window.localStorage.length : 0); } catch(e){}
            return JSON.stringify({
              title: title, url: url, headings: headings, paragraphs: paragraphs,
              links: document.querySelectorAll('a[href]').length,
              scripts: document.querySelectorAll('script').length,
              images: document.querySelectorAll('img').length,
              iframes: document.querySelectorAll('iframe').length,
              storageKeys: storageKeys
            });
          }catch(e){
            return JSON.stringify({title:document.title||'', url:location.href||'', headings:[], paragraphs:[], links:0, scripts:0, images:0, iframes:0, storageKeys:0});
          }
        })();
    """.trimIndent()

    fun extractPageSnapshot(webView: WebView, fallbackTitle: String, fallbackUrl: String, onResult: (PageSnapshot) -> Unit) {
        webView.evaluateJavascript(PAGE_XRAY_EXTRACT_JS) { rawJson ->
            onResult(parseSnapshotJson(rawJson, fallbackTitle, fallbackUrl))
        }
    }

    fun parseSnapshotJson(rawEvaluated: String?, fallbackTitle: String, fallbackUrl: String): PageSnapshot {
        val parsed = runCatching {
            if (rawEvaluated.isNullOrBlank() || rawEvaluated == "null") return@runCatching null
            val unquoted = if (rawEvaluated.startsWith("\"")) {
                JSONObject("{\"v\":$rawEvaluated}").getString("v")
            } else rawEvaluated
            val obj = JSONObject(unquoted)
            val title = obj.optString("title", fallbackTitle).ifBlank { fallbackTitle }
            val url = obj.optString("url", fallbackUrl).ifBlank { fallbackUrl }
            val headingsArr = obj.optJSONArray("headings") ?: JSONArray()
            val headings = buildList {
                for (i in 0 until headingsArr.length()) {
                    val s = headingsArr.optString(i).trim()
                    if (s.isNotEmpty()) add(s)
                }
            }
            val paraArr = obj.optJSONArray("paragraphs") ?: JSONArray()
            val paragraphs = buildList {
                for (i in 0 until paraArr.length()) {
                    val s = paraArr.optString(i).trim()
                    if (s.isNotEmpty()) add(s)
                }
            }
            val words = paragraphs.sumOf { it.split(Regex("\\s+")).count { w -> w.isNotBlank() } }
            PageSnapshot(
                title = title, url = url, paragraphs = paragraphs, headings = headings,
                linkCount = obj.optInt("links", 0), scriptCount = obj.optInt("scripts", 0),
                imageCount = obj.optInt("images", 0), iframeCount = obj.optInt("iframes", 0),
                storageKeyCount = obj.optInt("storageKeys", 0), wordCount = words,
                readTimeMinutes = max(1, (words + 199) / 200)
            )
        }.getOrNull()

        return parsed ?: PageSnapshot(
            fallbackTitle.ifBlank { "No active webpage" }, fallbackUrl,
            emptyList(), emptyList(), 0, 0, 0, 0, 0, 0, 1
        )
    }

    fun analyzeArticle(title: String, paragraphs: List<String>): ArticleAnalysis {
        val body = paragraphs.joinToString("\n")
        val rustRes = M1caRustCore.analyzeArticle(title, body)
        if (rustRes != null) {
            val (cb, sig, ans) = rustRes
            return ArticleAnalysis(cb, clickbaitVerdict(cb), sig, ans, poweredByRust = true)
        }

        val lower = title.lowercase(Locale.ROOT)
        var cb = 8
        listOf("shocking", "you won't believe", "viral", "heboh", "bikin kaget", "tak disangka", "ternyata ini", "secret").forEach {
            if (lower.contains(it)) cb += 24
        }
        cb += (title.count { it == '!' || it == '?' } * 12).coerceAtMost(24)
        cb = cb.coerceIn(5, 95)

        val direct = paragraphs.firstOrNull { it.length in 60..220 }?.take(210)
            ?: "Open any article in Explore to analyze signal-to-noise ratio on-device."
        val sig = if (paragraphs.isEmpty()) 50 else 78
        return ArticleAnalysis(cb, clickbaitVerdict(cb), sig, direct, poweredByRust = false)
    }

    private fun clickbaitVerdict(score: Int): String = when {
        score >= 60 -> "High Clickbait"
        score >= 35 -> "Mild Sensationalism"
        else -> "Clean Signal"
    }

    fun summarizePage(snapshot: PageSnapshot): PageSummaryResult {
        val analysis = analyzeArticle(snapshot.title, snapshot.paragraphs)
        if (snapshot.paragraphs.isEmpty()) {
            return PageSummaryResult(
                title = snapshot.title,
                url = snapshot.url,
                tldr = "Open any webpage in Explore, then tap Refresh for instant Rust on-device summarization & Anti-Clickbait analysis.",
                keyPoints = emptyList(),
                headings = snapshot.headings,
                wordCount = 0,
                readTimeMinutes = 1,
                linkCount = snapshot.linkCount,
                analysis = analysis,
                poweredByRust = M1caRustCore.isRustLoaded
            )
        }

        val tldr = snapshot.paragraphs.first().take(280).let {
            if (snapshot.paragraphs.first().length > 280) "$it…" else it
        }
        val joined = snapshot.paragraphs.joinToString("\n")
        val rustBullets = M1caRustCore.summarizeText(joined, 5)
        val keyPoints = if (!rustBullets.isNullOrEmpty()) rustBullets else {
            snapshot.paragraphs
                .flatMap { it.split(Regex("(?<=[.!?])\\s+")) }
                .map { it.trim() }
                .filter { it.length in 50..240 }
                .distinct()
                .take(5)
                .ifEmpty { snapshot.paragraphs.take(3).map { it.take(180) } }
        }

        return PageSummaryResult(
            title = snapshot.title,
            url = snapshot.url,
            tldr = tldr,
            keyPoints = keyPoints,
            headings = snapshot.headings.take(8),
            wordCount = snapshot.wordCount,
            readTimeMinutes = snapshot.readTimeMinutes,
            linkCount = snapshot.linkCount,
            analysis = analysis,
            poweredByRust = !rustBullets.isNullOrEmpty()
        )
    }

    fun generateLocalChatReply(
        prompt: String,
        snapshot: PageSnapshot?,
        sessionBlocked: Int,
        sessionStripped: Int,
        searchEngine: SearchEngine
    ): AiChatMessage {
        val lower = prompt.lowercase(Locale.ROOT)
        if (lower.contains("ringkas") || lower.contains("summar") || lower.contains("clickbait") || lower.contains("tldr")) {
            return if (snapshot != null && snapshot.paragraphs.isNotEmpty()) {
                val sum = summarizePage(snapshot)
                AiChatMessage(
                    text = "${sum.title}\nSignal: ${sum.analysis.signalPercent}% • ${sum.analysis.verdict} (${sum.analysis.clickbaitScore}/100)\n\nDirect Answer:\n${sum.analysis.directAnswer}\n\n" +
                        sum.keyPoints.joinToString("\n") { "• $it" },
                    isUser = false,
                    meta = if (sum.poweredByRust) "m1ca Rust AI" else "m1ca On-Device AI"
                )
            } else {
                AiChatMessage(text = "Buka halaman web di Explore terlebih dulu, lalu minta saya meringkas atau cek clickbait-nya.", isUser = false, meta = "m1ca AI")
            }
        }

        if (lower.contains("x-ray") || lower.contains("xray") || lower.contains("priva") || lower.contains("iklan")) {
            val mbSaved = String.format(Locale.ROOT, "%.1f MB", sessionBlocked * 0.085)
            return AiChatMessage(
                text = "m1ca Shield (${M1caRustCore.engineLabel}):\n• $sessionBlocked iklan/pelacak diblokir (~$mbSaved kuota dihemat)\n• $sessionStripped parameter URL dibersihkan\n• HTTPS-Only, Anti-FP, Anti-WebRTC & 3P Cookies block aktif.",
                isUser = false,
                meta = "m1ca Privacy X-Ray"
            )
        }

        if (lower.startsWith("cari ") || lower.startsWith("search ") || lower.startsWith("buka ") || lower.startsWith("open ") || lower.startsWith("google ")) {
            val query = prompt.substringAfter(" ").trim()
            val url = if (query.contains(".") && !query.contains(" ")) {
                if (query.startsWith("http")) query else "https://$query"
            } else {
                (if (lower.startsWith("google ")) SearchEngine.GOOGLE else searchEngine).buildSearchUrl(query)
            }
            return AiChatMessage(
                text = "Siap membuka \"$query\" dengan perisai m1ca.",
                isUser = false,
                meta = "m1ca Agent",
                actionLabel = "Open in Explore",
                actionUrl = url
            )
        }

        if (snapshot != null && snapshot.paragraphs.isNotEmpty()) {
            val keywords = lower.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }
            val matched = snapshot.paragraphs
                .map { p -> p to keywords.count { k -> p.lowercase(Locale.ROOT).contains(k) } }
                .filter { it.second > 0 }
                .sortedByDescending { it.second }
                .take(3)
                .map { it.first }
            if (matched.isNotEmpty()) {
                return AiChatMessage(
                    text = "Berdasarkan ${snapshot.title}:\n\n" + matched.joinToString("\n\n") { it.take(260) },
                    isUser = false,
                    meta = "m1ca Context AI"
                )
            }
        }

        val searchUrl = searchEngine.buildSearchUrl(prompt)
        return AiChatMessage(
            text = "m1ca AI berjalan 100% privat di perangkat (Rust engine). Saya bisa cek clickbait, meringkas artikel, scan Page X-Ray, atau cari \"$prompt\" di ${searchEngine.displayName}.",
            isUser = false,
            meta = "m1ca AI",
            actionLabel = "Search ${searchEngine.displayName}",
            actionUrl = searchUrl
        )
    }

    fun callOptionalByokApi(prompt: String, snapshot: PageSnapshot?, config: PrivacyConfig): String? {
        val ctx = redactedContext(snapshot)
        val system = "You are m1ca AI, a fast privacy browser assistant. Active page: ${redactText(snapshot?.title ?: "None", 200)}.\n$ctx"
        return callProviderText(system, redactText(prompt, 2000), config, maxTokens = 450)
    }

    /**
     * Multi-Provider AI Client supporting OpenAI, Anthropic Claude, Google Gemini, OpenRouter,
     * Groq, DeepSeek, and Hermes / Custom OpenAI-compatible backends.
     * Every call passes through Hermes Agent's RequestGate & AuditLog.
     */
    fun callProviderText(
        systemPrompt: String,
        userPrompt: String,
        config: PrivacyConfig,
        maxTokens: Int = 450,
        imageBase64: String? = null,
        imageMime: String? = null
    ): String? {
        val provider = AiProvider.fromName(config.aiProvider)
        if (provider == AiProvider.ON_DEVICE) return null
        val apiKey = config.aiApiKey.trim()
        if (apiKey.isEmpty()) return null

        val rawEndpoint = config.aiEndpointUrl.trim().ifEmpty { provider.defaultEndpoint }
        val model = config.aiModelName.trim().ifEmpty { provider.defaultModel }
        val endpoint = if (provider == AiProvider.GEMINI || rawEndpoint.contains("generativelanguage.googleapis.com")) {
            if (rawEndpoint.contains(":generateContent")) {
                rawEndpoint.replace("{model}", model)
            } else {
                "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
            }
        } else {
            rawEndpoint
        }
        if (endpoint.isEmpty() || !endpoint.startsWith("https://")) return null

        val host = AdBlockEngine.extractHost(endpoint.lowercase(Locale.ROOT)).orEmpty()
        val confirmed = host in config.sessionConfirmedByokHosts
        val gate = RequestGate.decide(
            url = endpoint,
            kind = RequestGate.RequestKind.BYOK,
            config = config,
            adBlockEngine = AdBlockEngine(),
            byokHostConfirmed = confirmed
        )
        if (gate !is RequestGate.Decision.Allow) {
            AuditLog.recordEvent(
                host = host, kind = "BYOK", decision = "block",
                reason = (gate as? RequestGate.Decision.Block)?.reason?.name ?: "HOST_NOT_ALLOWED",
                detail = "endpoint not on the BYOK allowlist"
            )
            return null
        }

        if (!allowByokCall()) {
            AuditLog.recordEvent(host, "BYOK", "block", "RATE_LIMITED", "min interval not elapsed")
            return null
        }

        val isClaude = provider == AiProvider.CLAUDE || host.contains("anthropic.com")
        val isGemini = provider == AiProvider.GEMINI || host.contains("generativelanguage.googleapis.com")

        return runCatching {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12_000
                readTimeout = 24_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("DNT", "1")
                when {
                    isClaude -> {
                        setRequestProperty("x-api-key", apiKey)
                        setRequestProperty("anthropic-version", "2023-06-01")
                    }
                    isGemini -> {
                        setRequestProperty("x-goog-api-key", apiKey)
                    }
                    else -> {
                        setRequestProperty("Authorization", "Bearer $apiKey")
                    }
                }
            }

            val hasImage = !imageBase64.isNullOrEmpty() && !imageMime.isNullOrEmpty()

            val payload = when {
                isClaude -> {
                    val blocks = JSONArray()
                    if (hasImage) {
                        blocks.put(
                            JSONObject().put("type", "image").put(
                                "source",
                                JSONObject().put("type", "base64")
                                    .put("media_type", imageMime)
                                    .put("data", imageBase64)
                            )
                        )
                    }
                    blocks.put(JSONObject().put("type", "text").put("text", userPrompt))
                    JSONObject()
                        .put("model", model)
                        .put("max_tokens", maxTokens)
                        .put("system", systemPrompt)
                        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", blocks)))
                        .toString()
                }

                isGemini -> {
                    val parts = JSONArray()
                    if (hasImage) {
                        parts.put(
                            JSONObject().put(
                                "inlineData",
                                JSONObject().put("mimeType", imageMime).put("data", imageBase64)
                            )
                        )
                    }
                    parts.put(JSONObject().put("text", userPrompt))
                    JSONObject()
                        .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                        .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
                        .put("generationConfig", JSONObject().put("maxOutputTokens", maxTokens))
                        .toString()
                }

                else -> {
                    val userContent: Any = if (hasImage) {
                        JSONArray()
                            .put(JSONObject().put("type", "text").put("text", userPrompt))
                            .put(
                                JSONObject().put("type", "image_url").put(
                                    "image_url",
                                    JSONObject().put("url", "data:$imageMime;base64,$imageBase64")
                                )
                            )
                    } else userPrompt
                    JSONObject()
                        .put("model", model)
                        .put(
                            "messages",
                            JSONArray()
                                .put(JSONObject().put("role", "system").put("content", systemPrompt))
                                .put(JSONObject().put("role", "user").put("content", userContent))
                        )
                        .put("max_tokens", maxTokens)
                        .toString()
                }
            }

            AuditLog.recordEvent(host, "BYOK", "allow", "ALLOWED", "${provider.displayName} (${payload.length} chars)")
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
            if (conn.responseCode in 200..299) {
                val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
                val json = JSONObject(body)
                when {
                    isClaude -> json.optJSONArray("content")?.optJSONObject(0)?.optString("text")?.trim()?.ifEmpty { null }
                    isGemini -> json.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text")?.trim()?.ifEmpty { null }
                    else -> json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.trim()?.ifEmpty { null }
                }
            } else null
        }.getOrNull()
    }

    /** Largest attachment accepted: 4 MB raw. */
    const val MAX_ATTACHMENT_BYTES = 4 * 1024 * 1024

    /**
     * Multimodal BYOK call: prompt plus one binary attachment.
     * OpenAI-compatible gets an image_url data URL, Anthropic an image base64
     * block, Gemini an inlineData part. Same gate, same audit, same rate limit
     * as callProviderText — the attachment does not open a second path out.
     */
    fun callProviderWithAttachment(
        prompt: String,
        mimeType: String,
        bytes: ByteArray,
        snapshot: PageSnapshot?,
        config: PrivacyConfig,
        maxTokens: Int = 700
    ): String? {
        if (bytes.isEmpty() || bytes.size > MAX_ATTACHMENT_BYTES) return null
        val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        val ctx = redactedContext(snapshot)
        val system = "You are m1ca AI, a fast privacy browser assistant. Active page: ${redactText(snapshot?.title ?: "None", 200)}.\n$ctx"
        return callProviderText(system, redactText(prompt, 2000), config, maxTokens, b64, mimeType)
    }

    /**
     * The exact payload that would be sent, redacted, for the confirmation surface.
     * Showing what leaves the device is a feature: the user can see the context is
     * trimmed and that query strings are gone before agreeing to send it.
     */
    fun buildByokPayloadPreview(prompt: String, snapshot: PageSnapshot?, config: PrivacyConfig): String {
        val ctx = redactedContext(snapshot)
        return "Endpoint: ${config.aiEndpointUrl.trim().ifBlank { "(none)" }}\n" +
            "Model: ${config.aiModelName}\n" +
            "Host: ${AdBlockEngine.extractHost(config.aiEndpointUrl.lowercase(Locale.ROOT)) ?: "(none)"}\n" +
            "Host on allowlist: ${RequestGate.isByokHostAllowed(AdBlockEngine.extractHost(config.aiEndpointUrl.lowercase(Locale.ROOT)).orEmpty())}\n" +
            "\n— system —\nActive page: ${redactText(snapshot?.title ?: "None", 200)}\n$ctx\n" +
            "\n— user —\n${redactText(prompt, 2000)}"
    }

    /** Page context that is safe to transmit: no query strings, no tokens, capped length. */
    fun redactedContext(snapshot: PageSnapshot?): String = snapshot?.paragraphs
        ?.take(4)
        ?.joinToString("\n") { redactText(it, 600) }
        ?.take(1500)
        .orEmpty()

    /** Strips URL query strings and token-shaped substrings, then clips to [maxChars]. */
    fun redactText(text: String, maxChars: Int): String {
        var out = text
        out = Regex("https?://[^\\s)\"']+").replace(out) { m ->
            val raw = m.value.substringBefore('#').substringBefore('?')
            raw
        }
        out = Regex("(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]{8,}").replace(out, "$1[redacted]")
        out = Regex("\\b[A-Za-z0-9_-]{32,}\\b").replace(out, "[token]")
        return if (out.length > maxChars) out.take(maxChars) + "…" else out
    }

    data class RedactionDiff(
        val before: String,
        val after: String,
        val urlsTrimmed: Int,
        val tokensMasked: Int,
        val truncated: Boolean
    ) {
        val changed: Boolean get() = urlsTrimmed > 0 || tokensMasked > 0 || truncated
    }

    /**
     * What redaction would remove, item by item — the user-facing proof that the
     * context leaving the device is trimmed, not just a claim that it is.
     */
    fun redactionDiff(text: String, maxChars: Int = 2000): RedactionDiff {
        val urlRe = Regex("https?://[^\\s)\"']+")
        val tokenRe = Regex("\\b[A-Za-z0-9_-]{32,}\\b")
        val bearerRe = Regex("(?i)bearer\\s+[A-Za-z0-9._~+/=-]{8,}")

        val urlsTrimmed = urlRe.findAll(text).count { m ->
            val raw = m.value
            raw.contains('?') || raw.contains('#')
        }
        val tokensMasked = tokenRe.findAll(text).count() + bearerRe.findAll(text).count()
        val clipped = if (text.length > maxChars) text.take(maxChars) + "…" else text
        val after = redactText(text, maxChars)

        return RedactionDiff(
            before = clipped,
            after = after,
            urlsTrimmed = urlsTrimmed,
            tokensMasked = tokensMasked,
            truncated = text.length > maxChars
        )
    }

    /** Plain-text version of the diff for the confirmation sheet. */
    fun buildRedactionDiffText(text: String, maxChars: Int = 2000): String {
        val d = redactionDiff(text, maxChars)
        if (!d.changed) return "Nothing to redact — the payload is already clean."
        val sb = StringBuilder()
        sb.append("redaction: ")
        sb.append("${d.urlsTrimmed} url(s) stripped of query/fragment, ")
        sb.append("${d.tokensMasked} token(s) masked")
        if (d.truncated) sb.append(", truncated to $maxChars chars")
        sb.append("\n\n— before —\n").append(d.before)
        sb.append("\n\n— after —\n").append(d.after)
        return sb.toString()
    }

    @Volatile
    private var lastByokCallAt: Long = 0L

    private fun allowByokCall(): Boolean {
        val now = System.currentTimeMillis()
        return synchronized(this) {
            if (now - lastByokCallAt < BYOK_MIN_INTERVAL_MS) {
                false
            } else {
                lastByokCallAt = now
                true
            }
        }
    }

    private const val BYOK_MIN_INTERVAL_MS = 1_200L

    fun buildResearchBrief(topic: String, primaryEngine: SearchEngine): ResearchBrief {
        val clean = topic.trim()
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val sources = listOf(
            ResearchSource("$clean — Google Index", "Google", SearchEngine.GOOGLE.buildSearchUrl(clean), "Fastest real-time web results"),
            ResearchSource("$clean — Private Search", primaryEngine.displayName, primaryEngine.buildSearchUrl(clean), "Zero-profiling overview"),
            ResearchSource("$clean — Encyclopedia", "Wikipedia", "https://en.wikipedia.org/w/index.php?search=$encoded", "Core concepts & references"),
            ResearchSource("$clean — Independent Index", "Brave Search", "https://search.brave.com/search?q=$encoded", "Independent web ranking"),
            ResearchSource("$clean — Papers & PDFs", "PDF Search", "https://www.google.com/search?q=$encoded+filetype%3Apdf", "Whitepapers & docs")
        )
        return ResearchBrief(
            topic = clean,
            overview = "Multi-engine research workspace for \"$clean\". Open any source in Explore or compare two sources side-by-side in Split View.",
            angles = listOf(
                "Core concepts & architecture behind $clean",
                "Real-world benchmarks & trade-offs",
                "Privacy, security & open-source ecosystem",
                "Primary papers & official documentation"
            ),
            sources = sources
        )
    }
}
