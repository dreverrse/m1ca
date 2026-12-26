package com.m1ca.browser.privacy

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SNIHostName
import javax.net.ssl.SNIServerName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket

/**
 * DNS-only VPN: resolves through DNS-over-HTTPS so an operator blockpage cannot
 * answer for a domain.
 *
 * Shape of the tunnel:
 *   - Interface address 10.111.222.1/30, DNS server 10.111.222.2, route
 *     10.111.222.2/32 — only packets to that one address enter the tun device.
 *   - addAllowedApplication(packageName) keeps every other app out of the tunnel.
 *   - A reader thread takes IPv4/UDP packets to port 53, posts the raw DNS wire
 *     message to dns.google (falling back to cloudflare-dns.com), and writes a
 *     crafted reply packet back through the same fd.
 *
 * IPv4 only on purpose: the tun is addressed with IPv4 and the resolver address
 * is IPv4, so the OS emits IPv4 DNS packets toward it even on an IPv6-only (464xlat /
 * NAT64) carrier link.
 *
 * Lifecycle: started/stopped from the controller; a revoke from the system
 * (another VPN took over) or an explicit stop closes the tun and ends the loop.
 */
class DohDnsService : VpnService() {

    companion object {
        const val ACTION_START = "com.m1ca.browser.action.DOH_DNS_START"
        const val ACTION_STOP = "com.m1ca.browser.action.DOH_DNS_STOP"

        @Volatile
        var running: Boolean = false
            private set

        /**
         * Resolver host + literal IP + path. The IP is literal on purpose: while
         * the tunnel is up every DNS lookup — including dns.google's own —
         * comes back to this service, so resolving the DoH hostname would be a
         * deadlock. Connect by IP, SNI with the host, verify the certificate SAN.
         */
        private val DOH_SERVERS = listOf(
            Triple("dns.google", "8.8.8.8", "/dns-query"),
            Triple("dns.google", "8.8.4.4", "/dns-query"),
            Triple("cloudflare-dns.com", "1.1.1.1", "/dns-query"),
            Triple("cloudflare-dns.com", "1.0.0.1", "/dns-query")
        )

        private val queries = AtomicInteger(0)
    }

    private var tun: ParcelFileDescriptor? = null
    private var worker: Thread? = null

