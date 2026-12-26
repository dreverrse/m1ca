package com.m1ca.browser.privacy

import android.net.LocalSocket
import android.net.LocalSocketAddress
import android.os.Process
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import java.util.Base64

/**
 * DevTools-grade inspect: a real Chrome DevTools Protocol client talking to the
 * WebView's own devtools socket.
 *
 * The JS-based picker in PageInspector can show an element's box and computed
 * style and nothing else. What desktop DevTools gives you — full DOM tree,
 * stylesheet cascade, console with stack traces, request headers and sizes —
 * comes from CDP, not from page JS, so the only way to match it is to speak CDP.
 *
 * How the transport works on Android:
 *   - WebView.setWebContentsDebuggingEnabled(true) makes the renderer open an
 *     abstract unix socket named webview_devtools_remote_<pid>.
 *   - /proc/net/unix lists it; a LocalSocket connected to that abstract name is
 *     the same channel adb uses.
 *   - HTTP GET /json/list on the socket returns the page targets with their
 *     webSocketDebuggerUrl paths; a second connection upgrades to a WebSocket and
 *     speaks JSON-RPC.
 *
 * Security: enabling debugging exposes that socket to every adb-capable host on
 * the device, so it is turned on only while the inspect surface is open and
 * turned off again in [disable]. The socket is closed at the same time.
 */
object DevToolsBridge {

    @Volatile
    private var enabled = false

    private var socket: LocalSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null
    private var sequence = 1

    val isEnabled: Boolean get() = enabled

    /** Enables CDP and opens the socket. Returns false when the socket cannot be found. */
    fun enable(): Boolean {
        if (enabled && socket != null) return true
        WebView.setWebContentsDebuggingEnabled(true)
        enabled = true
        return openWebSocket()
    }

    fun disable() {
        closeSocket()
        WebView.setWebContentsDebuggingEnabled(false)
        enabled = false
    }

    // -----------------------------------------------------------------------
    // Transport
    // -----------------------------------------------------------------------

    private fun socketPath(): String? {
        val scriptName = "webview_devtools_remote_${Process.myPid()}"
        val procNet = runCatching { File("/proc/net/unix").readLines() }.getOrNull() ?: return null
        for (line in procNet) {
            if (!line.contains(scriptName)) continue
            val cols = line.trim().split(Regex("\\s+"))
            val name = cols.lastOrNull() ?: continue
            if (name.contains(scriptName)) return name.removePrefix("@")
        }
        return null
    }

    private fun httpGet(path: String): String? {
        val name = socketPath() ?: return null
        val s = LocalSocket()
        return runCatching {
            s.connect(LocalSocketAddress(name, LocalSocketAddress.Namespace.ABSTRACT))
            val out = s.outputStream
            val inp = s.inputStream
            val req = "GET $path HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n"
            out.write(req.toByteArray(Charsets.US_ASCII))
            out.flush()
            val body = inp.readBytes().toString(Charsets.UTF_8)
            val split = body.indexOf("\r\n\r\n")
            if (split >= 0) body.substring(split + 4) else body
        }.also { runCatching { s.close() } }.getOrNull()
    }

    /** Finds the page target's websocket path, e.g. /devtools/page/ABC. */
    private fun pagePath(): String? {
        val body = httpGet("/json/list") ?: return null
        val array = runCatching { JSONArray(body) }.getOrNull() ?: return null
        for (i in 0 until array.length()) {
            val target = array.optJSONObject(i) ?: continue
            val ws = target.optString("webSocketDebuggerUrl")
            if (ws.isNotEmpty()) {
                val idx = ws.indexOf("/devtools/")
                if (idx >= 0) return ws.substring(idx)
            }
        }
        return null
    }

    private fun openWebSocket(): Boolean {
        closeSocket()
        val path = pagePath() ?: return false
        val name = socketPath() ?: return false
        return runCatching {
            val s = LocalSocket()
            s.connect(LocalSocketAddress(name, LocalSocketAddress.Namespace.ABSTRACT))
            val out = s.outputStream
            val inp = s.inputStream
            val keyBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val key = Base64.getEncoder().encodeToString(keyBytes)
            val request = "GET $path HTTP/1.1\r\n" +
                "Host: localhost\r\n" +
                "Upgrade: websocket\r\n" +
                "Connection: Upgrade\r\n" +
                "Sec-WebSocket-Key: $key\r\n" +
                "Sec-WebSocket-Version: 13\r\n\r\n"
            out.write(request.toByteArray(Charsets.US_ASCII))
            out.flush()

            // Read the 101 response header, then the stream belongs to the frames.
            val header = readHttpHeader(inp) ?: return false
            if (!header.startsWith("HTTP/1.1 101") && !header.contains(" 101 ")) return false

            socket = s
            output = out
            input = inp
            true
        }.getOrDefault(false)
    }

