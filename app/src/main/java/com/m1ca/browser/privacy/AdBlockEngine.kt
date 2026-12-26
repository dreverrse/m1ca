package com.m1ca.browser.privacy

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse
import com.m1ca.browser.nativecore.M1caRustCore
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStreamReader
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Ad and tracker blocking engine.
 *
 * A resident compiled blocklist lives in Rust behind a handle: the rule set is
 * parsed once into a reverse-label trie and then matched in O(labels) per host,
 * independent of rule count. The Kotlin path stays as a fallback for the JVM
 * unit tests and for devices where the .so failed to load.
 *
 * Rule syntaxes accepted:
 *   hosts   — "domain", "0.0.0.0 domain", "127.0.0.1 domain", '#' comments
 *   abp     — "||domain^", "||domain^$third-party", "@@||domain^" allowlist,
 *             "domain##selector" cosmetic rules (passed on to CosmeticFilter)
 *
 * Custom user rules always win over the bundled list, and an allowlist entry wins
 * over a block rule at the same specificity.
 */
class AdBlockEngine {

    private val builtInDomains: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val customBlocked: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val customAllowed: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Volatile
    private var rulesFile: File? = null

    /** Resident native trie handle; 0 when the native engine is unavailable. */
    @Volatile
    private var nativeHandle: Int = 0

    @Volatile
    private var builtInBlob: String = ""

    @Volatile
    private var loaded: Boolean = false

    @Volatile
    private var ruleFormat: String = "hosts"

    @Volatile
    private var blocklistVersion: String = "bundled"

    /** Per-rule hit counters for pruning and the "why was this blocked" surface. */
    private val hits: ConcurrentHashMap<String, AtomicInteger> = ConcurrentHashMap()
    private val counterCap = 4096

    // -----------------------------------------------------------------------
    // Loading
    // -----------------------------------------------------------------------

