package com.m1ca.browser.ai

import android.webkit.WebView
import com.m1ca.browser.nativecore.M1caRustCore
import com.m1ca.browser.privacy.PrivacyConfig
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

data class PageSummaryResult(
    val title: String,
    val url: String,
    val tldr: String,
    val keyPoints: List<String>,
    val headings: List<String>,
    val wordCount: Int,
    val readTimeMinutes: Int,
    val linkCount: Int,
    val poweredByRust: Boolean
)

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val meta: String = if (isUser) "You" else "m1ca AI",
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
 * m1ca Rust-accelerated On-Device AI & Live DOM X-Ray Engine (plus optional BYOK LLM API).
 */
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
              title: title,
              url: url,
              headings: headings,
              paragraphs: paragraphs,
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
                title = title,
                url = url,
                paragraphs = paragraphs,
                headings = headings,
                linkCount = obj.optInt("links", 0),
                scriptCount = obj.optInt("scripts", 0),
                imageCount = obj.optInt("images", 0),
                iframeCount = obj.optInt("iframes", 0),
                storageKeyCount = obj.optInt("storageKeys", 0),
                wordCount = words,
                readTimeMinutes = max(1, (words + 199) / 200)
            )
        }.getOrNull()

        return parsed ?: PageSnapshot(
            title = fallbackTitle.ifBlank { "No active webpage" },
            url = fallbackUrl,
            paragraphs = emptyList(),
            headings = emptyList(),
            linkCount = 0,
            scriptCount = 0,
            imageCount = 0,
            iframeCount = 0,
            storageKeyCount = 0,
            wordCount = 0,
            readTimeMinutes = 1
        )
    }

    fun summarizePage(snapshot: PageSnapshot): PageSummaryResult {
        if (snapshot.paragraphs.isEmpty()) {
            return PageSummaryResult(
                title = snapshot.title,
                url = snapshot.url,
                tldr = "Open any webpage in Explore, then tap Refresh to generate an instant Rust-powered on-device summary with zero cloud upload.",
                keyPoints = emptyList(),
                headings = snapshot.headings,
                wordCount = 0,
                readTimeMinutes = 1,
                linkCount = snapshot.linkCount,
                poweredByRust = M1caRustCore.isRustLoaded
            )
        }

        val tldr = snapshot.paragraphs.first().take(280).let {
            if (snapshot.paragraphs.first().length > 280) "$it…" else it
        }

        // Try native Rust summarizer first for zero-GC speed
        val joined = snapshot.paragraphs.joinToString("\n")
        val rustBullets = M1caRustCore.summarizeText(joined, 5)
        val keyPoints = if (!rustBullets.isNullOrEmpty()) {
            rustBullets
        } else {
            snapshot.paragraphs
                .flatMap { it.split(Regex("(?<=[.!?])\\s+")) }
                .map { it.trim() }
                .filter { it.length in 50..240 }
                .distinct()
                .sortedByDescending { s ->
                    var score = if (s.length in 75..175) 4 else 1
                    if (s.any { it.isDigit() }) score += 2
                    if (snapshot.headings.any { h -> h.split(" ").any { w -> w.length > 4 && s.contains(w, true) } }) score += 3
                    score
                }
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

        if (lower.contains("ringkas") || lower.contains("summar") || lower.contains("tldr")) {
            return if (snapshot != null && snapshot.paragraphs.isNotEmpty()) {
                val sum = summarizePage(snapshot)
                AiChatMessage(
                    text = "${sum.title} (${sum.readTimeMinutes} min read • ${sum.wordCount} words)\n\n${sum.tldr}\n\n" +
                        sum.keyPoints.joinToString("\n") { "• $it" },
                    isUser = false,
                    meta = if (sum.poweredByRust) "m1ca Rust AI • Summary" else "m1ca On-Device AI • Summary"
                )
            } else {
                AiChatMessage(
                    text = "Belum ada halaman aktif di Explore. Buka situs dulu (misalnya via Google atau Wikipedia), lalu minta saya meringkasnya.",
                    isUser = false,
                    meta = "m1ca AI"
                )
            }
        }

        if (lower.contains("x-ray") || lower.contains("xray") || lower.contains("priva") || lower.contains("iklan") || lower.contains("audit")) {
            val domInfo = if (snapshot != null && snapshot.url.startsWith("http")) {
                "\n• Halaman aktif: ${snapshot.scriptCount} scripts, ${snapshot.iframeCount} iframes, ${snapshot.linkCount} links, ${snapshot.storageKeyCount} localStorage keys"
            } else ""
            return AiChatMessage(
                text = "m1ca Privacy & X-Ray Report (${M1caRustCore.engineLabel}):\n• $sessionBlocked iklan & pelacak diblokir sesi ini\n• $sessionStripped parameter tracking URL dibersihkan\n• HTTPS-Only, Anti-Fingerprinting, Anti-WebRTC & 3P Cookie block aktif$domInfo",
                isUser = false,
                meta = "m1ca Privacy X-Ray"
            )
        }

        if (lower.startsWith("cari ") || lower.startsWith("search ") || lower.startsWith("buka ") || lower.startsWith("open ") || lower.startsWith("google ")) {
            val query = prompt.substringAfter(" ").trim()
            val url = if (query.contains(".") && !query.contains(" ")) {
                if (query.startsWith("http")) query else "https://$query"
            } else {
                val eng = if (lower.startsWith("google ")) SearchEngine.GOOGLE else searchEngine
                eng.buildSearchUrl(query)
            }
            return AiChatMessage(
                text = "Siap membuka \"$query\" secara bersih dengan perisai m1ca.",
                isUser = false,
                meta = "m1ca Agent Action",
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
                    text = "Dari halaman aktif (${snapshot.title}):\n\n" + matched.joinToString("\n\n") { it.take(260) },
                    isUser = false,
                    meta = "m1ca Context AI"
                )
            }
        }

        val searchUrl = searchEngine.buildSearchUrl(prompt)
        return AiChatMessage(
            text = "m1ca AI berjalan 100% privat di perangkat (tanpa telemetri). Saya bisa meringkas halaman, menjalankan Page X-Ray, mengaktifkan Element Zapper, atau mencari \"$prompt\" di ${searchEngine.displayName}.",
            isUser = false,
            meta = "m1ca On-Device AI",
            actionLabel = "Search on ${searchEngine.displayName}",
            actionUrl = searchUrl
        )
    }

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
            val ctx = snapshot?.paragraphs?.take(4)?.joinToString("\n")?.take(1500).orEmpty()
            val messages = JSONArray().apply {
                put(JSONObject().put("role", "system").put(
                    "content",
                    "You are m1ca AI, an ultra-fast privacy browser assistant. Active page: ${snapshot?.title ?: "None"}. Context:\n$ctx"
                ))
                put(JSONObject().put("role", "user").put("content", prompt))
            }
            val payload = JSONObject().put("model", config.aiModelName).put("messages", messages).put("max_tokens", 450).toString()
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
            if (conn.responseCode in 200..299) {
                val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
                JSONObject(body).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.trim()?.ifEmpty { null }
            } else null
        }.getOrNull()
    }

    fun buildResearchBrief(topic: String, primaryEngine: SearchEngine): ResearchBrief {
        val clean = topic.trim()
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val sources = listOf(
            ResearchSource("$clean — Google Index", "Google", SearchEngine.GOOGLE.buildSearchUrl(clean), "Broadest real-time web results"),
            ResearchSource("$clean — Private Search", primaryEngine.displayName, primaryEngine.buildSearchUrl(clean), "Zero-profiling search overview"),
            ResearchSource("$clean — Encyclopedia", "Wikipedia", "https://en.wikipedia.org/w/index.php?search=$encoded", "Core concepts & references"),
            ResearchSource("$clean — Independent Index", "Brave Search", "https://search.brave.com/search?q=$encoded", "Independent web ranking"),
            ResearchSource("$clean — Papers & PDFs", "Research PDFs", "https://www.google.com/search?q=$encoded+filetype%3Apdf", "Whitepapers & technical docs")
        )
        return ResearchBrief(
            topic = clean,
            overview = "Multi-engine research workspace for \"$clean\". Tap any source to inspect it in Explore or open two sources side-by-side in Split View.",
            angles = listOf(
                "Core architecture & definitions of $clean",
                "Privacy, performance & security benchmarks",
                "Real-world implementations & comparisons",
                "Primary documentation & verified sources"
            ),
            sources = sources
        )
    }
}
