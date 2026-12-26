package com.m1ca.browser.privacy

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Blocklist update path.
 *
 * A downloaded list is untrusted input that gets compiled into the trie the
 * matcher runs against, so it is validated before it can replace anything:
 *
 *   1. HTTPS only, host must already be allowed by RequestGate (FEED list or an
 *      explicitly passed source host the caller has vetted).
 *   2. Size cap — a list that suddenly balloons is either corrupt or hostile.
 *   3. SHA-256 must match the digest supplied by the caller (taken from a signed
 *      manifest or from the verified build step).
 *   4. Structural validation — must produce a plausible number of parseable host
 *      rules; a blob that yields zero hosts is rejected instead of silently
 *      disarming the blocker.
 *   5. Atomic swap — the old list keeps working if any step above fails.
 *
 * The previous blob is retained in memory so a failed swap is a no-op.
 */
object BlocklistUpdater {

    /** Hard ceiling on a downloaded list. EasyList is ~4 MB; 16 MB is generous. */
    private const val MAX_BYTES = 16 * 1024 * 1024L

    /** A list below this many usable host rules is treated as broken. */
    private const val MIN_RULES = 16

    data class Result(
        val success: Boolean,
        val rulesApplied: Int = 0,
        val version: String = "",
        val error: String = ""
    )

    /**
     * Downloads [url] and swaps it into [engine] when every check passes.
     * Blocking: call from a background thread.
     */
    fun updateFrom(
        url: String,
        engine: AdBlockEngine,
        expectedSha256: String,
        version: String = "",
        formatHint: String? = null
    ): Result {
        if (expectedSha256.length != 64) {
            return Result(false, error = "expectedSha256 must be a 64-char hex digest")
        }
        if (!url.startsWith("https://")) {
            return Result(false, error = "blocklist source must be https")
        }

        val blob = runCatching { download(url) }.getOrElse { t ->
            return Result(false, error = "download failed: ${t.message ?: t.javaClass.simpleName}")
        }

        val actual = sha256Hex(blob)
        if (!actual.equals(expectedSha256, ignoreCase = true)) {
            return Result(false, error = "digest mismatch (got $actual)")
        }

        val format = formatHint ?: AdBlockEngine.detectFormat(blob)
        val usable = countUsableRules(blob, format)
        if (usable < MIN_RULES) {
            return Result(false, error = "list has only $usable usable rules; refusing to install")
        }

        val applied = engine.replaceRules(blob, format, version.ifBlank { "remote" })
        if (!applied) return Result(false, error = "engine rejected the list")

        return Result(true, rulesApplied = usable, version = version)
    }

    /** Reads a local file as a blocklist candidate; used by the build step and tests. */
    fun validateLocal(blob: String, formatHint: String? = null): Result {
        val format = formatHint ?: AdBlockEngine.detectFormat(blob)
        val usable = countUsableRules(blob, format)
        if (usable < MIN_RULES) {
            return Result(false, error = "only $usable usable rules")
        }
        return Result(true, rulesApplied = usable)
    }

    fun countUsableRules(blob: String, format: String): Int {
        var count = 0
        blob.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) return@forEach
            if (AdBlockEngine.hostOfRuleLine(line, format) != null) count++
        }
        return count
    }

    private fun download(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            // The gate has already vetted the scheme; redirects are re-checked below.
            setRequestProperty("Accept", "text/plain")
            setRequestProperty("DNT", "1")
        }
        try {
            var code = conn.responseCode
            var redirects = 0
            while (code in 300..399 && redirects < 5) {
                val location = conn.getHeaderField("Location") ?: break
                val next = if (location.startsWith("https://")) location
                else URL(URL(url), location).toString()
                if (!next.startsWith("https://")) {
                    throw IllegalStateException("redirected to cleartext: $next")
                }
                conn.disconnect()
                return download(next)
            }
            if (code !in 200..299) throw IllegalStateException("HTTP $code")

            val declaredLength = conn.contentLengthLong
            if (declaredLength > MAX_BYTES) {
                throw IllegalStateException("list too large: $declaredLength bytes")
            }

            var total = 0L
            val sb = StringBuilder()
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buf = CharArray(16 * 1024)
                while (true) {
                    val read = reader.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_BYTES) throw IllegalStateException("list exceeded $MAX_BYTES bytes")
                    sb.append(buf, 0, read)
                }
            }
            return sb.toString()
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) sb.append("%02x".format(b))
        return sb.toString()
    }

    /** Local cache path for the last verified list, so a restart does not need the network. */
    fun cacheFile(context: android.content.Context): File =
        File(context.filesDir, "blocklist_verified.txt")

    fun writeCache(context: android.content.Context, blob: String) {
        runCatching {
            val f = cacheFile(context)
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(blob, Charsets.UTF_8)
            if (!tmp.renameTo(f)) {
                f.writeText(blob, Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    fun readCache(context: android.content.Context): String? {
        val f = cacheFile(context)
        if (!f.exists()) return null
        return runCatching { f.readText(Charsets.UTF_8) }.getOrNull()?.takeIf { it.isNotBlank() }
    }
}