    fun loadFromAssets(context: Context, assetName: String = "blocklist_domains.txt") {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            rulesFile = File(context.filesDir, "m1ca_adblock_rules.json")
            loadPersistedCustomRules()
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

    fun attachRulesFile(file: File) {
        rulesFile = file
        loadPersistedCustomRules()
    }

    /**
     * Compiles a rules blob into the resident engine.
     * A second load replaces the resident trie instead of leaking the old handle.
     */
    fun loadFromLines(lines: Sequence<String>) {
        val text = lines.joinToString("\n")
        val format = detectFormat(text)
        val sb = StringBuilder(text.length)
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) return@forEach
            val host = hostOfRuleLine(line, format) ?: return@forEach
            builtInDomains.add(host)
            sb.append(line).append('\n')
        }
        builtInBlob = sb.toString()
        ruleFormat = format
        loaded = true
        installNative()
    }

    /** Compiles the resident native trie from [builtInBlob]; releases the previous handle. */
    private fun installNative() {
        if (!M1caRustCore.isRustLoaded) return
        val blob = builtInBlob
        if (blob.isBlank()) return
        val fresh = M1caRustCore.blocklistCreate(blob, ruleFormat) ?: return
        val previous = nativeHandle
        nativeHandle = fresh
        if (previous > 0 && previous != fresh) {
            runCatching { M1caRustCore.blocklistRelease(previous) }
        }
    }

    /** Atomically swaps the blocklist contents. Used by BlocklistUpdater after verification. */
    fun replaceRules(newBlob: String, formatHint: String? = null, version: String = "bundled"): Boolean {
        val fmt = formatHint ?: detectFormat(newBlob)
        val handle = nativeHandle
        if (handle > 0 && M1caRustCore.blocklistReplace(handle, newBlob, fmt)) {
            builtInBlob = newBlob
            ruleFormat = fmt
            blocklistVersion = version
            rebuildIndex(newBlob, fmt)
            return true
        }
        builtInDomains.clear()
        loadFromLines(newBlob.lineSequence())
        blocklistVersion = version
        return true
    }

    private fun rebuildIndex(blob: String, format: String) {
        builtInDomains.clear()
        blob.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) return@forEach
            hostOfRuleLine(line, format)?.let { builtInDomains.add(it) }
        }
    }

    fun builtInCount(): Int = builtInDomains.size

    fun ruleFormatLabel(): String = ruleFormat

    fun blocklistVersionLabel(): String = blocklistVersion

    /** Snapshot for the settings screen and the session audit. */
    fun stats(): RuleStats {
        val native = if (nativeHandle > 0) M1caRustCore.blocklistStats(nativeHandle) else null
        return RuleStats(
            bundledTotal = builtInCount(),
            bundledBlocked = native?.blocked ?: builtInDomains.size,
            bundledAllowed = native?.allowed ?: 0,
            customBlocked = customBlocked.size,
            customAllowed = customAllowed.size,
            nativeEngine = nativeHandle > 0,
            format = ruleFormat
        )
    }

    data class RuleStats(
        val bundledTotal: Int,
        val bundledBlocked: Int,
        val bundledAllowed: Int,
        val customBlocked: Int,
        val customAllowed: Int,
        val nativeEngine: Boolean,
        val format: String
    )

    // -----------------------------------------------------------------------
    // Custom rules
    // -----------------------------------------------------------------------

    fun addCustomBlock(domain: String) {
        val clean = normalizeDomain(domain)
        if (clean.isNotEmpty()) {
            customAllowed.remove(clean)
            customBlocked.add(clean)
            persistCustomRules()
        }
    }

    fun removeCustomBlock(domain: String) {
        customBlocked.remove(normalizeDomain(domain))
        persistCustomRules()
    }

    fun allowDomain(domain: String) {
        val clean = normalizeDomain(domain)
        if (clean.isNotEmpty()) {
            customBlocked.remove(clean)
            customAllowed.add(clean)
            persistCustomRules()
        }
    }

    fun removeAllowedDomain(domain: String) {
        customAllowed.remove(normalizeDomain(domain))
        persistCustomRules()
    }

    fun isSiteAllowed(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        return isHostInSet(normalizeDomain(host), customAllowed)
    }

    fun getCustomBlocked(): List<String> = customBlocked.sorted()
    fun getCustomAllowed(): List<String> = customAllowed.sorted()

    private fun loadPersistedCustomRules() {
        val f = rulesFile ?: return
        if (!f.exists()) return
        runCatching {
            val root = JSONObject(f.readText(Charsets.UTF_8))
            root.optJSONArray("blocked")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val d = normalizeDomain(arr.optString(i))
                    if (d.isNotEmpty()) customBlocked.add(d)
                }
            }
            root.optJSONArray("allowed")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val d = normalizeDomain(arr.optString(i))
                    if (d.isNotEmpty()) customAllowed.add(d)
                }
            }
            root.optString("version", "").takeIf { it.isNotBlank() }?.let { blocklistVersion = it }
        }
    }

    private fun persistCustomRules() {
        val f = rulesFile ?: return
        runCatching {
            val obj = JSONObject()
            obj.put("blocked", JSONArray(customBlocked.sorted()))
            obj.put("allowed", JSONArray(customAllowed.sorted()))
            obj.put("version", blocklistVersion)
            f.parentFile?.mkdirs()
            f.writeText(obj.toString(), Charsets.UTF_8)
        }
    }

    // -----------------------------------------------------------------------
    // Matching
    // -----------------------------------------------------------------------

    fun isBlocked(requestUrl: String, pageHost: String? = null): Boolean {
        if (requestUrl.isBlank()) return false
        val lowerUrl = requestUrl.lowercase(Locale.ROOT)
        if (lowerUrl.startsWith("data:") || lowerUrl.startsWith("about:") || lowerUrl.startsWith("blob:")) return false

        val host = extractHost(lowerUrl) ?: return false
        val cleanPageHost = pageHost?.lowercase(Locale.ROOT)

        // 1. User allowlist beats everything, including the bundled list.
        if (isHostInSet(host, customAllowed)) return false
        if (cleanPageHost != null && isHostInSet(cleanPageHost, customAllowed)) return false

        // 2. User blocklist.
        if (isHostInSet(host, customBlocked)) {
            recordHit(host)
            return true
        }

        // 3. Resident native trie (handles ABP @@ allowlist internally).
        if (nativeHandle > 0) {
            val nativeHit = M1caRustCore.blocklistMatches(nativeHandle, host)
            if (nativeHit == true) {
                recordHit(host)
                return true
            }
            if (nativeHit == false) {
                // Native is authoritative for the bundled list; heuristics still apply.
                if (matchesHeuristic(host, lowerUrl, cleanPageHost)) {
                    recordHit(host)
                    return true
                }
                return false
            }
        }

        // 4. Kotlin fallback for the bundled list.
        if (isHostInSet(host, builtInDomains)) {
            recordHit(host)
            return true
        }

        // 5. Structural heuristics: host prefixes and well-known tracking paths.
        if (matchesHeuristic(host, lowerUrl, cleanPageHost)) {
            recordHit(host)
            return true
        }
        return false
    }

    private fun matchesHeuristic(host: String, lowerUrl: String, cleanPageHost: String?): Boolean {
        if (AD_HOST_PREFIXES.any { host.startsWith(it) }) return true

        val isThirdParty = cleanPageHost != null && !isSameSite(host, cleanPageHost)
        if (isThirdParty && THIRD_PARTY_URL_PATTERNS.any { lowerUrl.contains(it) }) return true
        if (HIGH_CONFIDENCE_PATH_PATTERNS.any { lowerUrl.contains(it) }) return true
        // Streamer ad endpoints on the same host as the video (YouTube serves its
        // pre-roll from youtube.com). Blocking by host is impossible there.
        if (STREAM_AD_PATTERNS.any { lowerUrl.contains(it) }) return true
        return false
    }

    private fun recordHit(host: String) {
        if (hits.size >= counterCap) return
        hits.computeIfAbsent(host) { AtomicInteger(0) }.incrementAndGet()
    }

    /** Most-hit hosts in this session, for the audit export and rule pruning. */
    fun topHitHosts(limit: Int = 20): List<Pair<String, Int>> =
        hits.entries
            .sortedByDescending { it.value.get() }
            .take(limit)
            .map { it.key to it.value.get() }

    /** Bytes saved estimate: each blocked request is assumed to be a fixed mean size. */
    fun estimatedBytesSaved(): Long = hits.values.sumOf { it.get().toLong() } * AVG_BLOCKED_RESPONSE_BYTES

    fun resetSessionCounters() = hits.clear()

    fun isBlockedUri(uri: Uri?, pageHost: String? = null): Boolean =
        uri != null && isBlocked(uri.toString(), pageHost)

    /**
     * Rule that decided a block for [host], e.g. "doubleclick.net" or
     * "custom:ads.example.com". Empty string when no rule matched (a heuristic did).
     */
    fun ruleFor(host: String): String {
        val h = normalizeDomain(host)
        if (h.isEmpty()) return ""
        if (isHostInSet(h, customBlocked)) return "custom:$h"
        if (nativeHandle > 0) {
            val native = M1caRustCore.blocklistMatchRule(nativeHandle, h)
            if (native != null) {
                val (rule, allow) = native
                if (!allow) return rule
            }
        }
        // Kotlin fallback: longest matching domain suffix in the bundled set.
        var best = ""
        var idx = h.indexOf('.')
        while (idx != -1 && idx < h.length - 1) {
            val cand = h.substring(idx + 1)
            if (builtInDomains.contains(cand) && cand.length > best.length) best = cand
            idx = h.indexOf('.', idx + 1)
        }
        if (builtInDomains.contains(h) && h.length > best.length) best = h
        return best
    }

    fun emptyBlockedResponse(): WebResourceResponse = WebResourceResponse(
        "text/plain",
        "utf-8",
        204,
        "Blocked by m1ca",
        mapOf("X-M1ca-Blocked" to "1"),
        ByteArrayInputStream(ByteArray(0))
    )

    /** Cosmetic rules (domain##selector) carried inside an ABP blob, for CosmeticFilter. */
    fun cosmeticRulesBlob(): String =
        builtInBlob.lineSequence().filter { it.contains("##") }.joinToString("\n")

    // -----------------------------------------------------------------------
    // Internals
    // -----------------------------------------------------------------------

    private fun normalizeDomain(raw: String): String {
        val trimmed = raw.trim().lowercase(Locale.ROOT)
        val extracted = if (trimmed.contains("://")) extractHost(trimmed) else trimmed
        return extracted.orEmpty().removePrefix("www.").trim('/')
    }

    private fun isHostInSet(host: String, set: Set<String>): Boolean {
        if (set.isEmpty()) return false
        if (set.contains(host)) return true
        var dotIndex = host.indexOf('.')
        while (dotIndex != -1 && dotIndex < host.length - 1) {
            if (set.contains(host.substring(dotIndex + 1))) return true
            dotIndex = host.indexOf('.', dotIndex + 1)
        }
        return false
    }

    private fun isSameSite(a: String, b: String): Boolean = a == b || baseDomain(a) == baseDomain(b)

    private fun baseDomain(host: String): String {
        val parts = host.split('.')
        if (parts.size <= 2) return host
        val last = parts.last()
        val secondLast = parts[parts.size - 2]
        return if (last.length == 2 && secondLast in SECOND_LEVEL_TLDS && parts.size >= 3) {
            "${parts[parts.size - 3]}.$secondLast.$last"
        } else "$secondLast.$last"
    }

    companion object {
        /** Conservative mean size of a blocked ad/tracking response. */
        private const val AVG_BLOCKED_RESPONSE_BYTES = 14_000L

        private val SECOND_LEVEL_TLDS = setOf("co", "com", "net", "org", "go", "ac", "or", "web", "sch", "id")

        private val AD_HOST_PREFIXES = listOf(
            "ads.", "ad.", "adserver.", "adservice.", "adtrack.",
            "analytics.", "metrics.", "telemetry.", "tracker.", "tracking.",
            "pixel.", "pixels.", "beacon.", "banners.", "popads.", "popunder.", "pagead."
        )

        private val THIRD_PARTY_URL_PATTERNS = listOf(
            "/pagead/", "/adserver/", "/adservice/", "/ads/js", "/advert/",
            "/adverts/", "/adframe", "/ad_banner", "/banner_ad", "/popunder",
            "/prebid", "/pixel?", "/pixel.gif", "/track?", "/tracking.js",
            "/telemetry", "/collect?v=", "google_ads", "doubleclick", "taboola", "outbrain", "mgid"
        )

        private val HIGH_CONFIDENCE_PATH_PATTERNS = listOf(
            "/gtag/js", "/gtm.js", "/fbevents.js", "/adsbygoogle.js", "/show_ads.js",
            "/gpt.js", "/pubads_impl", "/analytics.js", "/ga.js", "/hotjar-",
            "/clarity.js", "/matomo.js", "/piwik.js", "/fingerprint2", "/fp.min.js"
        )

        /** Same-origin ad endpoints used by YouTube and other streamers. */
        private val STREAM_AD_PATTERNS = listOf(
            "/pagead/ads", "/pagead/adview", "/api/stats/ads", "/get_midroll_info",
            "/ptracking", "youtube.com/pagead", "/ads/manifest", "/adunit/video"
        )

        /** True when the blob uses ABP syntax rather than plain hosts lines. */
        fun detectFormat(blob: String): String {
            if (blob.contains("||") || blob.contains("@@") || blob.contains("^$") || blob.contains("##")) return "abp"
            return "hosts"
        }

        /**
         * Extracts the host a rule line refers to, or null when the line is not a
         * host rule (cosmetic, regex, exception-of-exception).
         */
        fun hostOfRuleLine(line: String, format: String): String? {
            val body = line.split('$').first().trim()
            if (body.isEmpty()) return null
            if (body.contains("##") || body.contains("#@#") || body.contains("#?#")) return null
            if (body.startsWith('/') && body.endsWith('/')) return null

            val afterAllow = body.removePrefix("@@")
            val afterAnchor = afterAllow.removePrefix("||")
            if (afterAnchor.isEmpty()) return null

            return if (format == "abp") {
                val end = afterAnchor.indexOfAny(charArrayOf('^', '/', '|', '*'))
                val hostPart = if (end >= 0) afterAnchor.substring(0, end) else afterAnchor
                hostPart.trim().trimStart('*', '.').lowercase(Locale.ROOT).ifEmpty { null }
            } else {
                // hosts: "0.0.0.0 domain" or "domain"
                val parts = body.split(Regex("\\s+"))
                val first = parts.firstOrNull() ?: return null
                val domain = if (first.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$"))) parts.getOrNull(1) else first
                domain?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() && it != "localhost" }
            }
        }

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
