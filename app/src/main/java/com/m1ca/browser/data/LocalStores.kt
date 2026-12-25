package com.m1ca.browser.data

import android.content.Context
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class TabSpace(val label: String) {
    FOCUS("Focus"),
    RESEARCH("Research"),
    GHOST("Ghost")
}

enum class VibeMode(val label: String, val tagline: String) {
    NORMAL("Balanced", "Full web + Rust privacy shield"),
    STUDY("Study", "Hides feed distractions & optimizes reading"),
    CINEMA("Cinema", "Immersive fullscreen + dark web + max adblock"),
    GHOST("Ghost", "No-JS + auto-wipe on background + zero trace");

    companion object {
        fun fromName(name: String?): VibeMode = entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

@Immutable
data class Bookmark(
    val title: String,
    val url: String,
    val pinnedToHome: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
data class HistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

@Immutable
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
 * Offline Glass Knowledge Clip — stores title, direct answer, key points, and clean URL locally.
 */
@Immutable
data class KnowledgeCard(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val directAnswer: String,
    val bullets: List<String>,
    val savedAt: Long = System.currentTimeMillis()
)

class BookmarkStore(private val storageFile: File) {

    constructor(context: Context) : this(File(context.filesDir, "m1ca_bookmarks.json"))

    @Synchronized
    fun getAll(): List<Bookmark> {
        if (!storageFile.exists()) return emptyList()
        return runCatching { deserialize(storageFile.readText(Charsets.UTF_8)) }.getOrDefault(emptyList())
    }

    @Synchronized
    fun isBookmarked(url: String): Boolean = getAll().any { it.url == url.trim() }

    @Synchronized
    fun add(title: String, url: String, pinnedToHome: Boolean = false): Boolean {
        return upsert(oldUrl = null, title = title, rawUrl = url, pinnedToHome = pinnedToHome)
    }

    @Synchronized
    fun upsert(oldUrl: String?, title: String, rawUrl: String, pinnedToHome: Boolean): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("m1ca://") || trimmed == "about:blank") return false
        val cleanUrl = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val cleanTitle = title.trim().ifEmpty { cleanUrl.removePrefix("https://").removePrefix("http://").substringBefore("/") }
        val current = getAll().toMutableList()
        if (!oldUrl.isNullOrBlank()) {
            current.removeAll { it.url == oldUrl.trim() }
        }
        current.removeAll { it.url == cleanUrl }
        current.add(0, Bookmark(title = cleanTitle, url = cleanUrl, pinnedToHome = pinnedToHome))
        save(current)
        return true
    }

    @Synchronized
    fun togglePin(url: String) {
        val current = getAll().map {
            if (it.url == url.trim()) it.copy(pinnedToHome = !it.pinnedToHome) else it
        }
        save(current)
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
                    put("pinnedToHome", it.pinnedToHome)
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
                    val o = arr.optJSONObject(i) ?: continue
                    val url = o.optString("url", "").trim()
                    if (url.isNotEmpty()) {
                        add(
                            Bookmark(
                                title = o.optString("title", url).ifBlank { url },
                                url = url,
                                pinnedToHome = o.optBoolean("pinnedToHome", false),
                                createdAt = o.optLong("createdAt", 0L)
                            )
                        )
                    }
                }
            }
        }
    }
}

class DownloadStore(private val storageFile: File) {

    constructor(context: Context) : this(File(context.filesDir, "m1ca_downloads.json"))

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
    fun remove(id: String) = save(getAll().filterNot { it.id == id })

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

class KnowledgeStore(private val storageFile: File) {

    constructor(context: Context) : this(File(context.filesDir, "m1ca_knowledge.json"))

    @Synchronized
    fun getAll(): List<KnowledgeCard> {
        if (!storageFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(storageFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val bArr = o.optJSONArray("bullets") ?: JSONArray()
                    val bullets = buildList {
                        for (j in 0 until bArr.length()) {
                            val s = bArr.optString(j).trim()
                            if (s.isNotEmpty()) add(s)
                        }
                    }
                    add(
                        KnowledgeCard(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            title = o.optString("title", "Saved Clip"),
                            url = o.optString("url", ""),
                            directAnswer = o.optString("directAnswer", ""),
                            bullets = bullets,
                            savedAt = o.optLong("savedAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun saveCard(card: KnowledgeCard) {
        val current = getAll().filterNot { it.url == card.url }.toMutableList()
        current.add(0, card)
        persist(current.take(60))
    }

    @Synchronized
    fun remove(id: String) = persist(getAll().filterNot { it.id == id })

    @Synchronized
    fun clearAll() {
        if (storageFile.exists()) runCatching { storageFile.delete() }
    }

    private fun persist(list: List<KnowledgeCard>) {
        runCatching {
            val arr = JSONArray()
            list.forEach {
                arr.put(JSONObject().apply {
                    put("id", it.id)
                    put("title", it.title)
                    put("url", it.url)
                    put("directAnswer", it.directAnswer)
                    put("bullets", JSONArray(it.bullets))
                    put("savedAt", it.savedAt)
                })
            }
            storageFile.parentFile?.mkdirs()
            storageFile.writeText(arr.toString(), Charsets.UTF_8)
        }
    }
}
