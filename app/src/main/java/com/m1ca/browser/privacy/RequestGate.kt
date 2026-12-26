package com.m1ca.browser.privacy

import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.net.URL
import java.util.Locale

/**
 * Single decision point for every network request the app makes.
 *
 * Before this existed, three code paths each made their own privacy call:
 * shouldInterceptRequest handled subresources, TurboDownloadManager opened raw
 * sockets with no policy at all, and feed/BYOK traffic used bare HttpURLConnection.
 * A cleartext download could therefore bypass HTTPS-Only entirely.
 *
 * Rule: no module outside privacy/ opens a connection. [RequestKind] must be
 * declared by the caller, and every branch below is auditable in one place.
 *
 * The gate never blocks the UI thread: it is pure computation over an already
 * loaded config, no I/O.
 */
object RequestGate {

    /** What the caller intends to do with the bytes. */
    enum class RequestKind {
        /** Top-level navigation inside a WebView. */
        MAIN_FRAME,
        /** Subresource fetched by page content: script, image, xhr, iframe. */
        SUBRESOURCE,
        /** Download written to storage. Strictest: no cleartext ever, no user override. */
        DOWNLOAD,
        /** BYOK AI call carrying the user's API key. */
        BYOK,
        /** Feed / weather / geolocation lookups performed by the app itself. */
        FEED
    }

    /** Denial reasons, surfaced to the local audit log. */
    enum class Reason {
        ALLOWED,
        BLOCKED_BY_LIST,
        CLEARTEXT_BLOCKED,
        CLEARTEXT_UPGRADED,
        CLEARTEXT_ALLOWED_BY_USER,
        LOCAL_HOST_ALLOWED,
        UNSUPPORTED_SCHEME,
        HOST_NOT_ALLOWED
    }

    sealed interface Decision {
        data class Allow(val url: String, val headers: Map<String, String>, val reason: Reason) : Decision
        data class Upgrade(val url: String, val headers: Map<String, String>) : Decision
        data class Block(val reason: Reason, val detail: String) : Decision
        /** Cleartext to a host the user has not yet approved for this session. */
        data class NeedsConsent(val host: String, val targetUrl: String) : Decision
    }

    /** Hosts the app itself may contact over cleartext. Never user-editable. */
    private val LOOPBACK_HOSTS = setOf("localhost", "127.0.0.1", "::1", "10.0.2.2")

    /**
     * Domains permitted to receive the user's BYOK API key. Anything outside this
     * set requires an explicit in-flow confirmation, because a pasted URL is the
     * cheapest way to leak a key.
     */
    val BYOK_ALLOWED_HOSTS: Set<String> = setOf(
        "api.openai.com",
        "api.anthropic.com",
        "generativelanguage.googleapis.com",
        "openrouter.ai",
        "api.groq.com",
        "api.mistral.ai",
        "api.deepseek.com",
        "api.together.xyz",
        "api.fireworks.ai",
        "localhost",
        "127.0.0.1"
    )

    /** Hosts the feed layer is allowed to reach. Keeps RSS from becoming a phone-home channel. */
    val FEED_ALLOWED_HOSTS: Set<String> = setOf(
        "techcrunch.com",
        "www.technologyreview.com",
        "www.theverge.com",
        "feeds.arstechnica.com",
        "arstechnica.com",
        "www.wired.com",
        "api.open-meteo.com",
        "get.geojs.io",
        "ipwho.is",
        "ipapi.co",
        "ipinfo.io"
    )

