package com.m1ca.browser.nativecore

object M1caRustCore {

    val isRustLoaded: Boolean = runCatching {
        System.loadLibrary("m1ca_core")
        true
    }.getOrDefault(false)

    val engineLabel: String
        get() = if (isRustLoaded) {
            runCatching { nativeCoreInfo() }.getOrDefault("m1ca-core 1.0 (Rust Native)")
        } else {
            "m1ca-core 1.0 (JVM Engine)"
        }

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
}
