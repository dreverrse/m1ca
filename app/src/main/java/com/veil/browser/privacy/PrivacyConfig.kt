package com.veil.browser.privacy

import android.content.Context
import android.content.SharedPreferences
import java.util.concurrent.ConcurrentHashMap

/**
 * Local-only privacy preferences. Never synced, never backed up.
 * Ephemeral session overrides (like one-time HTTP host exceptions) stay in RAM only.
 */
class PrivacyConfig(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // RAM-only temporary HTTP exceptions for the current session
    val sessionAllowedHttpHosts: MutableSet<String> = ConcurrentHashMap.newKeySet()

    var adBlockEnabled: Boolean
        get() = prefs.getBoolean(KEY_ADBLOCK, true)
        set(value) = prefs.edit().putBoolean(KEY_ADBLOCK, value).apply()

    var httpsOnly: Boolean
        get() = prefs.getBoolean(KEY_HTTPS_ONLY, true)
        set(value) = prefs.edit().putBoolean(KEY_HTTPS_ONLY, value).apply()

    var antiFingerprint: Boolean
        get() = prefs.getBoolean(KEY_ANTI_FP, true)
        set(value) = prefs.edit().putBoolean(KEY_ANTI_FP, value).apply()

    var blockThirdPartyCookies: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_3P_COOKIES, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_3P_COOKIES, value).apply()

    var javaScriptEnabled: Boolean
        get() = prefs.getBoolean(KEY_JS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_JS_ENABLED, value).apply()

    var blockPopups: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_POPUPS, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_POPUPS, value).apply()

    var blockAutoplay: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_AUTOPLAY, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_AUTOPLAY, value).apply()

    var antiScreenshot: Boolean
        get() = prefs.getBoolean(KEY_ANTI_SCREENSHOT, true)
        set(value) = prefs.edit().putBoolean(KEY_ANTI_SCREENSHOT, value).apply()

    var autoWipeOnBackground: Boolean
        get() = prefs.getBoolean(KEY_WIPE_ON_BG, false)
        set(value) = prefs.edit().putBoolean(KEY_WIPE_ON_BG, value).apply()

    var desktopMode: Boolean
        get() = prefs.getBoolean(KEY_DESKTOP_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_DESKTOP_MODE, value).apply()

    var searchEngine: SearchEngine
        get() = SearchEngine.fromName(prefs.getString(KEY_SEARCH_ENGINE, SearchEngine.DUCKDUCKGO.name))
        set(value) = prefs.edit().putString(KEY_SEARCH_ENGINE, value.name).apply()

    fun clearSessionOverrides() {
        sessionAllowedHttpHosts.clear()
    }

    companion object {
        private const val PREFS_NAME = "veil_privacy_prefs"
        private const val KEY_ADBLOCK = "adblock_enabled"
        private const val KEY_HTTPS_ONLY = "https_only"
        private const val KEY_ANTI_FP = "anti_fingerprint"
        private const val KEY_BLOCK_3P_COOKIES = "block_3p_cookies"
        private const val KEY_JS_ENABLED = "js_enabled"
        private const val KEY_BLOCK_POPUPS = "block_popups"
        private const val KEY_BLOCK_AUTOPLAY = "block_autoplay"
        private const val KEY_ANTI_SCREENSHOT = "anti_screenshot"
        private const val KEY_WIPE_ON_BG = "wipe_on_background"
        private const val KEY_DESKTOP_MODE = "desktop_mode"
        private const val KEY_SEARCH_ENGINE = "search_engine"
    }
}
