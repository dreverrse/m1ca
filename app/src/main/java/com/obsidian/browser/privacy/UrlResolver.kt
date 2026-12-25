package com.obsidian.browser.privacy

import java.net.URLEncoder
import java.util.Locale

enum class SearchEngine(val displayName: String, val queryTemplate: String) {
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s&kp=-1&k1=-1"),
    STARTPAGE("Startpage", "https://www.startpage.com/sp/search?query=%s"),
    BRAVE("Brave Search", "https://search.brave.com/search?q=%s"),
    QWANT("Qwant", "https://www.qwant.com/?q=%s"),
    MOJEEK("Mojeek", "https://www.mojeek.com/search?q=%s");

    fun buildSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return String.format(Locale.ROOT, queryTemplate, encoded)
    }

    companion object {
        fun fromName(name: String?): SearchEngine =
            entries.firstOrNull { it.name == name } ?: DUCKDUCKGO
    }
}

object UrlResolver {

    const val HOME_URL = "obsidian://home"

    private val DOMAIN_REGEX = Regex(
        "^(localhost|(\\d{1,3}\\.){3}\\d{1,3}|([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,})(:\\d{1,5})?(/.*)?$"
    )

    fun resolveInput(
        rawInput: String,
        searchEngine: SearchEngine,
        httpsOnly: Boolean,
        allowedHttpHosts: Set<String> = emptySet()
    ): String {
        val input = rawInput.trim()
        if (input.isEmpty() || input.equals(HOME_URL, true) || input == "about:blank") {
            return HOME_URL
        }

        val lower = input.lowercase(Locale.ROOT)
        if (lower.startsWith("file:") || lower.startsWith("content:") || lower.startsWith("javascript:")) {
            return searchEngine.buildSearchUrl(input)
        }
        if (lower.startsWith("https://")) return input

        if (lower.startsWith("http://")) {
            val host = AdBlockEngine.extractHost(lower).orEmpty()
            return if (httpsOnly && !isLocalHost(host) && host !in allowedHttpHosts) {
                "https://" + input.substring("http://".length)
            } else {
                input
            }
        }

        if (!input.any { it.isWhitespace() } && DOMAIN_REGEX.matches(input)) {
            val host = AdBlockEngine.extractHost("https://$input").orEmpty()
            val scheme = if (isLocalHost(host) || (!httpsOnly && host in allowedHttpHosts)) {
                "http://"
            } else {
                "https://"
            }
            return scheme + input
        }

        return searchEngine.buildSearchUrl(input)
    }

    fun upgradeToHttpsIfNeeded(
        url: String,
        httpsOnly: Boolean,
        allowedHttpHosts: Set<String>
    ): String? {
        if (!httpsOnly || !url.startsWith("http://", ignoreCase = true)) return null
        val host = AdBlockEngine.extractHost(url.lowercase(Locale.ROOT)).orEmpty()
        if (host.isEmpty() || isLocalHost(host) || host in allowedHttpHosts) return null
        return "https://" + url.substring("http://".length)
    }

    fun isLocalHost(host: String): Boolean {
        return host == "localhost" ||
            host == "127.0.0.1" ||
            host.startsWith("192.168.") ||
            host.startsWith("10.") ||
            host.endsWith(".local")
    }
}
