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
    private val stashes = ConcurrentHashMap<String, List<String>>()

    @Volatile
    private var activeTabId: String? = null

    fun saltFor(tabId: String): Int =
        salts.getOrPut(tabId) { SecureRandom().nextInt(255) + 1 }

    fun rotate(tabId: String) {
        salts[tabId] = SecureRandom().nextInt(255) + 1
    }

    /** Stashes the current jar and loads [tabId]'s own cookies. */
    fun switchTo(tabId: String) {
        val cm = CookieManager.getInstance()
        val previous = activeTabId
        if (previous == tabId) return

        if (previous != null) {
            stashes[previous] = runCatching { cm.getAllCookies().toList() }.getOrDefault(emptyList())
        }

        runCatching { cm.removeAllCookies(null) }
        for (cookie in stashes[tabId].orEmpty()) {
            val domain = cookieDomain(cookie) ?: continue
            runCatching { cm.setCookie("https://$domain/", cookie) }
        }
        runCatching { cm.flush() }
        activeTabId = tabId
    }

    fun forget(tabId: String) {
        stashes.remove(tabId)
        salts.remove(tabId)
        if (activeTabId == tabId) activeTabId = null
    }

    fun forgetAll() {
        stashes.clear()
        salts.clear()
        activeTabId = null
    }

    fun activeTab(): String? = activeTabId

    private fun cookieDomain(cookie: String): String? =
        cookie.split(';')
            .firstOrNull { it.trim().startsWith("domain=", ignoreCase = true) }
            ?.substringAfter('=')
            ?.trim()
            ?.removePrefix(".")
}