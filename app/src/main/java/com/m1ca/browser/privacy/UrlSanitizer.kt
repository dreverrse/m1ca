package com.m1ca.browser.privacy

import com.m1ca.browser.nativecore.M1caRustCore
import java.util.Locale

object UrlSanitizer {

    data class SanitizeResult(val url: String, val strippedCount: Int)

    private val TRACKING_EXACT_PARAMS = setOf(
        "fbclid", "fb_action_ids", "fb_action_types", "fb_source", "fb_ref",
        "gclid", "gclsrc", "dclid", "gbraid", "wbraid", "_ga", "_gl", "_gac",
        "msclkid", "ttclid", "igshid", "igsh", "twclid",
        "mc_cid", "mc_eid", "_hsenc", "_hsmi", "hsctatracking", "mkt_tok",
        "__s", "vero_id", "vero_conv", "oly_anon_id", "oly_enc_id",
        "yclid", "_openstat", "spm", "scm", "aff_platform", "aff_trace_key",
        "si", "feature", "ref_src", "ref_url", "ref_campaign", "trk", "trkcampaign",
        "sc_campaign", "sc_channel", "sc_content", "sc_medium", "sc_outcome", "sc_geo",
        "icid", "ncid", "sr_share", "guccounter", "guce_referrer", "guce_referrer_sig"
    )

    private val TWITTER_ONLY_PARAMS = setOf("s", "t")
    private val TRACKING_PREFIXES = listOf("utm_", "mtm_", "pk_", "hsa_", "ga_", "mc_", "fb_", "oly_", "vero_")

    fun sanitize(rawUrl: String): SanitizeResult {
        // Delegate to Rust native sanitizer on Android devices
        M1caRustCore.sanitizeUrl(rawUrl)?.let { (count, clean) ->
            return SanitizeResult(clean, count)
        }

        val queryStart = rawUrl.indexOf('?')
        if (queryStart == -1) return SanitizeResult(rawUrl, 0)
        val fragmentStart = rawUrl.indexOf('#', queryStart + 1)
        val base = rawUrl.substring(0, queryStart)
        val query = if (fragmentStart == -1) rawUrl.substring(queryStart + 1) else rawUrl.substring(queryStart + 1, fragmentStart)
        val fragment = if (fragmentStart == -1) "" else rawUrl.substring(fragmentStart)
        if (query.isEmpty()) return SanitizeResult(rawUrl, 0)

        val host = AdBlockEngine.extractHost(rawUrl).orEmpty()
        val isTwitter = host == "x.com" || host.endsWith(".x.com") || host == "twitter.com" || host.endsWith(".twitter.com")

        val kept = mutableListOf<String>()
        var stripped = 0
        for (pair in query.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            val key = (if (eq == -1) pair else pair.substring(0, eq)).lowercase(Locale.ROOT)
            val drop = when {
                key in TWITTER_ONLY_PARAMS -> isTwitter
                key in TRACKING_EXACT_PARAMS -> true
                TRACKING_PREFIXES.any { key.startsWith(it) } -> true
                else -> false
            }
            if (drop) stripped++ else kept.add(pair)
        }
        if (stripped == 0) return SanitizeResult(rawUrl, 0)

        val out = buildString {
            append(base)
            if (kept.isNotEmpty()) {
                append('?')
                append(kept.joinToString("&"))
            }
            append(fragment)
        }
        return SanitizeResult(out, stripped)
    }
}
