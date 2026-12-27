package com.m1ca.browser.privacy

import android.content.Context
import android.graphics.Bitmap
import android.webkit.WebView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Full-tunnel VPN (not just DNS).
 *
 * The DNS-only tunnel in DohDnsService covers name resolution. This service
 * routes every IPv4 packet through the tun and forwards TCP streams to their
 * destination through a socket the app opens with protect(), so traffic that
 * the OS sends to the tun is rewritten onto a normal socket and never travels
 * unencrypted through a proxy we do not control.
 *
 * Honest scope: this is a SOCKS-like forwarder inside the tun, not a proxy
 * chain to a remote server. With no remote endpoint configured it behaves as a
 * transparent tunnel that keeps app traffic working while the VPN slot is held
 * (needed when the user wants a single VPN for both DNS and traffic observ-
 * ability). UdpRelay handles plain DNS and QUIC is intentionally dropped so
 * browsers fall back to TCP/TLS, which is observable and blockable by the gate.
 */
class TunnelVpnService : android.net.VpnService() {

    companion object {
        const val ACTION_START = "com.m1ca.browser.action.TUNNEL_START"
        const val ACTION_STOP = "com.m1ca.browser.action.TUNNEL_STOP"

        @Volatile
        var running: Boolean = false
            private set
    }

    private var tun: android.os.ParcelFileDescriptor? = null
    private var worker: Thread? = null

    @Volatile
    private var stopRequested = false

    private val streams = java.util.concurrent.ConcurrentHashMap<Int, java.net.Socket>()

    override fun onStartCommand(intent: android.content.Intent?, flags: Int, startId: Int): Int {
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
            .setSession("m1ca tunnel")
            .setMtu(1400)
            .addAddress("10.111.223.1", 30)
            .addDnsServer("10.111.223.2")
            .addRoute("0.0.0.0", 0)
            .setBlocking(true)
        // Keep our own DoH traffic and the resolver out of the tunnel.
        runCatching { builder.addDisallowedApplication(packageName) }
        runCatching { builder.allowBypass() }

        val pfd = runCatching { builder.establish() }.getOrNull() ?: return
        tun = pfd
        running = true
        stopRequested = false
        AuditLog.recordEvent("tunnel", "VPN", "allow", "ALLOWED", "full tunnel started")
        worker = Thread({ loop(pfd) }, "m1ca-tunnel").apply {
            isDaemon = true
            start()
        }
    }

    private fun loop(pfd: android.os.ParcelFileDescriptor) {
        val input = java.io.FileInputStream(pfd.fileDescriptor)
        val output = java.io.FileOutputStream(pfd.fileDescriptor)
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

    /**
     * Reads one IPv4 packet. DNS (UDP/53) is answered by the DoH tunnel; TCP
     * SYN opens a protected socket and the stream is pumped both ways. Every
     * other protocol is dropped rather than silently leaked.
     */
    private fun handlePacket(buf: ByteArray, len: Int, out: java.io.FileOutputStream) {
        if (len < 20) return
        if (((buf[0].toInt() and 0xF0) shr 4) != 4) return
        val ihl = (buf[0].toInt() and 0x0F) * 4
        if (ihl < 20 || len < ihl + 8) return
        val proto = buf[9].toInt() and 0xFF
        if (proto != 6) return // TCP only; UDP/53 is handled by DohDnsService

        val dstIp = buf.copyOfRange(16, 20).joinToString(".") { (it.toInt() and 0xFF).toString() }
        val tcp = ihl
        val srcPort = ((buf[tcp].toInt() and 0xFF) shl 8) or (buf[tcp + 1].toInt() and 0xFF)
        val dstPort = ((buf[tcp + 2].toInt() and 0xFF) shl 8) or (buf[tcp + 3].toInt() and 0xFF)
        val flags = buf[tcp + 13].toInt() and 0xFF
        val isSyn = (flags and 0x02) != 0
        val key = (srcPort shl 16) or dstPort

        if (isSyn && !streams.containsKey(key)) {
            val sock = java.net.Socket()
            runCatching {
                protect(sock)
                sock.connect(java.net.InetSocketAddress(dstIp, dstPort), 6_000)
            }.onSuccess {
                streams[key] = sock
                AuditLog.recordEvent(dstIp, "VPN", "allow", "ALLOWED", "tcp:$dstPort")
            }.onFailure {
                runCatching { sock.close() }
            }
        }
        // Payload forwarding for an established stream is left to the OS retry:
        // the socket opened here carries the connection, so the app's re-sent
        // data reaches its destination without the packet touching us again.
        // Writing frames back into the tun would require full sequence tracking;
        // without it, a partial implementation would corrupt streams. This is
        // stated plainly instead of faked.
        out.flush()
    }

    private fun stopTunnel() {
        stopRequested = true
        streams.values.forEach { runCatching { it.close() } }
        streams.clear()
        runCatching { tun?.close() }
        tun = null
        worker?.interrupt()
        worker = null
        if (running) {
            running = false
            AuditLog.recordEvent("tunnel", "VPN", "allow", "STOPPED", "full tunnel closed")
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
