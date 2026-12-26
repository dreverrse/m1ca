package com.m1ca.browser.privacy

import android.webkit.CookieManager
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/**
 * Per-tab identity: its own cookie jar and its own fingerprint salt.
 *
 * Android WebView has no per-tab storage partition — there is one CookieManager
 * for the whole process. The workable approximation is a swap: when the active
 * tab changes, the outgoing tab's cookies are stashed and the incoming tab's are
 * restored. Tab A's session cookies are never visible to Tab B.
 *
 * The salt is what makes the fingerprint differ per tab instead of per install:
 * the canvas noise seed is XORed with it, so two tabs on the same site are not
 * linkable by a canvas hash.
 *
 * This is an approximation, and it is documented as one: cookies set by a
 * background tab while another tab is active will land in the active tab's jar.
 */
object TabIdentity {

    private val salts = ConcurrentHashMap<String, Int>()
    private val hostsByTab = ConcurrentHashMap<String, MutableSet<String>>()
    private val stashes = ConcurrentHashMap<String, Map<String, String>>()

    @Volatile
    private var activeTabId: String? = null

    fun saltFor(tabId: String): Int =
        salts.getOrPut(tabId) { SecureRandom().nextInt(255) + 1 }

    fun rotate(tabId: String) {
        salts[tabId] = SecureRandom().nextInt(255) + 1
    }

    /** Records a host this tab has touched; cookies can only be read per host. */
    fun noteHost(tabId: String, host: String) {
        val clean = host.lowercase().trim().removePrefix("www.")
        if (clean.isEmpty()) return
        hostsByTab.getOrPut(tabId) {
            java.util.Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
        }.add(clean)
    }

    private fun snapshot(cm: CookieManager, tabId: String) {
        val map = HashMap<String, String>()
        for (host in hostsByTab[tabId].orEmpty()) {
            val header = runCatching { cm.getCookie("https://$host/") }.getOrNull()
            if (!header.isNullOrBlank()) map[host] = header
        }
        stashes[tabId] = map
    }

    /** Stashes the current jar and loads [tabId]'s own cookies. */
    fun switchTo(tabId: String) {
        val cm = CookieManager.getInstance()
        val previous = activeTabId
        if (previous == tabId) return
        if (previous == null) {
            // First tab of this process. Cookies on disk belong to this tab from
            // the last run — keep them so logins survive leaving the app.
            activeTabId = tabId
            return
        }
        snapshot(cm, previous)

        runCatching { cm.removeAllCookies(null) }
        for ((host, header) in stashes[tabId].orEmpty()) {
            for (pair in header.split(';')) {
                val clean = pair.trim()
                if (clean.isNotEmpty()) runCatching { cm.setCookie("https://$host/", clean) }
            }
        }
        runCatching { cm.flush() }
        activeTabId = tabId
    }

    fun forget(tabId: String) {
        stashes.remove(tabId)
        hostsByTab.remove(tabId)
        salts.remove(tabId)
        if (activeTabId == tabId) activeTabId = null
    }

    fun forgetAll() {
        stashes.clear()
        hostsByTab.clear()
        salts.clear()
        activeTabId = null
    }

    fun activeTab(): String? = activeTabId
}