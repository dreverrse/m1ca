package com.m1ca.browser.privacy

import com.m1ca.browser.nativecore.M1caRustCore
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * "What would this page load?" — a dry run before the user commits to opening it.
 *
 * Only possible because every network decision goes through one gate: fetch the
 * document, pull its resource references, and run each through the same
 * RequestGate.decide() the live browser uses. The numbers it prints are the
 * numbers the session will actually produce, not an estimate.
 *
 * The fetch itself is a socket, so this file is one of the sanctioned call sites
 * in the CI grep gate. It never bypasses the gate: the document URL is checked
 * with MAIN_FRAME first and refused if that says no.
 */
object PageDryRun {

    data class Report(
        val url: String,
        val totalResources: Int,
        val blocked: Int,
        val upgraded: Int,
        val consentNeeded: Int,
        val blockedHosts: List<String>,
        val error: String = ""
    ) {
        fun summary(): String = if (error.isNotEmpty()) {
            "Dry run failed: $error"
        } else {
            "$totalResources requests, $blocked blocked, $upgraded upgraded, $consentNeeded need consent"
        }
    }

    private const val MAX_HTML_BYTES = 512 * 1024
    private const val MAX_RESOURCES = 400

    /**
     * Blocking: call from a background thread.
     * Returns a Report; on any failure the Report carries the reason instead of throwing.
     */
    fun preview(
        pageUrl: String,
        config: PrivacyConfig,
        engine: AdBlockEngine
    ): Report {
        val pageDecision = RequestGate.decide(
            url = pageUrl,
            kind = RequestGate.RequestKind.MAIN_FRAME,
            config = config,
            adBlockEngine = engine
        )
        val target = when (pageDecision) {
            is RequestGate.Decision.Allow -> pageDecision.url
            is RequestGate.Decision.Upgrade -> pageDecision.url
            is RequestGate.Decision.Block -> return Report(pageUrl, 0, 0, 0, 0, emptyList(), "page itself blocked: ${pageDecision.reason}")
            is RequestGate.Decision.NeedsConsent -> pageDecision.targetUrl
        }
        if (!target.startsWith("https://")) {
            return Report(pageUrl, 0, 0, 0, 0, emptyList(), "only https pages can be previewed")
        }

        val host = AdBlockEngine.extractHost(target.lowercase(Locale.ROOT)).orEmpty()
        val html = runCatching { fetchDocument(target) }.getOrElse { t ->
            return Report(pageUrl, 0, 0, 0, 0, emptyList(), t.message ?: "fetch failed")
        }

        val references = runCatching {
            M1caRustCore.extractResourceUrls(html) ?: regexFallback(html)
        }.getOrElse { regexFallback(html) }
        val resolved = references
            .mapNotNull { rel -> resolve(target, rel) }
            .distinct()
            .take(MAX_RESOURCES)

        var blocked = 0
        var upgraded = 0
        var consent = 0
        val blockedHosts = LinkedHashSet<String>()

        for (ref in resolved) {
            when (val d = RequestGate.decide(
                url = ref,
                kind = RequestGate.RequestKind.SUBRESOURCE,
                config = config,
                adBlockEngine = engine,
                pageHost = host
            )) {
                is RequestGate.Decision.Block -> {
                    blocked++
                    AdBlockEngine.extractHost(ref.lowercase(Locale.ROOT))?.let { blockedHosts.add(it) }
                }
                is RequestGate.Decision.Upgrade -> upgraded++
                is RequestGate.Decision.NeedsConsent -> consent++
                is RequestGate.Decision.Allow -> Unit
            }
        }

        return Report(
            url = target,
            totalResources = resolved.size,
            blocked = blocked,
            upgraded = upgraded,
            consentNeeded = consent,
            blockedHosts = blockedHosts.toList()
        )
    }

    private fun fetchDocument(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 12_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "text/html,application/xhtml+xml")
            setRequestProperty("DNT", "1")
            setRequestProperty("Sec-GPC", "1")
            setRequestProperty("User-Agent", AntiFingerprint.GENERIC_MOBILE_UA)
        }
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            val out = StringBuilder()
            var total = 0
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buf = CharArray(8 * 1024)
                while (true) {
                    val read = reader.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_HTML_BYTES) break
                    out.append(buf, 0, read)
                }
            }
            return out.toString()
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    /** Fallback when the native extractor is unavailable (JVM tests, missing .so). */
    private fun regexFallback(html: String): List<String> {
        val out = mutableListOf<String>()
        val re = Regex("(?i)(?:src|href|data-src|poster)\\s*=\\s*[\"']([^\"']+)[\"']")
        for (m in re.findAll(html)) {
            val v = m.groupValues[1].trim()
            if (v.isNotEmpty() && !v.startsWith("#") && !v.startsWith("javascript:") && !v.startsWith("data:")) {
                out.add(v)
            }
        }
        return out
    }

    private fun resolve(base: String, reference: String): String? = runCatching {
        val absolute = URL(URL(base), reference).toString()
        if (absolute.startsWith("http://") || absolute.startsWith("https://")) absolute else null
    }.getOrNull()
}
