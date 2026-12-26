package com.m1ca.browser.privacy

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import java.io.File

/**
 * Tiered session sandbox.
 *
 * The "ephemeral by default" promise only holds if the wipe is scoped, scheduled,
 * and verifiable. Three levels, one timer, one report:
 *
 *   LIGHT    — session cookies only. Keeps logins alive for the current session.
 *   STANDARD — cookies + web storage + history + cache. The default.
 *   DEEP     — everything above plus the on-disk Chromium profile directories.
 *
 * Wipes can be armed on an idle timer so a phone left untouched does not keep
 * credentials in memory until the app is swiped away.
 */
object SessionSandbox {

    enum class WipeLevel { LIGHT, STANDARD, DEEP }

    private val idleHandler = Handler(Looper.getMainLooper())
    private var idleRunnable: Runnable? = null

    /** Removes session cookies only. */
    fun wipeLight(context: Context, webViews: Collection<WebView> = emptyList()) {
        webViews.forEach { wv -> runCatching { wv.clearHistory() } }
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeSessionCookies(null)
            cm.flush()
        }
    }

    /** Cookies, storage, form data, auth credentials, cache. Keeps the Chromium profile dirs. */
    fun wipeStandard(context: Context, webViews: Collection<WebView> = emptyList()) {
        webViews.forEach { wv ->
            runCatching {
                wv.stopLoading()
                wv.clearHistory()
                wv.clearCache(true)
                wv.clearFormData()
                wv.clearSslPreferences()
            }
        }
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
        runCatching { WebStorage.getInstance().deleteAllData() }
        runCatching {
            val db = WebViewDatabase.getInstance(context)
            db.clearHttpAuthUsernamePassword()
            @Suppress("DEPRECATION")
            db.clearFormData()
        }
        AntiFingerprint.rotateSessionSeed()
    }

    /** Everything above, then delete the on-disk profile trees. */
    fun wipeDeep(context: Context, webViews: Collection<WebView> = emptyList()) {
        wipeStandard(context, webViews)
        PrivacyCleaner.shredDiskOnly(context)
        AuditLog.clear()
    }

    fun wipe(context: Context, webViews: Collection<WebView>, level: WipeLevel) {
        when (level) {
            WipeLevel.LIGHT -> wipeLight(context, webViews)
            WipeLevel.STANDARD -> wipeStandard(context, webViews)
            WipeLevel.DEEP -> wipeDeep(context, webViews)
        }
    }

    // -----------------------------------------------------------------------
    // Idle timer
    // -----------------------------------------------------------------------

    /** Arms a one-shot wipe after [minutes] of no interaction. A previous arm is replaced. */
    fun armIdleWipe(context: Context, minutes: Int, level: WipeLevel, onWiped: (() -> Unit)? = null) {
        disarmIdleWipe()
        if (minutes <= 0) return
        val appContext = context.applicationContext
        val runnable = Runnable {
            idleRunnable = null
            wipe(appContext, emptyList(), level)
            onWiped?.invoke()
        }
        idleRunnable = runnable
        idleHandler.postDelayed(runnable, minutes * 60_000L)
    }

    fun disarmIdleWipe() {
        idleRunnable?.let { idleHandler.removeCallbacks(it) }
        idleRunnable = null
    }

    // -----------------------------------------------------------------------
    // Verification
    // -----------------------------------------------------------------------

    /**
     * Lists storage artefacts that still exist after a wipe. A non-empty list is the
     * honest answer to "did it actually clean up?" — some paths are recreated by the
     * WebView on the next load, so their presence right after a wipe means the wipe
     * missed them, not that the next session will be dirty.
     */
    fun remainingReport(context: Context): List<String> {
        val leftovers = mutableListOf<String>()
        val dataDir = context.dataDir ?: return listOf("dataDir unavailable")
        val webViewDir = File(dataDir, "app_webview")
        if (!webViewDir.exists()) return emptyList()

        val watched = listOf(
            "Cookies", "Cookies-journal", "Local Storage", "Session Storage",
            "IndexedDB", "Cache", "Code Cache", "GPUCache", "Service Worker",
            "Web Data", "Web Data-journal", "Visited Links", "History", "History-journal",
            "Default/Cookies", "Default/Local Storage", "Default/IndexedDB",
            "Default/Cache", "Default/Service Worker", "Default/History"
        )
        for (rel in watched) {
            val target = File(webViewDir, rel)
            if (target.exists()) {
                val size = if (target.isDirectory) dirSize(target) else target.length()
                leftovers.add("$rel ($size bytes)")
            }
        }
        return leftovers
    }

    fun remainingReportText(context: Context): String {
        val report = remainingReport(context)
        return if (report.isEmpty()) {
            "No WebView storage artefacts found on disk."
        } else {
            "Storage still present after wipe:\n" + report.joinToString("\n") { "  - $it" }
        }
    }

    private fun dirSize(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}
