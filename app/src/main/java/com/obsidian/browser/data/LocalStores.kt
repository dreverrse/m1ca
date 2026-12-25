package com.obsidian.browser.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Bookmark(
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class HistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

data class DownloadRecord(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val url: String,
    val mimeType: String,
    val sizeBytes: Long,
    val status: String,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Purely local JSON bookmark store (zero cloud sync, zero Google backup).
 */
class BookmarkStore(private val storageFile: File) {

    constructor(context: Context) : this(File(context.filesDir, "obsidian_bookmarks.json"))

    @Synchronized
    fun getAll(): List<Bookmark> {
        if (!storageFile.exists()) return emptyList()
        return runCatching { deserialize(storageFile.readText(Charsets.UTF_8)) }.getOrDefault(emptyList())
    }

    @Synchronized
    fun isBookmarked(url: String): Boolean = getAll().any { it.url == url.trim() }

    @Synchronized
    fun add(title: String, url: String): Boolean {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty() || cleanUrl.startsWith("obsidian://") || cleanUrl == "about:blank") return false
        val cleanTitle = title.trim().ifEmpty { cleanUrl }
        val current = getAll().toMutableList()
        current.removeAll { it.url == cleanUrl }
        current.add(0, Bookmark(title = cleanTitle, url = cleanUrl))
        save(current)
        return true
    }

    @Synchronized
    fun remove(url: String): Boolean {
        val current = getAll().toMutableList()
        val removed = current.removeAll { it.url == url.trim() }
        if (removed) save(current)
        return removed
    }

    @Synchronized
    fun clearAll() {
        if (storageFile.exists()) runCatching { storageFile.delete() }
    }

    private fun save(list: List<Bookmark>) {
        runCatching {
            storageFile.parentFile?.mkdirs()
            val tmp = File(storageFile.parentFile, "${storageFile.name}.tmp")
            val json = serialize(list)
            tmp.writeText(json, Charsets.UTF_8)
            if (!tmp.renameTo(storageFile)) {
                storageFile.writeText(json, Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    companion object {
        fun serialize(list: List<Bookmark>): String {
            val arr = JSONArray()
            list.forEach {
                arr.put(JSONObject().apply {
                    put("title", it.title)
                    put("url", it.url)
                    put("createdAt", it.createdAt)
                })
            }
            return arr.toString()
        }

        fun deserialize(json: String): List<Bookmark> {
            if (json.isBlank()) return emptyList()
            val arr = JSONArray(json)
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url", "").trim()
                    if (url.isNotEmpty()) {
                        add(
                            Bookmark(
                                title = obj.optString("title", url).ifBlank { url },
                                url = url,
                                createdAt = obj.optLong("createdAt", 0L)
                            )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Local download ledger stored only in app-private storage.
 */
class DownloadStore(private val storageFile: File) {

    constructor(context: Context) : this(File(context.filesDir, "obsidian_downloads.json"))

    @Synchronized
    fun getAll(): List<DownloadRecord> {
        if (!storageFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(storageFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        DownloadRecord(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            fileName = o.optString("fileName", "download"),
                            url = o.optString("url", ""),
                            mimeType = o.optString("mimeType", "*/*"),
                            sizeBytes = o.optLong("sizeBytes", 0L),
                            status = o.optString("status", "Completed"),
                            createdAt = o.optLong("createdAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun add(record: DownloadRecord) {
        val current = getAll().toMutableList()
        current.add(0, record)
        save(current.take(50))
    }

    @Synchronized
    fun remove(id: String) {
        val current = getAll().filterNot { it.id == id }
        save(current)
    }

    @Synchronized
    fun clearAll() {
        if (storageFile.exists()) runCatching { storageFile.delete() }
    }

    private fun save(list: List<DownloadRecord>) {
        runCatching {
            val arr = JSONArray()
            list.forEach {
                arr.put(JSONObject().apply {
                    put("id", it.id)
                    put("fileName", it.fileName)
                    put("url", it.url)
                    put("mimeType", it.mimeType)
                    put("sizeBytes", it.sizeBytes)
                    put("status", it.status)
                    put("createdAt", it.createdAt)
                })
            }
            storageFile.parentFile?.mkdirs()
            storageFile.writeText(arr.toString(), Charsets.UTF_8)
        }
    }
}