    @Volatile
    private var stopRequested = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTunnel()
            stopSelf()
            return START_NOT_STICKY
        }
        startTunnel()
        return START_STICKY
    }

    private fun startTunnel() {
        if (tun != null) return
        val builder = Builder()
            .setSession("m1ca DoH DNS")
            .setMtu(1500)
            .addAddress("10.111.222.1", 30)
            .addDnsServer("10.111.222.2")
            .addRoute("10.111.222.2", 32)
            .setBlocking(true)
        runCatching { builder.addAllowedApplication(packageName) }

        val pfd = runCatching { builder.establish() }.getOrNull() ?: return
        tun = pfd
        running = true
        stopRequested = false
        AuditLog.recordEvent("dns.google", "VPN-DNS", "allow", "ALLOWED", "DoH DNS tunnel started")
        worker = Thread({ loop(pfd) }, "m1ca-doh-dns").apply {
            isDaemon = true
            start()
        }
    }

    private fun loop(pfd: ParcelFileDescriptor) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val buf = ByteArray(32_767)
        while (!stopRequested) {
            val n = try {
                input.read(buf)
            } catch (e: Exception) {
                break
            }
            if (n <= 0) continue
            runCatching { handlePacket(buf, n, output) }
        }
    }

    /** Parses one IPv4/UDP packet to port 53, answers it from DoH, writes the reply. */
    private fun handlePacket(buf: ByteArray, len: Int, out: FileOutputStream) {
        if (len < 28) return
        val version = (buf[0].toInt() and 0xF0) shr 4
        if (version != 4) return
        val ihl = (buf[0].toInt() and 0x0F) * 4
        if (ihl < 20 || len < ihl + 8) return
        val protocol = buf[9].toInt() and 0xFF
        if (protocol != 17) return

        val srcIp = buf.copyOfRange(12, 16)
        val dstIp = buf.copyOfRange(16, 20)

        val udpStart = ihl
        val srcPort = readU16(buf, udpStart)
        val dstPort = readU16(buf, udpStart + 2)
        if (dstPort != 53) return
        val udpLen = readU16(buf, udpStart + 4)
        val dnsLen = udpLen - 8
        if (dnsLen <= 0 || udpStart + 8 + dnsLen > len) return

        val query = buf.copyOfRange(udpStart + 8, udpStart + 8 + dnsLen)
        val answer = resolveViaDoh(query) ?: return

        val total = 20 + 8 + answer.size
        val reply = ByteArray(total)
        reply[0] = 0x45.toByte()
        writeU16(reply, 2, total)
        reply[8] = 64.toByte()
        reply[9] = 17.toByte()
        // src = the resolver address we advertised, dst = the app that asked
        System.arraycopy(dstIp, 0, reply, 12, 4)
        System.arraycopy(srcIp, 0, reply, 16, 4)
        writeU16(reply, 10, ipv4Checksum(reply))

        writeU16(reply, 20, 53)
        writeU16(reply, 22, srcPort)
        writeU16(reply, 24, 8 + answer.size)
        writeU16(reply, 26, 0) // UDP checksum 0 is legal for IPv4 (RFC 768)
        System.arraycopy(answer, 0, reply, 28, answer.size)

        out.write(reply)
    }

    private fun resolveViaDoh(query: ByteArray): ByteArray? {
        for ((host, ip, path) in DOH_SERVERS) {
            val answer = runCatching { dohPost(host, ip, path, query) }.getOrNull()
            if (answer != null && answer.isNotEmpty()) {
                auditQuery(host)
                return answer
            }
        }
        return null
    }

    /** POSTs a DNS wire message over TLS to a literal IP, SNI + certificate SAN checked. */
    private fun dohPost(host: String, ip: String, path: String, query: ByteArray): ByteArray? {
        val plain = Socket()
        protect(plain)
        plain.connect(InetSocketAddress(ip, 443), 4_000)
        plain.soTimeout = 4_000
        val ssl = SSLContext.getDefault().socketFactory
            .createSocket(plain, host, 443, true) as SSLSocket
        try {
            ssl.soTimeout = 4_000
            runCatching {
                val params = ssl.sslParameters
                params.serverNames = listOf<SNIServerName>(SNIHostName(host))
                ssl.sslParameters = params
            }
            ssl.startHandshake()
            val leaf = ssl.session.peerCertificates.firstOrNull() as? X509Certificate ?: return null
            if (!certMatches(leaf, host)) return null

            val header = "POST $path HTTP/1.1\r\n" +
                "Host: $host\r\n" +
                "Content-Type: application/dns-message\r\n" +
                "Accept: application/dns-message\r\n" +
                "Content-Length: ${query.size}\r\n" +
                "DNT: 1\r\n" +
                "Connection: close\r\n\r\n"
            val out = ssl.outputStream
            out.write(header.toByteArray(Charsets.US_ASCII))
            out.write(query)
            out.flush()
            return httpBody(readAll(ssl.inputStream))
        } finally {
            runCatching { ssl.close() }
        }
    }

    private fun certMatches(cert: X509Certificate, host: String): Boolean {
        val names = runCatching { cert.subjectAlternativeNames }.getOrNull() ?: return false
        for (entry in names) {
            val type = entry.getOrNull(0) as? Int
            val value = entry.getOrNull(1) as? String ?: continue
            if (type != 2) continue // 2 = dNSName
            if (value.equals(host, ignoreCase = true)) return true
            if (value.startsWith("*.")) {
                val suffix = value.substring(1)
                if (host.endsWith(suffix, ignoreCase = true) &&
                    host.count { it == '.' } == value.count { it == '.' }
                ) return true
            }
        }
        return false
    }

    private fun httpBody(raw: ByteArray): ByteArray? {
        val headEnd = indexOfHeaderEnd(raw)
        if (headEnd < 0) return null
        val head = String(raw, 0, headEnd, Charsets.ISO_8859_1)
        if (!head.startsWith("HTTP/1.1 200") && !head.startsWith("HTTP/1.0 200")) return null
        val body = raw.copyOfRange(headEnd + 4, raw.size)
        return if (head.contains("chunked", ignoreCase = true)) dechunk(body) else body
    }

    private fun indexOfHeaderEnd(raw: ByteArray): Int {
        for (i in 0 until raw.size - 3) {
            if (raw[i] == '\r'.code.toByte() && raw[i + 1] == '\n'.code.toByte() &&
                raw[i + 2] == '\r'.code.toByte() && raw[i + 3] == '\n'.code.toByte()
            ) return i
        }
        return -1
    }

    private fun dechunk(body: ByteArray): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        var pos = 0
        while (pos < body.size) {
            var lineEnd = pos
            while (lineEnd + 1 < body.size &&
                !(body[lineEnd] == '\r'.code.toByte() && body[lineEnd + 1] == '\n'.code.toByte())
            ) lineEnd++
            if (lineEnd + 1 >= body.size) break
            val sizeText = String(body, pos, lineEnd - pos, Charsets.US_ASCII).trim().substringBefore(';')
            val size = sizeText.toIntOrNull(16) ?: return null
            pos = lineEnd + 2
            if (size == 0) break
            if (pos + size > body.size) return null
            out.write(body, pos, size)
            pos += size + 2
        }
        return out.toByteArray()
    }

    private fun readAll(input: InputStream): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(4096)
        while (true) {
            val n = input.read(chunk)
            if (n < 0) break
            out.write(chunk, 0, n)
        }
        return out.toByteArray()
    }

    /** Audited on first query, then every 50 — not per packet. */
    private fun auditQuery(host: String) {
        val n = queries.incrementAndGet()
        if (n == 1 || n % 50 == 0) {
            AuditLog.recordEvent(host, "VPN-DNS", "allow", "ALLOWED", "DoH queries: $n")
        }
    }

    private fun readU16(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 8) or (b[off + 1].toInt() and 0xFF)

    private fun writeU16(b: ByteArray, off: Int, v: Int) {
        b[off] = ((v shr 8) and 0xFF).toByte()
        b[off + 1] = (v and 0xFF).toByte()
    }

    private fun ipv4Checksum(header: ByteArray): Int {
        var sum = 0
        var i = 0
        while (i < 20) {
            sum += readU16(header, i)
            i += 2
        }
        while ((sum shr 16) != 0) sum = (sum and 0xFFFF) + (sum shr 16)
        return sum.inv() and 0xFFFF
    }

    private fun stopTunnel() {
        stopRequested = true
        runCatching { tun?.close() }
        tun = null
        worker?.interrupt()
        worker = null
        if (running) {
            running = false
            AuditLog.recordEvent("dns.google", "VPN-DNS", "allow", "STOPPED", "DoH DNS tunnel closed")
        }
    }

    override fun onRevoke() {
        stopTunnel()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }
}
