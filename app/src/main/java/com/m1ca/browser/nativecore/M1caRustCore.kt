package com.m1ca.browser.nativecore

/**
 * JNI bridge to libm1ca_core.so.
 *
 * Every entry point returns null when the native library is unavailable, so callers
 * fall back to the Kotlin path. The resident blocklist handle API avoids re-parsing
 * the rule set on every request: compile once, match many.
 */
object M1caRustCore {

    val isRustLoaded: Boolean = runCatching {
        System.loadLibrary("m1ca_core")
        true
    }.getOrDefault(false)

    val engineLabel: String
        get() = if (isRustLoaded) {
            runCatching { nativeCoreInfo() }.getOrDefault("m1ca-core (Rust Native)")
        } else {
            "m1ca-core (JVM Engine)"
        }

    // --- native declarations -------------------------------------------------

    @JvmStatic
    private external fun nativeCoreInfo(): String

    @JvmStatic
    private external fun nativeMatchBlockedDomain(host: String, blocklist: String): Boolean

    @JvmStatic
    private external fun nativeSanitizeUrl(rawUrl: String): String

    @JvmStatic
    private external fun nativeSummarizeText(rawText: String, maxBullets: Int): String

    @JvmStatic
    private external fun nativeAnalyzeArticle(title: String, body: String): String

    @JvmStatic
    private external fun nativeExtractReadable(rawHtml: String, maxChars: Int): String

    @JvmStatic
    private external fun nativeParseFeed(xml: String, maxItems: Int): String

    @JvmStatic
    private external fun nativeCosmeticCss(host: String, rulesBlob: String): String

    @JvmStatic
    private external fun nativeBlocklistCreate(rulesBlob: String, format: String): Int

    @JvmStatic
    private external fun nativeBlocklistReplace(handle: Int, rulesBlob: String, format: String): Boolean

    @JvmStatic
    private external fun nativeBlocklistRelease(handle: Int): Boolean

    @JvmStatic
    private external fun nativeBlocklistMatches(handle: Int, host: String): Boolean

    @JvmStatic
    private external fun nativeBlocklistStats(handle: Int): String

    @JvmStatic
    private external fun nativeBlocklistToBinary(rulesBlob: String, format: String): String

    @JvmStatic
    private external fun nativeBlocklistFromBinary(base64Bin: String): Int

    @JvmStatic
    private external fun nativeBlocklistMatchRule(handle: Int, host: String): String

    @JvmStatic
    private external fun nativeExtractResourceUrls(rawHtml: String): String

    // --- typed wrappers ------------------------------------------------------

    fun matchBlockedDomain(host: String, blocklistBlob: String): Boolean? {
        if (!isRustLoaded) return null
        return runCatching { nativeMatchBlockedDomain(host, blocklistBlob) }.getOrNull()
    }

    fun sanitizeUrl(rawUrl: String): Pair<Int, String>? {
        if (!isRustLoaded) return null
        val encoded = runCatching { nativeSanitizeUrl(rawUrl) }.getOrNull() ?: return null
        val sep = encoded.indexOf('|')
        if (sep <= 0) return null
        val count = encoded.substring(0, sep).toIntOrNull() ?: return null
        return count to encoded.substring(sep + 1)
    }

    fun summarizeText(rawText: String, maxBullets: Int): List<String>? {
        if (!isRustLoaded) return null
        val joined = runCatching { nativeSummarizeText(rawText, maxBullets) }.getOrNull() ?: return null
        return joined.lines().map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun analyzeArticle(title: String, body: String): Triple<Int, Int, String>? {
        if (!isRustLoaded) return null
        val encoded = runCatching { nativeAnalyzeArticle(title, body) }.getOrNull() ?: return null
        val first = encoded.indexOf('|')
        if (first <= 0) return null
        val second = encoded.indexOf('|', first + 1)
        if (second <= first) return null
        val cb = encoded.substring(0, first).toIntOrNull() ?: return null
        val sig = encoded.substring(first + 1, second).toIntOrNull() ?: return null
        val answer = encoded.substring(second + 1)
        return Triple(cb, sig, answer)
    }

    fun extractReadable(html: String, maxChars: Int = 4_000_000): String? {
        if (!isRustLoaded) return null
        return runCatching { nativeExtractReadable(html, maxChars) }.getOrNull()
    }

    /** Returns (title, link, summary) triples, or null when the native path is unavailable. */
    fun parseFeed(xml: String, maxItems: Int): List<Triple<String, String, String>>? {
        if (!isRustLoaded) return null
        val raw = runCatching { nativeParseFeed(xml, maxItems) }.getOrNull() ?: return null
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .map { it.trimEnd('\n') }
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split('\t')
                if (parts.size < 2) return@mapNotNull null
                val title = parts[0].trim()
                val link = parts[1].trim()
                val summary = if (parts.size > 2) parts[2].trim() else ""
                if (title.isEmpty() || link.isEmpty()) null else Triple(title, link, summary)
            }
            .toList()
    }

