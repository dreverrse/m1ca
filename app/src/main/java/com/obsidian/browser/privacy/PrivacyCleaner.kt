package com.obsidian.browser.privacy

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import java.io.File

object PrivacyCleaner {

    fun shredAll(context: Context, webViews: Collection<WebView> = emptyList()) {
        webViews.forEach { webView ->
            runCatching {
                webView.stopLoading()
                webView.clearHistory()
                webView.clearCache(true)
                webView.clearFormData()
                webView.clearSslPreferences()
            }
        }

        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeSessionCookies(null)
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
        shredDiskOnly(context)
    }

    fun shredDiskOnly(context: Context) {
        deleteDirContents(context.cacheDir)
        deleteDirContents(context.codeCacheDir)
        shredWebViewDataDir(context)
    }

    private fun shredWebViewDataDir(context: Context) {
        val dataDir = context.dataDir ?: return
        val webViewDir = File(dataDir, "app_webview")
        if (!webViewDir.exists() || !webViewDir.isDirectory) return
        val targets = listOf(
            "Cache", "Code Cache", "GPUCache", "Service Worker",
            "Local Storage", "Session Storage", "IndexedDB",
            "Web Data", "Web Data-journal", "Cookies", "Cookies-journal", "Visited Links",
            "Default/Cache", "Default/Code Cache", "Default/GPUCache", "Default/Service Worker",
            "Default/Local Storage", "Default/Session Storage", "Default/IndexedDB",
            "Default/Cookies", "Default/Cookies-journal", "Default/Network",
            "Default/Web Data", "Default/Visited Links", "Default/History", "Default/History-journal"
        )
        targets.forEach { rel ->
            val target = File(webViewDir, rel)
            if (target.exists()) runCatching { target.deleteRecursively() }
        }
    }

    private fun deleteDirContents(dir: File?) {
        if (dir == null || !dir.exists() || !dir.isDirectory) return
        dir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
    }
}
