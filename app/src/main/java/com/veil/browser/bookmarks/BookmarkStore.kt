package com.veil.browser.bookmarks

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Bookmark(
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Purely local, private JSON bookmark storage inside app-private filesDir.
 * Zero cloud sync, zero Google backup, zero network access.
 */
class BookmarkStore(private val storageFile: File) {

    constructor(context: Context) : this(File(context.filesDir, FILE_NAME))

    @Synchronized
    fun getAll(): List<Bookmark> {
        if (!storageFile.exists()) return emptyList()
        return runCatching {
            deserialize(storageFile.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun isBookmarked(url: String): Boolean {
        val normalized = url.trim()
        return getAll().any { it.url == normalized }
    }

    @Synchronized
    fun add(title: String, url: String): Boolean {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty() || cleanUrl.startsWith("veil://") || cleanUrl == "about:blank") {
            return false
        }
        val cleanTitle = title.trim().ifEmpty { cleanUrl }
        val current = getAll().toMutableList()
        current.removeAll { it.url == cleanUrl }
        current.add(0, Bookmark(title = cleanTitle, url = cleanUrl))
        save(current)
        return true
    }

    @Synchronized
    fun remove(url: String): Boolean {
        val cleanUrl = url.trim()
        val current = getAll().toMutableList()
        val removed = current.removeAll { it.url == cleanUrl }
        if (removed) save(current)
        return removed
    }

    @Synchronized
    fun clearAll() {
        if (storageFile.exists()) {
            runCatching { storageFile.delete() }
        }
    }

    private fun save(bookmarks: List<Bookmark>) {
        runCatching {
            storageFile.parentFile?.mkdirs()
            val tempFile = File(storageFile.parentFile, "${storageFile.name}.tmp")
            tempFile.writeText(serialize(bookmarks), Charsets.UTF_8)
            if (!tempFile.renameTo(storageFile)) {
                storageFile.writeText(serialize(bookmarks), Charsets.UTF_8)
                tempFile.delete()
            }
        }
    }

    companion object {
        private const val FILE_NAME = "bookmarks.json"

        fun serialize(bookmarks: List<Bookmark>): String {
            val array = JSONArray()
            for (item in bookmarks) {
                val obj = JSONObject()
                obj.put("title", item.title)
                obj.put("url", item.url)
                obj.put("createdAt", item.createdAt)
                array.put(obj)
            }
            return array.toString()
        }

        fun deserialize(json: String): List<Bookmark> {
            if (json.isBlank()) return emptyList()
            val array = JSONArray(json)
            val list = ArrayList<Bookmark>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val url = obj.optString("url", "").trim()
                if (url.isEmpty()) continue
                val title = obj.optString("title", url).ifBlank { url }
                val createdAt = obj.optLong("createdAt", 0L)
                list.add(Bookmark(title = title, url = url, createdAt = createdAt))
            }
            return list
        }
    }
}
