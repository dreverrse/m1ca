package com.m1ca.browser.privacy

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Container profiles: separate cookie jars, storage and history namespaces.
 *
 * TabIdentity swaps one jar between tabs, which is an approximation. A container
 * is the stronger thing: each profile carries its own id, and every tab bound to
 * it keeps a stable salt and its own stashed jar, so two profiles never share
 * credentials even when a tab from each is open at once.
 *
 * Storage here is the profile list itself. The jar contents are the same
 * per-tab mechanism TabIdentity already runs — a container simply names the
 * group a tab belongs to, so the UI can present "Work", "Shopping", "Personal"
 * and the switching logic stops being "swap everything".
 */
class ContainerStore(context: Context) {

    data class Container(
        val id: String,
        val name: String,
        val color: Int,
        val ephemeral: Boolean = false
    )

    private val file = File(context.filesDir, "m1ca_containers.json")

    private val containers = ArrayList<Container>()

    init {
        load()
    }

    fun all(): List<Container> = containers.toList()

    fun defaultContainer(): Container = containers.firstOrNull { it.id == DEFAULT_ID } ?: create(
        Container(DEFAULT_ID, "Personal", 0xFF0A84FF.toInt())
    )

    fun create(container: Container): Container {
        if (containers.none { it.id == container.id }) containers.add(container)
        save()
        return container
    }

    fun create(name: String, color: Int, ephemeral: Boolean = false): Container {
        val clean = name.trim().ifEmpty { "Container" }
        val c = Container(
            id = java.util.UUID.randomUUID().toString(),
            name = clean,
            color = color,
            ephemeral = ephemeral
        )
        containers.add(c)
        save()
        return c
    }

    fun remove(id: String): Boolean {
        if (id == DEFAULT_ID) return false
        containers.removeAll { it.id == id }
        return save()
    }

    fun find(id: String?): Container? = containers.firstOrNull { it.id == id }

    /** Effective salt prefix for a tab: container id folded in, so jars never collide. */
    fun saltPrefix(tabId: String, containerId: String?): String =
        if (containerId.isNullOrBlank() || containerId == DEFAULT_ID) tabId else "$containerId::$tabId"

    private fun save(): Boolean = runCatching {
        val arr = JSONArray()
        for (c in containers) {
            arr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("name", c.name)
                    .put("color", c.color)
                    .put("ephemeral", c.ephemeral)
            )
        }
        file.writeText(arr.toString())
        true
    }.getOrDefault(false)

    private fun load() {
        if (!file.exists()) {
            containers.add(Container(DEFAULT_ID, "Personal", 0xFF0A84FF.toInt()))
            save()
            return
        }
        runCatching {
            val arr = JSONArray(file.readText())
            containers.clear()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                containers.add(
                    Container(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        color = o.optInt("color", 0xFF0A84FF.toInt()),
                        ephemeral = o.optBoolean("ephemeral")
                    )
                )
            }
            if (containers.isEmpty()) containers.add(Container(DEFAULT_ID, "Personal", 0xFF0A84FF.toInt()))
        }
    }

    companion object {
        const val DEFAULT_ID = "default"
    }
}