    private fun readHttpHeader(inp: InputStream): String? {
        val sb = StringBuilder()
        var last4 = 0
        while (true) {
            val b = inp.read()
            if (b < 0) return if (sb.isEmpty()) null else sb.toString()
            sb.append(b.toChar())
            last4 = (last4 shl 8) or b
            if (last4 == 0x0D0A0D0A) {
                return sb.substring(0, sb.length - 4)
            }
            if (sb.length > 16_384) return null
        }
    }

    private fun closeSocket() {
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        input = null
        output = null
        socket = null
    }

    private fun sendText(json: String) {
        val out = output ?: return
        val payload = json.toByteArray(Charsets.UTF_8)
        out.write(0x81)
        when {
            payload.size < 126 -> out.write(0x80 or payload.size)
            payload.size < 65536 -> {
                out.write(0x80 or 126)
                out.write((payload.size shr 8) and 0xFF)
                out.write(payload.size and 0xFF)
            }
            else -> {
                out.write(0x80 or 127)
                for (shift in 56 downTo 0 step 8) out.write(((payload.size.toLong() shr shift) and 0xFF).toInt())
            }
        }
        val mask = ByteArray(4).also { SecureRandom().nextBytes(it) }
        out.write(mask)
        val masked = ByteArray(payload.size)
        for (i in payload.indices) masked[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
        out.write(masked)
        out.flush()
    }

    /** Reads one text frame, answering pings on the way. Null on EOF. */
    private fun readText(): String? {
        val inp = input ?: return null
        while (true) {
            val b0 = inp.read()
            if (b0 < 0) return null
            val opcode = b0 and 0x0F
            val b1 = inp.read()
            if (b1 < 0) return null
            var length = b1 and 0x7F
            if (length == 126) {
                length = (inp.read() shl 8) or inp.read()
            } else if (length == 127) {
                var l = 0L
                repeat(8) { l = (l shl 8) or inp.read().toLong() }
                length = l.toInt()
            }
            val masked = (b1 and 0x80) != 0
            val mask = if (masked) ByteArray(4).also { inp.read(it) } else null
            val payload = ByteArray(length)
            var read = 0
            while (read < length) {
                val n = inp.read(payload, read, length - read)
                if (n < 0) return null
                read += n
            }
            if (mask != null) {
                for (i in payload.indices) payload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
            }
            if (opcode == 9) {
                // ping -> pong
                runCatching { sendPong(payload) }
                continue
            }
            if (opcode == 8) return null
            if (opcode == 1) return String(payload, Charsets.UTF_8)
        }
    }

    private fun sendPong(payload: ByteArray) {
        val out = output ?: return
        out.write(0x8A)
        out.write(0x80 or payload.size)
        val mask = ByteArray(4).also { SecureRandom().nextBytes(it) }
        out.write(mask)
        val masked = ByteArray(payload.size)
        for (i in payload.indices) masked[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
        out.write(masked)
        out.flush()
    }

    /** JSON-RPC call. Returns the "result" object, or null on failure/timeout. */
    @Synchronized
    fun call(method: String, params: JSONObject = JSONObject()): JSONObject? {
        if (!enabled) return null
        if (socket == null && !openWebSocket()) return null
        val id = sequence++
        val request = JSONObject().put("id", id).put("method", method).put("params", params)
        return runCatching {
            sendText(request.toString())
            while (true) {
                val text = readText() ?: return null
                val obj = runCatching { JSONObject(text) }.getOrNull() ?: continue
                if (obj.optInt("id", -1) == id) {
                    return obj.optJSONObject("result")
                }
            }
            @Suppress("UNREACHABLE_CODE")
            null
        }.getOrNull()
    }

    // -----------------------------------------------------------------------
    // High-level calls the inspect panel needs
    // -----------------------------------------------------------------------

    /** Full DOM as CDP's node tree JSON, to the requested depth. */
    fun domTree(maxDepth: Int = 4): String? {
        val root = call("DOM.getDocument", JSONObject().put("depth", maxDepth)) ?: return null
        return root.optJSONObject("root")?.toString()
    }

    /** Computed style for a node id obtained from domTree(). */
    fun computedStyle(nodeId: Int): String? {
        call("CSS.enable")
        call("DOM.enable")
        val res = call("CSS.getComputedStyleForNode", JSONObject().put("nodeId", nodeId)) ?: return null
        return res.optJSONArray("computedStyle")?.toString()
    }

    /** Runtime evaluation, same as typing into the console. */
    fun evaluate(expression: String): String? {
        val res = call("Runtime.evaluate", JSONObject().put("expression", expression).put("returnByValue", true)) ?: return null
        return res.optJSONObject("result")?.optString("value") ?: res.toString()
    }

    /** Network domain events only start once enabled; header/size inspection uses these. */
    fun enableNetwork(): Boolean {
        val res = call("Network.enable") ?: return false
        return res.length() >= 0
    }

    fun networkCookies(): String? {
        val res = call("Network.getAllCookies") ?: return null
        return res.optJSONArray("cookies")?.toString()
    }
}