    /**
     * @param config live privacy configuration; read-only inside the gate.
     * @param adBlockEngine blocklist owner.
     * @param pageHost host of the page issuing a SUBRESOURCE request, null for main frame.
     * @param byokHostConfirmed set by the UI after the user approves a non-standard endpoint.
     */
    fun decide(
        url: String,
        kind: RequestKind,
        config: PrivacyConfig,
        adBlockEngine: AdBlockEngine,
        pageHost: String? = null,
        byokHostConfirmed: Boolean = false
    ): Decision {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return Decision.Block(Reason.UNSUPPORTED_SCHEME, "empty url")

        val scheme = schemeOf(trimmed)
        when (scheme) {
            "data", "blob", "about", "m1ca", "javascript", "file", "content" ->
                return Decision.Block(Reason.UNSUPPORTED_SCHEME, scheme)
            "https" -> Unit
            "http" -> return decideCleartext(trimmed, kind, config)
            else -> return Decision.Block(Reason.UNSUPPORTED_SCHEME, scheme.ifEmpty { "none" })
        }

        val host = AdBlockEngine.extractHost(trimmed.lowercase(Locale.ROOT)).orEmpty()

        // Kind-specific host policy, evaluated before the blocklist so that an
        // over-broad rule can never silently kill a first-party app call.
        when (kind) {
            RequestKind.BYOK -> {
                if (host.isNotEmpty() && !isByokHostAllowed(host) && !byokHostConfirmed) {
                    return Decision.Block(Reason.HOST_NOT_ALLOWED, host)
                }
                return Decision.Allow(trimmed, byokHeaders(config), Reason.ALLOWED)
            }
            RequestKind.FEED -> {
                if (host.isNotEmpty() && !isFeedHostAllowed(host)) {
                    return Decision.Block(Reason.HOST_NOT_ALLOWED, host)
                }
                return Decision.Allow(trimmed, AntiFingerprint.privacyHeaders(config.httpsOnly), Reason.ALLOWED)
            }
            RequestKind.DOWNLOAD -> {
                // Downloads are user-initiated to a specific URL; the blocklist still
                // applies so a tracker pixel cannot be saved to disk silently.
                if (config.adBlockEnabled && adBlockEngine.isBlocked(trimmed, pageHost)) {
                    return Decision.Block(Reason.BLOCKED_BY_LIST, host)
                }
                return Decision.Allow(trimmed, AntiFingerprint.privacyHeaders(config.httpsOnly), Reason.ALLOWED)
            }
            RequestKind.MAIN_FRAME, RequestKind.SUBRESOURCE -> Unit
        }

        if (config.adBlockEnabled && adBlockEngine.isBlocked(trimmed, pageHost)) {
            return Decision.Block(Reason.BLOCKED_BY_LIST, host)
        }

        return Decision.Allow(
            trimmed,
            AntiFingerprint.privacyHeaders(config.httpsOnly),
            if (isLocalHost(host)) Reason.LOCAL_HOST_ALLOWED else Reason.ALLOWED
        )
    }

    private fun decideCleartext(url: String, kind: RequestKind, config: PrivacyConfig): Decision {
        val host = AdBlockEngine.extractHost(url.lowercase(Locale.ROOT)).orEmpty()

        // Downloads never ride on cleartext: the bytes land on disk and outlive the session.
        if (kind == RequestKind.DOWNLOAD) {
            return Decision.Block(Reason.CLEARTEXT_BLOCKED, host)
        }
        if (kind == RequestKind.BYOK) {
            // An API key over plain HTTP is a credential leak by definition.
            return Decision.Block(Reason.CLEARTEXT_BLOCKED, host)
        }
        if (kind == RequestKind.FEED) {
            return Decision.Block(Reason.CLEARTEXT_BLOCKED, host)
        }

        if (host.isEmpty()) return Decision.Block(Reason.CLEARTEXT_BLOCKED, "no host")
        if (isLoopback(host)) {
            return Decision.Allow(url, AntiFingerprint.privacyHeaders(httpsOnly = false), Reason.LOCAL_HOST_ALLOWED)
        }
        if (!config.httpsOnly) {
            return Decision.Allow(url, AntiFingerprint.privacyHeaders(httpsOnly = false), Reason.CLEARTEXT_ALLOWED_BY_USER)
        }
        if (host in config.sessionAllowedHttpHosts) {
            return Decision.Allow(url, AntiFingerprint.privacyHeaders(httpsOnly = false), Reason.CLEARTEXT_ALLOWED_BY_USER)
        }

        // Main-frame and subresource cleartext both become an upgrade attempt; the
        // WebView shows the warning page if the HTTPS form cannot be reached.
        val upgraded = "https://" + url.substring("http://".length, url.length)
        if (kind == RequestKind.SUBRESOURCE) {
            // Subresources are never prompted — upgrade and let the server decide.
            return Decision.Upgrade(upgraded, AntiFingerprint.privacyHeaders(httpsOnly = true))
        }
        return Decision.NeedsConsent(host, upgraded)
    }

