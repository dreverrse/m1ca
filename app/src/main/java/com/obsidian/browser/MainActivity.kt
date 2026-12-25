package com.obsidian.browser

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.obsidian.browser.browser.ObsidianBrowserController
import com.obsidian.browser.data.BookmarkStore
import com.obsidian.browser.data.DownloadStore
import com.obsidian.browser.privacy.SessionCleanupService
import com.obsidian.browser.ui.LiquidObsidianApp

class MainActivity : ComponentActivity() {

    private lateinit var controller: ObsidianBrowserController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val app = application as ObsidianApplication
        applyAntiScreenshotFlag(app.privacyConfig.antiScreenshot)

        // Start lightweight task-removal hook so swiping away from Recents shreds all traces
        runCatching { startService(Intent(this, SessionCleanupService::class.java)) }

        controller = ObsidianBrowserController(
            context = this,
            config = app.privacyConfig,
            adBlockEngine = app.adBlockEngine,
            bookmarkStore = BookmarkStore(this),
            downloadStore = DownloadStore(this),
            onToast = { msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() },
            onAntiScreenshotToggle = { enabled -> applyAntiScreenshotFlag(enabled) }
        )

        val externalUrl = extractExternalUrl(intent)
        if (!externalUrl.isNullOrBlank()) {
            controller.loadInputInActiveTab(externalUrl)
        }

        setContent {
            LiquidObsidianApp(
                controller = controller,
                initialExternalUrl = externalUrl,
                onExitApp = { finish() }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val externalUrl = extractExternalUrl(intent)
        if (!externalUrl.isNullOrBlank()) {
            controller.createTab(initialUrl = externalUrl, switchTo = true)
        }
    }

    override fun onStop() {
        super.onStop()
        if (controller.config.autoWipeOnBackground && !isChangingConfigurations) {
            controller.shredSession()
        }
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) {
            controller.destroyAllOnExit()
        }
        super.onDestroy()
    }

    private fun applyAntiScreenshotFlag(enabled: Boolean) {
        if (enabled) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun extractExternalUrl(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_VIEW) {
            val data = intent.dataString
            if (!data.isNullOrBlank() && (data.startsWith("http://", true) || data.startsWith("https://", true))) {
                return data
            }
        }
        return null
    }
}
