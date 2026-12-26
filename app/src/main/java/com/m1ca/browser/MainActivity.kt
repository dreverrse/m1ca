package com.m1ca.browser

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.m1ca.browser.browser.M1caBrowserController
import com.m1ca.browser.data.BookmarkStore
import com.m1ca.browser.data.DownloadStore
import com.m1ca.browser.data.KnowledgeStore
import com.m1ca.browser.privacy.SessionCleanupService
import com.m1ca.browser.ui.M1caApp

class MainActivity : ComponentActivity() {

    private lateinit var controller: M1caBrowserController
    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = pendingFileCallback
        pendingFileCallback = null
        if (callback == null) return@registerForActivityResult
        val uris: Array<Uri>? = if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            when {
                data?.clipData != null -> {
                    val clip = data.clipData!!
                    Array(clip.itemCount) { i -> clip.getItemAt(i).uri }
                }
                data?.data != null -> arrayOf(data.data!!)
                else -> WebChromeClient.FileChooserParams.parseResult(result.resultCode, data)
            }
        } else null
        callback.onReceiveValue(uris)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Request highest supported display refresh rate (60/90/120/144Hz) for ultra-smooth motion
        requestHighestRefreshRate()

        val app = application as M1caApplication
        applySystemBarsTheme(app.privacyConfig.appDarkMode)
        applyAntiScreenshotFlag(app.privacyConfig.antiScreenshot)
        runCatching { startService(Intent(this, SessionCleanupService::class.java)) }

        controller = M1caBrowserController(
            context = this,
            config = app.privacyConfig,
            adBlockEngine = app.adBlockEngine,
            bookmarkStore = BookmarkStore(this),
            downloadStore = DownloadStore(this),
            knowledgeStore = KnowledgeStore(this),
            onToast = { msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() },
            onAntiScreenshotToggle = { enabled -> applyAntiScreenshotFlag(enabled) },
            onFullscreenChanged = { isFullscreen -> applyFullscreenSystemUi(isFullscreen) },
            onRequestFileChooser = { callback, params -> launchFileChooser(callback, params) },
            onThemeChanged = { isDark -> applySystemBarsTheme(isDark) }
        )

        val externalUrl = extractExternalUrl(intent)
        if (!externalUrl.isNullOrBlank()) {
            controller.loadInputInActiveTab(externalUrl)
        }

        setContent {
            M1caApp(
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
        pendingFileCallback?.onReceiveValue(null)
        pendingFileCallback = null
        if (!isChangingConfigurations) {
            controller.destroyAllOnExit()
        }
        super.onDestroy()
    }

    private fun requestHighestRefreshRate() {
        runCatching {
            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
            val currentMode = disp?.mode ?: return
            val bestMode = disp.supportedModes
                .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
                .maxByOrNull { it.refreshRate }
            if (bestMode != null) {
                val attrs = window.attributes
                attrs.preferredDisplayModeId = bestMode.modeId
                window.attributes = attrs
            }
        }
    }

    private fun applyFullscreenSystemUi(isFullscreen: Boolean) {
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        if (isFullscreen) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insetsController.show(WindowInsetsCompat.Type.systemBars())
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun launchFileChooser(
        callback: ValueCallback<Array<Uri>>,
        params: WebChromeClient.FileChooserParams?
    ): Boolean {
        pendingFileCallback?.onReceiveValue(null)
        pendingFileCallback = callback
        return runCatching {
            val intent = params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            fileChooserLauncher.launch(intent)
            true
        }.getOrElse {
            pendingFileCallback = null
            callback.onReceiveValue(null)
            false
        }
    }

    @Suppress("DEPRECATION")
    private fun applySystemBarsTheme(isDark: Boolean) {
        val statusColor = if (isDark) 0xFF0D1B35.toInt() else 0xFFD4E7FF.toInt()
        val navColor = if (isDark) 0xFF050A14.toInt() else 0xFFF5F9FF.toInt()
        window.statusBarColor = statusColor
        window.navigationBarColor = navColor
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
    }

    private fun applyAntiScreenshotFlag(enabled: Boolean) {
        if (enabled) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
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
