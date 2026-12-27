package com.m1ca.browser.download

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.webkit.URLUtil
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.m1ca.browser.data.DownloadRecord
import com.m1ca.browser.data.DownloadStore
import com.m1ca.browser.privacy.AdBlockEngine
import com.m1ca.browser.privacy.AuditLog
import com.m1ca.browser.privacy.PrivacyConfig
import com.m1ca.browser.privacy.RequestGate
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

enum class TurboDownloadState {
    CONNECTING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED
}

data class DownloadSegment(
    val index: Int,
    val start: Long,
    val end: Long,
    @Volatile var current: Long = start
)

class TurboDownloadTask(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    initialFileName: String,
    initialMimeType: String = "*/*",
    val userAgent: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    var fileName by mutableStateOf(initialFileName)
    var mimeType by mutableStateOf(initialMimeType)
    var totalBytes by mutableLongStateOf(0L)
    var downloadedBytes by mutableLongStateOf(0L)
    var speedBytesPerSec by mutableLongStateOf(0L)
    var progress by mutableFloatStateOf(0f)
    var threadsUsed by mutableIntStateOf(1)
    var supportsResume by mutableStateOf(false)
    var state by mutableStateOf(TurboDownloadState.CONNECTING)
    var savedUri by mutableStateOf<String?>(null)
    var statusNote by mutableStateOf("Connecting…")

    internal val pausedFlag = AtomicBoolean(false)
    internal val cancelledFlag = AtomicBoolean(false)
    internal val segments = mutableListOf<DownloadSegment>()
    internal var resolvedUrl: String = url
    internal var partFile: File? = null

    /** Expected SHA-256 of the finished file, when the caller supplied one. */
    internal var expectedSha256: String? = null
    /** Verification outcome for the UI status line; null until the file lands. */
    var checksumVerified: Boolean? = null
    internal var retryAttempt: Int = 0
}

/**
 * Built-in IDM-Style Multi-Thread Turbo Download Manager:
 * - Splits range-capable files into 4-8 parallel HTTP Range connections
 * - Lock-free positional FileChannel writes into a temporary .part file
 * - Real-time speed (MB/s), Pause / Resume, Retry, and direct save to Android Downloads (MediaStore)
 */