    fun cosmeticCss(host: String, rulesBlob: String): String? {
        if (!isRustLoaded) return null
        return runCatching { nativeCosmeticCss(host, rulesBlob) }.getOrNull()
    }

    // --- resident blocklist handle ------------------------------------------

    /** Compiles the rules into a resident native engine. Returns null when native is unavailable. */
    fun blocklistCreate(rulesBlob: String, format: String = "hosts"): Int? {
        if (!isRustLoaded) return null
        val handle = runCatching { nativeBlocklistCreate(rulesBlob, format) }.getOrNull() ?: return null
        return handle.takeIf { it > 0 }
    }

    fun blocklistReplace(handle: Int, rulesBlob: String, format: String = "hosts"): Boolean {
        if (!isRustLoaded || handle <= 0) return false
        return runCatching { nativeBlocklistReplace(handle, rulesBlob, format) }.getOrDefault(false)
    }

    fun blocklistRelease(handle: Int): Boolean {
        if (!isRustLoaded || handle <= 0) return false
        return runCatching { nativeBlocklistRelease(handle) }.getOrDefault(false)
    }

    fun blocklistMatches(handle: Int, host: String): Boolean? {
        if (!isRustLoaded || handle <= 0) return null
        return runCatching { nativeBlocklistMatches(handle, host) }.getOrNull()
    }

    data class BlocklistStats(val blocked: Int, val allowed: Int, val total: Int)

    fun blocklistStats(handle: Int): BlocklistStats? {
        if (!isRustLoaded || handle <= 0) return null
        val raw = runCatching { nativeBlocklistStats(handle) }.getOrNull() ?: return null
        val parts = raw.split('|')
        if (parts.size < 3) return null
        return BlocklistStats(
            blocked = parts[0].toIntOrNull() ?: return null,
            allowed = parts[1].toIntOrNull() ?: return null,
            total = parts[2].toIntOrNull() ?: return null
        )
    }

    /** Base64 of the v2 binary form, for the build-time asset compiler. */
    fun blocklistToBinary(rulesBlob: String, format: String = "hosts"): String? {
        if (!isRustLoaded) return null
        return runCatching { nativeBlocklistToBinary(rulesBlob, format) }.getOrNull()
    }

    fun blocklistFromBinary(base64Bin: String): Int? {
        if (!isRustLoaded) return null
        val handle = runCatching { nativeBlocklistFromBinary(base64Bin) }.getOrNull() ?: return null
        return handle.takeIf { it > 0 }
    }

    /**
     * Rule that matched a host, as (rule, allowed). Null when nothing matched or
     * when the native engine is unavailable. Empty rule string means no match.
     */
    fun blocklistMatchRule(handle: Int, host: String): Pair<String, Boolean>? {
        if (!isRustLoaded || handle <= 0) return null
        val raw = runCatching { nativeBlocklistMatchRule(handle, host) }.getOrNull() ?: return null
        if (raw.isEmpty()) return null
        val sep = raw.indexOf('|')
        if (sep <= 0) return null
        val kind = raw.substring(0, sep)
        val rule = raw.substring(sep + 1)
        if (rule.isEmpty()) return null
        return rule to (kind == "allow")
    }

    /** URLs referenced by src/href/data-src/poster in an HTML document, one per line. */
    fun extractResourceUrls(html: String): List<String>? {
        if (!isRustLoaded) return null
        val raw = runCatching { nativeExtractResourceUrls(html) }.getOrNull() ?: return null
        if (raw.isEmpty()) return emptyList()
        return raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    }
}
