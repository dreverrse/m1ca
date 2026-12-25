package com.obsidian.browser.ai

import android.webkit.WebView
import com.obsidian.browser.privacy.PrivacyConfig
import com.obsidian.browser.privacy.SearchEngine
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

data class PageSnapshot(
    val title: String,
    val url: String,
    val paragraphs: List<String>,
    val headings: List<String>,
    val linkCount: Int,
    val wordCount: Int,
    val readTimeMinutes: Int
)

data class PageSummaryResult(
    val title: String,
    val url: String,
    val tldr: String,
    val keyPoints: List<String>,
    val headings: List<String>,
    val wordCount: Int,
    val readTimeMinutes: Int,
    val linkCount: Int
)

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val meta: String = if (isUser) "You" else "Obsidian AI",
    val actionLabel: String? = null,
    val actionUrl: String? = null
)

enum class AgentTaskStatus { RUNNING, COMPLETED, FAILED }

data class AgentTaskRecord(
    val id: String = UUID.randomUUID().toString(),
    val goal: String,
    val steps: List<String>,
    val summary: String,
    val status: AgentTaskStatus,
    val targetUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class ResearchSource(
    val title: String,
    val provider: String,
    val url: String,
    val note: String
)

data class ResearchBrief(
    val topic: String,
    val overview: String,
    val angles: List<String>,
    val sources: List<ResearchSource>,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Hybrid On-Device + Optional BYOK AI Engine.
 * Works 100% locally & privately out of the box with zero API keys or telemetry.
 * If the user configures their own OpenAI-compatible API key in Settings, chat can optionally call it.
 */
object ObsidianAiEngine {

    private val PAGE_EXTRACT_JS = """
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
            var links = document.querySelectorAll('a[href]').length;
            return JSON.stringify({title:title, url:url, headings:headings, paragraphs:paragraphs, links:links});
          }catch(e){
            return JSON.stringify({title:document.title||'', url:location.href||'', headings:[], paragraphs:[], links:0});
          }
        })();
    """.trimIndent()

    fun extractPageSnapshot(webView: WebView, fallbackTitle: String, fallbackUrl: String, onResult: (PageSnapshot) -> Unit) {
        webView.evaluateJavascript(PAGE_EXTRACT_JS) { rawJson ->
            val snapshot = parseSnapshotJson(rawJson, fallbackTitle, fallbackUrl)
            onResult(snapshot)
        }
    }

    fun parseSnapshotJson(rawEvaluated: String?, fallbackTitle: String, fallbackUrl: String): PageSnapshot {
        val parsed = runCatching {
            if (rawEvaluated.isNullOrBlank() || rawEvaluated == "null") return@runCatching null
            // evaluateJavascript wraps returned string in JSON quotes
            val unquoted = if (rawEvaluated.startsWith("\"")) {
                JSONObject("{\"v\":$rawEvaluated}").getString("v")
            } else {
                rawEvaluated
            }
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
            val links = obj.optInt("links", 0)
            val words = paragraphs.sumOf { it.split(Regex("\\s+")).count { w -> w.isNotBlank() } }
            val minutes = max(1, (words + 199) / 200)
            PageSnapshot(
                title = title,
                url = url,
                paragraphs = paragraphs,
                headings = headings,
                linkCount = links,
                wordCount = words,
                readTimeMinutes = minutes
            )
        }.getOrNull()

        return parsed ?: PageSnapshot(
            title = fallbackTitle.ifBlank { "No active webpage" },
            url = fallbackUrl,
            paragraphs = emptyList(),
            headings = emptyList(),
            linkCount = 0,
            wordCount = 0,
            readTimeMinutes = 1
        )
    }

    fun summarizePage(snapshot: PageSnapshot): PageSummaryResult {
        if (snapshot.paragraphs.isEmpty()) {
            return PageSummaryResult(
                title = snapshot.title,
                url = snapshot.url,
                tldr = "Open any article or webpage in Explore, then tap Refresh to generate an instant on-device summary with zero data sent to external servers.",
                keyPoints = emptyList(),
                headings = snapshot.headings,
                wordCount = 0,
                readTimeMinutes = 1,
                linkCount = snapshot.linkCount
            )
        }

        val tldr = snapshot.paragraphs.first().take(280).let {
            if (snapshot.paragraphs.first().length > 280) "$it…" else it
        }

        // Score informative sentences by length & structural position (100% local extractive summarization)
        val candidates = snapshot.paragraphs
            .flatMap { it.split(Regex("(?<=[.!?])\\s+")) }
            .map { it.trim() }
            .filter { it.length in 55..240 }
            .distinct()

        val keyPoints = candidates
            .sortedByDescending { sentence ->
                var score = 0
                if (sentence.any { it.isDigit() }) score += 2
                if (sentence.length in 80..180) score += 3
                if (snapshot.headings.any { h -> h.split(" ").any { w -> w.length > 4 && sentence.contains(w, true) } }) {
                    score += 4
                }
                score
            }
            .take(5)
            .ifEmpty { snapshot.paragraphs.take(3).map { it.take(180) } }

        return PageSummaryResult(
            title = snapshot.title,
            url = snapshot.url,
            tldr = tldr,
            keyPoints = keyPoints,
            headings = snapshot.headings.take(8),
            wordCount = snapshot.wordCount,
            readTimeMinutes = snapshot.readTimeMinutes,
            linkCount = snapshot.linkCount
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

        // 1. Direct summary request
        if (lower.contains("ringkas") || lower.contains("summar") || lower.contains("tldr")) {
            return if (snapshot != null && snapshot.paragraphs.isNotEmpty()) {
                val sum = summarizePage(snapshot)
                val bullets = sum.keyPoints.joinToString("\n") { "• $it" }
                AiChatMessage(
                    text = "${sum.title} (${sum.readTimeMinutes} min read, ${sum.wordCount} words)\n\n${sum.tldr}\n\nKey Takeaways:\n$bullets",
                    isUser = false,
                    meta = "Obsidian On-Device AI • Page Summary"
                )
            } else {
                AiChatMessage(
                    text = "Belum ada halaman web aktif yang dibuka. Buka situs di tab Explore terlebih dahulu, lalu tanyakan ringkasannya di sini.",
                    isUser = false,
                    meta = "Obsidian On-Device AI"
                )
            }
        }

        // 2. Privacy audit request
        if (lower.contains("priva") || lower.contains("iklan") || lower.contains("track") || lower.contains("aman")) {
            return AiChatMessage(
                text = "Status Perisai Liquid Obsidian:\n• $sessionBlocked iklan & pelacak telah diblokir sesi ini\n• $sessionStripped parameter tracking URL dibersihkan\n• HTTPS-Only, Anti-Fingerprinting, Anti-WebRTC & Blokir 3P Cookies aktif\n• Semua riwayat & cookie otomatis terhapus saat keluar.",
                isUser = false,
                meta = "Obsidian Privacy Audit"
            )
        }

        // 3. Direct search / open request
        if (lower.startsWith("cari ") || lower.startsWith("search ") || lower.startsWith("buka ") || lower.startsWith("open ")) {
            val query = prompt.substringAfter(" ").trim()
            val url = if (query.contains(".") && !query.contains(" ")) {
                if (query.startsWith("http")) query else "https://$query"
            } else {
                searchEngine.buildSearchUrl(query)
            }
            return AiChatMessage(
                text = "Siap membuka pencarian privat untuk \"$query\" lewat ${searchEngine.displayName} tanpa pelacakan.",
                isUser = false,
                meta = "Obsidian Browser Action",
                actionLabel = "Open in Explore",
                actionUrl = url
            )
        }

        // 4. Contextual QA over the active webpage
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
                    text = "Berdasarkan halaman aktif (${snapshot.title}):\n\n" +
                        matched.joinToString("\n\n") { it.take(260) },
                    isUser = false,
                    meta = "Obsidian On-Device AI • Context Match"
                )
            }
        }

        // 5. Fallback with one-tap private search action
        val searchUrl = searchEngine.buildSearchUrl(prompt)
        return AiChatMessage(
            text = "Liquid Obsidian berjalan 100% privat di perangkat (tanpa mengirim data ke server AI eksternal). Saya bisa meringkas halaman aktif, mengaudit privasi, atau mencari \"$prompt\" secara privat via ${searchEngine.displayName}.\n\nTip: kamu juga bisa memasang API key OpenAI-compatible sendiri di Settings jika ingin respons LLM cloud opsional.",
            isUser = false,
            meta = "Obsidian On-Device AI",
            actionLabel = "Search Privately",
            actionUrl = searchUrl
        )
    }

    /**
     * Optional BYOK OpenAI-compatible chat completion (invoked ONLY if the user explicitly configured endpoint + key).
     */
    fun callOptionalByokApi(prompt: String, snapshot: PageSnapshot?, config: PrivacyConfig): String? {
        val endpoint = config.aiEndpointUrl.trim()
        val apiKey = config.aiApiKey.trim()
        if (endpoint.isEmpty() || apiKey.isEmpty() || !endpoint.startsWith("https://")) return null

        return runCatching {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $apiKey")
            }

            val contextSnippet = snapshot?.paragraphs?.take(4)?.joinToString("\n")?.take(1500).orEmpty()
            val messages = JSONArray().apply {
                put(JSONObject().put("role", "system").put(
                    "content",
                    "You are Liquid Obsidian AI, a concise, privacy-first browser assistant. Active page: ${snapshot?.title ?: "None"} (${snapshot?.url ?: ""}). Context:\n$contextSnippet"
                ))
                put(JSONObject().put("role", "user").put("content", prompt))
            }
            val payload = JSONObject()
                .put("model", config.aiModelName)
                .put("messages", messages)
                .put("max_tokens", 450)
                .toString()

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
            val code = conn.responseCode
            if (code in 200..299) {
                val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
                val root = JSONObject(body)
                root.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    ?.ifEmpty { null }
            } else null
        }.getOrNull()
    }

    fun buildResearchBrief(topic: String, primaryEngine: SearchEngine): ResearchBrief {
        val cleanTopic = topic.trim()
        val encoded = URLEncoder.encode(cleanTopic, "UTF-8")
        val sources = listOf(
            ResearchSource(
                title = "$cleanTopic — Private Web Overview",
                provider = primaryEngine.displayName,
                url = primaryEngine.buildSearchUrl(cleanTopic),
                note = "Zero-tracking primary search index"
            ),
            ResearchSource(
                title = "$cleanTopic — Encyclopedia & Fundamentals",
                provider = "Wikipedia",
                url = "https://en.wikipedia.org/w/index.php?search=$encoded",
                note = "Structured definitions, history & references"
            ),
            ResearchSource(
                title = "$cleanTopic — Independent Web Index",
                provider = "Brave Search",
                url = "https://search.brave.com/search?q=$encoded",
                note = "Independent ranking without Big Tech profiling"
            ),
            ResearchSource(
                title = "$cleanTopic — Academic & Papers",
                provider = "arXiv / Scholar Search",
                url = "https://duckduckgo.com/?q=$encoded+research+paper+filetype%3Apdf",
                note = "Technical papers & deep-dive documentation"
            )
        )
        return ResearchBrief(
            topic = cleanTopic,
            overview = "Multi-source private research workspace prepared for \"$cleanTopic\". Open any source below directly in Liquid Obsidian Explore, then switch to Page Summary or Reader Mode to extract clean key takeaways.",
            angles = listOf(
                "Core concepts & architecture behind $cleanTopic",
                "Privacy, security, and real-world trade-offs",
                "Comparisons & practical benchmarks",
                "Primary documentation & verified citations"
            ),
            sources = sources
        )
    }
}
