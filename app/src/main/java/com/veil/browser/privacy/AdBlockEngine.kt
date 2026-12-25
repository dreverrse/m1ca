package com.veil.browser.privacy

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight, lock-free Ad & Tracker Blocker.
 * Uses exact + parent-domain O(labels) lookup in a HashSet plus scoped third-party URL heuristics.
 */
class AdBlockEngine {

    private val blockedDomains: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val customAllowedDomains: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Volatile
    private var loaded: Boolean = false

    fun loadFromAssets(context: Context, assetName: String = "blocklist_domains.txt") {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            runCatching {
                context.assets.open(assetName).use { stream ->
                    BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                        loadFromLines(reader.lineSequence())
                    }
                }
            }
            loaded = true
        }
    }

    fun loadFromLines(lines: Sequence<String>) {
        lines.forEach { raw ->
            val line = raw.trim().lowercase(Locale.ROOT)
            if (line.isNotEmpty() && !line.startsWith("#")) {
                blockedDomains.add(line)
            }
        }
        loaded = true
    }

    fun domainCount(): Int = blockedDomains.size

    fun allowDomain(domain: String) {
        customAllowedDomains.add(domain.trim().lowercase(Locale.ROOT))
    }

    fun clearAllowlist() {
        customAllowedDomains.clear()
    }

    fun isBlocked(requestUrl: String, pageHost: String? = null): Boolean {
        if (requestUrl.isBlank()) return false
        val lowerUrl = requestUrl.lowercase(Locale.ROOT)
        if (lowerUrl.startsWith("data:") || lowerUrl.startsWith("about:") || lowerUrl.startsWith("blob:")) {
            return false
        }

        val host = extractHost(lowerUrl) ?: return false
        if (isHostInSet(host, customAllowedDomains)) return false

        // 1. Fast domain & parent-domain match
        if (isHostInSet(host, blockedDomains)) {
            return true
        }

        // 2. Subdomain prefix patterns commonly used exclusively for ads/trackers
        if (AD_HOST_PREFIXES.any { host.startsWith(it) }) {
            return true
        }

        // 3. Third-party URL path heuristics (scoped to avoid breaking first-party content)
        val isThirdParty = pageHost != null && !isSameSite(host, pageHost.lowercase(Locale.ROOT))
        if (isThirdParty && THIRD_PARTY_URL_PATTERNS.any { lowerUrl.contains(it) }) {
            return true
        }

        // 4. High-confidence ad/tracker script filenames even on first-party proxies
        if (HIGH_CONFIDENCE_PATH_PATTERNS.any { lowerUrl.contains(it) }) {
            return true
        }

        return false
    }

    fun isBlockedUri(uri: Uri?, pageHost: String? = null): Boolean {
        if (uri == null) return false
        return isBlocked(uri.toString(), pageHost)
    }

    fun emptyBlockedResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "utf-8",
            204,
            "Blocked by Veil",
            mapOf("X-Veil-Blocked" to "1"),
            ByteArrayInputStream(ByteArray(0))
        )
    }

    private fun isHostInSet(host: String, set: Set<String>): Boolean {
        if (set.contains(host)) return true
        var dotIndex = host.indexOf('.')
        while (dotIndex != -1 && dotIndex < host.length - 1) {
            val parent = host.substring(dotIndex + 1)
            if (set.contains(parent)) return true
            dotIndex = host.indexOf('.', dotIndex + 1)
        }
        return false
    }

    private fun isSameSite(hostA: String, hostB: String): Boolean {
        if (hostA == hostB) return true
        val rootA = baseDomain(hostA)
        val rootB = baseDomain(hostB)
        return rootA == rootB
    }

    private fun baseDomain(host: String): String {
        val parts = host.split('.')
        if (parts.size <= 2) return host
        val last = parts.last()
        val secondLast = parts[parts.size - 2]
        // Handle common 2-level ccTLDs like co.id, co.uk, com.au, go.id
        return if (last.length == 2 && secondLast in SECOND_LEVEL_TLDS && parts.size >= 3) {
            "${parts[parts.size - 3]}.$secondLast.$last"
        } else {
            "$secondLast.$last"
        }
    }

    companion object {
        private val SECOND_LEVEL_TLDS = setOf("co", "com", "net", "org", "go", "ac", "or", "web", "sch", "id")

        private val AD_HOST_PREFIXES = listOf(
            "ads.",
            "ad.",
            "adserver.",
            "adservice.",
            "adtrack.",
            "analytics.",
            "metrics.",
            "telemetry.",
            "tracker.",
            "tracking.",
            "pixel.",
            "pixels.",
            "beacon.",
            "banners.",
            "popads.",
            "popunder.",
            "pagead."
        )

        private val THIRD_PARTY_URL_PATTERNS = listOf(
            "/pagead/",
            "/adserver/",
            "/adservice/",
            "/ads/js",
            "/advert/",
            "/adverts/",
            "/adframe",
            "/ad_banner",
            "/banner_ad",
            "/popunder",
            "/prebid",
            "/pixel?",
            "/pixel.gif",
            "/track?",
            "/tracking.js",
            "/telemetry",
            "/collect?v=",
            "google_ads",
            "doubleclick",
            "taboola",
            "outbrain",
            "mgid"
        )

        private val HIGH_CONFIDENCE_PATH_PATTERNS = listOf(
            "/gtag/js",
            "/gtm.js",
            "/fbevents.js",
            "/adsbygoogle.js",
            "/show_ads.js",
            "/gpt.js",
            "/pubads_impl",
            "/analytics.js",
            "/ga.js",
            "/hotjar-",
            "/clarity.js",
            "/matomo.js",
            "/piwik.js",
            "/fingerprint2",
            "/fp.min.js"
        )

        fun extractHost(url: String): String? {
            val schemeIdx = url.indexOf("://")
            val start = if (schemeIdx >= 0) schemeIdx + 3 else 0
            if (start >= url.length) return null
            var end = url.length
            for (i in start until url.length) {
                val c = url[i]
                if (c == '/' || c == '?' || c == '#' || c == ':') {
                    end = i
                    break
                }
            }
            if (end <= start) return null
            val authority = url.substring(start, end)
            val atIndex = authority.lastIndexOf('@')
            val host = if (atIndex >= 0) authority.substring(atIndex + 1) else authority
            return host.trim().lowercase(Locale.ROOT).ifEmpty { null }
        }
    }
}
