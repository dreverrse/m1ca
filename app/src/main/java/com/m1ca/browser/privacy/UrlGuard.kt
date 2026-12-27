package com.m1ca.browser.privacy

import java.net.IDN
import java.util.Locale

/**
 * Lookalike-domain guard.
 *
 * Catches the three ways a link lies about where it goes, before the page loads:
 *   - punycode / non-ASCII labels that render as another script (аpple.com with a
 *     Cyrillic а) — flagged when the label mixes scripts or is punycode
 *   - character substitution (0/O, 1/l/I, rn/m, vv/w) against brands people
 *     actually target
 *   - brand name inside a foreign suffix (paypal.secure-login.tk)
 *
 * A verdict is advisory: the UI decides to warn, and the user can continue.
 * Nothing here blocks traffic on its own.
 */
object UrlGuard {

    enum class Risk { NONE, LOOKALIKE, SUSPICIOUS_TLD, MIXED_SCRIPT }

    data class Verdict(
        val host: String,
        val risk: Risk,
        val matchedBrand: String?,
        val note: String
    ) {
        val warn: Boolean get() = risk != Risk.NONE
    }

    private val BRANDS = listOf(
        "google", "gmail", "youtube", "facebook", "instagram", "whatsapp", "telegram",
        "paypal", "netflix", "spotify", "amazon", "microsoft", "apple", "icloud",
        "github", "gitlab", "twitter", "tiktok", "tokopedia", "shopee", "bukalapak",
        "bca", "bri", "bni", "mandiri", "dana", "ovo", "gopay", "linkaja",
        "steam", "discord", "binance", "coinbase", "metamask"
    )

    /** TLDs that host a disproportionate share of throwaway phishing. */
    private val RISKY_TLDS = setOf(
        "tk", "ml", "ga", "cf", "gq", "xyz", "top", "work", "click", "link",
        "rest", "fit", "loan", "win", "bid", "stream", "download", "zip", "mov"
    )

    /** Visual substitutions used by typosquatters. */
    private val SUBSTITUTIONS = mapOf(
        '0' to 'o', '1' to 'l', '3' to 'e', '4' to 'a', '5' to 's', '7' to 't',
        '$' to 's', '@' to 'a', 'і' to 'i', 'а' to 'a', 'е' to 'e', 'о' to 'o',
        'р' to 'p', 'с' to 'c', 'у' to 'y', 'х' to 'x'
    )

    fun check(host: String): Verdict {
        val lower = host.lowercase(Locale.ROOT).trim().removePrefix("www.")
        if (lower.isEmpty()) return Verdict(host, Risk.NONE, null, "")

        // Mixed scripts / punycode
        if (lower.startsWith("xn--") || lower.contains(".xn--")) {
            val decoded = runCatching { IDN.toUnicode(lower) }.getOrDefault(lower)
            val brandHit = BRANDS.firstOrNull { decoded.contains(it, ignoreCase = true) }
            return Verdict(
                lower, Risk.MIXED_SCRIPT, brandHit,
                "Domain uses a punycode label and shows as \"$decoded\"."
            )
        }
        val hasNonAscii = lower.any { it.code > 127 }
        if (hasNonAscii) {
            val brandHit = BRANDS.firstOrNull { normalize(lower).contains(it) }
            return Verdict(
                lower, Risk.MIXED_SCRIPT, brandHit,
                "Domain mixes non-Latin characters with a Latin-looking name."
            )
        }

        // Brand lookalike: same brand after substitutions, or brand inside a
        // different registrable name (paypal-login.secure.tk).
        val normalized = normalize(lower)
        val label = registrableLabel(lower)
        for (brand in BRANDS) {
            val brandNorm = normalize(brand)
            if (label == brandNorm) continue // the real thing
            val substituted = label.replace(Regex("[^a-z]"), "")
            if (substituted == brandNorm) {
                return Verdict(lower, Risk.LOOKALIKE, brand, "\"$label\" imitates $brand.")
            }
            if (normalized.contains(brandNorm) && !label.startsWith(brandNorm)) {
                return Verdict(lower, Risk.LOOKALIKE, brand, "$brand appears in an unexpected position.")
            }
            if (levenshtein(substituted, brandNorm) == 1 && brandNorm.length >= 5) {
                return Verdict(lower, Risk.LOOKALIKE, brand, "\"$label\" is one character away from $brand.")
            }
        }

        val tld = lower.substringAfterLast('.', "")
        if (tld in RISKY_TLDS && lower.count { it == '.' } >= 1) {
            return Verdict(lower, Risk.SUSPICIOUS_TLD, null, "TLD \".$tld\" is common for phishing.")
        }

        return Verdict(lower, Risk.NONE, null, "")
    }

    private fun normalize(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s.lowercase(Locale.ROOT)) {
            sb.append(SUBSTITUTIONS[ch] ?: ch)
        }
        val joined = sb.toString().replace("rn", "m").replace("vv", "w")
        return joined.filter { it in 'a'..'z' || it in '0'..'9' }
    }

    /** Second-level label, e.g. paypal-login.secure.tk -> secure. */
    private fun registrableLabel(host: String): String {
        val parts = host.split('.')
        if (parts.size <= 2) return parts.firstOrNull().orEmpty()
        return parts[parts.size - 2]
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        val cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            prev = cur.copyOf()
        }
        return prev[b.length]
    }
}
