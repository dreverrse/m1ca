package com.m1ca.browser.privacy

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

/**
 * DNS-hijack probe.
 *
 * On some Indonesian networks the operator answers a blocked domain with a
 * blockpage IP (XL Axiata: 43.173.57.48 = blockpage.xlaxiata.id). The server
 * there does not complete a TLS handshake for the blocked SNI, so WebView
 * reports "net::ERR_CONNECTION_CLOSED" and the site looks broken when in fact
 * only the resolver lied.
 *
 * Comparing the system resolver answer with a DNS-over-HTTPS answer separates
 * "the site is down" from "your operator is intercepting DNS".
 */
object DnsProbe {

    private val DOH_ENDPOINTS = listOf(
        "https://dns.google/resolve",
        "https://cloudflare-dns.com/dns-query"
    )

    private val DOH_HOSTS = setOf("dns.google", "cloudflare-dns.com")

    data class Verdict(
        val host: String,
        val systemIps: List<String>,
        val dohIps: List<String>,
        val hijacked: Boolean,
        val note: String
    )

    fun probe(host: String): Verdict {
        val clean = host.lowercase().trim()
        if (clean.isEmpty()) return Verdict(host, emptyList(), emptyList(), false, "")

        val systemIps = runCatching {
            InetAddress.getAllByName(clean).mapNotNull { it.hostAddress }.filter { it.isNotEmpty() }
        }.getOrDefault(emptyList())

        val dohIps = queryDoh(clean)
        if (dohIps.isEmpty()) return Verdict(clean, systemIps, dohIps, false, "DoH unreachable")

        val hijacked = systemIps.isNotEmpty() && systemIps.none { it in dohIps }
        return Verdict(clean, systemIps, dohIps, hijacked, "")
    }

    private fun queryDoh(host: String): List<String> {
        for (base in DOH_ENDPOINTS) {
            val url = "$base?name=$host&type=A"
            if (!allowed(url)) continue
            val ips = runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4_000
                    readTimeout = 4_000
                    setRequestProperty("accept", "application/dns-json")
                    setRequestProperty("DNT", "1")
                }
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val answers = JSONObject(body).optJSONArray("Answer") ?: return@runCatching null
                val out = ArrayList<String>()
                for (i in 0 until answers.length()) {
                    val a = answers.optJSONObject(i) ?: continue
                    if (a.optInt("type") == 1) out.add(a.optString("data"))
                }
                out
            }.getOrNull()
            if (!ips.isNullOrEmpty()) return ips
        }
        return emptyList()
    }

    /** Only dns.google and cloudflare-dns.com over HTTPS; recorded like every other open. */
    private fun allowed(url: String): Boolean {
        if (!url.startsWith("https://")) return false
        val host = AdBlockEngine.extractHost(url.lowercase()).orEmpty()
        if (host !in DOH_HOSTS) return false
        AuditLog.recordEvent(host, "DNS", "allow", "ALLOWED", "DoH resolution probe")
        return true
    }
}
