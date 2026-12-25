package com.m1ca.browser.nativecore

/**
 * JNI bridge to the native Rust engine (`libm1ca_core.so`).
 * Runs at native speed on Android devices (arm64-v8a / armeabi-v7a) and gracefully falls back
 * when executing pure JVM unit tests on desktop hosts.
 */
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
}
