package com.m1ca.browser.privacy

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Per-page third-party map: which hosts a page asked for, whether they belong to
 * the page's own site, and whether the gate blocked them.
 *
 * Brave and DuckDuckGo show a total counter. This keeps the graph: the data is
 * already passing through RequestGate, so the map is free once recorded.
 */
object ThirdPartyMap {

    data class Row(val host: String, val isThirdParty: Boolean, val blocked: Boolean, val count: Int)

    data class Summary(
        val pageHost: String,
        val totalRequests: Int,
        val thirdPartyHosts: Int,
        val blockedHosts: Int,
        val rows: List<Row>
    )

    private data class Key(val pageHost: String, val host: String)

    private val counts = ConcurrentHashMap<Key, Int>()
    private val blocked = ConcurrentHashMap<Key, Boolean>()

    fun record(pageHost: String?, requestHost: String, wasBlocked: Boolean) {
        val page = pageHost?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return
        val host = requestHost.lowercase(Locale.ROOT).removePrefix("www.")
        if (page.isEmpty() || host.isEmpty()) return
        val key = Key(page, host)
        counts.merge(key, 1) { a, b -> a + b }
        if (wasBlocked) blocked[key] = true
    }

    fun rowsFor(pageHost: String?): List<Row> {
        val page = pageHost?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return emptyList()
        val out = mutableListOf<Row>()
        for ((key, count) in counts) {
            if (key.pageHost != page) continue
            out.add(
                Row(
                    host = key.host,
                    isThirdParty = baseDomain(key.host) != baseDomain(page),
                    blocked = blocked[key] == true,
                    count = count
                )
            )
        }
        return out.sortedWith(compareByDescending<Row> { it.blocked }.thenByDescending { it.count })
    }

    fun summaryFor(pageHost: String?): Summary? {
        if (pageHost.isNullOrBlank()) return null
        val rows = rowsFor(pageHost)
        if (rows.isEmpty()) return Summary(pageHost, 0, 0, 0, emptyList())
        return Summary(
            pageHost = pageHost,
            totalRequests = rows.sumOf { it.count },
            thirdPartyHosts = rows.count { it.isThirdParty },
            blockedHosts = rows.count { it.blocked },
            rows = rows
        )
    }

    fun clear() {
        counts.clear()
        blocked.clear()
    }

    fun clearFor(pageHost: String?) {
        val page = pageHost?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return
        counts.keys.removeAll { it.pageHost == page }
        blocked.keys.removeAll { it.pageHost == page }
    }

    private val SECOND_LEVEL = setOf("co", "com", "net", "org", "go", "ac", "or", "web", "sch", "id")

    private fun baseDomain(host: String): String {
        val parts = host.split('.')
        if (parts.size <= 2) return host
        val last = parts.last()
        val second = parts[parts.size - 2]
        return if (last.length == 2 && second in SECOND_LEVEL && parts.size >= 3) {
            "${parts[parts.size - 3]}.$second.$last"
        } else "$second.$last"
    }
}