    /** True when a BYOK endpoint host is in the known list (subdomain aware). */
    fun isByokHostAllowed(host: String): Boolean = matchesHostSet(host, BYOK_ALLOWED_HOSTS)

    fun isFeedHostAllowed(host: String): Boolean = matchesHostSet(host, FEED_ALLOWED_HOSTS)

    fun isLocalHost(host: String): Boolean =
        isLoopback(host) ||
            host.startsWith("192.168.") ||
            host.startsWith("10.") ||
            host.startsWith("172.16.", ignoreCase = true) ||
            host.endsWith(".local")

    private fun isLoopback(host: String): Boolean = host.lowercase(Locale.ROOT) in LOOPBACK_HOSTS

    private fun matchesHostSet(host: String, set: Set<String>): Boolean {
        if (host.isEmpty()) return false
        val clean = host.lowercase(Locale.ROOT).removePrefix("www.")
        if (set.contains(clean)) return true
        var idx = clean.indexOf('.')
        while (idx != -1 && idx < clean.length - 1) {
            if (set.contains(clean.substring(idx + 1))) return true
            idx = clean.indexOf('.', idx + 1)
        }
        return false
    }

    private fun byokHeaders(config: PrivacyConfig): Map<String, String> = buildMap {
        put("DNT", "1")
        put("Sec-GPC", "1")
        put("Content-Type", "application/json")
        put("Accept", "application/json")
    }

    fun schemeOf(url: String): String {
        val idx = url.indexOf("://")
        if (idx <= 0) {
            return if (url.startsWith("data:") || url.startsWith("blob:") || url.startsWith("about:") ||
                url.startsWith("m1ca:") || url.startsWith("javascript:") || url.startsWith("file:") ||
                url.startsWith("content:")
            ) url.substringBefore(':').lowercase(Locale.ROOT) else ""
        }
        return url.substring(0, idx).lowercase(Locale.ROOT)
    }

    /** The response the WebView receives for a blocked request. */
    fun blockedResponse(reason: Reason, detail: String): WebResourceResponse = WebResourceResponse(
        "text/plain",
        "utf-8",
        204,
        "Blocked by m1ca",
        mapOf(
            "X-M1ca-Blocked".lowercase(Locale.ROOT) to "1",
            "X-M1ca-Reason".lowercase(Locale.ROOT) to reason.name.lowercase(Locale.ROOT)
        ),
        ByteArrayInputStream(ByteArray(0))
    )

    /** Validates a URL before a socket is opened, so a malformed URL never reaches the network layer. */
    fun parseSafely(url: String): URL? = runCatching { URL(url) }.getOrNull()

    /**
     * App-level (feed/weather) request check that does not need a config or a
     * blocklist instance: https only, host from the compiled-in allowlist.
     * Returns the URL to fetch, or null when it must not be fetched.
     */
    fun guardFeed(url: String): String? {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://")) {
            AuditLog.recordEvent(AdBlockEngine.extractHost(trimmed).orEmpty(), "FEED", "block", "CLEARTEXT_BLOCKED", trimmed.take(60))
            return null
        }
        val host = AdBlockEngine.extractHost(trimmed.lowercase(Locale.ROOT)).orEmpty()
        if (!isFeedHostAllowed(host)) {
            AuditLog.recordEvent(host, "FEED", "block", "HOST_NOT_ALLOWED", "")
            return null
        }
        return trimmed
    }
}
