package com.m1ca.browser.privacy

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Boosts: per-site CSS and JavaScript the user owns.
 *
 * Runs after every page finish, through evaluateJavascript like every other
 * injection — no bridge, no early page-stop. A boost matches by host suffix
 * (so `id.example.com` can match `example.com`) and applies only when enabled.
 */
class BoostStore(context: Context) {

    data class Boost(
        val id: String,
        val hostPattern: String,
        val css: String = "",
        val js: String = "",
        val enabled: Boolean = true
    )

    private val file = File(context.filesDir, "m1ca_boosts.json")

    val boosts = mutableStateListOf<Boost>()
    var revision by mutableStateOf(0)
        private set

    init {
        load()
    }

    fun matches(host: String?): List<Boost> {
        val h = host?.lowercase()?.removePrefix("www.") ?: return emptyList()
        return boosts.filter { b ->
            b.enabled && b.hostPattern.isNotBlank() &&
                (h == b.hostPattern || h.endsWith(".${b.hostPattern}"))
        }
    }

    fun buildInjection(host: String?): String {
        val hits = matches(host)
        if (hits.isEmpty()) return ""
        val css = hits.mapNotNull { it.css.takeIf(String::isNotBlank) }.joinToString("\n")
        val js = hits.mapNotNull { it.js.takeIf(String::isNotBlank) }.joinToString("\n")
        val sb = StringBuilder()
        if (css.isNotBlank()) {
            sb.append("(function(){var s=document.createElement('style');")
            sb.append("s.textContent=").append(jsString(css)).append(";")
            sb.append("document.documentElement.appendChild(s);})();")
        }
        if (js.isNotBlank()) {
            sb.append("\n").append(js)
        }
        return sb.toString()
    }

    fun upsert(boost: Boost): Boolean {
        val idx = boosts.indexOfFirst { it.id == boost.id }
        if (idx >= 0) boosts[idx] = boost else boosts.add(boost)
        return save()
    }

    fun add(hostPattern: String, css: String, js: String): Boost? {
        val clean = hostPattern.trim().lowercase().removePrefix("https://").removePrefix("http://")
            .substringBefore('/').removePrefix("www.")
        if (clean.isEmpty()) return null
        val b = Boost(id = java.util.UUID.randomUUID().toString(), hostPattern = clean, css = css, js = js)
        boosts.add(b)
        save()
        return b
    }

    fun remove(id: String): Boolean {
        boosts.removeAll { it.id == id }
        return save()
    }

    fun setEnabled(id: String, enabled: Boolean): Boolean {
        val idx = boosts.indexOfFirst { it.id == id }
        if (idx < 0) return false
        boosts[idx] = boosts[idx].copy(enabled = enabled)
        return save()
    }

    private fun save(): Boolean = runCatching {
        val arr = JSONArray()
        for (b in boosts) {
            arr.put(
                JSONObject()
                    .put("id", b.id)
                    .put("host", b.hostPattern)
                    .put("css", b.css)
                    .put("js", b.js)
                    .put("enabled", b.enabled)
            )
        }
        file.writeText(arr.toString())
        revision++
        true
    }.getOrDefault(false)

    private fun load() {
        if (!file.exists()) return
        runCatching {
            val arr = JSONArray(file.readText())
            boosts.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                boosts.add(
                    Boost(
                        id = o.optString("id"),
                        hostPattern = o.optString("host"),
                        css = o.optString("css"),
                        js = o.optString("js"),
                        enabled = o.optBoolean("enabled", true)
                    )
                )
            }
        }
    }

    private fun jsString(s: String): String =
        "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "") + "\""
}