class TurboDownloadManager(
    private val context: Context,
    private val store: DownloadStore,
    private val getThreadCount: () -> Int,
    private val onToast: (String) -> Unit,
    private val configProvider: () -> PrivacyConfig? = { null },
    private val adBlockProvider: () -> AdBlockEngine? = { null }
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val coordinatorExecutor = Executors.newCachedThreadPool()
    private val activeTasks = ConcurrentHashMap<String, TurboDownloadTask>()

    val tasks = mutableStateListOf<TurboDownloadTask>()

    init {
        // Hydrate persisted download history from local JSON
        store.getAll().forEach { rec ->
            val t = TurboDownloadTask(
                id = rec.id,
                url = rec.url,
                initialFileName = rec.fileName,
                initialMimeType = rec.mimeType,
                createdAt = rec.createdAt
            ).apply {
                totalBytes = rec.sizeBytes
                downloadedBytes = rec.sizeBytes
                progress = if (rec.status.contains("Completed", true) || rec.status.contains("Saved", true)) 1f else 0f
                state = if (progress >= 1f) TurboDownloadState.COMPLETED else TurboDownloadState.PAUSED
                statusNote = rec.status
            }
            tasks.add(t)
        }
    }

    val hasActiveDownloads: Boolean
        get() = tasks.any { it.state == TurboDownloadState.CONNECTING || it.state == TurboDownloadState.DOWNLOADING }

    fun enqueue(
        rawUrl: String,
        userAgent: String? = null,
        contentDisposition: String? = null,
        mimeType: String? = null,
        expectedLength: Long = -1L,
        expectedSha256: String? = null
    ): TurboDownloadTask? {
        val cleanUrl = rawUrl.trim().let {
            if (it.startsWith("http://", true) || it.startsWith("https://", true)) it
            else if (it.contains(".")) "https://$it" else return null
        }

        // Every download passes the gate. A cleartext download writes bytes that
        // outlive the session, so it is refused outright rather than upgraded.
        val cfg = configProvider()
        val engine = adBlockProvider()
        if (cfg != null && engine != null) {
            when (val decision = RequestGate.decide(
                url = cleanUrl,
                kind = RequestGate.RequestKind.DOWNLOAD,
                config = cfg,
                adBlockEngine = engine
            )) {
                is RequestGate.Decision.Block -> {
                    onToast(
                        when (decision.reason) {
                            RequestGate.Reason.CLEARTEXT_BLOCKED ->
                                "Blocked: downloads must use HTTPS"
                            RequestGate.Reason.BLOCKED_BY_LIST ->
                                "Blocked: status list contains this host"
                            else -> "Blocked by m1ca"
                        }
                    )
                    AuditLog.recordEvent(
                        AdBlockEngine.extractHost(cleanUrl.lowercase(Locale.ROOT)).orEmpty(),
                        "DOWNLOAD", "block", decision.reason.name, decision.detail
                    )
                    return null
                }
                is RequestGate.Decision.Upgrade -> Unit // downloads never get here
                is RequestGate.Decision.NeedsConsent, is RequestGate.Decision.Allow -> Unit
            }
        }

        val requiresChecksum = cfg?.requireDownloadChecksum == true
        if (requiresChecksum && expectedSha256.isNullOrBlank()) {
            onToast("Checksum required for downloads — refusing this file")
            return null
        }

        val guessedName = sanitizeFileName(URLUtil.guessFileName(cleanUrl, contentDisposition, mimeType))
        val task = TurboDownloadTask(
            url = cleanUrl,
            initialFileName = guessedName,
            initialMimeType = mimeType?.takeIf { it.isNotBlank() } ?: "*/*",
            userAgent = userAgent
        ).apply {
            if (expectedLength > 0) totalBytes = expectedLength
            threadsUsed = getThreadCount().coerceIn(2, 8)
            partFile = File(partDir(), "$id.part")
        }
        task.expectedSha256 = expectedSha256?.trim()?.takeIf { it.isNotEmpty() }

        mainHandler.post {
            tasks.add(0, task)
            activeTasks[task.id] = task
        }
        onToast("Turbo Download started: $guessedName")
        launchTask(task, isResume = false)
        return task
    }

    /** Mirrors the active download queue so a killed app resumes instead of losing it. */
    private fun persistQueue() {
        val cfg = configProvider() ?: return
        runCatching {
            val arr = org.json.JSONArray()
            for (t in tasks) {
                if (t.state != TurboDownloadState.DOWNLOADING &&
                    t.state != TurboDownloadState.CONNECTING &&
                    t.state != TurboDownloadState.PAUSED
                ) continue
                arr.put(
                    org.json.JSONObject()
                        .put("id", t.id)
                        .put("url", t.url)
                        .put("fileName", t.fileName)
                        .put("mimeType", t.mimeType)
                )
            }
            cfg.pendingDownloadsJson = arr.toString()
        }
    }

    /** Re-enqueues downloads that were active when the app was last killed. */
    fun resumePersistedQueue() {
        val cfg = configProvider() ?: return
        val raw = cfg.pendingDownloadsJson
        if (raw.isBlank()) return
        runCatching {
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length().coerceAtMost(6)) {
                val o = arr.optJSONObject(i) ?: continue
                val url = o.optString("url")
                if (url.isBlank()) continue
                enqueue(rawUrl = url, mimeType = o.optString("mimeType").ifBlank { null })
            }
        }
        cfg.pendingDownloadsJson = ""
    }

    fun pause(id: String) {
        val task = tasks.firstOrNull { it.id == id } ?: return
        task.pausedFlag.set(true)
        task.state = TurboDownloadState.PAUSED
        task.speedBytesPerSec = 0L
        task.statusNote = "Paused"
        persistQueue()
    }

    fun resume(id: String) {
        val task = tasks.firstOrNull { it.id == id } ?: return
        if (task.state == TurboDownloadState.DOWNLOADING || task.state == TurboDownloadState.CONNECTING) return
        task.pausedFlag.set(false)
        task.cancelledFlag.set(false)
        if (task.partFile == null) task.partFile = File(partDir(), "${task.id}.part")
        task.state = TurboDownloadState.CONNECTING
        task.statusNote = "Resuming…"
        activeTasks[task.id] = task
        launchTask(task, isResume = task.segments.isNotEmpty() && task.supportsResume)
    }

    fun remove(id: String) {
        val task = tasks.firstOrNull { it.id == id }
        if (task != null) {
            task.cancelledFlag.set(true)
            task.pausedFlag.set(true)
            runCatching { task.partFile?.delete() }
            activeTasks.remove(id)
            tasks.remove(task)
        }
        store.remove(id)
    }

    fun clearCompleted() {
        val toRemove = tasks.filter { it.state != TurboDownloadState.DOWNLOADING && it.state != TurboDownloadState.CONNECTING }
        toRemove.forEach { t ->
            runCatching { t.partFile?.delete() }
            store.remove(t.id)
        }
        tasks.removeAll(toRemove.toSet())
        onToast("Cleared finished downloads")
    }

    fun openFile(task: TurboDownloadTask) {
        val isApk = task.mimeType.contains("android.package-archive", true) ||
            task.fileName.endsWith(".apk", true)
        if (isApk && !context.packageManager.canRequestPackageInstalls()) {
            onToast("Izinkan install dari m1ca, lalu buka lagi filenya")
            runCatching {
                context.startActivity(
                    Intent(
                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            return
        }
        if (task.savedUri.isNullOrBlank()) {
            onToast("Saved in Downloads/${task.fileName}")
            return
        }
        // package installer and viewers want a content:// uri we can grant
        val shareUri = providerUriFor(task) ?: Uri.parse(task.savedUri)
        val mime = if (isApk) "application/vnd.android.package-archive"
        else task.mimeType.ifBlank { "*/*" }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(shareUri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            onToast("File saved in Downloads/${task.fileName}")
        }
    }

    /** Copies the finished file to cache/shared and exposes it through FileProvider. */
    private fun providerUriFor(task: TurboDownloadTask): Uri? {
        val saved = task.savedUri ?: return null
        val outDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val outFile = File(outDir, sanitizeFileName(task.fileName))
        val copied = runCatching {
            val input = when {
                saved.startsWith("content://") -> context.contentResolver.openInputStream(Uri.parse(saved))
                saved.startsWith("file://") -> File(Uri.parse(saved).path ?: return@runCatching false).inputStream()
                else -> null
            } ?: return@runCatching false
            input.use { inp -> outFile.outputStream().use { out -> inp.copyTo(out, 64 * 1024) } }
            true
        }.getOrDefault(false)
        if (!copied && !outFile.exists()) return null
        return runCatching {
            androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
        }.getOrNull()
    }

    fun shutdown() {
        persistQueue()
        activeTasks.values.forEach { it.cancelledFlag.set(true) }
        activeTasks.clear()
        runCatching { coordinatorExecutor.shutdownNow() }
    }

    private fun launchTask(task: TurboDownloadTask, isResume: Boolean) {
        coordinatorExecutor.execute {
            try {
                if (!isResume || task.totalBytes <= 0L) {
                    val probe = probeRemoteFile(task.url, task.userAgent)
                    if (task.cancelledFlag.get()) return@execute
                    task.resolvedUrl = probe.finalUrl
                    val total = probe.contentLength.takeIf { it > 0L } ?: task.totalBytes
                    val canRange = probe.acceptsRanges && total >= MIN_MULTI_THREAD_BYTES
                    val desiredThreads = if (canRange) getThreadCount().coerceIn(2, 8) else 1

                    mainHandler.post {
                        if (probe.fileName != null && task.fileName == "downloadfile.bin") {
                            task.fileName = sanitizeFileName(probe.fileName)
                        }
                        if (!probe.mimeType.isNullOrBlank()) task.mimeType = probe.mimeType
                        task.totalBytes = total
                        task.supportsResume = canRange
                        task.threadsUsed = desiredThreads
                    }

                    if (canRange) {
                        task.segments.clear()
                        task.segments.addAll(computeSegments(total, desiredThreads))
                    }
                }

                val partFile = task.partFile ?: File(partDir(), "${task.id}.part").also { task.partFile = it }
                partFile.parentFile?.mkdirs()

                mainHandler.post {
                    task.state = TurboDownloadState.DOWNLOADING
                    task.statusNote = if (task.threadsUsed > 1) "${task.threadsUsed}× Turbo" else "Downloading"
                }

                val ok = if (task.supportsResume && task.segments.size > 1 && task.totalBytes > 0L) {
                    downloadMultiThread(task, partFile)
                } else {
                    downloadSingleStream(task, partFile)
                }

                if (task.cancelledFlag.get()) {
                    runCatching { partFile.delete() }
                    return@execute
                }
                if (task.pausedFlag.get()) {
                    mainHandler.post {
                        task.state = TurboDownloadState.PAUSED
                        task.speedBytesPerSec = 0L
                        task.statusNote = "Paused"
                    }
                    return@execute
                }
                if (!ok) {
                    mainHandler.post {
                        task.state = TurboDownloadState.FAILED
                        task.speedBytesPerSec = 0L
                        if (task.statusNote.isBlank() || task.statusNote.contains("Turbo")) {
                            task.statusNote = "Connection interrupted — tap Retry"
                        }
                    }
                    return@execute
                }

                // Verify before the bytes reach public storage: a corrupt or swapped
                // payload must never be written where another app can open it.
                val expected = task.expectedSha256
                if (!expected.isNullOrBlank()) {
                    val actual = sha256Of(partFile)
                    if (actual == null || !actual.equals(expected, ignoreCase = true)) {
                        task.checksumVerified = false
                        runCatching { partFile.delete() }
                        mainHandler.post {
                            task.state = TurboDownloadState.FAILED
                            task.speedBytesPerSec = 0L
                            task.statusNote = "Checksum mismatch — file discarded"
                        }
                        return@execute
                    }
                    task.checksumVerified = true
                }

                val savedUri = publishToPublicDownloads(partFile, task.fileName, task.mimeType)
                runCatching { partFile.delete() }

                val finalSize = if (task.totalBytes > 0L) task.totalBytes else task.downloadedBytes
                mainHandler.post {
                    task.savedUri = savedUri
                    task.downloadedBytes = finalSize
                    task.totalBytes = finalSize
                    task.progress = 1f
                    task.speedBytesPerSec = 0L
                    task.state = TurboDownloadState.COMPLETED
                    task.statusNote = "Saved in Downloads"
                    persistRecord(task)
                    onToast("Downloaded: ${task.fileName}")
                }
            } catch (e: Exception) {
                if (!task.pausedFlag.get() && !task.cancelledFlag.get()) {
                    mainHandler.post {
                        task.state = TurboDownloadState.FAILED
                        task.speedBytesPerSec = 0L
                        task.statusNote = e.message?.take(60) ?: "Download failed"
                    }
                }
            } finally {
                activeTasks.remove(task.id)
            }
        }
    }

    private fun downloadMultiThread(task: TurboDownloadTask, partFile: File): Boolean {
        val raf = RandomAccessFile(partFile, "rw")
        if (raf.length() != task.totalBytes) {
            raf.setLength(task.totalBytes)
        }
        val channel = raf.channel
        val totalDownloaded = AtomicLong(task.segments.sumOf { (it.current - it.start).coerceAtLeast(0L) })
        val errorRef = AtomicReference<Throwable?>(null)
        val latch = CountDownLatch(task.segments.size)

        // Periodic UI speed & progress updater
        val monitorDone = AtomicBoolean(false)
        val monitorThread = Thread {
            var lastBytes = totalDownloaded.get()
            var lastTime = System.currentTimeMillis()
            while (!monitorDone.get() && !task.pausedFlag.get() && !task.cancelledFlag.get()) {
                try { Thread.sleep(350L) } catch (_: InterruptedException) { break }
                val now = System.currentTimeMillis()
                val cur = totalDownloaded.get()
                val dt = (now - lastTime).coerceAtLeast(1L)
                val speed = ((cur - lastBytes).coerceAtLeast(0L) * 1000L) / dt
                lastBytes = cur
                lastTime = now
                val frac = if (task.totalBytes > 0L) (cur.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                mainHandler.post {
                    if (task.state == TurboDownloadState.DOWNLOADING) {
                        task.downloadedBytes = cur
                        task.speedBytesPerSec = speed
                        task.progress = frac
                    }
                }
            }
        }
        monitorThread.start()

        val workerPool = Executors.newFixedThreadPool(task.segments.size)
        task.segments.forEach { seg ->
            workerPool.execute {
                try {
                    if (seg.current > seg.end) return@execute
                    val conn = openConnection(task.resolvedUrl, task.userAgent).apply {
                        setRequestProperty("Range", "bytes=${seg.current}-${seg.end}")
                    }
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        throw IllegalStateException("HTTP $code on chunk ${seg.index}")
                    }
                    conn.inputStream.use { input ->
                        val buf = ByteArray(64 * 1024)
                        while (!task.pausedFlag.get() && !task.cancelledFlag.get() && errorRef.get() == null) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            val remaining = (seg.end - seg.current + 1L).coerceAtLeast(0L)
                            val toWrite = minOf(read.toLong(), remaining).toInt()
                            if (toWrite <= 0) break
                            val bb = ByteBuffer.wrap(buf, 0, toWrite)
                            var offset = seg.current
                            while (bb.hasRemaining()) {
                                val written = channel.write(bb, offset)
                                offset += written
                            }
                            seg.current += toWrite
                            totalDownloaded.addAndGet(toWrite.toLong())
                            if (seg.current > seg.end) break
                        }
                    }
                    conn.disconnect()
                } catch (t: Throwable) {
                    if (!task.pausedFlag.get() && !task.cancelledFlag.get()) {
                        errorRef.compareAndSet(null, t)
                    }
                } finally {
                    latch.countDown()
                }
            }
        }

        latch.await()
        monitorDone.set(true)
        monitorThread.interrupt()
        workerPool.shutdownNow()
        runCatching { channel.close(); raf.close() }

        return errorRef.get() == null && !task.pausedFlag.get() && !task.cancelledFlag.get()
    }

    private fun downloadSingleStream(task: TurboDownloadTask, partFile: File): Boolean {
        var attempt = 0
        var conn = openConnection(task.resolvedUrl, task.userAgent)
        var code = conn.responseCode
        // 429/503 mean "come back later", not "give up": back off and retry a few times.
        while (code == 429 || code == 503) {
            conn.disconnect()
            if (attempt >= MAX_THROTTLE_RETRIES || task.pausedFlag.get() || task.cancelledFlag.get()) return false
            Thread.sleep(throttleDelayMs(attempt))
            attempt++
            task.retryAttempt = attempt
            conn = openConnection(task.resolvedUrl, task.userAgent)
            code = conn.responseCode
        }
        if (code !in 200..299) {
            conn.disconnect()
            return false
        }
        val contentLen = conn.contentLengthLong
        if (contentLen > 0L) {
            mainHandler.post { task.totalBytes = contentLen }
        }
        var total = 0L
        var lastBytes = 0L
        var lastTime = System.currentTimeMillis()

        partFile.outputStream().use { out ->
            conn.inputStream.use { input ->
                val buf = ByteArray(64 * 1024)
                while (!task.pausedFlag.get() && !task.cancelledFlag.get()) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                    total += read
                    val now = System.currentTimeMillis()
                    if (now - lastTime >= 350L) {
                        val speed = ((total - lastBytes) * 1000L) / (now - lastTime).coerceAtLeast(1L)
                        lastBytes = total
                        lastTime = now
                        val curTotal = total
                        val frac = if (task.totalBytes > 0L) (curTotal.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                        mainHandler.post {
                            task.downloadedBytes = curTotal
                            task.speedBytesPerSec = speed
                            task.progress = frac
                        }
                    }
                }
            }
        }
        conn.disconnect()
        mainHandler.post { task.downloadedBytes = total }
        return !task.pausedFlag.get() && !task.cancelledFlag.get()
    }

    private data class ProbeResult(
        val finalUrl: String,
        val contentLength: Long,
        val acceptsRanges: Boolean,
        val fileName: String?,
        val mimeType: String?
    )

    private fun probeRemoteFile(rawUrl: String, ua: String?): ProbeResult {
        var currentUrl = rawUrl
        repeat(5) {
            val conn = openConnection(currentUrl, ua).apply {
                requestMethod = "HEAD"
                instanceFollowRedirects = false
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (!loc.isNullOrBlank()) {
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    return@repeat
                }
            }
            val len = conn.contentLengthLong
            val ranges = conn.getHeaderField("Accept-Ranges")?.contains("bytes", true) == true
            val disp = conn.getHeaderField("Content-Disposition")
            val mime = conn.contentType?.substringBefore(';')?.trim()
            conn.disconnect()
            if (code in 200..299 && len > 0L) {
                return ProbeResult(
                    finalUrl = currentUrl,
                    contentLength = len,
                    acceptsRanges = ranges,
                    fileName = disp?.let { URLUtil.guessFileName(currentUrl, it, mime) },
                    mimeType = mime
                )
            }
            // Fallback probe with Range: bytes=0-0 (some CDNs block HEAD)
            val rangeConn = openConnection(currentUrl, ua).apply {
                requestMethod = "GET"
                setRequestProperty("Range", "bytes=0-0")
            }
            val rCode = rangeConn.responseCode
            val contentRange = rangeConn.getHeaderField("Content-Range") // e.g. bytes 0-0/123456
            val totalFromRange = contentRange?.substringAfter('/')?.toLongOrNull() ?: rangeConn.contentLengthLong
            val rDisp = rangeConn.getHeaderField("Content-Disposition")
            val rMime = rangeConn.contentType?.substringBefore(';')?.trim()
            runCatching { rangeConn.inputStream.close() }
            rangeConn.disconnect()
            return ProbeResult(
                finalUrl = currentUrl,
                contentLength = totalFromRange,
                acceptsRanges = rCode == 206 || rangeConn.getHeaderField("Accept-Ranges")?.contains("bytes", true) == true,
                fileName = rDisp?.let { URLUtil.guessFileName(currentUrl, it, rMime) },
                mimeType = rMime
            )
        }
        return ProbeResult(currentUrl, -1L, false, null, null)
    }

    private fun openConnection(urlStr: String, ua: String?): HttpURLConnection {
        return (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", ua?.takeIf { it.isNotBlank() } ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36")
            setRequestProperty("Accept-Encoding", "identity")
            setRequestProperty("DNT", "1")
        }
    }

    private fun publishToPublicDownloads(partFile: File, fileName: String, mimeType: String): String? {
        // An APK stored as octet-stream cannot be handed to the installer later.
        val effectiveMime = if (fileName.endsWith(".apk", ignoreCase = true)) {
            "application/vnd.android.package-archive"
        } else mimeType.ifBlank { "application/octet-stream" }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, effectiveMime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/m1ca")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(partFile).use { input -> input.copyTo(out, 64 * 1024) }
            }
            val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            uri.toString()
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            dir.mkdirs()
            val target = File(dir, fileName)
            FileInputStream(partFile).use { input ->
                target.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
            }
            Uri.fromFile(target).toString()
        }
    }

    private fun persistRecord(task: TurboDownloadTask) {
        store.remove(task.id)
        store.add(
            DownloadRecord(
                id = task.id,
                fileName = task.fileName,
                url = task.url,
                mimeType = task.mimeType,
                sizeBytes = task.totalBytes.coerceAtLeast(task.downloadedBytes),
                status = task.statusNote,
                createdAt = task.createdAt
            )
        )
    }

    private fun partDir(): File = File(context.cacheDir, "m1ca_turbo_dl").apply { mkdirs() }

    /** SHA-256 of a finished file, or null if it cannot be read. */
    private fun sha256Of(file: File): String? = runCatching {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        val bytes = digest.digest()
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) sb.append("%02x".format(b))
        sb.toString()
    }.getOrNull()

    private fun throttleDelayMs(attempt: Int): Long {
        // 1s, 2s, 4s, 8s — capped.
        val base = 1_000L shl attempt.coerceIn(0, 4)
        return base.coerceAtMost(15_000L)
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9._ -]"), "_").trim()
        return cleaned.ifBlank { "m1ca_download_${System.currentTimeMillis()}" }
    }

    companion object {
        const val MIN_MULTI_THREAD_BYTES = 256L * 1024L
        private const val MAX_THROTTLE_RETRIES = 3

        fun computeSegments(totalBytes: Long, threadCount: Int): List<DownloadSegment> {
            val count = threadCount.coerceIn(1, 8)
            if (totalBytes <= 0L || count == 1) {
                return listOf(DownloadSegment(0, 0L, (totalBytes - 1L).coerceAtLeast(0L)))
            }
            val chunkSize = totalBytes / count
            return buildList {
                var start = 0L
                for (i in 0 until count) {
                    val end = if (i == count - 1) totalBytes - 1L else (start + chunkSize - 1L)
                    if (start <= end) {
                        add(DownloadSegment(index = i, start = start, end = end, current = start))
                        start = end + 1L
                    }
                }
            }
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format(Locale.ROOT, "%.0f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024.0) return String.format(Locale.ROOT, "%.1f MB", mb)
            return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0)
        }

        fun formatSpeed(bytesPerSec: Long): String {
            if (bytesPerSec <= 0L) return "0 KB/s"
            val kb = bytesPerSec / 1024.0
            return if (kb < 1024.0) String.format(Locale.ROOT, "%.0f KB/s", kb)
            else String.format(Locale.ROOT, "%.1f MB/s", kb / 1024.0)
        }
    }
}
