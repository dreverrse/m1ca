package com.veil.browser.privacy

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import java.io.File

/**
 * Ephemeral privacy shredder: removes all cookies, WebStorage, caches, history,
 * form data, HTTP auth credentials, SSL preferences, and WebView disk artifacts.
 */
object PrivacyCleaner {

    fun shredAll(context: Context, webViews: Collection<WebView> = emptyList()) {
        // 1. Wipe active WebViews in memory
        webViews.forEach { webView ->
            runCatching {
                webView.stopLoading()
                webView.clearHistory()
                webView.clearCache(true)
                webView.clearFormData()
                webView.clearSslPreferences()
            }
        }

        // 2. Wipe cookies
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeSessionCookies(null)
            cm.removeAllCookies(null)
            cm.flush()
        }

        // 3. Wipe IndexedDB, LocalStorage, WebSQL
        runCatching {
            WebStorage.getInstance().deleteAllData()
        }

        // 4. Wipe WebView auth & form databases
        runCatching {
            val db = WebViewDatabase.getInstance(context)
            db.clearHttpAuthUsernamePassword()
            @Suppress("DEPRECATION")
            db.clearFormData()
        }

        // 5. Rotate per-session anti-fingerprint noise seed
        AntiFingerprint.rotateSessionSeed()

        // 6. Delete disk caches & WebView data artifacts (preserve local bookmarks.json & prefs)
        shredDiskOnly(context)
    }

    /**
     * Safe to invoke from a background thread on startup without initializing the WebView singleton.
     */
    fun shredDiskOnly(context: Context) {
        deleteDirContents(context.cacheDir)
        deleteDirContents(context.codeCacheDir)
        shredWebViewDataDir(context)
    }

    private fun shredWebViewDataDir(context: Context) {
        val dataDir = context.dataDir ?: return
        val webViewDir = File(dataDir, "app_webview")
        if (!webViewDir.exists() || !webViewDir.isDirectory) return

        // Remove known browsing trace subdirectories/files inside app_webview
        val targets = listOf(
            "Cache",
            "Code Cache",
            "GPUCache",
            "Service Worker",
            "Local Storage",
            "Session Storage",
            "IndexedDB",
            "Web Data",
            "Web Data-journal",
            "Cookies",
            "Cookies-journal",
            "Visited Links",
            "Default/Cache",
            "Default/Code Cache",
            "Default/GPUCache",
            "Default/Service Worker",
            "Default/Local Storage",
            "Default/Session Storage",
            "Default/IndexedDB",
            "Default/Cookies",
            "Default/Cookies-journal",
            "Default/Network",
            "Default/Web Data",
            "Default/Visited Links",
            "Default/History",
            "Default/History-journal"
        )
        targets.forEach { relPath ->
            val target = File(webViewDir, relPath)
            if (target.exists()) {
                runCatching { target.deleteRecursively() }
            }
        }
    }

    private fun deleteDirContents(dir: File?) {
        if (dir == null || !dir.exists() || !dir.isDirectory) return
        dir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
    }
}
