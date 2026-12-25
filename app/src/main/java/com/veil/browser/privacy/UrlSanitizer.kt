package com.veil.browser.privacy

import java.util.Locale

/**
 * Strips known cross-site tracking query parameters from URLs before requests are sent.
 * Pure Kotlin (no Android URI dependency) so it is fast and directly unit-testable.
 */
object UrlSanitizer {

    data class SanitizeResult(
        val url: String,
        val strippedCount: Int
    )

    private val TRACKING_EXACT_PARAMS = setOf(
        // Facebook / Meta
        "fbclid", "fb_action_ids", "fb_action_types", "fb_source", "fb_ref",
        // Google Ads / Analytics
        "gclid", "gclsrc", "dclid", "gbraid", "wbraid", "_ga", "_gl", "_gac",
        // Microsoft / Bing
        "msclkid",
        // TikTok / ByteDance
        "ttclid",
        // Instagram / Threads
        "igshid", "igsh",
        // Twitter / X
        "twclid", "s", "t",
        // Mailchimp / HubSpot / Marketo / Drip
        "mc_cid", "mc_eid", "_hsenc", "_hsmi", "hsctatracking", "mkt_tok",
        "__s", "vero_id", "vero_conv", "oly_anon_id", "oly_enc_id",
        // Yandex / Ali / Shopee / Regional e-commerce trackers
        "yclid", "_openstat", "spm", "scm", "aff_platform", "aff_trace_key",
        // YouTube / Spotify share trackers
        "si", "feature",
        // General referral trackers
        "ref_src", "ref_url", "ref_campaign", "trk", "trkcampaign",
        "sc_campaign", "sc_channel", "sc_content", "sc_medium", "sc_outcome", "sc_geo",
        "icid", "ncid", "sr_share", "guccounter", "guce_referrer", "guce_referrer_sig"
    )

    // Parameters like "t" (YouTube timestamp) or "s" (search query on WordPress) must not break sites.
    // Keep host-sensitive exceptions safe!
    private val SAFE_ON_SPECIFIC_HOSTS = mapOf(
        "t" to setOf("youtube.com", "youtu.be", "m.youtube.com", "twitch.tv"),
        "s" to setOf("wordpress.org") // actually exclude "s" globally below unless twitter/x!
    )

    private val TWITTER_ONLY_PARAMS = setOf("s", "t")

    private val TRACKING_PREFIXES = listOf(
        "utm_",
        "mtm_",
        "pk_",
        "hsa_",
        "ga_",
        "mc_",
        "fb_",
        "oly_",
        "vero_"
    )

    fun sanitize(rawUrl: String): SanitizeResult {
        val queryStart = rawUrl.indexOf('?')
        if (queryStart == -1) return SanitizeResult(rawUrl, 0)

        val fragmentStart = rawUrl.indexOf('#', queryStart + 1)
        val base = rawUrl.substring(0, queryStart)
        val query = if (fragmentStart == -1) {
            rawUrl.substring(queryStart + 1)
        } else {
            rawUrl.substring(queryStart + 1, fragmentStart)
        }
        val fragment = if (fragmentStart == -1) "" else rawUrl.substring(fragmentStart)

        if (query.isEmpty()) return SanitizeResult(rawUrl, 0)

        val host = AdBlockEngine.extractHost(rawUrl).orEmpty()
        val isTwitterHost = host == "x.com" || host.endsWith(".x.com") ||
            host == "twitter.com" || host.endsWith(".twitter.com")

        val kept = mutableListOf<String>()
        var stripped = 0

        for (pair in query.split('&')) {
            if (pair.isEmpty()) continue
            val eqIdx = pair.indexOf('=')
            val key = (if (eqIdx == -1) pair else pair.substring(0, eqIdx)).lowercase(Locale.ROOT)

            val shouldStrip = when {
                key in TWITTER_ONLY_PARAMS -> isTwitterHost
                key in TRACKING_EXACT_PARAMS -> !isSafeException(key, host)
                TRACKING_PREFIXES.any { key.startsWith(it) } -> true
                else -> false
            }

            if (shouldStrip) {
                stripped++
            } else {
                kept.add(pair)
            }
        }

        if (stripped == 0) return SanitizeResult(rawUrl, 0)

        val rebuilt = buildString {
            append(base)
            if (kept.isNotEmpty()) {
                append('?')
                append(kept.joinToString("&"))
            }
            append(fragment)
        }
        return SanitizeResult(rebuilt, stripped)
    }

    private fun isSafeException(key: String, host: String): Boolean {
        val allowedHosts = SAFE_ON_SPECIFIC_HOSTS[key] ?: return false
        return allowedHosts.any { host == it || host.endsWith(".$it") }
    }
}
